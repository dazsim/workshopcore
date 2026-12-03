package com.workshopcraft.workshopcore.radiation;

import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import com.workshopcraft.workshopcore.hazard.HazardDamage;
import com.workshopcraft.workshopcore.machine.CoreConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;

/** Harmful radiation effect. Milk does not clear it; see {@link LivingEntity} mixin. */
public final class RadiationEffect extends MobEffect {
    public static final Identifier EFFECT_ID = Ids.of(WorkshopCore.MOD_ID, "radiation");
    public static final ResourceKey<DamageType> DAMAGE_TYPE = ResourceKey.create(Registries.DAMAGE_TYPE, EFFECT_ID);
    static final Identifier MAX_HEALTH_ID = Ids.of(WorkshopCore.MOD_ID, "radiation_max_health");
    /** Floor on the max-health attribute: 1 heart. */
    private static final double MIN_MAX_HEALTH = 2.0;

    public RadiationEffect() {
        super(MobEffectCategory.HARMFUL, 0x7CBF3A);
    }

    //? if forge {
    /*@Override
    public java.util.List<net.minecraft.world.item.ItemStack> getCurativeItems() {
        return new java.util.ArrayList<>();
    }
    *///?}

    //? if >=26.1 {
    @Override
    public boolean applyEffectTick(net.minecraft.server.level.ServerLevel level, LivingEntity entity, int amplifier) {
        tickSymptoms(entity, amplifier);
        return true;
    }
    //?} else if >=1.21 {
    /*@Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        tickSymptoms(entity, amplifier);
        return true;
    }
    *///?} else {
    /*@Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        tickSymptoms(entity, amplifier);
    }
    *///?}

    //? if >=1.21 {
    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplifier) {
        return true;
    }

    @Override
    public void addAttributeModifiers(AttributeMap attributes, int amplifier) {
        // Applied in tickSymptoms, where the entity and profile are known so the 1-heart floor can be clamped.
    }

    @Override
    public void removeAttributeModifiers(AttributeMap attributes) {
        clearMaxHealth(attributes);
    }
    //?} else {
    /*@Override
    public boolean isDurationEffectTick(int tickCount, int amplifier) {
        return true;
    }

    @Override
    public void addAttributeModifiers(LivingEntity entity, AttributeMap attributes, int amplifier) {
        applyMaxHealth(attributes, amplifier, Radiation.profileOrDefault(entity));
    }

    @Override
    public void removeAttributeModifiers(LivingEntity entity, AttributeMap attributes, int amplifier) {
        clearMaxHealth(attributes);
    }
    *///?}

    static void tickSymptoms(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide()) return;
        RadiationProfile profile = Radiation.profileOrDefault(entity);
        int level = Math.max(1, amplifier + 1);
        maybeNausea(entity, profile, level);
        maybeDamage(entity, profile, level);
        // 26.x attribute hooks do not receive the entity, so clamp here where we have it.
        applyMaxHealth(entity.getAttributes(), amplifier, profile);
    }

    private static void maybeNausea(LivingEntity entity, RadiationProfile profile, int level) {
        if (profile.nauseaChancePerLevel() <= 0.0F || profile.nauseaDurationPerLevel() <= 0) return;
        if (entity.tickCount % profile.nauseaInterval() != 0) return;
        float mul = CoreConfig.radiationMultiplier();
        if (mul <= 0.0F) return;
        float chance = Math.min(1.0F, profile.nauseaChancePerLevel() * level * mul);
        if (entity.getRandom().nextFloat() >= chance) return;
        int duration = Math.max(0, Math.round(profile.nauseaDurationPerLevel() * level * mul));
        if (duration <= 0) return;
        //? if >=26.1 {
        if (entity.hasEffect(MobEffects.NAUSEA)) return;
        entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, duration, 0, true, false, false));
        //?} else {
        /*if (entity.hasEffect(MobEffects.CONFUSION)) return;
        entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, duration, 0, true, false, false));
        *///?}
    }

    private static void maybeDamage(LivingEntity entity, RadiationProfile profile, int level) {
        if (profile.damageAmountPerLevel() <= 0.0F) return;
        if (entity.tickCount % profile.damageInterval() != 0) return;
        float amount = profile.damageAmountPerLevel() * level * CoreConfig.radiationMultiplier();
        if (amount <= 0.0F) return;
        float health = entity.getHealth();
        float floor = profile.minHealth();
        if (health <= floor) return;
        amount = Math.min(amount, health - floor);
        if (amount <= 0.0F) return;
        HazardDamage.hurt(entity, DAMAGE_TYPE, amount);
    }

    static void applyMaxHealth(AttributeMap attributes, int amplifier, RadiationProfile profile) {
        AttributeInstance inst = attributes.getInstance(Attributes.MAX_HEALTH);
        if (inst == null) return;
        removeModifier(inst);
        if (profile == null || profile.maxHealthPerLevel() == 0.0F) return;
        int level = Math.max(1, amplifier + 1);
        double desired = profile.maxHealthPerLevel() * level * CoreConfig.radiationMultiplier();
        double without = inst.getValue();
        double applied = desired;
        if (without + applied < MIN_MAX_HEALTH) {
            applied = MIN_MAX_HEALTH - without;
        }
        if (applied == 0.0) return;
        inst.addPermanentModifier(modifier(applied));
    }

    static void clearMaxHealth(AttributeMap attributes) {
        AttributeInstance inst = attributes.getInstance(Attributes.MAX_HEALTH);
        if (inst != null) removeModifier(inst);
    }

    private static void removeModifier(AttributeInstance inst) {
        //? if >=1.21 {
        inst.removeModifier(MAX_HEALTH_ID);
        //?} else {
        /*inst.removeModifier(MAX_HEALTH_UUID);
        *///?}
    }

    private static AttributeModifier modifier(double amount) {
        //? if >=1.21 {
        return new AttributeModifier(MAX_HEALTH_ID, amount, AttributeModifier.Operation.ADD_VALUE);
        //?} else {
        /*return new AttributeModifier(MAX_HEALTH_UUID, "workshopcore.radiation_max_health", amount, AttributeModifier.Operation.ADDITION);
        *///?}
    }

    //? if <1.20.5 {
    /*private static final java.util.UUID MAX_HEALTH_UUID = java.util.UUID.fromString("3c0a7a6e-6d1f-4c2a-9e4b-8f6d21a0b7c1");
    *///?}
}
