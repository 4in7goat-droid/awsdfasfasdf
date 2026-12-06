package dev.divinerealm.god;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

final class GodCommand implements CommandExecutor, TabCompleter {

    private static final List<String> VERBS = List.of("spawn", "kill", "say", "size");
    private static final List<String> GODS_HINT = List.of("envy", "greed", "wrath", "lust", "gluttony", "pride", "sloth");

    private final GodPlugin plugin;
    private final GodManager manager;

    GodCommand(GodPlugin plugin, GodManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            manager.reload();
            msg(sender, "Reloaded config.yml and responses.yml.", NamedTextColor.GREEN);
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("pack")) {
            if (!(sender instanceof Player player)) {
                msg(sender, "Only a player can receive the texture pack.", NamedTextColor.RED);
            } else if (manager.sendPack(player)) {
                msg(sender, "Sending you the texture pack...", NamedTextColor.GREEN);
            } else {
                msg(sender, "No pack to send: set resource-pack.url in config.yml (and appearance: textures).", NamedTextColor.RED);
            }
            return true;
        }
        if (args.length >= 1 && args[0].equalsIgnoreCase("voice")) {
            voice(sender, args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "status");
            return true;
        }
        if (args.length < 2) {
            usage(sender, label);
            return true;
        }

        // Both orders work:  /god spawn envy   and   /god envy say hello
        String a0 = args[0].toLowerCase(Locale.ROOT);
        String a1 = args[1].toLowerCase(Locale.ROOT);
        String sub;
        String name;
        if (manager.isKnown(a0)) {
            name = a0;
            sub = a1;
        } else {
            sub = a0;
            name = a1;
        }

        if (!manager.isKnown(name)) {
            msg(sender, "Unknown god '" + name + "'. Available: " + String.join(", ", manager.godNames()), NamedTextColor.RED);
            return true;
        }

