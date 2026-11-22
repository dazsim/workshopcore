package com.workshopcraft.workshopcore.machine;

/**
 * A chassis grade. The name is the machine's "tier" block state value. speed divides job time and storage
 * multiplies energy capacity and intake, e.g. SM steel is new ChassisTier("steel", 1.5, 2.0).
 */
public record ChassisTier(String name, double speed, double storage) {
    public static final ChassisTier BASIC = new ChassisTier("basic", 1.0, 1.0);

    public ChassisTier {
        if (!name.matches("[a-z0-9_]+")) throw new IllegalArgumentException("Bad tier name " + name);
        if (speed <= 0 || storage < 0) throw new IllegalArgumentException("Bad multipliers for tier " + name);
    }

    public static ChassisTier of(String name) {
        return new ChassisTier(name, 1.0, 1.0);
    }
}
