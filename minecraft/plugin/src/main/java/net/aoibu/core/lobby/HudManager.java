package net.aoibu.core.lobby;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.data.PlayerData;
import net.aoibu.core.game.Game;
import net.aoibu.core.realm.Realm;
import net.aoibu.core.util.Anim;
import net.aoibu.core.util.Msg;
import net.aoibu.core.util.Sidebar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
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

    private long frame;

    /** Every 2 ticks: the moving title of the sidebar. */
    public void animate() {
        frame++;
        String text = plugin.getConfig().getString("title.text", "AOIBU NETWORK");
        if (text == null || text.isBlank()) return;
        List<TextColor> colors = Anim.colors(plugin.getConfig().getStringList("title.colors"));
        Component title = Anim.render(text, colors, Anim.Type.parse(plugin.getConfig().getString("title.animation", "shine")), frame, true);
        for (Sidebar sb : boards.values()) sb.title(title);
    }

    private String rankText(Player p) {
        return LegacyComponentSerializer.legacyAmpersand().serialize(plugin.ranks().of(p).display());
    }

    public void tick() {
        String text = plugin.getConfig().getString("title.text", "AOIBU NETWORK");
        String title = text == null || text.isBlank() ? plugin.getConfig().getString("sidebar-title", "&b&lAOIBU") : null;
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
        return List.of("&8" + new java.text.SimpleDateFormat("dd/MM/yy").format(new java.util.Date()) + " &7Hub", " ",
                "&fRank: " + rankText(p),
                "&fCoins: &6" + d.coins(),
                "&fWins: &a" + wins,
                "  ",
                "&fOnline: &a" + online,
                "&fIn games: &e" + plugin.countRealm(Realm.GAME) + " &7| &fSMP: &e" + plugin.countRealm(Realm.SMP),
                "   ",
                plugin.ipLine());
    }

    public void tab() {
        String text = plugin.getConfig().getString("title.text", "AOIBU NETWORK");
        List<TextColor> colors = Anim.colors(plugin.getConfig().getStringList("title.colors"));
        int online = Bukkit.getOnlinePlayers().size();
        Component header = Component.newline().append(Anim.render(text == null || text.isBlank() ? "AOIBU" : text, colors,
                Anim.Type.WAVE, frame, true)).append(Msg.c("\n&7Java &8& &7Bedrock &8| &7All versions\n"));
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendPlayerListHeaderAndFooter(header,
                    Msg.c("\n&fOnline: &a" + online + " &8| &fYou are in: " + chatTag(p) + "\n&7/play &8• &7/lobby &8• &7/stats\n"
                            + plugin.ipLine() + "\n"));
        }
    }
}
