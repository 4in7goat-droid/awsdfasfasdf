package dev.divinerealm.god;

import org.bukkit.command.CommandSender;

/**
 * What the commands can ask of the voice-chat hook. Kept free of voice-chat classes on purpose, so
 * the plugin still loads on servers that don't have Simple Voice Chat installed.
 */
interface VoiceControl {

    /** One-line state: is the model loaded, is voice chat connected. */
    String status();

    /** Downloads the speech model into the plugin folder (async), then loads it. */
    void downloadModel(CommandSender asker);

    /** Re-reads config.yml settings and loads the speech model again. */
    void reload();

    void shutdown();
}
