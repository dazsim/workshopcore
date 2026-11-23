package com.workshopcraft.workshopcore.machine;

import net.minecraft.world.item.ItemStack;

/**
 * Moves a mod's own data between a chassis and the machine it becomes. Register per core with
 * {@link MachineCore.Builder#extras}. {@link ChassisBlockEntity#extraData()} is a free compound for this.
 */
public interface MachineExtras {
    /** On finishing: from is the chassis that was just replaced, to the new machine. */
    void toMachine(ChassisBlockEntity from, MachineBlockEntity to);

    /** On disassembly: from is the machine that was just replaced, to the new chassis. */
    void toChassis(MachineBlockEntity from, ChassisBlockEntity to);

    /** When the core item goes on an empty chassis: copy data riding on it (Simple Machines' quarry drill). */
    default void fromCoreItem(ItemStack core, ChassisBlockEntity to) {
    }

    /** When the core comes off or drops: put that data back on the item. Core then clears {@link ChassisBlockEntity#extraData()}. */
    default void toCoreItem(ChassisBlockEntity from, ItemStack core) {
    }
}
