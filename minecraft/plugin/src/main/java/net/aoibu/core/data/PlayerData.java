package net.aoibu.core.data;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

/** One YAML file per player: coins, stats, homes and saved inventories (SMP / BoxPvP). */
public class PlayerData {
    private final UUID uuid;
    private final File file;
    private final YamlConfiguration yml;

    public PlayerData(UUID uuid, File file) {
        this.uuid = uuid;
        this.file = file;
        this.yml = YamlConfiguration.loadConfiguration(file);
    }

    public UUID uuid() {
        return uuid;
    }

    public void setName(String name) {
        yml.set("name", name);
    }

    public int coins() {
        return yml.getInt("coins", 0);
    }

    public void addCoins(int amount) {
        yml.set("coins", Math.max(0, coins() + amount));
    }

    public boolean takeCoins(int amount) {
        if (coins() < amount) return false;
        yml.set("coins", coins() - amount);
        return true;
    }

    public int stat(String mode, String key) {
        return yml.getInt("stats." + mode + "." + key, 0);
    }

    public void addStat(String mode, String key, int amount) {
        yml.set("stats." + mode + "." + key, stat(mode, key) + amount);
    }

    public String lastRealm() {
        return yml.getString("last-realm", "LOBBY");
    }

    public void setLastRealm(String realm) {
        yml.set("last-realm", realm);
    }

    public String getString(String path, String def) {
        return yml.getString(path, def);
    }

    public void set(String path, Object value) {
        yml.set(path, value);
    }

    // ---- homes ----
    public Set<String> homes() {
        ConfigurationSection s = yml.getConfigurationSection("homes");
        return s == null ? Set.of() : s.getKeys(false);
    }

    public Location home(String name) {
        return yml.getLocation("homes." + name.toLowerCase());
    }

    public void setHome(String name, Location loc) {
        yml.set("homes." + name.toLowerCase(), loc);
    }

    // ---- saved inventories ----
    public boolean hasState(String key) {
        return yml.isConfigurationSection("state." + key);
    }

    public void saveState(String key, Player p) {
        String base = "state." + key;
        yml.set(base, null);
        ItemStack[] contents = p.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack it = contents[i];
            if (it != null && !it.getType().isAir()) yml.set(base + ".inv." + i, it);
        }
        yml.set(base + ".level", p.getLevel());
        yml.set(base + ".exp", (double) p.getExp());
        yml.set(base + ".health", p.getHealth());
        yml.set(base + ".food", p.getFoodLevel());
        yml.set(base + ".saturation", (double) p.getSaturation());
        yml.set(base + ".gamemode", p.getGameMode().name());
        yml.set(base + ".location", p.getLocation());
        yml.set(base + ".saved", true);
    }

    /** Restores inventory and stats. Returns the saved location (or null). */
    public Location loadState(String key, Player p) {
        String base = "state." + key;
        if (!hasState(key)) return null;
        ItemStack[] contents = new ItemStack[p.getInventory().getContents().length];
        ConfigurationSection inv = yml.getConfigurationSection(base + ".inv");
        if (inv != null) {
            for (String k : inv.getKeys(false)) {
                try {
                    int slot = Integer.parseInt(k);
                    if (slot >= 0 && slot < contents.length) contents[slot] = inv.getItemStack(k);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        p.getInventory().setContents(contents);
        p.setLevel(yml.getInt(base + ".level"));
        p.setExp((float) Math.min(0.999, Math.max(0, yml.getDouble(base + ".exp"))));
        double health = yml.getDouble(base + ".health", 20);
        try {
            p.setHealth(Math.max(1, Math.min(20, health)));
        } catch (IllegalArgumentException ignored) {
        }
        p.setFoodLevel(yml.getInt(base + ".food", 20));
        p.setSaturation((float) yml.getDouble(base + ".saturation", 5));
        try {
            GameMode gm = GameMode.valueOf(yml.getString(base + ".gamemode", "SURVIVAL"));
            p.setGameMode(gm == GameMode.SPECTATOR ? GameMode.SURVIVAL : gm);
        } catch (IllegalArgumentException ignored) {
        }
        try {
            Location loc = yml.getLocation(base + ".location");
            if (loc != null && loc.getWorld() != null && Bukkit.getWorld(loc.getWorld().getUID()) != null) return loc;
        } catch (IllegalArgumentException ignored) {
            // world was removed
        }
        return null;
    }

    public void save(Logger log) {
        try {
            yml.save(file);
        } catch (IOException e) {
            log.warning("Could not save " + file.getName() + ": " + e.getMessage());
        }
    }

    public YamlConfiguration yml() {
        return yml;
    }
}
