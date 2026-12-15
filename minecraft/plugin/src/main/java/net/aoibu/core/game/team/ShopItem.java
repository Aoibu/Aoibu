package net.aoibu.core.game.team;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** An entry of a villager shop. give returns false when the item could not be bought (nothing is charged). */
public record ShopItem(ItemStack icon, Material currency, int price, Purchase give) {
    @FunctionalInterface
    public interface Purchase {
        boolean apply(Player p, GameTeam team);
    }
}
