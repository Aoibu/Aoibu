package net.aoibu.core.smp;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.data.PlayerData;
import net.aoibu.core.realm.Realm;
import net.aoibu.core.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Survival: the server's main world (+ nether and end), homes, TPA, random teleport and chunk claims. */
public class SmpManager {
    private final AoibuCore plugin;
    private final Map<UUID, UUID> tpaRequests = new HashMap<>();
    private final Map<UUID, Long> tpaTime = new HashMap<>();
    private final Map<UUID, Long> rtpCooldown = new HashMap<>();
    private final Map<String, UUID> claims = new HashMap<>();
    private final Map<UUID, Set<UUID>> trusted = new HashMap<>();
    private final File claimsFile;

    public SmpManager(AoibuCore plugin) {
        this.plugin = plugin;
        this.claimsFile = new File(plugin.getDataFolder(), "claims.yml");
        loadClaims();
    }

    public World world() {
        return Bukkit.getWorlds().get(0);
    }

    public boolean isSmpWorld(World w) {
        if (w == null) return false;
        String main = world().getName();
        return w.equals(world()) || w.getName().equals(main + "_nether") || w.getName().equals(main + "_the_end")
                || (w.getEnvironment() != World.Environment.NORMAL && !w.getName().startsWith("aoibu_"));
    }

    public Location spawn() {
        Location s = plugin.getConfig().getLocation("smp-spawn");
        if (s != null && s.getWorld() != null) return s;
        Location l = world().getSpawnLocation();
        return world().getHighestBlockAt(l).getLocation().add(0.5, 1, 0.5);
    }

    public void setSpawn(Location l) {
        plugin.getConfig().set("smp-spawn", l);
        plugin.saveConfig();
    }

    // ---------------------------------------------------------------- homes
    public void setHome(Player p, String name) {
        PlayerData d = plugin.store().get(p);
        int max = plugin.getConfig().getInt("smp.max-homes", 3);
        if (!d.homes().contains(name.toLowerCase()) && d.homes().size() >= max) {
            Msg.send(p, "&cYou can only have " + max + " homes. Delete one with &e/delhome <name>");
            return;
        }
        d.setHome(name, p.getLocation());
        Msg.send(p, "&aHome &e" + name + " &aset.");
    }

    public void home(Player p, String name) {
        PlayerData d = plugin.store().get(p);
        if (name == null) {
            if (d.homes().isEmpty()) {
                Msg.send(p, "&7You have no homes. Use &e/sethome [name]");
                return;
            }
            if (d.homes().size() > 1 && !d.homes().contains("home")) {
                Msg.send(p, "&7Your homes: &e" + String.join(", ", d.homes()) + " &7- use &e/home <name>");
                return;
            }
            name = d.homes().contains("home") ? "home" : d.homes().iterator().next();
        }
        Location l = d.home(name);
        if (l == null || l.getWorld() == null) {
            Msg.send(p, "&cNo home called &e" + name + "&c. Homes: &e" + String.join(", ", d.homes()));
            return;
        }
        p.teleport(l);
        Msg.send(p, "&aTeleported to &e" + name + "&a.");
    }

    public void delHome(Player p, String name) {
        PlayerData d = plugin.store().get(p);
        if (d.home(name) == null) {
            Msg.send(p, "&cNo home called &e" + name);
            return;
        }
        d.setHome(name, null);
        Msg.send(p, "&aHome &e" + name + " &adeleted.");
    }

    // ---------------------------------------------------------------- tpa
    public void tpa(Player from, Player to) {
        if (!plugin.realms().is(to, Realm.SMP)) {
            Msg.send(from, "&c" + to.getName() + " is not in the SMP.");
            return;
        }
        if (from.equals(to)) return;
        tpaRequests.put(to.getUniqueId(), from.getUniqueId());
        tpaTime.put(to.getUniqueId(), System.currentTimeMillis());
        Msg.send(from, "&aRequest sent to &f" + to.getName());
        Msg.send(to, "&f" + from.getName() + " &ewants to teleport to you. &a/tpaccept &7or &c/tpdeny");
    }

