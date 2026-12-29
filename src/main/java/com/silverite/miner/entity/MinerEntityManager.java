package com.silverite.miner.entity;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Siklus hidup entity objek. Entity dasar adalah ArmorStand persisten yang ditandai PDC;
 * model ModelEngine dipasang ulang setiap kali entity dimuat, tanpa membuat entity baru.
 */
public final class MinerEntityManager implements Listener {
    private final SilveriteMiner plugin;
    private final ModelEngineIntegration models;
    private final CollisionManager collision;
    private final NamespacedKey objectKey;

    public MinerEntityManager(SilveriteMiner plugin, ModelEngineIntegration models, CollisionManager collision) {
        this.plugin = plugin;
        this.models = models;
        this.collision = collision;
        this.objectKey = new NamespacedKey(plugin, "object_id");
    }

    public void start() {
        for (World world : Bukkit.getWorlds()) {
            reconcile(new ArrayList<>(world.getEntitiesByClass(ArmorStand.class)));
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::sweep, 100L, 100L);
    }

    public MinerObject objectOf(Entity entity) {
        UUID id = objectId(entity);
        return id == null ? null : plugin.registry().get(id);
    }

    private UUID objectId(Entity entity) {
        String value = entity.getPersistentDataContainer().get(objectKey, PersistentDataType.STRING);
        if (value == null) return null;
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        reconcile(event.getEntities());
    }

    private void reconcile(List<? extends Entity> entities) {
        for (Entity entity : entities) {
            UUID id = objectId(entity);
            if (id == null) continue;
            MinerObject object = plugin.registry().get(id);
            if (object == null) {
                if (plugin.configs().config().getBoolean("entity.remove-orphans", false)) entity.remove();
                else plugin.getLogger().warning("Entity tanpa data registry di " + format(entity.getLocation()));
                continue;
            }
            if (!object.entityId.equals(entity.getUniqueId())) {
                plugin.getLogger().warning("Entity duplikat dihapus di " + format(entity.getLocation()));
                entity.remove();
                continue;
            }
            // Ditunda agar ModelEngine selesai memulihkan datanya sendiri.
            Bukkit.getScheduler().runTaskLater(plugin, () -> activate(object, entity), 2L);
        }
    }

    private void activate(MinerObject object, Entity entity) {
        if (!entity.isValid() || plugin.registry().get(object.id) != object) return;
        if (object.status == MinerObject.Status.MISSING) {
            object.status = MinerObject.Status.ACTIVE;
            plugin.registry().update(object);
        }
        models.attach(entity, object.modelId, plugin.configs().modelScale(object.type));
        collision.place(entity.getWorld(), object.cells);
    }

    /** Berkala: deteksi entity hilang, pasang ulang model (misal setelah /meg reload), pulihkan barrier. */
    private void sweep() {
        for (MinerObject object : plugin.registry().all()) {
            if (object.status != MinerObject.Status.ACTIVE) continue;
            World world = Bukkit.getWorld(object.world);
            if (world == null) continue;
            int cx = ((int) Math.floor(object.x)) >> 4;
            int cz = ((int) Math.floor(object.z)) >> 4;
            if (!world.isChunkLoaded(cx, cz) || !world.getChunkAt(cx, cz).isEntitiesLoaded()) {
                object.missedChecks = 0;
                continue;
            }
            Entity entity = Bukkit.getEntity(object.entityId);
            if (entity == null || !entity.isValid()) {
                if (++object.missedChecks >= 2) handleMissing(object, world);
                continue;
            }
            object.missedChecks = 0;
            Location home = location(world, object);
            if (!entity.getWorld().equals(world) || entity.getLocation().distanceSquared(home) > 0.04) {
                entity.teleport(home);
            }
            models.attach(entity, object.modelId, plugin.configs().modelScale(object.type));
            collision.place(world, object.cells);
        }
    }

    private void handleMissing(MinerObject object, World world) {
        String policy = plugin.configs().config().getString("entity.on-missing", "mark").toLowerCase(Locale.ROOT);
        plugin.getLogger().warning("Entity " + object.type.key() + " hilang di "
                + format(location(world, object)) + " (kebijakan: " + policy + ")");
        object.missedChecks = 0;
        switch (policy) {
            case "respawn" -> {
                ArmorStand stand = spawnStand(location(world, object), object.id);
                object.entityId = stand.getUniqueId();
                plugin.registry().update(object);
                models.attach(stand, object.modelId, plugin.configs().modelScale(object.type));
            }
            case "remove" -> {
                collision.restore(world, object.cells);
                plugin.registry().remove(object);
            }
            default -> {
                collision.restore(world, object.cells);
                object.status = MinerObject.Status.MISSING;
                plugin.registry().update(object);
            }
        }
    }

