package dev.divinerealm.god;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /morph <player> <god>   and   /unmorph <player> */
final class MorphCommand implements CommandExecutor, TabCompleter {

    private final GodManager gods;
    private final MorphManager morphs;

    MorphCommand(GodManager gods, MorphManager morphs) {
        this.gods = gods;
        this.morphs = morphs;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("unmorph")) {
            if (args.length != 1) {
                msg(sender, "Usage: /" + label + " <player>", NamedTextColor.RED);
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                msg(sender, "Player '" + args[0] + "' is not online.", NamedTextColor.RED);
                return true;
            }
            if (morphs.unmorph(target)) {
                msg(sender, target.getName() + " is a normal player again.", NamedTextColor.GREEN);
            } else {
                msg(sender, target.getName() + " is not morphed.", NamedTextColor.RED);
            }
            return true;
        }

        // /morph <player> <god>
        if (args.length < 2 || args.length > 3) {
            msg(sender, "Usage: /" + label + " <player> <god> [size]   (size = blocks wide, or x2 = twice the normal size)", NamedTextColor.RED);
            msg(sender, "Gods: " + String.join(", ", gods.godNames()), NamedTextColor.GRAY);
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            msg(sender, "Player '" + args[0] + "' is not online.", NamedTextColor.RED);
            return true;
        }
        String god = args[1].toLowerCase(Locale.ROOT);
        if (!gods.isKnown(god)) {
            msg(sender, "Unknown god '" + god + "'. Available: " + String.join(", ", gods.godNames()), NamedTextColor.RED);
            return true;
        }
        Double size = null;
        if (args.length == 3) {
            size = GodManager.parseSize(args[2], gods.defaultMorphScale());
            if (size == null) {
                msg(sender, "Size must be between " + GodManager.MIN_SIZE + " and " + GodManager.MAX_SIZE
                        + " blocks, like 3 or x2.", NamedTextColor.RED);
                return true;
            }
        }
        if (morphs.morph(target, god, size)) {
            msg(sender, target.getName() + " has become " + god + (size != null ? " (size " + size + ")" : "") + ".", NamedTextColor.GREEN);
        } else {
            msg(sender, "Something went wrong morphing " + target.getName() + " (see console).", NamedTextColor.RED);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            String typed = args[0].toLowerCase(Locale.ROOT);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(typed)) out.add(p.getName());
            }
        } else if (args.length == 2 && command.getName().equalsIgnoreCase("morph")) {
            String typed = args[1].toLowerCase(Locale.ROOT);
            for (String g : gods.godNames()) if (g.startsWith(typed)) out.add(g);
        } else if (args.length == 3 && command.getName().equalsIgnoreCase("morph")) {
            for (String s : List.of("2", "4.5", "8", "x0.5", "x2")) if (s.startsWith(args[2])) out.add(s);
        }
        return out;
    }

    private static void msg(CommandSender to, String text, NamedTextColor color) {
        to.sendMessage(Component.text(text, color));
    }
}
