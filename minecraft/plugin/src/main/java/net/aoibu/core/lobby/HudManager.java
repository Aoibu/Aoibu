package net.aoibu.core.lobby;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.data.PlayerData;
import net.aoibu.core.game.Game;
import net.aoibu.core.realm.Realm;
import net.aoibu.core.util.Msg;
import net.aoibu.core.util.Sidebar;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Sidebar, tab list and the chat tag of every player. */
public class HudManager {
    private final AoibuCore plugin;
    private final Map<UUID, Sidebar> boards = new ConcurrentHashMap<>();
    private final Map<UUID, String> chatTags = new ConcurrentHashMap<>();

    public HudManager(AoibuCore plugin) {
        this.plugin = plugin;
    }

    public void create(Player p) {
        boards.put(p.getUniqueId(), new Sidebar(p));
    }

    public void remove(Player p) {
        boards.remove(p.getUniqueId());
        chatTags.remove(p.getUniqueId());
    }

    public Sidebar sidebar(Player p) {
        return boards.get(p.getUniqueId());
    }

    public void resetNameTags(Player p) {
        Sidebar sb = boards.get(p.getUniqueId());
        if (sb != null) sb.clearNameTeams();
    }

    public String chatTag(Player p) {
        return chatTags.getOrDefault(p.getUniqueId(), "&bLobby");
    }

    public void tick() {
        String title = plugin.getConfig().getString("sidebar-title", "&b&lAOIBU");
        int online = Bukkit.getOnlinePlayers().size();
        for (Player p : Bukkit.getOnlinePlayers()) {
            Sidebar sb = boards.get(p.getUniqueId());
            if (sb == null) continue;
            Realm r = plugin.realms().get(p);
            List<String> lines;
            String tag;
            switch (r) {
                case SMP -> {
                    lines = plugin.smp().sidebar(p);
                    tag = "&aSMP";
                }
                case SKYPVP -> {
                    lines = plugin.skypvp().sidebar(p);
                    tag = "&dSkyPvP";
                }
                case BOXPVP -> {
                    lines = plugin.boxpvp().sidebar(p);
                    tag = "&6BoxPvP";
                }
                case GAME -> {
                    Game g = plugin.games().get(p);
                    lines = g == null ? lobbyLines(p, online) : g.sidebar(p);
                    tag = g == null ? "&bLobby" : g.type.color + g.type.display;
                }
                default -> {
                    lines = lobbyLines(p, online);
                    tag = "&bLobby";
                }
            }
            chatTags.put(p.getUniqueId(), tag);
            try {
                sb.update(title, lines);
            } catch (Exception ex) {
                plugin.getLogger().warning("Sidebar error: " + ex.getMessage());
            }
        }
    }

    private List<String> lobbyLines(Player p, int online) {
        PlayerData d = plugin.store().get(p);
        int wins = 0;
        for (String m : new String[]{"skywars", "bedwars", "eggwars", "duels"}) wins += d.stat(m, "wins");
        return List.of("&7Hub", " ",
                "&fCoins: &6" + d.coins(),
                "&fWins: &a" + wins,
                "  ",
                "&fOnline: &a" + online,
                "&fSMP: &e" + plugin.countRealm(Realm.SMP) + " &7| &fGames: &e" + plugin.countRealm(Realm.GAME),
                "   ",
                "&7Right click the &bcompass",
                "    ",
                plugin.ipLine());
    }

    public void tab() {
        String header = plugin.getConfig().getString("tab-header", "&b&lAOIBU NETWORK");
        int online = Bukkit.getOnlinePlayers().size();
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendPlayerListHeaderAndFooter(
                    Msg.c("\n" + header + "\n&7Java & Bedrock\n"),
                    Msg.c("\n&fOnline: &a" + online + " &7| &fYou: " + chatTag(p) + "\n&7/play  /lobby  /stats\n"));
        }
    }
}
