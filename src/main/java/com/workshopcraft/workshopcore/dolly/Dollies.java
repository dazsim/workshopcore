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
import java.util.function.Supplier;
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
        HANDLERS.add(new Handler(Kind.BLOCK, state -> state.is(block), handler));
    }

    /**
     * Resolves the block at pickup (or any other {@link #hook} call), not at registration.
     * Use this from a constructor or static init when the block is not registered yet.
     */
    public static void register(Supplier<? extends Block> block, DollyCarryable handler) {
        HANDLERS.add(new Handler(Kind.BLOCK, state -> state.is(block.get()), handler));
    }

    public static void register(TagKey<Block> tag, DollyCarryable handler) {
        HANDLERS.add(new Handler(Kind.TAG, state -> state.is(tag), handler));
    }

    public static void register(Predicate<BlockState> test, DollyCarryable handler) {
        HANDLERS.add(new Handler(Kind.PREDICATE, test, handler));
    }

    /**
     * The hook for this block. A {@link DollyCarryable} implemented on the block itself
     * wins. Otherwise the most specific registered match is used: an exact block beats a
     * tag, a tag beats a predicate. A tie goes to the most recently registered hook.
     */
    public static Optional<DollyCarryable> hook(BlockState state) {
        if (state.getBlock() instanceof DollyCarryable carryable) return Optional.of(carryable);
        Handler best = null;
        int bestRank = -1;
        for (Handler h : HANDLERS) {
            if (!h.test.test(state)) continue;
            final int rank = h.kind.rank;
            if (rank >= bestRank) {
                bestRank = rank;
                best = h;
            }
        }
        return best == null ? Optional.empty() : Optional.of(best.handler);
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

    private enum Kind {
        PREDICATE(0),
        TAG(1),
        BLOCK(2);

        final int rank;

        Kind(int rank) {
            this.rank = rank;
        }
    }

    private record Handler(Kind kind, Predicate<BlockState> test, DollyCarryable handler) {
    }
}
