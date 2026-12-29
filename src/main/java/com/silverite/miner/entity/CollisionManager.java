package com.silverite.miner.entity;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Collision fisik memakai blok BARRIER. Hanya blok kosong/tanaman kecil yang diganti;
 * data aslinya disimpan dan dipulihkan saat objek dihapus.
 */
public final class CollisionManager {
    public record Plan(List<MinerObject.Cell> cells, int occupied) {}

    private final Set<Material> replaceable = EnumSet.of(Material.AIR);

    public CollisionManager() {
        for (String name : List.of("CAVE_AIR", "VOID_AIR", "GRASS", "SHORT_GRASS", "FERN", "DEAD_BUSH", "SNOW")) {
            Material material = Material.matchMaterial(name);
            if (material != null) replaceable.add(material);
        }
    }

    public Plan plan(World world, List<int[]> coords) {
        List<MinerObject.Cell> cells = new ArrayList<>();
        int occupied = 0;
        for (int[] c : coords) {
            if (c[1] < world.getMinHeight() || c[1] >= world.getMaxHeight()) continue;
            Block block = world.getBlockAt(c[0], c[1], c[2]);
            if (replaceable.contains(block.getType())) {
                cells.add(new MinerObject.Cell(c[0], c[1], c[2], block.getBlockData().getAsString()));
            } else {
                occupied++; // blok dunia yang ada tidak pernah ditimpa
            }
        }
        return new Plan(cells, occupied);
    }

    public void place(World world, List<MinerObject.Cell> cells) {
        for (MinerObject.Cell cell : cells) {
            if (!world.isChunkLoaded(cell.x() >> 4, cell.z() >> 4)) continue;
            Block block = world.getBlockAt(cell.x(), cell.y(), cell.z());
            if (replaceable.contains(block.getType())) block.setType(Material.BARRIER, false);
        }
    }

    public void restore(World world, List<MinerObject.Cell> cells) {
        for (MinerObject.Cell cell : cells) {
            Block block = world.getBlockAt(cell.x(), cell.y(), cell.z());
            if (block.getType() != Material.BARRIER) continue; // sudah diganti pihak lain
            block.setBlockData(Bukkit.createBlockData(cell.original()), false);
        }
    }
}
