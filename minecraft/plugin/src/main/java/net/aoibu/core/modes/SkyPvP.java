package net.aoibu.core.modes;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.data.PlayerData;
import net.aoibu.core.game.map.MapKit;
import net.aoibu.core.game.map.Theme;
import net.aoibu.core.util.Build;
import net.aoibu.core.util.ItemBuilder;
import net.aoibu.core.util.Menu;
import net.aoibu.core.util.Msg;
import net.aoibu.core.util.PlayerUtil;
import net.aoibu.core.util.WorldUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Free-for-all PvP on floating islands. Jump off the safe spawn and fight. */
public class SkyPvP {
    public static final String WORLD = "aoibu_skypvp";
    private static final int SPAWN_Y = 100;
    private final AoibuCore plugin;
    private World world;
    private final Map<UUID, Integer> streak = new HashMap<>();
    private final Map<UUID, String> kit = new HashMap<>();
    private final Set<Long> placed = new HashSet<>();

    public SkyPvP(AoibuCore plugin) {
        this.plugin = plugin;
    }

    public void load() {
        world = WorldUtil.voidWorld(WORLD, false);
        for (int cx = -4; cx <= 3; cx++)
            for (int cz = -4; cz <= 3; cz++) world.getChunkAt(cx, cz).setForceLoaded(true);
        File marker = new File(world.getWorldFolder(), "aoibu_built_v2");
        if (!marker.exists()) {
            if (new File(world.getWorldFolder(), "aoibu_built").exists()) MapKit.clear(world, -64, 30, -64, 63, 140, 63);
            build();
            try {
                marker.createNewFile();
            } catch (IOException ignored) {
            }
        }
    }

    public World world() {
        return world;
    }

