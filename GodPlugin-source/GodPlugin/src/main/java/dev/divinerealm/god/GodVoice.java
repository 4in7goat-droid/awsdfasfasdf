package dev.divinerealm.god;

import net.kyori.adventure.text.format.TextColor;

/** How a god's words look on the action bar. */
record GodVoice(String name, TextColor nameColor, TextColor textColor, boolean showName) {
}
