package com.workshopcraft.workshopcore.machine;

import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Shared voltage tiers. {@link #rate()} is the most FE per tick a tier carries. Every machine is rated LV or higher;
 * NONE is only for parts that carry no energy (it is refused as a {@link MachineCore} rating).
 */
public enum Voltage {
    NONE(-1, 0),
    LV(0, 1000),
    MV(1, 8000),
    HV(2, 64000);

    /**
     * How Core judges energy from other mods' cables, which carries no voltage. Given the average FE offered per tick
     * on one side over the last {@link CoreConfig#foreignWindowSeconds}.
     */
    @FunctionalInterface
    public interface Foreign {
        Voltage of(int averagePerTick);
    }

    /** Foreign energy always counts as LV (Simple Machines' old rule). */
    public static final Foreign FOREIGN_LV = average -> LV;
    /** The default: by average FE/t with {@link CoreConfig#foreignHeadroomPercent} headroom (1250 LV, 10000 MV, more HV at 25%). */
    public static final Foreign FOREIGN_BY_RATE = Voltage::ofAverage;

    /** Whether {@link #blow} breaks terrain. Default no; Simple Machines installs its config here. */
    public static BiPredicate<ServerLevel, BlockPos> breaksTerrain = (level, pos) -> false;
    /** The switch for foreign energy. Default {@link #FOREIGN_BY_RATE}; {@link #FOREIGN_LV} counts everything as LV. */
    public static Foreign foreignTier = FOREIGN_BY_RATE;

    private final int tier;
    private final int rate;

    Voltage(int tier, int rate) {
        this.tier = tier;
        this.rate = rate;
    }

    public int tier() {
        return tier;
    }

    public int rate() {
        return rate;
    }

    /** True if this level fits a machine or part rated r. NONE fits anything. */
    public boolean fits(Voltage r) {
        return tier <= r.tier;
    }

    public static Voltage ofTier(int tier) {
        for (Voltage v : values()) if (v.tier == tier) return v;
        return tier > HV.tier ? HV : NONE;
    }

    /** The lowest level whose rate carries fePerTick: up to 1000 LV, up to 8000 MV, more HV. */
    public static Voltage ofRate(int fePerTick) {
        if (fePerTick <= LV.rate) return LV;
        return fePerTick <= MV.rate ? MV : HV;
    }

    /** Like {@link #ofRate} with {@link CoreConfig#foreignHeadroomPercent} added to each limit. */
    public static Voltage ofAverage(int averagePerTick) {
        final long h = 100L + CoreConfig.foreignHeadroomPercent;
        if (averagePerTick * 100L <= LV.rate * h) return LV;
        return averagePerTick * 100L <= MV.rate * h ? MV : HV;
    }

    /** Removes the block at pos and explodes there with power 2. */
    public static void blow(ServerLevel level, BlockPos pos) {
        final boolean terrain = breaksTerrain.test(level, pos);
        level.removeBlock(pos, false);
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2.0f,
                terrain ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
    }
}