    private void build() {
        Random r = new Random(42);
        // spawn: a sky garden with a roofed temple (safe zone)
        Theme home = Theme.SAKURA;
        MapKit.island(world, 0, SPAWN_Y, 0, 12, home, r, 1.1);
        MapKit.plaza(world, 0, SPAWN_Y, 0, 9.5, home);
        MapKit.temple(world, 0, SPAWN_Y + 1, 0, 6, 6, 8, home, true);
        Build.set(world, 0, SPAWN_Y, 0, Material.SEA_LANTERN);
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(45 + 90 * i);
            MapKit.lamp(world, (int) Math.round(Math.cos(a) * 9), SPAWN_Y + 1, (int) Math.round(Math.sin(a) * 9), home, 3);
        }
        MapKit.scatter(world, 0, SPAWN_Y, 0, 12, home, r, 0.4);
        // islands of every style around and below
        for (int i = 0; i < 16; i++) {
            Theme t = Theme.ALL.get(i % Theme.ALL.size());
            double a = Math.PI * 2 * i / 16 + r.nextDouble() * 0.3;
            double dist = 25 + r.nextDouble() * 26;
            int x = (int) (Math.cos(a) * dist), z = (int) (Math.sin(a) * dist);
            int y = 68 + r.nextInt(18);
            double rad = 4 + r.nextInt(4);
            MapKit.island(world, x, y, z, rad, t, r);
            MapKit.tree(world, x + 1, y + 1, z + 1, t, r);
            if (r.nextBoolean()) MapKit.ruin(world, x - 2, y + 1, z - 1, t, r);
            else MapKit.lamp(world, x - 2, y + 1, z - 1, t, 3);
            MapKit.scatter(world, x, y, z, rad, t, r, 0.35);
        }
        // a big arena island at the bottom
        Theme low = Theme.MEADOW;
        MapKit.island(world, 0, 62, 0, 17, low, r, 0.8);
        MapKit.plaza(world, 0, 62, 0, 9.5, low);
        MapKit.temple(world, 0, 63, 0, 8, 5, 12, low, false);
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + 0.3;
            MapKit.tree(world, (int) Math.round(Math.cos(a) * 13), 63, (int) Math.round(Math.sin(a) * 13), low, r);
        }
        MapKit.scatter(world, 0, 62, 0, 17, low, r, 0.3);
        MapKit.debris(world, 0, 80, 0, 40, Theme.END, r, 6);
    }

    public Location spawn() {
        return new Location(world, 0.5, SPAWN_Y + 1, 0.5);
    }

    public boolean inSafeZone(Location l) {
        return l.getWorld() == world && l.getY() >= SPAWN_Y - 1 && Math.hypot(l.getX(), l.getZ()) <= 10;
    }

    public void enter(Player p) {
        PlayerUtil.reset(p, GameMode.SURVIVAL);
        p.teleport(spawn());
        giveKit(p);
        Msg.title(p, "&d&lSkyPvP", "&7Jump down and fight! &e/kit &7to change kit");
    }

    public void leave(Player p) {
        streak.remove(p.getUniqueId());
    }

    public void giveKit(Player p) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        String k = kit.getOrDefault(p.getUniqueId(), "warrior");
        switch (k) {
            case "archer" -> {
                inv.setHelmet(new ItemBuilder(Material.CHAINMAIL_HELMET).unbreakable().build());
                inv.setChestplate(new ItemBuilder(Material.CHAINMAIL_CHESTPLATE).unbreakable().build());
                inv.setLeggings(new ItemBuilder(Material.CHAINMAIL_LEGGINGS).unbreakable().build());
                inv.setBoots(new ItemBuilder(Material.CHAINMAIL_BOOTS).unbreakable().build());
                inv.setItem(0, new ItemBuilder(Material.STONE_SWORD).unbreakable().build());
                inv.setItem(1, new ItemBuilder(Material.BOW).enchant(Enchantment.POWER, 2).enchant(Enchantment.INFINITY, 1).unbreakable().build());
                inv.setItem(9, new ItemStack(Material.ARROW));
            }
            case "tank" -> {
                inv.setHelmet(new ItemBuilder(Material.DIAMOND_HELMET).unbreakable().build());
                inv.setChestplate(new ItemBuilder(Material.DIAMOND_CHESTPLATE).unbreakable().build());
                inv.setLeggings(new ItemBuilder(Material.IRON_LEGGINGS).unbreakable().build());
                inv.setBoots(new ItemBuilder(Material.IRON_BOOTS).unbreakable().build());
                inv.setItem(0, new ItemBuilder(Material.STONE_SWORD).unbreakable().build());
            }
            default -> {
                inv.setHelmet(new ItemBuilder(Material.IRON_HELMET).unbreakable().build());
                inv.setChestplate(new ItemBuilder(Material.IRON_CHESTPLATE).unbreakable().build());
                inv.setLeggings(new ItemBuilder(Material.IRON_LEGGINGS).unbreakable().build());
                inv.setBoots(new ItemBuilder(Material.IRON_BOOTS).unbreakable().build());
                inv.setItem(0, new ItemBuilder(Material.IRON_SWORD).enchant(Enchantment.SHARPNESS, 1).unbreakable().build());
                inv.setItem(1, new ItemBuilder(Material.FISHING_ROD).unbreakable().build());
            }
        }
        inv.setItem(2, new ItemStack(Material.GOLDEN_APPLE, 2));
        inv.setItem(3, new ItemStack(Material.SANDSTONE, 32));
        inv.setItem(4, new ItemStack(Material.COOKED_BEEF, 16));
        inv.setItem(8, new ItemBuilder(Material.NETHER_STAR).name("&d&lKits &7(right click at spawn)").tag(plugin.actionKey(), "kits").build());
    }

    public void openKits(Player p) {
        Menu m = new Menu("&8SkyPvP kits", 3);
        m.set(11, new ItemBuilder(Material.IRON_SWORD).name("&f&lWarrior").lore("&7Iron armor, Sharpness I sword, rod").build(), pl -> choose(pl, "warrior"));
        m.set(13, new ItemBuilder(Material.BOW).name("&a&lArcher").lore("&7Chain armor, Power II infinity bow").build(), pl -> choose(pl, "archer"));
        m.set(15, new ItemBuilder(Material.DIAMOND_CHESTPLATE).name("&b&lTank").lore("&7Diamond + iron armor, stone sword").build(), pl -> choose(pl, "tank"));
        m.fill().open(p);
    }

    private void choose(Player p, String k) {
        kit.put(p.getUniqueId(), k);
        p.closeInventory();
        if (inSafeZone(p.getLocation())) {
            giveKit(p);
            Msg.send(p, "&aKit changed to &e" + k + "&a.");
        } else {
            Msg.send(p, "&aYou will get the &e" + k + " &akit when you respawn.");
        }
    }

    public void handleFatal(Player p) {
        Player killer = plugin.combat().lastAttacker(p);
        plugin.combat().clear(p);
        PlayerData vd = plugin.store().get(p);
        vd.addStat("skypvp", "deaths", 1);
        int lost = streak.getOrDefault(p.getUniqueId(), 0);
        streak.remove(p.getUniqueId());
        String msg;
        if (killer != null && plugin.realms().is(killer, net.aoibu.core.realm.Realm.SKYPVP)) {
            int s = streak.merge(killer.getUniqueId(), 1, Integer::sum);
            PlayerData kd = plugin.store().get(killer);
            kd.addStat("skypvp", "kills", 1);
            if (s > kd.stat("skypvp", "best_streak")) kd.set("stats.skypvp.best_streak", s);
            int coins = plugin.getConfig().getInt("coins.skypvp-kill", 3);
            kd.addCoins(coins);
            PlayerUtil.give(killer, new ItemStack(Material.GOLDEN_APPLE));
            killer.setHealth(Math.min(20, killer.getHealth() + 6));
            Msg.bar(killer, "&a+" + coins + " coins &7| &eStreak " + s);
            Msg.sound(killer, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2f);
            msg = "&f" + p.getName() + " &7was killed by &f" + killer.getName();
            if (s % 5 == 0) Msg.all(players(), "&d&l" + killer.getName() + " &eis on a &c" + s + " &ekill streak!");
        } else {
            msg = "&f" + p.getName() + " &7died";
        }
        if (lost >= 5) msg += " &7(ended a &c" + lost + " &7streak)";
        for (Player o : players()) Msg.raw(o, "&d☠ " + msg);
        PlayerUtil.reset(p, GameMode.SURVIVAL);
        p.teleport(spawn());
        giveKit(p);
    }

    public List<Player> players() {
        return new ArrayList<>(world.getPlayers());
    }

    public int streak(Player p) {
        return streak.getOrDefault(p.getUniqueId(), 0);
    }

    public void onPlace(BlockPlaceEvent e) {
        Block b = e.getBlock();
        if (b.getType() != Material.SANDSTONE || inSafeZone(b.getLocation()) || b.getY() > SPAWN_Y - 3) {
            e.setCancelled(true);
            return;
        }
        long key = Build.key(b);
        placed.add(key);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (placed.remove(key) && b.getType() == Material.SANDSTONE) b.setType(Material.AIR);
        }, 20L * 15);
    }

    public void onBreak(BlockBreakEvent e) {
        if (!placed.remove(Build.key(e.getBlock()))) e.setCancelled(true);
        else e.setDropItems(false);
    }

    public List<String> sidebar(Player p) {
        PlayerData d = plugin.store().get(p);
        return List.of("&7Free for all", " ",
                "&fKills: &a" + d.stat("skypvp", "kills"),
                "&fDeaths: &c" + d.stat("skypvp", "deaths"),
                "&fStreak: &e" + streak(p),
                "&fCoins: &6" + d.coins(),
                "  ", "&fKit: &d" + kit.getOrDefault(p.getUniqueId(), "warrior"),
                "&fPlayers: &a" + world.getPlayers().size(), "   ", plugin.ipLine());
    }
}
