package com.netgraniz.nordworld;

import io.papermc.paper.ServerBuildInfo;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.Vector;

final class PhantomFeature implements Listener {
    private final NordWorldPlugin plugin;
    private final NamespacedKey angryKey;
    private final boolean folia;
    private final Map<UUID, MovementState> movementStates = new ConcurrentHashMap<>();
    private final Map<UUID, Phantom> phantoms = new ConcurrentHashMap<>();
    private final Map<UUID, ScheduledTask> movementTasks = new ConcurrentHashMap<>();
    private final Map<UUID, ScheduledTask> spawnTasks = new ConcurrentHashMap<>();
    private final PhantomPositions positions = new PhantomPositions();
    private volatile PhantomSettings settings;

    PhantomFeature(NordWorldPlugin plugin, PhantomSettings settings) {
        this.plugin = plugin;
        this.settings = settings;
        angryKey = new NamespacedKey(plugin, "phantom-angry");
        folia = ServerBuildInfo.buildInfo().isBrandCompatible(Key.key("papermc", "folia"));
    }

    void enable() {
        restartTasks();
        Bukkit.getGlobalRegionScheduler().execute(plugin, this::initializeLoadedPhantoms);
    }

    void disable() {
        cancelTasks();
        movementStates.clear();
        phantoms.clear();
        positions.clear();
    }

