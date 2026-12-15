package net.aoibu.core.lobby;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.game.GameType;
import net.aoibu.core.realm.Realm;
import net.aoibu.core.util.Build;
import net.aoibu.core.util.ItemBuilder;
import net.aoibu.core.util.Menu;
import net.aoibu.core.util.Msg;
import net.aoibu.core.util.WorldUtil;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** The hub: a floating island with NPCs for every mode and a game menu. */
public class LobbyManager {
    public static final String WORLD = "aoibu_lobby";
    private final AoibuCore plugin;
    private World world;
    private final Map<String, ArmorStand> counters = new LinkedHashMap<>();

    /** id, display name, icon, description. Order = order of NPCs and menu. */
    public record Mode(String id, String name, Material icon, String description) {}

    public static final List<Mode> MODES = List.of(
            new Mode("skywars", "&a&lSkyWars", Material.GRASS_BLOCK, "Solo islands, loot chests, last one standing wins"),
            new Mode("bedwars", "&c&lBedWars", Material.RED_BED, "Protect your bed, destroy the others"),
            new Mode("eggwars", "&e&lEggWars", Material.DRAGON_EGG, "Protect your egg, upgrade generators"),
            new Mode("duels", "&6&lDuels PvP", Material.IRON_SWORD, "1v1 fights with a kit"),
            new Mode("skypvp", "&d&lSkyPvP", Material.FEATHER, "Free-for-all PvP on sky islands"),
            new Mode("boxpvp", "&6&lBoxPvP", Material.DIAMOND_PICKAXE, "Mine, buy gear, fight in the box"),
            new Mode("smp", "&2&lSMP", Material.OAK_SAPLING, "Survival with homes, claims and TPA"));

    public LobbyManager(AoibuCore plugin) {
        this.plugin = plugin;
    }

    public void load() {
        world = WorldUtil.voidWorld(WORLD, false);
        File marker = new File(world.getWorldFolder(), "aoibu_built");
        for (int cx = -3; cx <= 2; cx++)
            for (int cz = -3; cz <= 2; cz++) world.getChunkAt(cx, cz).setForceLoaded(true);
        if (!marker.exists()) {
            build();
            try {
                marker.createNewFile();
            } catch (IOException ignored) {
            }
        }
        spawnNpcs();
    }

    public World world() {
        return world;
    }

    public Location spawn() {
        return new Location(world, 0.5, 101, 0.5, 180, 0);
    }

    private void build() {
        Random r = new Random(7);
        Build.island(world, 0, 100, 0, 24, r, Material.GRASS_BLOCK, Material.DIRT, Material.STONE);
        Build.disc(world, 0, 100, 0, 7.5, Material.POLISHED_ANDESITE);
        Build.disc(world, 0, 100, 0, 5.5, Material.SMOOTH_QUARTZ);
        Build.disc(world, 0, 100, 0, 2.5, Material.SEA_LANTERN);
        Build.set(world, 0, 100, 0, Material.BEACON);
        // path ring for the NPCs
        for (int a = 0; a < 360; a += 2) {
            double rad = Math.toRadians(a);
            for (double rr = 10; rr <= 12; rr += 0.5) {
                Build.set(world, (int) Math.round(Math.cos(rad) * rr), 100, (int) Math.round(Math.sin(rad) * rr), Material.STONE_BRICKS);
            }
        }
        // decoration trees
        int[][] trees = {{17, 6}, {-16, 9}, {8, -18}, {-9, -17}, {3, 19}, {-19, -4}};
        for (int[] t : trees) Build.tree(world, t[0], 101, t[1]);
        // lanterns
        for (int a = 0; a < 360; a += 45) {
            double rad = Math.toRadians(a + 22.5);
            int x = (int) Math.round(Math.cos(rad) * 8), z = (int) Math.round(Math.sin(rad) * 8);
            Build.set(world, x, 101, z, Material.STONE_BRICK_WALL);
            Build.set(world, x, 102, z, Material.LANTERN);
        }
        world.setSpawnLocation(0, 101, 0);
    }