    public void tpAccept(Player p, boolean accept) {
        UUID fromId = tpaRequests.remove(p.getUniqueId());
        Long t = tpaTime.remove(p.getUniqueId());
        Player from = fromId == null ? null : Bukkit.getPlayer(fromId);
        if (from == null || t == null || System.currentTimeMillis() - t > 120_000) {
            Msg.send(p, "&cNo pending request.");
            return;
        }
        if (!accept) {
            Msg.send(p, "&7Request denied.");
            Msg.send(from, "&c" + p.getName() + " denied your request.");
            return;
        }
        if (!plugin.realms().is(from, Realm.SMP)) {
            Msg.send(p, "&c" + from.getName() + " left the SMP.");
            return;
        }
        from.teleport(p.getLocation());
        Msg.send(from, "&aTeleported to &f" + p.getName());
        Msg.send(p, "&aAccepted.");
    }

    // ---------------------------------------------------------------- rtp
    public void rtp(Player p) {
        long now = System.currentTimeMillis();
        long last = rtpCooldown.getOrDefault(p.getUniqueId(), 0L);
        int cd = plugin.getConfig().getInt("smp.rtp-cooldown-seconds", 60);
        if (now - last < cd * 1000L && !p.hasPermission("aoibu.admin")) {
            Msg.send(p, "&cWait " + (cd - (now - last) / 1000) + "s before using /rtp again.");
            return;
        }
        rtpCooldown.put(p.getUniqueId(), now);
        Msg.send(p, "&7Finding a safe place...");
        tryRtp(p, 0);
    }

    private void tryRtp(Player p, int attempt) {
        if (attempt >= 10 || !p.isOnline()) {
            Msg.send(p, "&cCould not find a safe place, try again.");
            return;
        }
        World w = world();
        int radius = plugin.getConfig().getInt("smp.rtp-radius", 3000);
        Random r = new Random();
        int x = r.nextInt(radius * 2) - radius, z = r.nextInt(radius * 2) - radius;
        w.getChunkAtAsync(x >> 4, z >> 4).thenAccept(chunk -> {
            Block top = w.getHighestBlockAt(x, z);
            Material m = top.getType();
            if (m == Material.WATER || m == Material.LAVA || m.name().contains("LEAVES") || top.getY() < w.getSeaLevel() - 2) {
                tryRtp(p, attempt + 1);
                return;
            }
            if (!plugin.realms().is(p, Realm.SMP)) return;
            p.teleport(top.getLocation().add(0.5, 1, 0.5));
            Msg.send(p, "&aTeleported to &e" + x + ", " + z);
        });
    }

    // ---------------------------------------------------------------- claims
    private String key(Chunk c) {
        return c.getWorld().getName() + ":" + c.getX() + ":" + c.getZ();
    }

    public UUID owner(Location l) {
        return claims.get(l.getWorld().getName() + ":" + (l.getBlockX() >> 4) + ":" + (l.getBlockZ() >> 4));
    }

    /** True if the player may build at this location. */
    public boolean canBuild(Player p, Location l) {
        if (!isSmpWorld(l.getWorld())) return true;
        UUID o = owner(l);
        if (o == null || o.equals(p.getUniqueId()) || p.hasPermission("aoibu.admin")) return true;
        Set<UUID> t = trusted.get(o);
        return t != null && t.contains(p.getUniqueId());
    }

    public int claimCount(UUID u) {
        int n = 0;
        for (UUID o : claims.values()) if (o.equals(u)) n++;
        return n;
    }

    public void claim(Player p) {
        Chunk c = p.getLocation().getChunk();
        UUID o = claims.get(key(c));
        if (o != null) {
            Msg.send(p, o.equals(p.getUniqueId()) ? "&eYou already own this chunk." : "&cThis chunk belongs to &f" + Bukkit.getOfflinePlayer(o).getName());
            return;
        }
        if (Math.abs(c.getX()) <= 1 && Math.abs(c.getZ()) <= 1 && c.getWorld().equals(world())) {
            Msg.send(p, "&cYou can't claim the spawn.");
            return;
        }
        int max = plugin.getConfig().getInt("smp.max-claims", 16);
        if (claimCount(p.getUniqueId()) >= max) {
            Msg.send(p, "&cYou reached the limit of " + max + " claimed chunks.");
            return;
        }
        claims.put(key(c), p.getUniqueId());
        saveClaims();
        Msg.send(p, "&aChunk claimed! &7(" + claimCount(p.getUniqueId()) + "/" + max + ") Others can't build or open chests here. &e/trust <player>");
        showBorder(p, c);
    }

