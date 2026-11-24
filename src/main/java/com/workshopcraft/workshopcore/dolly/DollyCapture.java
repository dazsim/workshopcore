package com.workshopcraft.workshopcore.dolly;

import com.workshopcraft.workshopcore.compat.Players;
import com.workshopcraft.workshopcore.machine.FluidAccess;
import com.workshopcraft.workshopcore.machine.FluidTanks;
import com.workshopcraft.workshopcore.machine.MachineBlock;
import com.workshopcraft.workshopcore.machine.MachineBlockEntity;
import com.workshopcraft.workshopcore.machine.MachineTank;
import com.workshopcraft.workshopcore.machine.Transfer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.gameevent.GameEvent;

final class DollyCapture {
    private static final int SILENT = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
            //? if >=26.1 {
            | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS
            //?}
            ;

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
        final boolean allowUnbreakable = hook.map(DollyCarryable::allowUnbreakable).orElse(false);
        if (!allowUnbreakable && unbreakable(clickedState, level, clicked)) return false;
        if (isDoubleChest(clickedState) && hook.isEmpty()) {
            Players.overlay(player, Component.translatable("message.workshopcore.dolly.double_chest"));
            return false;
        }
        final BlockPos base = hook.map(h -> h.basePos(level, clicked, clickedState)).orElse(basePos(clickedState, clicked));
        final BlockState baseState = level.getBlockState(base);
        if (!baseState.is(clickedState.getBlock())) return false;
        final List<BlockPos> companions = companionsOf(hook, level, clicked, clickedState, base, baseState);
        final List<BlockPos> discard = hook.map(h -> h.discard(level, clicked, clickedState)).orElse(List.of());
        final Set<BlockPos> pickup = new LinkedHashSet<>();
        pickup.add(base);
        pickup.addAll(companions);
        pickup.addAll(discard);
        hook.ifPresent(h -> pickup.addAll(h.positions(level, clicked, clickedState)));
        for (BlockPos pos : pickup) {
            final BlockState state = level.getBlockState(pos);
            if (!DollyPermissions.mayPickUp(level, player, pos, state)) return false;
            if (!allowUnbreakable && unbreakable(state, level, pos)) return false;
        }
        final BlockEntity be = level.getBlockEntity(base);
        if (!canOpen(be, player)) {
            Players.overlay(player, Component.translatable("message.workshopcore.dolly.locked"));
            return false;
        }
        if (level.isClientSide()) return true;
        if (hook.isPresent() && !hook.get().beforePickup(level, clicked, clickedState, player)) return false;
        List<CarriedPart> parts = captureParts(level, base, companions);
        CompoundTag data;
        if (baseState.getBlock() instanceof EnderChestBlock) {
            data = new CompoundTag();
        } else if (hook.isPresent()) {
            final Optional<CarriedBlock> custom = hook.get().capture(level, clicked, baseState, player);
            if (custom.isPresent()) {
                CarriedBlock payload = custom.get();
                if (payload.parts().isEmpty() && !parts.isEmpty()) {
                    payload = CarriedBlock.of(payload.blockState(), payload.data(), parts);
                }
                Dollies.setCarried(stack, payload);
                empty(level, hook, pickup);
                remove(level, pickup);
                return true;
            }
            data = saveData(be, level);
        } else {
            data = saveData(be, level);
        }
        Dollies.setCarried(stack, CarriedBlock.of(baseState, data, parts));
        empty(level, hook, pickup);
        remove(level, pickup);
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
        final Rotation rotation = rotationBetween(facing(carried.blockState()), facing(placed));
        final List<BlockPos> partAt = new ArrayList<>();
        for (CarriedPart part : carried.parts()) {
            partAt.add(pos.offset(rotate(part.offset(), rotation)));
        }
        final List<BlockPos> positions = new ArrayList<>();
        positions.add(pos);
        positions.addAll(partAt);
        for (BlockPos p : positions) {
            if (!DollyPermissions.mayPlace(level, player, p, ctx.getClickedFace(), stack)) return false;
            if (!p.equals(pos) && !level.getBlockState(p).canBeReplaced()) return false;
        }
        if (!placed.canSurvive(level, pos)) return false;
        if (level.isClientSide()) return true;
        final Optional<DollyCarryable> hook = Dollies.hook(placed);
        if (hook.isPresent() && hook.get().place(level, pos, placed, player, carried)) {
            hook.get().afterPlace(level, pos, placed, player, carried);
            Dollies.setCarried(stack, null);
            return true;
        }
        level.setBlock(pos, placed, SILENT);
        for (int i = 0; i < carried.parts().size(); i++) {
            final CarriedPart part = carried.parts().get(i);
            BlockState partState = rotateFacing(part.blockState(), rotation);
            partState = singleChest(partState);
            level.setBlock(partAt.get(i), partState, SILENT);
        }
        placed.getBlock().setPlacedBy(level, pos, placed, player, stack);
        loadData(level, pos, carried.data());
        for (int i = 0; i < carried.parts().size(); i++) {
            loadData(level, partAt.get(i), carried.parts().get(i).data());
            final BlockState now = level.getBlockState(partAt.get(i));
            final BlockEntity partBe = level.getBlockEntity(partAt.get(i));
            if (partBe != null) partBe.setChanged();
            level.sendBlockUpdated(partAt.get(i), now, now, Block.UPDATE_ALL);
        }
        final BlockState now = level.getBlockState(pos);
        final BlockEntity be = level.getBlockEntity(pos);
        if (be != null) be.setChanged();
        level.sendBlockUpdated(pos, now, now, Block.UPDATE_ALL);
        level.gameEvent(player, GameEvent.BLOCK_PLACE, pos);
        hook.ifPresent(h -> h.afterPlace(level, pos, now, player, carried));
        Dollies.setCarried(stack, null);
        return true;
    }

    static List<BlockPos> companionsOf(Optional<DollyCarryable> hook, Level level, BlockPos clicked, BlockState clickedState,
                                       BlockPos base, BlockState baseState) {
        final List<BlockPos> out = new ArrayList<>();
        if (hook.isPresent()) out.addAll(hook.get().companions(level, clicked, clickedState));
        if (needsUpper(baseState) && !out.contains(base.above())) out.add(base.above());
        return out;
    }

    static List<CarriedPart> captureParts(Level level, BlockPos base, List<BlockPos> companions) {
        final List<CarriedPart> parts = new ArrayList<>();
        for (BlockPos pos : companions) {
            final BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            final CompoundTag data = state.getBlock() instanceof EnderChestBlock
                    ? new CompoundTag()
                    : saveData(level.getBlockEntity(pos), level);
            parts.add(CarriedPart.of(pos.subtract(base), state, data));
        }
        return parts;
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

    static void empty(Level level, Optional<DollyCarryable> hook, Iterable<BlockPos> positions) {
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
            final FluidAccess tanks = FluidTanks.find(be, null);
            if (tanks != null) {
                while (tanks.drain(null, Integer.MAX_VALUE, false) > 0) {
                }
            }
            Transfer.fluidDrain.drain(level, pos);
            //? if >=1.20.5 {
            be.setComponents(net.minecraft.core.component.DataComponentMap.EMPTY);
            //?}
        }
    }

    static boolean unbreakable(BlockState state, Level level, BlockPos pos) {
        return state.getDestroySpeed(level, pos) < 0.0F;
    }

    static void remove(Level level, Iterable<BlockPos> positions) {
        final List<BlockPos> list = new ArrayList<>();
        positions.forEach(list::add);
        for (int i = list.size() - 1; i >= 0; i--) {
            final BlockPos pos = list.get(i);
            //? if <26.1 {
            /*level.removeBlockEntity(pos);*/
            //?}
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), SILENT);
        }
        for (BlockPos pos : list) {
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

    static Direction facing(BlockState state) {
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (state.hasProperty(BlockStateProperties.FACING)) {
            final Direction d = state.getValue(BlockStateProperties.FACING);
            return d.getAxis().isHorizontal() ? d : Direction.NORTH;
        }
        return Direction.NORTH;
    }

    static Rotation rotationBetween(Direction from, Direction to) {
        if (!from.getAxis().isHorizontal() || !to.getAxis().isHorizontal()) return Rotation.NONE;
        return switch ((to.get2DDataValue() - from.get2DDataValue()) & 3) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    static BlockPos rotate(BlockPos offset, Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90 -> new BlockPos(-offset.getZ(), offset.getY(), offset.getX());
            case CLOCKWISE_180 -> new BlockPos(-offset.getX(), offset.getY(), -offset.getZ());
            case COUNTERCLOCKWISE_90 -> new BlockPos(offset.getZ(), offset.getY(), -offset.getX());
            default -> offset;
        };
    }

    static BlockState rotateFacing(BlockState state, Rotation rotation) {
        if (rotation == Rotation.NONE) return state;
        return state.rotate(rotation);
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
