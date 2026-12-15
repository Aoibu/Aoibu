package net.aoibu.core.util;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

public final class WorldUtil {
    private WorldUtil() {}

    public static World voidWorld(String name, boolean temporary) {
        World w = Bukkit.getWorld(name);
        if (w != null) return w;
        w = new WorldCreator(name).generator(new VoidGenerator()).generateStructures(false).createWorld();
        if (w == null) throw new IllegalStateException("Could not create world " + name);
        w.setDifficulty(Difficulty.NORMAL);
        w.setTime(6000);
        w.setStorm(false);
        w.setThundering(false);
        w.setSpawnLocation(0, 101, 0);
        w.setAutoSave(!temporary);
        return w;
    }

    /** Unloads a world and deletes its files in the background. Players must already be gone. */
    public static void delete(Plugin plugin, World world) {
        File folder = world.getWorldFolder();
        world.getPlayers().forEach(p -> p.kick(Msg.c("&cArena closed")));
        if (!Bukkit.unloadWorld(world, false)) {
            plugin.getLogger().warning("Could not unload " + world.getName());
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> deleteFolder(folder.toPath()));
    }

    public static void deleteFolder(Path path) {
        if (!Files.exists(path)) return;
        try (Stream<Path> walk = Files.walk(path)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }
}
