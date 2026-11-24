package com.workshopcraft.workshopcore.machine;

import com.workshopcraft.workshopcore.CoreFeatures;
import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Shared milk fluid, requested with {@link CoreFeatures#MILK}. On NeoForge and Forge this is the loader's
 * {@code minecraft:milk} (Core calls {@code enableMilkFluid()}). On Fabric it is {@link #ID}
 * ({@code workshopcore:milk}). The bucket is always the vanilla milk bucket.
 */
public final class CoreFluids {
    public static final Identifier ID = Ids.of(WorkshopCore.MOD_ID, "milk");
    /** Milk bottles at 250 mB. Mods add their bottle items to this tag. Empty if no bottle exists. */
    public static final TagKey<Item> MILK_BOTTLES = TagKey.create(Registries.ITEM, Ids.of(WorkshopCore.MOD_ID, "milk_bottles"));

    private static Supplier<Fluid> milk;

    private CoreFluids() {
    }

    /** Bound by the loader when the milk feature is on. Not API. */
    public static void bind(Supplier<Fluid> supplier) {
        milk = supplier;
    }

    public static boolean present() {
        return milk != null;
    }

    /** The shared milk fluid. Throws if no mod requested {@link CoreFeatures#MILK}. */
    public static Fluid milk() {
        if (milk == null) {
            throw new IllegalStateException("workshopcore:milk is not registered because no mod requested feature 'milk'. Declare it in "
                    + CoreFeatures.METADATA_KEY + ".");
        }
        return milk.get();
    }

    public static boolean isMilk(Fluid fluid) {
        return present() && fluid != null && fluid != Fluids.EMPTY && fluid.isSame(milk());
    }

    public static boolean isMilkBottle(ItemStack stack) {
        return !stack.isEmpty() && stack.is(MILK_BOTTLES);
    }

    /** The first item in {@link #MILK_BOTTLES}, or null if the tag is empty. */
    public static Item milkBottle() {
        for (Item item : BuiltInRegistries.ITEM) {
            if (new ItemStack(item).is(MILK_BOTTLES)) return item;
        }
        return null;
    }
}
