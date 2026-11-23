package com.workshopcraft.workshopcore.machine;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Menu sync for fluid tanks, separate from {@link MachineMenuData}: {@link #SLOTS} values per tank (fluid, amount
 * and capacity, the numbers split into 16 bit halves). Add {@link #of} to the menu on the server and a
 * SimpleContainerData({@link #count}) on the client, then read with the static helpers.
 */
public final class TankMenuData implements ContainerData {
    public static final int FLUID = 0, AMOUNT_LO = 1, AMOUNT_HI = 2, CAPACITY_LO = 3, CAPACITY_HI = 4;
    public static final int SLOTS = 5;

    private final FluidAccess access;

    private TankMenuData(FluidAccess access) {
        this.access = access;
    }

    /** Server side data for every tank of access. */
    public static TankMenuData of(FluidAccess access) {
        return new TankMenuData(access);
    }

    /** Data slots needed for this many tanks. */
    public static int count(int tanks) {
        return tanks * SLOTS;
    }

    @Override
    public int get(int i) {
        final int tank = i / SLOTS;
        if (tank >= access.tanks()) return 0;
        return switch (i % SLOTS) {
            case FLUID -> {
                final Fluid f = access.fluid(tank);
                yield f == Fluids.EMPTY ? 0 : BuiltInRegistries.FLUID.getId(f);
            }
            case AMOUNT_LO -> access.amount(tank) & 0xFFFF;
            case AMOUNT_HI -> access.amount(tank) >>> 16;
            case CAPACITY_LO -> access.capacity(tank) & 0xFFFF;
            default -> access.capacity(tank) >>> 16;
        };
    }

    @Override
    public void set(int i, int v) {
    }

    @Override
    public int getCount() {
        return count(access.tanks());
    }

    public static Fluid fluid(ContainerData d, int tank) {
        final int id = d.get(tank * SLOTS + FLUID) & 0xFFFF;
        if (id == 0) return Fluids.EMPTY;
        final Fluid f = BuiltInRegistries.FLUID.byId(id);
        return f == null ? Fluids.EMPTY : f;
    }

    public static int amount(ContainerData d, int tank) {
        return (d.get(tank * SLOTS + AMOUNT_LO) & 0xFFFF) | (d.get(tank * SLOTS + AMOUNT_HI) & 0xFFFF) << 16;
    }

    public static int capacity(ContainerData d, int tank) {
        return (d.get(tank * SLOTS + CAPACITY_LO) & 0xFFFF) | (d.get(tank * SLOTS + CAPACITY_HI) & 0xFFFF) << 16;
    }

    /** Fill 0..1. */
    public static float fill(ContainerData d, int tank) {
        final int cap = capacity(d, tank);
        return cap <= 0 ? 0 : Math.min(1f, (float) amount(d, tank) / cap);
    }
}
