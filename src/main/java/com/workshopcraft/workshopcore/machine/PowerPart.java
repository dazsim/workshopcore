package com.workshopcraft.workshopcore.machine;

import net.minecraft.resources.Identifier;

/**
 * The part fitted at the power stage. It is the machine's drive: energy couplings, a gearbox for cranking, an
 * engine for fuel. Register with {@link PowerParts#register}; the id is the item id.
 */
public final class PowerPart {
    private final Identifier id;
    private final Drive drive;
    private final Voltage voltage;
    private final int intake;
    private final int capacityFloor;

    private PowerPart(Builder b) {
        this.id = b.id;
        this.drive = b.drive;
        this.voltage = b.voltage;
        this.intake = b.intake;
        this.capacityFloor = b.capacityFloor;
    }

    public static Builder builder(Identifier id) {
        return new Builder(id);
    }

    public Identifier id() {
        return id;
    }

    public Drive drive() {
        return drive;
    }

    public Voltage voltage() {
        return voltage;
    }

    /** Most FE per tick the machine takes in with this part, 0 to keep the machine's own limit. */
    public int intake() {
        return intake;
    }

    /** Smallest energy capacity the machine gets with this part, so it works on cores with no buffer. */
    public int capacityFloor() {
        return capacityFloor;
    }

    public static final class Builder {
        private final Identifier id;
        private Drive drive = Drives.ENERGY;
        private Voltage voltage = Voltage.NONE;
        private int intake;
        private int capacityFloor;

        private Builder(Identifier id) {
            this.id = id;
        }

        public Builder drive(Drive drive) {
            this.drive = drive;
            return this;
        }

        public Builder voltage(Voltage voltage) {
            this.voltage = voltage;
            return this;
        }

        public Builder intake(int fePerTick) {
            this.intake = fePerTick;
            return this;
        }

        public Builder capacityFloor(int fe) {
            this.capacityFloor = fe;
            return this;
        }

        public PowerPart build() {
            return new PowerPart(this);
        }
    }
}
