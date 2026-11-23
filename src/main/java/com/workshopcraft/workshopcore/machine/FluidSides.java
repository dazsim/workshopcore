package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.compat.ValueInput;
import com.workshopcraft.workshopcore.compat.ValueOutput;
import net.minecraft.core.Direction;

/**
 * Per-side fluid rules, separate from the item side config: which sides pipes may fill, which they may drain, and
 * which the machine pushes its output tanks out of. Default: fill and drain on all six sides, push on none.
 */
public final class FluidSides {
    public static final int ALL = 63;
    private static final int DEFAULT = ALL | ALL << 6;

    private int fill = ALL;
    private int drain = ALL;
    private int push;
    private Runnable listener = () -> { };

    public FluidSides listen(Runnable listener) {
        this.listener = listener == null ? () -> { } : listener;
        return this;
    }

    /** Side null (an unsided query) follows "any side". */
    public boolean fills(Direction side) {
        return side == null ? fill != 0 : (fill & bit(side)) != 0;
    }

    public boolean drains(Direction side) {
        return side == null ? drain != 0 : (drain & bit(side)) != 0;
    }

    public boolean pushes(Direction side) {
        return side != null && (push & bit(side)) != 0;
    }

    public int fillMask() {
        return fill;
    }

    public int drainMask() {
        return drain;
    }

    public int pushMask() {
        return push;
    }

    /** Sets the three six-bit masks (bit = Direction ordinal). */
    public void set(int fillMask, int drainMask, int pushMask) {
        fill = fillMask & ALL;
        drain = drainMask & ALL;
        push = pushMask & ALL;
        listener.run();
    }

    public void setFill(Direction side, boolean on) {
        set(on ? fill | bit(side) : fill & ~bit(side), drain, push);
    }

    public void setDrain(Direction side, boolean on) {
        set(fill, on ? drain | bit(side) : drain & ~bit(side), push);
    }

    public void setPush(Direction side, boolean on) {
        set(fill, drain, on ? push | bit(side) : push & ~bit(side));
    }

    /** access as seen from side, or null when that side neither fills nor drains. */
    public FluidAccess on(FluidAccess access, Direction side) {
        if (access == null) return null;
        final boolean f = fills(side), d = drains(side);
        if (!f && !d) return null;
        return access.limit(f, d);
    }

    public int packed() {
        return fill | drain << 6 | push << 12;
    }

    public void unpack(int v) {
        fill = v & ALL;
        drain = v >> 6 & ALL;
        push = v >> 12 & ALL;
    }

    /** Saved only when not the default. */
    public void save(ValueOutput out, String key) {
        if (packed() != DEFAULT) out.putInt(key, packed());
        else out.discard(key);
    }

    public void load(ValueInput in, String key) {
        unpack(in.getIntOr(key, DEFAULT));
    }

    private static int bit(Direction side) {
        return 1 << side.ordinal();
    }
}
