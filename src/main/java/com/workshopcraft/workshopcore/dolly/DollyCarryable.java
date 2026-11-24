package com.workshopcraft.workshopcore.dolly;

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
    /** Return false to refuse pickup. */
    default boolean canCarry(Level level, BlockPos pos, BlockState state, Player player) {
        return true;
    }

    /** The block-entity half, or the lower half of a two-block machine. */
    default BlockPos basePos(Level level, BlockPos pos, BlockState state) {
        return pos;
    }

    /** Every position to check, empty and remove. Defaults to the base only. */
    default List<BlockPos> positions(Level level, BlockPos pos, BlockState state) {
        return List.of(basePos(level, pos, state));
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
     */
    default boolean place(Level level, BlockPos pos, BlockState state, Player player, CarriedBlock carried) {
        return false;
    }
}
