package net.aoibu.core;

import net.aoibu.core.data.PlayerData;
import net.aoibu.core.game.Game;
import net.aoibu.core.realm.Realm;
import net.aoibu.core.util.ItemBuilder;
import net.aoibu.core.util.Menu;
import net.aoibu.core.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class Commands implements CommandExecutor, TabCompleter {
    private static final Set<String> SMP_ONLY = Set.of("sethome", "home", "delhome", "tpa", "tpaccept", "tpdeny", "rtp", "claim", "unclaim", "trust", "untrust");
    private final AoibuCore plugin;

    public Commands(AoibuCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String name = cmd.getName().toLowerCase();
        if (name.equals("aoibu")) {
            admin(sender, args);
            return true;
        }
        if (name.equals("rank")) {
            plugin.ranks().command(sender, args);
            return true;
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (SMP_ONLY.contains(name) && !plugin.realms().is(p, Realm.SMP)) {
            Msg.send(p, "&cThis command works in the SMP. Type &e/smp &cfirst.");
            return true;
        }
        switch (name) {
            case "register" -> plugin.auth().register(p, args);
            case "login" -> plugin.auth().login(p, args);
            case "changepassword" -> plugin.auth().changePassword(p, args);
            case "fly" -> {
                if (!plugin.ranks().of(p).fly() && !p.hasPermission("aoibu.admin")) {
                    Msg.send(p, "&cYou need a rank to fly in the lobby.");
                } else if (!plugin.realms().is(p, Realm.LOBBY)) {
                    Msg.send(p, "&cYou can only fly in the lobby.");
                } else if (MainListener.flying.remove(p.getUniqueId())) {
                    p.setFlying(false);
                    Msg.send(p, "&7Flight &cOFF&7. Double jump is back.");
                } else {
                    MainListener.flying.add(p.getUniqueId());
                    p.setAllowFlight(true);
                    p.setFlying(true);
                    Msg.send(p, "&7Flight &aON&7. Double tap jump to fly.");
                }
            }
            case "parkour" -> {
                if (!plugin.realms().is(p, Realm.LOBBY)) plugin.realms().sendToLobby(p);
                p.teleport(plugin.lobby().spawn().clone().add(0, 0, 3.5));
                Msg.send(p, "&7The parkour starts at the &dgold plate &7next to the fountain. Climb to the crystal!");
            }
            case "lobby" -> plugin.joinMode(p, "lobby");
            case "play" -> {
                if (args.length == 0) plugin.lobby().openMenu(p);
                else plugin.joinMode(p, args[0]);
            }
            case "games" -> plugin.lobby().openMenu(p);
            case "smp", "skypvp", "boxpvp", "skywars", "bedwars", "eggwars", "duels" -> plugin.joinMode(p, name);
            case "duel" -> {
                if (args.length == 0) {
                    Msg.send(p, "&7Use &e/duel <player> &7or &e/duel accept&7. Quick match: &e/duels");
                } else if (args[0].equalsIgnoreCase("accept")) {
                    plugin.games().accept(p);
                } else {
                    Player t = Bukkit.getPlayerExact(args[0]);
                    if (t == null) Msg.send(p, "&cPlayer not found.");
                    else plugin.games().invite(p, t);
                }
            }
            case "stats" -> {
                OfflinePlayer target = p;
                if (args.length > 0) {
                    Player t = Bukkit.getPlayerExact(args[0]);
                    if (t != null) target = t;
                }
                openStats(plugin, p, target);
            }
            case "coins" -> Msg.send(p, "&7You have &6" + plugin.store().get(p).coins() + " coins&7. Spend them in &6/boxpvp &7(shop).");
            case "kit" -> {
                if (plugin.realms().is(p, Realm.SKYPVP)) plugin.skypvp().openKits(p);
                else Msg.send(p, "&cKits are for SkyPvP: &e/skypvp");
            }
            case "shop" -> {
                if (plugin.realms().is(p, Realm.BOXPVP)) plugin.boxpvp().openShop(p);
                else Msg.send(p, "&cThe shop is in BoxPvP: &e/boxpvp");
            }
            case "spawn" -> {
                Realm r = plugin.realms().get(p);
                if ((r == Realm.SKYPVP || r == Realm.BOXPVP) && plugin.combat().inCombat(p)) {
                    Msg.send(p, "&cYou are in combat!");
                    return true;
                }
                switch (r) {
                    case SMP -> p.teleport(plugin.smp().spawn());
                    case SKYPVP -> p.teleport(plugin.skypvp().spawn());
                    case BOXPVP -> p.teleport(plugin.boxpvp().spawn());
                    default -> plugin.realms().sendToLobby(p);
                }
            }
            case "sethome" -> plugin.smp().setHome(p, args.length > 0 ? args[0] : "home");
            case "home" -> plugin.smp().home(p, args.length > 0 ? args[0] : null);
            case "delhome" -> plugin.smp().delHome(p, args.length > 0 ? args[0] : "home");
            case "tpa" -> {
                Player t = args.length > 0 ? Bukkit.getPlayerExact(args[0]) : null;
                if (t == null) Msg.send(p, "&cUse /tpa <player>");
                else plugin.smp().tpa(p, t);
            }
            case "tpaccept" -> plugin.smp().tpAccept(p, true);
            case "tpdeny" -> plugin.smp().tpAccept(p, false);
            case "rtp" -> plugin.smp().rtp(p);
            case "claim" -> plugin.smp().claim(p);
            case "unclaim" -> plugin.smp().unclaim(p);
            case "trust", "untrust" -> {
                if (args.length == 0) {
                    Msg.send(p, "&cUse /" + name + " <player>");
                    return true;
                }
                OfflinePlayer t = Bukkit.getOfflinePlayer(args[0]);
                plugin.smp().trust(p, t, name.equals("trust"));
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void admin(CommandSender s, String[] args) {
        if (!s.hasPermission("aoibu.admin")) {
            Msg.send(s, "&cNo permission.");
            return;
        }
        String sub = args.length > 0 ? args[0].toLowerCase() : "help";
        switch (sub) {
            case "reload" -> {
                plugin.reloadConfig();
                Msg.PREFIX = plugin.getConfig().getString("prefix", Msg.PREFIX);
                plugin.ranks().load();
                for (Player o : Bukkit.getOnlinePlayers()) plugin.ranks().apply(o);
                Msg.send(s, "&aConfig reloaded.");
            }
            case "setsmpspawn" -> {
                if (s instanceof Player p) {
                    if (!plugin.smp().isSmpWorld(p.getWorld())) {
                        Msg.send(s, "&cStand in the SMP world.");
                        return;
                    }
                    plugin.smp().setSpawn(p.getLocation());
                    Msg.send(s, "&aSMP spawn set.");
                }
            }
            case "forcestart" -> {
                if (s instanceof Player p) {
                    Game g = plugin.games().get(p);
                    if (g == null) Msg.send(s, "&cYou are not in a game.");
                    else {
                        g.forceStart();
                        Msg.send(s, "&aStarting.");
                    }
                }
            }
            case "games" -> {
                Msg.send(s, "&eRunning arenas: " + plugin.games().all().size());
                for (Game g : plugin.games().sorted())
                    Msg.raw(s, " &7- &f" + g.type.display + " #" + g.id + " &7" + g.state() + " &a" + g.size() + "&7/" + g.maxPlayers());
            }
            case "unregister", "resetpassword" -> {
                if (args.length < 2) {
                    Msg.send(s, "&c/aoibu unregister <player>");
                    return;
                }
                plugin.auth().unregister(s, args[1]);
            }
            case "givecoins" -> {
                if (args.length < 3) {
                    Msg.send(s, "&c/aoibu givecoins <player> <amount>");
                    return;
                }
                OfflinePlayer t = Bukkit.getOfflinePlayer(args[1]);
                try {
                    int n = Integer.parseInt(args[2]);
                    PlayerData d = plugin.store().get(t);
                    d.addCoins(n);
                    if (!t.isOnline()) d.save(plugin.getLogger());
                    Msg.send(s, "&aGave " + n + " coins to " + t.getName() + ".");
                } catch (NumberFormatException e) {
                    Msg.send(s, "&cNot a number.");
                }
            }
            default -> {
                Msg.send(s, "&e/aoibu reload &7- reload config.yml");
                Msg.send(s, "&e/aoibu setsmpspawn &7- set the SMP spawn where you stand");
                Msg.send(s, "&e/aoibu forcestart &7- start the game you are waiting in");
                Msg.send(s, "&e/aoibu games &7- list running arenas");
                Msg.send(s, "&e/aoibu givecoins <player> <amount>");
                Msg.send(s, "&e/rank set <player> <rank> [days] &7- give a rank, &e/rank list");
                Msg.send(s, "&e/aoibu unregister <player> &7- reset a forgotten password");
                Msg.send(s, "&7Build in the lobby/SkyPvP/BoxPvP: op + &e/gamemode creative");
            }
        }
    }

    public static void openStats(AoibuCore plugin, Player viewer, OfflinePlayer target) {
        PlayerData d = plugin.store().get(target);
        Menu m = new Menu("&8Stats: " + target.getName(), 3);
        m.set(10, statItem(Material.GRASS_BLOCK, "&a&lSkyWars", d, "skywars", "wins", "kills", "deaths", "games"), null);
        m.set(11, statItem(Material.RED_BED, "&c&lBedWars", d, "bedwars", "wins", "kills", "final_kills", "beds_broken", "deaths", "games"), null);
        m.set(12, statItem(Material.DRAGON_EGG, "&e&lEggWars", d, "eggwars", "wins", "kills", "final_kills", "eggs_broken", "deaths", "games"), null);
        m.set(13, statItem(Material.IRON_SWORD, "&6&lDuels", d, "duels", "wins", "kills", "deaths", "games"), null);
        m.set(14, statItem(Material.FEATHER, "&d&lSkyPvP", d, "skypvp", "kills", "deaths", "best_streak"), null);
        m.set(15, statItem(Material.DIAMOND_PICKAXE, "&6&lBoxPvP", d, "boxpvp", "kills", "deaths"), null);
        m.set(16, new ItemBuilder(Material.GOLD_INGOT).name("&6&lCoins: " + d.coins()).lore("&7Earn coins by winning and killing.", "&7Spend them in the BoxPvP shop.").build(), null);
        m.fill().open(viewer);
    }

    private static org.bukkit.inventory.ItemStack statItem(Material icon, String name, PlayerData d, String mode, String... keys) {
        List<String> lore = new ArrayList<>();
        for (String k : keys) {
            String label = Character.toUpperCase(k.charAt(0)) + k.substring(1).replace('_', ' ');
            lore.add("&7" + label + ": &f" + d.stat(mode, k));
        }
        int kills = d.stat(mode, "kills"), deaths = d.stat(mode, "deaths");
        lore.add("&7K/D: &f" + String.format("%.2f", deaths == 0 ? kills : (double) kills / deaths));
        return new ItemBuilder(icon).name(name).lore(lore).build();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        String name = cmd.getName().toLowerCase();
        List<String> out = new ArrayList<>();
        if (name.equals("rank") && args.length >= 2) {
            String a2 = args[args.length - 1].toLowerCase();
            List<String> opts = new ArrayList<>();
            if (args.length == 2) for (Player p : Bukkit.getOnlinePlayers()) opts.add(p.getName());
            if (args.length == 3 && (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("give"))) opts.addAll(plugin.ranks().all().keySet());
            for (String o : opts) if (o.toLowerCase().startsWith(a2)) out.add(o);
            return out;
        }
        if (args.length != 1) return out;
        String a = args[0].toLowerCase();
        List<String> options = switch (name) {
            case "play" -> List.of("skywars", "bedwars", "eggwars", "duels", "skypvp", "boxpvp", "smp");
            case "aoibu" -> List.of("reload", "setsmpspawn", "forcestart", "games", "givecoins", "unregister");
            case "rank" -> List.of("list", "set", "remove", "info");
            case "home", "delhome" -> sender instanceof Player p ? new ArrayList<>(plugin.store().get(p).homes()) : List.of();
            case "duel", "tpa", "trust", "untrust", "stats" -> {
                List<String> names = new ArrayList<>();
                if (name.equals("duel")) names.add("accept");
                for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
                yield names;
            }
            default -> List.of();
        };
        for (String o : options) if (o.toLowerCase().startsWith(a)) out.add(o);
        return out;
    }
}
