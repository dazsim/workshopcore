package com.workshopcraft.workshopcore.fabric;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.workshopcraft.workshopcore.CoreFeatures;
import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import com.workshopcraft.workshopcore.machine.CoreFluids;
import com.workshopcraft.workshopcore.machine.internal.AliasItem;
import com.workshopcraft.workshopcore.machine.internal.StillMilk;
import com.workshopcraft.workshopcore.machine.internal.CoreContent;
import com.workshopcraft.workshopcore.machine.internal.FeatureState;
import com.workshopcraft.workshopcore.radiation.Radiation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/** Feature requests, gated items, aliases, the resource condition and tab entries on Fabric. */
public final class FabricFeatures {
    public static final Identifier CONDITION = Ids.of(WorkshopCore.MOD_ID, "feature");
    private static boolean done;

    private FabricFeatures() {
    }

    public static synchronized void init() {
        if (done) return;
        done = true;
        CoreContent.modLoaded = FabricLoader.getInstance()::isModLoaded;
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            final CustomValue v = mod.getMetadata().getCustomValue(CoreFeatures.METADATA_KEY);
            if (v == null) continue;
            final List<String> ids = new ArrayList<>();
            if (v.getType() == CustomValue.CvType.ARRAY) {
                for (CustomValue e : v.getAsArray()) if (e.getType() == CustomValue.CvType.STRING) ids.add(e.getAsString());
            } else if (v.getType() == CustomValue.CvType.STRING) {
                ids.add(v.getAsString());
            }
            FeatureState.requireIds(mod.getMetadata().getId(), ids);
        }
        for (var ep : FabricLoader.getInstance().getEntrypointContainers(WorkshopCore.MOD_ID, CoreFeatures.Entrypoint.class)) {
            ep.getEntrypoint().requestFeatures();
        }
        if (FeatureState.requested(CoreFeatures.MILK)) registerMilk();
        //? if >=1.20.5 {
        com.workshopcraft.workshopcore.machine.internal.CoreComponents.register((id, type) -> Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id, type));
        com.workshopcraft.workshopcore.dolly.Dollies.registerComponents((id, type) -> Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id, type));
        //?}
        Radiation.register((id, effect) -> Registry.register(BuiltInRegistries.MOB_EFFECT, id, effect));
        CoreContent.registerBlocks((id, block) -> Registry.register(BuiltInRegistries.BLOCK, id, block));
        CoreContent.registerItems((id, item) -> Registry.register(BuiltInRegistries.ITEM, id, item));
        boolean aliased = false;
        for (Map.Entry<Identifier, Identifier> e : CoreContent.itemAliases().entrySet()) {
            if (BuiltInRegistries.ITEM.containsKey(e.getKey())) continue;
            aliased = true;
            final Identifier to = e.getValue();
            Item.Properties props = CoreContent.properties(e.getKey());
            //? if >=26.1 {
            props = props.overrideDescription("item." + to.getNamespace() + "." + to.getPath())
                    .component(net.minecraft.core.component.DataComponents.ITEM_MODEL, to);
            //?}
            Registry.register(BuiltInRegistries.ITEM, e.getKey(), new AliasItem(props, to));
        }
        //? if <26.1 {
        /*if (aliased) {
            net.fabricmc.fabric.api.resource.ResourceManagerHelper.registerBuiltinResourcePack(Ids.of(WorkshopCore.MOD_ID, "sm_aliases"),
                    FabricLoader.getInstance().getModContainer(WorkshopCore.MOD_ID).orElseThrow(),
                    net.fabricmc.fabric.api.resource.ResourcePackActivationType.ALWAYS_ENABLED);
        }
        *///?}
        registerCondition();
        //? if >=26.1 {
        net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries -> {
            for (Item item : CoreContent.tabItems()) entries.accept(item);
        });
        //?} else {
        /*net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(entries -> {
            for (Item item : CoreContent.tabItems()) entries.accept(item);
        });
        *///?}
    }

    private static void registerMilk() {
        final net.minecraft.world.level.material.Fluid fluid = new StillMilk();
        Registry.register(BuiltInRegistries.FLUID, CoreFluids.ID, fluid);
        CoreFluids.bind(() -> fluid);
        net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage.combinedItemApiProvider(net.minecraft.world.item.Items.MILK_BUCKET).register(ctx ->
                new net.fabricmc.fabric.api.transfer.v1.fluid.base.FullItemFluidStorage(ctx, net.minecraft.world.item.Items.BUCKET,
                        net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant.of(fluid), net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants.BUCKET));
        net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage.combinedItemApiProvider(net.minecraft.world.item.Items.BUCKET).register(ctx ->
                new net.fabricmc.fabric.api.transfer.v1.fluid.base.EmptyItemFluidStorage(ctx, net.minecraft.world.item.Items.MILK_BUCKET,
                        fluid, net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants.BUCKET));
    }

    //? if >=1.20.5 {
    private static void registerCondition() {
        net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions.register(Condition.TYPE);
    }

    record Condition(String feature, Optional<String> item, Optional<String> unlessMod)
            implements net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition {
        static final MapCodec<Condition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("feature").forGetter(Condition::feature),
                Codec.STRING.optionalFieldOf("item").forGetter(Condition::item),
                Codec.STRING.optionalFieldOf("unless_mod").forGetter(Condition::unlessMod)
        ).apply(i, Condition::new));
        static final net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType<Condition> TYPE =
                net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType.create(CONDITION, CODEC);

        @Override
        public net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType<?> getType() {
            return TYPE;
        }

        //? if >=26.1 {
        @Override
        public boolean test(net.minecraft.resources.RegistryOps.RegistryInfoLookup lookup) {
            return CoreContent.conditionHolds(feature, item.orElse(null), unlessMod.orElse(null));
        }
        //?} else {
        /*@Override
        public boolean test(net.minecraft.core.HolderLookup.Provider lookup) {
            return CoreContent.conditionHolds(feature, item.orElse(null), unlessMod.orElse(null));
        }
        *///?}
    }
    //?} else {
    /*private static void registerCondition() {
        net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions.register(CONDITION, json -> CoreContent.conditionHolds(
                net.minecraft.util.GsonHelper.getAsString(json, "feature", ""),
                net.minecraft.util.GsonHelper.getAsString(json, "item", null),
                net.minecraft.util.GsonHelper.getAsString(json, "unless_mod", null)));
    }
    *///?}
}
