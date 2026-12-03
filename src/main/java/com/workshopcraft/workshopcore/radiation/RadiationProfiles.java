package com.workshopcraft.workshopcore.radiation;

import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;

/** Registry of radiation symptom profiles, keyed by id. */
public final class RadiationProfiles {
    public static final Identifier DEFAULT_ID = Ids.of(WorkshopCore.MOD_ID, "default");
    public static final Identifier NONE_ID = Ids.of(WorkshopCore.MOD_ID, "none");

    /**
     * Mild defaults: -2 max HP per level (never below 1 heart), natural regen x0.5 at level I,
     * a 15% nausea roll every 10s for 8s at level I, and 0.5 damage every 30s per level that
     * will not drop health below half a heart.
     */
    public static final RadiationProfile DEFAULT = RadiationProfile.builder()
            .maxHealthPerLevel(-2.0F)
            .regenMultiplierPerLevel(0.5F)
            .nauseaChancePerLevel(0.15F)
            .nauseaDurationPerLevel(160)
            .nauseaInterval(200)
            .damageInterval(600)
            .damageAmountPerLevel(0.5F)
            .minHealth(1.0F)
            .build();

    /** No Core symptoms. Consumers can still apply the effect and supply their own. */
    public static final RadiationProfile NONE = RadiationProfile.builder()
            .maxHealthPerLevel(0.0F)
            .regenMultiplierPerLevel(1.0F)
            .nauseaChancePerLevel(0.0F)
            .nauseaDurationPerLevel(0)
            .damageAmountPerLevel(0.0F)
            .minHealth(1.0F)
            .build();

    private static final Map<Identifier, RadiationProfile> PROFILES = new ConcurrentHashMap<>();

    static {
        PROFILES.put(DEFAULT_ID, DEFAULT);
        PROFILES.put(NONE_ID, NONE);
    }

    private RadiationProfiles() {
    }

    /** Registers or replaces a profile. Safe to call from mod init. */
    public static void register(Identifier id, RadiationProfile profile) {
        if (id == null) throw new NullPointerException("id");
        if (profile == null) throw new NullPointerException("profile");
        PROFILES.put(id, profile);
    }

    /** The profile for {@code id}, or {@link #DEFAULT} if the id is null or unknown. */
    public static RadiationProfile get(Identifier id) {
        if (id == null) return DEFAULT;
        return PROFILES.getOrDefault(id, DEFAULT);
    }

    public static boolean isRegistered(Identifier id) {
        return id != null && PROFILES.containsKey(id);
    }
}
