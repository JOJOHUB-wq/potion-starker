package ua.jojoland;

import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionType;

public final class PotionUtils {

    private static final int MAX_STACK = 64;

    private PotionUtils() {}

    public static boolean isWaterBottle(ItemStack item) {
        if (item == null || item.getType() != Material.POTION) return false;
        if (!(item.getItemMeta() instanceof PotionMeta)) return false;
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        PotionData data = meta.getBasePotionData();
        return data.getType() == PotionType.WATER && !meta.hasCustomEffects();
    }

    public static boolean canStack(ItemStack a, ItemStack b) {
        return a != null && b != null && a.getType() == b.getType() && isWaterBottle(a) && isWaterBottle(b);
    }

    public static int addToInventory(Inventory inv, ItemStack item) {
        if (item == null) return 0;
        int amount = item.getAmount();
        ItemStack[] contents = inv.getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack existing = contents[i];
            if (canStack(existing, item) && existing.getAmount() < MAX_STACK) {
                int space = MAX_STACK - existing.getAmount();
                int move = Math.min(space, amount);
                existing.setAmount(existing.getAmount() + move);
                inv.setItem(i, existing);
                amount -= move;
                if (amount <= 0) return 0;
            }
        }
        for (int i = 0; i < contents.length && amount > 0; i++) {
            if (contents[i] == null) {
                ItemStack clone = item.clone();
                clone.setAmount(Math.min(amount, MAX_STACK));
                inv.setItem(i, clone);
                amount -= Math.min(amount, MAX_STACK);
            }
        }
        return amount;
    }

    public static void compactInventory(Inventory inv) {
        ItemStack[] contents = inv.getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack base = contents[i];
            if (!isWaterBottle(base) || base.getAmount() >= MAX_STACK) continue;
            for (int j = i + 1; j < contents.length; j++) {
                ItemStack other = contents[j];
                if (!canStack(base, other)) continue;
                int space = MAX_STACK - base.getAmount();
                int move = Math.min(space, other.getAmount());
                base.setAmount(base.getAmount() + move);
                other.setAmount(other.getAmount() - move);
                if (other.getAmount() <= 0) contents[j] = null;
                if (base.getAmount() >= MAX_STACK) break;
            }
        }
        inv.setStorageContents(contents);
    }

    public static boolean isBrewingSlot(int rawSlot) {
        return rawSlot >= 0 && rawSlot <= 2;
    }
}
