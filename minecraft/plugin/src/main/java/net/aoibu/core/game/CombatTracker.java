package net.aoibu.core.game;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Remembers who hit whom last, so void deaths still give the kill to the attacker. */
public class CombatTracker {
    private record Hit(UUID attacker, long time) {}

    private final Map<UUID, Hit> hits = new ConcurrentHashMap<>();

    public void hit(Player victim, Player attacker) {
        hits.put(victim.getUniqueId(), new Hit(attacker.getUniqueId(), System.currentTimeMillis()));
    }

    public Player lastAttacker(Player victim) {
        Hit h = hits.get(victim.getUniqueId());
        if (h == null || System.currentTimeMillis() - h.time > 15_000) return null;
        Player p = Bukkit.getPlayer(h.attacker);
        return p != null && p.isOnline() && !p.equals(victim) ? p : null;
    }

    public boolean inCombat(Player p) {
        Hit h = hits.get(p.getUniqueId());
        return h != null && System.currentTimeMillis() - h.time < 10_000;
    }

    public void clear(Player p) {
        hits.remove(p.getUniqueId());
    }
}
