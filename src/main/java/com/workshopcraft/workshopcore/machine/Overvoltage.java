package com.workshopcraft.workshopcore.machine;

/** What a rated machine does when fed above its voltage. */
public enum Overvoltage {
    /** Takes the energy anyway. */
    IGNORE,
    /** Takes at most its own voltage's rate per tick. */
    CLAMP,
    /** Blows up, see {@link Voltage#blow}. */
    BLOW
}
