package com.workshopcraft.workshopcore.machine;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;

/** Part ids carried between a chassis and its machine. */
final class Parts {
    Identifier core;
    Identifier board;
    Identifier drive;
    Identifier worktop;
    Identifier panels;
    Identifier looseUpgrade;
    int energy;
    final List<Identifier> upgrades = new ArrayList<>();

    static Parts of(ChassisBlockEntity be) {
        final Parts p = new Parts();
        p.core = be.core;
        p.board = be.board;
        p.drive = be.drive;
        p.worktop = be.worktop;
        p.panels = be.panels;
        p.looseUpgrade = be.looseUpgrade;
        p.energy = be.energy;
        p.upgrades.addAll(be.upgrades);
        return p;
    }

    void applyTo(ChassisBlockEntity be) {
        be.core = core;
        be.board = board;
        be.drive = drive;
        be.worktop = worktop;
        be.panels = panels;
        be.looseUpgrade = looseUpgrade;
        be.energy = energy;
        be.upgrades.clear();
        be.upgrades.addAll(upgrades);
    }
}
