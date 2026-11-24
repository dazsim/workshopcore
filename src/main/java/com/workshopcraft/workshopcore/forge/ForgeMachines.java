package com.workshopcraft.workshopcore.forge;

import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import com.workshopcraft.workshopcore.machine.EnergyBuffer;
import com.workshopcraft.workshopcore.machine.FluidAccess;
import com.workshopcraft.workshopcore.machine.FluidTanks;
import com.workshopcraft.workshopcore.machine.Transfer;
import com.workshopcraft.workshopcore.machine.MachineBlockEntity;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.wrapper.SidedInvWrapper;

/** Forge capabilities for {@link MachineBlockEntity}, plus the Transfer and energy hooks. */
public final class ForgeMachines {
    private static final int BUCKET = 1000;

    private ForgeMachines() {
    }

    static void init() {
        EnergyBuffer.lookup = (level, pos, side) -> cap(level, pos, side, ForgeCapabilities.ENERGY) != null;
        EnergyBuffer.pusher = (level, pos, side, amount) -> {
            final IEnergyStorage s = cap(level, pos, side, ForgeCapabilities.ENERGY);
            return s == null || !s.canReceive() ? 0 : s.receiveEnergy(amount, false);
        };
        EnergyBuffer.probe = (level, pos, side, amount) -> {
            final IEnergyStorage s = cap(level, pos, side, ForgeCapabilities.ENERGY);
            return s == null || !s.canReceive() ? 0 : s.receiveEnergy(amount, true);
        };
        MinecraftForge.EVENT_BUS.addGenericListener(BlockEntity.class, ForgeMachines::attach);
        Transfer.lookup = (level, pos, side) -> cap(level, pos, side, ForgeCapabilities.ITEM_HANDLER) != null;
        Transfer.mover = (level, from, fromSide, to, toSide, max, filter, moved) -> {
            final IItemHandler src = cap(level, from, fromSide, ForgeCapabilities.ITEM_HANDLER);
            final IItemHandler dst = cap(level, to, toSide, ForgeCapabilities.ITEM_HANDLER);
            return src == null || dst == null ? 0 : moveItems(src, dst, max, filter);
        };
        Transfer.probe = (level, pos, side, stack) -> {
            final IItemHandler dst = cap(level, pos, side, ForgeCapabilities.ITEM_HANDLER);
            return dst != null && ItemHandlerHelper.insertItemStacked(dst, ItemHandlerHelper.copyStackWithSize(stack, 1), true).isEmpty();
        };
        Transfer.fluidLookup = (level, pos, side) -> cap(level, pos, side, ForgeCapabilities.FLUID_HANDLER) != null;
        Transfer.fluidMover = (level, from, fromSide, to, toSide, max, filter, moved) -> {
            final IFluidHandler src = cap(level, from, fromSide, ForgeCapabilities.FLUID_HANDLER);
            final IFluidHandler dst = cap(level, to, toSide, ForgeCapabilities.FLUID_HANDLER);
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
            final IFluidHandler dst = cap(level, pos, side, ForgeCapabilities.FLUID_HANDLER);
            return dst != null && dst.fill(new FluidStack(fluid, BUCKET), IFluidHandler.FluidAction.SIMULATE) > 0;
        };
        Transfer.itemFluid = stack -> FluidUtil.getFluidContained(stack).filter(f -> !f.isEmpty()).map(FluidStack::getFluid).orElse(null);
        Transfer.fluidDrain = (level, pos) -> {
            drainFluids(level, pos, null);
            for (Direction side : Direction.values()) drainFluids(level, pos, side);
        };
    }

