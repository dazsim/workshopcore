package com.workshopcraft.workshopcore.radiation;

import java.util.Optional;
import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Always-on radiation API. Consumers call {@link #apply} to give an entity the effect and a
 * symptom {@link RadiationProfile}. The effect itself is not feature-gated.
 */
public final class Radiation {
    public static final Identifier EFFECT_ID = RadiationEffect.EFFECT_ID;
    public static final RadiationEffect EFFECT = new RadiationEffect();

    private Radiation() {
    }

    /** Registers the effect with the loader. Called from Core init; not API. */
    public static void register(BiConsumer<Identifier, MobEffect> registry) {
        registry.accept(EFFECT_ID, EFFECT);
    }

    //? if neoforge {
    /** Registers the profile attachment. Called from Core init on NeoForge; not API. */
    public static void registerAttachment(BiConsumer<Identifier, net.neoforged.neoforge.attachment.AttachmentType<?>> registry) {
        registry.accept(RadiationStorage.KEY, RadiationStorage.ATTACHMENT);
    }
    //?}

    /**
     * Applies radiation for {@code ticks} at {@code amplifier} using {@code workshopcore:default}.
     * If the entity already has the effect, the last profile wins and duration/amplifier merge the vanilla way.
     */
    public static boolean apply(LivingEntity entity, int ticks, int amplifier) {
        return apply(entity, ticks, amplifier, RadiationProfiles.DEFAULT_ID);
    }

    /**
     * Applies radiation for {@code ticks} at {@code amplifier} using the named profile.
     * A null or unknown {@code profileId} uses {@link RadiationProfiles#DEFAULT}.
     * If several sources apply, the last profile is stored, and amplifier/duration keep the higher
     * or longer value the vanilla way.
     */
    public static boolean apply(LivingEntity entity, int ticks, int amplifier, @Nullable Identifier profileId) {
        if (entity == null || entity.level().isClientSide()) return false;
        Identifier id = profileId == null || !RadiationProfiles.isRegistered(profileId)
                ? RadiationProfiles.DEFAULT_ID
                : profileId;
        RadiationStorage.set(entity, id);
        int duration = Math.max(0, ticks);
        int amp = Math.max(0, amplifier);
        MobEffectInstance inst = instance(duration, amp);
        //? if forge {
        /*inst.setCurativeItems(new java.util.ArrayList<>());
        *///?}
        return entity.addEffect(inst);
    }

    /** The profile stored on this entity, if any. */
    public static Optional<RadiationProfile> profile(LivingEntity entity) {
        if (entity == null) return Optional.empty();
        Identifier id = RadiationStorage.get(entity);
        if (id == null) return Optional.empty();
        return Optional.of(RadiationProfiles.get(id));
    }

    /** Profile used for ticks; {@link RadiationProfiles#DEFAULT} when none is stored. */
    static RadiationProfile profileOrDefault(@Nullable LivingEntity entity) {
        if (entity == null) return RadiationProfiles.DEFAULT;
        Identifier id = RadiationStorage.get(entity);
        return RadiationProfiles.get(id);
    }

    public static float scaleFoodRegen(@Nullable LivingEntity entity, float amount) {
        if (entity == null || amount == 0.0F || !hasEffect(entity)) return amount;
        float mul = com.workshopcraft.workshopcore.machine.CoreConfig.radiationMultiplier();
        if (mul <= 0.0F) return amount;
        RadiationProfile profile = profileOrDefault(entity);
        float base = profile.regenMultiplierPerLevel();
        if (base == 1.0F) return amount;
        int level = amplifier(entity) + 1;
        double scale = Math.pow(base, level * mul);
        if (scale <= 0.0) return 0.0F;
        return (float) (amount * scale);
    }

    static void onEffectCleared(LivingEntity entity) {
        RadiationStorage.clear(entity);
    }

    static boolean isRadiation(Holder<MobEffect> holder) {
        return holder != null && holder.value() == EFFECT;
    }

    static boolean isRadiation(MobEffect effect) {
        return effect == EFFECT;
    }

    public static boolean hasEffect(LivingEntity entity) {
        //? if >=1.20.5 {
        return entity.hasEffect(holder());
        //?} else {
        /*return entity.hasEffect(EFFECT);
        *///?}
    }

    private static int amplifier(LivingEntity entity) {
        //? if >=1.20.5 {
        MobEffectInstance inst = entity.getEffect(holder());
        //?} else {
        /*MobEffectInstance inst = entity.getEffect(EFFECT);
        *///?}
        return inst == null ? 0 : inst.getAmplifier();
    }

    private static MobEffectInstance instance(int ticks, int amplifier) {
        //? if >=1.20.5 {
        return new MobEffectInstance(holder(), ticks, amplifier, false, false, true);
        //?} else {
        /*return new MobEffectInstance(EFFECT, ticks, amplifier, false, false, true);
        *///?}
    }

    //? if >=1.20.5 {
    public static Holder<MobEffect> holder() {
        return net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.wrapAsHolder(EFFECT);
    }
    //?}
}
