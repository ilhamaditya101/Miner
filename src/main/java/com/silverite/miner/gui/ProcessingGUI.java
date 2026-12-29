package com.silverite.miner.gui;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.config.ConfigManager;
import com.silverite.miner.entity.MinerObject;
import com.silverite.miner.minigame.ActivityType;
import com.silverite.miner.minigame.ProcessingJob;
import com.silverite.miner.reward.ItemSpec;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * GUI input untuk Washing Station dan Smelter. Input dikembalikan ke inventory saat GUI ditutup;
 * konsumsi baru terjadi setelah minigame berhasil.
 */
public abstract class ProcessingGUI implements InventoryHolder {
    protected final SilveriteMiner plugin;
    private final MinerObject object;
    private final ActivityType activity;
    private final Inventory inventory;
    private final List<Integer> inputSlots;
    private final int outputSlot;
    private final int processSlot;
    private final int closeSlot;
    private final int capacity;
    private final boolean exclusive;

    protected ProcessingGUI(SilveriteMiner plugin, MinerObject object, ActivityType activity,
                            String sectionName, String defaultTitle) {
        this.plugin = plugin;
        this.object = object;
        this.activity = activity;
        ConfigurationSection section = plugin.configs().stations().getConfigurationSection(sectionName);
        int size = 9 * Math.max(1, Math.min(6, section == null ? 3 : section.getInt("rows", 3)));
        this.outputSlot = slot(section, "output-slot", 15, size);
        this.processSlot = slot(section, "process-slot", 13, size);
        this.closeSlot = slot(section, "close-slot", size - 5, size);
        List<Integer> slots = new ArrayList<>(section == null ? List.of() : section.getIntegerList("input-slots"));
        slots.removeIf(i -> i < 0 || i >= size || i == outputSlot || i == processSlot || i == closeSlot);
        this.inputSlots = slots.isEmpty() ? List.of(10, 11) : List.copyOf(slots);
        this.capacity = Math.max(1, section == null ? 2 : section.getInt("capacity", 2));
        this.exclusive = section == null || section.getBoolean("exclusive", true);
        String title = section == null ? defaultTitle : section.getString("title", defaultTitle);
        this.inventory = Bukkit.createInventory(this, size, ConfigManager.color(title));
        decorate();
    }

    private static int slot(ConfigurationSection section, String key, int fallback, int size) {
        int value = section == null ? fallback : section.getInt(key, fallback);
        return value >= 0 && value < size ? value : Math.min(fallback, size - 1);
    }

    private void decorate() {
        ConfigManager configs = plugin.configs();
        ItemStack filler = Buttons.create(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < inventory.getSize(); i++) {
            if (!inputSlots.contains(i)) inventory.setItem(i, filler);
        }
        List<ItemSpec> inputs = configs.inputs(activity);
        List<ItemSpec> rewards = configs.rewardsFor(activity);
        inventory.setItem(processSlot, Buttons.create(Material.LIME_CONCRETE, configs.raw("gui.process"),
                configs.raw("gui.need", "items", plugin.rewards().describe(inputs, 1)),
                configs.raw("gui.capacity", "capacity", capacity)));
        inventory.setItem(closeSlot, Buttons.create(Material.BARRIER, configs.raw("gui.close")));
        List<ItemStack> preview = plugin.rewards().build(rewards, 1);
        inventory.setItem(outputSlot, preview == null || preview.isEmpty()
                ? Buttons.create(Material.RED_STAINED_GLASS_PANE, configs.raw("error.reward"))
                : preview.get(0));
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void open(Player player) {
        player.openInventory(inventory);
    }

    public boolean isInput(int slot) {
        return inputSlots.contains(slot);
    }

    public boolean accepts(ItemStack stack) {
        return plugin.rewards().matchesAny(stack, plugin.configs().inputs(activity));
    }

    /** Shift-click dari inventory pemain; mengembalikan sisa yang tidak muat. */
    public ItemStack insert(ItemStack stack) {
        ItemStack rest = stack.clone();
        for (int slot : inputSlots) {
            if (rest.getAmount() <= 0) break;
            ItemStack current = inventory.getItem(slot);
            if (current == null || current.getType().isAir()) {
                inventory.setItem(slot, rest.clone());
                rest.setAmount(0);
            } else if (current.isSimilar(rest)) {
                int move = Math.min(rest.getAmount(), current.getMaxStackSize() - current.getAmount());
                if (move > 0) {
                    current.setAmount(current.getAmount() + move);
                    inventory.setItem(slot, current);
                    rest.setAmount(rest.getAmount() - move);
                }
            }
        }
        return rest.getAmount() <= 0 ? null : rest;
    }

    public List<ItemStack> takeInputs() {
        List<ItemStack> items = new ArrayList<>();
        for (int slot : inputSlots) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && !item.getType().isAir()) {
                items.add(item.clone());
                inventory.setItem(slot, null);
            }
        }
        return items;
    }

    public void returnInputs(Player player) {
        plugin.rewards().give(player, takeInputs());
    }

    public void clickButton(Player player, int slot) {
        if (slot == closeSlot) Bukkit.getScheduler().runTask(plugin, () -> player.closeInventory());
        else if (slot == processSlot) process(player);
    }

    private void process(Player player) {
        ConfigManager configs = plugin.configs();
        if (plugin.minigames().isActive(player) || plugin.registry().get(object.id) == null) return;
        if (exclusive && plugin.minigames().isObjectBusy(object.id)) {
            configs.send(player, "busy");
            return;
        }
        List<ItemSpec> inputs = configs.inputs(activity);
        List<ItemSpec> rewards = configs.rewardsFor(activity);
        if (inputs.isEmpty()) {
            configs.send(player, "error.config");
            return;
        }
        int batches = batches(inputs);
        if (batches < 1) {
            configs.send(player, "need", "items", plugin.rewards().describe(inputs, 1));
            return;
        }
        if (plugin.rewards().build(rewards, batches) == null) {
            configs.send(player, "error.reward");
            return;
        }
        // Inventory tidak boleh ditutup di dalam InventoryClickEvent, jadi satu tick kemudian.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || player.getOpenInventory().getTopInventory().getHolder() != this) return;
            int confirmed = batches(inputs);
            player.closeInventory(); // mengembalikan input ke inventory
            if (confirmed < 1) return;
            UUID id = object.id;
            boolean started = plugin.minigames().begin(player, activity, exclusive ? id : null,
                    new ProcessingJob(plugin, activity, inputs, rewards, confirmed,
                            p -> plugin.registry().get(id) != null && near(p), p -> {}));
            if (!started) configs.send(player, "busy");
        });
    }

    private int batches(List<ItemSpec> inputs) {
        List<ItemStack> content = new ArrayList<>();
        for (int slot : inputSlots) {
            ItemStack item = inventory.getItem(slot);
            if (item != null) content.add(item);
        }
        int batches = capacity / inputs.get(0).amount();
        for (ItemSpec spec : inputs) {
            batches = Math.min(batches, plugin.rewards().count(content, spec) / spec.amount());
        }
        return Math.max(0, batches);
    }

    private boolean near(Player player) {
        Location at = player.getLocation();
        return at.getWorld().getName().equals(object.world)
                && Math.abs(at.getX() - object.originX) < 8 && Math.abs(at.getZ() - object.originZ) < 8
                && Math.abs(at.getY() - object.originY) < 8;
    }
}
