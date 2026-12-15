package net.aoibu.core.game;

import net.aoibu.core.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** SkyWars chest loot. tier 0 = island, 1 = middle islands, 2 = centre. */
public final class Loot {
    private Loot() {}

    public static void fill(Inventory inv, int tier, Random r) {
        inv.clear();
        List<ItemStack> items = new ArrayList<>();
        // something to fight with
        items.add(pick(r, tier == 0
                ? new ItemStack[]{new ItemStack(Material.STONE_SWORD), new ItemStack(Material.STONE_SWORD), new ItemStack(Material.IRON_SWORD), new ItemStack(Material.STONE_AXE)}
                : tier == 1
                ? new ItemStack[]{new ItemStack(Material.IRON_SWORD), new ItemStack(Material.IRON_SWORD), new ItemBuilder(Material.STONE_SWORD).enchant(Enchantment.SHARPNESS, 1).build()}
                : new ItemStack[]{new ItemStack(Material.DIAMOND_SWORD), new ItemBuilder(Material.IRON_SWORD).enchant(Enchantment.SHARPNESS, 2).build(), new ItemBuilder(Material.DIAMOND_SWORD).enchant(Enchantment.SHARPNESS, 1).build()}));
        // armour
        Material[][] armour = {
                {Material.CHAINMAIL_HELMET, Material.CHAINMAIL_CHESTPLATE, Material.CHAINMAIL_LEGGINGS, Material.CHAINMAIL_BOOTS,
                        Material.IRON_HELMET, Material.IRON_BOOTS, Material.GOLDEN_CHESTPLATE},
                {Material.IRON_HELMET, Material.IRON_CHESTPLATE, Material.IRON_LEGGINGS, Material.IRON_BOOTS, Material.DIAMOND_HELMET, Material.DIAMOND_BOOTS},
                {Material.DIAMOND_HELMET, Material.DIAMOND_CHESTPLATE, Material.DIAMOND_LEGGINGS, Material.DIAMOND_BOOTS}};
        int pieces = 1 + r.nextInt(2) + (tier == 2 ? 1 : 0);
        for (int i = 0; i < pieces; i++) {
            Material m = armour[tier][r.nextInt(armour[tier].length)];
            ItemBuilder b = new ItemBuilder(m);
            if (tier == 2 && r.nextInt(3) == 0) b.enchant(Enchantment.PROTECTION, 1 + r.nextInt(2));
            items.add(b.build());
        }
        // blocks & food
        items.add(new ItemStack(r.nextBoolean() ? Material.STONE : Material.OAK_PLANKS, 16 + r.nextInt(3) * 16));
        if (r.nextBoolean()) items.add(new ItemStack(Material.COBBLESTONE, 16 + r.nextInt(17)));
        items.add(new ItemStack(r.nextBoolean() ? Material.COOKED_BEEF : Material.BAKED_POTATO, 3 + r.nextInt(6)));
        // extras
        ItemStack[] extras = {
                new ItemStack(Material.BOW), new ItemStack(Material.ARROW, 8 + r.nextInt(9)),
                new ItemStack(Material.SNOWBALL, 8), new ItemStack(Material.EGG, 8),
                new ItemStack(Material.GOLDEN_APPLE, 1 + (tier > 0 ? r.nextInt(2) : 0)),
                new ItemStack(Material.ENDER_PEARL), new ItemStack(Material.WATER_BUCKET), new ItemStack(Material.LAVA_BUCKET),
                new ItemStack(Material.IRON_PICKAXE), new ItemStack(Material.IRON_AXE), new ItemStack(Material.FISHING_ROD),
                new ItemStack(Material.COBWEB, 4), new ItemStack(Material.TNT, 2), new ItemStack(Material.FLINT_AND_STEEL),
                new ItemStack(Material.SHIELD)};
        int extraCount = 2 + r.nextInt(3) + tier;
        for (int i = 0; i < extraCount; i++) items.add(extras[r.nextInt(extras.length)].clone());
        if (tier == 2) {
            items.add(new ItemBuilder(Material.BOW).enchant(Enchantment.POWER, 1 + r.nextInt(2)).build());
            items.add(new ItemStack(Material.ENDER_PEARL, 2));
            items.add(new ItemStack(Material.GOLDEN_APPLE, 2));
        }
        // random slots
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inv.getSize(); i++) slots.add(i);
        java.util.Collections.shuffle(slots, r);
        for (int i = 0; i < items.size() && i < slots.size(); i++) inv.setItem(slots.get(i), items.get(i));
    }

    private static ItemStack pick(Random r, ItemStack[] options) {
        return options[r.nextInt(options.length)].clone();
    }
}
