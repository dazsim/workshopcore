package com.workshopcraft.workshopcore.machine;

import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Simple Machines' menu slots with exact values. FE is split into two 16 bit halves because menus sync shorts.
 * Add {@link MachineBlockEntity#menuData()} to the menu on the server and a SimpleContainerData(COUNT) on the client.
 */
public final class MachineMenuData implements ContainerData {
    public static final int PROGRESS = 0, TOTAL = 1, ENERGY_LO = 2, ENERGY_HI = 3, CAPACITY_LO = 4, CAPACITY_HI = 5, GAUGE = 6, MODE = 7, INFO = 8;
    public static final int COUNT = 9;
    /** {@link Drive#menuFuel} values. */
    public static final int FUEL_NONE = 0, FUEL_ANY = 1, FUEL_SOLID = 2;

    private final MachineBlockEntity m;

    MachineMenuData(MachineBlockEntity m) {
        this.m = m;
    }

    @Override
    public int get(int i) {
        return switch (i) {
            case PROGRESS -> m.progress;
            case TOTAL -> m.total;
            case ENERGY_LO -> m.energy().energy & 0xFFFF;
            case ENERGY_HI -> m.energy().energy >>> 16;
            case CAPACITY_LO -> m.energy().capacity & 0xFFFF;
            case CAPACITY_HI -> m.energy().capacity >>> 16;
            case GAUGE -> m.drive().gauge(m);
            case MODE -> m.menuMode();
            case INFO -> m.menuInfo();
            default -> 0;
        };
    }

    @Override
    public void set(int i, int v) {
    }

    @Override
    public int getCount() {
        return COUNT;
    }

    public static int energy(ContainerData d) {
        return (d.get(ENERGY_LO) & 0xFFFF) | (d.get(ENERGY_HI) & 0xFFFF) << 16;
    }

    public static int capacity(ContainerData d) {
        return (d.get(CAPACITY_LO) & 0xFFFF) | (d.get(CAPACITY_HI) & 0xFFFF) << 16;
    }

    /** Packed upgrade counts from {@link MachineBlockEntity#menuInfo()}. */
    public static int upgrades(ContainerData d) {
        return d.get(INFO) & 0xFF;
    }

    /** Voltage tier shown on the screen, -1 for none. */
    public static int voltage(ContainerData d) {
        return (d.get(INFO) >> 8 & 3) - 1;
    }

    public static boolean sendsOnly(ContainerData d) {
        return (d.get(INFO) & 1 << 10) != 0;
    }

    /** True while a REFUSE machine is fed above its voltage. */
    public static boolean overvoltage(ContainerData d) {
        return (d.get(INFO) & 1 << 13) != 0;
    }

    /** What the fuel slot takes: {@link #FUEL_NONE}, {@link #FUEL_ANY} or {@link #FUEL_SOLID}. */
    public static int fuel(ContainerData d) {
        return d.get(INFO) >> 11 & 3;
    }

    /**
     * Client-safe fuel slot check for {@code Slot.mayPlace}: false while the drive takes no fuel (a crank), so coal does
     * not flicker into the slot and bounce back. The server still filters with {@link Drive#acceptsFuel}.
     */
    public static boolean acceptsFuel(ContainerData d, Level level, ItemStack stack) {
        return switch (fuel(d)) {
            case FUEL_ANY -> Fuels.isFuel(level, stack);
            case FUEL_SOLID -> Fuels.isSolid(level, stack);
            default -> false;
        };
    }

    /** Progress 0..1. */
    public static float progress(ContainerData d) {
        final int total = d.get(TOTAL);
        return total <= 0 ? 0 : Math.min(1f, (float) d.get(PROGRESS) / total);
    }

    /** Drive gauge 0..1. */
    public static float gauge(ContainerData d) {
        return d.get(GAUGE) / 1000f;
    }
}
