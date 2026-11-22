package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Panel finishes. A finish name is the "panel" block state value on chassis and machines; each panels item maps to
 * one finish. Core's standard set matches Simple Machines' 31 names.
 */
public final class Finishes {
    public static final String NONE = "none";
    public static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove",
            "cherry", "pale_oak", "bamboo", "crimson", "warped");
    public static final List<String> COLOURS = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink",
            "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");
    public static final List<String> METALS = List.of("iron", "copper", "steel");
    public static final List<String> STANDARD;

    private static final Map<Identifier, String> BY_ITEM = new ConcurrentHashMap<>();
    private static final Map<String, Identifier> PANELS = new ConcurrentHashMap<>();

    static {
        final List<String> all = new ArrayList<>(WOODS);
        for (String c : COLOURS) all.add(c + "_concrete");
        all.addAll(METALS);
        STANDARD = List.copyOf(all);
        for (String f : STANDARD) {
            final Identifier id = Ids.of(WorkshopCore.MOD_ID, f + "_panels");
            BY_ITEM.put(id, f);
            PANELS.putIfAbsent(f, id);
        }
    }

    private Finishes() {
    }

    /** Makes the item with this id the panels for a finish. The first item registered for a name is its default. */
    public static void register(String finish, Identifier panelsItem) {
        if (NONE.equals(finish)) throw new IllegalArgumentException("'none' is not a finish");
        BY_ITEM.put(panelsItem, finish);
        PANELS.putIfAbsent(finish, panelsItem);
    }

    /** The finish of a panels stack, or null if it is not panels. */
    public static String of(ItemStack stack) {
        return stack.isEmpty() ? null : BY_ITEM.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** The panels item for a finish, or null. */
    public static Identifier panels(String finish) {
        return finish == null ? null : PANELS.get(finish);
    }

    /** Standard finish names plus "none", for chassis blocks. */
    public static List<String> standardWithNone() {
        final List<String> out = new ArrayList<>();
        out.add(NONE);
        out.addAll(STANDARD);
        return out;
    }
}
