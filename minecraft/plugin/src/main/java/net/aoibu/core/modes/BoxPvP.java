package net.aoibu.core.modes;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.data.PlayerData;
import net.aoibu.core.realm.Realm;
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
import org.bukkit.entity.Villager;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** A closed box: mine ores for coins, buy better gear, fight. Your gear is saved between visits. */
public class BoxPvP {
    public static final String WORLD = "aoibu_boxpvp";
    private static final int Y = 64;
    private static final int R = 30;
    private final AoibuCore plugin;
    private World world;

    private static final Map<Material, Integer> VALUE = Map.of(
            Material.COAL_ORE, 1, Material.IRON_ORE, 2, Material.LAPIS_ORE, 2, Material.REDSTONE_ORE, 3,
            Material.GOLD_ORE, 4, Material.DIAMOND_ORE, 8, Material.EMERALD_ORE, 12, Material.ANCIENT_DEBRIS, 25);

    public BoxPvP(AoibuCore plugin) {
        this.plugin = plugin;
    }

    public void load() {
        world = WorldUtil.voidWorld(WORLD, false);
        for (int cx = -3; cx <= 2; cx++)
            for (int cz = -3; cz <= 2; cz++) world.getChunkAt(cx, cz).setForceLoaded(true);
        File marker = new File(world.getWorldFolder(), "aoibu_built");
        if (!marker.exists()) {
            build();
            try {
                marker.createNewFile();
            } catch (IOException ignored) {
            }
        }
        // the shop villager is not saved, so spawn it every start
        world.getEntities().stream().filter(e -> e.getPersistentDataContainer().has(plugin.npcKey(), PersistentDataType.STRING)).forEach(org.bukkit.entity.Entity::remove);
        Location shop = new Location(world, 0.5, Y + 1, 4.5, 180, 0);
        world.spawn(shop, Villager.class, v -> {
            v.setAI(false);
            v.setInvulnerable(true);
            v.setSilent(true);
            v.setPersistent(false);
            v.setRemoveWhenFarAway(false);
            v.customName(Msg.c("&6&lBox Shop"));
            v.setCustomNameVisible(true);
            v.getPersistentDataContainer().set(plugin.npcKey(), PersistentDataType.STRING, "boxshop");
        });
    }

    public World world() {
        return world;
    }

    private void build() {
        Build.fill(world, -R, Y - 1, -R, R, Y - 1, R, Material.BEDROCK);
        for (int x = -R; x <= R; x++)
            for (int z = -R; z <= R; z++)
                Build.set(world, x, Y, z, (x % 6 == 0 && z % 6 == 0) ? Material.SEA_LANTERN : Material.POLISHED_DEEPSLATE);
        Build.walls(world, -R - 1, Y, -R - 1, R + 1, Y + 14, R + 1, Material.DEEPSLATE_TILES);
        Build.walls(world, -R - 1, Y + 15, -R - 1, R + 1, Y + 20, R + 1, Material.BARRIER);
        Build.disc(world, 0, Y, 0, 7.5, Material.SMOOTH_QUARTZ);
        Build.disc(world, 0, Y, 0, 1.5, Material.GLOWSTONE);
        // four mines, harder ores further from spawn
        mine(-19, -19, new Material[]{Material.COAL_ORE, Material.COAL_ORE, Material.IRON_ORE, Material.STONE});
        mine(19, -19, new Material[]{Material.IRON_ORE, Material.LAPIS_ORE, Material.REDSTONE_ORE, Material.COAL_ORE});
        mine(-19, 19, new Material[]{Material.GOLD_ORE, Material.REDSTONE_ORE, Material.DIAMOND_ORE, Material.IRON_ORE});
        mine(19, 19, new Material[]{Material.DIAMOND_ORE, Material.EMERALD_ORE, Material.GOLD_ORE, Material.ANCIENT_DEBRIS});
    }

