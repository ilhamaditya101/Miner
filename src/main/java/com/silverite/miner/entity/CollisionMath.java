package com.silverite.miner.entity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Perhitungan murni (tanpa Bukkit) untuk grid collision.
 * Konvensi: -Z lokal = depan model (sama dengan Blockbench), depan model mengikuti yaw entity.
 */
public final class CollisionMath {
    private static final double EPS = 1.0e-6;

    private CollisionMath() {}

    public static int snapYaw(float yaw) {
        return Math.floorMod(Math.round(yaw / 90f) * 90, 360);
    }

    /** Memutar titik lokal (x, z) ke selisih dunia {dx, dz}. */
    public static double[] rotate(int yaw, double x, double z) {
        return switch (Math.floorMod(yaw, 360)) {
            case 0 -> new double[]{-x, -z};
            case 90 -> new double[]{z, -x};
            case 180 -> new double[]{x, z};
            case 270 -> new double[]{-z, x};
            default -> throw new IllegalArgumentException("Yaw harus kelipatan 90: " + yaw);
        };
    }

    /** {minX, minY, minZ, maxX, maxY, maxZ} relatif terhadap titik dasar, sumbu dunia. */
    public static double[] bounds(int yaw, CollisionBox box) {
        double[] a = rotate(yaw, box.offsetX() - box.width() / 2, box.offsetZ() - box.depth() / 2);
        double[] b = rotate(yaw, box.offsetX() + box.width() / 2, box.offsetZ() + box.depth() / 2);
        return new double[]{
                Math.min(a[0], b[0]), box.offsetY(), Math.min(a[1], b[1]),
                Math.max(a[0], b[0]), box.offsetY() + box.height(), Math.max(a[1], b[1])};
    }

    public static double[] bounds(int yaw, List<CollisionBox> boxes) {
        double[] out = null;
        for (CollisionBox box : boxes) {
            double[] b = bounds(yaw, box);
            if (out == null) {
                out = b;
                continue;
            }
            for (int i = 0; i < 3; i++) {
                out[i] = Math.min(out[i], b[i]);
                out[i + 3] = Math.max(out[i + 3], b[i + 3]);
            }
        }
        return out == null ? new double[6] : out;
    }

    /** Menggeser titik dasar agar collision sejajar dengan grid blok. */
    public static double snap(double desired, double min, double max) {
        long cells = Math.max(1, Math.round(max - min));
        double center = (min + max) / 2;
        return Math.round(desired + center - cells / 2.0) + cells / 2.0 - center;
    }

    /** Blok yang tertutup minimal sebesar coverage pada setiap sumbu. */
    public static List<int[]> cells(double ox, double oy, double oz, int yaw,
                                    List<CollisionBox> boxes, double coverage) {
        Map<String, int[]> out = new LinkedHashMap<>();
        for (CollisionBox box : boxes) {
            double[] b = bounds(yaw, box);
            for (int x : axis(ox + b[0], ox + b[3], coverage)) {
                for (int y : axis(oy + b[1], oy + b[4], coverage)) {
                    for (int z : axis(oz + b[2], oz + b[5], coverage)) {
                        out.put(x + ":" + y + ":" + z, new int[]{x, y, z});
                    }
                }
            }
        }
        return new ArrayList<>(out.values());
    }

    private static List<Integer> axis(double min, double max, double coverage) {
        List<Integer> out = new ArrayList<>();
        double need = Math.min(coverage, max - min);
        for (int i = (int) Math.floor(min + EPS); i < (int) Math.ceil(max - EPS); i++) {
            double overlap = Math.min(max, i + 1) - Math.max(min, i);
            if (overlap + EPS >= need) out.add(i);
        }
        return out;
    }
}
