package com.workshopcraft.workshopcore.mixin;

import com.workshopcraft.workshopcore.material.SaltRemainders;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Containers.class)
public abstract class ContainersMixin {
    @Inject(
            method = "dropContents(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/Container;)V",
            at = @At("TAIL")
    )
    private static void workshopcore$dropRemainder(Level level, double x, double y, double z, Container container, CallbackInfo ci) {
        SaltRemainders.drop(level, x, y, z, container);
    }
}
