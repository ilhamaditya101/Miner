package com.silverite.miner.gui;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.pickaxe.PickaxeGUI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Proteksi item semua GUI plugin. */
public final class GuiListener implements Listener {
    private final SilveriteMiner plugin;

    public GuiListener(SilveriteMiner plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (holder instanceof PickaxeGUI pickaxe) {
            pickaxe.click(player, event);
            return;
        }
        if (!(holder instanceof ProcessingGUI gui)) return;
        ClickType click = event.getClick();
        if (click == ClickType.DOUBLE_CLICK) { // bisa menyedot item tombol ke cursor
            event.setCancelled(true);
            return;
        }
        int raw = event.getRawSlot();
        if (raw >= 0 && raw < event.getView().getTopInventory().getSize()) {
            if (!gui.isInput(raw)) {
                event.setCancelled(true);
                gui.clickButton(player, raw);
                return;
            }
            ItemStack incoming = switch (click) {
                case NUMBER_KEY -> player.getInventory().getItem(event.getHotbarButton());
                case SWAP_OFFHAND -> player.getInventory().getItemInOffHand();
                default -> event.getCursor();
            };
            if (incoming != null && !incoming.getType().isAir() && !gui.accepts(incoming)) {
                event.setCancelled(true);
                plugin.configs().send(player, "gui.invalid-item");
            }
            return;
        }
        if (event.isShiftClick() && event.getClickedInventory() != null) {
            event.setCancelled(true);
            ItemStack current = event.getCurrentItem();
            if (current == null || current.getType().isAir()) return;
            if (!gui.accepts(current)) {
                plugin.configs().send(player, "gui.invalid-item");
                return;
            }
            event.getClickedInventory().setItem(event.getSlot(), gui.insert(current));
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        int size = event.getView().getTopInventory().getSize();
        boolean touchesTop = event.getRawSlots().stream().anyMatch(s -> s < size);
        if (holder instanceof PickaxeGUI) {
            if (touchesTop) event.setCancelled(true);
            return;
        }
        if (!(holder instanceof ProcessingGUI gui) || !touchesTop) return;
        boolean onlyInputs = event.getRawSlots().stream().allMatch(s -> s >= size || gui.isInput(s));
        if (!onlyInputs || !gui.accepts(event.getOldCursor())) event.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof ProcessingGUI gui && event.getPlayer() instanceof Player player) {
            gui.returnInputs(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (event.getPlayer().getOpenInventory().getTopInventory().getHolder() instanceof ProcessingGUI gui) {
            gui.returnInputs(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (player.getOpenInventory().getTopInventory().getHolder() instanceof ProcessingGUI gui) {
            List<ItemStack> items = gui.takeInputs();
            if (event.getKeepInventory()) plugin.rewards().give(player, items);
            else event.getDrops().addAll(items);
        }
    }

    /** Dipakai saat reload/disable. */
    public void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            InventoryHolder holder = player.getOpenInventory().getTopInventory().getHolder();
            if (holder instanceof ProcessingGUI gui) {
                gui.returnInputs(player);
                player.closeInventory();
            } else if (holder instanceof PickaxeGUI) {
                player.closeInventory();
            }
        }
    }
}
