package net.aoibu.core.lobby;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.game.GameType;
import net.aoibu.core.realm.Realm;
import net.aoibu.core.util.ItemBuilder;
import net.aoibu.core.util.Menu;
import net.aoibu.core.util.Msg;
import net.aoibu.core.util.WorldUtil;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The hub: a big floating island with a pavilion and an NPC for every mode, a parkour and a game menu. */
public class LobbyManager {
    public static final String WORLD = "aoibu_hub";
    private static final String MARKER = "aoibu_hub_v1";
    private final AoibuCore plugin;
    private final Parkour parkour;
    private World world;
    private final Map<String, ArmorStand> counters = new LinkedHashMap<>();
    private final List<ArmorStand> clickLines = new ArrayList<>();
    private final List<ArmorStand> npcs = new ArrayList<>();
    private ArmorStand parkourRecord;
    private long ticks;

    /** id, display name, icon, description, armour colour. Order = order in the menu. */
    public record Mode(String id, String name, Material icon, String description, Color color) {}

    public static final List<Mode> MODES = List.of(
            new Mode("skywars", "&a&lSKYWARS", Material.GRASS_BLOCK, "Solo islands, loot chests, last one standing wins", Color.LIME),
            new Mode("bedwars", "&c&lBEDWARS", Material.RED_BED, "Protect your bed, destroy the others", Color.RED),
            new Mode("eggwars", "&e&lEGGWARS", Material.DRAGON_EGG, "Protect your egg, upgrade generators", Color.YELLOW),
            new Mode("duels", "&6&lDUELS", Material.IRON_SWORD, "1v1 fights with a kit", Color.ORANGE),
            new Mode("skypvp", "&d&lSKYPVP", Material.FEATHER, "Free-for-all PvP on sky islands", Color.FUCHSIA),
            new Mode("boxpvp", "&b&lBOXPVP", Material.DIAMOND_PICKAXE, "Mine, buy gear, fight in the box", Color.AQUA),
            new Mode("smp", "&2&lSURVIVAL SMP", Material.OAK_SAPLING, "Survival with homes, claims and TPA", Color.GREEN));

    private static final Map<String, Material> HAND = Map.of("skywars", Material.BOW, "bedwars", Material.RED_BED,
            "eggwars", Material.EGG, "duels", Material.DIAMOND_SWORD, "skypvp", Material.FEATHER,
            "boxpvp", Material.DIAMOND_PICKAXE, "smp", Material.IRON_AXE);

    public LobbyManager(AoibuCore plugin) {
        this.plugin = plugin;
        this.parkour = new Parkour(plugin);
    }

    public static Mode mode(String id) {
        for (Mode m : MODES) if (m.id().equals(id)) return m;
        return null;
    }

    public void load() {
        world = WorldUtil.voidWorld(WORLD, false);
        File marker = new File(world.getWorldFolder(), MARKER);
        if (!marker.exists()) {
            long t = System.currentTimeMillis();
            new HubBuilder(world).build();
            plugin.getLogger().info("Built the hub in " + (System.currentTimeMillis() - t) + " ms");
            try {
                marker.createNewFile();
            } catch (IOException ignored) {
            }
        }
        world.setSpawnLocation(0, HubBuilder.Y + 1, -12);
        for (int cx = -3; cx <= 2; cx++)
            for (int cz = -3; cz <= 2; cz++) world.getChunkAt(cx, cz).setForceLoaded(true);
        spawnNpcs();
    }

    public World world() {
        return world;
    }

    public Parkour parkour() {
        return parkour;
    }

    public Location spawn() {
        return new Location(world, 0.5, HubBuilder.Y + 1, -11.5, 180, -8);
    }

    // ------------------------------------------------------------------ NPCs and holograms
    private ArmorStand hologram(Location at, String text) {
        return world.spawn(at, ArmorStand.class, a -> {
            a.setInvisible(true);
            a.setMarker(true);
            a.setGravity(false);
            a.setInvulnerable(true);
            a.setPersistent(false);
            a.setCustomNameVisible(true);
            a.customName(Msg.c(text));
            a.getPersistentDataContainer().set(plugin.npcKey(), PersistentDataType.STRING, "holo");
        });
    }

