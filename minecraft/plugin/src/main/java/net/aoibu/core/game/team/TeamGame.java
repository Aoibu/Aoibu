package net.aoibu.core.game.team;

import net.aoibu.core.AoibuCore;
import net.aoibu.core.game.Game;
import net.aoibu.core.game.GameState;
import net.aoibu.core.game.GameType;
import net.aoibu.core.game.map.MapKit;
import net.aoibu.core.util.Build;
import net.aoibu.core.util.ItemBuilder;
import net.aoibu.core.util.Menu;
import net.aoibu.core.util.Msg;
import net.aoibu.core.util.PlayerUtil;
import net.aoibu.core.util.Sidebar;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Shared logic for BedWars and EggWars: 4 teams, islands, generators, shops, respawning. */
public abstract class TeamGame extends Game {
    protected static final int Y = 64;
    protected static final int D = 40;
    protected final List<GameTeam> teams = GameTeam.defaults();
    protected final Map<UUID, GameTeam> teamOf = new HashMap<>();
    protected final List<Generator> generators = new ArrayList<>();
    protected final Map<Long, Generator> generatorBases = new HashMap<>();
    protected final Map<UUID, Integer> respawning = new HashMap<>();
    private BukkitTask generatorTask;

    protected TeamGame(AoibuCore plugin, GameType type, int id) {
        super(plugin, type, id);
    }

    protected abstract String coreName();

    protected abstract void buildTeamIsland(GameTeam t, int cx, int cz, BlockFace out, BlockFace right);

    protected abstract void buildMiddle();

    protected abstract List<ShopItem> shop(GameTeam t);

    protected abstract void giveKit(Player p, GameTeam t);

    protected abstract void handleLoot(Player victim, Player killer, boolean voidDeath);

    protected void onSecond() {
    }

    protected int suddenDeathAt() {
        return 25 * 60;
    }

    protected int timeLimit() {
        return 35 * 60;
    }

    @Override
    protected int mapRadiusChunks() {
        return 4;
    }

