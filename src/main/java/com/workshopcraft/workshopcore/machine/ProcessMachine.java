package com.workshopcraft.workshopcore.machine;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Recipe machine on {@link MachineBlockEntity}. R is whatever the mod matches with: a RecipeHolder of its own
 * RecipeType, a plain recipe record, anything. Core assumes no recipe shape: the mod supplies the match, the time,
 * the results (byproducts allowed) and how inputs are used. The found recipe is cached until an input slot's item or
 * count changes (also when a stack is grown in place);
 * progress resets when the recipe changes. Job time is round(time / tier speed); each step costs the same.
 */
public abstract class ProcessMachine<R> extends MachineBlockEntity {
    private R recipe;
    private boolean dirty = true;
    private boolean known;
    private Item[] seenItem = new Item[0];
    private int[] seenCount = new int[0];

    protected ProcessMachine(BlockEntityType<?> type, BlockPos pos, BlockState state, int size, int energyCapacity, int maxEnergyIn) {
        super(type, pos, state, size, energyCapacity, maxEnergyIn);
    }

    protected ProcessMachine(BlockEntityType<?> type, BlockPos pos, BlockState state, int size, int energyCapacity, int maxEnergyIn, int maxEnergyOut) {
        super(type, pos, state, size, energyCapacity, maxEnergyIn, maxEnergyOut);
    }

    /** The recipe the inputs make right now, or null. */
    protected abstract R findRecipe(ServerLevel level);

    /** Base job time in ticks at tier speed 1. */
    protected abstract int recipeTime(R recipe);

    /** Stacks that must fit in the outputs before the job can finish (no random extras). */
    protected abstract List<ItemStack> outputs(R recipe);

    /** Takes the inputs for one job. */
    protected abstract void consume(R recipe);

    /** What one job makes. Defaults to {@link #outputs}; add random byproducts here. What does not fit drops in the world. */
    protected List<ItemStack> results(R recipe, ServerLevel level) {
        final List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : outputs(recipe)) out.add(s.copy());
        return out;
    }

    /** True if the cached recipe still matches. Default searches again; override with a cheap check. */
    protected boolean matches(R recipe, ServerLevel level) {
        final R now = findRecipe(level);
        return now != null && now.equals(recipe);
    }

    /**
     * Output slot for result index i of {@link #results} (and {@link #outputs}), or -1 for the first output slot that
     * fits. Override to keep a byproduct out of the main result slot, e.g. {@code i == 0 ? 3 : 4}.
     */
    protected int resultSlot(R recipe, int index) {
        return -1;
    }

    private boolean resultsFit(R r) {
        final List<ItemStack> out = outputs(r);
        for (int i = 0; i < out.size(); i++) if (resultSlot(r, i) >= 0) return outputsFit(out, k -> resultSlot(r, k));
        return outputsFit(out);
    }

    /** FE per step for this recipe. */
    protected int stepCost(R recipe) {
        return energyPerStep();
    }

    /** The cached recipe, refreshed after an input change. */
    public R recipe(ServerLevel level) {
        if (inputsMoved()) dirty = true;
        if (dirty) {
            dirty = false;
            final R found = findRecipe(level);
            if (known && (found == null || !found.equals(recipe))) {
                if (progress != 0) {
                    progress = 0;
                    setChanged();
                }
            }
            recipe = found;
            known = true;
        }
        return recipe;
    }

    private boolean inputsMoved() {
        final int n = getContainerSize();
        if (seenCount.length != n) {
            seenItem = new Item[n];
            seenCount = new int[n];
        }
        boolean moved = false;
        for (int i = 0; i < n; i++) {
            if (!isInput(i)) continue;
            final ItemStack s = getItem(i);
            final Item item = s.isEmpty() ? null : s.getItem();
            final int count = s.isEmpty() ? 0 : s.getCount();
            if (item != seenItem[i] || count != seenCount[i]) {
                seenItem[i] = item;
                seenCount[i] = count;
                moved = true;
            }
        }
        return moved;
    }

    /** Forces a new search next step. */
    public void invalidateRecipe() {
        dirty = true;
    }

    @Override
    protected void onInputChanged(int slot) {
        dirty = true;
    }

    @Override
    protected boolean work(ServerLevel level) {
        final R r = recipe(level);
        if (r == null || !resultsFit(r)) {
            if (r == null && progress != 0) {
                progress = 0;
                setChanged();
            }
            return false;
        }
        total = Math.max(1, (int) Math.round(recipeTime(r) / Math.max(0.01, tier().speed())));
        if (!tryStep(stepCost(r))) return false;
        if (++progress >= total) {
            progress = 0;
            if (!matches(r, level)) {
                dirty = true;
                setChanged();
                return true;
            }
            consume(r);
            final List<ItemStack> made = results(r, level);
            for (int i = 0; i < made.size(); i++) {
                final int slot = resultSlot(r, i);
                final ItemStack left = slot < 0 ? insertOutput(made.get(i), false) : insertOutput(made.get(i), slot, false);
                if (!left.isEmpty()) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, left);
            }
            dirty = true;
        }
        setChanged();
        return true;
    }
}
