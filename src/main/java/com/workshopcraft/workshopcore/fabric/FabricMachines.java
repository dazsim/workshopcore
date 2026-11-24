package com.workshopcraft.workshopcore.fabric;

import com.workshopcraft.workshopcore.machine.EnergyBuffer;
import com.workshopcraft.workshopcore.machine.FluidAccess;
import com.workshopcraft.workshopcore.machine.FluidTanks;
import com.workshopcraft.workshopcore.machine.Transfer;
import com.workshopcraft.workshopcore.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import team.reborn.energy.api.EnergyStorage;

/** Machine items come from Fabric's Container fallback; energy is Team Reborn Energy. */
public final class FabricMachines {
    private static final long PER_MB = FluidConstants.BUCKET / 1000;

    private FabricMachines() {
    }

    public static void init() {
        EnergyStorage.SIDED.registerFallback((level, pos, state, be, side) ->
                be instanceof MachineBlockEntity m && m.energyExposed(side) ? m.energyHandle(side, Energy::new) : null);
        FluidStorage.SIDED.registerFallback((level, pos, state, be, side) -> be == null ? null : storage(FluidTanks.find(be, side)));
        EnergyBuffer.lookup = (level, pos, side) -> EnergyStorage.SIDED.find(level, pos, side) != null;
        EnergyBuffer.probe = (level, pos, side, amount) -> {
            final EnergyStorage s = EnergyStorage.SIDED.find(level, pos, side);
            if (s == null || !s.supportsInsertion()) return 0;
            try (Transaction tx = Transaction.openOuter()) {
                return (int) s.insert(amount, tx);
            }
        };
        EnergyBuffer.pusher = (level, pos, side, amount) -> {
            final EnergyStorage s = EnergyStorage.SIDED.find(level, pos, side);
            if (s == null || !s.supportsInsertion()) return 0;
            try (Transaction tx = Transaction.openOuter()) {
                final long n = s.insert(amount, tx);
                tx.commit();
                return (int) n;
            }
        };
        Transfer.lookup = (level, pos, side) -> present(ItemStorage.SIDED.find(level, pos, side));
        Transfer.mover = (level, from, fromSide, to, toSide, max, filter, moved) -> {
            final Storage<ItemVariant> source = ItemStorage.SIDED.find(level, from, fromSide);
            final Storage<ItemVariant> target = ItemStorage.SIDED.find(level, to, toSide);
            if (source == null || target == null) return 0;
            return (int) StorageUtil.move(source, target, v -> filter.test(v.toStack()), max, null);
        };
        Transfer.probe = (level, pos, side, stack) -> {
            final Storage<ItemVariant> target = ItemStorage.SIDED.find(level, pos, side);
            return target != null && StorageUtil.simulateInsert(target, ItemVariant.of(stack), 1, Transaction.getCurrentUnsafe()) > 0;
        };
        Transfer.fluidLookup = (level, pos, side) -> present(FluidStorage.SIDED.find(level, pos, side));
        Transfer.fluidMover = (level, from, fromSide, to, toSide, max, filter, moved) -> {
            final Storage<FluidVariant> source = FluidStorage.SIDED.find(level, from, fromSide);
            final Storage<FluidVariant> target = FluidStorage.SIDED.find(level, to, toSide);
            if (source == null || target == null) return 0;
            final List<FluidVariant> held = new ArrayList<>();
            for (StorageView<FluidVariant> view : source) {
                if (!view.isResourceBlank() && view.getAmount() > 0 && !held.contains(view.getResource())) held.add(view.getResource());
            }
            for (FluidVariant v : held) {
                if (!filter.test(v.getFluid())) continue;
                long n = StorageUtil.move(source, target, v::equals, max * PER_MB, null);
                if (n == 0 && max < 1000) n = StorageUtil.move(source, target, v::equals, FluidConstants.BUCKET, null);
                if (n > 0) {
                    moved.accept(v.getFluid());
                    return (int) Math.max(1, n / PER_MB);
                }
            }
            return 0;
        };
        Transfer.fluidProbe = (level, pos, side, fluid) -> {
            final Storage<FluidVariant> target = FluidStorage.SIDED.find(level, pos, side);
            return target != null && StorageUtil.simulateInsert(target, FluidVariant.of(fluid), FluidConstants.BUCKET, Transaction.getCurrentUnsafe()) > 0;
        };
        Transfer.itemFluid = stack -> {
            final Storage<FluidVariant> s = FluidStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack));
            if (s == null) return null;
            final FluidVariant v = StorageUtil.findStoredResource(s);
            return v == null || v.isBlank() ? null : v.getFluid();
        };
        Transfer.fluidDrain = (level, pos) -> {
            drainFluids(level, pos, null);
            for (Direction side : Direction.values()) drainFluids(level, pos, side);
        };
    }

    private static void drainFluids(Level level, BlockPos pos, Direction side) {
        final Storage<FluidVariant> storage = FluidStorage.SIDED.find(level, pos, side);
        if (!present(storage)) return;
        final java.util.List<FluidVariant> held = new ArrayList<>();
        final java.util.List<Long> amounts = new ArrayList<>();
        for (StorageView<FluidVariant> view : storage) {
            if (view.isResourceBlank() || view.getAmount() <= 0) continue;
            held.add(view.getResource());
            amounts.add(view.getAmount());
        }
        if (held.isEmpty()) return;
        try (Transaction tx = Transaction.openOuter()) {
            for (int i = 0; i < held.size(); i++) {
                storage.extract(held.get(i), amounts.get(i), tx);
            }
            tx.commit();
        }
    }

    private static Storage<FluidVariant> storage(FluidAccess a) {
        if (a == null) return null;
        if (a.tanks() == 1) return new Tank(a, 0);
        final List<Tank> parts = new ArrayList<>();
        for (int i = 0; i < a.tanks(); i++) parts.add(new Tank(a, i));
        return new CombinedStorage<>(parts);
    }

    private static boolean present(Storage<?> s) {
        return s != null && s != Storage.empty();
    }

    /** One tank of a FluidAccess as a Fabric fluid storage. Only plain fluids (no NBT or components) go in or out. */
    public static final class Tank extends SnapshotParticipant<Object[]> implements SingleSlotStorage<FluidVariant> {
        private final FluidAccess a;
        private final int index;

        Tank(FluidAccess a, int index) {
            this.a = a;
            this.index = index;
        }

        private static boolean plain(FluidVariant v) {
            return !v.isBlank() && v.equals(FluidVariant.of(v.getFluid()));
        }

        @Override
        public long insert(FluidVariant v, long max, TransactionContext tx) {
            if (!plain(v)) return 0;
            final int mb = (int) Math.min(Integer.MAX_VALUE, max / PER_MB);
            final int n = a.fill(index, v.getFluid(), mb, true);
            if (n <= 0) return 0;
            updateSnapshots(tx);
            return a.fill(index, v.getFluid(), n, false) * PER_MB;
        }

        @Override
        public long extract(FluidVariant v, long max, TransactionContext tx) {
            if (!plain(v)) return 0;
            final int mb = (int) Math.min(Integer.MAX_VALUE, max / PER_MB);
            final int n = a.drain(index, v.getFluid(), mb, true);
            if (n <= 0) return 0;
            updateSnapshots(tx);
            return a.drain(index, v.getFluid(), n, false) * PER_MB;
        }

        @Override
        public boolean isResourceBlank() {
            return a.fluid(index) == Fluids.EMPTY;
        }

        @Override
        public FluidVariant getResource() {
            final Fluid f = a.fluid(index);
            return f == Fluids.EMPTY ? FluidVariant.blank() : FluidVariant.of(f);
        }

        @Override
        public long getAmount() {
            return a.amount(index) * PER_MB;
        }

        @Override
        public long getCapacity() {
            return a.capacity(index) * PER_MB;
        }

        @Override
        protected Object[] createSnapshot() {
            return new Object[]{a.snapshot()};
        }

        @Override
        protected void readSnapshot(Object[] snapshot) {
            if (snapshot[0] != null) a.restore(snapshot[0]);
        }

        @Override
        protected void onFinalCommit() {
            a.changed();
        }
    }

    /** A machine's EnergyBuffer as a Team Reborn Energy storage for one side. Foreign energy is judged by Voltage.foreignTier. */
    public static final class Energy extends SnapshotParticipant<Long> implements EnergyStorage {
        private final MachineBlockEntity machine;
        private final EnergyBuffer buffer;
        private final Direction side;
        private static final int MAX_OFFER = 0x3FFFFFFF;
        private boolean over;
        private int offered;

        public Energy(MachineBlockEntity machine, Direction side) {
            this.machine = machine;
            this.buffer = machine.energy();
            this.side = side;
        }

        @Override
        public boolean supportsInsertion() {
            return buffer.maxIn > 0 && machine.energyIn(side);
        }

        @Override
        public boolean supportsExtraction() {
            return buffer.maxOut > 0 && machine.energyOut(side);
        }

        @Override
        public long insert(long amount, TransactionContext tx) {
            if (!supportsInsertion()) return 0;
            updateSnapshots(tx);
            offered = (int) Math.min(MAX_OFFER, (long) offered + Math.max(0, (int) Math.min(Integer.MAX_VALUE, amount)));
            if (machine.overvolts(side, machine.foreignTier(side, offered))) {
                over = true;
                return 0;
            }
            final int n = (int) Math.min(buffer.capacity - buffer.energy, Math.min(amount, buffer.maxIn));
            if (n <= 0) return 0;
            updateSnapshots(tx);
            buffer.energy += n;
            return n;
        }

        @Override
        public long extract(long amount, TransactionContext tx) {
            if (!supportsExtraction()) return 0;
            final int n = (int) Math.min(buffer.energy, Math.min(amount, buffer.maxOut));
            if (n <= 0) return 0;
            updateSnapshots(tx);
            buffer.energy -= n;
            return n;
        }

        @Override
        public long getAmount() {
            return buffer.energy;
        }

        @Override
        public long getCapacity() {
            return buffer.capacity;
        }

        @Override
        protected Long createSnapshot() {
            return (buffer.energy & 0xFFFFFFFFL) | (over ? 1L << 32 : 0) | (long) offered << 33;
        }

        @Override
        protected void readSnapshot(Long snapshot) {
            buffer.energy = (int) (long) snapshot;
            over = (snapshot >> 32 & 1) != 0;
            offered = (int) (snapshot >>> 33);
        }

        @Override
        protected void onFinalCommit() {
            buffer.changed();
            if (offered > 0) machine.countForeign(side, offered);
            offered = 0;
            if (over) {
                over = false;
                machine.overvoltageHit();
            }
        }
    }
}
