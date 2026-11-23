package com.workshopcraft.workshopcore.machine;

import net.minecraft.resources.Identifier;

/**
 * A part fitted after the control board. Register with {@link Assembly#registerUpgrade}. Effects stack the Simple
 * Machines way: each extra half step adds half a work step per tick, storageAdd and intakeAdd add to the energy
 * multipliers (capacity = base * tier storage * (1 + storageAdd sum)), and capacityFloor sets a minimum capacity.
 * Duplicates are allowed unless {@link Builder#unique()}.
 */
public final class MachineUpgrade {
    private final Identifier id;
    private final int extraHalfSteps;
    private final double storageAdd;
    private final double intakeAdd;
    private final int capacityFloor;
    private final Drive drive;
    private final boolean unique;

    private MachineUpgrade(Builder b) {
        this.id = b.id;
        this.extraHalfSteps = b.extraHalfSteps;
        this.storageAdd = b.storageAdd;
        this.intakeAdd = b.intakeAdd;
        this.capacityFloor = b.capacityFloor;
        this.drive = b.drive;
        this.unique = b.unique;
    }

    public static Builder builder(Identifier id) {
        return new Builder(id);
    }

    public Identifier id() {
        return id;
    }

    public int extraHalfSteps() {
        return extraHalfSteps;
    }

    public double storageAdd() {
        return storageAdd;
    }

    public double intakeAdd() {
        return intakeAdd;
    }

    public int capacityFloor() {
        return capacityFloor;
    }

    /** The drive this upgrade fits, or null. A machine takes one drive upgrade. */
    public Drive drive() {
        return drive;
    }

    /** Only one of this upgrade per machine. Drive upgrades are always unique. */
    public boolean unique() {
        return unique || drive != null;
    }

    public static final class Builder {
        private final Identifier id;
        private int extraHalfSteps;
        private double storageAdd;
        private double intakeAdd;
        private int capacityFloor;
        private Drive drive;
        private boolean unique;

        private Builder(Identifier id) {
            this.id = id;
        }

        /** Half work steps added per tick. Simple Machines' overclocker is 1. */
        public Builder extraHalfSteps(int n) {
            this.extraHalfSteps = n;
            return this;
        }

        /** Added to the capacity multiplier. Simple Machines' capacitor is 1.0, doubling the base. */
        public Builder storageAdd(double add) {
            this.storageAdd = add;
            return this;
        }

        /** Added to the intake multiplier. Simple Machines' overclocker is 0.5. */
        public Builder intakeAdd(double add) {
            this.intakeAdd = add;
            return this;
        }

        /** Minimum energy capacity with this upgrade, so it works on cores with 0 base capacity. */
        public Builder capacityFloor(int fe) {
            this.capacityFloor = fe;
            return this;
        }

        public Builder drive(Drive drive) {
            this.drive = drive;
            return this;
        }

        public Builder unique() {
            this.unique = true;
            return this;
        }

        public MachineUpgrade build() {
            return new MachineUpgrade(this);
        }
    }
}
