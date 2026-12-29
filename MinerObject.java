package com.silverite.miner.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Data satu objek (Ore Chunk, Washing Station, atau Smelter). */
public final class MinerObject {
    /** Blok yang diganti barrier, beserta data blok aslinya. */
    public record Cell(int x, int y, int z, String original) {}

    public enum Status { ACTIVE, MISSING }

    public final UUID id;
    public final ObjectType type;
    public final String world;
    public UUID entityId;
    public String modelId;
    public double x, y, z;                   // posisi entity (visual)
    public float yaw, pitch;
    public double originX, originY, originZ; // titik dasar collision
    public String collision = "";
    public List<Cell> cells = new ArrayList<>();
    public Status status = Status.ACTIVE;
    public transient int missedChecks;

    public MinerObject(UUID id, ObjectType type, String world) {
        this.id = id;
        this.type = type;
        this.world = world;
    }
}