        switch (sub) {
            case "spawn" -> spawn(sender, label, name, args.length > 2 ? args[2] : null);
            case "size" -> size(sender, label, name, args.length > 2 ? args[2] : null);
            case "kill" -> {
                int removed = manager.kill(name);
                if (removed > 0) {
                    msg(sender, name + " has been slain.", NamedTextColor.GREEN);
                } else {
                    msg(sender, "No " + name + " found.", NamedTextColor.RED);
                }
            }
            case "say" -> {
                if (args.length < 3) {
                    msg(sender, "Usage: /" + label + " " + name + " say <text>", NamedTextColor.RED);
                    return true;
                }
                String text = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                int seen = manager.say(name, sender, text);
                if (seen == 0) {
                    msg(sender, "Nobody to say that to. Run it in-game, or change say-audience in config.yml.", NamedTextColor.RED);
                } else if (!(sender instanceof Player)) {
                    msg(sender, name + " said it to " + seen + " player(s).", NamedTextColor.GREEN);
                }
            }
            default -> usage(sender, label);
        }
        return true;
    }

    private void spawn(CommandSender sender, String label, String name, String sizeText) {
        if (!(sender instanceof Player player)) {
            msg(sender, "Only a player can spawn a god (it appears in front of you).", NamedTextColor.RED);
            return;
        }
        Location pl = player.getLocation();
        Vector fwd = pl.getDirection().setY(0);
        if (fwd.lengthSquared() < 1.0E-4) {
            fwd = new Vector(0, 0, 1);
        } else {
            fwd.normalize();
        }
        double dist = plugin.getConfig().getDouble("spawn-distance", 6.0);
        Location feet = pl.clone().add(fwd.multiply(dist));
        float yaw = pl.getYaw() + 180f; // face the player

        Double size = null;
        if (sizeText != null) {
            size = GodManager.parseSize(sizeText, manager.defaultScale());
            if (size == null) {
                msg(sender, "Size must be between " + GodManager.MIN_SIZE + " and " + GodManager.MAX_SIZE
                        + " blocks, like 6 or x0.5.", NamedTextColor.RED);
                return;
            }
        }
        switch (manager.summon(name, feet, player, size)) {
            case RITUAL_STARTED -> msg(sender, "The ritual for " + name + " has begun. Stand back...", NamedTextColor.LIGHT_PURPLE);
            case SPAWNED -> msg(sender, name + " has appeared.", NamedTextColor.GREEN);
            case PENDING -> msg(sender, "The ritual for " + name + " is already under way.", NamedTextColor.RED);
            case ALREADY_EXISTS -> msg(sender, name + " already exists. Use /" + label + " kill " + name + " first.", NamedTextColor.RED);
            case FAILED -> msg(sender, "Something went wrong building " + name + " (see console).", NamedTextColor.RED);
            default -> msg(sender, "Unknown god.", NamedTextColor.RED);
        }
    }

    /** /god size <god> [size]: show or change how wide a spawned god is. */
    private void size(CommandSender sender, String label, String name, String sizeText) {
        if (!manager.exists(name)) {
            msg(sender, name + " isn't spawned in.", NamedTextColor.RED);
            return;
        }
        if (sizeText == null) {
            msg(sender, name + " is " + manager.scaleOf(name) + " blocks wide. Change it: /" + label + " size " + name
                    + " <blocks>  or  x2 for twice the normal size (normal = " + manager.defaultScale() + ").", NamedTextColor.YELLOW);
            return;
        }
        Double size = GodManager.parseSize(sizeText, manager.defaultScale());
        if (size == null) {
            msg(sender, "Size must be between " + GodManager.MIN_SIZE + " and " + GodManager.MAX_SIZE
                    + " blocks, like 6 or x0.5.", NamedTextColor.RED);
            return;
        }
        switch (manager.resize(name, size)) {
            case OK -> msg(sender, name + " is now " + size + " blocks wide.", NamedTextColor.GREEN);
            case UNSUPPORTED -> msg(sender, "Block-mode gods can't be resized. Use appearance: layered.", NamedTextColor.RED);
            case FAILED -> msg(sender, "Couldn't resize " + name + ". Kill it and summon it again.", NamedTextColor.RED);
            default -> msg(sender, name + " isn't spawned in.", NamedTextColor.RED);
        }
    }

    private void voice(CommandSender sender, String sub) {
        VoiceControl v = plugin.voice();
        if (v == null) {
            msg(sender, "Voice chat is not connected. Install Simple Voice Chat (server + players) and restart.", NamedTextColor.RED);
            return;
        }
        switch (sub) {
            case "download" -> v.downloadModel(sender);
            case "reload" -> {
                v.reload();
                msg(sender, "Reloading the speech settings.", NamedTextColor.GREEN);
            }
            default -> msg(sender, v.status(), NamedTextColor.YELLOW);
        }
    }

    private static void usage(CommandSender sender, String label) {
        msg(sender, "/" + label + " spawn|kill <god>   /" + label + " <god> say <text>   /" + label + " voice [download|reload]   /" + label + " pack   /" + label + " reload",
                NamedTextColor.RED);
        msg(sender, "Gods: " + String.join(", ", GODS_HINT), NamedTextColor.GRAY);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            String typed = args[0].toLowerCase(Locale.ROOT);
            for (String s : VERBS) if (s.startsWith(typed)) out.add(s);
            for (String s : manager.godNames()) if (s.startsWith(typed)) out.add(s);
            if ("reload".startsWith(typed)) out.add("reload");
            if ("pack".startsWith(typed)) out.add("pack");
            if ("voice".startsWith(typed)) out.add("voice");
        } else if (args.length == 2 && args[0].equalsIgnoreCase("voice")) {
            for (String s : List.of("status", "download", "reload")) if (s.startsWith(args[1].toLowerCase(Locale.ROOT))) out.add(s);
        } else if (args.length == 2) {
            String typed = args[1].toLowerCase(Locale.ROOT);
            if (manager.isKnown(args[0].toLowerCase(Locale.ROOT))) {
                for (String s : VERBS) if (s.startsWith(typed)) out.add(s);
            } else if (VERBS.contains(args[0].toLowerCase(Locale.ROOT))) {
                for (String s : manager.godNames()) if (s.startsWith(typed)) out.add(s);
            }
        }
        return out;
    }

    private static void msg(CommandSender to, String text, NamedTextColor color) {
        to.sendMessage(Component.text(text, color));
    }
}
