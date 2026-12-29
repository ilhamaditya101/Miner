package com.silverite.miner.minigame;

import java.util.Locale;

public enum FailReason {
    MISS, TIMEOUT, MOVED, DAMAGED, CANCELLED, DISCONNECT, DEATH, INVALID, SHUTDOWN;

    /** Gagal karena minigame (aturan consume-on-fail). */
    public boolean isMinigameFailure() {
        return this == MISS || this == TIMEOUT;
    }

    /** Dibatalkan oleh pemain (aturan consume-on-cancel). */
    public boolean isPlayerCancel() {
        return this == MOVED || this == DAMAGED || this == CANCELLED || this == DISCONNECT;
    }

    public String messageKey() {
        return "fail." + name().toLowerCase(Locale.ROOT);
    }
}