    public void unclaim(Player p) {
        Chunk c = p.getLocation().getChunk();
        UUID o = claims.get(key(c));
        if (o == null || (!o.equals(p.getUniqueId()) && !p.hasPermission("aoibu.admin"))) {
            Msg.send(p, "&cYou don't own this chunk.");
            return;
        }
        claims.remove(key(c));
        saveClaims();
        Msg.send(p, "&aChunk unclaimed.");
    }

    public void trust(Player p, OfflinePlayer target, boolean add) {
        Set<UUID> t = trusted.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>());
        if (add) t.add(target.getUniqueId());
        else t.remove(target.getUniqueId());
        saveClaims();
        Msg.send(p, add ? "&f" + target.getName() + " &acan now build in your claims." : "&f" + target.getName() + " &cis no longer trusted.");
    }

    private void showBorder(Player p, Chunk c) {
        int bx = c.getX() << 4, bz = c.getZ() << 4;
        int y = p.getLocation().getBlockY() + 1;
        for (int i = 0; i <= 16; i += 2) {
            for (int[] xz : new int[][]{{bx + i, bz}, {bx + i, bz + 16}, {bx, bz + i}, {bx + 16, bz + i}}) {
                p.spawnParticle(org.bukkit.Particle.HAPPY_VILLAGER, xz[0], y, xz[1], 3, 0.1, 0.5, 0.1);
            }
        }
    }

    private void loadClaims() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(claimsFile);
        ConfigurationSection c = y.getConfigurationSection("claims");
        if (c != null) for (String k : c.getKeys(false)) {
            try {
                claims.put(k.replace(";", ":"), UUID.fromString(c.getString(k)));
            } catch (Exception ignored) {
            }
        }
        ConfigurationSection t = y.getConfigurationSection("trusted");
        if (t != null) for (String k : t.getKeys(false)) {
            Set<UUID> set = new HashSet<>();
            for (String s : t.getStringList(k)) {
                try {
                    set.add(UUID.fromString(s));
                } catch (Exception ignored) {
                }
            }
            try {
                trusted.put(UUID.fromString(k), set);
            } catch (Exception ignored) {
            }
        }
    }

    public void saveClaims() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<String, UUID> e : claims.entrySet()) y.set("claims." + e.getKey().replace(":", ";"), e.getValue().toString());
        for (Map.Entry<UUID, Set<UUID>> e : trusted.entrySet()) {
            List<String> l = new ArrayList<>();
            for (UUID u : e.getValue()) l.add(u.toString());
            y.set("trusted." + e.getKey(), l);
        }
        try {
            y.save(claimsFile);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save claims: " + ex.getMessage());
        }
    }

    public List<String> sidebar(Player p) {
        PlayerData d = plugin.store().get(p);
        Location l = p.getLocation();
        UUID o = isSmpWorld(l.getWorld()) ? owner(l) : null;
        String land = o == null ? "&7Wilderness" : (o.equals(p.getUniqueId()) ? "&aYour claim" : "&c" + Bukkit.getOfflinePlayer(o).getName());
        return List.of("&7Survival", " ",
                "&fLand: " + land,
                "&fHomes: &e" + d.homes().size() + "&7/" + plugin.getConfig().getInt("smp.max-homes", 3),
                "&fClaims: &e" + claimCount(p.getUniqueId()) + "&7/" + plugin.getConfig().getInt("smp.max-claims", 16),
                "&fCoins: &6" + d.coins(),
                "  ", "&fPlayers: &a" + plugin.countRealm(Realm.SMP), "   ", plugin.ipLine());
    }
}
