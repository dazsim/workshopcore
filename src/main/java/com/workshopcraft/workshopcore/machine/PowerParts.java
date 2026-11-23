package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Power part registry by item id, plus Core's own five parts (registered as items only when a mod requests them). */
public final class PowerParts {
    public static final TagKey<Item> TAG = TagKey.create(Registries.ITEM, Ids.of(WorkshopCore.MOD_ID, "power_parts"));
    /** Fuel-burning power parts, #workshopcore:drives/fuel. Core adds its engine; mods add their own fireboxes. */
    public static final TagKey<Item> FUEL_DRIVES = TagKey.create(Registries.ITEM, Ids.of(WorkshopCore.MOD_ID, "drives/fuel"));

    public static final PowerPart COUPLING_LV = PowerPart.builder(Ids.of(WorkshopCore.MOD_ID, "power_coupling_lv"))
            .drive(Drives.ENERGY).voltage(Voltage.LV).intake(Voltage.LV.rate()).build();
    public static final PowerPart COUPLING_MV = PowerPart.builder(Ids.of(WorkshopCore.MOD_ID, "power_coupling_mv"))
            .drive(Drives.ENERGY).voltage(Voltage.MV).intake(Voltage.MV.rate()).build();
    public static final PowerPart COUPLING_HV = PowerPart.builder(Ids.of(WorkshopCore.MOD_ID, "power_coupling_hv"))
            .drive(Drives.ENERGY).voltage(Voltage.HV).intake(Voltage.HV.rate()).build();
    public static final PowerPart GEARBOX = PowerPart.builder(Ids.of(WorkshopCore.MOD_ID, "gearbox"))
            .drive(Drives.CRANK).voltage(Voltage.LV).build();
    public static final PowerPart ENGINE = PowerPart.builder(Ids.of(WorkshopCore.MOD_ID, "engine"))
            .drive(Drives.FUEL).voltage(Voltage.LV).build();

    private static final Map<Identifier, PowerPart> PARTS = new ConcurrentHashMap<>();

    static {
        for (PowerPart p : new PowerPart[]{COUPLING_LV, COUPLING_MV, COUPLING_HV, GEARBOX, ENGINE}) PARTS.put(p.id(), p);
    }

    private PowerParts() {
    }

    /** Makes the item with this id a power part. Safe to call before the item is registered. */
    public static void register(Identifier item, PowerPart part) {
        PARTS.put(item, part);
    }

    public static void register(PowerPart part) {
        register(part.id(), part);
    }

    public static PowerPart get(Identifier item) {
        return item == null ? null : PARTS.get(item);
    }

    public static PowerPart get(ItemStack stack) {
        return stack.isEmpty() ? null : PARTS.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }
}