    public void spawn(ObjectType type, Player player) {
        ConfigManager configs = plugin.configs();
        String modelId = configs.modelId(type);
        if (!models.exists(modelId)) {
            configs.send(player, "spawn.model-missing", "model", modelId);
            return;
        }
        World world = player.getWorld();
        Location at = player.getLocation();
        List<CollisionBox> boxes = configs.collisionBoxes(type);
        int yaw = CollisionMath.snapYaw(at.getYaw() + 180f); // depan model menghadap pemain
        double originX = Math.floor(at.getX()) + 0.5;
        double originZ = Math.floor(at.getZ()) + 0.5;
        if (!boxes.isEmpty()) {
            double[] bounds = CollisionMath.bounds(yaw, boxes);
            originX = CollisionMath.snap(at.getX(), bounds[0], bounds[3]);
            originZ = CollisionMath.snap(at.getZ(), bounds[2], bounds[5]);
        }
        Double ground = groundY(world, originX, at.getY(), originZ);
        if (ground == null) {
            configs.send(player, "spawn.no-ground");
            return;
        }
        double originY = ground;
        List<int[]> coords = CollisionMath.cells(originX, originY, originZ, yaw, boxes, configs.minCoverage());
        for (int[] c : coords) {
            if (plugin.registry().at(world.getBlockAt(c[0], c[1], c[2])) != null) {
                configs.send(player, "spawn.overlap");
                return;
            }
        }
        CollisionManager.Plan plan = collision.plan(world, coords);

        MinerObject object = new MinerObject(UUID.randomUUID(), type, world.getName());
        object.modelId = modelId;
        object.originX = originX;
        object.originY = originY;
        object.originZ = originZ;
        object.yaw = yaw;
        object.collision = CollisionBox.serialize(boxes);
        object.cells = plan.cells();
        applyVisualPosition(object);

        ArmorStand stand = spawnStand(location(world, object), object.id);
        if (!models.attach(stand, modelId, configs.modelScale(type))) {
            stand.remove();
            configs.send(player, "spawn.model-failed", "model", modelId);
            return;
        }
        object.entityId = stand.getUniqueId();
        try {
            plugin.registry().add(object); // disimpan dulu, baru blok diubah
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Gagal menyimpan objek", e);
            models.destroy(stand);
            stand.remove();
            configs.send(player, "error.database");
            return;
        }
        collision.place(world, object.cells);
        pushPlayersOut(world, object, boxes);
        configs.send(player, "spawn.done", "type", type.argument());
        if (plan.occupied() > 0) configs.send(player, "spawn.occupied", "count", plan.occupied());
    }

    public void remove(MinerObject object) {
        World world = Bukkit.getWorld(object.world);
        Entity entity = Bukkit.getEntity(object.entityId);
        if (entity != null) {
            models.destroy(entity);
            entity.remove();
        }
        if (world != null && object.status == MinerObject.Status.ACTIVE) collision.restore(world, object.cells);
        plugin.registry().remove(object);
    }

    /** Objek yang sedang dilihat pemain: blok collision dulu, lalu entity. */
    public MinerObject target(Player player) {
        Block block = player.getTargetBlockExact(6);
        if (block != null) {
            MinerObject object = plugin.registry().at(block);
            if (object != null) return object;
        }
        RayTraceResult hit = player.getWorld().rayTraceEntities(player.getEyeLocation(),
                player.getEyeLocation().getDirection(), 6, 0.3, e -> objectId(e) != null);
        return hit == null || hit.getHitEntity() == null ? null : objectOf(hit.getHitEntity());
    }

