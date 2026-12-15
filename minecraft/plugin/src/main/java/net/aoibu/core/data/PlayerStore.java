package net.aoibu.core.data;

import net.aoibu.core.AoibuCore;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerStore {
    private final AoibuCore plugin;
    private final File folder;
    private final Map<UUID, PlayerData> cache = new ConcurrentHashMap<>();

    public PlayerStore(AoibuCore plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "players");
        folder.mkdirs();
    }

    public PlayerData get(OfflinePlayer p) {
        return get(p.getUniqueId());
    }

    public PlayerData get(UUID uuid) {
        return cache.computeIfAbsent(uuid, u -> new PlayerData(u, new File(folder, u + ".yml")));
    }

    public void save(Player p) {
        PlayerData d = cache.get(p.getUniqueId());
        if (d != null) d.save(plugin.getLogger());
    }

    public void unload(Player p) {
        PlayerData d = cache.remove(p.getUniqueId());
        if (d != null) d.save(plugin.getLogger());
    }

    public void saveAll() {
        for (PlayerData d : cache.values()) d.save(plugin.getLogger());
    }
}
