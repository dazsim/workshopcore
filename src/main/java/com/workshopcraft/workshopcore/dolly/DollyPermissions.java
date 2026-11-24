package com.workshopcraft.workshopcore.dolly;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Adventure mode, spawn protection, and the block-break event (claim mods). */
final class DollyPermissions {
    private DollyPermissions() {
    }

    static boolean mayPickUp(Level level, Player player, BlockPos pos, BlockState state) {
        if (player.isSpectator() || !player.mayBuild()) return false;
        if (!mayInteract(level, player, pos)) return false;
        return fireBreak(level, player, pos, state);
    }

    static boolean mayPlace(Level level, Player player, BlockPos pos, Direction face, ItemStack stack) {
        if (player.isSpectator() || !player.mayBuild()) return false;
        if (!mayInteract(level, player, pos)) return false;
        return player.mayUseItemAt(pos, face, stack);
    }

    private static boolean mayInteract(Level level, Player player, BlockPos pos) {
        //? if >=26.1 {
        return !(level instanceof ServerLevel sl) || player.mayInteract(sl, pos);
        //?} else {
        /*return level.mayInteract(player, pos);*/
        //?}
    }

    private static boolean fireBreak(Level level, Player player, BlockPos pos, BlockState state) {
        //? if fabric {
        /*return net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.invoker()
                .beforeBlockBreak(level, player, pos, state, level.getBlockEntity(pos));*/
        //?} else if forge {
        /*if (!(player instanceof ServerPlayer sp)) return true;
        return net.minecraftforge.common.ForgeHooks.onBlockBreakEvent(level, sp.gameMode.getGameModeForPlayer(), sp, pos) != -1;*/
        //?} else if >=26.1 {
        final GameType type = player instanceof ServerPlayer sp ? sp.gameMode() : GameType.SURVIVAL;
        return !net.neoforged.neoforge.common.CommonHooks.fireBlockBreak(level, type, player, pos, state).isCanceled();
        //?} else {
        /*if (!(player instanceof ServerPlayer sp)) return true;
        return !net.neoforged.neoforge.common.CommonHooks.fireBlockBreak(level, sp.gameMode.getGameModeForPlayer(), sp, pos, state).isCanceled();*/
        //?}
    }
}
