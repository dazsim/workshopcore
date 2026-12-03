package com.workshopcraft.workshopcore.radiation;

import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** Profile id attached to a living entity. Survives save and load. Not API. */
public final class RadiationStorage {
    public static final Identifier KEY = Ids.of(WorkshopCore.MOD_ID, "radiation_profile");
    public static final String NBT_KEY = "WorkshopCoreRadiationProfile";

    //? if neoforge {
    public static final net.neoforged.neoforge.attachment.AttachmentType<Identifier> ATTACHMENT =
            net.neoforged.neoforge.attachment.AttachmentType.builder(() -> RadiationProfiles.DEFAULT_ID)
                    //? if >=26.1 {
                    .serialize(Identifier.CODEC.fieldOf("id"))
                    //?} else {
                    /*.serialize(Identifier.CODEC)*/
                    //?}
                    .build();
    //?}

    private RadiationStorage() {
    }

    public static @Nullable Identifier get(LivingEntity entity) {
        //? if neoforge {
        if (entity.hasData(ATTACHMENT)) return entity.getData(ATTACHMENT);
        return null;
        //?} else if forge {
        /*if (!entity.getPersistentData().contains(NBT_KEY)) return null;
        Identifier id = Identifier.tryParse(entity.getPersistentData().getString(NBT_KEY));
        return id;
        *///?} else {
        /*return FabricStore.get(entity);
        *///?}
    }

    public static void set(LivingEntity entity, Identifier id) {
        if (id == null) id = RadiationProfiles.DEFAULT_ID;
        //? if neoforge {
        entity.setData(ATTACHMENT, id);
        //?} else if forge {
        /*entity.getPersistentData().putString(NBT_KEY, id.toString());
        *///?} else {
        /*FabricStore.set(entity, id);
        *///?}
    }

    public static void clear(LivingEntity entity) {
        //? if neoforge {
        entity.removeData(ATTACHMENT);
        //?} else if forge {
        /*entity.getPersistentData().remove(NBT_KEY);
        *///?} else {
        /*FabricStore.clear(entity);
        *///?}
    }

    //? if fabric {
    /*public static final class FabricStore {
        private static final java.util.Map<LivingEntity, Identifier> MAP = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

        private FabricStore() {
        }

        public static @Nullable Identifier get(LivingEntity entity) {
            return MAP.get(entity);
        }

        public static void set(LivingEntity entity, Identifier id) {
            MAP.put(entity, id);
        }

        public static void clear(LivingEntity entity) {
            MAP.remove(entity);
        }
    }
    *///?}
}
