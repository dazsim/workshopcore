package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.compat.ValueInput;
import com.workshopcraft.workshopcore.compat.ValueOutput;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * One fluid tank in mB. Works in a {@link MachineBlockEntity} ({@link MachineBlockEntity#addTank}) or in any block
 * entity (save it yourself and expose it with {@link FluidTanks#expose}). Kinds: normal, or infinite
 * ({@link #infinite}): a constant amount that drains never reduce and fills are refused. A fixed filter, an
 * outside access mode ({@link Io}) and per-side rules from {@link FluidSides} decide what pipes and buckets may do.
 */
public final class MachineTank implements FluidAccess {
    /** What pipes and buckets may do. The machine itself always uses {@link #insert} and {@link #extract}. */
    public enum Io {
        INPUT, OUTPUT, BOTH;

        boolean fills() {
            return this != OUTPUT;
        }

        boolean drains() {
            return this != INPUT;
        }
    }

    private final int capacity;
    private final Predicate<Fluid> filter;
    private final Io io;
    private final boolean infinite;
    private final int reportedAmount;
    private Fluid fluid;
    private int amount;
    private Runnable listener = () -> { };

    private MachineTank(Builder b) {
        this.capacity = b.capacity;
        this.filter = b.filter;
        this.io = b.io;
        this.infinite = b.infinite != null;
        this.fluid = infinite ? b.infinite : Fluids.EMPTY;
        this.reportedAmount = b.reportedAmount;
    }

    /** A normal tank holding up to capacityMb. */
    public static Builder builder(int capacityMb) {
        return new Builder(capacityMb, null);
    }

    /** An infinite tank of fluid, reported as 1000 of 1000 mB unless {@link Builder#reported} says otherwise. Output only by default. */
    public static Builder infinite(Fluid fluid) {
        return new Builder(1000, fluid).io(Io.OUTPUT);
    }

    public Fluid fluid() {
        return amount() > 0 ? fluid : Fluids.EMPTY;
    }

    public int amount() {
        return infinite ? reportedAmount : amount;
    }

    public int capacity() {
        return capacity;
    }

    public boolean isEmpty() {
        return amount() <= 0;
    }

    public int space() {
        return infinite ? 0 : capacity - amount;
    }

    public Io io() {
        return io;
    }

    public boolean isInfinite() {
        return infinite;
    }

    /** True if the filter lets fluid in. */
    public boolean accepts(Fluid f) {
        return f != null && f != Fluids.EMPTY && filter.test(f);
    }

    /** Called after every change. {@link MachineBlockEntity#addTank} sets it to save and sync the machine. */
    public MachineTank listen(Runnable listener) {
        this.listener = listener == null ? () -> { } : listener;
        return this;
    }

    /** The machine's own fill, ignoring {@link Io}. Infinite tanks take nothing. */
    public int insert(Fluid f, int mb, boolean simulate) {
        if (infinite || mb <= 0 || !accepts(f)) return 0;
        if (amount > 0 && fluid != f) return 0;
        final int n = Math.min(mb, capacity - amount);
        if (n <= 0) return 0;
        if (!simulate) {
            fluid = f;
            amount += n;
            listener.run();
        }
        return n;
    }

    /** The machine's own drain, ignoring {@link Io}. Infinite tanks give without running down. */
    public int extract(int mb, boolean simulate) {
        if (mb <= 0) return 0;
        final int n = Math.min(mb, amount());
        if (n <= 0 || infinite || simulate) return n;
        amount -= n;
        if (amount == 0) fluid = Fluids.EMPTY;
        listener.run();
        return n;
    }

    /** Sets the contents directly (loading, creative tools). Ignored on infinite tanks. */
    public void set(Fluid f, int mb) {
        if (infinite) return;
        if (f == null || f == Fluids.EMPTY || mb <= 0) {
            fluid = Fluids.EMPTY;
            amount = 0;
        } else {
            fluid = f;
            amount = Math.min(capacity, mb);
        }
        listener.run();
    }

    @Override
    public int tanks() {
        return 1;
    }

    @Override
    public Fluid fluid(int tank) {
        return fluid();
    }

    @Override
    public int amount(int tank) {
        return amount();
    }

    @Override
    public int capacity(int tank) {
        return infinite ? Math.max(capacity, reportedAmount) : capacity;
    }

    @Override
    public boolean valid(int tank, Fluid f) {
        return !infinite && io.fills() && accepts(f);
    }

    @Override
    public int fill(int tank, Fluid f, int mb, boolean simulate) {
        return io.fills() ? insert(f, mb, simulate) : 0;
    }

    @Override
    public int drain(int tank, Fluid f, int mb, boolean simulate) {
        if (!io.drains() || f != null && f != fluid()) return 0;
        return extract(mb, simulate);
    }

    @Override
    public boolean drains(int tank) {
        return io.drains();
    }

    @Override
    public Object snapshot() {
        return new Object[]{fluid, amount};
    }

    @Override
    public void restore(Object snapshot) {
        final Object[] s = (Object[]) snapshot;
        fluid = (Fluid) s[0];
        amount = (Integer) s[1];
    }

    @Override
    public void changed() {
        listener.run();
    }

    /** Saves as key (fluid id) and key_amount. Infinite tanks save nothing. */
    public void save(ValueOutput out, String key) {
        if (infinite) return;
        if (amount > 0) {
            out.putString(key, id(fluid));
            out.putInt(key + "_amount", amount);
        } else {
            out.discard(key);
            out.discard(key + "_amount");
        }
    }

    public void load(ValueInput in, String key) {
        if (infinite) return;
        final Fluid f = fluidOf(in.getStringOr(key, ""));
        final int n = in.getIntOr(key + "_amount", 0);
        if (f == Fluids.EMPTY || n <= 0) {
            fluid = Fluids.EMPTY;
            amount = 0;
        } else {
            fluid = f;
            amount = Math.min(capacity, n);
        }
    }

    /** "fluid_id@amount", or "" when empty or infinite. Used for the mined item. */
    public String encode() {
        return infinite || amount <= 0 ? "" : id(fluid) + "@" + amount;
    }

    public void decode(String s) {
        if (infinite) return;
        final int at = s == null ? -1 : s.lastIndexOf('@');
        if (at <= 0) {
            set(Fluids.EMPTY, 0);
            return;
        }
        int n;
        try {
            n = Integer.parseInt(s.substring(at + 1));
        } catch (NumberFormatException e) {
            n = 0;
        }
        set(fluidOf(s.substring(0, at)), n);
    }

    public static String id(Fluid f) {
        return BuiltInRegistries.FLUID.getKey(f).toString();
    }

    /** The fluid with this id, or EMPTY. */
    public static Fluid fluidOf(String id) {
        final Identifier key = id == null || id.isEmpty() ? null : Identifier.tryParse(id);
        if (key == null || !BuiltInRegistries.FLUID.containsKey(key)) return Fluids.EMPTY;
        //? if >=26.1 {
        return BuiltInRegistries.FLUID.getValue(key);
        //?} else {
        /*return BuiltInRegistries.FLUID.get(key);
        *///?}
    }

    public static final class Builder {
        private final int capacity;
        private final Fluid infinite;
        private Predicate<Fluid> filter = f -> true;
        private Io io = Io.BOTH;
        private int reportedAmount = 1000;

        private Builder(int capacity, Fluid infinite) {
            this.capacity = capacity;
            this.infinite = infinite;
            if (infinite != null) filter = f -> f == infinite;
        }

        /** Which fluids may go in. Default: any. */
        public Builder filter(Predicate<Fluid> filter) {
            this.filter = filter;
            return this;
        }

        /** Only this fluid, e.g. Fluids.WATER. */
        public Builder only(Fluid fluid) {
            return filter(f -> f == fluid);
        }

        /** Outside access. Default BOTH; infinite tanks default to OUTPUT. */
        public Builder io(Io io) {
            this.io = io;
            return this;
        }

        /** Amount (and capacity) an infinite tank reports to pipes and gauges. Default 1000 mB. */
        public Builder reported(int mb) {
            this.reportedAmount = mb;
            return this;
        }

        public MachineTank build() {
            return new MachineTank(this);
        }
    }
}
