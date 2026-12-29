package com.silverite.miner.washing;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.minigame.ActivityType;
import com.silverite.miner.minigame.ProcessingJob;
import com.silverite.miner.reward.ItemSpec;
import com.silverite.miner.reward.RewardManager;
import org.bukkit.FluidCollisionMode;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.List;

public final class RiverWashingManager {
    private final SilveriteMiner plugin;

    public RiverWashingManager(SilveriteMiner plugin) {
        this.plugin = plugin;
    }

    /** @return true jika klik ini milik river washing (sehingga interaksi vanilla dibatalkan). */
    public boolean tryStart(Player player) {
        FileConfiguration settings = plugin.configs().zones();
        if (settings.getBoolean("settings.require-sneak", true) && !player.isSneaking()) return false;
        Block water = player.getTargetBlockExact(5, FluidCollisionMode.ALWAYS);
        if (water == null || !WashingZoneManager.isWater(water)) return false;
        List<ItemSpec> inputs = plugin.configs().inputs(ActivityType.RIVER_WASHING);
        RewardManager rewards = plugin.rewards();
        if (inputs.isEmpty() || !rewards.carriesAny(player, inputs)) return false;

        WashingZoneManager.Zone zone = plugin.zones().at(water);
        double margin = settings.getDouble("settings.player-margin", 2.0);
        if (zone == null || !zone.near(player.getLocation(), margin)) {
            plugin.configs().send(player, "washing.not-in-zone");
            return true;
        }
        if (!rewards.hasAll(player, inputs, 1)) {
            plugin.configs().send(player, "need", "items", rewards.describe(inputs, 1));
            return true;
        }
        List<ItemSpec> output = plugin.configs().rewardsFor(ActivityType.RIVER_WASHING);
        if (rewards.build(output, 1) == null) {
            plugin.configs().send(player, "error.reward");
            return true;
        }
        plugin.minigames().begin(player, ActivityType.RIVER_WASHING, null, new ProcessingJob(plugin,
                ActivityType.RIVER_WASHING, inputs, output, 1,
                p -> plugin.zones().exists(zone.id()) && zone.near(p.getLocation(), margin + 1.5), p -> {}));
        return true;
    }
}
