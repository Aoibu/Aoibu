package net.aoibu.core.rank;

import net.aoibu.core.util.Anim;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import java.util.List;

/**
 * A rank from config.yml (ranks:). The tag is shown in chat, in the tab list and above the head.
 *
 * @param id       name used in commands (/rank set Steve legend)
 * @param tag      text inside the brackets, empty for no tag
 * @param colors   colours of the tag (the first one is also the name colour)
 * @param anim     how the tag moves
 * @param bold     bold tag
 * @param priority higher = shown first in the tab list
 * @param admin    gets /aoibu and /rank
 * @param fly      may fly in the lobby (/fly)
 * @param announce the lobby is told when this player joins
 */
public record Rank(String id, String tag, List<TextColor> colors, Anim.Type anim, boolean bold, int priority,
                   boolean admin, boolean fly, boolean announce, TextColor nameColor, TextColor chatColor) {

    public boolean hasTag() {
        return tag != null && !tag.isEmpty();
    }

    public boolean animated() {
        return hasTag() && anim != Anim.Type.STATIC;
    }

    /** "[TAG] " at this frame, or nothing. */
    public Component prefix(long frame) {
        if (!hasTag()) return Component.empty();
        return Anim.render("[" + tag + "]", colors, anim, frame, bold).append(Component.text(" "));
    }

    public NamedTextColor teamColor() {
        return NamedTextColor.nearestTo(nameColor);
    }

    /** Name for menus and messages, coloured but not moving. */
    public Component display() {
        return hasTag() ? Anim.render(tag, colors, anim == Anim.Type.RAINBOW ? anim : Anim.Type.WAVE, 0, bold)
                : Component.text(id.toUpperCase(), NamedTextColor.GRAY);
    }
}
