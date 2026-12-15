package net.aoibu.core.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.Collection;

/** Text helpers. Messages use '&' colour codes. */
public final class Msg {
    public static String PREFIX = "&b&lAOIBU &8» &7";
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private Msg() {}

    public static Component c(String text) {
        return LEGACY.deserialize(text).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static void send(CommandSender to, String text) {
        to.sendMessage(c(PREFIX + text));
    }

    public static void raw(CommandSender to, String text) {
        to.sendMessage(c(text));
    }

    public static void all(Collection<? extends Player> players, String text) {
        Component comp = c(PREFIX + text);
        for (Player p : players) p.sendMessage(comp);
    }

    public static void title(Player p, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        p.showTitle(Title.title(c(title), c(subtitle), Title.Times.times(
                Duration.ofMillis(fadeIn * 50L), Duration.ofMillis(stay * 50L), Duration.ofMillis(fadeOut * 50L))));
    }

    public static void title(Player p, String title, String subtitle) {
        title(p, title, subtitle, 5, 40, 10);
    }

    public static void bar(Player p, String text) {
        p.sendActionBar(c(text));
    }

    public static void sound(Player p, Sound sound, float pitch) {
        p.playSound(p.getLocation(), sound, 1f, pitch);
    }

    public static String strip(String text) {
        return text.replaceAll("&[0-9a-fk-orA-FK-OR]", "");
    }
}
