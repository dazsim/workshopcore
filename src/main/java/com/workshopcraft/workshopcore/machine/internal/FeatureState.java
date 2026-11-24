package com.workshopcraft.workshopcore.machine.internal;

import com.workshopcraft.workshopcore.CoreFeatures;
import com.workshopcraft.workshopcore.CoreFeatures.Feature;
import com.workshopcraft.workshopcore.WorkshopCore;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Feature requests and the enabled set. Not API. */
public final class FeatureState {
    private static final Logger LOG = LoggerFactory.getLogger(WorkshopCore.MOD_ID);
    private static final Map<String, Set<Feature>> REQUESTS = new LinkedHashMap<>();
    private static final Set<Feature> ENABLED = new LinkedHashSet<>();
    private static volatile boolean frozen;

    private FeatureState() {
    }

    public static synchronized void require(String modId, Collection<Feature> features) {
        if (frozen) {
            for (Feature f : features) {
                if (!ENABLED.contains(f)) {
                    LOG.error("Mod {} requested Workshop Core feature '{}' after Core registered its content. Declare it in the mod's metadata "
                            + "({}) or call CoreFeatures.require from the mod constructor (NeoForge/Forge) or a \"workshopcore\" entrypoint (Fabric).",
                            modId, f.id(), CoreFeatures.METADATA_KEY);
                }
            }
            return;
        }
        REQUESTS.computeIfAbsent(modId, k -> new LinkedHashSet<>()).addAll(features);
    }

    /** Requests read from mod metadata. Unknown ids log a warning. */
    public static void requireIds(String modId, Collection<String> ids) {
        final Set<Feature> found = new LinkedHashSet<>();
        for (String id : ids) {
            final var f = CoreFeatures.byId(id.trim());
            if (f.isPresent()) found.add(f.get());
            else LOG.warn("Mod {} requested unknown Workshop Core feature '{}' in {}", modId, id, CoreFeatures.METADATA_KEY);
        }
        if (!found.isEmpty()) require(modId, found);
    }

    /** Locks the request list and works out the enabled set. Safe to call more than once. */
    public static synchronized Set<Feature> freeze() {
        if (!frozen) {
            for (Set<Feature> fs : REQUESTS.values()) for (Feature f : fs) add(f);
            frozen = true;
            if (!ENABLED.isEmpty()) {
                LOG.info("Workshop Core features: {} (requested by {})", ENABLED.stream().map(Feature::id).toList(), REQUESTS.keySet());
            }
        }
        return Collections.unmodifiableSet(ENABLED);
    }

    private static void add(Feature f) {
        if (ENABLED.add(f)) for (Feature i : f.implies()) add(i);
    }

    public static boolean frozen() {
        return frozen;
    }

    /** True if some mod has already asked for this feature, before or after freeze. */
    public static synchronized boolean requested(Feature f) {
        if (ENABLED.contains(f)) return true;
        for (Set<Feature> fs : REQUESTS.values()) if (fs.contains(f)) return true;
        return false;
    }

    public static synchronized boolean enabled(Feature f) {
        return ENABLED.contains(f);
    }

    public static synchronized Set<Feature> enabled() {
        return Set.copyOf(ENABLED);
    }

    public static synchronized Map<String, Set<Feature>> requests() {
        final Map<String, Set<Feature>> out = new LinkedHashMap<>();
        REQUESTS.forEach((k, v) -> out.put(k, Set.copyOf(v)));
        return out;
    }
}
