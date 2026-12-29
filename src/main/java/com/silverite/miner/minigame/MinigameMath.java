package com.silverite.miner.minigame;

/** Logika murni pointer dan zona target. Bar dibagi 40 slot, sama dengan gambar HUD. */
public final class MinigameMath {
    public static final int SLOTS = 40;

    private MinigameMath() {}

    /** Posisi pointer 0..1, bolak-balik. sweepTicks = waktu satu lintasan pada speed 1.0. */
    public static double position(long elapsedTicks, double speed, int sweepTicks) {
        double sweeps = Math.max(0, elapsedTicks) * speed / sweepTicks;
        double m = sweeps % 2.0;
        return m <= 1.0 ? m : 2.0 - m;
    }

    public static int slot(double position) {
        return Math.max(0, Math.min(SLOTS - 1, (int) (position * SLOTS)));
    }

    public static int zoneSlots(double targetPercent) {
        return (int) Math.max(1, Math.min(SLOTS, Math.round(targetPercent / 100.0 * SLOTS)));
    }

    public static boolean inZone(int slot, int zoneStart, int zoneSlots) {
        return slot >= zoneStart && slot < zoneStart + zoneSlots;
    }

    public static int latencyTicks(int pingMillis, int maxMillis) {
        return (Math.max(0, Math.min(pingMillis, maxMillis)) + 25) / 50;
    }
}
