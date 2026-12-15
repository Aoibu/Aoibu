package net.aoibu.core.util;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;

public final class PlayerUtil {
    private PlayerUtil() {}

    public static void reset(Player p, GameMode mode) {
        p.closeInventory();
        p.getInventory().clear();
        p.getInventory().setArmorContents(new ItemStack[4]);
        p.getInventory().setItemInOffHand(null);
        p.setItemOnCursor(null);
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        heal(p);
        p.setFireTicks(0);
        p.setFallDistance(0);
        p.setLevel(0);
        p.setExp(0);
        p.setGameMode(mode);
        p.setAllowFlight(false);
        p.setFlying(false);
        p.setVelocity(new Vector());
    }

    public static void heal(Player p) {
        try {
            p.setHealth(20.0);
        } catch (IllegalArgumentException ex) {
            p.setHealth(Math.max(1, p.getHealth()));
        }
        p.setFoodLevel(20);
        p.setSaturation(10f);
        p.setExhaustion(0f);
        p.setFireTicks(0);
    }

    public static int count(Player p, Material m) {
        int c = 0;
        for (ItemStack i : p.getInventory().getStorageContents()) {
            if (i != null && i.getType() == m) c += i.getAmount();
        }
        return c;
    }

    public static boolean take(Player p, Material m, int amount) {
        if (count(p, m) < amount) return false;
        p.getInventory().removeItem(new ItemStack(m, amount));
        return true;
    }

    public static void give(Player p, ItemStack item) {
        for (ItemStack left : p.getInventory().addItem(item).values()) {
            p.getWorld().dropItem(p.getLocation(), left);
        }
    }

    public static String money(Material m) {
        return switch (m) {
            case IRON_INGOT -> "&fIron";
            case GOLD_INGOT -> "&6Gold";
            case DIAMOND -> "&bDiamond";
            case EMERALD -> "&2Emerald";
            default -> "&e" + m.name();
        };
    }
}
