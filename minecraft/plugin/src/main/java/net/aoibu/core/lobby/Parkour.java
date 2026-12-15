package net.aoibu.core.lobby;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.data.PlayerData;
import net.aoibu.core.realm.Realm;
import net.aoibu.core.util.Build;
import net.aoibu.core.util.ItemBuilder;
import net.aoibu.core.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A spiral of coloured blocks around the spire: start, checkpoint, finish on top, with a timer and a record. */
public class Parkour {
    private static final Material[] RAINBOW = {Material.RED_CONCRETE, Material.ORANGE_CONCRETE, Material.YELLOW_CONCRETE,
            Material.LIME_CONCRETE, Material.LIGHT_BLUE_CONCRETE, Material.BLUE_CONCRETE, Material.PURPLE_CONCRETE, Material.MAGENTA_CONCRETE};
    private static final int STEPS = 31;
    private static final int CHECKPOINT = 15;

    private final AoibuCore plugin;
    private final Map<UUID, Run> runs = new HashMap<>();
    private final File file;
    private final YamlConfiguration data;

    private static final class Run {
        final long start = System.currentTimeMillis();
        int[] checkpoint;
    }

    public Parkour(AoibuCore plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "parkour.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    /** Block positions of the course, bottom to top. */
    static List<int[]> course() {
        List<int[]> out = new ArrayList<>();
        double angle = Math.toRadians(-90);
        for (int k = 0; k < STEPS; k++) {
            double rad = 9 - 4.0 * k / (STEPS - 1);
            out.add(new int[]{(int) Math.round(Math.cos(angle) * rad), HubBuilder.Y + 1 + k / 2, (int) Math.round(Math.sin(angle) * rad)});
            angle += 2 * Math.asin(1.4 / rad);
        }
        return out;
    }

    static int[] startPlate() {
        int[] b = course().get(0);
        return new int[]{b[0], b[1] + 1, b[2]};
    }

    static int[] checkpointPlate() {
        int[] b = course().get(CHECKPOINT);
        return new int[]{b[0], b[1] + 1, b[2]};
    }

    static int[] finishPlate() {
        return new int[]{0, HubBuilder.SPIRE_TOP + 1, 0};
    }

    static void buildCourse(World w) {
        List<int[]> c = course();
        for (int k = 0; k < c.size(); k++) {
            int[] b = c.get(k);
            Build.set(w, b[0], b[1], b[2], RAINBOW[k % RAINBOW.length]);
        }
        int[] s = startPlate(), cp = checkpointPlate(), f = finishPlate();
        Build.set(w, s[0], s[1], s[2], Material.LIGHT_WEIGHTED_PRESSURE_PLATE);
        Build.set(w, cp[0], cp[1], cp[2], Material.HEAVY_WEIGHTED_PRESSURE_PLATE);
        Build.set(w, f[0], f[1], f[2], Material.LIGHT_WEIGHTED_PRESSURE_PLATE);
    }

    public boolean active(Player p) {
        return runs.containsKey(p.getUniqueId());
    }

    public String recordLine() {
        String name = data.getString("record.name");
        return name == null ? "&7No record yet - be the first!" : "&eRecord: &f" + name + " &7- &a" + secs(data.getLong("record.ms"));
    }

    private static boolean is(Block b, int[] pos) {
        return b.getX() == pos[0] && b.getY() == pos[1] && b.getZ() == pos[2];
    }

    private static String secs(long ms) {
        return String.format("%.2fs", ms / 1000.0);
    }

    /** A player stepped on a pressure plate in the lobby. */
    public void onPlate(Player p, Block b) {
        Run run = runs.get(p.getUniqueId());
        if (is(b, startPlate())) {
            if (run != null && System.currentTimeMillis() - run.start < 1500) return;
            Run fresh = new Run();
            fresh.checkpoint = startPlate();
            runs.put(p.getUniqueId(), fresh);
            p.setFlying(false);
            p.setAllowFlight(false);
            p.getInventory().setItem(3, new ItemBuilder(Material.LIGHT_WEIGHTED_PRESSURE_PLATE).name("&e&lBack to checkpoint &7(right click)")
                    .tag(plugin.actionKey(), "pk_cp").build());
            p.getInventory().setItem(5, new ItemBuilder(Material.RED_DYE).name("&c&lLeave parkour &7(right click)")
                    .tag(plugin.actionKey(), "pk_leave").build());
            Msg.title(p, "&d&lPARKOUR", "&7Climb to the crystal! Timer started.", 0, 30, 10);
            Msg.sound(p, Sound.BLOCK_NOTE_BLOCK_PLING, 1.6f);
        } else if (run != null && is(b, checkpointPlate())) {
            if (run.checkpoint != null && is(b, run.checkpoint)) return;
            run.checkpoint = checkpointPlate();
            Msg.bar(p, "&a&lCHECKPOINT! &7" + secs(System.currentTimeMillis() - run.start));
            Msg.sound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2f);
        } else if (run != null && is(b, finishPlate())) {
            finish(p, run);
        }
    }

