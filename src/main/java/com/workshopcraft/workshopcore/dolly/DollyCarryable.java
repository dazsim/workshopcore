package com.workshopcraft.workshopcore.dolly;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Optional hook for a block the dolly already allows (it is in {@link Dollies#CARRYABLE}).
 * Register with {@link Dollies#register}, or implement this on the block. Use it for awkward
 * multi-block shapes, a custom empty-before-remove, or to carry both halves of a double chest.
 */
public interface DollyCarryable {
    /**
     * Early veto with no world changes. Return false to refuse pickup (for example a
     * locked or in-use machine). For tidy-up that must happen only if pickup will go
     * ahead, use {@link #beforePickup}.
     */
    default boolean canCarry(Level level, BlockPos pos, BlockState state, Player player) {
        return true;
    }

    /**
     * Unbreakable blocks (destroy speed below 0, such as bedrock) are refused even when
     * they are in {@link Dollies#CARRYABLE}, unless this returns true.
     */
    default boolean allowUnbreakable() {
        return false;
    }

    /**
     * Called after permission checks, just before capture. Return false to abort.
     * Close or refuse an active portal here; do not change the world in {@link #canCarry}.
     */
    default boolean beforePickup(Level level, BlockPos pos, BlockState state, Player player) {
        return true;
    }

    /** The block-entity half, or the lower half of a two-block machine. */
    default BlockPos basePos(Level level, BlockPos pos, BlockState state) {
        return pos;
    }

    /**
     * Extra blocks moved with the base (turbine blades, the other door or hatch half,
     * a cryopod's bed). Core stores each as an offset from {@link #basePos} and places
     * them again only if every space is free. Offsets and facing rotate with the base
     * when the player places it in a new direction.
     */
    default List<BlockPos> companions(Level level, BlockPos pos, BlockState state) {
        return List.of();
    }

    /**
     * Positions cleared on pickup and not carried or re-placed (a quarry's frames and
     * drill head). They are permission-checked, emptied and removed, then left for
     * {@link #afterPlace} to rebuild if needed.
     */
    default List<BlockPos> discard(Level level, BlockPos pos, BlockState state) {
        return List.of();
    }

    /**
     * Every position to permission-check, empty and remove. The default is the base,
     * plus {@link #companions} and {@link #discard}. Override only if you need extra
     * positions in that set that are neither carried nor discarded.
     */
    default List<BlockPos> positions(Level level, BlockPos pos, BlockState state) {
        final List<BlockPos> out = new ArrayList<>();
        out.add(basePos(level, pos, state));
        out.addAll(companions(level, pos, state));
        out.addAll(discard(level, pos, state));
        return out;
    }

    /** A custom payload, or empty to use the default capture of state plus unstripped block-entity data. */
    default Optional<CarriedBlock> capture(Level level, BlockPos pos, BlockState state, Player player) {
        return Optional.empty();
    }

    /** Empty the block entity after a successful capture, so remove and loot cannot spill or duplicate. */
    default void empty(Level level, BlockPos pos, BlockState state, BlockEntity be) {
    }

    /**
     * Place the payload at {@code pos}. Return false to use the default place path.
     * After a custom place, call {@link Level#sendBlockUpdated} so the client syncs.
     * {@link #afterPlace} still runs afterwards.
     */
    default boolean place(Level level, BlockPos pos, BlockState state, Player player, CarriedBlock carried) {
        return false;
    }

    /**
     * Called after a successful place, default or custom, so you can reconnect conduits,
     * re-plan a quarry, or refresh a turbine.
     */
    default void afterPlace(Level level, BlockPos pos, BlockState state, Player player, CarriedBlock carried) {
    }
}
