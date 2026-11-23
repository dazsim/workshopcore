package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.compat.ValueInput;
import com.workshopcraft.workshopcore.compat.ValueOutput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** Plain energy store. Loaders expose it as FE (NeoForge, Forge) or Team Reborn Energy (Fabric). No cables. */
public class EnergyBuffer {
    @FunctionalInterface
    public interface Pusher {
        int push(ServerLevel level, BlockPos pos, Direction side, int amount);
    }

    @FunctionalInterface
    public interface Lookup {
        boolean has(Level level, BlockPos pos, Direction side);
    }

    @FunctionalInterface
    public interface Probe {
        /** How much of amount the store at pos would take on side, without taking it. */
        int accepts(Level level, BlockPos pos, Direction side, int amount);
    }

    /** Simulated insert into the energy store at pos, seen from side. Installed by the loader. */
    public static Probe probe = (level, pos, side, amount) -> 0;
    /** Inserts into the energy store at pos, seen from side. Installed by the loader. */
    public static Pusher pusher = (level, pos, side, amount) -> 0;
    /** True if pos has an energy store on side. Installed by the loader. */
    public static Lookup lookup = (level, pos, side) -> false;

    public int capacity;
    public int maxIn;
    public int maxOut;
    public int energy;
    private final Runnable onChange;
    private int next;

    public EnergyBuffer(int capacity, int maxIn, int maxOut, Runnable onChange) {
        this.capacity = capacity;
        this.maxIn = maxIn;
        this.maxOut = maxOut;
        this.onChange = onChange == null ? () -> { } : onChange;
    }

    public void changed() {
        onChange.run();
    }

    public int receive(int amount, boolean simulate) {
        final int n = Math.max(0, Math.min(capacity - energy, Math.min(amount, maxIn)));
        if (n > 0 && !simulate) {
            energy += n;
            changed();
        }
        return n;
    }

    public int extract(int amount, boolean simulate) {
        final int n = Math.max(0, Math.min(energy, Math.min(amount, maxOut)));
        if (n > 0 && !simulate) {
            energy -= n;
            changed();
        }
        return n;
    }

    /** Uses energy internally, ignoring maxOut. Returns false and uses nothing if there is not enough. */
    public boolean use(int amount) {
        if (amount <= 0) return true;
        if (energy < amount) return false;
        energy -= amount;
        changed();
        return true;
    }

    public int pushTo(ServerLevel level, BlockPos pos, Direction side) {
        final int offer = Math.min(energy, maxOut);
        if (offer <= 0) return 0;
        final int n = pusher.push(level, pos.relative(side), side.getOpposite(), offer);
        if (n > 0) {
            energy -= Math.min(n, energy);
            changed();
        }
        return n;
    }

    /** Shares energy evenly between the neighbours that can take it; the one that gets any remainder moves on each call. */
    public int pushToNeighbours(ServerLevel level, BlockPos pos) {
        final int first = Math.min(energy, maxOut);
        if (first <= 0) return 0;
        final Direction[] takers = new Direction[6];
        int n = 0;
        for (Direction d : Direction.values()) if (probe.accepts(level, pos.relative(d), d.getOpposite(), first) > 0) takers[n++] = d;
        if (n == 0) return 0;
        final int start = Math.floorMod(next, n);
        next = start + 1;
        int total = 0;
        for (int k = 0; k < n && energy > 0; k++) {
            final Direction d = takers[(start + k) % n];
            final int left = n - k;
            final int offer = Math.min(maxOut, (energy + left - 1) / left);
            final int got = pusher.push(level, pos.relative(d), d.getOpposite(), offer);
            if (got > 0) {
                energy -= Math.min(got, energy);
                total += got;
            }
        }
        if (total > 0) changed();
        return total;
    }

    public int permille() {
        return capacity <= 0 ? 0 : (int) (1000L * energy / capacity);
    }

    public void load(ValueInput in, String key) {
        energy = Math.min(capacity, Math.max(0, in.getIntOr(key, 0)));
    }

    public void save(ValueOutput out, String key) {
        out.putInt(key, energy);
    }
}