    private void spawnNpcs() {
        for (Entity e : world.getEntities()) {
            if (e.getPersistentDataContainer().has(plugin.npcKey(), PersistentDataType.STRING)) e.remove();
        }
        counters.clear();
        clickLines.clear();
        npcs.clear();
        int n = HubBuilder.LAYOUT.size();
        for (int i = 0; i < n; i++) {
            Mode m = mode(HubBuilder.LAYOUT.get(i));
            if (m == null) continue;
            double a = HubBuilder.angle(i, n);
            int bx = (int) Math.round(Math.cos(a) * HubBuilder.RING_R), bz = (int) Math.round(Math.sin(a) * HubBuilder.RING_R);
            Location loc = new Location(world, bx + 0.5, HubBuilder.Y + 1, bz + 0.5);
            loc.setDirection(new Vector(-Math.cos(a), 0, -Math.sin(a)));
            ArmorStand npc = world.spawn(loc, ArmorStand.class, s -> {
                s.setArms(true);
                s.setBasePlate(false);
                s.setGravity(false);
                s.setInvulnerable(true);
                s.setPersistent(false);
                s.setRightArmPose(new EulerAngle(Math.toRadians(-80), Math.toRadians(-10), 0));
                s.setLeftArmPose(new EulerAngle(Math.toRadians(-10), 0, Math.toRadians(-10)));
                EntityEquipment eq = s.getEquipment();
                eq.setHelmet(new ItemStack(Material.PLAYER_HEAD));
                eq.setChestplate(new ItemBuilder(Material.LEATHER_CHESTPLATE).color(m.color()).build());
                eq.setLeggings(new ItemBuilder(Material.LEATHER_LEGGINGS).color(m.color()).build());
                eq.setBoots(new ItemBuilder(Material.LEATHER_BOOTS).color(m.color()).build());
                eq.setItemInMainHand(new ItemStack(HAND.getOrDefault(m.id(), m.icon())));
                for (org.bukkit.inventory.EquipmentSlot slot : org.bukkit.inventory.EquipmentSlot.values()) {
                    try {
                        s.addEquipmentLock(slot, ArmorStand.LockType.REMOVING_OR_CHANGING);
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                s.getPersistentDataContainer().set(plugin.npcKey(), PersistentDataType.STRING, "mode:" + m.id());
            });
            npcs.add(npc);
            hologram(loc.clone().add(0, 2.95, 0), m.name());
            counters.put(m.id(), hologram(loc.clone().add(0, 2.65, 0), "&7Loading..."));
            clickLines.add(hologram(loc.clone().add(0, 2.35, 0), "&e&lCLICK TO PLAY"));
        }
        // welcome text in front of the spawn and a sign for the parkour
        Location w = new Location(world, 0.5, HubBuilder.Y + 3.9, -15.5);
        hologram(w, "&b&lAOIBU NETWORK");
        hologram(w.clone().add(0, -0.3, 0), "&7Java &8& &7Bedrock");
        hologram(w.clone().add(0, -0.6, 0), "&fWalk to a &epavilion &for use the &bcompass");
        int[] s = Parkour.startPlate();
        Location p = new Location(world, s[0] + 0.5, s[1] + 2.6, s[2] + 0.5);
        hologram(p, "&d&lPARKOUR");
        hologram(p.clone().add(0, -0.3, 0), "&7Climb to the crystal");
        parkourRecord = hologram(p.clone().add(0, -0.6, 0), parkour.recordLine());
        updateCounters();
    }

    public void refreshParkourHologram() {
        if (parkourRecord != null && parkourRecord.isValid()) parkourRecord.customName(Msg.c(parkour.recordLine()));
    }

    public void updateCounters() {
        for (Map.Entry<String, ArmorStand> e : counters.entrySet()) {
            if (!e.getValue().isValid()) continue;
            e.getValue().customName(Msg.c("&f" + playing(e.getKey()) + " &7playing"));
        }
    }

    /** Every 5 ticks: blinking "click to play", NPCs turn to the nearest player, parkour timer. */
    public void tick() {
        ticks++;
        parkour.tick();
        if (ticks % 4 == 0) {
            String text = (ticks / 4) % 2 == 0 ? "&e&lCLICK TO PLAY" : "&6&lCLICK TO PLAY";
            for (ArmorStand a : clickLines) if (a.isValid()) a.customName(Msg.c(text));
        }
        for (ArmorStand npc : npcs) {
            if (!npc.isValid()) continue;
            Player near = null;
            double best = 64;
            for (Player p : world.getPlayers()) {
                double d = p.getLocation().distanceSquared(npc.getLocation());
                if (d < best) {
                    best = d;
                    near = p;
                }
            }
            if (near == null) continue;
            Vector dir = near.getEyeLocation().toVector().subtract(npc.getLocation().add(0, 1.6, 0).toVector());
            Location l = npc.getLocation();
            l.setDirection(dir);
            float yaw = l.getYaw();
            npc.setRotation(yaw, 0);
            npc.setHeadPose(new EulerAngle(Math.toRadians(l.getPitch()), 0, 0));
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
        p.getInventory().setItem(4, new ItemBuilder(Material.BOOK).name("&e&lYour Profile &7(right click)")
                .tag(plugin.actionKey(), "stats").build());
        p.getInventory().setItem(8, new ItemBuilder(Material.OAK_SAPLING).name("&2&lSMP &7(right click)")
                .tag(plugin.actionKey(), "smp").build());
        p.getInventory().setHeldItemSlot(0);
        p.setAllowFlight(true);
    }

    public void openMenu(Player p) {
        Menu menu = new Menu("&8Choose a game", 5);
        int[] slots = {11, 13, 15, 20, 22, 24, 31};
        String[] order = {"bedwars", "skywars", "eggwars", "duels", "skypvp", "boxpvp", "smp"};
        for (int i = 0; i < order.length; i++) {
            Mode m = mode(order[i]);
            List<String> lore = new ArrayList<>();
            lore.add("&7" + m.description());
            lore.add("");
            lore.add("&f" + playing(m.id()) + " &7playing now");
            lore.add("");
            lore.add("&a▶ Click to play");
            ItemStack icon = new ItemBuilder(m.icon()).name(m.name()).lore(lore).build();
            menu.set(slots[i], icon, pl -> {
                pl.closeInventory();
                plugin.joinMode(pl, m.id());
            });
        }
        menu.set(40, new ItemBuilder(Material.BARRIER).name("&cClose").build(), pl -> pl.closeInventory());
        menu.fill().open(p);
    }

    /** Clicking an NPC: same as the menu. */
    public void clickNpc(Player p, String mode) {
        Msg.sound(p, org.bukkit.Sound.UI_BUTTON_CLICK, 1.2f);
        plugin.joinMode(p, mode);
    }

    public void removeParkourItems(Player p) {
        parkour.stop(p);
    }
}
