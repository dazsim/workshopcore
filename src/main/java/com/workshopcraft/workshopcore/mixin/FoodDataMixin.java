package com.workshopcraft.workshopcore.mixin;

import com.workshopcraft.workshopcore.radiation.Radiation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FoodData.class)
public abstract class FoodDataMixin {
    @Unique
    private Player workshopcore$player;

    //? if >=26.1 {
    @Inject(method = "tick", at = @At("HEAD"))
    private void workshopcore$capturePlayer(net.minecraft.server.level.ServerPlayer player, CallbackInfo ci) {
        this.workshopcore$player = player;
    }
    //?} else {
    /*@Inject(method = "tick", at = @At("HEAD"))
    private void workshopcore$capturePlayer(Player player, CallbackInfo ci) {
        this.workshopcore$player = player;
    }
    *///?}

    //? if >=26.1 {
    @ModifyArg(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;heal(F)V"),
            require = 2,
            expect = 2
    )
    //?} else {
    /*@ModifyArg(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;heal(F)V"),
            require = 2,
            expect = 2
    )
    *///?}
    private float workshopcore$scaleFoodRegen(float amount) {
        return Radiation.scaleFoodRegen(this.workshopcore$player, amount);
    }
}
