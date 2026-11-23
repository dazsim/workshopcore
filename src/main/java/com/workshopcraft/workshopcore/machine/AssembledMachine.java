package com.workshopcraft.workshopcore.machine;

import net.minecraft.world.entity.player.Player;

/**
 * For a machine block entity that does not extend {@link MachineBlockEntity} (one not yet ported to Core) but is
 * built on a Core chassis. When the screwdriver finishes the chassis, Core places the core's machine block and, if
 * its block entity implements this, calls {@link #fromChassis} with the parts. {@link MachineBlockEntity} machines
 * get their parts automatically and do not need it.
 */
public interface AssembledMachine {
    /**
     * Takes the parts. chassis is the old chassis block entity, already removed from the level, so its
     * {@link ChassisBlockEntity#extraData()} can still be read. player is the one who finished it, or null.
     */
    void fromChassis(MachineParts parts, ChassisBlockEntity chassis, Player player);
}
