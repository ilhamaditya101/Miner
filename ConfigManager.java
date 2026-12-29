package com.silverite.miner.config;

import com.silverite.miner.entity.CollisionBox;
import com.silverite.miner.entity.ObjectType;
import com.silverite.miner.minigame.ActivityType;
import com.silverite.miner.reward.ItemSpec;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ConfigManager {
    private static final List<String> FILES = List.of(
            "config.yml", "rewards.yml", "models.yml", "messages.yml", "stations.yml", "zones.yml");

    private final JavaPlugin plugin;
    private final Map<String, YamlConfiguration> loaded = new HashMap<>();

    public ConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        for (String name : FILES) {
            File file = new File(plugin.getDataFolder(), name);
            if (!file.exists()) plugin.saveResource(name, false);
            YamlConfiguration yaml = new YamlConfiguration();
            try {
                yaml.load(file);
            } catch (IOException | InvalidConfigurationException e) {
                plugin.getLogger().severe("Format " + name + " salah: " + e.getMessage());
                if (loaded.containsKey(name)) continue; // pertahankan versi sebelumnya
            }
            // Hanya messages.yml yang memakai default dari JAR (agar key baru tidak kosong).
            if (name.equals("messages.yml")) {
                InputStream defaults = plugin.getResource(name);
                if (defaults != null) {
                    yaml.setDefaults(YamlConfiguration.loadConfiguration(
                            new InputStreamReader(defaults, StandardCharsets.UTF_8)));
                }
            }
            loaded.put(name, yaml);
        }
        validate();
    }

    public FileConfiguration config() { return loaded.get("config.yml"); }
    public FileConfiguration rewards() { return loaded.get("rewards.yml"); }
    public FileConfiguration models() { return loaded.get("models.yml"); }
    public FileConfiguration messages() { return loaded.get("messages.yml"); }
    public FileConfiguration stations() { return loaded.get("stations.yml"); }
    public FileConfiguration zones() { return loaded.get("zones.yml"); }

    public static Component color(String text) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }

    public String raw(String key, Object... pairs) {
        String text = messages().getString(key, key);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            text = text.replace("{" + pairs[i] + "}", String.valueOf(pairs[i + 1]));
        }
        return text;
    }

    public void send(CommandSender to, String key, Object... pairs) {
        to.sendMessage(color(messages().getString("prefix", "") + raw(key, pairs)));
    }

    public List<ItemSpec> inputs(ActivityType type) {
        String path = "processing." + type.key() + ".input";
        return ItemSpec.list(config().get(path), plugin.getLogger(), "config.yml " + path);
    }

    public List<ItemSpec> rewardsFor(ActivityType type) {
        String path = "rewards." + type.key();
        return ItemSpec.list(rewards().get(path), plugin.getLogger(), "rewards.yml " + path);
    }

    public String modelId(ObjectType type) {
        return models().getString("models." + type.key() + ".model-id", type.defaultModel())
                .toLowerCase(Locale.ROOT);
    }

    public double modelScale(ObjectType type) {
        return models().getDouble("models." + type.key() + ".scale", 1.0);
    }

    /** Offset visual {x, y, z} dalam blok, mengikuti rotasi model. Tidak memengaruhi collision. */
    public double[] visualOffset(ObjectType type) {
        String base = "models." + type.key() + ".offset-";
        return new double[]{models().getDouble(base + "x"), models().getDouble(base + "y"), models().getDouble(base + "z")};
    }

    public double minCoverage() {
        return Math.max(0.05, Math.min(1.0, models().getDouble("collision-min-coverage", 0.5)));
    }

    public List<CollisionBox> collisionBoxes(ObjectType type) {
        List<CollisionBox> boxes = new ArrayList<>();
        ConfigurationSection section = models().getConfigurationSection("collision." + type.key());
        if (section == null || !section.getBoolean("enabled", true)) return boxes;
        List<Map<?, ?>> list = section.getMapList("boxes");
        if (list.isEmpty()) {
            addBox(boxes, section.getValues(false), type);
        } else {
            for (Map<?, ?> map : list) addBox(boxes, map, type);
        }
        return boxes;
    }

    private void addBox(List<CollisionBox> boxes, Map<?, ?> map, ObjectType type) {
        CollisionBox box = new CollisionBox(number(map, "width"), number(map, "height"), number(map, "depth"),
                number(map, "offset-x"), number(map, "offset-y"), number(map, "offset-z"));
        if (box.width() <= 0 || box.height() <= 0 || box.depth() <= 0
                || box.width() > 16 || box.height() > 16 || box.depth() > 16) {
            plugin.getLogger().warning("models.yml collision." + type.key() + ": ukuran box harus 0-16, dilewati.");
            return;
        }
        boxes.add(box);
    }

    private static double number(Map<?, ?> map, String key) {
        return map.get(key) instanceof Number n ? n.doubleValue() : 0.0;
    }

    private void validate() {
        for (ActivityType type : ActivityType.values()) {
            if (rewardsFor(type).isEmpty()) {
                plugin.getLogger().warning("rewards.yml: reward untuk " + type.key() + " kosong/tidak valid.");
            }
        }
        checkCapacity(ActivityType.STATION_WASHING, "washing-station");
        checkCapacity(ActivityType.SMELTING, "smelter");
    }

    private void checkCapacity(ActivityType type, String station) {
        List<ItemSpec> inputs = inputs(type);
        if (inputs.isEmpty()) {
            plugin.getLogger().warning("config.yml: input " + type.key() + " kosong; proses ini tidak bisa dipakai.");
        } else if (stations().getInt(station + ".capacity", 2) < inputs.get(0).amount()) {
            plugin.getLogger().warning("stations.yml: " + station + ".capacity lebih kecil dari amount input pertama "
                    + type.key() + "; proses tidak akan bisa dimulai.");
        }
    }
}
