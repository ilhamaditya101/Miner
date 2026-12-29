package com.silverite.miner.gui;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.entity.MinerObject;
import com.silverite.miner.minigame.ActivityType;

public final class SmeltingGUI extends ProcessingGUI {
    public SmeltingGUI(SilveriteMiner plugin, MinerObject object) {
        super(plugin, object, ActivityType.SMELTING, "smelter", "&8Smelter");
    }
}
