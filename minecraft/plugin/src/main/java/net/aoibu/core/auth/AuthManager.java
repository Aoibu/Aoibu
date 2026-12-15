package net.aoibu.core.auth;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * /register and /login for servers that let players without a paid account in (online-mode=false).
 * Bedrock players are already checked by Xbox, so they skip it. Passwords are stored as PBKDF2 hashes.
 */
public class AuthManager {
    private static final int ITERATIONS = 60_000;
    private final AoibuCore plugin;
    private final File file;
    private YamlConfiguration accounts;
    private final Set<UUID> locked = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Integer> attempts = new HashMap<>();
    private final Map<UUID, BukkitTask> reminders = new HashMap<>();
    private final Map<UUID, Runnable> onLogin = new HashMap<>();
    private final SecureRandom random = new SecureRandom();

    public AuthManager(AoibuCore plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "accounts.yml");
        this.accounts = YamlConfiguration.loadConfiguration(file);
    }

    public boolean enabled() {
        String mode = plugin.getConfig().getString("login.enabled", "auto");
        if (mode.equalsIgnoreCase("auto")) return !Bukkit.getOnlineMode();
        return mode.equalsIgnoreCase("true");
    }

    /** Floodgate (Bedrock) players have UUIDs that start with 16 zeros. */
    public static boolean bedrock(UUID id) {
        return id.getMostSignificantBits() == 0;
    }

    public boolean locked(Player p) {
        return locked.contains(p.getUniqueId());
    }

    private String key(String name) {
        return "accounts." + name.toLowerCase(Locale.ROOT);
    }

    public boolean registered(String name) {
        return accounts.isConfigurationSection(key(name));
    }

    // ------------------------------------------------------------------ join flow
    /** Before the player is let in (async thread). */
    public void preLogin(AsyncPlayerPreLoginEvent e) {
        if (!enabled() || bedrock(e.getUniqueId())) return;
        String name = e.getName();
        String stored = accounts.getString(key(name) + ".name");
        if (stored != null && !stored.equals(name)) {
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                    Msg.c("&cThis name is registered as &f" + stored + "&c.\n&7Join with exactly that name (same capital letters)."));
            return;
        }
        Player online = Bukkit.getPlayerExact(name);
        if (online != null && !locked(online)) {
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, Msg.c("&cA player with this name is already online."));
        }
    }

    /** On join: lets the player in, or locks them until they log in. {@code welcome} runs once they are in. */
    public void join(Player p, Runnable welcome) {
        if (!enabled() || bedrock(p.getUniqueId())) {
            welcome.run();
            return;
        }
        String base = key(p.getName());
        String ip = ip(p);
        long sessionMs = plugin.getConfig().getLong("login.session-minutes", 30) * 60_000L;
        if (registered(p.getName()) && ip != null && ip.equals(accounts.getString(base + ".ip"))
                && System.currentTimeMillis() - accounts.getLong(base + ".last-seen") < sessionMs) {
            welcome.run();
            Msg.send(p, "&aLogged in automatically (same device).");
            return;
        }
        locked.add(p.getUniqueId());
        onLogin.put(p.getUniqueId(), welcome);
        p.getInventory().clear();
        p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, PotionEffect.INFINITE_DURATION, 1, false, false));
        boolean reg = registered(p.getName());
        int timeout = plugin.getConfig().getInt("login.timeout-seconds", 90);
        long started = System.currentTimeMillis();
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!p.isOnline() || !locked(p)) return;
            long left = timeout - (System.currentTimeMillis() - started) / 1000;
            if (left <= 0) {
                p.kick(Msg.c("&cYou took too long to log in."));
                return;
            }
            if (registered(p.getName())) {
                Msg.title(p, "&b&lLOGIN", "&f/login &e<password>", 0, 45, 0);
                Msg.bar(p, "&7Type &e/login <password> &7(" + left + "s)");
            } else {
                Msg.title(p, "&a&lREGISTER", "&f/register &e<password> <password>", 0, 45, 0);
                Msg.bar(p, "&7Choose a password: &e/register <password> <password> &7(" + left + "s)");
            }
        }, 10, 40);
        reminders.put(p.getUniqueId(), task);
        Msg.raw(p, "&8&m                                        ");
        if (reg) {
            Msg.raw(p, "  &b&lWelcome back, &f" + p.getName());
            Msg.raw(p, "  &7Log in with: &e/login <password>");
        } else {
            Msg.raw(p, "  &a&lWelcome, &f" + p.getName() + "&a!");
            Msg.raw(p, "  &7Protect your name with a password:");
            Msg.raw(p, "  &e/register <password> <password>");
            Msg.raw(p, "  &8(the same password twice, at least 4 characters)");
        }
        Msg.raw(p, "&8&m                                        ");
    }

    public void quit(Player p) {
        BukkitTask t = reminders.remove(p.getUniqueId());
        if (t != null) t.cancel();
        onLogin.remove(p.getUniqueId());
        attempts.remove(p.getUniqueId());
        boolean wasLocked = locked.remove(p.getUniqueId());
        if (!wasLocked && enabled() && !bedrock(p.getUniqueId()) && registered(p.getName())) {
            accounts.set(key(p.getName()) + ".last-seen", System.currentTimeMillis());
            accounts.set(key(p.getName()) + ".ip", ip(p));
            save();
        }
    }

    private void unlock(Player p) {
        locked.remove(p.getUniqueId());
        attempts.remove(p.getUniqueId());
        BukkitTask t = reminders.remove(p.getUniqueId());
        if (t != null) t.cancel();
        p.removePotionEffect(PotionEffectType.BLINDNESS);
        p.clearTitle();
        accounts.set(key(p.getName()) + ".ip", ip(p));
        accounts.set(key(p.getName()) + ".last-seen", System.currentTimeMillis());
        save();
        Msg.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.4f);
        Runnable welcome = onLogin.remove(p.getUniqueId());
        if (welcome != null) welcome.run();
    }

    // ------------------------------------------------------------------ commands
    public void register(Player p, String[] args) {
        if (!enabled() || bedrock(p.getUniqueId())) {
            Msg.send(p, "&7You don't need a password on this server.");
            return;
        }
        if (registered(p.getName())) {
            Msg.send(p, locked(p) ? "&cYou already have an account. Use &e/login <password>" : "&cYou are already registered.");
            return;
        }
        if (args.length < 2 || !args[0].equals(args[1])) {
            Msg.send(p, "&cType the same password twice: &e/register <password> <password>");
            return;
        }
        String pw = args[0];
        if (pw.length() < 4 || pw.length() > 64) {
            Msg.send(p, "&cThe password needs 4 to 64 characters.");
            return;
        }
        if (pw.equalsIgnoreCase(p.getName())) {
            Msg.send(p, "&cDon't use your name as password.");
            return;
        }
        String name = p.getName();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            String hash = hash(pw);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!p.isOnline() || registered(name)) return;
                accounts.set(key(name) + ".name", name);
                accounts.set(key(name) + ".hash", hash);
                accounts.set(key(name) + ".registered", System.currentTimeMillis());
                Msg.send(p, "&aRegistered! &7Next time log in with &e/login <password>");
                unlock(p);
            });
        });
    }

    public void login(Player p, String[] args) {
        if (!locked(p)) {
            Msg.send(p, "&7You are already logged in.");
            return;
        }
        if (!registered(p.getName())) {
            Msg.send(p, "&cYou have no account yet. &e/register <password> <password>");
            return;
        }
        if (args.length < 1) {
            Msg.send(p, "&c/login <password>");
            return;
        }
        String stored = accounts.getString(key(p.getName()) + ".hash");
        String pw = args[0];
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            boolean ok = verify(pw, stored);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!p.isOnline() || !locked(p)) return;
                if (ok) {
                    Msg.send(p, "&aLogged in. Welcome back!");
                    unlock(p);
                    return;
                }
                int n = attempts.merge(p.getUniqueId(), 1, Integer::sum);
                int max = plugin.getConfig().getInt("login.max-attempts", 5);
                if (n >= max) p.kick(Msg.c("&cWrong password too many times."));
                else Msg.send(p, "&cWrong password. &7(" + (max - n) + " tries left)");
            });
        });
    }

    public void changePassword(Player p, String[] args) {
        if (locked(p) || !registered(p.getName())) {
            Msg.send(p, "&cLog in first.");
            return;
        }
        if (args.length < 2) {
            Msg.send(p, "&c/changepassword <old password> <new password>");
            return;
        }
        String stored = accounts.getString(key(p.getName()) + ".hash");
        String name = p.getName();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            boolean ok = verify(args[0], stored);
            String hash = ok ? hash(args[1]) : null;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!ok) {
                    Msg.send(p, "&cThe old password is wrong.");
                    return;
                }
                if (args[1].length() < 4) {
                    Msg.send(p, "&cThe new password needs at least 4 characters.");
                    return;
                }
                accounts.set(key(name) + ".hash", hash);
                save();
                Msg.send(p, "&aPassword changed.");
            });
        });
    }

    /** Admin: forget a player's password so they can register again. */
    public void unregister(CommandSender s, String name) {
        if (!registered(name)) {
            Msg.send(s, "&c" + name + " has no account.");
            return;
        }
        accounts.set(key(name), null);
        save();
        Msg.send(s, "&aRemoved the account of " + name + ". They can /register again.");
        Player p = Bukkit.getPlayerExact(name);
        if (p != null) p.kick(Msg.c("&eYour password was reset. Join again and use /register."));
    }

    // ------------------------------------------------------------------ helpers
    private static String ip(Player p) {
        InetSocketAddress a = p.getAddress();
        return a == null || a.getAddress() == null ? null : a.getAddress().getHostAddress();
    }

    private String hash(String password) {
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        byte[] h = pbkdf2(password, salt, ITERATIONS);
        Base64.Encoder b = Base64.getEncoder();
        return "pbkdf2$" + ITERATIONS + "$" + b.encodeToString(salt) + "$" + b.encodeToString(h);
    }

    private static boolean verify(String password, String stored) {
        if (stored == null) return false;
        String[] parts = stored.split("\\$");
        if (parts.length != 4) return false;
        try {
            int it = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            return MessageDigest.isEqual(expected, pbkdf2(password, salt, it));
        } catch (Exception e) {
            return false;
        }
    }

    private static byte[] pbkdf2(String password, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public void save() {
        try {
            accounts.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save accounts.yml: " + e.getMessage());
        }
    }
}
