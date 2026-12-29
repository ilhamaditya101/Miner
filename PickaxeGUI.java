package com.silverite.miner.pickaxe;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.config.ConfigManager;
import com.silverite.miner.gui.Buttons;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * Editor daftar pickaxe. Semua klik dibatalkan dan GUI hanya menampilkan salinan,
 * jadi item asli tidak pernah berpindah (tidak bisa hilang atau terduplikasi).
 */
public final class PickaxeGUI implements InventoryHolder {
    private static final int SIZE = 54;
    private static final int ENTRIES = 45;
    private static final int INFO = 45;
    private static final int SAVE = 49;
    private static final int CLOSE = 53;

    private final SilveriteMiner plugin;
    private final Inventory inventory;
    private final List<PickaxeManager.Entry> draft;

    public PickaxeGUI(SilveriteMiner plugin) {
        this.plugin = plugin;
        this.draft = new ArrayList<>(plugin.pickaxes().entries());
        String title = plugin.configs().stations().getString("pickaxe.title", "&8Allowed Pickaxe");
        this.inventory = Bukkit.createInventory(this, SIZE, ConfigManager.color(title));
        render();
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void open(Player player) {
        player.openInventory(inventory);
    }

    public void click(Player player, InventoryClickEvent event) {
        event.setCancelled(true);
        if (event.getClick() == ClickType.DOUBLE_CLICK) return;
        int raw = event.getRawSlot();
        if (raw == SAVE) {
            save(player);
            Bukkit.getScheduler().runTask(plugin, () -> player.closeInventory());
        } else if (raw == CLOSE) {
            Bukkit.getScheduler().runTask(plugin, () -> player.closeInventory());
        } else if (raw >= 0 && raw < ENTRIES) {
            ItemStack cursor = event.getCursor();
            if (cursor != null && !cursor.getType().isAir()) {
                add(player, cursor);
            } else if (raw < draft.size()) {
                draft.remove(raw);
                render();
            }
        } else if (raw >= SIZE) {
            add(player, event.getCurrentItem());
        }
    }

    private void add(Player player, ItemStack stack) {
        if (stack == null || stack.getType().isAir()) return;
        PickaxeManager.Entry entry = plugin.pickaxes().identify(stack);
        if (entry == null) {
            plugin.configs().send(player, "pickaxe.invalid");
        } else if (draft.stream().anyMatch(entry::sameAs)) {
            plugin.configs().send(player, "pickaxe.duplicate");
        } else if (draft.size() < ENTRIES) {
            draft.add(entry);
            render();
        }
    }

    private void save(Player player) {
        try {
            plugin.pickaxes().save(draft);
            plugin.configs().send(player, "pickaxe.saved", "count", draft.size());
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Gagal menyimpan pickaxe", e);
            plugin.configs().send(player, "error.database");
        }
    }

    private void render() {
        inventory.clear();
        for (int i = 0; i < draft.size() && i < ENTRIES; i++) {
            inventory.setItem(i, plugin.pickaxes().icon(draft.get(i)));
        }
        ConfigManager configs = plugin.configs();
        inventory.setItem(INFO, Buttons.create(Material.BOOK, configs.raw("pickaxe.info-title"),
                configs.raw("pickaxe.info-add"), configs.raw("pickaxe.info-remove")));
        inventory.setItem(SAVE, Buttons.create(Material.LIME_CONCRETE, configs.raw("pickaxe.save")));
        inventory.setItem(CLOSE, Buttons.create(Material.BARRIER, configs.raw("gui.close")));
    }
}
