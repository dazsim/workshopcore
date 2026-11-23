package com.workshopcraft.workshopcore.machine;

/** What a machine does when fed above its working voltage. */
public enum Overvoltage {
    /** Blows up, see {@link Voltage#blow}. The default. */
    BLOW,
    /** Takes nothing and stops, showing {@link MachineMenuData#overvoltage} until the supply drops. */
    REFUSE
}
