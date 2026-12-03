package com.workshopcraft.workshopcore.neoforge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.workshopcraft.workshopcore.CoreFeatures;
import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import com.workshopcraft.workshopcore.machine.CoreFluids;
import com.workshopcraft.workshopcore.machine.internal.CoreComponents;
import com.workshopcraft.workshopcore.machine.internal.CoreContent;
import com.workshopcraft.workshopcore.machine.internal.FeatureState;
import com.workshopcraft.workshopcore.radiation.Radiation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforgespi.language.IModInfo;

/** Feature requests, gated items, aliases, the workshopcore:feature condition and tab entries on NeoForge. */
final class NeoFeatures {
    static final Identifier CONDITION = Ids.of(WorkshopCore.MOD_ID, "feature");

    private NeoFeatures() {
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
            net.neoforged.neoforge.common.NeoForgeMod.enableMilkFluid();
            CoreFluids.bind(() -> net.neoforged.neoforge.common.NeoForgeMod.MILK.get());
        }
        modBus.addListener((RegisterEvent e) -> {
            e.register(Registries.DATA_COMPONENT_TYPE, h -> {
                CoreComponents.register(h::register);
                com.workshopcraft.workshopcore.dolly.Dollies.registerComponents(h::register);
            });
            e.register(Registries.BLOCK, h -> CoreContent.registerBlocks(h::register));
            e.register(Registries.ITEM, h -> {
                CoreContent.registerItems(h::register);
                for (Map.Entry<Identifier, Identifier> a : CoreContent.itemAliases().entrySet()) {
                    BuiltInRegistries.ITEM.addAlias(a.getKey(), a.getValue());
                }
            });
            e.register(Registries.MOB_EFFECT, h -> Radiation.register(h::register));
            e.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, h -> Radiation.registerAttachment(h::register));
            e.register(NeoForgeRegistries.Keys.CONDITION_CODECS, h -> h.register(CONDITION, Condition.CODEC));
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.INGREDIENTS) return;
            for (Item item : CoreContent.tabItems()) e.accept(item);
        });
    }

    record Condition(String feature, Optional<String> item, Optional<String> unlessMod) implements ICondition {
        static final MapCodec<Condition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("feature").forGetter(Condition::feature),
                Codec.STRING.optionalFieldOf("item").forGetter(Condition::item),
                Codec.STRING.optionalFieldOf("unless_mod").forGetter(Condition::unlessMod)
        ).apply(i, Condition::new));

        @Override
        public boolean test(IContext context) {
            return CoreContent.conditionHolds(feature, item.orElse(null), unlessMod.orElse(null));
        }

        @Override
        public MapCodec<? extends ICondition> codec() {
            return CODEC;
        }
    }
}
