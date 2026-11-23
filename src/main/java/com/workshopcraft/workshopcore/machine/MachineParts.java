package com.workshopcraft.workshopcore.machine;

import java.util.List;
import net.minecraft.resources.Identifier;

/**
 * The parts a finished chassis hands to its machine: item ids of the core, control board, power part, worktop and
 * panels (any may be null), the fitted upgrades in order, and stored energy (0 unless the core keeps it).
 */
public record MachineParts(Identifier core, Identifier board, Identifier drive, Identifier worktop, Identifier panels, List<Identifier> upgrades, int energy) {
    public MachineParts {
        upgrades = List.copyOf(upgrades);
    }

    static MachineParts of(Parts p) {
        return new MachineParts(p.core, p.board, p.drive, p.worktop, p.panels, p.upgrades, p.energy);
    }
}
