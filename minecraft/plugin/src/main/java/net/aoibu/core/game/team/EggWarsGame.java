package net.aoibu.core.game.team;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.game.map.MapKit;
import net.aoibu.core.game.map.Theme;
import net.aoibu.core.game.GameState;
import net.aoibu.core.game.GameType;
import net.aoibu.core.util.Build;
import net.aoibu.core.util.ItemBuilder;
import net.aoibu.core.util.Menu;
import net.aoibu.core.util.Msg;
import net.aoibu.core.util.PlayerUtil;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;

public class EggWarsGame extends TeamGame {
    private static final Material[] RESOURCES = {Material.IRON_INGOT, Material.GOLD_INGOT, Material.DIAMOND};

    public EggWarsGame(AoibuCore plugin, int id) {
        super(plugin, GameType.EGGWARS, id);
    }

    @Override
    protected String coreName() {
        return "Egg";
    }

    @Override
    protected boolean showUpgradeHints() {
        return true;
    }

    @Override
    public boolean hunger() {
        return true;
    }

    @Override
    protected void buildTeamIsland(GameTeam t, int cx, int cz, BlockFace out, BlockFace right) {
        int ox = out.getModX(), oz = out.getModZ(), rx = right.getModX(), rz = right.getModZ();
        int ex = cx + ox * 5, ez = cz + oz * 5;
        Build.set(world, ex, Y + 1, ez, Material.OBSIDIAN);
        for (int sx : new int[]{-1, 1})
            for (int sz : new int[]{-1, 1}) MapKit.pillar(world, ex + sx, Y + 1, ez + sz, 4, theme);
        for (int sx = -1; sx <= 1; sx++)
            for (int sz = -1; sz <= 1; sz++) MapKit.set(world, ex + sx, Y + 5, ez + sz, MapKit.concrete(t.wool));
        MapKit.set(world, ex, Y + 6, ez, theme.light);
        Build.set(world, ex, Y + 2, ez, Material.DRAGON_EGG);
        t.core.add(world.getBlockAt(ex, Y + 2, ez));
        generator(cx + rx * 5, cz + rz * 5, Material.IRON_BLOCK, Material.IRON_INGOT, "&fIron", 1, 48, true, 0, 40, 24, 12);
        generator(cx + rx * 5 + ox * 2, cz + rz * 5 + oz * 2, Material.GOLD_BLOCK, Material.GOLD_INGOT, "&6Gold", 0, 16, true, 0, 160, 100, 60);
        MapKit.stall(world, cx + rx * 5 + ox, Y + 1, cz + rz * 5 + oz, 5, theme, t.wool, Material.WHITE_WOOL);
        MapKit.stall(world, cx - rx * 5, Y + 1, cz - rz * 5, 4, theme, Material.LIME_WOOL, Material.WHITE_WOOL);
        shopNpc(cx - rx * 5, cz - rz * 5, "&a&lShop", "shop", t.spawn);
    }

