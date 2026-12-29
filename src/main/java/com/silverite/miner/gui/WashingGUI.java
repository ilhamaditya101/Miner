package com.silverite.miner.gui;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.entity.MinerObject;
import com.silverite.miner.minigame.ActivityType;

public final class WashingGUI extends ProcessingGUI {
    public WashingGUI(SilveriteMiner plugin, MinerObject object) {
        super(plugin, object, ActivityType.STATION_WASHING, "washing-station", "&8Washing Station");
    }
}
