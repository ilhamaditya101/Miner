package com.silverite.miner.minigame;

import com.silverite.miner.SilveriteMiner;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/** Hanya menangkap input ketika pemain sedang dalam sesi; di luar itu tidak mengganggu. */
public final class MinigameListener implements Listener {
    private final SilveriteMiner plugin;

    public MinigameListener(SilveriteMiner plugin) {
        this.plugin = plugin;
    }

    private boolean active(Player player) {
        return plugin.minigames().isActive(player);
    }

    @EventHandler
    public void onSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() == PlayerAnimationType.ARM_SWING) {
            plugin.minigames().input(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Action action = event.getAction();
        if (action == Action.PHYSICAL || !active(player)) return;
        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) plugin.minigames().input(player);
        else plugin.minigames().ignoreSwing(player);
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (active(event.getPlayer())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockDamage(BlockDamageEvent event) {
        if (active(event.getPlayer())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && active(player)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onHurt(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && active(player)
                && plugin.configs().config().getBoolean("minigame.cancel-on-damage", true)) {
            plugin.minigames().cancel(player, FailReason.DAMAGED);
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (!active(event.getPlayer())) return;
        plugin.minigames().ignoreSwing(event.getPlayer());
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (active(event.getPlayer())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player && active(player)) {
            plugin.minigames().cancel(player, FailReason.CANCELLED);
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (!active(player)) return;
        boolean far = event.getTo() == null || !event.getFrom().getWorld().equals(event.getTo().getWorld())
                || event.getFrom().distanceSquared(event.getTo()) > 4;
        if (far) plugin.minigames().cancel(player, FailReason.MOVED);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        plugin.minigames().cancel(event.getEntity(), FailReason.DEATH);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        plugin.minigames().cancel(event.getPlayer(), FailReason.DISCONNECT);
        plugin.minigames().forget(event.getPlayer().getUniqueId());
    }
}
