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

    /** How Core judges energy from other mods' cables, which carries no voltage. Given the FE offered this tick. */
    @FunctionalInterface
    public interface Foreign {
        Voltage of(int offeredThisTick);
    }

    /** Foreign energy always counts as LV (Simple Machines' rule today). */
    public static final Foreign FOREIGN_LV = offered -> LV;
    /** Foreign energy counts by the FE offered in one tick: up to 1000 LV, up to 8000 MV, more HV. */
    public static final Foreign FOREIGN_BY_RATE = Voltage::ofRate;

    /** Whether {@link #blow} breaks terrain. Default no; Simple Machines installs its config here. */
    public static BiPredicate<ServerLevel, BlockPos> breaksTerrain = (level, pos) -> false;
    /** The switch for foreign energy. Default {@link #FOREIGN_LV}; {@link #FOREIGN_BY_RATE} is the threshold mode. */
    public static Foreign foreignTier = FOREIGN_LV;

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

    /** Removes the block at pos and explodes there with power 2. */
    public static void blow(ServerLevel level, BlockPos pos) {
        final boolean terrain = breaksTerrain.test(level, pos);
        level.removeBlock(pos, false);
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2.0f,
                terrain ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
    }
}
