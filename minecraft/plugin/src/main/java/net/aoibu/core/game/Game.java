package net.aoibu.core.game;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.data.PlayerData;
import net.aoibu.core.util.Build;
import net.aoibu.core.util.ItemBuilder;
import net.aoibu.core.util.Msg;
import net.aoibu.core.util.PlayerUtil;
import net.aoibu.core.util.WorldUtil;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** One running arena in its own temporary world. */
public abstract class Game {
    protected final AoibuCore plugin;
    public final GameType type;
    public final int id;
    protected World world;
    protected GameState state = GameState.WAITING;
    protected final List<UUID> players = new ArrayList<>();
    protected final Set<UUID> alive = new HashSet<>();
    protected final Set<Long> placed = new HashSet<>();
    protected final Map<UUID, Integer> kills = new HashMap<>();
    protected final Random random = new Random();
    /** The look of this game's map, picked at random. */
    protected net.aoibu.core.game.map.Theme theme = net.aoibu.core.game.map.Theme.random(random);
    protected int countdown = -1;
    protected int elapsed = 0;
    protected int endTimer = 0;
    protected boolean privateGame = false;
    private boolean closing = false;
    private boolean ready = false;
    private final List<UUID> pending = new ArrayList<>();
    private BukkitTask task;

    protected Game(AoibuCore plugin, GameType type, int id) {
        this.plugin = plugin;
        this.type = type;
        this.id = id;
    }

