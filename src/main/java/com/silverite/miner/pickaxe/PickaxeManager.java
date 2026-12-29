package com.silverite.miner.pickaxe;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.reward.MMOItemsIntegration;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

/** Daftar pickaxe yang diizinkan. Identitas item: MMOItems TYPE+ID, CustomModelData, atau metadata. */
public final class PickaxeManager {
    public enum Kind { MMOITEMS, CUSTOM_MODEL_DATA, EXACT, VANILLA }

    public record Entry(Kind kind, Material material, String mmoType, String mmoId, int customModelData, String item) {
        public boolean sameAs(Entry o) {
            if (kind != o.kind) return false;
            return switch (kind) {
                case MMOITEMS -> Objects.equals(mmoType, o.mmoType) && Objects.equals(mmoId, o.mmoId);
                case CUSTOM_MODEL_DATA -> material == o.material && customModelData == o.customModelData;
                case EXACT -> item.equals(o.item);
                case VANILLA -> material == o.material;
            };
        }
    }

    private final SilveriteMiner plugin;
    private final MMOItemsIntegration mmo;
    private final List<Entry> entries = new ArrayList<>();

    public PickaxeManager(SilveriteMiner plugin, MMOItemsIntegration mmo) {
        this.plugin = plugin;
        this.mmo = mmo;
    }

    public void load() throws Exception {
        entries.clear();
        entries.addAll(plugin.database().loadPickaxes());
    }

    public void save(List<Entry> updated) throws Exception {
        List<Entry> copy = List.copyOf(updated);
        plugin.database().savePickaxes(copy);
        entries.clear();
        entries.addAll(copy);
    }

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    public ItemStack icon(Entry entry) {
        try {
            return deserialize(entry.item());
        } catch (RuntimeException e) {
            return new ItemStack(entry.material());
        }
    }

    /** null jika item tidak bisa dipakai sebagai pickaxe. */
    public Entry identify(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) return null;
        Material material = stack.getType();
        String data = serialize(normalize(stack));
        String type = mmo.typeOf(stack);
        if (type != null) return new Entry(Kind.MMOITEMS, material, type, mmo.idOf(stack), 0, data);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null && meta.hasCustomModelData()) {
            return new Entry(Kind.CUSTOM_MODEL_DATA, material, null, null, meta.getCustomModelData(), data);
        }
        boolean pickaxe = material.name().endsWith("_PICKAXE");
        boolean tagged = meta != null && !meta.getPersistentDataContainer().getKeys().isEmpty();
        if (!pickaxe && !tagged) return null;
        boolean special = tagged || (meta != null && (meta.hasDisplayName() || meta.hasLore() || meta.isUnbreakable()));
        return new Entry(special ? Kind.EXACT : Kind.VANILLA, material, null, null, 0, data);
    }

    public boolean isAllowed(ItemStack held) {
        if (held == null || held.getType().isAir()) return false;
        String type = mmo.typeOf(held);
        String id = type == null ? null : mmo.idOf(held);
        ItemMeta meta = held.getItemMeta();
        boolean hasModel = meta != null && meta.hasCustomModelData();
        boolean tagged = meta != null && !meta.getPersistentDataContainer().getKeys().isEmpty();
        for (Entry e : entries) {
            boolean match = switch (e.kind()) {
                case MMOITEMS -> type != null && type.equalsIgnoreCase(e.mmoType()) && e.mmoId().equalsIgnoreCase(id);
                case CUSTOM_MODEL_DATA -> type == null && held.getType() == e.material() && hasModel
                        && meta.getCustomModelData() == e.customModelData();
                case EXACT -> type == null && held.getType() == e.material()
                        && normalize(held).isSimilar(icon(e));
                case VANILLA -> type == null && held.getType() == e.material() && !hasModel && !tagged;
            };
            if (match) return true;
        }
        return false;
    }

    // Durability, enchant, dan biaya anvil diabaikan saat membandingkan.
    private static ItemStack normalize(ItemStack stack) {
        ItemStack copy = stack.clone();
        copy.setAmount(1);
        ItemMeta meta = copy.getItemMeta();
        if (meta != null) {
            if (meta instanceof Damageable damageable) damageable.setDamage(0);
            if (meta instanceof Repairable repairable) repairable.setRepairCost(0);
            for (Enchantment enchantment : new ArrayList<>(meta.getEnchants().keySet())) {
                meta.removeEnchant(enchantment);
            }
            copy.setItemMeta(meta);
        }
        return copy;
    }

    private static String serialize(ItemStack stack) {
        return Base64.getEncoder().encodeToString(stack.serializeAsBytes());
    }

    private static ItemStack deserialize(String data) {
        return ItemStack.deserializeBytes(Base64.getDecoder().decode(data));
    }
}
