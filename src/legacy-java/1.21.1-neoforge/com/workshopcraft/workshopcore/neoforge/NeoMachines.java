package com.workshopcraft.workshopcore.neoforge;

import com.workshopcraft.workshopcore.machine.EnergyBuffer;
import com.workshopcraft.workshopcore.machine.FluidAccess;
import com.workshopcraft.workshopcore.machine.FluidTanks;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.workshopcraft.workshopcore.machine.Transfer;
import com.workshopcraft.workshopcore.machine.MachineBlockEntity;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import com.workshopcraft.workshopcore.machine.Machines;
import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** 1.21.1 NeoForge capabilities for {@link MachineBlockEntity}, plus the Transfer and energy hooks. */
final class NeoMachines {
    private static final int BUCKET = 1000;

    private NeoMachines() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener(NeoMachines::capabilities);
        EnergyBuffer.lookup = (level, pos, side) -> cap(level, pos, side, Capabilities.EnergyStorage.BLOCK) != null;
        EnergyBuffer.pusher = (level, pos, side, amount) -> {
            final IEnergyStorage s = cap(level, pos, side, Capabilities.EnergyStorage.BLOCK);
            return s == null || !s.canReceive() ? 0 : s.receiveEnergy(amount, false);
        };
        EnergyBuffer.probe = (level, pos, side, amount) -> {
            final IEnergyStorage s = cap(level, pos, side, Capabilities.EnergyStorage.BLOCK);
            return s == null || !s.canReceive() ? 0 : s.receiveEnergy(amount, true);
        };
        Transfer.lookup = (level, pos, side) -> cap(level, pos, side, Capabilities.ItemHandler.BLOCK) != null;
        Transfer.mover = (level, from, fromSide, to, toSide, max, filter, moved) -> {
            final IItemHandler src = cap(level, from, fromSide, Capabilities.ItemHandler.BLOCK);
            final IItemHandler dst = cap(level, to, toSide, Capabilities.ItemHandler.BLOCK);
            return src == null || dst == null ? 0 : moveItems(src, dst, max, filter);
        };
        Transfer.probe = (level, pos, side, stack) -> {
            final IItemHandler dst = cap(level, pos, side, Capabilities.ItemHandler.BLOCK);
            return dst != null && ItemHandlerHelper.insertItemStacked(dst, stack.copyWithCount(1), true).isEmpty();
        };
        Transfer.fluidLookup = (level, pos, side) -> cap(level, pos, side, Capabilities.FluidHandler.BLOCK) != null;
        Transfer.fluidMover = (level, from, fromSide, to, toSide, max, filter, moved) -> {
            final IFluidHandler src = cap(level, from, fromSide, Capabilities.FluidHandler.BLOCK);
            final IFluidHandler dst = cap(level, to, toSide, Capabilities.FluidHandler.BLOCK);
            if (src == null || dst == null) return 0;
            final FluidStack peek = src.drain(Math.max(max, BUCKET), IFluidHandler.FluidAction.SIMULATE);
            if (peek.isEmpty() || !filter.test(peek.getFluid())) return 0;
            FluidStack done = FluidUtil.tryFluidTransfer(dst, src, max, true);
            if (done.isEmpty() && max < BUCKET) done = FluidUtil.tryFluidTransfer(dst, src, BUCKET, true);
            if (done.isEmpty()) return 0;
            moved.accept(done.getFluid());
            return done.getAmount();
        };
        Transfer.fluidProbe = (level, pos, side, fluid) -> {
            final IFluidHandler dst = cap(level, pos, side, Capabilities.FluidHandler.BLOCK);
            return dst != null && dst.fill(new FluidStack(fluid, BUCKET), IFluidHandler.FluidAction.SIMULATE) > 0;
        };
        Transfer.itemFluid = stack -> FluidUtil.getFluidContained(stack).filter(f -> !f.isEmpty()).map(FluidStack::getFluid).orElse(null);
        Transfer.invalidator = (level, pos) -> level.invalidateCapabilities(pos);
        Transfer.fluidDrain = (level, pos) -> {
            drainFluids(level, pos, null);
            for (Direction side : Direction.values()) drainFluids(level, pos, side);
        };
    }

    private static void drainFluids(Level level, BlockPos pos, Direction side) {
        final IFluidHandler handler = cap(level, pos, side, Capabilities.FluidHandler.BLOCK);
        if (handler == null) return;
        while (true) {
            final FluidStack drained = handler.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty()) break;
        }
    }

    private static <T> T cap(Level level, BlockPos pos, Direction side, BlockCapability<T, Direction> cap) {
        return level.getCapability(cap, pos, side);
    }

    private static void capabilities(RegisterCapabilitiesEvent e) {
        for (Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> s : Machines.exposed()) register(e, s.get());
        for (FluidTanks.Entry<?> entry : FluidTanks.exposed()) registerFluids(e, entry);
    }

    private static <T extends BlockEntity> void registerFluids(RegisterCapabilitiesEvent e, FluidTanks.Entry<T> entry) {
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, entry.type().get(), (be, side) -> fluid(entry.provider().get(be, side)));
    }

    private static IFluidHandler fluid(FluidAccess a) {
        return a == null ? null : new Tanks(a);
    }

    private static <T extends MachineBlockEntity> void register(RegisterCapabilitiesEvent e, BlockEntityType<T> type) {
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type, (be, side) -> !be.exposed() ? null : side == null ? new InvWrapper(be) : new SidedInvWrapper(be, side));
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, type, (be, side) -> be.energyExposed(side) ? be.energyHandle(side, Energy::new) : null);
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, type, (be, side) -> fluid(be.fluidAccess(side)));
    }

    static int moveItems(IItemHandler src, IItemHandler dst, int max, Predicate<ItemStack> filter) {
        int moved = 0;
        for (int i = 0; i < src.getSlots() && moved < max; i++) {
            final ItemStack sim = src.extractItem(i, max - moved, true);
            if (sim.isEmpty() || !filter.test(sim)) continue;
            final int n = sim.getCount() - ItemHandlerHelper.insertItemStacked(dst, sim, true).getCount();
            if (n <= 0) continue;
            final ItemStack taken = src.extractItem(i, n, false);
            final ItemStack left = ItemHandlerHelper.insertItemStacked(dst, taken, false);
            if (!left.isEmpty()) src.insertItem(i, left, false);
            moved += taken.getCount() - left.getCount();
        }
        return moved;
    }

    /** A machine's EnergyBuffer as NeoForge energy for one side. */
    static final class Energy implements IEnergyStorage {
        private final MachineBlockEntity machine;
        private final EnergyBuffer buffer;
        private final Direction side;

        Energy(MachineBlockEntity machine, Direction side) {
            this.machine = machine;
            this.buffer = machine.energy();
            this.side = side;
        }

        @Override
        public int receiveEnergy(int max, boolean simulate) {
            return machine.energyIn(side) ? machine.receiveForeign(side, max, simulate) : 0;
        }

        @Override
        public int extractEnergy(int max, boolean simulate) {
            return machine.energyOut(side) ? buffer.extract(max, simulate) : 0;
        }

        @Override
        public int getEnergyStored() {
            return buffer.energy;
        }

        @Override
        public int getMaxEnergyStored() {
            return buffer.capacity;
        }

        @Override
        public boolean canExtract() {
            return buffer.maxOut > 0 && machine.energyOut(side);
        }

        @Override
        public boolean canReceive() {
            return buffer.maxIn > 0 && machine.energyIn(side);
        }
    }

    /** A FluidAccess as an IFluidHandler. Only plain fluids (no extra data) go in or out. */
    static final class Tanks implements IFluidHandler {
        private final FluidAccess a;

        Tanks(FluidAccess a) {
            this.a = a;
        }

        private static boolean plain(FluidStack s) {
            return !s.isEmpty() && s.isComponentsPatchEmpty();
        }

        @Override
        public int getTanks() {
            return a.tanks();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            final net.minecraft.world.level.material.Fluid f = a.fluid(tank);
            return f == net.minecraft.world.level.material.Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(f, a.amount(tank));
        }

        @Override
        public int getTankCapacity(int tank) {
            return a.capacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return plain(stack) && a.valid(tank, stack.getFluid());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!plain(resource)) return 0;
            final int n = a.fill(resource.getFluid(), resource.getAmount(), action.simulate());
            if (n > 0 && action.execute()) a.changed();
            return n;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!plain(resource)) return FluidStack.EMPTY;
            return drained(resource.getFluid(), a.drain(resource.getFluid(), resource.getAmount(), action.simulate()), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            final net.minecraft.world.level.material.Fluid f = a.drainable();
            if (f == net.minecraft.world.level.material.Fluids.EMPTY || maxDrain <= 0) return FluidStack.EMPTY;
            return drained(f, a.drain(f, maxDrain, action.simulate()), action);
        }

        private FluidStack drained(net.minecraft.world.level.material.Fluid f, int n, FluidAction action) {
            if (n <= 0) return FluidStack.EMPTY;
            if (action.execute()) a.changed();
            return new FluidStack(f, n);
        }
    }
}
