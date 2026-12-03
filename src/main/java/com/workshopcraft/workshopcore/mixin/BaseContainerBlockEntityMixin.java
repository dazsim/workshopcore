package com.workshopcraft.workshopcore.mixin;

import com.workshopcraft.workshopcore.material.SaltRemainders;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BaseContainerBlockEntity.class)
public abstract class BaseContainerBlockEntityMixin {
    @Inject(method = "getItem", at = @At("HEAD"), cancellable = true)
    private void workshopcore$getRemainder(int slot, CallbackInfoReturnable<ItemStack> cir) {
        AbstractFurnaceBlockEntity furnace = furnace();
        if (furnace != null && slot == SaltRemainders.SLOT) cir.setReturnValue(SaltRemainders.get(furnace));
    }

    @Inject(method = "removeItem", at = @At("HEAD"), cancellable = true)
    private void workshopcore$removeRemainder(int slot, int amount, CallbackInfoReturnable<ItemStack> cir) {
        AbstractFurnaceBlockEntity furnace = furnace();
        if (furnace != null && slot == SaltRemainders.SLOT) cir.setReturnValue(SaltRemainders.remove(furnace, amount));
    }

    @Inject(method = "removeItemNoUpdate", at = @At("HEAD"), cancellable = true)
    private void workshopcore$takeRemainder(int slot, CallbackInfoReturnable<ItemStack> cir) {
        AbstractFurnaceBlockEntity furnace = furnace();
        if (furnace != null && slot == SaltRemainders.SLOT) {
            ItemStack taken = SaltRemainders.get(furnace).copy();
            SaltRemainders.set(furnace, ItemStack.EMPTY);
            cir.setReturnValue(taken);
        }
    }

    //? if neoforge && >=26.1 {
    @Inject(method = "setItem(ILnet/minecraft/world/item/ItemStack;Z)V", at = @At("HEAD"), cancellable = true)
    private void workshopcore$setRemainder(int slot, ItemStack stack, boolean insideTransaction, CallbackInfo ci) {
        AbstractFurnaceBlockEntity furnace = furnace();
        if (furnace != null && slot == SaltRemainders.SLOT) {
            SaltRemainders.set(furnace, stack);
            ci.cancel();
        }
    }
    //?} else if >=1.21 {
    /*@Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
    private void workshopcore$setRemainder(int slot, ItemStack stack, CallbackInfo ci) {
        AbstractFurnaceBlockEntity furnace = furnace();
        if (furnace != null && slot == SaltRemainders.SLOT) {
            SaltRemainders.set(furnace, stack);
            ci.cancel();
        }
    }
    *///?}

    private AbstractFurnaceBlockEntity furnace() {
        return (Object) this instanceof AbstractFurnaceBlockEntity furnace ? furnace : null;
    }
}
