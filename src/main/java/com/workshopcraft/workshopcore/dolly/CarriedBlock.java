package com.workshopcraft.workshopcore.dolly;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * A block the dolly is carrying: the block, its state properties, the unstripped
 * block-entity compound (empty for an ender chest), and any extra parts at relative
 * offsets. Field names are {@code block}, {@code state}, {@code data} and {@code parts}.
 * Old Simple Barrels values ({@code block}/{@code data} with no state, or 1.20.1
 * {@code Block}/{@code Data}) are accepted when reading.
 */
public record CarriedBlock(Block block, CompoundTag state, CompoundTag data, List<CarriedPart> parts) {
    //? if >=1.20.5 {
    public static final com.mojang.serialization.Codec<CarriedBlock> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(CarriedBlock::block),
            CompoundTag.CODEC.optionalFieldOf("state", new CompoundTag()).forGetter(CarriedBlock::state),
            CompoundTag.CODEC.optionalFieldOf("data", new CompoundTag()).forGetter(CarriedBlock::data),
            CarriedPart.CODEC.listOf().optionalFieldOf("parts", List.of()).forGetter(CarriedBlock::parts)
    ).apply(i, CarriedBlock::new));

    public static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, CarriedBlock> STREAM_CODEC =
            net.minecraft.network.codec.StreamCodec.composite(
                    net.minecraft.network.codec.ByteBufCodecs.registry(net.minecraft.core.registries.Registries.BLOCK), CarriedBlock::block,
                    //? if >=26.1 {
                    net.minecraft.network.codec.ByteBufCodecs.TRUSTED_COMPOUND_TAG, CarriedBlock::state,
                    net.minecraft.network.codec.ByteBufCodecs.TRUSTED_COMPOUND_TAG, CarriedBlock::data,
                    //?} else {
                    /*net.minecraft.network.codec.ByteBufCodecs.COMPOUND_TAG, CarriedBlock::state,
                    net.minecraft.network.codec.ByteBufCodecs.COMPOUND_TAG, CarriedBlock::data,*/
                    //?}
                    CarriedPart.STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list()), CarriedBlock::parts,
                    CarriedBlock::new);
    //?}

    public CarriedBlock(Block block, CompoundTag state, CompoundTag data) {
        this(block, state, data, List.of());
    }

    public CarriedBlock {
        state = state == null ? new CompoundTag() : state.copy();
        data = data == null ? new CompoundTag() : data.copy();
        parts = parts == null || parts.isEmpty() ? List.of() : List.copyOf(parts);
    }

    public static CarriedBlock of(BlockState blockState, CompoundTag data) {
        return of(blockState, data, List.of());
    }

    public static CarriedBlock of(BlockState blockState, CompoundTag data, List<CarriedPart> parts) {
        return new CarriedBlock(blockState.getBlock(), writeState(blockState), data, parts);
    }

    public BlockState blockState() {
        return applyState(block, state);
    }

    static BlockState applyState(Block block, CompoundTag state) {
        BlockState out = block.defaultBlockState();
        if (state == null || state.isEmpty()) return out;
        //? if >=26.1 {
        for (String name : state.keySet()) {
        //?} else {
        /*for (String name : state.getAllKeys()) {*/
        //?}
            Property<?> property = block.getStateDefinition().getProperty(name);
            if (property != null) out = set(out, property, string(state, name));
        }
        return out;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("block", id(block).toString());
        if (!state.isEmpty()) tag.put("state", state.copy());
        if (!data.isEmpty()) tag.put("data", data.copy());
        if (!parts.isEmpty()) {
            ListTag list = new ListTag();
            for (CarriedPart part : parts) list.add(part.save());
            tag.put("parts", list);
        }
        return tag;
    }

    public static Optional<CarriedBlock> load(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return Optional.empty();
        String id = firstString(tag, "block", "Block");
        if (id.isEmpty()) return Optional.empty();
        Identifier parsed = Identifier.tryParse(id);
        if (parsed == null) return Optional.empty();
        //? if >=26.1 {
        Block block = BuiltInRegistries.BLOCK.getValue(parsed);
        //?} else {
        /*if (!BuiltInRegistries.BLOCK.containsKey(parsed)) return Optional.empty();
        Block block = BuiltInRegistries.BLOCK.get(parsed);*/
        //?}
        if (block == null || block == Blocks.AIR) return Optional.empty();
        CompoundTag props = child(tag, "state");
        CompoundTag data = child(tag, "data");
        if (data.isEmpty()) data = child(tag, "Data");
        return Optional.of(new CarriedBlock(block, props, data, loadParts(tag)));
    }

    public static CompoundTag writeState(BlockState state) {
        CompoundTag tag = new CompoundTag();
        for (Property<?> property : state.getProperties()) {
            tag.putString(property.getName(), getName(property, state.getValue(property)));
        }
        return tag;
    }

    private static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    static String string(CompoundTag tag, String key) {
        //? if >=26.1 {
        return tag.getStringOr(key, "");
        //?} else {
        /*return tag.getString(key);*/
        //?}
    }

    private static String firstString(CompoundTag tag, String a, String b) {
        String s = string(tag, a);
        return !s.isEmpty() ? s : string(tag, b);
    }

    static CompoundTag child(CompoundTag tag, String key) {
        //? if >=26.1 {
        return tag.getCompound(key).orElse(new CompoundTag()).copy();
        //?} else {
        /*return tag.contains(key) ? tag.getCompound(key).copy() : new CompoundTag();*/
        //?}
    }

    private static List<CarriedPart> loadParts(CompoundTag tag) {
        List<CarriedPart> out = new ArrayList<>();
        //? if >=26.1 {
        ListTag list = tag.getList("parts").orElse(new ListTag());
        //?} else {
        /*ListTag list = tag.contains("parts", Tag.TAG_LIST) ? tag.getList("parts", Tag.TAG_COMPOUND) : new ListTag();*/
        //?}
        for (int i = 0; i < list.size(); i++) {
            //? if >=26.1 {
            CompoundTag part = list.getCompound(i).orElse(new CompoundTag());
            //?} else {
            /*CompoundTag part = list.getCompound(i);*/
            //?}
            CarriedPart loaded = CarriedPart.load(part);
            if (loaded != null) out.add(loaded);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Comparable<T>> String getName(Property<T> property, Comparable<?> value) {
        return property.getName((T) value);
    }

    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> property, String name) {
        return property.getValue(name).map(v -> state.setValue(property, v)).orElse(state);
    }
}
