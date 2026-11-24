package com.workshopcraft.workshopcore.dolly;

import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * A block the dolly is carrying: the block, its state properties, and the unstripped
 * block-entity compound (empty for an ender chest). Field names are {@code block},
 * {@code state} and {@code data}. Old Simple Barrels values ({@code block}/{@code data}
 * with no state, or 1.20.1 {@code Block}/{@code Data}) are accepted when reading.
 */
public record CarriedBlock(Block block, CompoundTag state, CompoundTag data) {
    //? if >=1.20.5 {
    public static final com.mojang.serialization.Codec<CarriedBlock> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(CarriedBlock::block),
            CompoundTag.CODEC.optionalFieldOf("state", new CompoundTag()).forGetter(CarriedBlock::state),
            CompoundTag.CODEC.optionalFieldOf("data", new CompoundTag()).forGetter(CarriedBlock::data)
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
                    CarriedBlock::new);
    //?}

    public CarriedBlock {
        state = state == null ? new CompoundTag() : state.copy();
        data = data == null ? new CompoundTag() : data.copy();
    }

    public static CarriedBlock of(BlockState blockState, CompoundTag data) {
        return new CarriedBlock(blockState.getBlock(), writeState(blockState), data);
    }

    public BlockState blockState() {
        BlockState out = block.defaultBlockState();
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
        return Optional.of(new CarriedBlock(block, props, data));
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

    private static String string(CompoundTag tag, String key) {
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

    private static CompoundTag child(CompoundTag tag, String key) {
        //? if >=26.1 {
        return tag.getCompound(key).orElse(new CompoundTag()).copy();
        //?} else {
        /*return tag.contains(key) ? tag.getCompound(key).copy() : new CompoundTag();*/
        //?}
    }

    @SuppressWarnings("unchecked")
    private static <T extends Comparable<T>> String getName(Property<T> property, Comparable<?> value) {
        return property.getName((T) value);
    }

    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> property, String name) {
        return property.getValue(name).map(v -> state.setValue(property, v)).orElse(state);
    }
}
