package net.aoibu.core.game;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.game.team.BedWarsGame;
import net.aoibu.core.game.team.EggWarsGame;
import net.aoibu.core.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class GameManager {
    private final AoibuCore plugin;
    private final List<Game> games = new ArrayList<>();
    private final Map<UUID, Game> byPlayer = new HashMap<>();
    private final Map<UUID, UUID> duelInvites = new HashMap<>();
    private final Map<UUID, Long> inviteTime = new HashMap<>();
    private int nextId = 1;

    public GameManager(AoibuCore plugin) {
        this.plugin = plugin;
    }

    /** Removes arena worlds left over from a crash. */
    public void cleanLeftovers() {
        List<File> places = new ArrayList<>();
        places.add(Bukkit.getWorldContainer());
        // Minecraft 26+ keeps extra worlds as dimensions inside the main world folder
        File main = Bukkit.getWorlds().get(0).getWorldFolder();
        if (main.getParentFile() != null) places.add(main.getParentFile());
        places.add(new File(main, "dimensions/minecraft"));
        for (File dir : places) {
            File[] files = dir.listFiles();
            if (files == null) continue;
            for (File f : files) {
                if (f.isDirectory() && f.getName().startsWith("aoibu_game_")) {
                    plugin.getLogger().info("Removing old arena " + f.getName());
                    net.aoibu.core.util.WorldUtil.deleteFolder(f.toPath());
                }
            }
        }
    }

    public Game get(Player p) {
        return byPlayer.get(p.getUniqueId());
    }

    public Game byWorld(World w) {
        for (Game g : games) if (g.world() == w) return g;
        return null;
    }

    public List<Game> all() {
        return games;
    }

    public int playing(GameType t) {
        int n = 0;
        for (Game g : games) if (g.type == t) n += g.size();
        return n;
    }

    public void join(Player p, GameType type) {
        Game current = get(p);
        if (current != null && current.type == type && current.joinable()) {
            Msg.send(p, "&cYou are already waiting for this game.");
            return;
        }
        Game target = null;
        for (Game g : games) {
            if (g.type == type && g.joinable() && g != current) {
                if (target == null || g.size() > target.size()) target = g;
            }
        }
        if (target == null) {
            target = create(type);
            if (target == null) {
                Msg.send(p, "&cAll " + type.display + " arenas are full, try again in a minute.");
                return;
            }
        }
        if (!target.ready()) {
            target.addPending(p);
            Msg.send(p, "&7Preparing a new " + type.color + type.display + " &7arena, one moment...");
            return;
        }
        put(p, target);
    }

    private void put(Player p, Game g) {
        plugin.realms().enterGame(p);
        byPlayer.put(p.getUniqueId(), g);
        g.addPlayer(p);
    }

    private Game create(GameType type) {
        long count = games.stream().filter(g -> g.type == type).count();
        if (count >= plugin.getConfig().getInt("max-arenas-per-mode", 10)) return null;
        Game g = switch (type) {
            case SKYWARS -> new SkyWarsGame(plugin, nextId++);
            case BEDWARS -> new BedWarsGame(plugin, nextId++);
            case EGGWARS -> new EggWarsGame(plugin, nextId++);
            case DUELS -> new DuelsGame(plugin, nextId++);
        };
        long t0 = System.currentTimeMillis();
        games.add(g);
        g.init(() -> {
            plugin.getLogger().info("Arena " + type.display + " #" + g.id + " ready in " + (System.currentTimeMillis() - t0) + " ms");
            for (UUID u : g.takePending()) {
                Player p = Bukkit.getPlayer(u);
                if (p == null || get(p) != null) continue;
                if (g.isPrivate() || plugin.realms().is(p, net.aoibu.core.realm.Realm.LOBBY)) put(p, g);
            }
            if (g.size() == 0) close(g);
            else if (g.isPrivate() && g.size() < 2) {
                g.broadcast("&cYour opponent is gone, the duel was cancelled.");
                close(g);
            }
        });
        return g;
    }

    /** Leaves the current game (if any). Does not teleport. */
    public void leave(Player p) {
        Game g = byPlayer.remove(p.getUniqueId());
        if (g != null) g.removePlayer(p);
    }

    public void close(Game g) {
        if (!games.remove(g)) return;
        byPlayer.values().removeIf(x -> x == g);
        g.shutdown();
    }

    public void shutdownAll() {
        for (Game g : new ArrayList<>(games)) close(g);
    }

    // ---------------------------------------------------------------- duels
    public void invite(Player from, Player to) {
        if (from.equals(to)) {
            Msg.send(from, "&cYou can't duel yourself.");
            return;
        }
        duelInvites.put(to.getUniqueId(), from.getUniqueId());
        inviteTime.put(to.getUniqueId(), System.currentTimeMillis());
        Msg.send(from, "&aDuel request sent to &f" + to.getName() + "&a.");
        Msg.send(to, "&f" + from.getName() + " &ewants to duel you! Type &a/duel accept &eto fight.");
    }

    public void accept(Player p) {
        UUID fromId = duelInvites.remove(p.getUniqueId());
        Long time = inviteTime.remove(p.getUniqueId());
        Player from = fromId == null ? null : Bukkit.getPlayer(fromId);
        if (from == null || time == null || System.currentTimeMillis() - time > 60_000) {
            Msg.send(p, "&cYou have no duel request.");
            return;
        }
        Game g = create(GameType.DUELS);
        if (g == null) {
            Msg.send(p, "&cAll duel arenas are busy, try again soon.");
            return;
        }
        g.setPrivate(true);
        g.addPending(from);
        g.addPending(p);
        Msg.send(from, "&7Preparing the duel arena...");
        Msg.send(p, "&7Preparing the duel arena...");
    }

    public List<Game> sorted() {
        List<Game> l = new ArrayList<>(games);
        l.sort(Comparator.comparingInt(g -> g.id));
        return l;
    }
}
