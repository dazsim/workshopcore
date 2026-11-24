package com.workshopcraft.workshopcore.dolly;

import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import com.workshopcraft.workshopcore.machine.internal.CoreContent;
import com.workshopcraft.workshopcore.machine.internal.FeatureState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Shared dolly item, tag, aliases and carry hooks. Registered only when the {@code dolly} feature is requested. */
public final class Dollies {
    public static final Identifier ITEM_ID = Ids.of(WorkshopCore.MOD_ID, "dolly");
    public static final Identifier LEGACY_ITEM = Ids.of("simplebarrels", "dolly");
    public static final TagKey<Item> DOLLIES = TagKey.create(Registries.ITEM, ITEM_ID);
    public static final TagKey<Block> CARRYABLE = TagKey.create(Registries.BLOCK, Ids.of(WorkshopCore.MOD_ID, "dolly_carryable"));
    public static final TagKey<Item> CARRYABLE_ITEMS = TagKey.create(Registries.ITEM, Ids.of(WorkshopCore.MOD_ID, "dolly_carryable"));
    public static final String LEGACY_NBT = "CarriedBlock";

    //? if >=1.20.5 {
    public static final net.minecraft.core.component.DataComponentType<CarriedBlock> CARRIED_BLOCK =
            net.minecraft.core.component.DataComponentType.<CarriedBlock>builder()
                    .persistent(CarriedBlock.CODEC)
                    .networkSynchronized(CarriedBlock.STREAM_CODEC)
                    .build();
    public static final net.minecraft.core.component.DataComponentType<CarriedBlock> LEGACY_CARRIED_BLOCK =
            net.minecraft.core.component.DataComponentType.<CarriedBlock>builder()
                    .persistent(CarriedBlock.CODEC)
                    .networkSynchronized(CarriedBlock.STREAM_CODEC)
                    .build();
    public static final Identifier CARRIED_BLOCK_ID = Ids.of(WorkshopCore.MOD_ID, "carried_block");
    public static final Identifier LEGACY_CARRIED_BLOCK_ID = Ids.of("simplebarrels", "carried_block");
    //?}

    private static final List<Handler> HANDLERS = new ArrayList<>();
    private static Item item;

    private Dollies() {
    }

    public static Item item() {
        if (item == null) throw new IllegalStateException("workshopcore:dolly is not registered yet");
        return item;
    }

    public static boolean isDolly(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (item != null && stack.is(item)) return true;
        return stack.is(DOLLIES);
    }

    public static void register(Block block, DollyCarryable handler) {
        register(state -> state.is(block), handler);
    }

    public static void register(TagKey<Block> tag, DollyCarryable handler) {
        register(state -> state.is(tag), handler);
    }

    public static void register(Predicate<BlockState> test, DollyCarryable handler) {
        HANDLERS.add(new Handler(test, handler));
    }

    /** First registered hook that matches, otherwise the block if it implements {@link DollyCarryable}. */
    public static Optional<DollyCarryable> hook(BlockState state) {
        for (Handler h : HANDLERS) {
            if (h.test.test(state)) return Optional.of(h.handler);
        }
        if (state.getBlock() instanceof DollyCarryable carryable) return Optional.of(carryable);
        return Optional.empty();
    }

    /** Old item ids remapped onto {@link #ITEM_ID} when the dolly feature is on. */
    public static Map<Identifier, Identifier> aliases() {
        if (item == null) return Map.of();
        final Map<Identifier, Identifier> out = new LinkedHashMap<>();
        out.put(LEGACY_ITEM, ITEM_ID);
        return out;
    }

    public static Optional<CarriedBlock> carried(ItemStack stack) {
        migrate(stack);
        //? if >=1.20.5 {
        return Optional.ofNullable(stack.get(CARRIED_BLOCK));
        //?} else {
        /*if (!stack.hasTag()) return Optional.empty();
        return CarriedBlock.load(stack.getTagElement(LEGACY_NBT));*/
        //?}
    }

    public static void setCarried(ItemStack stack, CarriedBlock carried) {
        //? if >=1.20.5 {
        if (carried == null) stack.remove(CARRIED_BLOCK);
        else stack.set(CARRIED_BLOCK, carried);
        stack.remove(LEGACY_CARRIED_BLOCK);
        //?} else {
        /*if (carried == null) {
            if (stack.hasTag()) {
                stack.removeTagKey(LEGACY_NBT);
                if (stack.getTag() != null && stack.getTag().isEmpty()) stack.setTag(null);
            }
        } else {
            stack.getOrCreateTag().put(LEGACY_NBT, carried.save());
        }*/
        //?}
    }

    public static void migrate(ItemStack stack) {
        if (stack.isEmpty()) return;
        //? if >=1.20.5 {
        CarriedBlock legacy = stack.get(LEGACY_CARRIED_BLOCK);
        if (legacy != null) {
            if (!stack.has(CARRIED_BLOCK)) stack.set(CARRIED_BLOCK, legacy);
            stack.remove(LEGACY_CARRIED_BLOCK);
        }
        //?} else {
        /*if (!stack.hasTag()) return;
        CompoundTag tag = stack.getTagElement(LEGACY_NBT);
        if (tag == null) return;
        Optional<CarriedBlock> parsed = CarriedBlock.load(tag);
        if (parsed.isEmpty()) return;
        if (!tag.contains("block") || tag.contains("Block") || tag.contains("Data")) {
            stack.getOrCreateTag().put(LEGACY_NBT, parsed.get().save());
        }*/
        //?}
    }

    public static void registerItem(BiConsumer<Identifier, Item> registry) {
        item = new DollyItem(properties(ITEM_ID).stacksTo(1));
        registry.accept(ITEM_ID, item);
    }

    //? if >=1.20.5 {
    public static void registerComponents(BiConsumer<Identifier, net.minecraft.core.component.DataComponentType<?>> registry) {
        if (!FeatureState.requested(com.workshopcraft.workshopcore.CoreFeatures.DOLLY)) return;
        registry.accept(CARRIED_BLOCK_ID, CARRIED_BLOCK);
        registry.accept(LEGACY_CARRIED_BLOCK_ID, LEGACY_CARRIED_BLOCK);
    }
    //?}

    static Item.Properties properties(Identifier id) {
        return CoreContent.properties(id);
    }

    private record Handler(Predicate<BlockState> test, DollyCarryable handler) {
    }
}
