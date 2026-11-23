package com.workshopcraft.workshopcore.machine;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What powers a machine. Built in: {@link Drives#CRANK}, {@link Drives#FUEL}, {@link Drives#ENERGY}; more fuel drives with {@link FuelDrive#builder()}. Register yours with {@link Drives#register}. */
public interface Drive {
    /** One work step costing cost FE (energy drives). Return true if the step may run. Server side only. */
    boolean tryStep(MachineBlockEntity machine, int cost);

    /** Fill level 0..1000 for menus: crank wind, fuel left or stored energy. */
    default int gauge(MachineBlockEntity machine) {
        return 0;
    }

    /** True if this drive runs on the machine's EnergyBuffer. Only then do loaders expose energy. */
    default boolean usesEnergy() {
        return false;
    }

    /** True if this stack can go in the machine's fuel slot. */
    default boolean acceptsFuel(MachineBlockEntity machine, ItemStack stack) {
        return false;
    }

    /**
     * What the fuel slot takes, for client menus that cannot ask {@link #acceptsFuel}: {@link MachineMenuData#FUEL_NONE},
     * {@link MachineMenuData#FUEL_ANY} or {@link MachineMenuData#FUEL_SOLID}. Sent in {@link MachineMenuData#INFO}.
     */
    default int menuFuel(MachineBlockEntity machine) {
        return MachineMenuData.FUEL_NONE;
    }

    /** True if an empty hand works this drive (a crank) instead of opening the menu. */
    default boolean handlesEmptyHand() {
        return false;
    }

    /** Empty hand use. Return false if nothing happened, e.g. the crank is fully wound. */
    default boolean crank(MachineBlockEntity machine, Player player) {
        return false;
    }

    /** Called once per machine tick after the work steps; worked is true if any step ran. */
    default void tick(MachineBlockEntity machine, boolean worked) {
    }

    /** True to keep the machine lit without work, e.g. fuel that burns on once lit. */
    default boolean lit(MachineBlockEntity machine) {
        return false;
    }

    /** Voltage this drive takes when neither the power part nor the core names one. */
    default Voltage voltageRating() {
        return Voltage.NONE;
    }
}
