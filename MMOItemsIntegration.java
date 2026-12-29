package com.silverite.miner.reward;

import io.lumine.mythic.lib.api.item.NBTItem;
import net.Indyuce.mmoitems.MMOItems;
import net.Indyuce.mmoitems.api.Type;
import org.bukkit.inventory.ItemStack;

/** Satu-satunya tempat yang menyentuh API MMOItems/MythicLib. */
public final class MMOItemsIntegration {

    public ItemStack create(String typeName, String id) {
        Type type = MMOItems.plugin.getTypes().get(typeName);
        return type == null ? null : MMOItems.plugin.getItem(type, id);
    }

    /** TYPE MMOItems, atau null jika bukan item MMOItems. */
    public String typeOf(ItemStack item) {
        if (item == null || item.getType().isAir()) return null;
        NBTItem nbt = NBTItem.get(item);
        return nbt.hasType() ? nbt.getType() : null;
    }

    public String idOf(ItemStack item) {
        if (item == null || item.getType().isAir()) return null;
        NBTItem nbt = NBTItem.get(item);
        return nbt.hasType() ? nbt.getString("MMOITEMS_ITEM_ID") : null;
    }
}
