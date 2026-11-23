package com.workshopcraft.workshopcore.machine;

/**
 * Moves a mod's own data between a chassis and the machine it becomes. Register per core with
 * {@link MachineCore.Builder#extras}. {@link ChassisBlockEntity#extraData()} is a free compound for this.
 */
public interface MachineExtras {
    /** On finishing: from is the chassis that was just replaced, to the new machine. */
    void toMachine(ChassisBlockEntity from, MachineBlockEntity to);

    /** On disassembly: from is the machine that was just replaced, to the new chassis. */
    void toChassis(MachineBlockEntity from, ChassisBlockEntity to);
}
