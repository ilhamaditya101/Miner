package com.silverite.miner.entity;

import com.silverite.miner.storage.DatabaseManager;
import org.bukkit.block.Block;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Cache memori dari tabel objects dan indeks blok collision. Hanya diakses dari main thread. */
public final class EntityRegistry {
    private final DatabaseManager database;
    private final Map<UUID, MinerObject> objects = new LinkedHashMap<>();
    private final Map<String, UUID> byCell = new HashMap<>();

    public EntityRegistry(DatabaseManager database) {
        this.database = database;
    }

    public void load() throws Exception {
        for (MinerObject object : database.loadObjects()) index(object);
    }

    public void add(MinerObject object) throws Exception {
        database.saveObject(object);
        index(object);
    }

    public void update(MinerObject object) {
        unindex(object.id);
        index(object);
        database.saveObjectLater(object);
    }

    public void remove(MinerObject object) {
        unindex(object.id);
        database.deleteObjectLater(object.id);
    }

    public MinerObject get(UUID id) {
        return objects.get(id);
    }

    /** Objek yang memiliki blok collision ini, atau null. */
    public MinerObject at(Block block) {
        UUID id = byCell.get(key(block.getWorld().getName(), block.getX(), block.getY(), block.getZ()));
        return id == null ? null : objects.get(id);
    }

    public Collection<MinerObject> all() {
        return List.copyOf(objects.values());
    }

    private void index(MinerObject object) {
        objects.put(object.id, object);
        if (object.status != MinerObject.Status.ACTIVE) return;
        for (MinerObject.Cell cell : object.cells) {
            byCell.put(key(object.world, cell.x(), cell.y(), cell.z()), object.id);
        }
    }

    private void unindex(UUID id) {
        objects.remove(id);
        byCell.values().removeIf(id::equals);
    }

    private static String key(String world, int x, int y, int z) {
        return world + ':' + x + ':' + y + ':' + z;
    }
}
