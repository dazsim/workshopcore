package com.workshopcraft.workshopcore.machine;

import java.util.List;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Loader neutral fluid handler in mB, one or more tanks by index. Core turns it into FluidStorage on Fabric,
 * Capabilities.Fluid.BLOCK on NeoForge 26.x, FluidHandler.BLOCK on NeoForge 1.21.1 and FLUID_HANDLER on Forge 1.20.1.
 * {@link MachineTank} implements it; implement it yourself for a custom handler. fill and drain are the outside view
 * (pipes, buckets); a machine changes its own tanks through {@link MachineTank#insert} and {@link MachineTank#extract}.
 */
public interface FluidAccess {
    int tanks();

    /** The fluid in tank, {@link Fluids#EMPTY} if none. */
    Fluid fluid(int tank);

    int amount(int tank);

    int capacity(int tank);

    /** True if fluid may go in tank, ignoring how full it is. */
    boolean valid(int tank, Fluid fluid);

    /** Fills up to mb of fluid into tank. Returns the mB taken. */
    int fill(int tank, Fluid fluid, int mb, boolean simulate);

    /** Drains up to mb from tank; fluid null drains whatever it holds. Returns the mB drained. */
    int drain(int tank, Fluid fluid, int mb, boolean simulate);

    /** True if the outside may drain tank at all, ignoring what it holds. Client safe. */
    default boolean drains(int tank) {
        return true;
    }

    /** State for loader transactions to roll back to. Null (the default) means aborted transactions are not undone. */
    default Object snapshot() {
        return null;
    }

    default void restore(Object snapshot) {
    }

    /** Called after a committed change from outside, e.g. to save and sync. */
    default void changed() {
    }

    /** Fills tanks in order. */
    default int fill(Fluid fluid, int mb, boolean simulate) {
        if (fluid == null || fluid == Fluids.EMPTY || mb <= 0) return 0;
        int done = 0;
        for (int i = 0; i < tanks() && done < mb; i++) {
            if (fluid(i) == fluid) done += fill(i, fluid, mb - done, simulate);
        }
        for (int i = 0; i < tanks() && done < mb; i++) {
            if (fluid(i) != fluid) done += fill(i, fluid, mb - done, simulate);
        }
        return done;
    }

    /** Drains from the first tank holding fluid (any fluid when null). Never mixes fluids. */
    default int drain(Fluid fluid, int mb, boolean simulate) {
        if (mb <= 0) return 0;
        Fluid want = fluid;
        int done = 0;
        for (int i = 0; i < tanks() && done < mb; i++) {
            final Fluid f = fluid(i);
            if (f == Fluids.EMPTY || want != null && f != want) continue;
            final int n = drain(i, f, mb - done, simulate);
            if (n > 0) {
                want = f;
                done += n;
            }
        }
        return done;
    }

    /** The first fluid that {@link #drain(Fluid, int, boolean)} with null would take, or EMPTY. */
    default Fluid drainable() {
        for (int i = 0; i < tanks(); i++) {
            final Fluid f = fluid(i);
            if (f != Fluids.EMPTY && drain(i, f, 1, true) > 0) return f;
        }
        return Fluids.EMPTY;
    }

    /** This handler with filling or draining turned off, e.g. for one side. */
    default FluidAccess limit(boolean canFill, boolean canDrain) {
        if (canFill && canDrain) return this;
        final FluidAccess base = this;
        return new FluidAccess() {
            @Override
            public int tanks() {
                return base.tanks();
            }

            @Override
            public Fluid fluid(int tank) {
                return base.fluid(tank);
            }

            @Override
            public int amount(int tank) {
                return base.amount(tank);
            }

            @Override
            public int capacity(int tank) {
                return base.capacity(tank);
            }

            @Override
            public boolean valid(int tank, Fluid fluid) {
                return canFill && base.valid(tank, fluid);
            }

            @Override
            public int fill(int tank, Fluid fluid, int mb, boolean simulate) {
                return canFill ? base.fill(tank, fluid, mb, simulate) : 0;
            }

            @Override
            public int drain(int tank, Fluid fluid, int mb, boolean simulate) {
                return canDrain ? base.drain(tank, fluid, mb, simulate) : 0;
            }

            @Override
            public boolean drains(int tank) {
                return canDrain && base.drains(tank);
            }

            @Override
            public Object snapshot() {
                return base.snapshot();
            }

            @Override
            public void restore(Object snapshot) {
                base.restore(snapshot);
            }

            @Override
            public void changed() {
                base.changed();
            }
        };
    }

    /** Several tanks as one handler. */
    static FluidAccess of(List<MachineTank> tanks) {
        if (tanks.size() == 1) return tanks.get(0);
        final List<MachineTank> list = List.copyOf(tanks);
        return new FluidAccess() {
            @Override
            public int tanks() {
                return list.size();
            }

            @Override
            public Fluid fluid(int tank) {
                return list.get(tank).fluid();
            }

            @Override
            public int amount(int tank) {
                return list.get(tank).amount();
            }

            @Override
            public int capacity(int tank) {
                return list.get(tank).capacity();
            }

            @Override
            public boolean valid(int tank, Fluid fluid) {
                return list.get(tank).valid(0, fluid);
            }

            @Override
            public int fill(int tank, Fluid fluid, int mb, boolean simulate) {
                return list.get(tank).fill(0, fluid, mb, simulate);
            }

            @Override
            public int drain(int tank, Fluid fluid, int mb, boolean simulate) {
                return list.get(tank).drain(0, fluid, mb, simulate);
            }

            @Override
            public boolean drains(int tank) {
                return list.get(tank).drains(0);
            }

            @Override
            public Object snapshot() {
                final Object[] s = new Object[list.size()];
                for (int i = 0; i < s.length; i++) s[i] = list.get(i).snapshot();
                return s;
            }

            @Override
            public void restore(Object snapshot) {
                final Object[] s = (Object[]) snapshot;
                for (int i = 0; i < s.length; i++) list.get(i).restore(s[i]);
            }

            @Override
            public void changed() {
                for (MachineTank t : list) t.changed();
            }
        };
    }

    static FluidAccess of(MachineTank... tanks) {
        return of(List.of(tanks));
    }
}
