package net.aoibu.core;

import net.aoibu.core.auth.AuthListener;
import net.aoibu.core.auth.AuthManager;
import net.aoibu.core.data.PlayerStore;
import net.aoibu.core.rank.RankManager;
import net.aoibu.core.game.CombatTracker;
import net.aoibu.core.game.GameManager;
import net.aoibu.core.game.GameType;
import net.aoibu.core.lobby.HudManager;
import net.aoibu.core.lobby.LobbyManager;
import net.aoibu.core.modes.BoxPvP;
import net.aoibu.core.modes.SkyPvP;
import net.aoibu.core.realm.Realm;
import net.aoibu.core.realm.RealmManager;
import net.aoibu.core.smp.SmpManager;
import net.aoibu.core.util.Menu;
import net.aoibu.core.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class AoibuCore extends JavaPlugin {
    private PlayerStore store;
    private RealmManager realms;
    private LobbyManager lobby;
    private GameManager games;
    private SkyPvP skypvp;
    private BoxPvP boxpvp;
    private SmpManager smp;
    private CombatTracker combat;
    private HudManager hud;
    private RankManager ranks;
    private AuthManager auth;
    private NamespacedKey npcKey;
    private NamespacedKey actionKey;

    @Override
    public void onLoad() {
        net.aoibu.core.bedrock.GeyserSetup.apply(this);
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // add settings that are new in this version to an older config.yml
        getConfig().options().copyDefaults(true);
        saveConfig();
        reloadConfig(); // read the merged file back, so new sections are real values and not only defaults
        Msg.PREFIX = getConfig().getString("prefix", Msg.PREFIX);
        npcKey = new NamespacedKey(this, "npc");
        actionKey = new NamespacedKey(this, "action");

        store = new PlayerStore(this);
        combat = new CombatTracker();
        realms = new RealmManager(this);
        hud = new HudManager(this);
        ranks = new RankManager(this);
        ranks.load();
        auth = new AuthManager(this);
        games = new GameManager(this);
        games.cleanLeftovers();
        smp = new SmpManager(this);
        lobby = new LobbyManager(this);
        lobby.load();
        skypvp = new SkyPvP(this);
        skypvp.load();
        boxpvp = new BoxPvP(this);
        boxpvp.load();

        getServer().getPluginManager().registerEvents(new Menu.Listen(), this);
        getServer().getPluginManager().registerEvents(new AuthListener(auth), this);
        getServer().getPluginManager().registerEvents(new MainListener(this), this);
        Commands cmds = new Commands(this);
        for (String name : getDescription().getCommands().keySet()) {
            PluginCommand c = getCommand(name);
            if (c != null) {
                c.setExecutor(cmds);
                c.setTabCompleter(cmds);
            }
        }

        Bukkit.getScheduler().runTaskTimer(this, hud::tick, 20, 20);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            ranks.tick();
            hud.animate();
        }, 10, 2);
        Bukkit.getScheduler().runTaskTimer(this, lobby::tick, 20, 5);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            hud.tab();
            lobby.updateCounters();
        }, 40, 100);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (World w : Bukkit.getWorlds()) if (w.getName().startsWith("aoibu_")) w.setTime(6000);
        }, 100, 1200);
        Bukkit.getScheduler().runTaskTimer(this, store::saveAll, 20 * 300, 20 * 300);

        // players already online after /reload
        for (Player p : Bukkit.getOnlinePlayers()) {
            hud.create(p);
            realms.sendToLobby(p);
            ranks.apply(p);
        }
        getLogger().info("Login (/register, /login): " + (auth.enabled() ? "ON" : "OFF (online-mode is on, accounts are checked by Mojang)"));
        StringBuilder worlds = new StringBuilder();
        for (World w : Bukkit.getWorlds()) worlds.append(w.getName()).append(' ');
        getLogger().info("Worlds: " + worlds.toString().trim());
        getLogger().info("AoibuCore ready: lobby, SMP, SkyWars, BedWars, EggWars, Duels, SkyPvP, BoxPvP");
        net.aoibu.core.bedrock.GeyserSetup.report(this);
    }

    @Override
    public void onDisable() {
        if (games != null) games.shutdownAll();
        if (realms != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                Realm r = realms.get(p);
                if (r == Realm.SMP) store.get(p).saveState("smp", p);
                if (r == Realm.BOXPVP) store.get(p).saveState("box", p);
            }
        }
        if (store != null) store.saveAll();
        if (auth != null) auth.save();
        if (smp != null) smp.saveClaims();
    }

    /** Join a mode by name: smp, skypvp, boxpvp, skywars, bedwars, eggwars, duels, lobby. */
    public void joinMode(Player p, String mode) {
        if (auth.locked(p)) return;
        Realm r = realms.get(p);
        if ((r == Realm.SKYPVP || r == Realm.BOXPVP) && combat.inCombat(p)) {
            Msg.send(p, "&cYou are in combat! Wait a few seconds.");
            return;
        }
        switch (mode.toLowerCase()) {
            case "smp", "survival" -> realms.sendToSmp(p);
            case "skypvp" -> realms.sendToSkyPvp(p);
            case "boxpvp", "box" -> realms.sendToBoxPvp(p);
            case "lobby", "hub" -> realms.sendToLobby(p);
            default -> {
                GameType t = GameType.parse(mode);
                if (t == null) {
                    Msg.send(p, "&cUnknown mode. Try: &eskywars, bedwars, eggwars, duels, skypvp, boxpvp, smp");
                    return;
                }
                games.join(p, t);
            }
        }
    }

    public int countRealm(Realm r) {
        int n = 0;
        for (Player p : Bukkit.getOnlinePlayers()) if (realms.get(p) == r) n++;
        return n;
    }

    public String ipLine() {
        String a = getConfig().getString("server-address", "");
        if (a == null || a.isBlank()) a = System.getenv("SERVER_ADDRESS");
        return "&e" + (a == null || a.isBlank() ? "AOIBU" : a);
    }

    public PlayerStore store() { return store; }
    public RealmManager realms() { return realms; }
    public LobbyManager lobby() { return lobby; }
    public GameManager games() { return games; }
    public SkyPvP skypvp() { return skypvp; }
    public BoxPvP boxpvp() { return boxpvp; }
    public SmpManager smp() { return smp; }
    public CombatTracker combat() { return combat; }
    public HudManager hud() { return hud; }
    public RankManager ranks() { return ranks; }
    public AuthManager auth() { return auth; }
    public NamespacedKey npcKey() { return npcKey; }
    public NamespacedKey actionKey() { return actionKey; }
}
