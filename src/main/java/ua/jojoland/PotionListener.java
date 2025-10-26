package ua.jojoland;

import org.bukkit.entity.Item;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public class PotionListener implements Listener {
    private final JavaPlugin plugin;
    public PotionListener(JavaPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent e) {
        ItemStack cursor = e.getCursor();
        ItemStack current = e.getCurrentItem();
        if (e.getInventory().getType() == InventoryType.BREWING && PotionUtils.isBrewingSlot(e.getRawSlot())) {
            if (PotionUtils.isWaterBottle(cursor) && cursor.getAmount() > 1) {
                e.setCancelled(true);
                ItemStack one = cursor.clone(); one.setAmount(1);
                ((BrewerInventory) e.getInventory()).setItem(e.getRawSlot(), one);
                cursor.setAmount(cursor.getAmount() - 1);
                if (cursor.getAmount() <= 0) e.getView().setCursor(null);
                else e.getView().setCursor(cursor);
                ((Player)e.getWhoClicked()).updateInventory();
                return;
            }
        }
        if (PotionUtils.isWaterBottle(cursor) && PotionUtils.canStack(cursor, current)) {
            e.setCancelled(true);
            int total = cursor.getAmount() + current.getAmount();
            if (total <= 64) {
                current.setAmount(total);
                e.getView().setCursor(null);
            } else {
                current.setAmount(64);
                cursor.setAmount(total - 64);
                e.getView().setCursor(cursor);
            }
            return;
        }

        // Handle SHIFT_CLICK
        if (e.getClick() == ClickType.SHIFT_LEFT || e.getClick() == ClickType.SHIFT_RIGHT) {
            if (PotionUtils.isWaterBottle(current)) {
                e.setCancelled(true);
                Inventory destination = e.getRawSlot() < e.getView().getTopInventory().getSize() ? e.getView().getBottomInventory() : e.getView().getTopInventory();

                // Handle shift-clicking into a brewing stand
                if (destination.getType() == InventoryType.BREWING) {
                    BrewerInventory brewerInv = (BrewerInventory) destination;
                    boolean moved = false;
                    for (int i = 0; i <= 2; i++) { // Brewing slots are 0, 1, 2
                        if (brewerInv.getItem(i) == null) {
                            ItemStack oneBottle = current.clone();
                            oneBottle.setAmount(1);
                            brewerInv.setItem(i, oneBottle);
                            current.setAmount(current.getAmount() - 1);
                            if (current.getAmount() <= 0) {
                                e.setCurrentItem(null);
                            }
                            moved = true;
                            break;
                        }
                    }
                    if (moved) {
                        ((Player)e.getWhoClicked()).updateInventory();
                    }
                    return; // Stop here, even if not moved.
                }

                int remaining = PotionUtils.addToInventory(destination, current);
                if (remaining > 0) {
                    current.setAmount(remaining);
                } else {
                    e.setCurrentItem(null);
                }
                ((Player)e.getWhoClicked()).updateInventory();
            }
        }
    }

    // Handles dragging items across the inventory
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent e) {
        ItemStack cursor = e.getOldCursor();
        if (!PotionUtils.isWaterBottle(cursor)) return;

        e.setCancelled(true); // Always cancel and handle manually for safety and consistency.

        int remainingAmount = cursor.getAmount();
        Player player = (Player) e.getWhoClicked();

        java.util.Set<Integer> brewingSlots = new java.util.HashSet<>();
        java.util.Set<Integer> normalSlots = new java.util.HashSet<>();
        for (int slot : e.getRawSlots()) {
            if (e.getView().getInventory(slot) instanceof BrewerInventory && PotionUtils.isBrewingSlot(slot)) {
                brewingSlots.add(slot);
            } else if (e.getView().getInventory(slot) != null) {
                normalSlots.add(slot);
            }
        }

        // Place single bottles into brewing slots if they are empty
        for (int slot : brewingSlots) {
            if (remainingAmount <= 0) break;
            Inventory inv = e.getView().getInventory(slot);
            if (inv.getItem(slot) == null) {
                ItemStack oneBottle = cursor.clone();
                oneBottle.setAmount(1);
                inv.setItem(slot, oneBottle);
                remainingAmount--;
            }
        }

        // Handle normal slots with vanilla-like distribution
        if (!normalSlots.isEmpty() && remainingAmount > 0) {
            // First, top up existing stacks
            for (int slot : normalSlots) {
                if (remainingAmount <= 0) break;
                Inventory inv = e.getView().getInventory(slot);
                ItemStack current = inv.getItem(slot);
                if (PotionUtils.canStack(current, cursor) && current.getAmount() < 64) {
                    int space = 64 - current.getAmount();
                    int toAdd = Math.min(space, remainingAmount);
                    current.setAmount(current.getAmount() + toAdd);
                    remainingAmount -= toAdd;
                }
            }

            // Second, distribute remaining items evenly into empty slots
            java.util.List<Integer> emptySlots = new java.util.ArrayList<>();
            if (remainingAmount > 0) {
                for (int slot : normalSlots) {
                    if (e.getView().getInventory(slot).getItem(slot) == null) {
                        emptySlots.add(slot);
                    }
                }
            }

            if (!emptySlots.isEmpty() && remainingAmount > 0) {
                int perSlot = remainingAmount / emptySlots.size();
                int remainder = remainingAmount % emptySlots.size();

                for (int i = 0; i < emptySlots.size(); i++) {
                    int slot = emptySlots.get(i);
                    int amountToAdd = perSlot + (i < remainder ? 1 : 0);
                    if (amountToAdd > 0) {
                        ItemStack newItem = cursor.clone();
                        newItem.setAmount(amountToAdd);
                        e.getView().getInventory(slot).setItem(slot, newItem);
                    }
                }
                remainingAmount = 0;
            }
        }

        // Update cursor
        if (remainingAmount > 0) {
            cursor.setAmount(remainingAmount);
            e.getView().setCursor(cursor);
        } else {
            e.getView().setCursor(null);
        }

        plugin.getServer().getScheduler().runTaskLater(plugin, player::updateInventory, 1L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(PlayerAttemptPickupItemEvent e) {
        ItemStack stack = e.getItem().getItemStack();
        if (!PotionUtils.isWaterBottle(stack)) return;
        e.setCancelled(true);
        int left = PotionUtils.addToInventory(e.getPlayer().getInventory(), stack.clone());
        if (left <= 0) e.getItem().remove();
        else stack.setAmount(left);
        e.getPlayer().updateInventory();
    }

    @EventHandler(ignoreCancelled = true)
    public void onMerge(ItemMergeEvent e) {
        if (!PotionUtils.canStack(e.getTarget().getItemStack(), e.getEntity().getItemStack())) return;
        e.setCancelled(true);
        ItemStack t = e.getTarget().getItemStack();
        ItemStack s = e.getEntity().getItemStack();
        int space = 64 - t.getAmount();
        int move = Math.min(space, s.getAmount());
        t.setAmount(t.getAmount() + move);
        s.setAmount(s.getAmount() - move);
        e.getTarget().setItemStack(t);
        if (s.getAmount() <= 0) e.getEntity().remove();
        else e.getEntity().setItemStack(s);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(InventoryMoveItemEvent e) {
        // Corrected logic to allow single water bottles to be moved by hoppers into brewing stands.
        // The original implementation blocked all water bottle transfers to brewing stands.
        if (PotionUtils.isWaterBottle(e.getItem()) &&
            e.getDestination().getType() == InventoryType.BREWING &&
            e.getItem().getAmount() > 1) {

            // This is a complex case. A simple cancel is the safest approach to prevent dupes.
            // A more advanced implementation might try to split the stack, but that can be risky.
            // For now, preventing stacked items from moving into the brewing stand via hopper is sufficient.
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBrew(BrewEvent e) {
        for (int i = 0; i < 3; i++) {
            ItemStack it = e.getContents().getItem(i);
            if (it != null && it.getAmount() > 1) e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent e) {
        // The original implementation had a severe performance issue, iterating all world items.
        // This corrected version iterates only over the player's drops, preventing lag.
        // It also properly compacts water bottles into stacks of 64.
        java.util.List<ItemStack> drops = e.getDrops();
        java.util.List<ItemStack> waterBottles = new java.util.ArrayList<>();

        // Separate water bottles from other drops
        drops.removeIf(item -> {
            if (PotionUtils.isWaterBottle(item)) {
                waterBottles.add(item);
                return true;
            }
            return false;
        });

        if (waterBottles.isEmpty()) {
            return; // No water bottles to process
        }

        // Get a template item to create new stacks from
        ItemStack template = waterBottles.get(0).clone();
        template.setAmount(1);

        // Calculate total number of water bottles
        int totalAmount = 0;
        for (ItemStack bottleStack : waterBottles) {
            totalAmount += bottleStack.getAmount();
        }

        // Add back compacted stacks
        while (totalAmount > 0) {
            int stackSize = Math.min(totalAmount, 64);
            ItemStack newStack = template.clone();
            newStack.setAmount(stackSize);
            drops.add(newStack);
            totalAmount -= stackSize;
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) {
        PotionUtils.compactInventory(e.getInventory());
    }

    @EventHandler(ignoreCancelled = true)
    public void onFrame(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof ItemFrame)) return;
        ItemFrame frame = (ItemFrame) e.getRightClicked();
        ItemStack inFrame = frame.getItem();
        ItemStack hand = e.getPlayer().getInventory().getItemInMainHand();
        if (!PotionUtils.canStack(inFrame, hand)) return;
        e.setCancelled(true);
        int total = hand.getAmount() + (inFrame == null ? 0 : inFrame.getAmount());
        if (total <= 64) {
            ItemStack combined = hand.clone(); combined.setAmount(total);
            frame.setItem(combined); e.getPlayer().getInventory().setItemInMainHand(null);
        } else {
            ItemStack combined = hand.clone(); combined.setAmount(64);
            frame.setItem(combined);
            hand.setAmount(total - 64);
            e.getPlayer().getInventory().setItemInMainHand(hand);
        }
    }
}
