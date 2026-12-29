package com.silverite.miner.smelting;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.entity.MinerObject;
import com.silverite.miner.gui.SmeltingGUI;
import org.bukkit.entity.Player;

public final class SmeltingManager {
    private final SilveriteMiner plugin;

    public SmeltingManager(SilveriteMiner plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, MinerObject object) {
        if (plugin.configs().stations().getBoolean("smelter.exclusive", true)
                && plugin.minigames().isObjectBusy(object.id)) {
            plugin.configs().send(player, "busy");
            return;
        }
        new SmeltingGUI(plugin, object).open(player);
    }
}
