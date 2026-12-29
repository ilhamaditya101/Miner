package com.silverite.miner.minigame;

import com.silverite.miner.SilveriteMiner;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Seluruh logika minigame (server). BetterHud hanya menampilkan. */
public final class MinigameManager {
    private static final int GRACE_TICKS = 8;       // abaikan swing sisa klik kanan
    private static final int INPUT_DEBOUNCE = 4;    // satu klik = satu hit

    private final SilveriteMiner plugin;
    private final BetterHudIntegration hud;
    private final Map<UUID, MinigameSession> sessions = new LinkedHashMap<>();
    private final Map<UUID, Long> ignoreSwingUntil = new HashMap<>();
    private final Map<UUID, Long> lastInput = new HashMap<>();
    private long tick;

    public MinigameManager(SilveriteMiner plugin, BetterHudIntegration hud) {
        this.plugin = plugin;
        this.hud = hud;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::tickAll, 1L, 1L);
    }

    public boolean isActive(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    public ActivityType activity(Player player) {
        MinigameSession s = sessions.get(player.getUniqueId());
        return s == null ? null : s.activity;
    }

    public boolean isObjectBusy(UUID objectId) {
        return sessions.values().stream().anyMatch(s -> objectId.equals(s.objectId));
    }

    /** Klik kanan/drop juga mengirim animasi ayun; jangan dihitung sebagai hit. */
    public void ignoreSwing(Player player) {
        ignoreSwingUntil.put(player.getUniqueId(), tick + 1);
    }

    public boolean begin(Player player, ActivityType activity, UUID objectId, SessionHandler handler) {
        if (isActive(player) || (objectId != null && isObjectBusy(objectId))) return false;
        FileConfiguration config = plugin.configs().config();
        String game = "minigame." + activity.key() + ".";
        String process = "processing." + activity.key() + ".";
        MinigameSession s = new MinigameSession(player.getUniqueId(), activity, objectId, handler);
        s.hitsNeeded = Math.max(1, Math.min(5, config.getInt(process + "hits", 1)));
        s.allowedMisses = Math.max(0, config.getInt(process + "allowed-misses", 0));
        s.channelTicks = (int) (Math.max(0, config.getDouble(process + "channel-seconds", 0)) * 20);
        s.maxMove = Math.max(0.1, config.getDouble(process + "max-move", 0.6));
        s.timerTicks = (int) (Math.max(3, Math.min(99, config.getDouble("minigame.timer", 15))) * 20);
        s.sweepTicks = Math.max(5, config.getInt("minigame.base-sweep-ticks", 48));
        s.speed = Math.max(0.05, config.getDouble(game + "pointer-speed", 1.0));
        s.zoneSlots = MinigameMath.zoneSlots(config.getDouble(game + "target-size", 15));
        s.zoneStart = randomZone(s.zoneSlots);
        s.startTick = tick;
        s.anchor = player.getLocation();
        sessions.put(s.player, s);
        plugin.configs().send(player, "instruction", "hits", s.hitsNeeded, "time", s.timerTicks / 20);
        hud.render(player, s, s.timerTicks, 0);
        return true;
    }

    public void input(Player player) {
        UUID id = player.getUniqueId();
        MinigameSession s = sessions.get(id);
        if (s == null || s.phase != MinigameSession.Phase.MINIGAME) return;
        long elapsed = tick - s.startTick;
        if (elapsed < GRACE_TICKS) return;
        if (tick <= ignoreSwingUntil.getOrDefault(id, -1L)) return;
        if (tick - lastInput.getOrDefault(id, -100L) < INPUT_DEBOUNCE) return;
        lastInput.put(id, tick);

        FileConfiguration config = plugin.configs().config();
        int lag = config.getBoolean("minigame.latency-compensation.enabled", true)
                ? MinigameMath.latencyTicks(player.getPing(), config.getInt("minigame.latency-compensation.max-ms", 250))
                : 0;
        int slot = MinigameMath.slot(MinigameMath.position(elapsed - lag, s.speed, s.sweepTicks));
        if (MinigameMath.inZone(slot, s.zoneStart, s.zoneSlots)) {
            s.hits++;
            player.playSound(player.getLocation(), s.activity.sound(), 1f, 1.2f);
            if (s.hits < s.hitsNeeded) {
                s.zoneStart = randomZone(s.zoneSlots);
            } else if (s.channelTicks > 0) {
                s.phase = MinigameSession.Phase.CHANNEL;
                s.channelStartTick = tick;
                s.anchor = player.getLocation();
            } else {
                complete(player, s);
            }
        } else if (++s.misses > s.allowedMisses) {
            fail(player, s, FailReason.MISS);
        } else {
            player.playSound(player.getLocation(), "block.note_block.bass", 1f, 0.8f);
        }
    }

    public void cancel(Player player, FailReason reason) {
        MinigameSession s = sessions.get(player.getUniqueId());
        if (s != null) fail(player, s, reason);
    }

    public void cancelObject(UUID objectId) {
        for (MinigameSession s : new ArrayList<>(sessions.values())) {
            Player player = Bukkit.getPlayer(s.player);
            if (objectId.equals(s.objectId) && player != null) fail(player, s, FailReason.INVALID);
        }
    }

    public void forget(UUID player) {
        ignoreSwingUntil.remove(player);
        lastInput.remove(player);
        hud.clear(player);
    }

    public void shutdown() {
        for (MinigameSession s : new ArrayList<>(sessions.values())) {
            Player player = Bukkit.getPlayer(s.player);
            if (player != null) fail(player, s, FailReason.SHUTDOWN);
        }
        sessions.clear();
    }

    private void tickAll() {
        tick++;
        hud.tick(tick);
        for (MinigameSession s : new ArrayList<>(sessions.values())) {
            if (sessions.get(s.player) != s) continue;
            Player player = Bukkit.getPlayer(s.player);
            if (player == null) {
                sessions.remove(s.player);
                continue;
            }
            double moved = player.getWorld().equals(s.anchor.getWorld())
                    ? player.getLocation().distance(s.anchor) : Double.MAX_VALUE;
            if (s.phase == MinigameSession.Phase.MINIGAME) {
                long elapsed = tick - s.startTick;
                if (moved > 4.0) {
                    fail(player, s, FailReason.MOVED);
                } else if (elapsed >= s.timerTicks) {
                    fail(player, s, FailReason.TIMEOUT);
                } else {
                    s.pointerSlot = MinigameMath.slot(MinigameMath.position(elapsed, s.speed, s.sweepTicks));
                    hud.render(player, s, (int) (s.timerTicks - elapsed), 0);
                }
            } else {
                long done = tick - s.channelStartTick;
                if (moved > s.maxMove) fail(player, s, FailReason.MOVED);
                else if (done >= s.channelTicks) complete(player, s);
                else hud.render(player, s, 0, (int) (done * 100 / s.channelTicks));
            }
        }
    }

    private int randomZone(int size) {
        int max = MinigameMath.SLOTS - size;
        int min = Math.min(6, max);
        return min + ThreadLocalRandom.current().nextInt(max - min + 1);
    }

    private void complete(Player player, MinigameSession s) {
        if (!end(s)) return;
        boolean success = false;
        if (s.handler.stillValid(player)) success = s.handler.success(player);
        else s.handler.fail(player, FailReason.INVALID);
        hud.result(player, s, success, tick);
    }

    private void fail(Player player, MinigameSession s, FailReason reason) {
        if (!end(s)) return;
        s.handler.fail(player, reason);
        if (reason == FailReason.SHUTDOWN || reason == FailReason.DISCONNECT) hud.clear(s.player);
        else hud.result(player, s, false, tick);
    }

    // Sesi hanya bisa diakhiri sekali: mencegah reward ganda.
    private boolean end(MinigameSession s) {
        if (s.phase == MinigameSession.Phase.DONE) return false;
        s.phase = MinigameSession.Phase.DONE;
        sessions.remove(s.player, s);
        return true;
    }
}
