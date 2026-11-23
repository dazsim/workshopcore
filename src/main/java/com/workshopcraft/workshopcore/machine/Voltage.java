package com.workshopcraft.workshopcore.machine;

import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** Shared voltage tiers. {@link #rate()} is the most FE per tick a tier carries. NONE means not rated. */
public enum Voltage {
    NONE(-1, 0),
    LV(0, 1000),
    MV(1, 8000),
    HV(2, 64000);

    /** Whether {@link #blow} breaks terrain. Default no; Simple Machines installs its config here. */
    public static BiPredicate<ServerLevel, BlockPos> breaksTerrain = (level, pos) -> false;
    /** Rating for energy-drive machines whose core and power part name none (D2). NONE keeps them unrated. */
    public static Voltage defaultRating = NONE;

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

    public static Voltage ofTier(int tier) {
        for (Voltage v : values()) if (v.tier == tier) return v;
        return tier > HV.tier ? HV : NONE;
    }

    /** Removes the block at pos and explodes there with power 2. */
    public static void blow(ServerLevel level, BlockPos pos) {
        final boolean terrain = breaksTerrain.test(level, pos);
        level.removeBlock(pos, false);
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2.0f,
                terrain ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
    }
}