    private void mine(int cx, int cz, Material[] ores) {
        Random r = new Random(cx * 31L + cz);
        for (int x = cx - 4; x <= cx + 4; x++)
            for (int z = cz - 4; z <= cz + 4; z++)
                for (int y = Y + 1; y <= Y + 3; y++)
                    Build.set(world, x, y, z, ores[r.nextInt(ores.length)]);
    }

    public Location spawn() {
        return new Location(world, 0.5, Y + 1, 0.5, 0, 0);
    }

    public boolean inSafeZone(Location l) {
        return l.getWorld() == world && Math.hypot(l.getX(), l.getZ()) <= 8;
    }

    public void enter(Player p, boolean restored) {
        if (!restored) {
            starterKit(p);
            p.teleport(spawn());
        } else {
            p.teleport(spawn());
        }
        p.setGameMode(GameMode.SURVIVAL);
        Msg.title(p, "&6&lBoxPvP", "&7Mine ores for coins, buy gear at the shop");
    }

    public void leave(Player p) {
    }

    private void starterKit(Player p) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        inv.setHelmet(new ItemStack(Material.LEATHER_HELMET));
        inv.setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
        inv.setLeggings(new ItemStack(Material.LEATHER_LEGGINGS));
        inv.setBoots(new ItemStack(Material.LEATHER_BOOTS));
        inv.setItem(0, new ItemStack(Material.STONE_SWORD));
        inv.setItem(1, new ItemStack(Material.STONE_PICKAXE));
        inv.setItem(8, new ItemStack(Material.COOKED_BEEF, 16));
    }

    public void handleFatal(Player p) {
        Player killer = plugin.combat().lastAttacker(p);
        plugin.combat().clear(p);
        plugin.store().get(p).addStat("boxpvp", "deaths", 1);
        Location at = p.getLocation();
        for (ItemStack it : p.getInventory().getContents()) {
            if (it != null && !it.getType().isAir()) world.dropItemNaturally(at, it);
        }
        if (killer != null && plugin.realms().is(killer, Realm.BOXPVP)) {
            PlayerData kd = plugin.store().get(killer);
            kd.addStat("boxpvp", "kills", 1);
            int coins = plugin.getConfig().getInt("coins.boxpvp-kill", 15);
            kd.addCoins(coins);
            Msg.bar(killer, "&a+" + coins + " coins &7(kill)");
            for (Player o : world.getPlayers()) Msg.raw(o, "&6⚔ &f" + p.getName() + " &7was killed by &f" + killer.getName());
        }
        PlayerUtil.reset(p, GameMode.SURVIVAL);
        starterKit(p);
        p.teleport(spawn());
        Msg.title(p, "&c&lYOU DIED", "&7Your items dropped where you died");
    }

    public void onBreak(BlockBreakEvent e) {
        Block b = e.getBlock();
        Player p = e.getPlayer();
        Integer value = VALUE.get(b.getType());
        if (value == null && b.getType() != Material.STONE) {
            e.setCancelled(true);
            return;
        }
        e.setDropItems(false);
        e.setExpToDrop(0);
        if (value != null && !toolOk(p, b.getType())) {
            e.setCancelled(true);
            Msg.bar(p, "&cYou need a better pickaxe for this ore.");
            return;
        }
        Material original = b.getType();
        int coins = value == null ? 0 : value;
        if (coins > 0) {
            plugin.store().get(p).addCoins(coins);
            Msg.bar(p, "&6+" + coins + " coins &7(" + plugin.store().get(p).coins() + ")");
            Msg.sound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.6f);
        }
        Bukkit.getScheduler().runTask(plugin, () -> b.setType(Material.BEDROCK));
        Bukkit.getScheduler().runTaskLater(plugin, () -> b.setType(original), 20L * 20);
    }

    private boolean toolOk(Player p, Material ore) {
        String tool = p.getInventory().getItemInMainHand().getType().name();
        int tier = tool.startsWith("NETHERITE_PICKAXE") ? 4 : tool.startsWith("DIAMOND_PICKAXE") ? 3
                : tool.startsWith("IRON_PICKAXE") ? 2 : tool.startsWith("STONE_PICKAXE") ? 1 : tool.endsWith("_PICKAXE") ? 0 : -1;
        int need = switch (ore) {
            case COAL_ORE -> 0;
            case IRON_ORE, LAPIS_ORE -> 1;
            case GOLD_ORE, REDSTONE_ORE, DIAMOND_ORE, EMERALD_ORE -> 2;
            case ANCIENT_DEBRIS -> 3;
            default -> 0;
        };
        return tier >= need;
    }

    private record Offer(ItemStack icon, int price, ItemStack[] items) {}

    private static ItemStack[] set(Material h, Material c, Material l, Material b, int prot) {
        return new ItemStack[]{
                new ItemBuilder(h).enchant(Enchantment.PROTECTION, prot).build(),
                new ItemBuilder(c).enchant(Enchantment.PROTECTION, prot).build(),
                new ItemBuilder(l).enchant(Enchantment.PROTECTION, prot).build(),
                new ItemBuilder(b).enchant(Enchantment.PROTECTION, prot).build()};
    }

    public void openShop(Player p) {
        List<Offer> offers = new ArrayList<>();
        offers.add(new Offer(new ItemBuilder(Material.IRON_PICKAXE).name("&fIron Pickaxe").build(), 40, new ItemStack[]{new ItemStack(Material.IRON_PICKAXE)}));
        offers.add(new Offer(new ItemBuilder(Material.DIAMOND_PICKAXE).name("&bDiamond Pickaxe &7(Eff II)").build(), 200, new ItemStack[]{new ItemBuilder(Material.DIAMOND_PICKAXE).enchant(Enchantment.EFFICIENCY, 2).build()}));
        offers.add(new Offer(new ItemBuilder(Material.NETHERITE_PICKAXE).name("&5Netherite Pickaxe &7(Eff V)").build(), 1200, new ItemStack[]{new ItemBuilder(Material.NETHERITE_PICKAXE).enchant(Enchantment.EFFICIENCY, 5).enchant(Enchantment.UNBREAKING, 3).build()}));
        offers.add(new Offer(new ItemBuilder(Material.IRON_SWORD).name("&fIron Sword").build(), 60, new ItemStack[]{new ItemStack(Material.IRON_SWORD)}));
        offers.add(new Offer(new ItemBuilder(Material.DIAMOND_SWORD).name("&bDiamond Sword").build(), 250, new ItemStack[]{new ItemStack(Material.DIAMOND_SWORD)}));
        offers.add(new Offer(new ItemBuilder(Material.DIAMOND_SWORD).name("&bDiamond Sword &7(Sharp III)").glow().build(), 700, new ItemStack[]{new ItemBuilder(Material.DIAMOND_SWORD).enchant(Enchantment.SHARPNESS, 3).build()}));
        offers.add(new Offer(new ItemBuilder(Material.NETHERITE_SWORD).name("&5Netherite Sword &7(Sharp V)").glow().build(), 2500, new ItemStack[]{new ItemBuilder(Material.NETHERITE_SWORD).enchant(Enchantment.SHARPNESS, 5).enchant(Enchantment.UNBREAKING, 3).build()}));
        offers.add(new Offer(new ItemBuilder(Material.IRON_CHESTPLATE).name("&fIron Armor Set").build(), 150, set(Material.IRON_HELMET, Material.IRON_CHESTPLATE, Material.IRON_LEGGINGS, Material.IRON_BOOTS, 0)));
        offers.add(new Offer(new ItemBuilder(Material.DIAMOND_CHESTPLATE).name("&bDiamond Armor Set").build(), 600, set(Material.DIAMOND_HELMET, Material.DIAMOND_CHESTPLATE, Material.DIAMOND_LEGGINGS, Material.DIAMOND_BOOTS, 0)));
        offers.add(new Offer(new ItemBuilder(Material.DIAMOND_CHESTPLATE).name("&bDiamond Set &7(Prot III)").glow().build(), 1500, set(Material.DIAMOND_HELMET, Material.DIAMOND_CHESTPLATE, Material.DIAMOND_LEGGINGS, Material.DIAMOND_BOOTS, 3)));
        offers.add(new Offer(new ItemBuilder(Material.NETHERITE_CHESTPLATE).name("&5Netherite Set &7(Prot IV)").glow().build(), 5000, set(Material.NETHERITE_HELMET, Material.NETHERITE_CHESTPLATE, Material.NETHERITE_LEGGINGS, Material.NETHERITE_BOOTS, 4)));
        offers.add(new Offer(new ItemBuilder(Material.BOW).name("&fBow + 32 Arrows").build(), 80, new ItemStack[]{new ItemStack(Material.BOW), new ItemStack(Material.ARROW, 32)}));
        offers.add(new Offer(new ItemBuilder(Material.GOLDEN_APPLE).name("&6Golden Apple").build(), 15, new ItemStack[]{new ItemStack(Material.GOLDEN_APPLE)}));
        offers.add(new Offer(new ItemBuilder(Material.GOLDEN_APPLE, 8).name("&6Golden Apples x8").build(), 110, new ItemStack[]{new ItemStack(Material.GOLDEN_APPLE, 8)}));
        offers.add(new Offer(new ItemBuilder(Material.ENCHANTED_GOLDEN_APPLE).name("&dEnchanted Golden Apple").build(), 600, new ItemStack[]{new ItemStack(Material.ENCHANTED_GOLDEN_APPLE)}));
        offers.add(new Offer(new ItemBuilder(Material.ENDER_PEARL, 4).name("&3Ender Pearls x4").build(), 60, new ItemStack[]{new ItemStack(Material.ENDER_PEARL, 4)}));
        offers.add(new Offer(new ItemBuilder(Material.COOKED_BEEF, 32).name("&fSteak x32").build(), 10, new ItemStack[]{new ItemStack(Material.COOKED_BEEF, 32)}));
        offers.add(new Offer(new ItemBuilder(Material.TOTEM_OF_UNDYING).name("&eTotem of Undying").build(), 1500, new ItemStack[]{new ItemStack(Material.TOTEM_OF_UNDYING)}));

        Menu m = new Menu("&8Box Shop &7- &6" + plugin.store().get(p).coins() + " coins", 6);
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
        for (int i = 0; i < offers.size() && i < slots.length; i++) {
            Offer o = offers.get(i);
            ItemStack icon = o.icon().clone();
            var meta = icon.getItemMeta();
            meta.lore(List.of(Msg.c("&7Price: &6" + o.price() + " coins"), Msg.c(""), Msg.c("&eClick to buy")));
            icon.setItemMeta(meta);
            m.set(slots[i], icon, pl -> {
                PlayerData d = plugin.store().get(pl);
                if (!d.takeCoins(o.price())) {
                    Msg.bar(pl, "&cYou need " + (o.price() - d.coins()) + " more coins.");
                    Msg.sound(pl, Sound.ENTITY_VILLAGER_NO, 1f);
                    return;
                }
                for (ItemStack it : o.items()) PlayerUtil.give(pl, it.clone());
                Msg.sound(pl, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.5f);
                openShop(pl);
            });
        }
        m.set(49, new ItemBuilder(Material.GOLD_NUGGET).name("&6Coins: " + plugin.store().get(p).coins())
                .lore("&7Mine ores: coal 1, iron 2, gold 4,", "&7diamond 8, emerald 12, debris 25", "&7Kills give 15 coins").build(), null);
        m.fill().open(p);
    }

    public List<String> sidebar(Player p) {
        PlayerData d = plugin.store().get(p);
        return List.of("&7Mine, upgrade, fight", " ",
                "&fCoins: &6" + d.coins(),
                "&fKills: &a" + d.stat("boxpvp", "kills"),
                "&fDeaths: &c" + d.stat("boxpvp", "deaths"),
                "  ", "&fPlayers: &a" + world.getPlayers().size(), "   ", plugin.ipLine());
    }
}