    /** Menerapkan ulang models.yml ke objek yang sedang dimuat. */
    public void reloadObjects() {
        ConfigManager configs = plugin.configs();
        for (MinerObject object : plugin.registry().all()) {
            String modelId = configs.modelId(object.type);
            if (models.exists(modelId)) object.modelId = modelId;
            else plugin.getLogger().warning("Model " + modelId + " tidak ada di ModelEngine; tetap " + object.modelId);
            World world = Bukkit.getWorld(object.world);
            Entity entity = Bukkit.getEntity(object.entityId);
            if (world != null && entity != null && object.status == MinerObject.Status.ACTIVE) {
                List<CollisionBox> boxes = configs.collisionBoxes(object.type);
                int yaw = Math.round(object.yaw);
                collision.restore(world, object.cells);
                if (!boxes.isEmpty()) {
                    double[] bounds = CollisionMath.bounds(yaw, boxes);
                    object.originX = CollisionMath.snap(object.originX, bounds[0], bounds[3]);
                    object.originZ = CollisionMath.snap(object.originZ, bounds[2], bounds[5]);
                }
                List<int[]> coords = CollisionMath.cells(object.originX, object.originY, object.originZ,
                        yaw, boxes, configs.minCoverage());
                coords.removeIf(c -> {
                    MinerObject other = plugin.registry().at(world.getBlockAt(c[0], c[1], c[2]));
                    return other != null && !other.id.equals(object.id);
                });
                object.cells = collision.plan(world, coords).cells();
                object.collision = CollisionBox.serialize(boxes);
                applyVisualPosition(object);
                entity.teleport(location(world, object));
                models.removeModels(entity);
                models.attach(entity, object.modelId, configs.modelScale(object.type));
                collision.place(world, object.cells);
            }
            plugin.registry().update(object);
        }
    }

    private void applyVisualPosition(MinerObject object) {
        double[] offset = plugin.configs().visualOffset(object.type);
        double[] turned = CollisionMath.rotate(Math.round(object.yaw), offset[0], offset[2]);
        object.x = object.originX + turned[0];
        object.y = object.originY + offset[1];
        object.z = object.originZ + turned[1];
    }

    private ArmorStand spawnStand(Location location, UUID objectId) {
        ArmorStand stand = location.getWorld().spawn(location, ArmorStand.class);
        stand.setVisible(false);
        stand.setGravity(false);
        stand.setBasePlate(false);
        stand.setArms(false);
        stand.setSmall(true);
        stand.setInvulnerable(true);
        stand.setPersistent(true);
        stand.setRemoveWhenFarAway(false);
        stand.setCollidable(false);
        stand.setCanPickupItems(false);
        stand.setSilent(true);
        stand.setRotation(location.getYaw(), location.getPitch());
        stand.getPersistentDataContainer().set(objectKey, PersistentDataType.STRING, objectId.toString());
        return stand;
    }

    private Double groundY(World world, double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int standing = (int) Math.floor(y - 0.05);
        if (world.getBlockAt(bx, standing, bz).getType().isSolid()) return y;
        for (int by = standing - 1; by >= standing - 6 && by >= world.getMinHeight(); by--) {
            Block block = world.getBlockAt(bx, by, bz);
            if (block.getType().isSolid()) return block.getBoundingBox().getMaxY();
        }
        return null;
    }

    /** Pemain yang berada di dalam area barrier dipindahkan ke luar agar tidak terjebak. */
    private void pushPlayersOut(World world, MinerObject object, List<CollisionBox> boxes) {
        if (boxes.isEmpty()) return;
        double[] b = CollisionMath.bounds(Math.round(object.yaw), boxes);
        double radians = Math.toRadians(object.yaw);
        double fx = Math.round(-Math.sin(radians));
        double fz = Math.round(Math.cos(radians));
        double[][] directions = {{fx, fz}, {-fx, -fz}, {fz, -fx}, {-fz, fx}};
        for (Player player : world.getPlayers()) {
            if (!intersects(player, object.cells)) continue;
            Location target = null;
            for (double[] d : directions) {
                double reach = d[0] > 0 ? b[3] : d[0] < 0 ? -b[0] : d[1] > 0 ? b[5] : -b[2];
                Location candidate = new Location(world, object.originX + d[0] * (reach + 0.8),
                        object.originY, object.originZ + d[1] * (reach + 0.8));
                if (candidate.getBlock().isPassable() && candidate.clone().add(0, 1, 0).getBlock().isPassable()) {
                    target = candidate;
                    break;
                }
            }
            if (target == null) target = new Location(world, object.originX, object.originY + b[4], object.originZ);
            target.setYaw(object.yaw + 180f);
            player.teleport(target);
        }
    }

    private boolean intersects(Player player, List<MinerObject.Cell> cells) {
        BoundingBox box = player.getBoundingBox();
        return cells.stream().anyMatch(c ->
                box.overlaps(new BoundingBox(c.x(), c.y(), c.z(), c.x() + 1, c.y() + 1, c.z() + 1)));
    }

    private Location location(World world, MinerObject object) {
        return new Location(world, object.x, object.y, object.z, object.yaw, object.pitch);
    }

    private String format(Location l) {
        return l.getWorld().getName() + " " + l.getBlockX() + "," + l.getBlockY() + "," + l.getBlockZ();
    }
}
