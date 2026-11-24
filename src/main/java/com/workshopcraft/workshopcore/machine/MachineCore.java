package com.workshopcraft.workshopcore.machine;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/**
 * The part that decides which machine a chassis becomes. Register with {@link Assembly#registerCore}. The id's
 * path is the chassis "core" block state value.
 */
public final class MachineCore {
    private final Identifier id;
    private final Supplier<? extends Block> machine;
    private final int upgradeSlots;
    private final Drive defaultDrive;
    private final Predicate<MachineUpgrade> accepts;
    private final Predicate<PowerPart> acceptsPower;
    private final UpgradeRule refusal;
    private final Voltage voltage;
    private final Overvoltage overvoltage;
    private final MachineExtras extras;
    private final boolean keepEnergy;

    private MachineCore(Builder b) {
        this.id = b.id;
        this.machine = b.machine;
        this.upgradeSlots = b.upgradeSlots;
        this.defaultDrive = b.defaultDrive;
        this.accepts = b.accepts;
        this.acceptsPower = b.acceptsPower;
        this.refusal = b.refusal;
        this.voltage = b.voltage;
        this.overvoltage = b.overvoltage;
        this.extras = b.extras;
        this.keepEnergy = b.keepEnergy;
    }

    public static Builder builder(Identifier id, Supplier<? extends Block> machine) {
        return new Builder(id, machine);
    }

    public Identifier id() {
        return id;
    }

    /** The chassis "core" block state value. */
    public String name() {
        return id.getPath();
    }

    public Block machine() {
        return machine.get();
    }

    public int upgradeSlots() {
        return upgradeSlots;
    }

    /** Drive for a finished machine with no power part saved, e.g. one from an older save or placed in creative. */
    public Drive defaultDrive() {
        return defaultDrive;
    }

    public boolean accepts(MachineUpgrade upgrade) {
        return accepts.test(upgrade);
    }

    /** True if the part passes {@link Builder#acceptsPower} and its voltage is at or below this core's rating. */
    public boolean acceptsPower(PowerPart part) {
        return part.voltage().fits(voltage) && acceptsPower.test(part);
    }

    /** A translation key if this core refuses the upgrade, after Core's own checks; null if it fits. */
    public String refusal(List<MachineUpgrade> fitted, MachineUpgrade candidate) {
        return refusal == null ? null : refusal.refuse(this, fitted, candidate);
    }

    /** The highest voltage this core supports. Power parts above it are refused. Default LV, never NONE. */
    public Voltage voltage() {
        return voltage;
    }

    /**
     * What happens above the working voltage. A core that called {@link Builder#overvoltage} keeps that value;
     * otherwise this follows {@link CoreConfig#overvoltage()}.
     */
    public Overvoltage overvoltage() {
        return overvoltage != null ? overvoltage : CoreConfig.overvoltage();
    }

    /** Extra data moved between chassis and machine, or null. */
    public boolean keepEnergyOnDisassemble() {
        return keepEnergy;
    }

    public MachineExtras extras() {
        return extras;
    }

    @FunctionalInterface
    public interface UpgradeRule {
        String refuse(MachineCore core, List<MachineUpgrade> fitted, MachineUpgrade candidate);
    }

    public static final class Builder {
        private final Identifier id;
        private final Supplier<? extends Block> machine;
        private int upgradeSlots = 2;
        private Drive defaultDrive = Drives.ENERGY;
        private Predicate<MachineUpgrade> accepts = u -> true;
        private Predicate<PowerPart> acceptsPower = p -> true;
        private UpgradeRule refusal;
        private Voltage voltage = Voltage.LV;
        private Overvoltage overvoltage;
        private MachineExtras extras;
        private boolean keepEnergy;

        private Builder(Identifier id, Supplier<? extends Block> machine) {
            this.id = id;
            this.machine = machine;
        }

        public Builder upgradeSlots(int n) {
            this.upgradeSlots = n;
            return this;
        }

        public Builder defaultDrive(Drive drive) {
            this.defaultDrive = drive;
            return this;
        }

        public Builder accepts(Predicate<MachineUpgrade> accepts) {
            this.accepts = accepts;
            return this;
        }

        /** Which power parts fit this core. Default: all. */
        public Builder acceptsPower(Predicate<PowerPart> acceptsPower) {
            this.acceptsPower = acceptsPower;
            return this;
        }

        /** Extra upgrade rules returning your own translation keys, e.g. Simple Machines' module rules. */
        public Builder upgradeRule(UpgradeRule rule) {
            this.refusal = rule;
            return this;
        }

        /** The highest voltage the machine supports: LV (default), MV or HV. NONE is refused. */
        public Builder voltage(Voltage voltage) {
            if (voltage == null || voltage == Voltage.NONE) throw new IllegalArgumentException("MachineCore " + id + ": voltage must be LV, MV or HV");
            this.voltage = voltage;
            return this;
        }

        /**
         * What happens above the working voltage: BLOW or REFUSE. If this is not called, the machine follows
         * {@link CoreConfig#overvoltage()} (BLOW unless the server config says REFUSE).
         */
        public Builder overvoltage(Overvoltage overvoltage) {
            if (overvoltage == null) throw new IllegalArgumentException("MachineCore " + id + ": overvoltage must be BLOW or REFUSE");
            this.overvoltage = overvoltage;
            return this;
        }

        public Builder extras(MachineExtras extras) {
            this.extras = extras;
            return this;
        }

        /** Disassembly keeps the stored energy in the chassis and gives it back when finished again. Off: Simple Machines' rule. */
        public Builder keepEnergyOnDisassemble() {
            this.keepEnergy = true;
            return this;
        }

        public MachineCore build() {
            return new MachineCore(this);
        }
    }
}
