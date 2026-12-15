package net.aoibu.core.rank;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.data.PlayerData;
import net.aoibu.core.realm.Realm;
import net.aoibu.core.util.Anim;
import net.aoibu.core.util.ItemBuilder;
import net.aoibu.core.util.Menu;
import net.aoibu.core.util.Msg;
import net.aoibu.core.util.Sidebar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Ranks with animated tags in chat, tab list and above the head. Staff give them with /rank. */
public class RankManager {
    private final AoibuCore plugin;
    private final Map<String, Rank> ranks = new LinkedHashMap<>();
    private final Map<UUID, PermissionAttachment> perms = new HashMap<>();
    private Rank fallback;
    private long frame;

    public RankManager(AoibuCore plugin) {
        this.plugin = plugin;
    }

    public void load() {
        ranks.clear();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("ranks");
        List<Rank> list = new ArrayList<>();
        if (sec != null) {
            for (String id : sec.getKeys(false)) {
                ConfigurationSection r = sec.getConfigurationSection(id);
                if (r == null) continue;
                var colors = Anim.colors(r.getStringList("colors"));
                list.add(new Rank(id.toLowerCase(Locale.ROOT), r.getString("tag", ""), colors,
                        Anim.Type.parse(r.getString("animation", "static")), r.getBoolean("bold", false),
                        r.getInt("priority", 0), r.getBoolean("admin", false), r.getBoolean("fly", false),
                        r.getBoolean("announce", false),
                        r.isString("name-color") ? Anim.color(r.getString("name-color")) : colors.get(0),
                        Anim.color(r.getString("chat-color", r.getString("tag", "").isEmpty() ? "#BBBBBB" : "#FFFFFF"))));
            }
        }
        list.sort(Comparator.comparingInt(Rank::priority).reversed());
        for (Rank r : list) ranks.put(r.id(), r);
        fallback = ranks.getOrDefault("default", list.isEmpty()
                ? new Rank("default", "", List.of(NamedTextColor.GRAY), Anim.Type.STATIC, false, 0, false, false, false,
                NamedTextColor.GRAY, NamedTextColor.GRAY)
                : list.get(list.size() - 1));
    }

    public Map<String, Rank> all() {
        return ranks;
    }

    public Rank byId(String id) {
        return id == null ? null : ranks.get(id.toLowerCase(Locale.ROOT));
    }

    public Rank of(Player p) {
        return of(plugin.store().get(p));
    }

    public Rank of(PlayerData d) {
        Rank r = byId(d.getString("rank", null));
        if (r == null) return fallback;
        long until = d.yml().getLong("rank-until", 0);
        if (until > 0 && System.currentTimeMillis() > until) {
            d.set("rank", null);
            d.set("rank-until", null);
            return fallback;
        }
        return r;
    }

    public long frame() {
        return frame;
    }

    /** The coloured name with its tag, as it looks right now. */
    public Component fullName(Player p) {
        Rank r = of(p);
        return r.prefix(frame).append(Component.text(p.getName(), r.nameColor()));
    }

    /** For chat: the tag frozen in a nice-looking frame. */
    public Component chatName(Player p) {
        Rank r = of(p);
        return r.prefix(0).append(Component.text(p.getName(), r.nameColor()));
    }

