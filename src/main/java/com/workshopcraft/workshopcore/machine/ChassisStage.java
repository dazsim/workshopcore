package com.workshopcraft.workshopcore.machine;

/**
 * Assembly stages, saved as the chassis "step" block state. Odd stages hold a loose part that a screwdriver fixes.
 * Upgrades go on while the chassis is at {@link #UPGRADES}, one loose at a time, before the panels.
 */
public enum ChassisStage {
    FRAME("needs_assembly"),
    CORE_LOOSE("loose"),
    CORE_FIXED("needs_board"),
    BOARD_LOOSE("loose"),
    BOARD_FIXED("needs_power"),
    POWER_LOOSE("loose"),
    POWER_FIXED("needs_panels"),
    PANELS_LOOSE("loose"),
    PANELS_FIXED("needs_worktop"),
    WORKTOP_LOOSE("loose");

    public static final ChassisStage UPGRADES = POWER_FIXED;
    public static final int MAX_STEP = 9;
    private static final ChassisStage[] VALUES = values();

    private final String hint;

    ChassisStage(String hint) {
        this.hint = hint;
    }

    public int step() {
        return ordinal();
    }

    public boolean loose() {
        return (ordinal() & 1) == 1;
    }

    /** Translation key of the overlay hint shown when a click does nothing at this stage. */
    public String hint() {
        return "message.workshopcore.assembly." + hint;
    }

    public static ChassisStage of(int step) {
        return VALUES[Math.max(0, Math.min(MAX_STEP, step))];
    }
}
