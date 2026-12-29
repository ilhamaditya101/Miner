package com.silverite.miner.listeners;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.entity.MinerObject;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Interaksi klik kanan (barrier/entity/air) dan proteksi blok collision. */
public final class PlayerListener implements Listener {
    private final SilveriteMiner plugin;
    private final Map<UUID, Long> lastUse = new HashMap<>();

    public PlayerListener(SilveriteMiner plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_BLOCK && action != Action.RIGHT_CLICK_AIR) return;
        Player player = event.getPlayer();
        Block block = event.getClickedBlock();
        MinerObject object = block == null ? null : plugin.registry().at(block);
        if (object != null) event.setCancelled(true); // barrier dianggap bagian dari model
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (plugin.wand().isWand(event.getItem()) || plugin.minigames().isActive(player)) return;
        if (object != null) {
            plugin.minigames().ignoreSwing(player);
            use(player, object);
        } else if (plugin.riverWashing().tryStart(player)) {
            event.setCancelled(true);
            plugin.minigames().ignoreSwing(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntity(PlayerInteractEntityEvent event) {
        handleEntity(event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityAt(PlayerInteractAtEntityEvent event) {
        handleEntity(event);
    }

    private void handleEntity(PlayerInteractEntityEvent event) {
        MinerObject object = plugin.entities().objectOf(event.getRightClicked());
        if (object == null) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        plugin.minigames().ignoreSwing(event.getPlayer());
        use(event.getPlayer(), object);
    }

    @EventHandler
    public void onManipulate(PlayerArmorStandManipulateEvent event) {
        if (plugin.entities().objectOf(event.getRightClicked()) != null) event.setCancelled(true);
    }

    private void use(Player player, MinerObject object) {
        long now = System.currentTimeMillis();
        if (now - lastUse.getOrDefault(player.getUniqueId(), 0L) < 500) return; // anti spam klik
        lastUse.put(player.getUniqueId(), now);
        if (plugin.minigames().isActive(player) || object.status != MinerObject.Status.ACTIVE) return;
        switch (object.type) {
            case ORE -> plugin.mining().interact(player, object);
            case STATION -> plugin.washingStations().open(player, object);
            case SMELTER -> plugin.smelting().open(player, object);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (plugin.registry().at(event.getBlock()) != null) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(b -> plugin.registry().at(b) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(b -> plugin.registry().at(b) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(b -> plugin.registry().at(b) != null)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(b -> plugin.registry().at(b) != null)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (plugin.entities().objectOf(event.getEntity()) != null) event.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastUse.remove(event.getPlayer().getUniqueId());
    }
}
