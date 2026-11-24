package com.workshopcraft.workshopcore.neoforge;

import com.workshopcraft.workshopcore.machine.EnergyBuffer;
import com.workshopcraft.workshopcore.machine.FluidAccess;
import com.workshopcraft.workshopcore.machine.FluidTanks;
import com.workshopcraft.workshopcore.machine.Machines;
import com.workshopcraft.workshopcore.machine.Transfer;
import com.workshopcraft.workshopcore.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.resource.ResourceStack;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

final class NeoMachines {
    private static final int BUCKET = 1000;

    private NeoMachines() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener(NeoMachines::capabilities);
        EnergyBuffer.lookup = (level, pos, side) -> level.getCapability(Capabilities.Energy.BLOCK, pos, side) != null;
        EnergyBuffer.pusher = (level, pos, side, amount) -> {
            final EnergyHandler h = level.getCapability(Capabilities.Energy.BLOCK, pos, side);
            if (h == null) return 0;
            try (Transaction tx = Transaction.openRoot()) {
                final int n = h.insert(amount, tx);
                tx.commit();
                return n;
            }
        };
        EnergyBuffer.probe = (level, pos, side, amount) -> {
            final EnergyHandler h = level.getCapability(Capabilities.Energy.BLOCK, pos, side);
            if (h == null) return 0;
            try (Transaction tx = Transaction.openRoot()) {
                return h.insert(amount, tx);
            }
        };
        Transfer.lookup = (level, pos, side) -> level.getCapability(Capabilities.Item.BLOCK, pos, side) != null;
        Transfer.mover = (level, from, fromSide, to, toSide, max, filter, moved) -> {
            final ResourceHandler<ItemResource> source = level.getCapability(Capabilities.Item.BLOCK, from, fromSide);
            final ResourceHandler<ItemResource> target = level.getCapability(Capabilities.Item.BLOCK, to, toSide);
            if (source == null || target == null) return 0;
            return ResourceHandlerUtil.moveStacking(source, target, r -> filter.test(r.toStack()), max, null);
        };
        Transfer.probe = (level, pos, side, stack) -> {
            final ResourceHandler<ItemResource> target = level.getCapability(Capabilities.Item.BLOCK, pos, side);
            if (target == null) return false;
            try (Transaction tx = probeTx()) {
                return target.insert(ItemResource.of(stack), 1, tx) > 0;
            }
        };
        Transfer.fluidLookup = (level, pos, side) -> level.getCapability(Capabilities.Fluid.BLOCK, pos, side) != null;
        Transfer.fluidMover = (level, from, fromSide, to, toSide, max, filter, moved) -> {
            final ResourceHandler<FluidResource> source = level.getCapability(Capabilities.Fluid.BLOCK, from, fromSide);
            final ResourceHandler<FluidResource> target = level.getCapability(Capabilities.Fluid.BLOCK, to, toSide);
            if (source == null || target == null) return 0;
            ResourceStack<FluidResource> done = ResourceHandlerUtil.moveFirst(source, target, r -> filter.test(r.getFluid()), max, null);
            if (done == null && max < BUCKET) done = ResourceHandlerUtil.moveFirst(source, target, r -> filter.test(r.getFluid()), BUCKET, null);
            if (done == null || done.isEmpty()) return 0;
            moved.accept(done.resource().getFluid());
            return done.amount();
        };
        Transfer.fluidProbe = (level, pos, side, fluid) -> {
            final ResourceHandler<FluidResource> target = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
            if (target == null) return false;
            try (Transaction tx = probeTx()) {
                return target.insert(FluidResource.of(fluid), BUCKET, tx) > 0;
            }
        };
        Transfer.itemFluid = stack -> {
            final FluidStack f = FluidUtil.getFirstStackContained(stack);
            final Fluid fluid = f.isEmpty() ? null : f.getFluid();
            return fluid;
        };
        Transfer.invalidator = (level, pos) -> level.invalidateCapabilities(pos);
        Transfer.fluidDrain = (level, pos) -> {
            drainFluids(level, pos, null);
            for (Direction side : Direction.values()) drainFluids(level, pos, side);
        };
    }

    private static void drainFluids(Level level, BlockPos pos, Direction side) {
        final ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
        if (handler == null) return;
        try (Transaction tx = Transaction.openRoot()) {
            for (int i = 0; i < handler.size(); i++) {
                final FluidResource res = handler.getResource(i);
                long left = handler.getAmountAsLong(i);
                while (left > 0) {
                    final int n = (int) Math.min(Integer.MAX_VALUE, left);
                    final int got = handler.extract(i, res, n, tx);
                    if (got <= 0) break;
                    left -= got;
                }
            }
            tx.commit();
        }
    }

    private static void capabilities(RegisterCapabilitiesEvent e) {
        for (Supplier<? extends BlockEntityType<? extends MachineBlockEntity>> s : Machines.exposed()) register(e, s.get());
        for (FluidTanks.Entry<?> entry : FluidTanks.exposed()) registerFluids(e, entry);
    }

    private static <T extends BlockEntity> void registerFluids(RegisterCapabilitiesEvent e, FluidTanks.Entry<T> entry) {
        e.registerBlockEntity(Capabilities.Fluid.BLOCK, entry.type().get(), (be, side) -> fluid(entry.provider().get(be, side)));
    }

    private static ResourceHandler<FluidResource> fluid(FluidAccess a) {
        return a == null ? null : new Tanks(a);
    }

    private static <T extends MachineBlockEntity> void register(RegisterCapabilitiesEvent e, BlockEntityType<T> type) {
        e.registerBlockEntity(Capabilities.Item.BLOCK, type, (be, side) -> be.exposed() ? new WorldlyContainerWrapper(be, side) : null);
        e.registerBlockEntity(Capabilities.Energy.BLOCK, type, (be, side) -> be.energyExposed(side) ? be.energyHandle(side, Handler::new) : null);
        e.registerBlockEntity(Capabilities.Fluid.BLOCK, type, (be, side) -> fluid(be.fluidAccess(side)));
    }

    @SuppressWarnings("deprecation")
    private static Transaction probeTx() {
        return Transaction.open(Transaction.getCurrentOpenedTransaction());
    }

    /** A machine's EnergyBuffer as a NeoForge energy handler for one side. Foreign energy is judged by Voltage.foreignTier. */
    static final class Handler extends SnapshotJournal<Long> implements EnergyHandler {
        private final MachineBlockEntity machine;
        private final EnergyBuffer buffer;
        private final Direction side;
        private static final int MAX_OFFER = 0x3FFFFFFF;
        private boolean over;
        private int offered;

        Handler(MachineBlockEntity machine, Direction side) {
            this.machine = machine;
            this.buffer = machine.energy();
            this.side = side;
        }

        @Override
        public long getAmountAsLong() {
            return buffer.energy;
        }

        @Override
        public long getCapacityAsLong() {
            return buffer.capacity;
        }

        @Override
        public int insert(int amount, TransactionContext tx) {
            if (!machine.energyIn(side)) return 0;
            updateSnapshots(tx);
            offered = (int) Math.min(MAX_OFFER, (long) offered + Math.max(0, amount));
            if (machine.overvolts(side, machine.foreignTier(side, offered))) {
                over = true;
                return 0;
            }
            final int n = Math.min(buffer.capacity - buffer.energy, Math.min(amount, buffer.maxIn));
            if (n <= 0) return 0;
            updateSnapshots(tx);
            buffer.energy += n;
            return n;
        }

        @Override
        public int extract(int amount, TransactionContext tx) {
            if (!machine.energyOut(side)) return 0;
            final int n = Math.min(buffer.energy, Math.min(amount, buffer.maxOut));
            if (n <= 0) return 0;
            updateSnapshots(tx);
            buffer.energy -= n;
            return n;
        }

        @Override
        protected Long createSnapshot() {
            return (buffer.energy & 0xFFFFFFFFL) | (over ? 1L << 32 : 0) | (long) offered << 33;
        }

        @Override
        protected void revertToSnapshot(Long snapshot) {
            buffer.energy = (int) (long) snapshot;
            over = (snapshot >> 32 & 1) != 0;
            offered = (int) (snapshot >>> 33);
        }

        @Override
        protected void onRootCommit(Long original) {
            if (buffer.energy != (int) (long) original) buffer.changed();
            if (offered > 0) machine.countForeign(side, offered);
            offered = 0;
            if (over) {
                over = false;
                machine.overvoltageHit();
            }
        }
    }

    /** A FluidAccess as a NeoForge fluid handler. Only plain fluids (no components) go in or out. */
    static final class Tanks extends SnapshotJournal<Object[]> implements ResourceHandler<FluidResource> {
        private final FluidAccess a;

        Tanks(FluidAccess a) {
            this.a = a;
        }

        private static boolean plain(FluidResource r) {
            return !r.isEmpty() && r.equals(FluidResource.of(r.getFluid()));
        }

        @Override
        public int size() {
            return a.tanks();
        }

        @Override
        public FluidResource getResource(int index) {
            final Fluid f = a.fluid(index);
            return f == Fluids.EMPTY ? FluidResource.EMPTY : FluidResource.of(f);
        }

        @Override
        public long getAmountAsLong(int index) {
            return a.amount(index);
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return a.capacity(index);
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return plain(resource) && a.valid(index, resource.getFluid());
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext tx) {
            if (amount <= 0 || !plain(resource)) return 0;
            final int n = a.fill(index, resource.getFluid(), amount, true);
            if (n <= 0) return 0;
            updateSnapshots(tx);
            return a.fill(index, resource.getFluid(), n, false);
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext tx) {
            if (amount <= 0 || !plain(resource)) return 0;
            final int n = a.drain(index, resource.getFluid(), amount, true);
            if (n <= 0) return 0;
            updateSnapshots(tx);
            return a.drain(index, resource.getFluid(), n, false);
        }

        @Override
        protected Object[] createSnapshot() {
            return new Object[]{a.snapshot()};
        }

        @Override
        protected void revertToSnapshot(Object[] snapshot) {
            if (snapshot[0] != null) a.restore(snapshot[0]);
        }

        @Override
        protected void onRootCommit(Object[] original) {
            a.changed();
        }
    }
}
