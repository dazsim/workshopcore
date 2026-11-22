package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.CoreFeatures;
import com.workshopcraft.workshopcore.CoreFeatures.Feature;
import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import com.workshopcraft.workshopcore.machine.internal.CoreContent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Items Core registers on request. Reading one whose feature nobody requested throws, naming the feature. */
public final class CoreParts {
    private static final List<Part> ALL = new ArrayList<>();
    private static final Map<String, Part> PANELS = new LinkedHashMap<>();
    private static final Map<String, Part> WORKTOPS = new LinkedHashMap<>();

    public static final Part POWER_COUPLING_LV = part("power_coupling_lv", CoreFeatures.POWER_COUPLING_LV);
    public static final Part POWER_COUPLING_MV = part("power_coupling_mv", CoreFeatures.POWER_COUPLING_MV);
    public static final Part POWER_COUPLING_HV = part("power_coupling_hv", CoreFeatures.POWER_COUPLING_HV);
    public static final Part GEARBOX = part("gearbox", CoreFeatures.GEARBOX);
    public static final Part ENGINE = part("engine", CoreFeatures.ENGINE);
    public static final Part CONTROL_BOARD = part("control_board", CoreFeatures.MACHINE_PARTS);

    static {
        for (String f : Finishes.STANDARD) PANELS.put(f, part(f + "_panels", CoreFeatures.MACHINE_PARTS));
        for (String f : Finishes.STANDARD) WORKTOPS.put(f, part(f + "_worktop", CoreFeatures.MACHINE_PARTS));
    }

    private CoreParts() {
    }

    private static Part part(String path, Feature feature) {
        final Part p = new Part(Ids.of(WorkshopCore.MOD_ID, path), feature);
        ALL.add(p);
        return p;
    }

    public static List<Part> all() {
        return Collections.unmodifiableList(ALL);
    }

    /** Panels for a standard finish, or null. */
    public static Part panels(String finish) {
        return PANELS.get(finish);
    }

    /** Worktop for a standard finish, or null. */
    public static Part worktop(String finish) {
        return WORKTOPS.get(finish);
    }

    public static final class Part implements Supplier<Item> {
        private final Identifier id;
        private final Feature feature;

        private Part(Identifier id, Feature feature) {
            this.id = id;
            this.feature = feature;
        }

        public Identifier id() {
            return id;
        }

        public Feature feature() {
            return feature;
        }

        /** True when the feature is enabled and the item is registered. */
        public boolean isEnabled() {
            return CoreContent.item(id) != null;
        }

        @Override
        public Item get() {
            final Item item = CoreContent.item(id);
            if (item != null) return item;
            if (!CoreFeatures.frozen()) {
                throw new IllegalStateException(id + " is not registered yet. Read Core parts after registration.");
            }
            throw new IllegalStateException(id + " is not registered because no mod requested feature '" + feature.id()
                    + "'. Add it to \"" + CoreFeatures.METADATA_KEY + "\" in your mod metadata or call CoreFeatures.require.");
        }

        public ItemStack stack() {
            return new ItemStack(get());
        }

        @Override
        public String toString() {
            return id.toString();
        }
    }
}
