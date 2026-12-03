package com.workshopcraft.workshopcore.mixin;

import com.workshopcraft.workshopcore.material.SaltRemainders;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FurnaceResultSlot.class)
public abstract class FurnaceResultSlotMixin {
    @Shadow
    @Final
    private Player player;

    @Shadow
    private int removeCount;

    @Inject(method = "checkTakeAchievements", at = @At("HEAD"))
    private void workshopcore$giveRemainder(ItemStack stack, CallbackInfo ci) {
        FurnaceResultSlot self = (FurnaceResultSlot) (Object) this;
        if (this.removeCount <= 0) return;
        if (self.container instanceof AbstractFurnaceBlockEntity furnace) {
            SaltRemainders.giveWithResult(furnace, this.player, this.removeCount);
        }
    }
}
