package com.silverite.miner.washing;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.config.ConfigManager;
import com.silverite.miner.gui.Buttons;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tongkat penanda zona: klik kiri = posisi 1, klik kanan = posisi 2. */
public final class WashingWand implements Listener {
    private final SilveriteMiner plugin;
    private final NamespacedKey key;
    private final Map<UUID, Location[]> selections = new HashMap<>();

    public WashingWand(SilveriteMiner plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "washing_wand");
    }

    public ItemStack createItem() {
        ConfigManager configs = plugin.configs();
        ItemStack item = Buttons.create(Material.BLAZE_ROD, configs.raw("wand.name"),
                configs.raw("wand.lore1"), configs.raw("wand.lore2"));
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isWand(ItemStack item) {
        if (item == null || item.getType() != Material.BLAZE_ROD) return false;
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !isWand(event.getItem())) return;
        Action action = event.getAction();
        if (action == Action.PHYSICAL) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        ConfigManager configs = plugin.configs();
        if (!player.hasPermission("silveriteminer.wand") && !player.hasPermission("silveriteminer.admin")) {
            configs.send(player, "command.no-permission");
            return;
        }
        Block block = player.getTargetBlockExact(6, FluidCollisionMode.ALWAYS);
        if (block == null) block = event.getClickedBlock();
        if (block == null) {
            configs.send(player, "wand.no-target");
            return;
        }
        boolean left = action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK;
        Location[] pick = selections.computeIfAbsent(player.getUniqueId(), id -> new Location[2]);
        pick[left ? 0 : 1] = block.getLocation();
        configs.send(player, "wand.pos", "n", left ? 1 : 2, "x", block.getX(), "y", block.getY(), "z", block.getZ());
        if (pick[0] != null && pick[1] != null) {
            plugin.zones().create(player, pick[0], pick[1]);
            selections.remove(player.getUniqueId());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (isWand(event.getPlayer().getInventory().getItemInMainHand())) event.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        selections.remove(event.getPlayer().getUniqueId());
    }
}