    /**
     * Creates the world, loads its chunks in the background (so the server does not freeze),
     * then builds the map on the main thread and calls onReady.
     */
    public void init(Runnable onReady) {
        world = WorldUtil.voidWorld("aoibu_game_" + type.id + "_" + id, true);
        int r = mapRadiusChunks();
        List<CompletableFuture<?>> chunks = new ArrayList<>();
        for (int cx = -r; cx <= r; cx++)
            for (int cz = -r; cz <= r; cz++) chunks.add(world.getChunkAtAsync(cx, cz));
        CompletableFuture.allOf(chunks.toArray(new CompletableFuture[0])).whenComplete((ok, err) ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (closing) return;
                    for (int cx = -r; cx <= r; cx++)
                        for (int cz = -r; cz <= r; cz++) world.getChunkAt(cx, cz).setForceLoaded(true);
                    build();
                    task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20, 20);
                    ready = true;
                    onReady.run();
                }));
    }

    public boolean ready() {
        return ready;
    }

    public void addPending(Player p) {
        if (!pending.contains(p.getUniqueId())) pending.add(p.getUniqueId());
    }

    public List<UUID> takePending() {
        List<UUID> l = new ArrayList<>(pending);
        pending.clear();
        return l;
    }

    // ---------------------------------------------------------------- mode hooks
    protected abstract void build();

    protected abstract Location waitingSpawn(int index);

    protected abstract Location spectatorSpawn();

    /** Where a player waits before the start. */
    protected Location waitingSpawnFor(Player p) {
        return waitingSpawn(Math.max(0, players.indexOf(p.getUniqueId())));
    }

    protected abstract void start();

    protected abstract void secondTick();

    protected abstract void onDeath(Player victim, Player killer, boolean voidDeath);

    protected abstract void checkWin();

    protected abstract List<String> gameLines(Player p);

    protected int mapRadiusChunks() {
        return 3;
    }

    protected int startDelay() {
        return plugin.getConfig().getInt("countdown", 30);
    }

    public int voidLevel() {
        return 0;
    }

    public boolean hunger() {
        return true;
    }

    public boolean friendly(Player a, Player b) {
        return false;
    }

    protected void onLeave(Player p, boolean wasAlive) {
    }

    protected void onClose() {
    }

    // ---------------------------------------------------------------- getters
    public World world() {
        return world;
    }

    public GameState state() {
        return state;
    }

    public int size() {
        return players.size();
    }

    public boolean isPrivate() {
        return privateGame;
    }

    public void setPrivate(boolean p) {
        privateGame = p;
    }

    public int maxPlayers() {
        return type.max;
    }

    public int minPlayers() {
        return Math.max(2, Math.min(maxPlayers(), plugin.getConfig().getInt("min-players." + type.id, 2)));
    }

    public boolean joinable() {
        return !privateGame && !closing && (state == GameState.WAITING || state == GameState.STARTING)
                && players.size() + pending.size() < maxPlayers();
    }

    public boolean contains(Player p) {
        return players.contains(p.getUniqueId());
    }

    public boolean isAlive(Player p) {
        return alive.contains(p.getUniqueId());
    }

    public List<Player> online() {
        List<Player> out = new ArrayList<>();
        for (UUID u : players) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) out.add(p);
        }
        return out;
    }

    public void broadcast(String msg) {
        Msg.all(online(), msg);
    }

    protected void soundAll(Sound s, float pitch) {
        for (Player p : online()) Msg.sound(p, s, pitch);
    }

    // ---------------------------------------------------------------- joining / leaving
    public void addPlayer(Player p) {
        players.add(p.getUniqueId());
        PlayerUtil.reset(p, GameMode.ADVENTURE);
        p.teleport(waitingSpawnFor(p));
        p.getInventory().setItem(8, leaveItem());
        broadcast("&f" + p.getName() + " &ejoined &7(&b" + players.size() + "&7/&b" + maxPlayers() + "&7)");
        Msg.title(p, type.color + "&l" + type.display, "&7Map: &f" + theme.name + " &8| &7Waiting for players...");
        if (state == GameState.WAITING && players.size() >= minPlayers()) {
            state = GameState.STARTING;
            countdown = startDelay();
        }
        if (state == GameState.STARTING && players.size() >= maxPlayers() && countdown > 10) countdown = 10;
    }

    public void forceStart() {
        if (state == GameState.WAITING || state == GameState.STARTING) {
            state = GameState.STARTING;
            countdown = Math.min(countdown <= 0 ? 5 : countdown, 5);
        }
    }

    public void removePlayer(Player p) {
        if (closing) return;
        UUID u = p.getUniqueId();
        if (!players.remove(u)) return;
        boolean wasAlive = alive.remove(u);
        onLeave(p, wasAlive);
        if (state == GameState.INGAME) {
            if (wasAlive) {
                broadcast("&f" + p.getName() + " &cleft the game.");
                plugin.store().get(p).addStat(type.id, "deaths", 1);
            }
            checkWin();
        } else if (state == GameState.WAITING || state == GameState.STARTING) {
            broadcast("&f" + p.getName() + " &7left &7(&b" + players.size() + "&7/&b" + maxPlayers() + "&7)");
            if (state == GameState.STARTING && players.size() < minPlayers()) {
                state = GameState.WAITING;
                countdown = -1;
                broadcast("&cNot enough players, the countdown stopped.");
            }
        }
        if (players.isEmpty() && !closing) plugin.games().close(this);
    }

    // ---------------------------------------------------------------- loop
    private void tick() {
        switch (state) {
            case WAITING -> {
                for (Player p : online())
                    Msg.bar(p, "&eWaiting for players &7(&b" + players.size() + "&7/&b" + minPlayers() + "&7 needed)");
            }
            case STARTING -> {
                if (countdown <= 0) {
                    begin();
                } else {
                    if (countdown <= 5 || countdown % 10 == 0) {
                        for (Player p : online()) {
                            Msg.title(p, (countdown <= 3 ? "&c" : "&e") + countdown, "&7The game is starting", 0, 25, 0);
                            Msg.sound(p, Sound.UI_BUTTON_CLICK, 1.5f);
                        }
                    }
                    for (Player p : online()) Msg.bar(p, "&aStarting in &e" + countdown + "s");
                    countdown--;
                }
            }
            case INGAME -> {
                elapsed++;
                secondTick();
            }
            case ENDING -> {
                if (--endTimer <= 0) plugin.games().close(this);
            }
        }
    }

    private void begin() {
        state = GameState.INGAME;
        elapsed = 0;
        alive.addAll(players);
        start();
        for (Player p : online()) {
            Msg.title(p, "&a&lGO!", "&7Good luck", 0, 20, 10);
            Msg.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1f);
        }
    }

    // ---------------------------------------------------------------- death
    /** A hit that would kill, or a fall into the void. */
    public void handleFatal(Player p, boolean voidDeath) {
        if (state != GameState.INGAME || !alive.contains(p.getUniqueId())) {
            PlayerUtil.heal(p);
            p.setFallDistance(0);
            p.teleport(state == GameState.INGAME || state == GameState.ENDING ? spectatorSpawn() : waitingSpawnFor(p));
            return;
        }
        Player killer = plugin.combat().lastAttacker(p);
        if (killer != null && !contains(killer)) killer = null;
        plugin.combat().clear(p);
        plugin.store().get(p).addStat(type.id, "deaths", 1);
        if (killer != null) {
            kills.merge(killer.getUniqueId(), 1, Integer::sum);
            PlayerData kd = plugin.store().get(killer);
            kd.addStat(type.id, "kills", 1);
            int coins = plugin.getConfig().getInt("coins.kill", 5);
            kd.addCoins(coins);
            Msg.bar(killer, "&a+" + coins + " coins &7(kill)");
            Msg.sound(killer, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2f);
        }
        p.setFallDistance(0);
        onDeath(p, killer, voidDeath);
    }

    protected String nameOf(Player p) {
        return "&f" + p.getName();
    }

    protected String deathMessage(Player v, Player k, boolean voidDeath) {
        if (k == null) return nameOf(v) + (voidDeath ? " &7fell into the void." : " &7died.");
        return nameOf(v) + (voidDeath ? " &7was knocked into the void by " : " &7was killed by ") + nameOf(k) + "&7.";
    }

    protected void makeSpectator(Player p) {
        alive.remove(p.getUniqueId());
        PlayerUtil.reset(p, GameMode.SPECTATOR);
        p.teleport(spectatorSpawn());
    }

    protected void dropInventory(Player p) {
        Location l = p.getLocation();
        for (ItemStack it : p.getInventory().getContents()) {
            if (it != null && !it.getType().isAir()) world.dropItemNaturally(l, it);
        }
        p.getInventory().clear();
    }

    // ---------------------------------------------------------------- end
    public void end(Collection<UUID> winners, String winnerText) {
        if (state == GameState.ENDING) return;
        state = GameState.ENDING;
        endTimer = 8;
        int winCoins = plugin.getConfig().getInt("coins.win", 25);
        for (UUID u : players) {
            Player p = Bukkit.getPlayer(u);
            PlayerData d = plugin.store().get(u);
            d.addStat(type.id, "games", 1);
            if (winners.contains(u)) {
                d.addStat(type.id, "wins", 1);
                d.addCoins(winCoins);
                if (p != null) {
                    Msg.title(p, "&6&lVICTORY!", "&7+" + winCoins + " coins", 5, 80, 20);
                    Msg.sound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f);
                    firework(p.getLocation());
                }
            } else if (p != null) {
                Msg.title(p, "&c&lGAME OVER", winners.isEmpty() ? "&7Draw" : "&7Winner: " + winnerText, 5, 80, 20);
            }
        }
        if (winners.isEmpty()) broadcast("&eThe game ended in a &6draw&e.");
        else broadcast("&6&l" + winnerText + " &ewon the game!");
        broadcast("&7Back to the lobby in 8 seconds... &8(/play " + type.id + " to play again)");
    }

    protected void firework(Location l) {
        world.spawn(l, Firework.class, fw -> {
            FireworkMeta m = fw.getFireworkMeta();
            m.addEffect(FireworkEffect.builder().withColor(Color.AQUA, Color.YELLOW).with(FireworkEffect.Type.BALL_LARGE).build());
            m.setPower(1);
            fw.setFireworkMeta(m);
        });
    }

    /** Called by the manager: sends everyone back and deletes the world. */
    public void shutdown() {
        closing = true;
        if (task != null) task.cancel();
        onClose();
        if (world == null) return;
        for (Player p : new ArrayList<>(world.getPlayers())) {
            plugin.realms().sendToLobby(p);
        }
        WorldUtil.delete(plugin, world);
    }

    // ---------------------------------------------------------------- blocks & interaction
    public void onBreak(BlockBreakEvent e) {
        if (state != GameState.INGAME || !placed.remove(Build.key(e.getBlock()))) {
            e.setCancelled(true);
        }
    }

    public void onPlace(BlockPlaceEvent e) {
        if (state != GameState.INGAME || e.getBlock().getY() > 150) {
            e.setCancelled(true);
            return;
        }
        placed.add(Build.key(e.getBlock()));
    }

    public void onExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> !placed.remove(Build.key(b)));
    }

    public void onInteract(PlayerInteractEvent e) {
    }

    public void onInteractEntity(PlayerInteractEntityEvent e) {
    }

    // ---------------------------------------------------------------- helpers
    public ItemStack leaveItem() {
        return new ItemBuilder(Material.RED_BED).name("&c&lLeave &7(right click)").tag(plugin.actionKey(), "leave").build();
    }

    protected Villager npc(Location loc, String name, String tag) {
        return world.spawn(loc, Villager.class, v -> {
            v.setAI(false);
            v.setInvulnerable(true);
            v.setSilent(true);
            v.setCollidable(false);
            v.setRemoveWhenFarAway(false);
            v.customName(Msg.c(name));
            v.setCustomNameVisible(true);
            v.getPersistentDataContainer().set(plugin.npcKey(), PersistentDataType.STRING, tag);
        });
    }

    protected static String time(int seconds) {
        seconds = Math.max(0, seconds);
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    public List<String> sidebar(Player p) {
        List<String> l = new ArrayList<>();
        l.add("&7" + type.display + " #" + id);
        l.add("&fMap: &a" + theme.name);
        l.add(" ");
        if (state == GameState.WAITING || state == GameState.STARTING) {
            l.add("&fPlayers: &a" + players.size() + "&7/" + maxPlayers());
            l.add(state == GameState.STARTING ? "&fStarting in: &e" + countdown + "s" : "&fWaiting for &e" + Math.max(0, minPlayers() - players.size()) + " &fmore");
        } else {
            l.addAll(gameLines(p));
        }
        l.add("  ");
        l.add(plugin.ipLine());
        return l;
    }

    protected int killsOf(Player p) {
        return kills.getOrDefault(p.getUniqueId(), 0);
    }

    public boolean hasBlock(Block b) {
        return placed.contains(Build.key(b));
    }
}