    private void spawnNpcs() {
        // remove old NPCs that are still loaded (normally none: they are not saved)
        for (Entity e : world.getEntities()) {
            if (e.getPersistentDataContainer().has(plugin.npcKey(), PersistentDataType.STRING)) e.remove();
        }
        counters.clear();
        int n = MODES.size();
        for (int i = 0; i < n; i++) {
            Mode m = MODES.get(i);
            double angle = Math.toRadians(-90 + (360.0 / n) * i);
            double x = Math.cos(angle) * 11 + 0.5, z = Math.sin(angle) * 11 + 0.5;
            Location loc = new Location(world, x, 101, z);
            loc.setDirection(new Location(world, 0.5, 101, 0.5).toVector().subtract(loc.toVector()));
            Build.set(world, loc.getBlockX(), 100, loc.getBlockZ(), Material.GOLD_BLOCK);
            world.spawn(loc, Villager.class, v -> {
                v.setAI(false);
                v.setInvulnerable(true);
                v.setSilent(true);
                v.setCollidable(false);
                v.setPersistent(false);
                v.setRemoveWhenFarAway(false);
                v.customName(Msg.c(m.name()));
                v.setCustomNameVisible(true);
                v.getPersistentDataContainer().set(plugin.npcKey(), PersistentDataType.STRING, "mode:" + m.id());
            });
            ArmorStand counter = world.spawn(loc.clone().add(0, 2.35, 0), ArmorStand.class, a -> {
                a.setInvisible(true);
                a.setMarker(true);
                a.setGravity(false);
                a.setInvulnerable(true);
                a.setPersistent(false);
                a.setCustomNameVisible(true);
                a.customName(Msg.c("&7Click to play"));
                a.getPersistentDataContainer().set(plugin.npcKey(), PersistentDataType.STRING, "holo");
            });
            counters.put(m.id(), counter);
        }
    }

    public void updateCounters() {
        for (Map.Entry<String, ArmorStand> e : counters.entrySet()) {
            if (!e.getValue().isValid()) continue;
            e.getValue().customName(Msg.c("&e" + playing(e.getKey()) + " &7playing"));
        }
    }

    public int playing(String mode) {
        return switch (mode) {
            case "smp" -> plugin.countRealm(Realm.SMP);
            case "skypvp" -> plugin.countRealm(Realm.SKYPVP);
            case "boxpvp" -> plugin.countRealm(Realm.BOXPVP);
            default -> {
                GameType t = GameType.parse(mode);
                yield t == null ? 0 : plugin.games().playing(t);
            }
        };
    }

    public void equip(Player p) {
        p.getInventory().setItem(0, new ItemBuilder(Material.COMPASS).name("&b&lGame Menu &7(right click)")
                .tag(plugin.actionKey(), "menu").build());
        p.getInventory().setItem(4, new ItemBuilder(Material.BOOK).name("&e&lYour Stats &7(right click)")
                .tag(plugin.actionKey(), "stats").build());
        p.getInventory().setItem(8, new ItemBuilder(Material.OAK_SAPLING).name("&2&lSMP &7(right click)")
                .tag(plugin.actionKey(), "smp").build());
        p.getInventory().setHeldItemSlot(0);
        p.setAllowFlight(true);
    }

    public void openMenu(Player p) {
        Menu menu = new Menu("&8Choose a game", 3);
        int[] slots = {10, 11, 12, 13, 14, 15, 16};
        for (int i = 0; i < MODES.size(); i++) {
            Mode m = MODES.get(i);
            List<String> lore = new ArrayList<>();
            lore.add("&7" + m.description());
            lore.add("");
            lore.add("&fPlaying: &e" + playing(m.id()));
            lore.add("");
            lore.add("&a▶ Click to join");
            ItemStack icon = new ItemBuilder(m.icon()).name(m.name()).lore(lore).build();
            menu.set(slots[i], icon, pl -> {
                pl.closeInventory();
                plugin.joinMode(pl, m.id());
            });
        }
        menu.fill().open(p);
    }
}
