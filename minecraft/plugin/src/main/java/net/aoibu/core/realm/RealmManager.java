package net.aoibu.core.realm;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.data.PlayerData;
import net.aoibu.core.util.Msg;
import net.aoibu.core.util.PlayerUtil;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Every player is in exactly one realm. Moving between realms saves and restores
 * the inventory, so SMP items never leak into minigames (and the other way round).
 */
public class RealmManager {
    private final AoibuCore plugin;
    private final Map<UUID, Realm> realms = new ConcurrentHashMap<>();

    public RealmManager(AoibuCore plugin) {
        this.plugin = plugin;
    }

    public Realm get(Player p) {
        return realms.getOrDefault(p.getUniqueId(), Realm.LOBBY);
    }

    public boolean is(Player p, Realm r) {
        return get(p) == r;
    }

    public void forget(Player p) {
        realms.remove(p.getUniqueId());
    }

    private void set(Player p, Realm r) {
        realms.put(p.getUniqueId(), r);
        PlayerData d = plugin.store().get(p);
        d.setLastRealm(r.name());
    }

    /** Leaves whatever the player is doing and saves what must be kept. */
    public void leaveCurrent(Player p) {
        Realm r = realms.get(p.getUniqueId());
        if (r == null) return;
        PlayerData d = plugin.store().get(p);
        switch (r) {
            case SMP -> d.saveState("smp", p);
            case BOXPVP -> {
                d.saveState("box", p);
                plugin.boxpvp().leave(p);
            }
            case SKYPVP -> plugin.skypvp().leave(p);
            case GAME -> plugin.games().leave(p);
            default -> {
            }
        }
        plugin.combat().clear(p);
        plugin.lobby().parkour().stop(p);
        realms.put(p.getUniqueId(), Realm.LOBBY);
        plugin.store().save(p);
    }

    public void sendToLobby(Player p) {
        leaveCurrent(p);
        set(p, Realm.LOBBY);
        PlayerUtil.reset(p, GameMode.ADVENTURE);
        plugin.hud().resetNameTags(p);
        p.teleport(plugin.lobby().spawn());
        plugin.lobby().equip(p);
    }

    public void sendToSmp(Player p) {
        if (is(p, Realm.SMP)) {
            Msg.send(p, "&aYou are already in the SMP. Use &e/spawn&a to go to its spawn.");
            return;
        }
        leaveCurrent(p);
        set(p, Realm.SMP);
        PlayerUtil.reset(p, GameMode.SURVIVAL);
        plugin.hud().resetNameTags(p);
        Location back = plugin.store().get(p).loadState("smp", p);
        p.teleport(back != null ? back : plugin.smp().spawn());
        Msg.title(p, "&a&lSMP", "&7Survival - &e/sethome /home /claim /tpa /rtp");
    }

    public void sendToSkyPvp(Player p) {
        if (is(p, Realm.SKYPVP)) return;
        leaveCurrent(p);
        set(p, Realm.SKYPVP);
        plugin.hud().resetNameTags(p);
        plugin.skypvp().enter(p);
    }

    public void sendToBoxPvp(Player p) {
        if (is(p, Realm.BOXPVP)) return;
        leaveCurrent(p);
        set(p, Realm.BOXPVP);
        plugin.hud().resetNameTags(p);
        PlayerUtil.reset(p, GameMode.SURVIVAL);
        Location back = plugin.store().get(p).loadState("box", p);
        plugin.boxpvp().enter(p, back != null);
    }

    /** Called by the game manager before a player is put in an arena. */
    public void enterGame(Player p) {
        leaveCurrent(p);
        set(p, Realm.GAME);
        plugin.hud().resetNameTags(p);
    }
}
