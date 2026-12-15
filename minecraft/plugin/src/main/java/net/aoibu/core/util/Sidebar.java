package net.aoibu.core.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.List;

/** Flicker-free sidebar: each line is a team prefix on a fixed invisible entry. */
public class Sidebar {
    private static final String[] ENTRIES = new String[15];

    static {
        String codes = "0123456789abcde";
        for (int i = 0; i < 15; i++) ENTRIES[i] = "§" + codes.charAt(i) + "§r";
    }

    private final Scoreboard board;
    private final Objective objective;
    private int lastSize = 0;

    public Sidebar(Player player) {
        board = Bukkit.getScoreboardManager().getNewScoreboard();
        objective = board.registerNewObjective("aoibu", Criteria.DUMMY, Msg.c("&b&lAOIBU"));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        try {
            objective.numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat.blank());
        } catch (Throwable ignored) {
        }
        player.setScoreboard(board);
    }

    public Scoreboard board() {
        return board;
    }

    public void title(net.kyori.adventure.text.Component title) {
        objective.displayName(title);
    }

    /** Lines only; the title is set with {@link #title}. A null title keeps the current one. */
    public void update(String title, List<String> lines) {
        if (title != null) objective.displayName(Msg.c(title));
        int size = Math.min(lines.size(), ENTRIES.length);
        for (int i = 0; i < size; i++) {
            Team t = board.getTeam("line" + i);
            if (t == null) {
                t = board.registerNewTeam("line" + i);
                t.addEntry(ENTRIES[i]);
            }
            t.prefix(Msg.c(lines.get(i)));
            objective.getScore(ENTRIES[i]).setScore(size - i);
        }
        for (int i = size; i < lastSize; i++) board.resetScores(ENTRIES[i]);
        lastSize = size;
    }

    /** Coloured name tags for team games. */
    public void setNameTeam(String id, net.kyori.adventure.text.format.NamedTextColor color, String prefix, Iterable<String> names) {
        Team t = board.getTeam("nt_" + id);
        if (t == null) t = board.registerNewTeam("nt_" + id);
        t.color(color);
        t.prefix(Msg.c(prefix));
        for (String n : names) t.addEntry(n);
    }

    public void clearNameTeams() {
        for (Team t : List.copyOf(board.getTeams())) {
            if (t.getName().startsWith("nt_")) t.unregister();
        }
    }
}
