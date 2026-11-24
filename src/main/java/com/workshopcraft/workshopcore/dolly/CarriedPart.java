package com.workshopcraft.workshopcore.dolly;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** An extra block carried with the dolly, stored as an offset from the base. */
public record CarriedPart(int x, int y, int z, Block block, CompoundTag state, CompoundTag data) {
    //? if >=1.20.5 {
    public static final com.mojang.serialization.Codec<CarriedPart> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
            com.mojang.serialization.Codec.INT.fieldOf("x").forGetter(CarriedPart::x),
            com.mojang.serialization.Codec.INT.fieldOf("y").forGetter(CarriedPart::y),
            com.mojang.serialization.Codec.INT.fieldOf("z").forGetter(CarriedPart::z),
            BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(CarriedPart::block),
            CompoundTag.CODEC.optionalFieldOf("state", new CompoundTag()).forGetter(CarriedPart::state),
            CompoundTag.CODEC.optionalFieldOf("data", new CompoundTag()).forGetter(CarriedPart::data)
    ).apply(i, CarriedPart::new));

    public static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, CarriedPart> STREAM_CODEC =
            net.minecraft.network.codec.StreamCodec.composite(
                    net.minecraft.network.codec.ByteBufCodecs.VAR_INT, CarriedPart::x,
                    net.minecraft.network.codec.ByteBufCodecs.VAR_INT, CarriedPart::y,
                    net.minecraft.network.codec.ByteBufCodecs.VAR_INT, CarriedPart::z,
                    net.minecraft.network.codec.ByteBufCodecs.registry(net.minecraft.core.registries.Registries.BLOCK), CarriedPart::block,
                    //? if >=26.1 {
                    net.minecraft.network.codec.ByteBufCodecs.TRUSTED_COMPOUND_TAG, CarriedPart::state,
                    net.minecraft.network.codec.ByteBufCodecs.TRUSTED_COMPOUND_TAG, CarriedPart::data,
                    //?} else {
                    /*net.minecraft.network.codec.ByteBufCodecs.COMPOUND_TAG, CarriedPart::state,
                    net.minecraft.network.codec.ByteBufCodecs.COMPOUND_TAG, CarriedPart::data,*/
                    //?}
                    CarriedPart::new);
    //?}

    public CarriedPart {
        state = state == null ? new CompoundTag() : state.copy();
        data = data == null ? new CompoundTag() : data.copy();
    }

    public static CarriedPart of(BlockPos offset, BlockState blockState, CompoundTag data) {
        return new CarriedPart(offset.getX(), offset.getY(), offset.getZ(), blockState.getBlock(), CarriedBlock.writeState(blockState), data);
    }

    public BlockPos offset() {
        return new BlockPos(x, y, z);
    }

    public BlockState blockState() {
        return CarriedBlock.applyState(block, state);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("x", x);
        tag.putInt("y", y);
        tag.putInt("z", z);
        tag.putString("block", BuiltInRegistries.BLOCK.getKey(block).toString());
        if (!state.isEmpty()) tag.put("state", state.copy());
        if (!data.isEmpty()) tag.put("data", data.copy());
        return tag;
    }

    public static CarriedPart load(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return null;
        Identifier parsed = Identifier.tryParse(CarriedBlock.string(tag, "block"));
        if (parsed == null) return null;
        //? if >=26.1 {
        Block block = BuiltInRegistries.BLOCK.getValue(parsed);
        //?} else {
        /*if (!BuiltInRegistries.BLOCK.containsKey(parsed)) return null;
        Block block = BuiltInRegistries.BLOCK.get(parsed);*/
        //?}
        if (block == null || block == Blocks.AIR) return null;
        //? if >=26.1 {
        int x = tag.getIntOr("x", 0);
        int y = tag.getIntOr("y", 0);
        int z = tag.getIntOr("z", 0);
        //?} else {
        /*int x = tag.getInt("x");
        int y = tag.getInt("y");
        int z = tag.getInt("z");*/
        //?}
        return new CarriedPart(x, y, z, block, CarriedBlock.child(tag, "state"), CarriedBlock.child(tag, "data"));
    }
}
