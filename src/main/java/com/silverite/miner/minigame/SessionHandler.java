package com.silverite.miner.minigame;

import org.bukkit.entity.Player;

public interface SessionHandler {
    boolean stillValid(Player player);

    /** @return true jika reward benar-benar diberikan. */
    boolean success(Player player);

    void fail(Player player, FailReason reason);
}
