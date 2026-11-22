package com.workshopcraft.workshopcore.machine.internal;

import java.util.function.Supplier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Hidden stand-in for an old item id on Fabric. Turns into its target when it sits in a player's inventory. */
public final class AliasItem extends Item {
    private final Supplier<Item> target;

    public AliasItem(Properties properties, Supplier<Item> target) {
        super(properties);
        this.target = target;
    }

    public ItemStack convert(ItemStack stack) {
        //? if >=1.21 {
        return stack.transmuteCopy(target.get());
        //?} else {
        /*ItemStack out = new ItemStack(target.get(), stack.getCount());
        if (stack.hasTag()) out.setTag(stack.getTag().copy());
        return out;*/
        //?}
    }

    //? if >=26.1 {
    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity owner, net.minecraft.world.entity.EquipmentSlot slot) {
        if (owner instanceof Player player) swap(player, stack);
    }
    //?} else {
    /*@Override
    public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level level, Entity owner, int slotId, boolean selected) {
        if (!level.isClientSide() && owner instanceof Player player) swap(player, stack);
    }
    *///?}

    private void swap(Player player, ItemStack stack) {
        final var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i) == stack) {
                inv.setItem(i, convert(stack));
                return;
            }
        }
    }
}
