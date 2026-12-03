package com.workshopcraft.workshopcore.machine.internal;

import com.workshopcraft.workshopcore.CoreFeatures;
import com.workshopcraft.workshopcore.CoreFeatures.Feature;
import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.machine.CoreParts;
import com.workshopcraft.workshopcore.dolly.Dollies;
import com.workshopcraft.workshopcore.material.CoreMaterials;
import com.workshopcraft.workshopcore.machine.PartAliases;
import com.workshopcraft.workshopcore.machine.Finishes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** Registers Core's feature-gated items and knows the legacy id aliases. Not API. */
public final class CoreContent {
    public static final String SM = "simplemachines";

    private static final Map<Identifier, Item> ITEMS = new ConcurrentHashMap<>();
    private static final List<Item> ORDER = new ArrayList<>();
    /** Set by the loader: is a mod with this id loaded. */
    public static Predicate<String> modLoaded = id -> false;

    private CoreContent() {
    }

    /** Fabric sets this at preLaunch so a part read during another mod's init can register Core's content first. */
    public static volatile Runnable earlyInit;

    public static Item item(Identifier id) {
        Item item = ITEMS.get(id);
        if (item != null) return item;
        if (!FeatureState.frozen()) {
            final Runnable r = earlyInit;
            if (r != null) {
                earlyInit = null;
                r.run();
            }
            item = ITEMS.get(id);
            if (item != null) return item;
        }
        return registered(id);
    }

    /** The item currently in the registry under id, or null if it is missing or air. */
    public static Item registered(Identifier id) {
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return null;
        //? if >=26.1 {
        final Item item = BuiltInRegistries.ITEM.getValue(id);
        //?} else {
        /*final Item item = BuiltInRegistries.ITEM.get(id);*/
        //?}
        return item == null || item == net.minecraft.world.item.Items.AIR ? null : item;
    }

    /** Registered gated items in display order, for creative tabs. */
    public static List<Item> tabItems() {
        return Collections.unmodifiableList(ORDER);
    }

    /** Freezes feature requests, then registers enabled blocks (uranium ores and storage). */
    public static void registerBlocks(BiConsumer<Identifier, net.minecraft.world.level.block.Block> registry) {
        CoreMaterials.registerBlocks(registry);
    }

    /** Freezes feature requests, then registers every enabled part. */
    public static void registerItems(BiConsumer<Identifier, Item> registry) {
        final Set<Feature> enabled = FeatureState.freeze();
        for (CoreParts.Part p : CoreParts.all()) {
            if (!enabled.contains(p.feature()) || ITEMS.containsKey(p.id())) continue;
            final Item item = new Item(properties(p.id()));
            registry.accept(p.id(), item);
            ITEMS.put(p.id(), item);
            ORDER.add(item);
        }
        if (enabled.contains(CoreFeatures.DOLLY)) {
            Dollies.registerItem(registry);
            ITEMS.put(Dollies.ITEM_ID, Dollies.item());
            ORDER.add(Dollies.item());
        }
        CoreMaterials.registerItems(registry);
        for (Item item : CoreMaterials.tabItems()) {
            if (!ORDER.contains(item)) ORDER.add(item);
        }
        if (enabled.contains(CoreFeatures.SM_LEGACY_ALIASES)) {
            for (Map.Entry<Identifier, Identifier> e : smLegacyAliases().entrySet()) {
                PartAliases.register(e.getKey(), e.getValue());
            }
        }
    }

    /** Old Simple Machines item id to Core id, when sm_legacy_aliases is enabled. Used for item registry aliases. */
    public static Map<Identifier, Identifier> legacyAliases() {
        if (!CoreFeatures.enabled(CoreFeatures.SM_LEGACY_ALIASES)) return Map.of();
        return smLegacyAliases();
    }

    /** Every item id Core remaps: Simple Machines aliases plus {@code simplebarrels:dolly} when those features are on. */
    public static Map<Identifier, Identifier> itemAliases() {
        final Map<Identifier, Identifier> out = new LinkedHashMap<>(legacyAliases());
        out.putAll(Dollies.aliases());
        out.putAll(CoreMaterials.aliases());
        return out;
    }

    private static Map<Identifier, Identifier> smLegacyAliases() {
        final Map<Identifier, Identifier> out = new LinkedHashMap<>();
        out.put(Ids.of(SM, "control_board"), CoreParts.CONTROL_BOARD.id());
        for (String f : Finishes.STANDARD) {
            out.put(Ids.of(SM, f + "_panels"), CoreParts.panels(f).id());
            out.put(Ids.of(SM, f + "_worktop"), CoreParts.worktop(f).id());
        }
        return out;
    }

    /** Maps a saved part id through {@link PartAliases}, including Core's sm_legacy_aliases when that feature is on. */
    public static Identifier resolve(Identifier id) {
        return PartAliases.resolve(id);
    }

    /** The workshopcore:feature resource condition: the feature is on, an optional item exists, an optional mod is absent. */
    public static boolean conditionHolds(String feature, String item, String unlessMod) {
        final var f = CoreFeatures.byId(feature);
        if (f.isEmpty() || !CoreFeatures.enabled(f.get())) return false;
        if (item != null && !item.isEmpty()) {
            final Identifier id = Identifier.tryParse(item);
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return false;
        }
        return unlessMod == null || unlessMod.isEmpty() || !modLoaded.test(unlessMod);
    }

    public static Item.Properties properties(Identifier id) {
        //? if >=26.1 {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id));
        //?} else {
        /*return new Item.Properties();*/
        //?}
    }
}
