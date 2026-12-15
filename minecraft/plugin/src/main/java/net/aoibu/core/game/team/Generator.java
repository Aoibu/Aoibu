package net.aoibu.core.game.team;

import net.aoibu.core.util.Msg;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/** Drops a resource every few ticks. intervals[level] is in ticks; level 0 = inactive. */
public class Generator {
    public final Location drop;
    public final Material item;
    public final String label;
    private final int[] intervals;
    private final int max;
    private final boolean hologram;
    public int level;
    private int progress;
    private ArmorStand holo;

    public Generator(Location drop, Material item, String label, int level, int max, boolean hologram, int... intervals) {
        this.drop = drop;
        this.item = item;
        this.label = label;
        this.level = level;
        this.max = max;
        this.hologram = hologram;
        this.intervals = intervals;
    }

    public int maxLevel() {
        return intervals.length - 1;
    }

    public void tick(int ticks) {
        if (level <= 0 || level >= intervals.length) return;
        progress += ticks;
        if (progress >= intervals[level]) {
            progress = 0;
            spawn();
        }
    }

    private void spawn() {
        int near = 0;
        for (Entity e : drop.getWorld().getNearbyEntities(drop, 1.5, 1.5, 1.5)) {
            if (e instanceof Item i && i.getItemStack().getType() == item) near += i.getItemStack().getAmount();
        }
        if (near >= max) return;
        Item it = drop.getWorld().dropItem(drop, new ItemStack(item));
        it.setVelocity(new Vector());
    }

    public void updateHologram(boolean showUpgradeHint) {
        if (!hologram) return;
        if (holo == null || !holo.isValid()) {
            holo = drop.getWorld().spawn(drop.clone().add(0, 1.2, 0), ArmorStand.class, a -> {
                a.setInvisible(true);
                a.setMarker(true);
                a.setGravity(false);
                a.setInvulnerable(true);
                a.setCustomNameVisible(true);
            });
        }
        String text;
        if (level <= 0) text = label + " &7- &cinactive" + (showUpgradeHint ? " &8(right click block)" : "");
        else {
            int left = (intervals[level] - progress + 19) / 20;
            text = label + " &7Lv." + level + " &f" + left + "s" + (showUpgradeHint && level < maxLevel() ? " &8(upgrade: right click)" : "");
        }
        holo.customName(Msg.c(text));
    }

    public void remove() {
        if (holo != null) holo.remove();
    }
}
