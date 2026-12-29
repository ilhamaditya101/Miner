package com.silverite.miner.mining;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.config.ConfigManager;
import com.silverite.miner.entity.MinerObject;
import com.silverite.miner.minigame.ActivityType;
import com.silverite.miner.minigame.ProcessingJob;
import com.silverite.miner.reward.ItemSpec;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class MiningManager {
    private final SilveriteMiner plugin;
    private final Map<String, Long> cooldowns = new HashMap<>();

    public MiningManager(SilveriteMiner plugin) {
        this.plugin = plugin;
    }

    public void interact(Player player, MinerObject object) {
        ConfigManager configs = plugin.configs();
        if (plugin.minigames().isObjectBusy(object.id)) {
            configs.send(player, "busy");
            return;
        }
        if (plugin.pickaxes().entries().isEmpty()) {
            configs.send(player, "mining.no-pickaxes");
            return;
        }
        if (!plugin.pickaxes().isAllowed(player.getInventory().getItemInMainHand())) {
            configs.send(player, "mining.wrong-pickaxe");
            return;
        }
        String key = player.getUniqueId() + ":" + object.id;
        long wait = cooldowns.getOrDefault(key, 0L) - System.currentTimeMillis();
        if (wait > 0) {
            configs.send(player, "mining.cooldown", "seconds", (wait + 999) / 1000);
            return;
        }
        List<ItemSpec> inputs = configs.inputs(ActivityType.MINING);
        List<ItemSpec> rewards = configs.rewardsFor(ActivityType.MINING);
        if (!plugin.rewards().hasAll(player, inputs, 1)) {
            configs.send(player, "need", "items", plugin.rewards().describe(inputs, 1));
            return;
        }
        if (plugin.rewards().build(rewards, 1) == null) {
            configs.send(player, "error.reward");
            return;
        }
        long cooldown = (long) (configs.config().getDouble("processing.mining.cooldown-seconds", 5) * 1000);
        plugin.minigames().begin(player, ActivityType.MINING, object.id, new ProcessingJob(plugin,
                ActivityType.MINING, inputs, rewards, 1,
                p -> plugin.registry().get(object.id) != null
                        && plugin.pickaxes().isAllowed(p.getInventory().getItemInMainHand()),
                p -> cooldowns.put(key, System.currentTimeMillis() + cooldown)));
    }
}
