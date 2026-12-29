package com.silverite.miner.minigame;

import org.bukkit.Location;

import java.util.UUID;

final class MinigameSession {
    enum Phase { MINIGAME, CHANNEL, DONE }

    final UUID player;
    final ActivityType activity;
    final UUID objectId; // null = tidak mengunci objek (river washing)
    final SessionHandler handler;
    int hitsNeeded;
    int allowedMisses;
    int timerTicks;
    int sweepTicks;
    int channelTicks;
    int zoneSlots;
    double speed;
    double maxMove;
    long startTick;
    long channelStartTick;
    Location anchor;
    Phase phase = Phase.MINIGAME;
    int zoneStart;
    int hits;
    int misses;
    int pointerSlot;

    MinigameSession(UUID player, ActivityType activity, UUID objectId, SessionHandler handler) {
        this.player = player;
        this.activity = activity;
        this.objectId = objectId;
        this.handler = handler;
    }
}
