package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.screwdriver.ScrewdriverContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * A machine's own click actions, run before Core's defaults. Add with {@link MachineBlock.Builder#interaction}; they
 * run in the order added and the first that returns true wins. Server side only.
 */
public interface MachineInteraction {
    /** Use with an item in hand (not a screwdriver). */
    default boolean useItem(MachineBlockEntity machine, Player player, InteractionHand hand, ItemStack stack) {
        return false;
    }

    /** Empty hand while sneaking, before the menu opens. */
    default boolean sneakEmptyHand(MachineBlockEntity machine, Player player) {
        return false;
    }

    /** Screwdriver without sneaking, before the private and output toggles. */
    default boolean screwdriver(MachineBlockEntity machine, ScrewdriverContext ctx) {
        return false;
    }
}
