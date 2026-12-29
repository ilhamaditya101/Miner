package com.silverite.miner.reward;

import com.silverite.miner.SilveriteMiner;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Pencocokan bahan, konsumsi, dan pemberian reward. */
public final class RewardManager {
    // 36 slot utama + offhand (40).
    private static final int[] SLOTS = IntStream.concat(IntStream.range(0, 36), IntStream.of(40)).toArray();

    private final SilveriteMiner plugin;
    private final MMOItemsIntegration mmo;

    public RewardManager(SilveriteMiner plugin, MMOItemsIntegration mmo) {
        this.plugin = plugin;
        this.mmo = mmo;
    }

    public boolean matches(ItemStack stack, ItemSpec spec) {
        if (stack == null || stack.getType().isAir()) return false;
        if (spec.mmo()) {
            return spec.mmoType().equalsIgnoreCase(mmo.typeOf(stack)) && spec.mmoId().equalsIgnoreCase(mmo.idOf(stack));
        }
        if (stack.getType() != spec.material() || mmo.typeOf(stack) != null) return false;
        ItemMeta meta = stack.getItemMeta();
        return meta == null || !meta.hasCustomModelData();
    }

    public boolean matchesAny(ItemStack stack, List<ItemSpec> specs) {
        return specs.stream().anyMatch(spec -> matches(stack, spec));
    }

    public int count(List<ItemStack> stacks, ItemSpec spec) {
        return stacks.stream().filter(s -> matches(s, spec)).mapToInt(ItemStack::getAmount).sum();
    }

    public boolean carriesAny(Player player, List<ItemSpec> specs) {
        PlayerInventory inventory = player.getInventory();
        for (int slot : SLOTS) {
            if (matchesAny(inventory.getItem(slot), specs)) return true;
        }
        return false;
    }

    public boolean hasAll(Player player, List<ItemSpec> specs, int batches) {
        PlayerInventory inventory = player.getInventory();
        for (ItemSpec spec : specs) {
            int total = 0;
            for (int slot : SLOTS) {
                ItemStack stack = inventory.getItem(slot);
                if (matches(stack, spec)) total += stack.getAmount();
            }
            if (total < spec.amount() * batches) return false;
        }
        return true;
    }

    /** Panggil hanya setelah hasAll() bernilai true pada tick yang sama. */
    public void consume(Player player, List<ItemSpec> specs, int batches) {
        PlayerInventory inventory = player.getInventory();
        for (ItemSpec spec : specs) {
            int left = spec.amount() * batches;
            for (int slot : SLOTS) {
                if (left <= 0) break;
                ItemStack stack = inventory.getItem(slot);
                if (!matches(stack, spec)) continue;
                int take = Math.min(left, stack.getAmount());
                if (take >= stack.getAmount()) {
                    inventory.setItem(slot, null);
                } else {
                    stack.setAmount(stack.getAmount() - take);
                    inventory.setItem(slot, stack);
                }
                left -= take;
            }
        }
    }

    /** Membuat seluruh item reward, atau null jika ada yang tidak ditemukan (bahan jangan dikonsumsi). */
    public List<ItemStack> build(List<ItemSpec> specs, int batches) {
        if (specs.isEmpty()) {
            plugin.getLogger().severe("Reward kosong di rewards.yml.");
            return null;
        }
        List<ItemStack> out = new ArrayList<>();
        for (ItemSpec spec : specs) {
            ItemStack base = spec.mmo() ? mmo.create(spec.mmoType(), spec.mmoId()) : new ItemStack(spec.material());
            if (base == null || base.getType().isAir()) {
                plugin.getLogger().severe("Item MMOItems tidak ditemukan: " + spec.describe());
                return null;
            }
            int total = spec.amount() * batches;
            while (total > 0) {
                ItemStack stack = base.clone();
                stack.setAmount(Math.min(total, Math.max(1, base.getMaxStackSize())));
                total -= stack.getAmount();
                out.add(stack);
            }
        }
        return out;
    }

    public void give(Player player, List<ItemStack> items) {
        for (ItemStack item : items) {
            for (ItemStack rest : player.getInventory().addItem(item.clone()).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), rest);
            }
        }
    }

    public String describe(List<ItemSpec> specs, int batches) {
        return specs.stream().map(s -> (s.amount() * batches) + "x " + s.describe()).collect(Collectors.joining(", "));
    }
}
