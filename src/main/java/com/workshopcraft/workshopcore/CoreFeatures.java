package com.workshopcraft.workshopcore;

import com.workshopcraft.workshopcore.machine.internal.FeatureState;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Optional Core content. Core registers a feature's items, recipes and tab entries only when a loaded mod asks for
 * it, either in its metadata ({@value #METADATA_KEY}) or by calling {@link #require} before Core registers:
 * from the mod constructor on NeoForge and Forge, or from a "workshopcore" entrypoint ({@link Entrypoint}) on Fabric.
 */
public final class CoreFeatures {
    public static final String METADATA_KEY = "workshopcore:features";

    public static final Feature POWER_COUPLING_LV = new Feature("power_coupling_lv");
    public static final Feature POWER_COUPLING_MV = new Feature("power_coupling_mv");
    public static final Feature POWER_COUPLING_HV = new Feature("power_coupling_hv");
    public static final Feature GEARBOX = new Feature("gearbox");
    public static final Feature ENGINE = new Feature("engine");
    public static final Feature MACHINE_PARTS = new Feature("machine_parts");
    public static final Feature SM_LEGACY_ALIASES = new Feature("sm_legacy_aliases");
    public static final Feature MILK = new Feature("milk");
    public static final Feature DOLLY = new Feature("dolly");
    public static final Feature URANIUM = new Feature("uranium");
    public static final Feature SALT = new Feature("salt");

    private static final List<Feature> ALL = List.of(POWER_COUPLING_LV, POWER_COUPLING_MV, POWER_COUPLING_HV, GEARBOX, ENGINE,
            MACHINE_PARTS, SM_LEGACY_ALIASES, MILK, DOLLY, URANIUM, SALT);

    private CoreFeatures() {
    }

    public static List<Feature> all() {
        return ALL;
    }

    public static Optional<Feature> byId(String id) {
        for (Feature f : ALL) if (f.id().equals(id)) return Optional.of(f);
        return Optional.empty();
    }

    /** Asks Core to register these features. Calls after Core has registered log an error and do nothing. */
    public static void require(String modId, Feature... features) {
        FeatureState.require(modId, List.of(features));
    }

    public static boolean enabled(Feature feature) {
        return FeatureState.enabled(feature);
    }

    /** Every enabled feature, implied ones included. */
    public static Set<Feature> enabled() {
        return FeatureState.enabled();
    }

    /** Which mods asked for what, as requested. */
    public static Map<String, Set<Feature>> requests() {
        return FeatureState.requests();
    }

    /** True once Core has registered its feature content; later requests are refused. */
    public static boolean frozen() {
        return FeatureState.frozen();
    }

    /** A feature id. Features can imply others: sm_legacy_aliases implies machine_parts. */
    public record Feature(String id) {
        public List<Feature> implies() {
            return this.id.equals("sm_legacy_aliases") ? List.of(MACHINE_PARTS) : List.of();
        }
    }

    /** Fabric entrypoint "workshopcore": Core runs these before it registers, so require() calls are in time. */
    public interface Entrypoint {
        void requestFeatures();
    }
}
