package com.workshopcraft.workshopcore.machine;

import net.minecraft.world.inventory.ContainerData;

/**
 * Simple Machines' menu slots with exact values. FE is split into two 16 bit halves because menus sync shorts.
 * Add {@link MachineBlockEntity#menuData()} to the menu on the server and a SimpleContainerData(COUNT) on the client.
 */
public final class MachineMenuData implements ContainerData {
    public static final int PROGRESS = 0, TOTAL = 1, ENERGY_LO = 2, ENERGY_HI = 3, CAPACITY_LO = 4, CAPACITY_HI = 5, GAUGE = 6;
    public static final int COUNT = 7;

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