    /** Gives the rank's powers (admin commands, tab order, name colour). Call on join and after a change. */
    public void apply(Player p) {
        Rank r = of(p);
        PermissionAttachment old = perms.remove(p.getUniqueId());
        if (old != null) {
            try {
                p.removeAttachment(old);
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (r.admin()) {
            PermissionAttachment a = p.addAttachment(plugin);
            a.setPermission("aoibu.admin", true);
            perms.put(p.getUniqueId(), a);
        }
        p.updateCommands();
        try {
            p.setPlayerListOrder(r.priority());
        } catch (Throwable ignored) {
        }
        p.playerListName(fullName(p));
    }

    public void forget(Player p) {
        perms.remove(p.getUniqueId());
    }

    /** Runs every 2 ticks: moves the animations in the tab list and above the heads. */
    public void tick() {
        frame++;
        List<? extends Player> online = List.copyOf(Bukkit.getOnlinePlayers());
        Map<UUID, Rank> rankOf = new HashMap<>();
        for (Player p : online) {
            Rank r = of(p);
            rankOf.put(p.getUniqueId(), r);
            if (r.animated()) p.playerListName(r.prefix(frame).append(Component.text(p.getName(), r.nameColor())));
        }
        for (Player viewer : online) {
            Sidebar sb = plugin.hud().sidebar(viewer);
            if (sb == null || inTeamGame(sb)) continue;
            for (Player target : online) {
                Rank r = rankOf.get(target.getUniqueId());
                String teamName = "rk" + (999 - Math.max(0, Math.min(999, r.priority()))) + r.id();
                if (teamName.length() > 16) teamName = teamName.substring(0, 16);
                Team t = sb.board().getTeam(teamName);
                if (t == null) {
                    t = sb.board().registerNewTeam(teamName);
                    t.prefix(r.prefix(frame));
                    t.color(r.teamColor());
                } else if (r.animated()) {
                    t.prefix(r.prefix(frame));
                }
                if (!t.hasEntry(target.getName())) t.addEntry(target.getName());
            }
        }
    }

    private static boolean inTeamGame(Sidebar sb) {
        for (Team t : sb.board().getTeams()) if (t.getName().startsWith("nt_")) return true;
        return false;
    }

    /** Lobby message when a player with an "announce" rank joins. */
    public void announce(Player p) {
        Rank r = of(p);
        if (!r.announce()) return;
        Component line = Msg.c("&8» ").append(chatName(p)).append(Msg.c(" &6joined the lobby!"));
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (plugin.realms().is(o, Realm.LOBBY)) {
                o.sendMessage(line);
                Msg.sound(o, Sound.ENTITY_PLAYER_LEVELUP, 1.6f);
            }
        }
    }

    // ------------------------------------------------------------------ /rank
    public void command(CommandSender s, String[] args) {
        if (!s.hasPermission("aoibu.admin")) {
            Msg.send(s, "&cNo permission.");
            return;
        }
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "help";
        switch (sub) {
            case "list" -> {
                Msg.send(s, "&eRanks &7(highest first):");
                for (Rank r : ranks.values()) {
                    s.sendMessage(Msg.c(" &8- &f" + r.id() + " &7» ").append(r.prefix(0)).append(Component.text("Name", r.nameColor()))
                            .append(Msg.c(" &8(" + r.anim().name().toLowerCase() + (r.admin() ? ", admin" : "") + (r.fly() ? ", fly" : "") + ")")));
                }
                if (s instanceof Player p) openMenu(p);
            }
            case "set", "give" -> {
                if (args.length < 3) {
                    Msg.send(s, "&c/rank set <player> <rank> [days]");
                    return;
                }
                Rank r = byId(args[2]);
                if (r == null) {
                    Msg.send(s, "&cUnknown rank. &7/rank list");
                    return;
                }
                long until = 0;
                if (args.length > 3) {
                    try {
                        until = System.currentTimeMillis() + (long) (Double.parseDouble(args[3]) * 86_400_000L);
                    } catch (NumberFormatException e) {
                        Msg.send(s, "&cDays must be a number.");
                        return;
                    }
                }
                setRank(s, args[1], r, until);
            }
            case "remove", "reset" -> {
                if (args.length < 2) {
                    Msg.send(s, "&c/rank remove <player>");
                    return;
                }
                setRank(s, args[1], fallback, 0);
            }
            case "info" -> {
                if (args.length < 2) {
                    Msg.send(s, "&c/rank info <player>");
                    return;
                }
                OfflinePlayer t = target(args[1]);
                PlayerData d = plugin.store().get(t);
                Rank r = of(d);
                long until = d.yml().getLong("rank-until", 0);
                s.sendMessage(Msg.c(Msg.PREFIX + "&f" + args[1] + " &7has ").append(r.display())
                        .append(Msg.c(until > 0 ? " &7for " + Math.max(1, (until - System.currentTimeMillis()) / 3_600_000L) + " more hours" : "")));
            }
            default -> {
                Msg.send(s, "&e/rank list &7- all ranks");
                Msg.send(s, "&e/rank set <player> <rank> [days] &7- give a rank (days = for a while only)");
                Msg.send(s, "&e/rank remove <player> &7- back to the normal rank");
                Msg.send(s, "&e/rank info <player>");
                Msg.send(s, "&7Change ranks, colours and animations in &fplugins/AoibuCore/config.yml");
            }
        }
    }

    private OfflinePlayer target(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online;
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        return cached != null ? cached : Bukkit.getOfflinePlayer(name);
    }

    private void setRank(CommandSender s, String name, Rank r, long until) {
        OfflinePlayer t = target(name);
        PlayerData d = plugin.store().get(t);
        d.set("rank", r == fallback ? null : r.id());
        d.set("rank-until", until > 0 ? until : null);
        if (!t.isOnline()) d.save(plugin.getLogger());
        s.sendMessage(Msg.c(Msg.PREFIX + "&a" + name + " &7now has ").append(r.display())
                .append(Msg.c(until > 0 ? " &7until " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new java.util.Date(until)) : "")));
        Player p = t.getPlayer();
        if (p != null) {
            apply(p);
            clearTeams(p);
            if (r != fallback) {
                Msg.title(p, "&6&lNEW RANK", "", 5, 60, 15);
                p.sendTitlePart(net.kyori.adventure.title.TitlePart.SUBTITLE, r.display());
                p.sendMessage(Msg.c(Msg.PREFIX + "&7You are now ").append(r.display()).append(Msg.c("&7!")));
                Msg.sound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f);
            }
        }
    }

    /** Removes the player from the old rank team in every scoreboard so the next tick puts them in the new one. */
    private void clearTeams(Player p) {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            Sidebar sb = plugin.hud().sidebar(viewer);
            if (sb == null) continue;
            Team t = sb.board().getEntryTeam(p.getName());
            if (t != null && t.getName().startsWith("rk")) t.removeEntry(p.getName());
        }
    }

    private void openMenu(Player p) {
        Menu m = new Menu("&8Ranks", Math.max(1, Math.min(6, (ranks.size() + 8) / 9)));
        int slot = 0;
        for (Rank r : ranks.values()) {
            if (slot >= 54) break;
            var item = new ItemBuilder(Material.NAME_TAG).lore(
                    "&7Id: &f" + r.id(),
                    "&7Animation: &f" + r.anim().name().toLowerCase(),
                    "&7Lobby fly: " + (r.fly() ? "&ayes" : "&cno"),
                    "&7Admin: " + (r.admin() ? "&ayes" : "&cno"),
                    "",
                    "&e/rank set <player> " + r.id()).build();
            var meta = item.getItemMeta();
            meta.displayName(r.display().decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            item.setItemMeta(meta);
            m.set(slot++, item, null);
        }
        m.open(p);
    }
}