    private static void drainFluids(Level level, BlockPos pos, Direction side) {
        final IFluidHandler handler = cap(level, pos, side, ForgeCapabilities.FLUID_HANDLER);
        if (handler == null) return;
        while (true) {
            final FluidStack drained = handler.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty()) break;
        }
    }

    private static <T> T cap(Level level, BlockPos pos, Direction side, Capability<T> cap) {
        final BlockEntity be = level.getBlockEntity(pos);
        return be == null ? null : be.getCapability(cap, side).resolve().orElse(null);
    }

    private static void attach(AttachCapabilitiesEvent<BlockEntity> e) {
        final BlockEntity be = e.getObject();
        if (be instanceof MachineBlockEntity || FluidTanks.exposed().isEmpty() || FluidTanks.entry(be.getType()) == null) return;
        final PlainCaps caps = new PlainCaps(be);
        e.addCapability(Ids.of(WorkshopCore.MOD_ID, "fluids"), caps);
        e.addListener(caps::invalidate);
    }

    /** Fluid capability for a block entity type registered with FluidTanks.expose. */
    static final class PlainCaps implements ICapabilityProvider {
        private final BlockEntity be;
        private final LazyOptional<?>[] fluids = new LazyOptional<?>[7];

        PlainCaps(BlockEntity be) {
            this.be = be;
        }

        @Override
        public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
            if (cap != ForgeCapabilities.FLUID_HANDLER) return LazyOptional.empty();
            final int i = side == null ? 6 : side.ordinal();
            if (fluids[i] == null) {
                final FluidAccess a = FluidTanks.find(be, side);
                fluids[i] = a == null ? LazyOptional.empty() : LazyOptional.of(() -> new Tanks(a));
            }
            return fluids[i].cast();
        }

        void invalidate() {
            for (int i = 0; i < fluids.length; i++) {
                if (fluids[i] != null) fluids[i].invalidate();
                fluids[i] = null;
            }
        }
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

    /** Lazily built, cached capabilities of one machine. */
    public static final class Caps {
        private final MachineBlockEntity be;
        private final LazyOptional<?>[] items = new LazyOptional<?>[7];
        private final LazyOptional<?>[] energy = new LazyOptional<?>[7];
        private final LazyOptional<?>[] fluids = new LazyOptional<?>[7];

        public Caps(MachineBlockEntity be) {
            this.be = be;
        }

        public <T> LazyOptional<T> get(Capability<T> cap, Direction side) {
            if (cap == ForgeCapabilities.ITEM_HANDLER) {
                if (!be.exposed()) return LazyOptional.empty();
                final int i = side == null ? 6 : side.ordinal();
                if (items[i] == null) items[i] = LazyOptional.of(() -> side == null ? new InvWrapper(be) : new SidedInvWrapper(be, side));
                return items[i].cast();
            }
            if (cap == ForgeCapabilities.ENERGY) {
                if (!be.energyExposed(side)) return LazyOptional.empty();
                final int i = side == null ? 6 : side.ordinal();
                if (energy[i] == null) energy[i] = LazyOptional.of(() -> be.energyHandle(side, Energy::new));
                return energy[i].cast();
            }
            if (cap == ForgeCapabilities.FLUID_HANDLER) {
                final int i = side == null ? 6 : side.ordinal();
                if (fluids[i] == null) {
                    final FluidAccess a = be.fluidAccess(side);
                    fluids[i] = a == null ? LazyOptional.empty() : LazyOptional.of(() -> new Tanks(a));
                }
                return fluids[i].cast();
            }
            return null;
        }

        public void invalidate() {
            for (int i = 0; i < fluids.length; i++) {
                if (fluids[i] != null) fluids[i].invalidate();
                fluids[i] = null;
            }
            for (int i = 0; i < items.length; i++) {
                if (items[i] != null) items[i].invalidate();
                items[i] = null;
            }
            for (int i = 0; i < energy.length; i++) {
                if (energy[i] != null) energy[i].invalidate();
                energy[i] = null;
            }
        }
    }

    /** A machine's EnergyBuffer as Forge Energy for one side. */
    public static final class Energy implements IEnergyStorage {
        private final MachineBlockEntity machine;
        private final EnergyBuffer buffer;
        private final Direction side;

        public Energy(MachineBlockEntity machine, Direction side) {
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
            return !s.isEmpty() && !s.hasTag();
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
