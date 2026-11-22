package com.workshopcraft.workshopcore.machine;

/** Shared voltage tiers. {@link #rate()} is the most FE per tick a tier carries. NONE means not rated. */
public enum Voltage {
    NONE(-1, 0),
    LV(0, 1000),
    MV(1, 8000),
    HV(2, 64000);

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
}