    // ---------------------------------------------------------------- map
    @Override
    protected void build() {
        BlockFace[] outs = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
        for (int i = 0; i < 4; i++) {
            GameTeam t = teams.get(i);
            BlockFace out = outs[i];
            BlockFace right = outs[(i + 1) % 4];
            int cx = out.getModX() * D, cz = out.getModZ() * D;
            int ox = out.getModX(), oz = out.getModZ(), rx = right.getModX(), rz = right.getModZ();
            MapKit.island(world, cx, Y, cz, 10.5, theme, random);
            Material con = MapKit.concrete(t.wool), ter = MapKit.terracotta(t.wool);
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++)
                    MapKit.set(world, cx + dx, Y, cz + dz, Math.abs(dx) == 2 || Math.abs(dz) == 2 ? ter : con);
            MapKit.set(world, cx, Y, cz, MapKit.glazed(t.wool));
            // a path of team colour towards the middle
            for (int k = 3; k <= 9; k++)
                for (int s = -1; s <= 1; s++)
                    if (!MapKit.air(world, cx - ox * k + rx * s, Y, cz - oz * k + rz * s))
                        MapKit.set(world, cx - ox * k + rx * s, Y, cz - oz * k + rz * s, s == 0 ? con : theme.floor);
            MapKit.lamp(world, cx - ox * 6 + rx * 2, Y + 1, cz - oz * 6 + rz * 2, theme, 3);
            MapKit.lamp(world, cx - ox * 6 - rx * 2, Y + 1, cz - oz * 6 - rz * 2, theme, 3);
            MapKit.flag(world, cx + ox * 6 + rx * 4, Y + 1, cz + oz * 6 + rz * 4, rx, rz, theme, t.wool);
            MapKit.tree(world, cx + ox * 6 - rx * 4, Y + 1, cz + oz * 6 - rz * 4, theme, random);
            Location spawn = new Location(world, cx + 0.5, Y + 1, cz + 0.5);
            spawn.setDirection(new Location(world, 0.5, Y + 1, 0.5).toVector().subtract(spawn.toVector()));
            t.spawn = spawn;
            buildTeamIsland(t, cx, cz, out, right);
            MapKit.scatter(world, cx, Y, cz, 10.5, theme, random, 0.22);
        }
        buildMiddle();
        MapKit.debris(world, 0, Y - 6, 0, 34, theme, random, 12);
        // waiting room high above the middle
        MapKit.plaza(world, 0, 120, 0, 6.5, theme);
        for (int a = 0; a < 360; a += 3) {
            double r = Math.toRadians(a);
            int x = (int) Math.round(Math.cos(r) * 7), z = (int) Math.round(Math.sin(r) * 7);
            for (int y = 121; y <= 123; y++) Build.set(world, x, y, z, Material.GLASS);
        }
        generatorTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (state == GameState.INGAME) for (Generator g : generators) g.tick(5);
        }, 5, 5);
    }

    protected Location at(int x, int y, int z) {
        return new Location(world, x + 0.5, y, z + 0.5);
    }

    protected Generator generator(int x, int z, Material base, Material item, String label, int level, int max, boolean holo, int... intervals) {
        Build.set(world, x, Y, z, base);
        Generator g = new Generator(at(x, Y + 1, z), item, label, level, max, holo, intervals);
        generators.add(g);
        generatorBases.put(Build.key(x, Y, z), g);
        return g;
    }

    protected void shopNpc(int x, int z, String name, String tag, Location lookAt) {
        Location l = at(x, Y + 1, z);
        l.setDirection(lookAt.toVector().subtract(l.toVector()));
        npc(l, name, tag);
    }

    @Override
    protected Location waitingSpawn(int index) {
        return new Location(world, 0.5, 121, 0.5);
    }

    @Override
    protected Location spectatorSpawn() {
        return new Location(world, 0.5, Y + 25, 0.5, 0, 60);
    }

    @Override
    public int voidLevel() {
        return Y - 40;
    }

    // ---------------------------------------------------------------- start
    @Override
    protected void start() {
        Build.fill(world, -8, 120, -8, 8, 123, 8, Material.AIR);
        List<UUID> shuffled = new ArrayList<>(players);
        Collections.shuffle(shuffled, random);
        int used = Math.min(teams.size(), shuffled.size());
        for (int i = 0; i < shuffled.size(); i++) {
            GameTeam t = teams.get(i % used);
            t.members.add(shuffled.get(i));
            t.used = true;
            teamOf.put(shuffled.get(i), t);
        }
        for (GameTeam t : teams) {
            if (!t.used) {
                for (Block b : t.core) b.setType(Material.AIR, false);
                t.coreAlive = false;
                t.eliminated = true;
            }
        }
        for (Player p : online()) {
            GameTeam t = teamOf.get(p.getUniqueId());
            respawn(p);
            Msg.title(p, t.display() + " Team", "&7Protect your " + coreName().toLowerCase() + "!", 5, 60, 10);
            Msg.send(p, "&7You are in the " + t.display() + " &7team. Buy items from the &aShop &7villager.");
        }
        applyNameTags();
    }

    private void applyNameTags() {
        for (Player viewer : online()) {
            Sidebar sb = plugin.hud().sidebar(viewer);
            if (sb == null) continue;
            for (GameTeam t : teams) {
                if (!t.used) continue;
                List<String> names = new ArrayList<>();
                for (UUID u : t.members) {
                    Player m = Bukkit.getPlayer(u);
                    if (m != null) names.add(m.getName());
                }
                sb.setNameTeam(t.id, t.text, t.color + "[" + t.name.charAt(0) + "] ", names);
            }
        }
    }

    protected void respawn(Player p) {
        GameTeam t = teamOf.get(p.getUniqueId());
        if (t == null) return;
        PlayerUtil.reset(p, GameMode.SURVIVAL);
        p.teleport(t.spawn);
        giveKit(p, t);
        alive.add(p.getUniqueId());
    }

    // ---------------------------------------------------------------- loop
    @Override
    protected void secondTick() {
        Iterator<Map.Entry<UUID, Integer>> it = respawning.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> e = it.next();
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null) {
                it.remove();
                continue;
            }
            int left = e.getValue() - 1;
            if (left <= 0) {
                it.remove();
                respawn(p);
                Msg.title(p, "&a&lRESPAWNED", "", 0, 20, 10);
            } else {
                e.setValue(left);
                Msg.title(p, "&c&lYOU DIED", "&eRespawning in &c" + left + "s", 0, 25, 0);
            }
        }
        for (Generator g : generators) g.updateHologram(showUpgradeHints());
        applyUpgrades();
        onSecond();
        if (elapsed == suddenDeathAt() - 60) broadcast("&c&lAll " + coreName().toLowerCase() + "s will be destroyed in 1 minute!");
        if (elapsed == suddenDeathAt()) {
            for (GameTeam t : teams) if (t.coreAlive) destroyCore(t, null);
            broadcast("&c&lSUDDEN DEATH! &7All " + coreName().toLowerCase() + "s are gone.");
        }
        if (elapsed >= timeLimit()) end(Set.of(), "");
    }

    protected boolean showUpgradeHints() {
        return false;
    }

    protected void applyUpgrades() {
        for (UUID u : alive) {
            Player p = Bukkit.getPlayer(u);
            GameTeam t = teamOf.get(u);
            if (p == null || t == null) continue;
            int sharp = t.upgrade("sharp"), prot = t.upgrade("prot"), haste = t.upgrade("haste");
            if (sharp > 0) {
                for (ItemStack i : p.getInventory().getStorageContents()) {
                    if (i == null) continue;
                    String n = i.getType().name();
                    if ((n.endsWith("_SWORD") || n.endsWith("_AXE")) && i.getEnchantmentLevel(Enchantment.SHARPNESS) < sharp)
                        i.addUnsafeEnchantment(Enchantment.SHARPNESS, sharp);
                }
            }
            if (prot > 0) {
                for (ItemStack i : p.getInventory().getArmorContents()) {
                    if (i != null && i.getEnchantmentLevel(Enchantment.PROTECTION) < prot)
                        i.addUnsafeEnchantment(Enchantment.PROTECTION, prot);
                }
            }
            if (haste > 0) p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 60, haste - 1, true, false));
        }
    }

    // ---------------------------------------------------------------- death & winning
    @Override
    protected String nameOf(Player p) {
        GameTeam t = teamOf.get(p.getUniqueId());
        return (t == null ? "&f" : t.color) + p.getName();
    }

    @Override
    public boolean friendly(Player a, Player b) {
        GameTeam ta = teamOf.get(a.getUniqueId());
        return ta != null && ta == teamOf.get(b.getUniqueId());
    }

    @Override
    public boolean hunger() {
        return false;
    }

    @Override
    protected void onDeath(Player victim, Player killer, boolean voidDeath) {
        GameTeam t = teamOf.get(victim.getUniqueId());
        handleLoot(victim, killer, voidDeath);
        boolean fin = t == null || !t.coreAlive;
        broadcast(deathMessage(victim, killer, voidDeath) + (fin ? " &b&lFINAL KILL!" : ""));
        if (fin && killer != null) plugin.store().get(killer).addStat(type.id, "final_kills", 1);
        makeSpectator(victim);
        if (fin) {
            Msg.title(victim, "&c&lELIMINATED", "&7Type &e/play " + type.id + " &7to play again", 5, 60, 10);
        } else {
            respawning.put(victim.getUniqueId(), 5);
            Msg.title(victim, "&c&lYOU DIED", "&eRespawning in &c5s", 0, 25, 0);
        }
        checkWin();
    }

    @Override
    protected void onLeave(Player p, boolean wasAlive) {
        respawning.remove(p.getUniqueId());
        GameTeam t = teamOf.remove(p.getUniqueId());
        if (t != null) t.members.remove(p.getUniqueId());
    }

    protected boolean teamAlive(GameTeam t) {
        if (!t.used) return false;
        for (UUID u : t.members) if (alive.contains(u) || respawning.containsKey(u)) return true;
        return false;
    }

    @Override
    protected void checkWin() {
        if (state != GameState.INGAME) return;
        List<GameTeam> left = new ArrayList<>();
        for (GameTeam t : teams) {
            if (teamAlive(t)) left.add(t);
            else if (t.used && !t.eliminated) {
                t.eliminated = true;
                if (t.coreAlive) {
                    for (Block b : t.core) b.setType(Material.AIR, false);
                    t.coreAlive = false;
                }
                broadcast("&c&lTEAM ELIMINATED > " + t.display() + " &7has been eliminated!");
            }
        }
        if (left.size() == 1) {
            GameTeam w = left.get(0);
            end(new HashSet<>(w.members), w.display() + " Team");
        } else if (left.isEmpty()) {
            end(Set.of(), "");
        }
    }

    public void destroyCore(GameTeam t, Player by) {
        if (!t.coreAlive) return;
        for (Block b : t.core) b.setType(Material.AIR, false);
        t.coreAlive = false;
        String what = coreName().toUpperCase();
        if (by != null) {
            broadcast("&f&l" + what + " DESTRUCTION > " + t.display() + " " + coreName() + " &7was destroyed by " + nameOf(by) + "&7!");
            plugin.store().get(by).addStat(type.id, coreName().toLowerCase() + "s_broken", 1);
        }
        soundAll(Sound.ENTITY_ENDER_DRAGON_GROWL, 1f);
        for (UUID u : t.members) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) Msg.title(p, "&c&l" + what + " DESTROYED!", "&7You will no longer respawn!", 5, 50, 10);
        }
    }

    protected GameTeam coreOwner(Block b) {
        for (GameTeam t : teams) if (t.core.contains(b)) return t;
        return null;
    }

    // ---------------------------------------------------------------- blocks
    @Override
    public void onBreak(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (state != GameState.INGAME) {
            e.setCancelled(true);
            return;
        }
        GameTeam owner = coreOwner(b);
        if (owner != null) {
            e.setCancelled(true);
            breakCore(e.getPlayer(), owner);
            return;
        }
        if (!placed.remove(Build.key(b))) {
            e.setCancelled(true);
            Msg.bar(e.getPlayer(), "&cYou can only break blocks placed by players.");
        }
    }

    protected void breakCore(Player p, GameTeam owner) {
        if (owner == teamOf.get(p.getUniqueId())) {
            Msg.send(p, "&cYou can't break your own " + coreName().toLowerCase() + "!");
            return;
        }
        if (owner.coreAlive && isAlive(p)) destroyCore(owner, p);
    }

    @Override
    public void onPlace(BlockPlaceEvent e) {
        Block b = e.getBlock();
        if (state != GameState.INGAME || b.getY() > Y + 40 || b.getY() < Y - 30) {
            e.setCancelled(true);
            return;
        }
        for (GameTeam t : teams) {
            if (t.spawn != null && Math.abs(b.getX() - t.spawn.getBlockX()) <= 1 && Math.abs(b.getZ() - t.spawn.getBlockZ()) <= 1
                    && b.getY() - Y <= 3 && b.getY() > Y) {
                e.setCancelled(true);
                Msg.bar(e.getPlayer(), "&cYou can't build on a spawn point.");
                return;
            }
        }
        for (Generator g : generators) {
            if (g.drop.getBlockX() == b.getX() && g.drop.getBlockZ() == b.getZ() && Math.abs(g.drop.getBlockY() - b.getY()) <= 1) {
                e.setCancelled(true);
                return;
            }
        }
        if (b.getType() == Material.TNT) {
            Location l = b.getLocation().add(0.5, 0, 0.5);
            Bukkit.getScheduler().runTask(plugin, () -> {
                b.setType(Material.AIR);
                world.spawn(l, TNTPrimed.class, tnt -> {
                    tnt.setFuseTicks(45);
                    tnt.setSource(e.getPlayer());
                });
            });
            return;
        }
        placed.add(Build.key(b));
    }

    @Override
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        ItemStack hand = e.getItem();
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                && e.getClickedBlock().getType().name().endsWith("_BED")) {
            e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        }
        if (hand != null && hand.getType() == Material.FIRE_CHARGE
                && (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK)
                && state == GameState.INGAME && isAlive(p)) {
            e.setCancelled(true);
            hand.setAmount(hand.getAmount() - 1);
            Fireball fb = p.launchProjectile(Fireball.class);
            fb.setYield(2f);
            fb.setIsIncendiary(false);
            fb.setVelocity(p.getLocation().getDirection().multiply(1.2));
        }
    }

    @Override
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        Entity en = e.getRightClicked();
        String tag = en.getPersistentDataContainer().get(plugin.npcKey(), PersistentDataType.STRING);
        if (tag == null) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        GameTeam t = teamOf.get(p.getUniqueId());
        if (t == null || !isAlive(p)) return;
        if (tag.equals("shop")) openShop(p, t);
        else if (tag.equals("upgrades")) openUpgrades(p, t);
    }

    protected void openUpgrades(Player p, GameTeam t) {
    }

    protected void openShop(Player p, GameTeam t) {
        Menu menu = new Menu("&8" + type.display + " Shop", 6);
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};
        List<ShopItem> items = shop(t);
        for (int i = 0; i < items.size() && i < slots.length; i++) {
            ShopItem si = items.get(i);
            ItemStack icon = si.icon().clone();
            org.bukkit.inventory.meta.ItemMeta meta = icon.getItemMeta();
            List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
            lore.add(Msg.c("&7Cost: " + PlayerUtil.money(si.currency()) + " x" + si.price()));
            lore.add(Msg.c(""));
            lore.add(Msg.c(PlayerUtil.count(p, si.currency()) >= si.price() ? "&aClick to buy" : "&cNot enough " + Msg.strip(PlayerUtil.money(si.currency()))));
            meta.lore(lore);
            icon.setItemMeta(meta);
            menu.set(slots[i], icon, pl -> buy(pl, t, si));
        }
        menu.fill().open(p);
    }

    protected void buy(Player p, GameTeam t, ShopItem si) {
        if (!isAlive(p)) return;
        if (PlayerUtil.count(p, si.currency()) < si.price()) {
            Msg.bar(p, "&cYou need " + (si.price() - PlayerUtil.count(p, si.currency())) + " more " + Msg.strip(PlayerUtil.money(si.currency())));
            Msg.sound(p, Sound.ENTITY_VILLAGER_NO, 1f);
            return;
        }
        if (!si.give().apply(p, t)) {
            Msg.sound(p, Sound.ENTITY_VILLAGER_NO, 1f);
            return;
        }
        PlayerUtil.take(p, si.currency(), si.price());
        Msg.sound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.5f);
        openShop(p, t);
    }

    // ---------------------------------------------------------------- shop helpers
    protected static ShopItem item(ItemStack icon, Material currency, int price) {
        return new ShopItem(icon, currency, price, (p, t) -> {
            PlayerUtil.give(p, icon.clone());
            return true;
        });
    }

    protected static ShopItem sword(Material sword, String name, Material currency, int price) {
        ItemStack icon = new ItemBuilder(sword).name(name).unbreakable().build();
        return new ShopItem(icon, currency, price, (p, t) -> {
            p.getInventory().remove(Material.WOODEN_SWORD);
            PlayerUtil.give(p, icon.clone());
            return true;
        });
    }

    protected static void transferResources(Player victim, Player killer, Material... types) {
        if (killer == null) return;
        StringBuilder sb = new StringBuilder();
        for (Material m : types) {
            int n = PlayerUtil.count(victim, m);
            if (n <= 0) continue;
            PlayerUtil.give(killer, new ItemStack(m, n));
            sb.append(PlayerUtil.money(m)).append(" +").append(n).append(" ");
        }
        if (!sb.isEmpty()) Msg.raw(killer, sb.toString().trim());
    }

    @Override
    protected void onClose() {
        if (generatorTask != null) generatorTask.cancel();
        for (Generator g : generators) g.remove();
    }

    // ---------------------------------------------------------------- sidebar
    @Override
    protected List<String> gameLines(Player p) {
        List<String> l = new ArrayList<>();
        int sd = suddenDeathAt() - elapsed;
        l.add(sd > 0 ? "&f" + coreName() + "s gone in: &e" + time(sd) : "&cSudden death &7" + time(timeLimit() - elapsed));
        l.add(" ");
        for (GameTeam t : teams) {
            if (!t.used) continue;
            String status;
            if (t.coreAlive) status = "&a✔";
            else {
                int n = 0;
                for (UUID u : t.members) if (alive.contains(u) || respawning.containsKey(u)) n++;
                status = n > 0 ? "&e" + n : "&c✘";
            }
            String you = t == teamOf.get(p.getUniqueId()) ? " &7(you)" : "";
            l.add(t.color + t.name.charAt(0) + " &f" + t.name + ": " + status + you);
        }
        l.add("  ");
        l.add("&fKills: &e" + killsOf(p));
        return l;
    }
}
