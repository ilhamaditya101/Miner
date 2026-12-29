package com.silverite.miner.minigame;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.config.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Visual minigame. Dengan BetterHud: nilai dikirim lewat PlaceholderAPI (%silverite_...%) dan
 * HUD dirender oleh file di plugins/BetterHud. Tanpa itu: fallback title + action bar.
 */
public final class BetterHudIntegration {
    private record State(int mode, int phase, int pointer, int zoneStart, int zoneEnd, int time,
                         int hits, int need, int progress, int result, long expires) {}

    private final SilveriteMiner plugin;
    private final Map<UUID, State> states = new ConcurrentHashMap<>(); // dibaca thread async BetterHud
    private Runnable unhook;
    private boolean betterHud;

    public BetterHudIntegration(SilveriteMiner plugin) {
        this.plugin = plugin;
    }

    public void setup() {
        String mode = plugin.configs().config().getString("hud.mode", "auto").toLowerCase(Locale.ROOT);
        PluginManager plugins = Bukkit.getPluginManager();
        boolean available = plugins.isPluginEnabled("BetterHud") && plugins.isPluginEnabled("PlaceholderAPI");
        if (available && unhook == null) unhook = MinerPlaceholders.hook(plugin, this);
        boolean installed = available && installPack();
        betterHud = available && (mode.equals("betterhud") || (mode.equals("auto") && installed));
        if (!betterHud && !mode.equals("actionbar")) {
            plugin.getLogger().warning("HUD BetterHud tidak dipakai (butuh BetterHud + PlaceholderAPI + file HUD)."
                    + " Memakai HUD action bar.");
        }
    }

    public void shutdown() {
        states.clear();
        if (unhook != null) unhook.run();
        unhook = null;
    }

    private boolean installPack() {
        File dir = new File(plugin.getDataFolder().getParentFile(), "BetterHud");
        File marker = new File(dir, "huds/silverite.yml");
        if (!plugin.configs().config().getBoolean("hud.auto-install", true)) return marker.exists();
        if (!dir.isDirectory()) return false;
        int copied = 0;
        try (InputStream list = plugin.getResource("betterhud/files.txt")) {
            if (list == null) return marker.exists();
            for (String line : new String(list.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                String path = line.trim();
                if (path.isEmpty()) continue;
                File target = new File(dir, path);
                if (target.exists()) continue; // editan admin tidak ditimpa
                Files.createDirectories(target.getParentFile().toPath());
                try (InputStream in = plugin.getResource("betterhud/" + path)) {
                    if (in != null) {
                        Files.copy(in, target.toPath());
                        copied++;
                    }
                }
            }
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Gagal menyalin file HUD BetterHud", e);
        }
        if (copied > 0) {
            plugin.getLogger().info(copied + " file HUD disalin ke plugins/BetterHud."
                    + " Jalankan /betterhud reload lalu /miner reload.");
        }
        // Baru disalin = BetterHud belum memuatnya; tetap pakai action bar dulu agar HUD tidak kosong.
        return copied == 0 && marker.exists();
    }

    String placeholder(UUID player, String key) {
        State s = states.get(player);
        if (s == null) return key.equals("pointer") || key.startsWith("zone") ? "-1" : "0";
        return switch (key) {
            case "mode" -> Integer.toString(s.mode());
            case "phase" -> Integer.toString(s.phase());
            case "pointer" -> Integer.toString(s.pointer());
            case "zone_start" -> Integer.toString(s.zoneStart());
            case "zone_end" -> Integer.toString(s.zoneEnd());
            case "time" -> Integer.toString(s.time());
            case "time_tens" -> Integer.toString(s.time() / 10);
            case "time_ones" -> Integer.toString(s.time() % 10);
            case "hits" -> Integer.toString(s.hits());
            case "need" -> Integer.toString(s.need());
            case "progress" -> Integer.toString(s.progress());
            case "result" -> Integer.toString(s.result());
            default -> null;
        };
    }

    void render(Player player, MinigameSession s, int ticksLeft, int progress) {
        boolean channel = s.phase == MinigameSession.Phase.CHANNEL;
        int seconds = (ticksLeft + 19) / 20;
        states.put(player.getUniqueId(), new State(s.activity.hudMode(), channel ? 2 : 1,
                channel ? -1 : s.pointerSlot, channel ? -1 : s.zoneStart,
                channel ? -1 : s.zoneStart + s.zoneSlots - 1, seconds, s.hits, s.hitsNeeded,
                progress, 0, Long.MAX_VALUE));
        if (betterHud) return;
        ConfigManager configs = plugin.configs();
        if (channel) {
            String label = configs.raw("hud.channel-" + s.activity.key());
            player.sendActionBar(ConfigManager.color(s.activity.color() + label + " &8[" + bar(progress / 5) + "&8] &f"
                    + progress + "%"));
            return;
        }
        if (ticksLeft % 20 == 0) {
            title(player, s.activity.color() + "&l" + s.activity.title() + " &8| &f" + seconds + "s",
                    configs.raw("hud.hint"), 1100);
        }
        player.sendActionBar(ConfigManager.color(gauge(s) + " &f" + seconds + "s &e" + "◆".repeat(s.hits)
                + "&7" + "◇".repeat(Math.max(0, s.hitsNeeded - s.hits))));
    }

    void result(Player player, MinigameSession s, boolean success, long now) {
        states.put(player.getUniqueId(), new State(s.activity.hudMode(), 3, -1, -1, -1, 0,
                s.hits, s.hitsNeeded, 0, success ? 1 : 2, now + 30));
        if (betterHud) return;
        player.sendActionBar(Component.empty());
        String text = plugin.configs().raw(success ? "hud.success" : "hud.failed", "activity", s.activity.title());
        title(player, text, "", 1500);
    }

    void tick(long now) {
        states.values().removeIf(s -> s.expires() <= now);
    }

    void clear(UUID player) {
        states.remove(player);
    }

    private void title(Player player, String main, String sub, int millis) {
        player.showTitle(Title.title(ConfigManager.color(main), ConfigManager.color(sub),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(millis), Duration.ofMillis(200))));
    }

    private String gauge(MinigameSession s) {
        StringBuilder out = new StringBuilder("&8[");
        for (int i = 0; i < MinigameMath.SLOTS; i++) {
            if (i == s.pointerSlot) out.append("&c&l┃");
            else if (MinigameMath.inZone(i, s.zoneStart, s.zoneSlots)) out.append("&9|");
            else out.append("&8|");
        }
        return out.append("&8]").toString();
    }

    private String bar(int filled) {
        return "&9" + "|".repeat(Math.max(0, Math.min(20, filled)))
                + "&8" + "|".repeat(Math.max(0, 20 - filled));
    }
}
