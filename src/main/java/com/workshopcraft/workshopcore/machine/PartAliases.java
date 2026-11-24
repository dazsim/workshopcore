package com.workshopcraft.workshopcore.machine;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;

/**
 * Remaps legacy part item ids when a machine or chassis loads its saved data, on every loader. Pickup of items still
 * uses the loader's own aliases (NeoForge {@code addAlias}, Fabric alias items, Forge missing-mapping remaps).
 * Call {@link #register} from mod init. Core registers the {@code sm_legacy_aliases} table itself when that feature
 * is enabled ({@code simplemachines:control_board}, {@code *_panels}, {@code *_worktop}).
 */
public final class PartAliases {
    private static final Map<Identifier, Identifier> ALIASES = new ConcurrentHashMap<>();

    private PartAliases() {
    }

    /** Maps oldId to newId when saved machine or chassis part lists are loaded. Last register for an old id wins. */
    public static void register(Identifier oldId, Identifier newId) {
        if (oldId == null || newId == null) throw new IllegalArgumentException("PartAliases.register needs both ids");
        if (oldId.equals(newId)) return;
        ALIASES.put(oldId, newId);
    }

    /** The remapped id, or id itself. Follows a short chain of aliases. */
    public static Identifier resolve(Identifier id) {
        if (id == null) return null;
        Identifier cur = id;
        for (int n = 0; n < 8; n++) {
            final Identifier next = ALIASES.get(cur);
            if (next == null || next.equals(cur)) return cur;
            cur = next;
        }
        return cur;
    }
}
