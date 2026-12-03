package com.workshopcraft.workshopcore.mixin;

import com.workshopcraft.workshopcore.radiation.Radiation;
import com.workshopcraft.workshopcore.radiation.RadiationStorage;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Unique
    private MobEffectInstance workshopcore$saved;

    @Inject(method = "removeAllEffects", at = @At("HEAD"))
    private void workshopcore$keepRadiationHead(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!Radiation.hasEffect(self)) return;
        //? if >=1.20.5 {
        this.workshopcore$saved = self.getEffect(Radiation.holder());
        //?} else {
        /*this.workshopcore$saved = self.getEffect(Radiation.EFFECT);
        *///?}
    }

    @Inject(method = "removeAllEffects", at = @At("RETURN"))
    private void workshopcore$keepRadiationReturn(CallbackInfoReturnable<Boolean> cir) {
        MobEffectInstance saved = this.workshopcore$saved;
        this.workshopcore$saved = null;
        if (saved == null) return;
        ((LivingEntity) (Object) this).addEffect(saved);
    }

    //? if fabric && >=26.1 {
    /*@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void workshopcore$saveRadiation(net.minecraft.world.level.storage.ValueOutput output, CallbackInfo ci) {
        net.minecraft.resources.Identifier id = RadiationStorage.get((LivingEntity) (Object) this);
        if (id != null) output.putString(RadiationStorage.NBT_KEY, id.toString());
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void workshopcore$loadRadiation(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
        String raw = input.getStringOr(RadiationStorage.NBT_KEY, "");
        if (raw == null || raw.isEmpty()) return;
        net.minecraft.resources.Identifier parsed = net.minecraft.resources.Identifier.tryParse(raw);
        if (parsed != null) RadiationStorage.set((LivingEntity) (Object) this, parsed);
    }
    *///?} else if fabric {
    /*@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void workshopcore$saveRadiation(net.minecraft.nbt.CompoundTag tag, CallbackInfo ci) {
        net.minecraft.resources.Identifier id = RadiationStorage.get((LivingEntity) (Object) this);
        if (id != null) tag.putString(RadiationStorage.NBT_KEY, id.toString());
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void workshopcore$loadRadiation(net.minecraft.nbt.CompoundTag tag, CallbackInfo ci) {
        if (!tag.contains(RadiationStorage.NBT_KEY)) return;
        net.minecraft.resources.Identifier parsed = net.minecraft.resources.Identifier.tryParse(tag.getString(RadiationStorage.NBT_KEY));
        if (parsed != null) RadiationStorage.set((LivingEntity) (Object) this, parsed);
    }
    *///?}
}
