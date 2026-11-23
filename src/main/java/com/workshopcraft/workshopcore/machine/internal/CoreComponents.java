package com.workshopcraft.workshopcore.machine.internal;

import com.mojang.serialization.Codec;
import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import java.util.function.BiConsumer;
import net.minecraft.resources.Identifier;
//? if >=1.20.5 {
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
//?} else {
/*import com.workshopcraft.workshopcore.compat.component.DataComponentType;
*///?}

/** Core's own machine item components (workshopcore:energy and friends). Always registered. Not API. */
public final class CoreComponents {
    /** 1.20.1 item and block entity NBT key for Core's components. */
    public static final String STORAGE = "WorkshopCore";

    //? if >=1.20.5 {
    public static final DataComponentType<Integer> ENERGY = DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build();
    public static final DataComponentType<String> WORKTOP = DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build();
    public static final DataComponentType<String> UPGRADES = DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build();
    public static final DataComponentType<String> DRIVE = DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build();
    public static final DataComponentType<String> BOARD = DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build();
    public static final DataComponentType<String> PANELS = DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build();
    public static final DataComponentType<String> FLUIDS = DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build();
    //?} else {
    /*public static final DataComponentType<Integer> ENERGY = new DataComponentType<>(Codec.INT, STORAGE, "energy");
    public static final DataComponentType<String> WORKTOP = new DataComponentType<>(Codec.STRING, STORAGE, "worktop");
    public static final DataComponentType<String> UPGRADES = new DataComponentType<>(Codec.STRING, STORAGE, "upgrades");
    public static final DataComponentType<String> DRIVE = new DataComponentType<>(Codec.STRING, STORAGE, "drive");
    public static final DataComponentType<String> BOARD = new DataComponentType<>(Codec.STRING, STORAGE, "board");
    public static final DataComponentType<String> PANELS = new DataComponentType<>(Codec.STRING, STORAGE, "panels");
    public static final DataComponentType<String> FLUIDS = new DataComponentType<>(Codec.STRING, STORAGE, "fluids");
    *///?}

    private CoreComponents() {
    }

    public static void register(BiConsumer<Identifier, DataComponentType<?>> registry) {
        //? if >=1.20.5 {
        registry.accept(Ids.of(WorkshopCore.MOD_ID, "energy"), ENERGY);
        registry.accept(Ids.of(WorkshopCore.MOD_ID, "worktop"), WORKTOP);
        registry.accept(Ids.of(WorkshopCore.MOD_ID, "upgrades"), UPGRADES);
        registry.accept(Ids.of(WorkshopCore.MOD_ID, "drive"), DRIVE);
        registry.accept(Ids.of(WorkshopCore.MOD_ID, "board"), BOARD);
        registry.accept(Ids.of(WorkshopCore.MOD_ID, "panels"), PANELS);
        registry.accept(Ids.of(WorkshopCore.MOD_ID, "fluids"), FLUIDS);
        //?}
    }
}
