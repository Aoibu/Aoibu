package net.aoibu.core.game;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.game.map.MapKit;
import net.aoibu.core.game.map.Theme;
import net.aoibu.core.util.Build;
import net.aoibu.core.util.ItemBuilder;
import net.aoibu.core.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 1v1 PvP with a fixed kit. */
public class DuelsGame extends Game {
    private static final int Y = 64;

    public DuelsGame(AoibuCore plugin, int id) {
        super(plugin, GameType.DUELS, id);
    }

    @Override
    protected void build() {
        Theme t = theme;
        double r = 16.5;
        // arena floor
        for (int x = -24; x <= 24; x++)
            for (int z = -24; z <= 24; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > 24.5) continue;
                Build.set(world, x, Y - 1, z, t.stone);
                if (d <= r) {
                    Material m = d > r - 1 ? t.trim : ((int) d) % 4 == 3 ? t.floor2 : t.floor;
                    Build.set(world, x, Y, z, m);
                } else {
                    // stands: steps going up and out
                    int step = Math.min(4, (int) ((d - r) / 1.6));
                    for (int y = Y; y <= Y + step; y++) Build.set(world, x, y, z, y == Y + step ? t.floor2 : t.stone);
                    if (d > 23.3) MapKit.column(world, x, Y + step + 1, z, 1, t.trim);
                }
            }
        // columns with lights around the stands
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * i / 16;
            int x = (int) Math.round(Math.cos(a) * 23.5), z = (int) Math.round(Math.sin(a) * 23.5);
            MapKit.pillar(world, x, Y + 5, z, 6, t);
            MapKit.set(world, x, Y + 11, z, t.light);
        }
        // team circles and a centre emblem
        Build.disc(world, 0, Y, -11, 2.5, Material.RED_TERRACOTTA);
        Build.disc(world, 0, Y, -11, 1.5, Material.RED_CONCRETE);
        Build.disc(world, 0, Y, 12, 2.5, Material.BLUE_TERRACOTTA);
        Build.disc(world, 0, Y, 12, 1.5, Material.BLUE_CONCRETE);
        Build.disc(world, 0, Y, 0, 3.5, t.trim);
        Build.disc(world, 0, Y, 0, 2.5, t.floor2);
        Build.set(world, 0, Y, 0, Material.SEA_LANTERN);
        for (int[] c : new int[][]{{10, 0}, {-10, 0}, {7, 7}, {-7, 7}, {7, -7}, {-7, -7}})
            Build.set(world, c[0], Y, c[1], Material.SEA_LANTERN);
        // invisible wall so nobody leaves the ring
        for (int x = -18; x <= 18; x++)
            for (int z = -18; z <= 18; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > r && d <= r + 1.2)
                    for (int y = Y + 1; y <= Y + 12; y++)
                        if (MapKit.air(world, x, y, z)) Build.set(world, x, y, z, Material.BARRIER);
            }
    }

    @Override
    protected int mapRadiusChunks() {
        return 2;
    }

    @Override
    protected int startDelay() {
        return 5;
    }

    @Override
    public int voidLevel() {
        return Y - 10;
    }

    @Override
    public boolean hunger() {
        return false;
    }

    @Override
    protected Location waitingSpawn(int index) {
        return index % 2 == 0 ? new Location(world, 0.5, Y + 1, -10.5, 0, 0) : new Location(world, 0.5, Y + 1, 11.5, 180, 0);
    }

    @Override
    protected Location spectatorSpawn() {
        return new Location(world, 0.5, Y + 6, 0.5, 0, 45);
    }

    @Override
    protected void start() {
        int i = 0;
        for (Player p : online()) {
            p.teleport(waitingSpawn(i++));
            p.setGameMode(GameMode.SURVIVAL);
            kit(p);
        }
    }

    private void kit(Player p) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        inv.setHelmet(new ItemBuilder(Material.IRON_HELMET).enchant(Enchantment.PROTECTION, 1).unbreakable().build());
        inv.setChestplate(new ItemBuilder(Material.IRON_CHESTPLATE).enchant(Enchantment.PROTECTION, 1).unbreakable().build());
        inv.setLeggings(new ItemBuilder(Material.IRON_LEGGINGS).enchant(Enchantment.PROTECTION, 1).unbreakable().build());
        inv.setBoots(new ItemBuilder(Material.IRON_BOOTS).enchant(Enchantment.PROTECTION, 1).unbreakable().build());
        inv.setItem(0, new ItemBuilder(Material.DIAMOND_SWORD).enchant(Enchantment.SHARPNESS, 1).unbreakable().build());
        inv.setItem(1, new ItemBuilder(Material.BOW).unbreakable().build());
        inv.setItem(2, new ItemBuilder(Material.FISHING_ROD).unbreakable().build());
        inv.setItem(3, new ItemStack(Material.GOLDEN_APPLE, 4));
        inv.setItem(8, new ItemStack(Material.ARROW, 16));
        inv.setItemInOffHand(new ItemBuilder(Material.SHIELD).unbreakable().build());
    }

    @Override
    protected void secondTick() {
        if (elapsed == 240) broadcast("&cThe duel ends in a draw in &e1 minute&c!");
        if (elapsed >= 300) end(Set.of(), "");
    }

    @Override
    protected void onDeath(Player victim, Player killer, boolean voidDeath) {
        broadcast(deathMessage(victim, killer, voidDeath));
        makeSpectator(victim);
        checkWin();
    }

    @Override
    protected void checkWin() {
        if (state != GameState.INGAME) return;
        if (alive.size() == 1) {
            UUID w = alive.iterator().next();
            Player p = Bukkit.getPlayer(w);
            if (p != null) Msg.raw(p, "&7You won with &c" + String.format("%.1f", p.getHealth() / 2) + "❤ &7left.");
            end(Set.of(w), p == null ? "?" : p.getName());
        } else if (alive.isEmpty()) end(Set.of(), "");
    }

    @Override
    public void onPlace(BlockPlaceEvent e) {
        e.setCancelled(true);
    }

    @Override
    protected List<String> gameLines(Player p) {
        Player opponent = null;
        for (Player o : online()) if (!o.equals(p)) opponent = o;
        return List.of(
                "&fOpponent: &c" + (opponent == null ? "-" : opponent.getName()),
                "&fTheir health: &c" + (opponent == null ? "-" : String.format("%.1f❤", opponent.getHealth() / 2)),
                "&fYour health: &a" + String.format("%.1f❤", p.getHealth() / 2),
                " ",
                "&fTime: &e" + time(elapsed));
    }
}
