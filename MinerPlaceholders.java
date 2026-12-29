package com.silverite.miner.minigame;

import com.silverite.miner.SilveriteMiner;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

/** %silverite_...% untuk dibaca BetterHud. Hanya dimuat jika PlaceholderAPI ada. */
public final class MinerPlaceholders extends PlaceholderExpansion {
    private final SilveriteMiner plugin;
    private final BetterHudIntegration hud;

    private MinerPlaceholders(SilveriteMiner plugin, BetterHudIntegration hud) {
        this.plugin = plugin;
        this.hud = hud;
    }

    static Runnable hook(SilveriteMiner plugin, BetterHudIntegration hud) {
        MinerPlaceholders expansion = new MinerPlaceholders(plugin, hud);
        expansion.register();
        return () -> expansion.unregister();
    }

    @Override
    public String getIdentifier() {
        return "silverite";
    }

    @Override
    public String getAuthor() {
        return "SilveriteMiner";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        return player == null ? "0" : hud.placeholder(player.getUniqueId(), params);
    }
}
