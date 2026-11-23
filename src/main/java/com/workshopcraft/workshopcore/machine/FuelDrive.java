package com.workshopcraft.workshopcore.machine;

import java.util.function.BiPredicate;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * A drive that burns furnace fuel from the machine's {@link MachineBlockEntity#fuelSlot()}. Built with
 * {@code FuelDrive.builder().burn(Burn.VANILLA).burnPercent(66).solidOnly().register(id)}. Only the drive decides
 * what goes in the fuel slot.
 */
public final class FuelDrive implements Drive {
    /** When fuel burns. */
    public enum Burn {
        /** Lights when there is work, then burns on every tick until spent, like a furnace (Simple Machines' alloy furnace). */
        VANILLA,
        /** Burns one tick per work step only, so an idle machine keeps its fuel. Core's default. */
        WHILE_WORKING,
        /** Like WHILE_WORKING, but refuses to step while the energy buffer is full (Simple Machines' generator). */
        UNTIL_FULL
    }

    private final Burn burn;
    private final int percent;
    private final BiPredicate<MachineBlockEntity, ItemStack> accepts;
    private final boolean solid;

    private FuelDrive(Builder b) {
        this.burn = b.burn;
        this.percent = b.percent;
        this.accepts = b.accepts;
        this.solid = b.solid;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Burn burn() {
        return burn;
    }

    public int burnPercent() {
        return percent;
    }

    @Override
    public boolean tryStep(MachineBlockEntity m, int cost) {
        if (burn == Burn.UNTIL_FULL && m.energy().capacity > 0 && m.energy().energy >= m.energy().capacity) return false;
        if (m.driveTicks <= 0 && !light(m)) return false;
        m.driveTicks--;
        return true;
    }

    private boolean light(MachineBlockEntity m) {
        final int slot = m.fuelSlot();
        if (slot < 0 || !(m.getLevel() instanceof ServerLevel level)) return false;
        final ItemStack fuel = m.getItem(slot);
        if (fuel.isEmpty() || !accepts.test(m, fuel)) return false;
        final int ticks = (int) ((long) Fuels.burnTime(level, fuel, m) * percent / 100);
        if (ticks <= 0) return false;
        m.setItem(slot, Fuels.consume(fuel));
        m.driveTicks = ticks;
        m.driveTotal = ticks;
        m.setChanged();
        return true;
    }

    @Override
    public void tick(MachineBlockEntity m, boolean worked) {
        if (burn == Burn.VANILLA && !worked && m.driveTicks > 0) {
            m.driveTicks--;
            m.setChanged();
        }
    }

    @Override
    public boolean lit(MachineBlockEntity m) {
        return burn == Burn.VANILLA && m.driveTicks > 0;
    }

    @Override
    public boolean acceptsFuel(MachineBlockEntity m, ItemStack stack) {
        return accepts.test(m, stack);
    }

    /** Solid only after {@link Builder#solidOnly()}, else any fuel. A custom {@link Builder#accepts} filter shows as any fuel on the client. */
    @Override
    public int menuFuel(MachineBlockEntity m) {
        return solid ? MachineMenuData.FUEL_SOLID : MachineMenuData.FUEL_ANY;
    }

    @Override
    public int gauge(MachineBlockEntity m) {
        return m.driveTotal <= 0 ? 0 : Math.min(1000, m.driveTicks * 1000 / m.driveTotal);
    }

    public static final class Builder {
        private Burn burn = Burn.WHILE_WORKING;
        private int percent = 100;
        private BiPredicate<MachineBlockEntity, ItemStack> accepts = (m, s) -> Fuels.isFuel(m.getLevel(), s);
        private boolean solid;

        private Builder() {
        }

        public Builder burn(Burn burn) {
            this.burn = burn;
            return this;
        }

        /** Burn time as a percent of the furnace value. Simple Machines' fuel machines use 66 (2/3). */
        public Builder burnPercent(int percent) {
            this.percent = Math.max(1, percent);
            return this;
        }

        /** What the fuel slot takes. Default: any furnace fuel. */
        public Builder accepts(BiPredicate<MachineBlockEntity, ItemStack> accepts) {
            this.accepts = accepts;
            this.solid = false;
            return this;
        }

        /** Solid fuel only: no buckets or items that leave a remainder ({@link Fuels#isSolid}). */
        public Builder solidOnly() {
            this.accepts = (m, s) -> Fuels.isSolid(m.getLevel(), s);
            this.solid = true;
            return this;
        }

        public FuelDrive build() {
            return new FuelDrive(this);
        }

        /** Builds and registers under id, so a saved power part or upgrade can name it. */
        public FuelDrive register(Identifier id) {
            final FuelDrive d = build();
            Drives.register(id, d);
            return d;
        }
    }
}
