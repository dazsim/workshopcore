package com.workshopcraft.workshopcore.dolly;

import com.workshopcraft.workshopcore.compat.Players;
import com.workshopcraft.workshopcore.machine.MachineBlock;
import com.workshopcraft.workshopcore.machine.MachineBlockEntity;
import com.workshopcraft.workshopcore.machine.MachineTank;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.gameevent.GameEvent;

final class DollyCapture {
    private static final int SILENT = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private DollyCapture() {
    }

    static boolean pickUp(UseOnContext ctx) {
        final Level level = ctx.getLevel();
        final Player player = ctx.getPlayer();
        final ItemStack stack = ctx.getItemInHand();
        if (player == null || !Dollies.carried(stack).isEmpty()) return false;
        final BlockPos clicked = ctx.getClickedPos();
        final BlockState clickedState = level.getBlockState(clicked);
        if (!clickedState.is(Dollies.CARRYABLE)) return false;
        final Optional<DollyCarryable> hook = Dollies.hook(clickedState);
        if (hook.isPresent() && !hook.get().canCarry(level, clicked, clickedState, player)) return false;
        if (isDoubleChest(clickedState) && hook.isEmpty()) {
            Players.overlay(player, Component.translatable("message.workshopcore.dolly.double_chest"));
            return false;
        }
        final BlockPos base = hook.map(h -> h.basePos(level, clicked, clickedState)).orElse(basePos(clickedState, clicked));
        final BlockState baseState = level.getBlockState(base);
        if (!baseState.is(clickedState.getBlock())) return false;
        final List<BlockPos> positions = hook.map(h -> h.positions(level, clicked, clickedState)).orElse(positions(baseState, base));
        for (BlockPos pos : positions) {
            final BlockState state = level.getBlockState(pos);
            if (!DollyPermissions.mayPickUp(level, player, pos, state)) return false;
        }
        final BlockEntity be = level.getBlockEntity(base);
        if (!canOpen(be, player)) {
            Players.overlay(player, Component.translatable("message.workshopcore.dolly.locked"));
            return false;
        }
        if (level.isClientSide()) return true;
        final CompoundTag data;
        if (baseState.getBlock() instanceof EnderChestBlock) {
            data = new CompoundTag();
        } else if (hook.isPresent()) {
            final Optional<CarriedBlock> custom = hook.get().capture(level, clicked, baseState, player);
            if (custom.isPresent()) {
                Dollies.setCarried(stack, custom.get());
                empty(level, hook, positions);
                remove(level, positions);
                return true;
            }
            data = saveData(be, level);
        } else {
            data = saveData(be, level);
        }
        Dollies.setCarried(stack, CarriedBlock.of(baseState, data));
        empty(level, hook, positions);
        remove(level, positions);
        return true;
    }

