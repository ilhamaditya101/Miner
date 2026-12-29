package com.silverite.miner.washing;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.entity.MinerObject;
import com.silverite.miner.gui.WashingGUI;
import org.bukkit.entity.Player;

public final class WashingStationManager {
    private final SilveriteMiner plugin;

    public WashingStationManager(SilveriteMiner plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, MinerObject object) {
        if (plugin.configs().stations().getBoolean("washing-station.exclusive", true)
                && plugin.minigames().isObjectBusy(object.id)) {
            plugin.configs().send(player, "busy");
            return;
        }
        new WashingGUI(plugin, object).open(player);
    }
}
