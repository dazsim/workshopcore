package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.machine.internal.CoreComponents;
//? if >=1.20.5 {
import net.minecraft.core.component.DataComponentType;
//?} else {
/*import com.workshopcraft.workshopcore.compat.component.DataComponentType;
*///?}

/**
 * The item component types a machine item carries when mined. Core's own set uses workshopcore ids; a mod with its
 * own saved items (Simple Machines) passes its own types. A null type is skipped. storageKey is the 1.20.1 NBT
 * compound name for these values, e.g. "SimpleMachines". fluids holds the tanks as "fluid_id@mB" per tank, comma
 * separated.
 */
public record MachineComponents(DataComponentType<Integer> energy, DataComponentType<String> worktop,
                                DataComponentType<String> upgrades, DataComponentType<String> drive,
                                DataComponentType<String> board, DataComponentType<String> panels,
                                DataComponentType<String> fluids, String storageKey) {
    public static final MachineComponents CORE = new MachineComponents(CoreComponents.ENERGY, CoreComponents.WORKTOP,
            CoreComponents.UPGRADES, CoreComponents.DRIVE, CoreComponents.BOARD, CoreComponents.PANELS, CoreComponents.FLUIDS,
            CoreComponents.STORAGE);

    /** Without a fluids type: tanks are not kept on the mined item. */
    public MachineComponents(DataComponentType<Integer> energy, DataComponentType<String> worktop, DataComponentType<String> upgrades,
                             DataComponentType<String> drive, DataComponentType<String> board, DataComponentType<String> panels, String storageKey) {
        this(energy, worktop, upgrades, drive, board, panels, null, storageKey);
    }

    /** Without a panels type: the panels come back as the finish's default (Simple Machines' items). */
    public MachineComponents(DataComponentType<Integer> energy, DataComponentType<String> worktop, DataComponentType<String> upgrades,
                             DataComponentType<String> drive, DataComponentType<String> board, String storageKey) {
        this(energy, worktop, upgrades, drive, board, null, null, storageKey);
    }
}
