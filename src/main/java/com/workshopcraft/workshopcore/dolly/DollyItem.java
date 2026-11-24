package com.workshopcraft.workshopcore.dolly;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Sneak-use to pick up a tagged block; use to place it. One stack, no slowness. */
public final class DollyItem extends Item {
    public DollyItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        final ItemStack stack = ctx.getItemInHand();
        Dollies.migrate(stack);
        final Player player = ctx.getPlayer();
        if (player == null || player.isSpectator()) return InteractionResult.PASS;
        final boolean loaded = Dollies.carried(stack).isPresent();
        final boolean ok;
        if (loaded) {
            ok = DollyCapture.place(ctx);
        } else if (player.isShiftKeyDown()) {
            if (!ctx.getLevel().getBlockState(ctx.getClickedPos()).is(Dollies.CARRYABLE)) return InteractionResult.PASS;
            ok = DollyCapture.pickUp(ctx);
        } else {
            return InteractionResult.PASS;
        }
        if (!ok) return InteractionResult.FAIL;
        return success(ctx.getLevel());
    }

    //? if >=26.1 {
    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity owner, net.minecraft.world.entity.EquipmentSlot slot) {
        Dollies.migrate(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
        Dollies.migrate(stack);
        tooltip(stack).ifPresent(tooltip);
    }
    //?} else if >=1.20.5 {
    /*@Override
    public void inventoryTick(ItemStack stack, Level level, Entity owner, int slotId, boolean selected) {
        if (!level.isClientSide()) Dollies.migrate(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
        Dollies.migrate(stack);
        tooltip(stack).ifPresent(tooltip::add);
    }*/
    //?} else {
    /*@Override
    public void inventoryTick(ItemStack stack, Level level, Entity owner, int slotId, boolean selected) {
        if (!level.isClientSide()) Dollies.migrate(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, java.util.List<Component> tooltip, TooltipFlag flag) {
        Dollies.migrate(stack);
        tooltip(stack).ifPresent(tooltip::add);
    }*/
    //?}

    private static Optional<Component> tooltip(ItemStack stack) {
        return Dollies.carried(stack).map(c -> Component.translatable("tooltip.workshopcore.dolly.carried", Component.translatable(c.block().getDescriptionId())));
    }

    private static InteractionResult success(Level level) {
        //? if >=26.1 {
        return InteractionResult.SUCCESS;
        //?} else {
        /*return InteractionResult.sidedSuccess(level.isClientSide());*/
        //?}
    }
}