    void updateSettings(PhantomSettings settings) {
        this.settings = settings;
        restartTasks();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPhantomSpawn(CreatureSpawnEvent event) {
        if (!(event.getEntity() instanceof Phantom phantom)) {
            return;
        }
        World.Environment environment = phantom.getWorld().getEnvironment();
        if (environment == World.Environment.NORMAL) {
            event.setCancelled(true);
            debug("Cancelled an Overworld phantom spawn at " + format(event.getLocation()));
        } else if (environment == World.Environment.THE_END) {
            makePassive(phantom);
            track(phantom);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPhantomTarget(EntityTargetLivingEntityEvent event) {
        if (!(event.getEntity() instanceof Phantom phantom)
                || phantom.getWorld().getEnvironment() != World.Environment.THE_END
                || isAngry(phantom)) {
            return;
        }
        if (event.getTarget() instanceof Player) {
            event.setCancelled(true);
            phantom.setTarget(null);
            phantom.setSilent(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPhantomDamaged(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Phantom phantom)
                || phantom.getWorld().getEnvironment() != World.Environment.THE_END) {
            return;
        }
        Player attacker = responsiblePlayer(event.getDamager());
        if (attacker == null) {
            return;
        }
        phantom.getScheduler()
                .execute(
                        plugin,
                        () -> {
                            if (phantom.isValid() && !phantom.isDead()) {
                                makeAngry(phantom, attacker);
                            }
                        },
                        null,
                        1L);
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        if (event.getWorld().getEnvironment() != World.Environment.THE_END) {
            return;
        }
        for (Entity entity : event.getEntities()) {
            if (entity instanceof Phantom phantom) {
                restoreState(phantom);
                track(phantom);
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        startSpawnTask(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        ScheduledTask task = spawnTasks.remove(event.getPlayer().getUniqueId());
        if (task != null) {
            task.cancel();
        }
    }

    private Player responsiblePlayer(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            if (shooter instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    private void makePassive(Phantom phantom) {
        phantom.getPersistentDataContainer().set(angryKey, PersistentDataType.BYTE, (byte) 0);
        phantom.setTarget(null);
        phantom.setSilent(true);
    }

    private void makeAngry(Phantom phantom, Player attacker) {
        phantom.getPersistentDataContainer().set(angryKey, PersistentDataType.BYTE, (byte) 1);
        phantom.setSilent(false);
        if (Bukkit.isOwnedByCurrentRegion(attacker)) {
            phantom.setTarget(attacker);
            phantom.setAnchorLocation(attacker.getLocation());
        }
        movementStates.remove(phantom.getUniqueId());
        debug("Phantom " + phantom.getUniqueId() + " was provoked by " + attacker.getName());
    }

    private boolean isAngry(Phantom phantom) {
        Byte value = phantom.getPersistentDataContainer().get(angryKey, PersistentDataType.BYTE);
        return value != null && value == (byte) 1;
    }

    private void restoreState(Phantom phantom) {
        if (isAngry(phantom)) {
            phantom.setSilent(false);
        } else {
            makePassive(phantom);
        }
    }

    private void initializeLoadedPhantoms() {
        if (folia) {
            return;
        }
        for (World world : Bukkit.getWorlds()) {
            if (world.getEnvironment() == World.Environment.THE_END) {
                for (Phantom phantom : world.getEntitiesByClass(Phantom.class)) {
                    restoreState(phantom);
                    track(phantom);
                }
            }
        }
    }

    private void restartTasks() {
        cancelTasks();
        for (Player player : Bukkit.getOnlinePlayers()) {
            startSpawnTask(player);
        }
        for (Phantom phantom : phantoms.values()) {
            startMovementTask(phantom);
        }
    }

    private void cancelTasks() {
        spawnTasks.values().forEach(ScheduledTask::cancel);
        spawnTasks.clear();
        movementTasks.values().forEach(ScheduledTask::cancel);
        movementTasks.clear();
    }

    private void startSpawnTask(Player player) {
        UUID id = player.getUniqueId();
        ScheduledTask previous = spawnTasks.remove(id);
        if (previous != null) {
            previous.cancel();
        }
        long interval = settings.spawnIntervalTicks();
        ScheduledTask task =
                player.getScheduler()
                        .runAtFixedRate(
                                plugin, ignored -> runSpawnCycle(player), null, interval, interval);
        if (task != null) {
            spawnTasks.put(id, task);
        }
    }

    private void track(Phantom phantom) {
        UUID id = phantom.getUniqueId();
        if (phantoms.putIfAbsent(id, phantom) == null) {
            startMovementTask(phantom);
        }
    }

    private void forget(UUID id, Phantom phantom) {
        if (phantoms.remove(id, phantom)) {
            positions.remove(id);
            movementStates.remove(id);
            ScheduledTask task = movementTasks.remove(id);
            if (task != null) {
                task.cancel();
            }
        }
    }

    private void startMovementTask(Phantom phantom) {
        UUID id = phantom.getUniqueId();
        long interval = settings.movementIntervalTicks();
        ScheduledTask task =
                phantom.getScheduler()
                        .runAtFixedRate(
                                plugin,
                                ignored -> {
                                    if (!phantom.isValid() || phantom.isDead()) {
                                        forget(id, phantom);
                                        return;
                                    }
                                    Location position = phantom.getLocation();
                                    positions.update(
                                            id,
                                            new PhantomPositions.Position(
                                                    position.getWorld().getUID(),
                                                    position.getX(),
                                                    position.getY(),
                                                    position.getZ()));
                                    steerAroundChorus(phantom);
                                    recoverIfStuck(phantom);
                                },
                                () -> forget(id, phantom),
                                interval,
                                interval);
        if (task != null) {
            movementTasks.put(id, task);
        } else {
            forget(id, phantom);
        }
    }

    private void runSpawnCycle(Player player) {
        PhantomSettings current = settings;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (!player.isValid()
                || player.isDead()
                || player.getWorld().getEnvironment() != World.Environment.THE_END
                || random.nextDouble() > current.spawnChance()) {
            return;
        }
        if (countNearbyPhantoms(player.getLocation(), current) >= current.maximumNearbyPhantoms()) {
            return;
        }

        Location location = findNaturalSpawnLocation(player, random, current);
        if (location == null) {
            debug("No base-safe phantom spawn location found near " + player.getName());
            return;
        }

        Phantom phantom =
                player.getWorld()
                        .spawn(
                                location,
                                Phantom.class,
                                spawned -> {
                                    spawned.setPersistent(false);
                                    spawned.setAnchorLocation(location);
                                    makePassive(spawned);
                                });
        debug("Spawned passive phantom at " + format(phantom.getLocation()));
        Location position = phantom.getLocation();
        positions.update(
                phantom.getUniqueId(),
                new PhantomPositions.Position(
                        position.getWorld().getUID(),
                        position.getX(),
                        position.getY(),
                        position.getZ()));
    }

    private int countNearbyPhantoms(Location center, PhantomSettings current) {
        double radius = current.phantomCountRadius();
        if (folia) {
            return positions.count(
                    center.getWorld().getUID(),
                    center.getX(),
                    center.getY(),
                    center.getZ(),
                    radius);
        }
        return center.getWorld()
                .getNearbyEntities(
                        center, radius, radius, radius, candidate -> candidate instanceof Phantom)
                .size();
    }

    private Location findNaturalSpawnLocation(
            Player player, ThreadLocalRandom random, PhantomSettings current) {
        World world = player.getWorld();
        Location origin = player.getLocation();
        for (int attempt = 0; attempt < current.spawnAttempts(); attempt++) {
            double angle = random.nextDouble(Math.PI * 2.0);
            double distance =
                    random.nextDouble(
                            current.minimumSpawnDistance(), current.maximumSpawnDistance());
            int x = (int) Math.floor(origin.getX() + Math.cos(angle) * distance);
            int z = (int) Math.floor(origin.getZ() + Math.sin(angle) * distance);
            if (!Bukkit.isOwnedByCurrentRegion(world, x >> 4, z >> 4)
                    || !world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }

            Block surface = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (!isNaturalEndSurface(surface)
                    || isNearBase(world, surface.getLocation(), current)) {
                continue;
            }
            Location spawn =
                    new Location(
                            world,
                            x + 0.5,
                            Math.min(
                                    world.getMaxHeight() - 4,
                                    surface.getY() + current.spawnHeight()),
                            z + 0.5);
            if (isClearSpawnVolume(spawn)) {
                return spawn;
            }
        }
        return null;
    }

    private boolean isNaturalEndSurface(Block surface) {
        Material type = surface.getType();
        if (type == Material.END_STONE) {
            return true;
        }
        if (type != Material.CHORUS_PLANT && type != Material.CHORUS_FLOWER) {
            return false;
        }
        Block cursor = surface;
        while (cursor.getY() > cursor.getWorld().getMinHeight()
                && (cursor.getType() == Material.CHORUS_PLANT
                        || cursor.getType() == Material.CHORUS_FLOWER
                        || cursor.getType().isAir())) {
            cursor = cursor.getRelative(0, -1, 0);
        }
        return cursor.getType() == Material.END_STONE;
    }

    private boolean isNearBase(World world, Location surface, PhantomSettings current) {
        int radius = current.baseCheckRadius();
        int minimumY = Math.max(world.getMinHeight(), surface.getBlockY() - 3);
        int maximumY = Math.min(world.getMaxHeight() - 1, surface.getBlockY() + 10);
        int centerX = surface.getBlockX();
        int centerZ = surface.getBlockZ();
        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                if (!Bukkit.isOwnedByCurrentRegion(world, x >> 4, z >> 4)
                        || !world.isChunkLoaded(x >> 4, z >> 4)) {
                    return true;
                }
                for (int y = minimumY; y <= maximumY; y++) {
                    if (!isNaturalEndMaterial(world.getBlockAt(x, y, z).getType())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean isNaturalEndMaterial(Material material) {
        return material.isAir()
                || material == Material.END_STONE
                || material == Material.CHORUS_PLANT
                || material == Material.CHORUS_FLOWER;
    }

    private boolean isClearSpawnVolume(Location location) {
        World world = location.getWorld();
        int centerX = location.getBlockX();
        int centerY = location.getBlockY();
        int centerZ = location.getBlockZ();
        for (int offsetX = -2; offsetX <= 2; offsetX++) {
            for (int offsetY = -2; offsetY <= 2; offsetY++) {
                for (int offsetZ = -2; offsetZ <= 2; offsetZ++) {
                    int x = centerX + offsetX;
                    int z = centerZ + offsetZ;
                    if (!Bukkit.isOwnedByCurrentRegion(world, x >> 4, z >> 4)
                            || !world.isChunkLoaded(x >> 4, z >> 4)
                            || !world.getBlockAt(x, centerY + offsetY, z).getType().isAir()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void steerAroundChorus(Phantom phantom) {
        PhantomSettings current = settings;
        Location location = phantom.getLocation();
        Location nearest = findNearestChorus(location, current.chorusAvoidanceRadius());
        if (nearest == null) {
            return;
        }

        Vector away = location.toVector().subtract(nearest.toVector());
        away.setY(Math.max(0.35, away.getY()));
        if (away.lengthSquared() < 0.01) {
            away =
                    new Vector(
                            ThreadLocalRandom.current().nextDouble(-1.0, 1.0),
                            0.6,
                            ThreadLocalRandom.current().nextDouble(-1.0, 1.0));
        }
        away.normalize().multiply(0.55);
        Vector redirected = phantom.getVelocity().multiply(0.55).add(away);
        phantom.setVelocity(limitVelocity(redirected, 1.1));
        phantom.setAnchorLocation(location.clone().add(away.clone().multiply(14.0)).add(0, 8, 0));
    }

    private Location findNearestChorus(Location center, int radius) {
        World world = center.getWorld();
        Location nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        int centerX = center.getBlockX();
        int centerY = center.getBlockY();
        int centerZ = center.getBlockZ();
        for (int offsetX = -radius; offsetX <= radius; offsetX++) {
            for (int offsetY = -radius; offsetY <= radius; offsetY++) {
                for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
                    int x = centerX + offsetX;
                    int z = centerZ + offsetZ;
                    if (!Bukkit.isOwnedByCurrentRegion(world, x >> 4, z >> 4)
                            || !world.isChunkLoaded(x >> 4, z >> 4)) {
                        continue;
                    }
                    Material type = world.getBlockAt(x, centerY + offsetY, z).getType();
                    if (type != Material.CHORUS_PLANT && type != Material.CHORUS_FLOWER) {
                        continue;
                    }
                    Location candidate =
                            new Location(world, x + 0.5, centerY + offsetY + 0.5, z + 0.5);
                    double distance = center.distanceSquared(candidate);
                    if (distance < nearestDistance) {
                        nearestDistance = distance;
                        nearest = candidate;
                    }
                }
            }
        }
        return nearest;
    }

    private void recoverIfStuck(Phantom phantom) {
        PhantomSettings currentSettings = settings;
        UUID id = phantom.getUniqueId();
        Location current = phantom.getLocation();
        MovementState previous = movementStates.get(id);
        if (previous == null) {
            movementStates.put(id, new MovementState(current, 0));
            return;
        }

        double distanceSquared =
                previous.location().getWorld() == current.getWorld()
                        ? previous.location().distanceSquared(current)
                        : Double.MAX_VALUE;
        int checks =
                distanceSquared < currentSettings.stuckDistance() * currentSettings.stuckDistance()
                        ? previous.stuckChecks() + 1
                        : 0;
        if (checks >= currentSettings.stuckChecks()) {
            Vector escape =
                    new Vector(
                            ThreadLocalRandom.current().nextDouble(-0.35, 0.35),
                            0.85,
                            ThreadLocalRandom.current().nextDouble(-0.35, 0.35));
            phantom.setVelocity(escape);
            phantom.setAnchorLocation(
                    current.clone().add(escape.clone().multiply(18.0)).add(0, 10, 0));
            checks = 0;
            debug("Redirected a stuck phantom at " + format(current));
        }
        movementStates.put(id, new MovementState(current, checks));
    }

    private Vector limitVelocity(Vector vector, double maximum) {
        if (vector.lengthSquared() > maximum * maximum) {
            return vector.normalize().multiply(maximum);
        }
        return vector;
    }

    private void debug(String message) {
        if (settings.debug()) {
            plugin.getLogger().info(message);
        }
    }

    private String format(Location location) {
        return location.getWorld().getName()
                + " "
                + location.getBlockX()
                + ","
                + location.getBlockY()
                + ","
                + location.getBlockZ();
    }

    private record MovementState(Location location, int stuckChecks) {}
}
