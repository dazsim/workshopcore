package com.workshopcraft.workshopcore.forge;

import com.google.gson.JsonObject;
import com.workshopcraft.workshopcore.CoreFeatures;
import com.workshopcraft.workshopcore.WorkshopCore;
import com.workshopcraft.workshopcore.machine.CoreFluids;
import com.workshopcraft.workshopcore.machine.internal.CoreContent;
import com.workshopcraft.workshopcore.machine.internal.FeatureState;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.common.crafting.conditions.IConditionSerializer;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.ForgeRegistry;
import net.minecraftforge.registries.MissingMappingsEvent;
import net.minecraftforge.registries.RegisterEvent;

/** Feature requests, gated items, aliases, the workshopcore:feature condition and tab entries on Forge 1.20.1. */
final class ForgeFeatures {
    static final ResourceLocation CONDITION = new ResourceLocation(WorkshopCore.MOD_ID, "feature");

    private ForgeFeatures() {
    }

    static void init(IEventBus modBus) {
        CoreContent.modLoaded = id -> ModList.get().isLoaded(id);
        for (IModInfo info : ModList.get().getMods()) {
            final Object v = info.getModProperties().get(CoreFeatures.METADATA_KEY);
            if (v == null) continue;
            final List<String> ids = new ArrayList<>();
            if (v instanceof List<?> list) {
                for (Object o : list) ids.add(String.valueOf(o));
            } else {
                ids.add(String.valueOf(v));
            }
            FeatureState.requireIds(info.getModId(), ids);
        }
        if (FeatureState.requested(CoreFeatures.MILK)) {
            net.minecraftforge.common.ForgeMod.enableMilkFluid();
            CoreFluids.bind(() -> net.minecraftforge.common.ForgeMod.MILK.get());
        }
        CraftingHelper.register(Serializer.INSTANCE);
        modBus.addListener((RegisterEvent e) -> e.register(ForgeRegistries.Keys.ITEMS, h -> {
            CoreContent.registerItems(h::register);
            aliasItems();
        }));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.INGREDIENTS) return;
            for (Item item : CoreContent.tabItems()) e.accept(item);
        });
    }

    /** Registry aliases so /give and lookups of old ids resolve to Core, if the old id is not already registered. */
    static void aliasItems() {
        if (!(ForgeRegistries.ITEMS instanceof ForgeRegistry<?> raw) || raw.isLocked()) return;
        @SuppressWarnings("unchecked")
        final ForgeRegistry<Item> registry = (ForgeRegistry<Item>) raw;
        for (Map.Entry<ResourceLocation, ResourceLocation> a : CoreContent.itemAliases().entrySet()) {
            if (registry.containsKey(a.getKey()) || !registry.containsKey(a.getValue())) continue;
            registry.addAlias(a.getKey(), a.getValue());
        }
    }

    static void remap(MissingMappingsEvent event) {
        for (Map.Entry<ResourceLocation, ResourceLocation> a : CoreContent.itemAliases().entrySet()) {
            for (var mapping : event.getMappings(ForgeRegistries.Keys.ITEMS, a.getKey().getNamespace())) {
                if (a.getKey().equals(mapping.getKey())) {
                    final Item to = ForgeRegistries.ITEMS.getValue(a.getValue());
                    if (to != null) mapping.remap(to);
                }
            }
        }
    }

    record Condition(String feature, String item, String unlessMod) implements ICondition {
        @Override
        public ResourceLocation getID() {
            return CONDITION;
        }

        @Override
        public boolean test(IContext context) {
            return CoreContent.conditionHolds(feature, item, unlessMod);
        }
    }

    enum Serializer implements IConditionSerializer<Condition> {
        INSTANCE;

        @Override
        public void write(JsonObject json, Condition c) {
            json.addProperty("feature", c.feature());
            if (c.item() != null) json.addProperty("item", c.item());
            if (c.unlessMod() != null) json.addProperty("unless_mod", c.unlessMod());
        }

        @Override
        public Condition read(JsonObject json) {
            return new Condition(GsonHelper.getAsString(json, "feature"),
                    GsonHelper.getAsString(json, "item", null), GsonHelper.getAsString(json, "unless_mod", null));
        }

        @Override
        public ResourceLocation getID() {
            return CONDITION;
        }
    }
}
