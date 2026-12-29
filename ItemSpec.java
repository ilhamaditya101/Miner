package com.silverite.miner.reward;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/** Satu entri material input atau reward dari config. */
public record ItemSpec(boolean mmo, Material material, String mmoType, String mmoId, int amount) {

    /** Menerima satu mapping atau list mapping. */
    public static List<ItemSpec> list(Object node, Logger log, String path) {
        List<ItemSpec> out = new ArrayList<>();
        if (node == null) return out;
        List<?> entries = node instanceof List<?> list ? list : List.of(node);
        for (Object entry : entries) {
            Map<?, ?> map = asMap(entry);
            ItemSpec spec = map == null ? null : parse(map);
            if (spec == null) log.warning(path + ": entri tidak valid: " + map);
            else out.add(spec);
        }
        return out;
    }

    private static Map<?, ?> asMap(Object node) {
        if (node instanceof ConfigurationSection section) return section.getValues(false);
        if (node instanceof Map<?, ?> map) return map;
        return null;
    }

    private static ItemSpec parse(Map<?, ?> map) {
        Object type = map.get("type");
        String source = type == null ? "VANILLA" : type.toString().toUpperCase(Locale.ROOT);
        Object rawAmount = map.get("amount");
        int amount = rawAmount instanceof Number number ? number.intValue() : 1;
        if (amount < 1) return null;
        if (source.equals("MMOITEMS")) {
            Map<?, ?> item = asMap(map.get("item"));
            if (item == null || item.get("type") == null || item.get("id") == null) return null;
            return new ItemSpec(true, null, item.get("type").toString().toUpperCase(Locale.ROOT),
                    item.get("id").toString().toUpperCase(Locale.ROOT), amount);
        }
        if (!source.equals("VANILLA") || map.get("material") == null) return null;
        Material material = Material.matchMaterial(map.get("material").toString());
        return material == null || material.isAir() ? null : new ItemSpec(false, material, null, null, amount);
    }

    public String describe() {
        return mmo ? mmoType + ":" + mmoId : material.name();
    }
}
