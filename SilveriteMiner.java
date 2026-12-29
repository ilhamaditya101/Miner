package com.silverite.miner;

import com.silverite.miner.commands.MinerCommand;
import com.silverite.miner.config.ConfigManager;
import com.silverite.miner.entity.CollisionManager;
import com.silverite.miner.entity.EntityRegistry;
import com.silverite.miner.entity.MinerEntityManager;
import com.silverite.miner.entity.ModelEngineIntegration;
import com.silverite.miner.gui.GuiListener;
import com.silverite.miner.listeners.PlayerListener;
import com.silverite.miner.mining.MiningListener;
import com.silverite.miner.mining.MiningManager;
import com.silverite.miner.minigame.BetterHudIntegration;
import com.silverite.miner.minigame.MinigameListener;
import com.silverite.miner.minigame.MinigameManager;
import com.silverite.miner.pickaxe.PickaxeManager;
import com.silverite.miner.reward.MMOItemsIntegration;
import com.silverite.miner.reward.RewardManager;
import com.silverite.miner.smelting.SmeltingManager;
import com.silverite.miner.storage.DatabaseManager;
import com.silverite.miner.washing.RiverWashingManager;
import com.silverite.miner.washing.WashingStationManager;
import com.silverite.miner.washing.WashingWand;
import com.silverite.miner.washing.WashingZoneManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

public final class SilveriteMiner extends JavaPlugin {
    private ConfigManager configs;
    private DatabaseManager database;
    private EntityRegistry registry;
    private MinerEntityManager entities;
    private RewardManager rewards;
    private PickaxeManager pickaxes;
    private WashingZoneManager zones;
    private WashingWand wand;
    private BetterHudIntegration hud;
    private MinigameManager minigames;
    private MiningManager mining;
    private RiverWashingManager riverWashing;
    private WashingStationManager washingStations;
    private SmeltingManager smelting;
    private GuiListener guiListener;
    private boolean ready;

    @Override
    public void onEnable() {
        List<String> missing = new ArrayList<>();
        for (String name : List.of("ModelEngine", "MythicLib", "MMOItems")) {
            if (!getServer().getPluginManager().isPluginEnabled(name)) missing.add(name);
        }
        if (!missing.isEmpty()) {
            getLogger().severe("Dependency wajib tidak aktif: " + String.join(", ", missing)
                    + ". SilveriteMiner dinonaktifkan.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        configs = new ConfigManager(this);
        configs.reload();
        database = new DatabaseManager(getLogger());
        try {
            database.open(new File(getDataFolder(), "data.db"));

            MMOItemsIntegration mmo = new MMOItemsIntegration();
            rewards = new RewardManager(this, mmo);
            registry = new EntityRegistry(database);
            entities = new MinerEntityManager(this, new ModelEngineIntegration(getLogger()), new CollisionManager());
            pickaxes = new PickaxeManager(this, mmo);
            zones = new WashingZoneManager(this);
            registry.load();
            pickaxes.load();
            zones.load();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Gagal memuat data SQLite. Plugin dinonaktifkan.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        wand = new WashingWand(this);
        hud = new BetterHudIntegration(this);
        minigames = new MinigameManager(this, hud);
        mining = new MiningManager(this);
        riverWashing = new RiverWashingManager(this);
        washingStations = new WashingStationManager(this);
        smelting = new SmeltingManager(this);
        guiListener = new GuiListener(this);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new PlayerListener(this), this);
        pm.registerEvents(new MiningListener(this), this);
        pm.registerEvents(new MinigameListener(this), this);
        pm.registerEvents(wand, this);
        pm.registerEvents(guiListener, this);
        pm.registerEvents(entities, this);

        MinerCommand command = new MinerCommand(this);
        PluginCommand pluginCommand = getCommand("miner");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        hud.setup();
        minigames.start();
        entities.start();
        ready = true;
        getLogger().info("Aktif: " + registry.all().size() + " objek, " + zones.all().size() + " washing zone.");
    }

    @Override
    public void onDisable() {
        if (ready) {
            // Listener sudah tidak dipanggil saat onDisable, jadi item GUI dikembalikan manual di sini.
            minigames.shutdown();
            guiListener.closeAll();
            hud.shutdown();
            ready = false;
        }
        if (database != null) database.close();
    }

    public void reloadAll() {
        minigames.shutdown();
        guiListener.closeAll();
        configs.reload();
        hud.setup();
        entities.reloadObjects();
    }

    public ConfigManager configs() { return configs; }
    public DatabaseManager database() { return database; }
    public EntityRegistry registry() { return registry; }
    public MinerEntityManager entities() { return entities; }
    public RewardManager rewards() { return rewards; }
    public PickaxeManager pickaxes() { return pickaxes; }
    public WashingZoneManager zones() { return zones; }
    public WashingWand wand() { return wand; }
    public MinigameManager minigames() { return minigames; }
    public MiningManager mining() { return mining; }
    public RiverWashingManager riverWashing() { return riverWashing; }
    public WashingStationManager washingStations() { return washingStations; }
    public SmeltingManager smelting() { return smelting; }
}
