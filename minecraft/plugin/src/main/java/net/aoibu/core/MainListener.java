package net.aoibu.core;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.aoibu.core.data.PlayerData;
import net.aoibu.core.game.Game;
import net.aoibu.core.game.GameState;
import net.aoibu.core.game.team.TeamGame;
import net.aoibu.core.realm.Realm;
import net.aoibu.core.util.ItemBuilder;
import net.aoibu.core.util.Msg;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.ArmorStand;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public class MainListener implements Listener {
    private final AoibuCore plugin;

    public MainListener(AoibuCore plugin) {
        this.plugin = plugin;
    }

    private Realm realm(Player p) {
        return plugin.realms().get(p);
    }

    private static boolean ours(World w) {
        return w != null && w.getName().startsWith("aoibu_");
    }

    private static boolean builder(Player p) {
        return p.hasPermission("aoibu.admin") && p.getGameMode() == GameMode.CREATIVE;
    }

    // ================================================================ join / quit
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        e.joinMessage(null);
        PlayerData d = plugin.store().get(p);
        d.setName(p.getName());
        // after a crash the newest SMP / BoxPvP inventory is the one the player still has
        String last = d.lastRealm();
        if (last.equals("SMP") && plugin.smp().isSmpWorld(p.getWorld())) d.saveState("smp", p);
        else if (last.equals("BOXPVP") && p.getWorld().equals(plugin.boxpvp().world())) d.saveState("box", p);
        plugin.hud().create(p);
        plugin.realms().sendToLobby(p);
        plugin.ranks().apply(p);
        plugin.auth().join(p, () -> welcome(p));
    }

    /** Runs once the player is logged in. */
    private void welcome(Player p) {
        if (!p.isOnline()) return;
        if (plugin.realms().is(p, Realm.LOBBY)) plugin.lobby().equip(p);
        Msg.title(p, "&b&lAOIBU", "&7Welcome, &f" + p.getName(), 10, 60, 20);
        Msg.raw(p, "&8&m                                                  ");
        Msg.raw(p, "  &b&lWelcome to AOIBU NETWORK &7- Java & Bedrock");
        Msg.raw(p, "  &7Walk to a &epavilion&7, right click the &bcompass &7or type &e/play");
        Msg.raw(p, "  &7Modes: &aSkyWars &cBedWars &eEggWars &6Duels &dSkyPvP &bBoxPvP &2SMP");
        Msg.raw(p, "  &7Parkour: climb the spire at the fountain for &6coins&7!");
        Msg.raw(p, "&8&m                                                  ");
        if (plugin.ranks().of(p).announce()) plugin.ranks().announce(p);
        else {
            Component line = Msg.c("&8[&a+&8] ").append(plugin.ranks().chatName(p));
            for (Player o : Bukkit.getOnlinePlayers()) {
                if (o != p && plugin.realms().is(o, Realm.LOBBY)) o.sendMessage(line);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        e.quitMessage(null);
        Realm r = realm(p);
        plugin.realms().leaveCurrent(p);
        if (r != Realm.SMP && r != Realm.BOXPVP) {
            // nothing from minigames may end up in the vanilla player file
            p.getInventory().clear();
            p.setGameMode(GameMode.ADVENTURE);
            p.teleport(plugin.lobby().spawn());
        }
        plugin.realms().forget(p);
        plugin.auth().quit(p);
        plugin.ranks().forget(p);
        plugin.lobby().parkour().quit(p);
        plugin.hud().remove(p);
        plugin.store().unload(p);
    }

    // ================================================================ movement
    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Location to = e.getTo();
        Player p = e.getPlayer();
        if (e.getFrom().getBlockY() == to.getBlockY() && e.getFrom().getBlockX() == to.getBlockX()
                && e.getFrom().getBlockZ() == to.getBlockZ()) return;
        switch (realm(p)) {
            case LOBBY -> {
                if (to.getY() < 60) p.teleport(plugin.lobby().spawn());
                else if (!p.getAllowFlight() && p.isOnGround() && p.getGameMode() == GameMode.ADVENTURE
                        && !plugin.lobby().parkour().active(p)) p.setAllowFlight(true);
            }
            case GAME -> {
                Game g = plugin.games().get(p);
                if (g != null && to.getY() < g.voidLevel()) g.handleFatal(p, true);
            }
            case SKYPVP -> {
                if (to.getY() < 40) plugin.skypvp().handleFatal(p);
            }
            case BOXPVP -> {
                if (to.getY() < 50) p.teleport(plugin.boxpvp().spawn());
            }
            default -> {
            }
        }
    }

    @EventHandler
    public void onDoubleJump(PlayerToggleFlightEvent e) {
        Player p = e.getPlayer();
        if (realm(p) != Realm.LOBBY || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) return;
        if (plugin.lobby().parkour().active(p)) {
            e.setCancelled(true);
            p.setAllowFlight(false);
            return;
        }
        if (flying.contains(p.getUniqueId()) && plugin.ranks().of(p).fly()) return; // real flight for ranks with /fly
        e.setCancelled(true);
        p.setAllowFlight(false);
        p.setFlying(false);
        p.setVelocity(p.getLocation().getDirection().multiply(1.3).setY(0.9));
        Msg.sound(p, Sound.ENTITY_BAT_TAKEOFF, 1.2f);
    }

    // ================================================================ damage
    private static Player attacker(Entity damager) {
        if (damager instanceof Player p) return p;
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Player p) return p;
        if (damager instanceof TNTPrimed t && t.getSource() instanceof Player p) return p;
        return null;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent e) {
        Entity victimEntity = e.getEntity();
        Player a = attacker(e.getDamager());
        if (victimEntity.getPersistentDataContainer().has(plugin.npcKey(), PersistentDataType.STRING)) {
            e.setCancelled(true);
            String tag = victimEntity.getPersistentDataContainer().get(plugin.npcKey(), PersistentDataType.STRING);
            if (a != null && tag != null && tag.startsWith("mode:") && debounce(a)) plugin.lobby().clickNpc(a, tag.substring(5));
            return;
        }
        if (!(victimEntity instanceof Player v)) {
            // protect animals, frames and stands inside SMP claims
            if (a != null && realm(a) == Realm.SMP && !plugin.smp().canBuild(a, victimEntity.getLocation())
                    && !(victimEntity instanceof org.bukkit.entity.Monster)) e.setCancelled(true);
            return;
        }
        if (a == null) return;
        if (a.equals(v)) return; // own fireball / tnt
        Realm rv = realm(v);
        if (realm(a) != rv) {
            e.setCancelled(true);
            return;
        }
        switch (rv) {
            case LOBBY -> e.setCancelled(true);
            case GAME -> {
                Game g = plugin.games().get(v);
                if (g == null || g != plugin.games().get(a) || !g.isAlive(a) || !g.isAlive(v) || g.friendly(a, v)) {
                    e.setCancelled(true);
                    return;
                }
                plugin.combat().hit(v, a);
            }
            case SKYPVP -> {
                if (plugin.skypvp().inSafeZone(v.getLocation()) || plugin.skypvp().inSafeZone(a.getLocation())) {
                    e.setCancelled(true);
                    Msg.bar(a, "&cNo PvP in the spawn area.");
                    return;
                }
                plugin.combat().hit(v, a);
            }
            case BOXPVP -> {
                if (plugin.boxpvp().inSafeZone(v.getLocation()) || plugin.boxpvp().inSafeZone(a.getLocation())) {
                    e.setCancelled(true);
                    Msg.bar(a, "&cNo PvP in the spawn area.");
                    return;
                }
                plugin.combat().hit(v, a);
            }
            case SMP -> {
                if (!plugin.getConfig().getBoolean("smp.pvp", false)) {
                    e.setCancelled(true);
                    Msg.bar(a, "&cPvP is off in the SMP.");
                }
            }
        }
    }

    private static boolean hasTotem(Player p) {
        return p.getInventory().getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
                || p.getInventory().getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        boolean voidDmg = e.getCause() == EntityDamageEvent.DamageCause.VOID;
        boolean fatal = e.getFinalDamage() >= p.getHealth() && !hasTotem(p);
        switch (realm(p)) {
            case LOBBY -> {
                e.setCancelled(true);
                if (voidDmg) p.teleport(plugin.lobby().spawn());
            }
            case GAME -> {
                Game g = plugin.games().get(p);
                if (g == null) {
                    e.setCancelled(true);
                    return;
                }
                if (g.state() != GameState.INGAME || !g.isAlive(p)) {
                    e.setCancelled(true);
                    if (voidDmg) g.handleFatal(p, true);
                    return;
                }
                if (fatal || voidDmg) {
                    e.setCancelled(true);
                    g.handleFatal(p, voidDmg);
                }
            }
            case SKYPVP -> {
                if (plugin.skypvp().inSafeZone(p.getLocation()) && !voidDmg) {
                    e.setCancelled(true);
                    return;
                }
                if (fatal || voidDmg) {
                    e.setCancelled(true);
                    plugin.skypvp().handleFatal(p);
                }
            }
            case BOXPVP -> {
                if (plugin.boxpvp().inSafeZone(p.getLocation())) {
                    e.setCancelled(true);
                    return;
                }
                if (fatal) {
                    e.setCancelled(true);
                    plugin.boxpvp().handleFatal(p);
                }
            }
            default -> {
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (e.getFoodLevel() >= p.getFoodLevel()) return;
        switch (realm(p)) {
            case LOBBY -> e.setCancelled(true);
            case GAME -> {
                Game g = plugin.games().get(p);
                if (g == null || !g.hunger() || g.state() != GameState.INGAME) e.setCancelled(true);
            }
            default -> {
            }
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getPlayer();
        if (realm(p) == Realm.SMP) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        e.deathMessage(null);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        switch (realm(p)) {
            case SMP -> {
                if (!plugin.smp().isSmpWorld(e.getRespawnLocation().getWorld())) e.setRespawnLocation(plugin.smp().spawn());
            }
            case SKYPVP -> {
                e.setRespawnLocation(plugin.skypvp().spawn());
                Bukkit.getScheduler().runTask(plugin, () -> plugin.skypvp().giveKit(p));
            }
            case BOXPVP -> e.setRespawnLocation(plugin.boxpvp().spawn());
            case GAME -> {
                Bukkit.getScheduler().runTask(plugin, () -> plugin.realms().sendToLobby(p));
                e.setRespawnLocation(plugin.lobby().spawn());
            }
            default -> {
                e.setRespawnLocation(plugin.lobby().spawn());
                Bukkit.getScheduler().runTask(plugin, () -> plugin.realms().sendToLobby(p));
            }
        }
    }

    // ================================================================ blocks
    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (builder(p) && realm(p) != Realm.GAME) return;
        switch (realm(p)) {
            case LOBBY -> e.setCancelled(true);
            case GAME -> {
                Game g = plugin.games().get(p);
                if (g == null || !g.isAlive(p)) e.setCancelled(true);
                else g.onBreak(e);
            }
            case SKYPVP -> plugin.skypvp().onBreak(e);
            case BOXPVP -> plugin.boxpvp().onBreak(e);
            case SMP -> {
                if (!plugin.smp().canBuild(p, e.getBlock().getLocation())) {
                    e.setCancelled(true);
                    Msg.bar(p, "&cThis land is claimed.");
                }
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        if (builder(p) && realm(p) != Realm.GAME) return;
        switch (realm(p)) {
            case LOBBY, BOXPVP -> e.setCancelled(true);
            case GAME -> {
                Game g = plugin.games().get(p);
                if (g == null || !g.isAlive(p)) e.setCancelled(true);
                else g.onPlace(e);
            }
            case SKYPVP -> plugin.skypvp().onPlace(e);
            case SMP -> {
                if (!plugin.smp().canBuild(p, e.getBlock().getLocation())) {
                    e.setCancelled(true);
                    Msg.bar(p, "&cThis land is claimed.");
                }
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent e) {
        Player p = e.getPlayer();
        Realm r = realm(p);
        if (r == Realm.LOBBY && !builder(p)) e.setCancelled(true);
        if (r == Realm.SMP && !plugin.smp().canBuild(p, e.getBlock().getLocation())) e.setCancelled(true);
        if (r == Realm.BOXPVP || r == Realm.SKYPVP) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        Player p = e.getPlayer();
        if (realm(p) == Realm.SMP && !plugin.smp().canBuild(p, e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        World w = e.getLocation().getWorld();
        Game g = plugin.games().byWorld(w);
        if (g != null) {
            g.onExplode(e);
            return;
        }
        if (ours(w)) {
            e.blockList().clear();
            return;
        }
        e.blockList().removeIf(b -> plugin.smp().owner(b.getLocation()) != null);
    }

    // ================================================================ interaction
    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (plugin.auth().locked(p)) return;
        if (e.getAction() == Action.PHYSICAL && realm(p) == Realm.LOBBY && e.getClickedBlock() != null
                && e.getClickedBlock().getType().name().endsWith("PRESSURE_PLATE")) {
            plugin.lobby().parkour().onPlate(p, e.getClickedBlock());
            e.setCancelled(true);
            return;
        }
        ItemStack item = e.getItem();
        String action = ItemBuilder.tagOf(item, plugin.actionKey());
        if (action != null) {
            e.setCancelled(true);
            if (e.getHand() != EquipmentSlot.HAND) return;
            if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
            switch (action) {
                case "menu" -> plugin.lobby().openMenu(p);
                case "stats" -> Commands.openStats(plugin, p, p);
                case "smp" -> plugin.joinMode(p, "smp");
                case "leave" -> plugin.realms().sendToLobby(p);
                case "pk_cp" -> plugin.lobby().parkour().toCheckpoint(p);
                case "pk_leave" -> plugin.lobby().parkour().leave(p);
                case "kits" -> {
                    if (plugin.skypvp().inSafeZone(p.getLocation())) plugin.skypvp().openKits(p);
                    else Msg.bar(p, "&cGo back to the spawn to change kit.");
                }
                default -> {
                }
            }
            return;
        }
        Block b = e.getClickedBlock();
        switch (realm(p)) {
            case LOBBY -> {
                if (!builder(p)) e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
            }
            case GAME -> {
                Game g = plugin.games().get(p);
                if (g != null) g.onInteract(e);
            }
            case SMP -> {
                if (b != null && (e.getAction() == Action.PHYSICAL || (e.getAction() == Action.RIGHT_CLICK_BLOCK && b.getType().isInteractable()))
                        && !plugin.smp().canBuild(p, b.getLocation())) {
                    e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
                    if (e.getAction() != Action.PHYSICAL) Msg.bar(p, "&cThis land is claimed.");
                }
            }
            case SKYPVP, BOXPVP -> {
                if (b != null && e.getAction() == Action.RIGHT_CLICK_BLOCK && b.getType().isInteractable() && !builder(p))
                    e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        Player p = e.getPlayer();
        Entity en = e.getRightClicked();
        String tag = en.getPersistentDataContainer().get(plugin.npcKey(), PersistentDataType.STRING);
        if (tag != null) {
            e.setCancelled(true);
            if (e.getHand() != EquipmentSlot.HAND || plugin.auth().locked(p)) return;
            if (tag.startsWith("mode:")) {
                if (debounce(p)) plugin.lobby().clickNpc(p, tag.substring(5));
                return;
            }
            if (tag.equals("boxshop")) {
                plugin.boxpvp().openShop(p);
                return;
            }
            Game g = plugin.games().get(p);
            if (g != null) g.onInteractEntity(e);
            return;
        }
        if (realm(p) == Realm.SMP && (en instanceof ItemFrame || en instanceof ArmorStand)
                && !plugin.smp().canBuild(p, en.getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteractAt(PlayerInteractAtEntityEvent e) {
        String tag = e.getRightClicked().getPersistentDataContainer().get(plugin.npcKey(), PersistentDataType.STRING);
        if (tag == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (e.getHand() == EquipmentSlot.HAND && tag.startsWith("mode:") && !plugin.auth().locked(p) && debounce(p))
            plugin.lobby().clickNpc(p, tag.substring(5));
    }

    /** Hitting an NPC also opens its game (fires before the NPC's invulnerability stops normal damage events). */
    @EventHandler(priority = EventPriority.LOW)
    public void onAttackNpc(io.papermc.paper.event.player.PrePlayerAttackEntityEvent e) {
        String tag = e.getAttacked().getPersistentDataContainer().get(plugin.npcKey(), PersistentDataType.STRING);
        if (tag == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (tag.startsWith("mode:") && !plugin.auth().locked(p) && debounce(p)) plugin.lobby().clickNpc(p, tag.substring(5));
    }

    private final java.util.Map<java.util.UUID, Long> lastClick = new java.util.HashMap<>();

    /** One NPC click per 0.6 s (the game sends several events for one click). */
    private boolean debounce(Player p) {
        long now = System.currentTimeMillis();
        Long last = lastClick.put(p.getUniqueId(), now);
        return last == null || now - last > 600;
    }

    /** Players with a rank that may fly and who switched it on with /fly. */
    public static final java.util.Set<java.util.UUID> flying = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        if (ItemBuilder.tagOf(e.getItemDrop().getItemStack(), plugin.actionKey()) != null) {
            e.setCancelled(true);
            return;
        }
        switch (realm(p)) {
            case LOBBY -> {
                if (!builder(p)) e.setCancelled(true);
            }
            case GAME -> {
                Game g = plugin.games().get(p);
                if (g == null || g.state() != GameState.INGAME) e.setCancelled(true);
            }
            default -> {
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && realm(p) == Realm.LOBBY && !builder(p)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (realm(e.getPlayer()) == Realm.LOBBY) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Realm r = realm(p);
        if (r == Realm.LOBBY && !builder(p)) {
            e.setCancelled(true);
            return;
        }
        if (r == Realm.GAME) {
            Game g = plugin.games().get(p);
            if (g == null || g.state() != GameState.INGAME) e.setCancelled(true);
        }
        ItemStack cur = e.getCurrentItem();
        if (ItemBuilder.tagOf(cur, plugin.actionKey()) != null && r != Realm.LOBBY) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent e) {
        if (e.getWhoClicked() instanceof Player p && plugin.games().get(p) instanceof TeamGame) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent e) {
        if (realm(e.getPlayer()) != Realm.SMP) e.setCancelled(true);
    }

    // ================================================================ world rules for our worlds
    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (!ours(e.getLocation().getWorld())) return;
        CreatureSpawnEvent.SpawnReason r = e.getSpawnReason();
        if (r != CreatureSpawnEvent.SpawnReason.CUSTOM && r != CreatureSpawnEvent.SpawnReason.DEFAULT
                && r != CreatureSpawnEvent.SpawnReason.SPAWNER_EGG) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onWeather(WeatherChangeEvent e) {
        if (ours(e.getWorld()) && e.toWeatherState()) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        if (ours(e.getBlock().getWorld())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        if (ours(e.getBlock().getWorld()) && e.getCause() == BlockIgniteEvent.IgniteCause.SPREAD) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDecay(LeavesDecayEvent e) {
        if (ours(e.getBlock().getWorld())) e.setCancelled(true);
    }

    @EventHandler
    public void onAdvancement(org.bukkit.event.player.PlayerAdvancementDoneEvent e) {
        if (realm(e.getPlayer()) != Realm.SMP) e.message(null);
    }

    // ================================================================ chat
    @EventHandler
    public void onChat(AsyncChatEvent e) {
        Player sender = e.getPlayer();
        String tag = plugin.hud().chatTag(sender);
        var rank = plugin.ranks().of(sender);
        Component prefix = Msg.c("&8[" + tag + "&8] ").append(plugin.ranks().chatName(sender)).append(Msg.c("&8: "));
        Component msg = e.message().color(rank.chatColor());
        e.renderer((source, displayName, message, viewer) -> prefix.append(msg));
    }
}
