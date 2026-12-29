package com.silverite.miner.mining;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.minigame.ActivityType;
import com.silverite.miner.minigame.FailReason;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;

/** Mengganti item di tangan saat mining membatalkan sesi. */
public final class MiningListener implements Listener {
    private final SilveriteMiner plugin;

    public MiningListener(SilveriteMiner plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        if (plugin.minigames().activity(player) != ActivityType.MINING) return;
        ItemStack next = player.getInventory().getItem(event.getNewSlot());
        if (!plugin.pickaxes().isAllowed(next)) plugin.minigames().cancel(player, FailReason.INVALID);
    }
}
