package com.silverite.miner.washing;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.config.ConfigManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/** Area washing sungai. Hanya menyimpan koordinat; blok dunia tidak diubah. */
public final class WashingZoneManager {
    public record Zone(String id, String world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        public boolean contains(Block b) {
            return b.getWorld().getName().equals(world)
                    && b.getX() >= minX && b.getX() <= maxX
                    && b.getY() >= minY && b.getY() <= maxY
                    && b.getZ() >= minZ && b.getZ() <= maxZ;
        }

        public boolean near(Location l, double margin) {
            return l.getWorld().getName().equals(world)
                    && l.getX() >= minX - margin && l.getX() <= maxX + 1 + margin
                    && l.getY() >= minY - margin - 1 && l.getY() <= maxY + 1 + margin
                    && l.getZ() >= minZ - margin && l.getZ() <= maxZ + 1 + margin;
        }
    }

    private final SilveriteMiner plugin;
    private final Map<String, Zone> zones = new LinkedHashMap<>();

    public WashingZoneManager(SilveriteMiner plugin) {
        this.plugin = plugin;
    }

    public void load() throws Exception {
        zones.clear();
        for (Zone zone : plugin.database().loadZones()) zones.put(zone.id(), zone);
    }

    public Collection<Zone> all() {
        return List.copyOf(zones.values());
    }

    public boolean exists(String id) {
        return zones.containsKey(id);
    }

    public Zone at(Block block) {
        for (Zone zone : zones.values()) {
            if (zone.contains(block)) return zone;
        }
        return null;
    }

    public void create(Player player, Location a, Location b) {
        ConfigManager configs = plugin.configs();
        World world = a.getWorld();
        if (!world.equals(b.getWorld())) {
            configs.send(player, "zone.diff-world");
            return;
        }
        Zone zone = new Zone(UUID.randomUUID().toString().substring(0, 8), world.getName(),
                Math.min(a.getBlockX(), b.getBlockX()), Math.min(a.getBlockY(), b.getBlockY()),
                Math.min(a.getBlockZ(), b.getBlockZ()), Math.max(a.getBlockX(), b.getBlockX()),
                Math.max(a.getBlockY(), b.getBlockY()), Math.max(a.getBlockZ(), b.getBlockZ()));
        long volume = (long) (zone.maxX() - zone.minX() + 1) * (zone.maxY() - zone.minY() + 1)
                * (zone.maxZ() - zone.minZ() + 1);
        int maxVolume = configs.zones().getInt("settings.max-volume", 20000);
        if (volume > maxVolume) {
            configs.send(player, "zone.too-big", "max", maxVolume);
            return;
        }
        int water = 0;
        for (int x = zone.minX(); x <= zone.maxX(); x++) {
            for (int y = zone.minY(); y <= zone.maxY(); y++) {
                for (int z = zone.minZ(); z <= zone.maxZ(); z++) {
                    if (isWater(world.getBlockAt(x, y, z))) water++;
                }
            }
        }
        int min = Math.max(1, configs.zones().getInt("settings.min-water-blocks", 4));
        if (water < min) {
            configs.send(player, "zone.no-water", "min", min);
            return;
        }
        try {
            plugin.database().saveZone(zone);
            zones.put(zone.id(), zone);
            configs.send(player, "zone.created", "id", zone.id(), "water", water);
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Gagal menyimpan washing zone", e);
            configs.send(player, "error.database");
        }
    }

    public void remove(Player player, Zone zone) {
        try {
            plugin.database().deleteZone(zone.id());
            zones.remove(zone.id());
            plugin.configs().send(player, "zone.removed", "id", zone.id());
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Gagal menghapus washing zone", e);
            plugin.configs().send(player, "error.database");
        }
    }

    public static boolean isWater(Block block) {
        Material type = block.getType();
        if (type == Material.WATER || type == Material.BUBBLE_COLUMN) return true;
        return block.getBlockData() instanceof Waterlogged data && data.isWaterlogged();
    }
}
