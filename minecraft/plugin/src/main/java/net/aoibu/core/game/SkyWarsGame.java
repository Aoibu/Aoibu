package net.aoibu.core.game;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.game.map.MapKit;
import net.aoibu.core.game.map.Theme;
import net.aoibu.core.util.Build;
import net.aoibu.core.util.Msg;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;

public class SkyWarsGame extends Game {
    private static final int Y = 80;
    private static final Material[] CAGE_GLASS = {Material.LIGHT_BLUE_STAINED_GLASS, Material.LIME_STAINED_GLASS,
            Material.PINK_STAINED_GLASS, Material.YELLOW_STAINED_GLASS, Material.ORANGE_STAINED_GLASS,
            Material.PURPLE_STAINED_GLASS, Material.RED_STAINED_GLASS, Material.WHITE_STAINED_GLASS};
    private final List<int[]> spawns = new ArrayList<>();
    private final Map<Block, Integer> chests = new HashMap<>();
    private final Map<UUID, Integer> cageOf = new HashMap<>();

    public SkyWarsGame(AoibuCore plugin, int id) {
        super(plugin, GameType.SKYWARS, id);
    }

    @Override
    protected void build() {
        Theme t = theme;
        // centre: a big island with a temple and the best loot
        MapKit.island(world, 0, Y, 0, 12, t, random);
        MapKit.plaza(world, 0, Y, 0, 7.5, t);
        MapKit.temple(world, 0, Y, 0, 6, 6, 8, t, true);
        MapKit.pad(world, 0, Y + 1, 0, 1, t);
        int[][] centre = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}};
        for (int[] c : centre) chest(c[0], Y + 1, c[1], 2);
        MapKit.set(world, 0, Y + 2, 0, t.light);
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(45 + 90 * i);
            MapKit.tree(world, (int) Math.round(Math.cos(a) * 10), Y + 1, (int) Math.round(Math.sin(a) * 10), t, random);
        }
        MapKit.scatter(world, 0, Y, 0, 12, t, random, 0.35);
        MapKit.crystal(world, 0, Y + 16, 0, Material.LIGHT_BLUE_STAINED_GLASS, Material.SEA_LANTERN);
        // 4 middle islands with ruins
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(22.5 + 90 * i);
            int x = (int) Math.round(Math.cos(a) * 21), z = (int) Math.round(Math.sin(a) * 21);
            MapKit.island(world, x, Y - 1, z, 5, t, random);
            MapKit.pad(world, x, Y - 1, z, 1, t);
            chest(x, Y, z, 1);
            MapKit.ruin(world, x + 3, Y, z - 1, t, random);
            MapKit.ruin(world, x - 2, Y, z + 3, t, random);
            MapKit.lamp(world, x - 3, Y, z - 2, t, 3);
            MapKit.scatter(world, x, Y - 1, z, 5, t, random, 0.4);
        }
        // 8 spawn islands, each with a little camp
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(45 * i);
            double ca = Math.cos(a), sa = Math.sin(a);
            int x = (int) Math.round(ca * 36), z = (int) Math.round(sa * 36);
            MapKit.island(world, x, Y, z, 6.5, t, random);
            MapKit.pad(world, x, Y, z, 1, t);
            // things go to the sides of the spawn, on the outer half
            int ox = (int) Math.round(ca * 3), oz = (int) Math.round(sa * 3);
            int sx = (int) Math.round(-sa * 3), sz = (int) Math.round(ca * 3);
            chest(x + sx, Y + 1, z + sz, 0);
            chest(x - sx, Y + 1, z - sz, 0);
            MapKit.set(world, x + sx + ox, Y + 1, z + sz + oz, Material.CRAFTING_TABLE);
            MapKit.lamp(world, x - sx + ox, Y + 1, z - sz + oz, t, 3);
            MapKit.tree(world, x + (int) Math.round(ca * 4), Y + 1, z + (int) Math.round(sa * 4), t, random);
            MapKit.scatter(world, x, Y, z, 6, t, random, 0.3);
            spawns.add(new int[]{x, Y + 1, z});
            Build.cage(world, x, Y + 1, z, CAGE_GLASS[i]);
        }
        // floating rocks for depth
        MapKit.debris(world, 0, Y - 6, 0, 30, t, random, 10);
    }

    private void chest(int x, int y, int z, int tier) {
        Build.set(world, x, y, z, Material.CHEST);
        Block b = world.getBlockAt(x, y, z);
        chests.put(b, tier);
        if (b.getState() instanceof Chest c) Loot.fill(c.getInventory(), tier, random);
    }

    private void refill() {
        for (Map.Entry<Block, Integer> e : chests.entrySet()) {
            if (e.getKey().getState() instanceof Chest c) Loot.fill(c.getInventory(), e.getValue(), random);
        }
        broadcast("&e&lChests have been refilled!");
        soundAll(Sound.BLOCK_CHEST_OPEN, 1f);
    }

    @Override
    protected Location waitingSpawn(int index) {
        int[] s = spawns.get(index % spawns.size());
        Location l = new Location(world, s[0] + 0.5, s[1], s[2] + 0.5);
        l.setDirection(new Location(world, 0.5, s[1], 0.5).toVector().subtract(l.toVector()));
        return l;
    }

    @Override
    protected Location waitingSpawnFor(Player p) {
        Integer cage = cageOf.get(p.getUniqueId());
        if (cage == null) {
            cage = 0;
            while (cageOf.containsValue(cage) && cage < spawns.size() - 1) cage++;
            cageOf.put(p.getUniqueId(), cage);
        }
        return waitingSpawn(cage);
    }

    @Override
    protected void onLeave(Player p, boolean wasAlive) {
        cageOf.remove(p.getUniqueId());
    }

    @Override
    protected Location spectatorSpawn() {
        return new Location(world, 0.5, Y + 20, 0.5, 0, 60);
    }

    @Override
    protected int mapRadiusChunks() {
        return 3;
    }

    @Override
    protected void start() {
        for (int[] s : spawns) Build.removeCage(world, s[0], s[1], s[2]);
        for (Player p : online()) {
            p.getInventory().clear();
            p.setGameMode(GameMode.SURVIVAL);
            p.setFallDistance(0);
            Msg.title(p, "&a&lSKYWARS", "&7Loot the chests and be the last one alive!");
        }
    }

    @Override
    protected void secondTick() {
        if (elapsed == 180 || elapsed == 360) refill();
        if (elapsed == 540) broadcast("&cThe game ends in &e1 minute&c!");
        if (elapsed >= 600) end(Set.of(), "");
    }

    @Override
    protected void onDeath(Player victim, Player killer, boolean voidDeath) {
        broadcast(deathMessage(victim, killer, voidDeath) + " &7(" + (alive.size() - 1) + " left)");
        if (!voidDeath) dropInventory(victim);
        makeSpectator(victim);
        Msg.title(victim, "&c&lYOU DIED", "&7Type &e/play skywars &7to play again", 5, 60, 10);
        checkWin();
    }

    @Override
    protected void checkWin() {
        if (state != GameState.INGAME) return;
        if (alive.size() == 1) {
            UUID w = alive.iterator().next();
            Player p = org.bukkit.Bukkit.getPlayer(w);
            end(Set.of(w), p == null ? "?" : p.getName());
        } else if (alive.isEmpty()) {
            end(Set.of(), "");
        }
    }

    @Override
    public void onBreak(BlockBreakEvent e) {
        if (state != GameState.INGAME) e.setCancelled(true);
        else placed.remove(Build.key(e.getBlock()));
    }

    @Override
    public void onExplode(org.bukkit.event.entity.EntityExplodeEvent e) {
        e.blockList().removeIf(b -> b.getType() == Material.CHEST);
    }

    @Override
    protected List<String> gameLines(Player p) {
        int next = elapsed < 180 ? 180 - elapsed : elapsed < 360 ? 360 - elapsed : 600 - elapsed;
        return List.of(
                "&fPlayers left: &a" + alive.size(),
                "&fKills: &e" + killsOf(p),
                " ",
                (elapsed < 360 ? "&fRefill in: &e" : "&fGame ends: &c") + time(next));
    }
}