    static boolean place(UseOnContext ctx) {
        final Player player = ctx.getPlayer();
        final ItemStack stack = ctx.getItemInHand();
        final Optional<CarriedBlock> held = Dollies.carried(stack);
        if (player == null || held.isEmpty()) return false;
        final CarriedBlock carried = held.get();
        final BlockPlaceContext place = new BlockPlaceContext(ctx);
        if (!place.canPlace()) return false;
        final BlockPos pos = place.getClickedPos();
        final Level level = ctx.getLevel();
        BlockState placed = carried.block().getStateForPlacement(place);
        if (placed == null) return false;
        placed = applySaved(carried.blockState(), placed);
        placed = singleChest(placed);
        if (placed.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            placed = placed.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER);
        }
        final List<BlockPos> positions = positions(placed, pos);
        if (needsUpper(placed) && !MachineBlock.roomAbove(level, pos)) return false;
        for (BlockPos p : positions) {
            final BlockPlaceContext at = p.equals(pos) ? place : new BlockPlaceContext(ctx);
            if (!DollyPermissions.mayPlace(level, player, p, ctx.getClickedFace(), stack)) return false;
            if (!p.equals(pos) && !level.getBlockState(p).canBeReplaced()) return false;
        }
        if (!placed.canSurvive(level, pos)) return false;
        if (level.isClientSide()) return true;
        final Optional<DollyCarryable> hook = Dollies.hook(placed);
        if (hook.isPresent() && hook.get().place(level, pos, placed, player, carried)) {
            Dollies.setCarried(stack, null);
            return true;
        }
        level.setBlock(pos, placed, SILENT);
        if (needsUpper(placed)) {
            level.setBlock(pos.above(), placed.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), SILENT);
        }
        placed.getBlock().setPlacedBy(level, pos, placed, player, stack);
        loadData(level, pos, carried.data());
        final BlockState now = level.getBlockState(pos);
        final BlockEntity be = level.getBlockEntity(pos);
        if (be != null) be.setChanged();
        level.sendBlockUpdated(pos, now, now, Block.UPDATE_ALL);
        if (needsUpper(placed)) {
            final BlockPos up = pos.above();
            level.sendBlockUpdated(up, level.getBlockState(up), level.getBlockState(up), Block.UPDATE_ALL);
        }
        level.gameEvent(player, GameEvent.BLOCK_PLACE, pos);
        Dollies.setCarried(stack, null);
        return true;
    }

    static boolean isDoubleChest(BlockState state) {
        return state.hasProperty(BlockStateProperties.CHEST_TYPE)
                && state.getValue(BlockStateProperties.CHEST_TYPE) != ChestType.SINGLE;
    }

    static BlockPos basePos(BlockState state, BlockPos pos) {
        if (state.getBlock() instanceof MachineBlock machine) return machine.base(state, pos);
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            return pos.below();
        }
        return pos;
    }

    static List<BlockPos> positions(BlockState state, BlockPos base) {
        final List<BlockPos> out = new ArrayList<>(2);
        out.add(base);
        if (needsUpper(state)) out.add(base.above());
        return out;
    }

    static boolean needsUpper(BlockState state) {
        if (state.getBlock() instanceof MachineBlock machine) return machine.height() > 1;
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF);
    }

    static boolean canOpen(BlockEntity be, Player player) {
        if (be instanceof MachineBlockEntity machine) return machine.canOpen(player);
        if (be instanceof BaseContainerBlockEntity container) return container.canOpen(player);
        return true;
    }

    static CompoundTag saveData(BlockEntity be, Level level) {
        if (be == null) return new CompoundTag();
        final HolderLookup.Provider registries = level.registryAccess();
        //? if >=1.21 {
        return be.saveCustomOnly(registries);
        //?} else {
        /*return be.saveWithoutMetadata();*/
        //?}
    }

    static void loadData(Level level, BlockPos pos, CompoundTag data) {
        final BlockEntity be = level.getBlockEntity(pos);
        if (be == null || data == null || data.isEmpty()) return;
        final HolderLookup.Provider registries = level.registryAccess();
        //? if >=26.1 {
        try (var reporter = new net.minecraft.util.ProblemReporter.ScopedCollector(be.problemPath(), org.slf4j.LoggerFactory.getLogger(Dollies.class))) {
            var input = net.minecraft.world.level.storage.TagValueInput.create(reporter, registries, data);
            if (data.contains("components")) be.loadWithComponents(input);
            else be.loadCustomOnly(input);
        }
        //?} else if >=1.21 {
        /*if (data.contains("components")) be.loadWithComponents(data, registries);
        else be.loadCustomOnly(data, registries);*/
        //?} else {
        /*be.load(data);*/
        //?}
    }

    static void empty(Level level, Optional<DollyCarryable> hook, List<BlockPos> positions) {
        for (BlockPos pos : positions) {
            final BlockState state = level.getBlockState(pos);
            final BlockEntity be = level.getBlockEntity(pos);
            if (be == null) continue;
            hook.ifPresent(h -> h.empty(level, pos, state, be));
            if (be instanceof MachineBlockEntity machine) {
                machine.clearContent();
                for (MachineTank tank : machine.tanks()) tank.set(net.minecraft.world.level.material.Fluids.EMPTY, 0);
            } else if (be instanceof Container container) {
                container.clearContent();
            }
            //? if >=1.20.5 {
            be.setComponents(net.minecraft.core.component.DataComponentMap.EMPTY);
            //?}
        }
    }

    static void remove(Level level, List<BlockPos> positions) {
        for (int i = positions.size() - 1; i >= 0; i--) {
            level.setBlock(positions.get(i), Blocks.AIR.defaultBlockState(), SILENT);
        }
        for (BlockPos pos : positions) {
            //? if >=26.1 {
            level.updateNeighborsAt(pos, Blocks.AIR, null);
            //?} else {
            /*level.updateNeighborsAt(pos, Blocks.AIR);*/
            //?}
        }
    }

    static BlockState applySaved(BlockState saved, BlockState placed) {
        BlockState out = placed;
        for (Property<?> property : saved.getProperties()) {
            if (!out.hasProperty(property)) continue;
            if (isFacing(property) || property == BlockStateProperties.WATERLOGGED
                    || property == BlockStateProperties.DOUBLE_BLOCK_HALF
                    || property == BlockStateProperties.CHEST_TYPE) continue;
            out = copy(out, saved, property);
        }
        return out;
    }

    static BlockState singleChest(BlockState state) {
        if (state.hasProperty(BlockStateProperties.CHEST_TYPE)) {
            return state.setValue(BlockStateProperties.CHEST_TYPE, ChestType.SINGLE);
        }
        return state;
    }

    private static boolean isFacing(Property<?> property) {
        return property == BlockStateProperties.HORIZONTAL_FACING
                || property == BlockStateProperties.FACING
                || property.getName().equals("facing");
    }

    @SuppressWarnings("unchecked")
    private static <T extends Comparable<T>> BlockState copy(BlockState to, BlockState from, Property<?> property) {
        Property<T> p = (Property<T>) property;
        return to.setValue(p, from.getValue(p));
    }
}
