package net.aoibu.core.game.team;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.game.map.MapKit;
import net.aoibu.core.game.map.Theme;
import net.aoibu.core.game.GameType;
import net.aoibu.core.util.Build;
import net.aoibu.core.util.ItemBuilder;
import net.aoibu.core.util.Menu;
import net.aoibu.core.util.Msg;
import net.aoibu.core.util.PlayerUtil;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BedWarsGame extends TeamGame {
    private static final Material[] RESOURCES = {Material.IRON_INGOT, Material.GOLD_INGOT, Material.DIAMOND, Material.EMERALD};
    private final Map<UUID, Integer> armorTier = new HashMap<>();
    private final List<Generator> diamonds = new ArrayList<>();
    private final List<Generator> emeralds = new ArrayList<>();

    public BedWarsGame(AoibuCore plugin, int id) {
        super(plugin, GameType.BEDWARS, id);
    }

    @Override
    protected String coreName() {
        return "Bed";
    }

    @Override
    protected void buildTeamIsland(GameTeam t, int cx, int cz, BlockFace out, BlockFace right) {
        int ox = out.getModX(), oz = out.getModZ(), rx = right.getModX(), rz = right.getModZ();
        // bed behind the spawn, head pointing away from the middle
        t.core.add(Build.bed(world, cx + ox * 4, Y + 1, cz + oz * 4, out, t.bed));
        t.core.add(world.getBlockAt(cx + ox * 5, Y + 1, cz + oz * 5));
        // forge: iron + gold
        int fx = cx + rx * 5, fz = cz + rz * 5;
        Generator iron = generator(fx, fz, Material.IRON_BLOCK, Material.IRON_INGOT, "&fIron", 1, 48, false, 0, 30, 20, 12, 8);
        Generator gold = new Generator(at(fx, Y + 1, fz), Material.GOLD_INGOT, "&6Gold", 1, 12, false, 0, 160, 120, 80, 60);
        generators.add(gold);
        t.forge.add(iron);
        t.forge.add(gold);
        // villagers
        MapKit.stall(world, fx, Y + 1, fz, 4, theme, t.wool, Material.WHITE_WOOL);
        MapKit.arch(world, cx + ox * 7, Y + 1, cz + oz * 7, rx, rz, 2, 5, theme, MapKit.concrete(t.wool));
        MapKit.stall(world, cx - rx * 5 + ox, Y + 1, cz - rz * 5 + oz, 4, theme, Material.LIME_WOOL, Material.WHITE_WOOL);
        shopNpc(cx - rx * 5, cz - rz * 5, "&a&lItem Shop", "shop", t.spawn);
        shopNpc(cx - rx * 5 + ox * 2, cz - rz * 5 + oz * 2, "&b&lTeam Upgrades", "upgrades", t.spawn);
    }

    @Override
    protected void buildMiddle() {
        Theme t = theme;
        int[][] diag = {{26, 26}, {-26, 26}, {26, -26}, {-26, -26}};
        for (int[] d : diag) {
            MapKit.island(world, d[0], Y, d[1], 5.5, t, random);
            MapKit.pad(world, d[0], Y, d[1], 2, t);
            diamonds.add(generator(d[0], d[1], Material.DIAMOND_BLOCK, Material.DIAMOND, "&b&lDiamond", 1, 4, true, 0, 600, 460, 300));
            for (int sx : new int[]{-2, 2})
                for (int sz : new int[]{-2, 2}) MapKit.pillar(world, d[0] + sx, Y + 1, d[1] + sz, 3, t);
            MapKit.crystal(world, d[0], Y + 8, d[1], Material.LIGHT_BLUE_STAINED_GLASS, Material.DIAMOND_BLOCK);
            MapKit.scatter(world, d[0], Y, d[1], 5.5, t, random, 0.3);
        }
        MapKit.island(world, 0, Y, 0, 14, t, random);
        MapKit.plaza(world, 0, Y, 0, 7.5, t);
        emeralds.add(generator(2, 0, Material.EMERALD_BLOCK, Material.EMERALD, "&2&lEmerald", 1, 2, true, 0, 1300, 1000, 600));
        emeralds.add(generator(-2, 0, Material.EMERALD_BLOCK, Material.EMERALD, "&2&lEmerald", 1, 2, true, 0, 1300, 1000, 600));
        MapKit.temple(world, 0, Y + 1, 0, 6, 6, 8, t, false);
        MapKit.crystal(world, 0, Y + 12, 0, Material.LIME_STAINED_GLASS, Material.EMERALD_BLOCK);
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(45 + 90 * i);
            MapKit.tree(world, (int) Math.round(Math.cos(a) * 11), Y + 1, (int) Math.round(Math.sin(a) * 11), t, random);
            double b = Math.toRadians(90 * i + 20);
            MapKit.lamp(world, (int) Math.round(Math.cos(b) * 9), Y + 1, (int) Math.round(Math.sin(b) * 9), t, 3);
        }
        MapKit.scatter(world, 0, Y, 0, 14, t, random, 0.3);
    }

    @Override
    protected void onSecond() {
        if (elapsed == 6 * 60) upgrade(diamonds, "&bDiamond generators are now &eLevel II");
        if (elapsed == 12 * 60) upgrade(emeralds, "&2Emerald generators are now &eLevel II");
        if (elapsed == 18 * 60) upgrade(diamonds, "&bDiamond generators are now &eLevel III");
        if (elapsed == 22 * 60) upgrade(emeralds, "&2Emerald generators are now &eLevel III");
    }

    private void upgrade(List<Generator> gens, String msg) {
        for (Generator g : gens) if (g.level < g.maxLevel()) g.level++;
        broadcast(msg);
    }

    @Override
    protected void giveKit(Player p, GameTeam t) {
        PlayerInventory inv = p.getInventory();
        inv.setItem(0, new ItemBuilder(Material.WOODEN_SWORD).unbreakable().build());
        equipArmor(p, t);
    }

    private void equipArmor(Player p, GameTeam t) {
        int tier = armorTier.getOrDefault(p.getUniqueId(), 0);
        PlayerInventory inv = p.getInventory();
        inv.setHelmet(new ItemBuilder(Material.LEATHER_HELMET).color(t.armor).unbreakable().build());
        inv.setChestplate(new ItemBuilder(Material.LEATHER_CHESTPLATE).color(t.armor).unbreakable().build());
        Material legs = switch (tier) {
            case 1 -> Material.CHAINMAIL_LEGGINGS;
            case 2 -> Material.IRON_LEGGINGS;
            case 3 -> Material.DIAMOND_LEGGINGS;
            default -> Material.LEATHER_LEGGINGS;
        };
        Material boots = switch (tier) {
            case 1 -> Material.CHAINMAIL_BOOTS;
            case 2 -> Material.IRON_BOOTS;
            case 3 -> Material.DIAMOND_BOOTS;
            default -> Material.LEATHER_BOOTS;
        };
        inv.setLeggings(new ItemBuilder(legs).color(t.armor).unbreakable().build());
        inv.setBoots(new ItemBuilder(boots).color(t.armor).unbreakable().build());
    }

    private ShopItem armor(int tier, Material icon, String name, Material cur, int price) {
        return new ShopItem(new ItemBuilder(icon).name(name).lore("&7Permanent: you keep it when you die").build(), cur, price, (p, t) -> {
            if (armorTier.getOrDefault(p.getUniqueId(), 0) >= tier) {
                Msg.bar(p, "&cYou already have this armor or better.");
                return false;
            }
            armorTier.put(p.getUniqueId(), tier);
            equipArmor(p, t);
            return true;
        });
    }

    @Override
    protected List<ShopItem> shop(GameTeam t) {
        List<ShopItem> l = new ArrayList<>();
        Material I = Material.IRON_INGOT, G = Material.GOLD_INGOT, E = Material.EMERALD;
        // blocks
        l.add(item(new ItemStack(t.wool, 16), I, 4));
        l.add(item(new ItemStack(Material.OAK_PLANKS, 16), G, 4));
        l.add(item(new ItemStack(Material.END_STONE, 12), I, 24));
        l.add(item(new ItemStack(Material.LADDER, 8), I, 4));
        l.add(item(new ItemStack(t.glass, 4), I, 12));
        l.add(item(new ItemStack(Material.OBSIDIAN, 4), E, 4));
        l.add(item(new ItemStack(Material.WATER_BUCKET), G, 3));
        // weapons
        l.add(sword(Material.STONE_SWORD, "&fStone Sword", I, 10));
        l.add(sword(Material.IRON_SWORD, "&fIron Sword", G, 7));
        l.add(sword(Material.DIAMOND_SWORD, "&bDiamond Sword", E, 4));
        l.add(item(new ItemBuilder(Material.STICK).name("&eKnockback Stick").enchant(Enchantment.KNOCKBACK, 1).build(), G, 5));
        l.add(item(new ItemBuilder(Material.BOW).name("&fBow").unbreakable().build(), G, 12));
        l.add(item(new ItemBuilder(Material.BOW).name("&fBow (Power I)").enchant(Enchantment.POWER, 1).unbreakable().build(), G, 20));
        l.add(item(new ItemStack(Material.ARROW, 8), G, 2));
        // armour
        l.add(armor(1, Material.CHAINMAIL_BOOTS, "&fChainmail Armor", I, 24));
        l.add(armor(2, Material.IRON_BOOTS, "&fIron Armor", G, 12));
        l.add(armor(3, Material.DIAMOND_BOOTS, "&bDiamond Armor", E, 6));
        // tools
        l.add(item(new ItemBuilder(Material.WOODEN_PICKAXE).enchant(Enchantment.EFFICIENCY, 1).unbreakable().build(), I, 10));
        l.add(item(new ItemBuilder(Material.IRON_PICKAXE).enchant(Enchantment.EFFICIENCY, 2).unbreakable().build(), G, 3));
        l.add(item(new ItemBuilder(Material.DIAMOND_PICKAXE).enchant(Enchantment.EFFICIENCY, 3).unbreakable().build(), G, 6));
        l.add(item(new ItemBuilder(Material.IRON_AXE).enchant(Enchantment.EFFICIENCY, 1).unbreakable().build(), G, 3));
        l.add(item(new ItemBuilder(Material.SHEARS).unbreakable().build(), I, 20));
        // utility
        l.add(item(new ItemStack(Material.GOLDEN_APPLE), G, 3));
        l.add(item(new ItemBuilder(Material.FIRE_CHARGE).name("&6Fireball &7(right click)").build(), I, 40));
        l.add(item(new ItemBuilder(Material.TNT).name("&cTNT &7(lights itself)").build(), G, 4));
        l.add(item(new ItemStack(Material.ENDER_PEARL), E, 4));
        return l;
    }

    @Override
    protected void openUpgrades(Player p, GameTeam t) {
        Menu m = new Menu("&8Team Upgrades", 3);
        upgradeButton(m, 10, p, t, "sharp", Material.IRON_SWORD, "&eSharpened Swords", "Sharpness I on all swords", new int[]{4});
        upgradeButton(m, 12, p, t, "prot", Material.IRON_CHESTPLATE, "&eReinforced Armor", "Protection on your armor", new int[]{2, 4, 8, 16});
        upgradeButton(m, 14, p, t, "haste", Material.GOLDEN_PICKAXE, "&eManiac Miner", "Haste for your team", new int[]{2, 4});
        upgradeButton(m, 16, p, t, "forge", Material.FURNACE, "&eIron Forge", "Faster iron and gold", new int[]{2, 4, 6});
        m.fill().open(p);
    }

    private void upgradeButton(Menu m, int slot, Player viewer, GameTeam t, String key, Material icon, String name, String desc, int[] costs) {
        int lvl = t.upgrade(key);
        List<String> lore = new ArrayList<>();
        lore.add("&7" + desc);
        lore.add(" ");
        for (int i = 0; i < costs.length; i++) {
            lore.add((lvl > i ? "&a✔ " : "&7• ") + "Level " + (i + 1) + ": &b" + costs[i] + " Diamonds");
        }
        lore.add(" ");
        lore.add(lvl >= costs.length ? "&aMaxed!" : "&eClick to buy");
        m.set(slot, new ItemBuilder(icon).name(name + (lvl > 0 ? " &7(" + lvl + ")" : "")).lore(lore).build(), p -> {
            int cur = t.upgrade(key);
            if (cur >= costs.length || !isAlive(p)) return;
            if (!PlayerUtil.take(p, Material.DIAMOND, costs[cur])) {
                Msg.bar(p, "&cYou need " + costs[cur] + " diamonds.");
                Msg.sound(p, Sound.ENTITY_VILLAGER_NO, 1f);
                return;
            }
            t.upgrades.put(key, cur + 1);
            if (key.equals("forge")) for (Generator g : t.forge) if (g.level < g.maxLevel()) g.level++;
            for (UUID u : t.members) {
                Player mem = org.bukkit.Bukkit.getPlayer(u);
                if (mem != null) Msg.send(mem, nameOf(p) + " &abought &e" + Msg.strip(name) + " " + (cur + 1));
            }
            Msg.sound(p, Sound.BLOCK_ANVIL_USE, 1.5f);
            openUpgrades(p, t);
        });
    }

    @Override
    protected void handleLoot(Player victim, Player killer, boolean voidDeath) {
        transferResources(victim, killer, RESOURCES);
    }
}