    private void finish(Player p, Run run) {
        long ms = System.currentTimeMillis() - run.start;
        stop(p);
        PlayerData d = plugin.store().get(p);
        long best = d.yml().getLong("parkour.best", 0);
        boolean first = best == 0;
        if (first || ms < best) d.set("parkour.best", ms);
        Msg.title(p, "&a&lFINISHED!", "&f" + secs(ms) + (first || ms < best ? " &6&lNEW BEST!" : " &7(best " + secs(best) + ")"), 5, 70, 20);
        Msg.sound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f);
        p.getWorld().spawn(p.getLocation().add(0, 1, 0), Firework.class, fw -> {
            var meta = fw.getFireworkMeta();
            meta.addEffect(org.bukkit.FireworkEffect.builder().withColor(org.bukkit.Color.AQUA, org.bukkit.Color.FUCHSIA)
                    .with(org.bukkit.FireworkEffect.Type.STAR).withFlicker().build());
            meta.setPower(0);
            fw.setFireworkMeta(meta);
            fw.setPersistent(false);
        });
        if (first) {
            int reward = plugin.getConfig().getInt("lobby.parkour-reward", 100);
            d.addCoins(reward);
            Msg.send(p, "&6+" + reward + " coins &7for finishing the parkour the first time!");
        }
        long record = data.getLong("record.ms", 0);
        if (record == 0 || ms < record) {
            data.set("record.name", p.getName());
            data.set("record.ms", ms);
            try {
                data.save(file);
            } catch (IOException ignored) {
            }
            for (Player o : Bukkit.getOnlinePlayers()) {
                if (plugin.realms().is(o, Realm.LOBBY))
                    Msg.send(o, "&d&lPARKOUR RECORD! &f" + p.getName() + " &7climbed the spire in &a" + secs(ms) + "&7!");
            }
            plugin.lobby().refreshParkourHologram();
        }
    }

    public void toCheckpoint(Player p) {
        Run run = runs.get(p.getUniqueId());
        if (run == null) return;
        int[] c = run.checkpoint;
        Location to = new Location(p.getWorld(), c[0] + 0.5, c[1], c[2] + 0.5, p.getLocation().getYaw(), p.getLocation().getPitch());
        p.teleport(to);
        p.setFallDistance(0);
    }

    /** Ends the run without a result (also used when the player leaves the lobby). */
    public void stop(Player p) {
        if (runs.remove(p.getUniqueId()) == null) return;
        p.getInventory().setItem(3, null);
        p.getInventory().setItem(5, null);
        if (plugin.realms().is(p, Realm.LOBBY)) p.setAllowFlight(true);
    }

    public void leave(Player p) {
        if (!active(p)) return;
        stop(p);
        Msg.send(p, "&7You left the parkour.");
        p.teleport(plugin.lobby().spawn());
    }

    public void quit(Player p) {
        runs.remove(p.getUniqueId());
    }

    /** Every 5 ticks: timer in the action bar, back to the checkpoint after a fall. */
    public void tick() {
        for (UUID id : List.copyOf(runs.keySet())) {
            Player p = Bukkit.getPlayer(id);
            Run run = runs.get(id);
            if (p == null || run == null || !plugin.realms().is(p, Realm.LOBBY)) {
                runs.remove(id);
                continue;
            }
            Location l = p.getLocation();
            if (p.isInWater() || (((org.bukkit.entity.Entity) p).isOnGround() && l.getY() < run.checkpoint[1] - 2.5)) {
                toCheckpoint(p);
                Msg.bar(p, "&cYou fell! &7Back to the checkpoint.");
                continue;
            }
            Msg.bar(p, "&d&lPARKOUR &f" + secs(System.currentTimeMillis() - run.start));
        }
    }
}
