package com.silverite.miner.minigame;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.reward.ItemSpec;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Aturan bahan dan reward satu proses. Bahan tetap berada di inventory pemain selama minigame,
 * dan baru dikonsumsi saat selesai, sehingga tidak bisa hilang atau terduplikasi.
 */
public final class ProcessingJob implements SessionHandler {
    private final SilveriteMiner plugin;
    private final ActivityType activity;
    private final List<ItemSpec> inputs;
    private final List<ItemSpec> rewards;
    private final int batches;
    private final Predicate<Player> validity;
    private final Consumer<Player> afterSuccess;

    public ProcessingJob(SilveriteMiner plugin, ActivityType activity, List<ItemSpec> inputs, List<ItemSpec> rewards,
                         int batches, Predicate<Player> validity, Consumer<Player> afterSuccess) {
        this.plugin = plugin;
        this.activity = activity;
        this.inputs = inputs;
        this.rewards = rewards;
        this.batches = batches;
        this.validity = validity;
        this.afterSuccess = afterSuccess;
    }

    @Override
    public boolean stillValid(Player player) {
        return validity.test(player) && plugin.rewards().hasAll(player, inputs, batches);
    }

    @Override
    public boolean success(Player player) {
        List<ItemStack> items = plugin.rewards().build(rewards, batches);
        if (items == null) {
            plugin.configs().send(player, "error.reward");
            return false;
        }
        if (!plugin.rewards().hasAll(player, inputs, batches)) {
            plugin.configs().send(player, FailReason.INVALID.messageKey());
            return false;
        }
        plugin.rewards().consume(player, inputs, batches);
        plugin.rewards().give(player, items);
        plugin.configs().send(player, "success", "rewards", plugin.rewards().describe(rewards, batches));
        afterSuccess.accept(player);
        return true;
    }

    @Override
    public void fail(Player player, FailReason reason) {
        FileConfiguration config = plugin.configs().config();
        String base = "processing." + activity.key() + ".";
        boolean consume = (reason.isMinigameFailure() && config.getBoolean(base + "consume-on-fail", false))
                || (reason.isPlayerCancel() && config.getBoolean(base + "consume-on-cancel", false));
        plugin.configs().send(player, reason.messageKey());
        if (inputs.isEmpty()) return;
        if (consume && plugin.rewards().hasAll(player, inputs, batches)) {
            plugin.rewards().consume(player, inputs, batches);
            plugin.configs().send(player, "materials.consumed");
        } else {
            plugin.configs().send(player, "materials.kept");
        }
    }
}
