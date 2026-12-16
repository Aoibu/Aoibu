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
        apply(plugin, new File(plugin.getDataFolder().getParentFile(), "Geyser-Spigot/config.yml"));
    }

    /** Writes the settings; returns true when the file had to change. */
    public static boolean apply(JavaPlugin plugin, File file) {
        FileConfiguration own = plugin.getConfig();
        if (!own.getBoolean("bedrock.auto-setup", true)) return false;
        String before = read(file);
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
            if (g.saveToString().equals(before)) return false;
            g.save(file);
            plugin.getLogger().info("Bedrock: wrote " + file.getPath() + ". "
                    + "Bedrock: Geyser set to port " + port + " (TCP signaling), NetherNet UDP "
                    + (webrtc == 0 ? port : webrtc) + ", signaling " + mode + ", assisted joins on. Java port: " + javaPort);
            if (port == javaPort)
                plugin.getLogger().warning("Bedrock: the Geyser port is the same as the Java port, so only the external signaling service can be used.");
            return true;
        } catch (Exception e) {
            plugin.getLogger().warning("Bedrock: could not write Geyser's config: " + e.getMessage());
            return false;
        }
    }

    private static String read(File f) {
        try {
            return f.exists() ? java.nio.file.Files.readString(f.toPath()) : "";
        } catch (Exception e) {
            return "";
        }
    }

    /** The signaling mode Geyser is really running with, or null if it cannot be read. */
    static String runningMode() {
        try {
            org.bukkit.plugin.Plugin gp = Bukkit.getPluginManager().getPlugin("Geyser-Spigot");
            if (gp == null) return null;
            Class<?> impl = gp.getClass().getClassLoader().loadClass("org.geysermc.geyser.GeyserImpl");
            Object o = impl.getMethod("getInstance").invoke(null);
            for (String m : new String[]{"config", "bedrock", "signaling", "mode"}) {
                if (o == null) return null;
                java.lang.reflect.Method method = find(o.getClass(), m);
                method.setAccessible(true);
                o = method.invoke(o);
            }
            return String.valueOf(o);
        } catch (Throwable t) {
            return null;
        }
    }

    private static java.lang.reflect.Method find(Class<?> c, String name) throws NoSuchMethodException {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            for (java.lang.reflect.Method m : k.getDeclaredMethods())
                if (m.getName().equals(name) && m.getParameterCount() == 0) return m;
            for (Class<?> i : k.getInterfaces())
                for (java.lang.reflect.Method m : i.getMethods())
                    if (m.getName().equals(name) && m.getParameterCount() == 0) return m;
        }
        throw new NoSuchMethodException(name);
    }

    private static boolean reloaded = false;

    /** Makes sure Geyser really uses the settings, then prints where Bedrock players can join. */
    public static void report(JavaPlugin plugin) {
        org.bukkit.plugin.Plugin gp = Bukkit.getPluginManager().getPlugin("Geyser-Spigot");
        if (gp == null) return;
        // the config Geyser really reads, in case its folder is not the usual one
        boolean changed = apply(plugin, new File(gp.getDataFolder(), "config.yml"));
        Bukkit.getScheduler().runTaskLater(plugin, () -> check(plugin, changed), 20L * 15);
    }

    private static void check(JavaPlugin plugin, boolean changed) {
        String wanted = plugin.getConfig().getString("bedrock.signaling", "hybrid");
        String mode = runningMode();
        plugin.getLogger().info("Bedrock: Geyser is using signaling mode " + mode + " (wanted " + wanted + ")");
        boolean wrong = mode != null && !mode.toLowerCase().contains(wanted.toLowerCase());
        if (plugin.getConfig().getBoolean("bedrock.auto-setup", true) && !reloaded && (wrong || (mode == null && changed))) {
            reloaded = true;
            plugin.getLogger().info("Bedrock: reloading Geyser so it uses the new settings...");
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "geyser reload");
            Bukkit.getScheduler().runTaskLater(plugin, () -> check(plugin, false), 20L * 25);
            return;
        }
        for (long delay : new long[]{20L * 10, 20L * 80}) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                plugin.getLogger().info("========== BEDROCK JOIN INFO ==========");
                plugin.getLogger().info("Signaling mode: " + runningMode());
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "geyser nethernet advertised");
            }, delay);
        }
    }
}
