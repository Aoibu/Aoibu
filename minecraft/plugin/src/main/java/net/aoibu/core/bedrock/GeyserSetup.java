package net.aoibu.core.bedrock;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

/**
 * Writes Geyser's Bedrock connection settings before Geyser starts, so nobody has to edit
 * Geyser's config by hand on a phone. Turned off with "bedrock.auto-setup: false".
 *
 * New Bedrock versions only connect with NetherNet (WebRTC over UDP). Free hosts often open
 * only TCP, so "hybrid" signaling is used: built-in signaling for direct joins, plus the
 * external signaling service with assisted joins, which works without open UDP ports.
 */
public final class GeyserSetup {
    private GeyserSetup() {}

    public static void apply(JavaPlugin plugin) {
        FileConfiguration own = plugin.getConfig();
        if (!own.getBoolean("bedrock.auto-setup", true)) return;
        File file = new File(plugin.getDataFolder().getParentFile(), "Geyser-Spigot/config.yml");
        YamlConfiguration g = file.exists() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
        int javaPort = Bukkit.getPort();
        int port = own.getInt("bedrock.port", 0);
        if (port <= 0) port = g.getInt("bedrock.port", 19132);
        int webrtc = own.getInt("bedrock.webrtc-port", -1);
        if (webrtc < 0) webrtc = g.getInt("bedrock.webrtc-port", 0);
        String mode = own.getString("bedrock.signaling", "hybrid");
        g.set("bedrock.port", port);
        g.set("bedrock.webrtc-port", webrtc);
        g.set("bedrock.transport", own.getString("bedrock.transport", "nethernet"));
        g.set("bedrock.clone-remote-port", false);
        g.set("bedrock.signaling.mode", mode);
        g.set("bedrock.signaling.stun-discovery", true);
        g.set("advanced.nxs.assisted-joins", true);
        g.set("advanced.nxs.connection-checks", true);
        if (!g.isSet("java.auth-type")) g.set("java.auth-type", "floodgate");
        if (!g.isSet("config-version")) g.set("config-version", 12);
        try {
            file.getParentFile().mkdirs();
            g.save(file);
            plugin.getLogger().info("Bedrock: Geyser set to port " + port + " (TCP signaling), NetherNet UDP "
                    + (webrtc == 0 ? port : webrtc) + ", signaling " + mode + ", assisted joins on. Java port: " + javaPort);
            if (port == javaPort)
                plugin.getLogger().warning("Bedrock: the Geyser port is the same as the Java port, so only the external signaling service can be used.");
        } catch (Exception e) {
            plugin.getLogger().warning("Bedrock: could not write Geyser's config: " + e.getMessage());
        }
    }

    /** Prints where Bedrock players can join, a little after Geyser has started. */
    public static void report(JavaPlugin plugin) {
        if (Bukkit.getPluginManager().getPlugin("Geyser-Spigot") == null) return;
        for (long delay : new long[]{20L * 20, 20L * 90}) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                plugin.getLogger().info("========== BEDROCK JOIN INFO ==========");
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "geyser nethernet advertised");
            }, delay);
        }
    }
}