    @Override
    protected void buildMiddle() {
        Theme t = theme;
        int[][] diag = {{24, 24}, {-24, 24}, {24, -24}, {-24, -24}};
        for (int[] d : diag) {
            MapKit.island(world, d[0], Y, d[1], 5.5, t, random);
            MapKit.pad(world, d[0], Y, d[1], 2, t);
            generator(d[0], d[1], Material.GOLD_BLOCK, Material.GOLD_INGOT, "&6Gold", 1, 16, true, 0, 160, 100, 60);
            MapKit.ruin(world, d[0] + 3, Y + 1, d[1] - 2, t, random);
            MapKit.ruin(world, d[0] - 2, Y + 1, d[1] + 3, t, random);
            MapKit.crystal(world, d[0], Y + 8, d[1], Material.YELLOW_STAINED_GLASS, Material.GOLD_BLOCK);
            MapKit.scatter(world, d[0], Y, d[1], 5.5, t, random, 0.3);
        }
        MapKit.island(world, 0, Y, 0, 14, t, random);
        MapKit.plaza(world, 0, Y, 0, 7.5, t);
        generator(2, 0, Material.DIAMOND_BLOCK, Material.DIAMOND, "&b&lDiamond", 1, 6, true, 0, 600, 400, 240);
        generator(-2, 0, Material.DIAMOND_BLOCK, Material.DIAMOND, "&b&lDiamond", 1, 6, true, 0, 600, 400, 240);
        MapKit.temple(world, 0, Y + 1, 0, 6, 6, 8, t, false);
        MapKit.crystal(world, 0, Y + 12, 0, Material.LIGHT_BLUE_STAINED_GLASS, Material.DIAMOND_BLOCK);
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(90 * i);
            MapKit.tree(world, (int) Math.round(Math.cos(a) * 11), Y + 1, (int) Math.round(Math.sin(a) * 11), t, random);
            double b = Math.toRadians(90 * i + 45);
            MapKit.lamp(world, (int) Math.round(Math.cos(b) * 9), Y + 1, (int) Math.round(Math.sin(b) * 9), t, 3);
        }
        MapKit.scatter(world, 0, Y, 0, 14, t, random, 0.3);
    }

    @Override
    protected void giveKit(Player p, GameTeam t) {
        PlayerInventory inv = p.getInventory();
        inv.setItem(0, new ItemBuilder(Material.WOODEN_SWORD).unbreakable().build());
        inv.setHelmet(new ItemBuilder(Material.LEATHER_HELMET).color(t.armor).unbreakable().build());
        inv.setChestplate(new ItemBuilder(Material.LEATHER_CHESTPLATE).color(t.armor).unbreakable().build());
        inv.setLeggings(new ItemBuilder(Material.LEATHER_LEGGINGS).color(t.armor).unbreakable().build());
        inv.setBoots(new ItemBuilder(Material.LEATHER_BOOTS).color(t.armor).unbreakable().build());
    }

    private ShopItem armorSet(String name, Material icon, Material h, Material c, Material l, Material b, Material cur, int price) {
        return new ShopItem(new ItemBuilder(icon).name(name).lore("&7Equips a full set").build(), cur, price, (p, t) -> {
            PlayerInventory inv = p.getInventory();
            inv.setHelmet(new ItemStack(h));
            inv.setChestplate(new ItemStack(c));
            inv.setLeggings(new ItemStack(l));
            inv.setBoots(new ItemStack(b));
            return true;
        });
    }

    @Override
    protected List<ShopItem> shop(GameTeam t) {
        List<ShopItem> l = new ArrayList<>();
        Material I = Material.IRON_INGOT, G = Material.GOLD_INGOT, D = Material.DIAMOND;
        l.add(item(new ItemStack(t.wool, 16), I, 4));
        l.add(item(new ItemStack(Material.SANDSTONE, 16), I, 6));
        l.add(item(new ItemStack(Material.END_STONE, 8), G, 4));
        l.add(item(new ItemStack(Material.OBSIDIAN, 2), D, 3));
        l.add(item(new ItemStack(Material.LADDER, 8), I, 4));
        l.add(sword(Material.STONE_SWORD, "&fStone Sword", I, 8));
        l.add(sword(Material.IRON_SWORD, "&fIron Sword", G, 6));
        l.add(sword(Material.DIAMOND_SWORD, "&bDiamond Sword", D, 4));
        l.add(item(new ItemBuilder(Material.STICK).name("&eKnockback Stick").enchant(Enchantment.KNOCKBACK, 1).build(), G, 5));
        l.add(item(new ItemStack(Material.BOW), G, 10));
        l.add(item(new ItemStack(Material.ARROW, 8), G, 3));
        l.add(armorSet("&fChainmail Set", Material.CHAINMAIL_CHESTPLATE, Material.CHAINMAIL_HELMET, Material.CHAINMAIL_CHESTPLATE, Material.CHAINMAIL_LEGGINGS, Material.CHAINMAIL_BOOTS, I, 24));
        l.add(armorSet("&fIron Set", Material.IRON_CHESTPLATE, Material.IRON_HELMET, Material.IRON_CHESTPLATE, Material.IRON_LEGGINGS, Material.IRON_BOOTS, G, 16));
        l.add(armorSet("&bDiamond Set", Material.DIAMOND_CHESTPLATE, Material.DIAMOND_HELMET, Material.DIAMOND_CHESTPLATE, Material.DIAMOND_LEGGINGS, Material.DIAMOND_BOOTS, D, 8));
        l.add(item(new ItemStack(Material.STONE_PICKAXE), I, 6));
        l.add(item(new ItemBuilder(Material.IRON_PICKAXE).enchant(Enchantment.EFFICIENCY, 1).build(), G, 4));
        l.add(item(new ItemBuilder(Material.DIAMOND_PICKAXE).enchant(Enchantment.EFFICIENCY, 2).build(), D, 3));
        l.add(item(new ItemStack(Material.COOKED_BEEF, 4), I, 4));
        l.add(item(new ItemStack(Material.GOLDEN_APPLE), G, 4));
        l.add(item(new ItemBuilder(Material.FIRE_CHARGE).name("&6Fireball &7(right click)").build(), I, 32));
        l.add(item(new ItemBuilder(Material.TNT).name("&cTNT &7(lights itself)").build(), G, 5));
        l.add(item(new ItemStack(Material.ENDER_PEARL), D, 4));
        return l;
    }

    @Override
    public void onInteract(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b != null && b.getType() == Material.DRAGON_EGG) {
            e.setCancelled(true);
            if (e.getHand() != EquipmentSlot.HAND || state != GameState.INGAME) return;
            GameTeam owner = coreOwner(b);
            if (owner != null) breakCore(e.getPlayer(), owner);
            return;
        }
        if (b != null && e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getHand() == EquipmentSlot.HAND) {
            Generator g = generatorBases.get(Build.key(b));
            if (g != null) {
                e.setCancelled(true);
                if (state == GameState.INGAME && isAlive(e.getPlayer())) openGenerator(e.getPlayer(), g);
                return;
            }
        }
        super.onInteract(e);
    }

    /** {material, amount} needed to reach the given level. */
    private Object[] cost(Generator g, int target) {
        return switch (g.item) {
            case IRON_INGOT -> target == 2 ? new Object[]{Material.IRON_INGOT, 20} : new Object[]{Material.GOLD_INGOT, 10};
            case GOLD_INGOT -> target == 1 ? new Object[]{Material.IRON_INGOT, 20} : target == 2 ? new Object[]{Material.GOLD_INGOT, 10} : new Object[]{Material.GOLD_INGOT, 24};
            default -> target == 2 ? new Object[]{Material.DIAMOND, 5} : new Object[]{Material.DIAMOND, 10};
        };
    }

    private void openGenerator(Player p, Generator g) {
        Menu m = new Menu("&8Generator upgrade", 3);
        if (g.level >= g.maxLevel()) {
            m.set(13, new ItemBuilder(Material.NETHER_STAR).name(g.label + " &aMAX LEVEL").build(), null);
        } else {
            Object[] c = cost(g, g.level + 1);
            Material cur = (Material) c[0];
            int price = (Integer) c[1];
            m.set(13, new ItemBuilder(Material.EXPERIENCE_BOTTLE).name("&aUpgrade " + g.label + " &7to level " + (g.level + 1))
                    .lore("&7Current level: &e" + g.level, "&7Cost: " + PlayerUtil.money(cur) + " x" + price, "", "&eClick to upgrade").build(), pl -> {
                if (g.level >= g.maxLevel()) return;
                if (!PlayerUtil.take(pl, cur, price)) {
                    Msg.bar(pl, "&cYou need " + price + " " + Msg.strip(PlayerUtil.money(cur)));
                    Msg.sound(pl, Sound.ENTITY_VILLAGER_NO, 1f);
                    return;
                }
                g.level++;
                Msg.sound(pl, Sound.BLOCK_ANVIL_USE, 1.4f);
                broadcast(nameOf(pl) + " &7upgraded a " + g.label + " &7generator to level &e" + g.level);
                pl.closeInventory();
            });
        }
        m.fill().open(p);
    }

    @Override
    protected void handleLoot(Player victim, Player killer, boolean voidDeath) {
        if (voidDeath) {
            transferResources(victim, killer, RESOURCES);
            return;
        }
        Location l = victim.getLocation();
        for (ItemStack it : victim.getInventory().getContents()) {
            if (it == null || it.getType().isAir()) continue;
            if (it.getItemMeta() != null && it.getItemMeta().isUnbreakable()) continue; // starter kit
            world.dropItemNaturally(l, it);
        }
    }
}
