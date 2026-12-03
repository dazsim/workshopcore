package com.workshopcraft.workshopcore.material;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Hopper-extractable leftover from smelting inputs that have a crafting remainder (the water-bucket
 * salt recipe). The empty bucket goes in the fuel slot when that slot can hold it (a hopper below
 * can already pull buckets from fuel). Otherwise it sits in a virtual slot 3 that a hopper below
 * also pulls. Not API.
 */
public final class SaltRemainders {
    public static final int SLOT = 3;
    public static final String ITEM_KEY = "WorkshopCoreRemainderItem";
    public static final String COUNT_KEY = "WorkshopCoreRemainderCount";

    private static final Map<AbstractFurnaceBlockEntity, ItemStack> REMAINDERS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<AbstractFurnaceBlockEntity, ItemStack> CAPTURED =
            Collections.synchronizedMap(new WeakHashMap<>());

    private SaltRemainders() {
    }

    public static ItemStack get(AbstractFurnaceBlockEntity furnace) {
        ItemStack stack = REMAINDERS.get(furnace);
        return stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack;
    }

    public static void set(AbstractFurnaceBlockEntity furnace, ItemStack stack) {
        if (stack == null || stack.isEmpty()) REMAINDERS.remove(furnace);
        else REMAINDERS.put(furnace, stack);
        furnace.setChanged();
    }

    /** Remember the input's crafting remainder just before vanilla shrinks the input. */
    public static void captureInput(AbstractFurnaceBlockEntity furnace) {
        ItemStack input = furnace.getItem(0);
        ItemStack remainder = remainderOf(input);
        if (remainder.isEmpty()) CAPTURED.remove(furnace);
        else CAPTURED.put(furnace, remainder);
    }

    /** Place the captured remainder after the smelt, preferring the fuel slot, then slot 3. */
    public static void applyCaptured(AbstractFurnaceBlockEntity furnace) {
        ItemStack remainder = CAPTURED.remove(furnace);
        if (remainder == null || remainder.isEmpty()) return;
        if (tryInsert(furnace, 1, remainder)) return;
        merge(furnace, remainder);
    }

    public static boolean tryInsert(AbstractFurnaceBlockEntity furnace, int slot, ItemStack remainder) {
        ItemStack current = furnace.getItem(slot);
        if (current.isEmpty()) {
            furnace.setItem(slot, remainder.copy());
            return true;
        }
        if (same(current, remainder) && current.getCount() < current.getMaxStackSize()) {
            current.grow(remainder.getCount());
            furnace.setChanged();
            return true;
        }
        return false;
    }

    public static void merge(AbstractFurnaceBlockEntity furnace, ItemStack remainder) {
        ItemStack current = get(furnace);
        if (current.isEmpty()) {
            set(furnace, remainder.copy());
        } else if (same(current, remainder)) {
            current.grow(remainder.getCount());
            furnace.setChanged();
        } else {
            // Different leftover already queued; drop the new one so it is not lost.
            Level level = furnace.getLevel();
            BlockPos pos = furnace.getBlockPos();
            if (level != null && !level.isClientSide()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), remainder.copy());
            }
        }
    }

    public static ItemStack remove(AbstractFurnaceBlockEntity furnace, int amount) {
        ItemStack current = get(furnace);
        if (current.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        ItemStack taken = current.split(amount);
        if (current.isEmpty()) REMAINDERS.remove(furnace);
        furnace.setChanged();
        return taken;
    }

    /** When the player takes smelted items from the result slot, also hand them pending buckets. */
    public static void giveWithResult(AbstractFurnaceBlockEntity furnace, Player player, int resultCount) {
        if (player == null || resultCount <= 0) return;
        ItemStack pending = get(furnace);
        if (pending.isEmpty()) return;
        int n = Math.min(resultCount, pending.getCount());
        ItemStack given = remove(furnace, n);
        if (!given.isEmpty() && !player.getInventory().add(given)) {
            Level level = player.level();
            if (!level.isClientSide()) {
                Containers.dropItemStack(level, player.getX(), player.getY(), player.getZ(), given);
            }
        }
    }

    public static void drop(Level level, double x, double y, double z, @Nullable Object container) {
        if (!(container instanceof AbstractFurnaceBlockEntity furnace)) return;
        ItemStack pending = REMAINDERS.remove(furnace);
        if (pending != null && !pending.isEmpty()) {
            Containers.dropItemStack(level, x, y, z, pending);
        }
    }

    public static ItemStack remainderOf(ItemStack input) {
        if (input == null || input.isEmpty()) return ItemStack.EMPTY;
        //? if >=26.1 {
        net.minecraft.world.item.ItemStackTemplate template = input.getCraftingRemainder();
        return template != null ? template.create() : ItemStack.EMPTY;
        //?} else {
        /*net.minecraft.world.item.Item remaining = input.getItem().getCraftingRemainingItem();
        return remaining == null || remaining == net.minecraft.world.item.Items.AIR
                ? ItemStack.EMPTY
                : new ItemStack(remaining);
        *///?}
    }

    private static boolean same(ItemStack a, ItemStack b) {
        //? if >=1.20.5 {
        return ItemStack.isSameItemSameComponents(a, b);
        //?} else {
        /*return ItemStack.isSameItemSameTags(a, b);
        *///?}
    }
}
