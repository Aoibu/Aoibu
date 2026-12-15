package net.aoibu.core.game;

import net.aoibu.core.AoibuCore;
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
        // centre island with the best loot
        Build.island(world, 0, Y, 0, 8, random);
        Build.disc(world, 0, Y, 0, 3.5, Material.STONE_BRICKS);
        Build.set(world, 0, Y, 0, Material.CHISELED_STONE_BRICKS);
        int[][] centre = {{3, 0}, {-3, 0}, {0, 3}, {0, -3}};
        for (int[] c : centre) chest(c[0], Y + 1, c[1], 2);
        Build.tree(world, 5, Y + 1, 5);
        Build.tree(world, -5, Y + 1, -5);
        // 4 middle islands
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(22.5 + 90 * i);
            int x = (int) Math.round(Math.cos(a) * 20), z = (int) Math.round(Math.sin(a) * 20);
            Build.island(world, x, Y - 2, z, 3, random);
            chest(x, Y - 1, z, 1);
        }
        // 8 spawn islands with cages
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(45 * i);
            int x = (int) Math.round(Math.cos(a) * 35), z = (int) Math.round(Math.sin(a) * 35);
            Build.island(world, x, Y, z, 4, random);
            chest(x + 2, Y + 1, z - 2, 0);
            chest(x - 2, Y + 1, z + 2, 0);
            Build.set(world, x + 2, Y + 1, z + 2, Material.CRAFTING_TABLE);
            spawns.add(new int[]{x, Y + 1, z});
            Build.cage(world, x, Y + 1, z, CAGE_GLASS[i]);
        }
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
