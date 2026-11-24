package com.workshopcraft.workshopcore.machine;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
//? if >=1.20.5 {
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
//?} else {
/*import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
*///?}

/**
 * Exposes fluid handlers to pipes on every loader, and an optional bucket and bottle helper. Machines registered with
 * {@link Machines#expose} get theirs from {@link MachineBlockEntity#fluidAccess}; any other block entity type is
 * registered here with one call.
 */
public final class FluidTanks {
    public static final int BUCKET = 1000;
    public static final int BOTTLE = 250;

    @FunctionalInterface
    public interface Provider<T extends BlockEntity> {
        /** The handler on side (null = unsided), or null for none. */
        FluidAccess get(T be, Direction side);
    }

    public record Entry<T extends BlockEntity>(Supplier<? extends BlockEntityType<T>> type, Provider<T> provider) {
        @SuppressWarnings("unchecked")
        FluidAccess find(BlockEntity be, Direction side) {
            return provider.get((T) be, side);
        }
    }

    private static final List<Entry<?>> ENTRIES = new CopyOnWriteArrayList<>();
    private static final Map<BlockEntityType<?>, Entry<?>> BY_TYPE = new ConcurrentHashMap<>();

    private FluidTanks() {
    }

    /**
     * Registers the fluid capability for a block entity type on all loaders: FluidStorage.SIDED on Fabric,
     * Capabilities.Fluid.BLOCK (26.x) or FluidHandler.BLOCK (1.21.1) on NeoForge, FLUID_HANDLER on Forge. Call
     * from mod init, before capabilities are registered (as with {@link Machines#expose}).
     */
    public static <T extends BlockEntity> void expose(Supplier<? extends BlockEntityType<T>> type, Provider<T> provider) {
        ENTRIES.add(new Entry<>(type, provider));
        BY_TYPE.clear();
    }

    public static List<Entry<?>> exposed() {
        return ENTRIES;
    }

    /** The fluid handler a loader should hand out for be on side, or null. */
    public static FluidAccess find(BlockEntity be, Direction side) {
        if (be instanceof MachineBlockEntity m) {
            final FluidAccess a = m.fluidAccess(side);
            if (a != null) return a;
        }
        final Entry<?> e = entry(be.getType());
        return e == null ? null : e.find(be, side);
    }

    /** The registration for type, or null. */
    public static Entry<?> entry(BlockEntityType<?> type) {
        if (BY_TYPE.isEmpty() && !ENTRIES.isEmpty()) {
            for (Entry<?> e : ENTRIES) BY_TYPE.putIfAbsent(e.type().get(), e);
        }
        return BY_TYPE.get(type);
    }

    /**
     * Bucket and bottle use on a tank: a filled bucket or water bottle empties into access, an empty bucket or glass
     * bottle fills from it. Respects the tank's filter and {@link MachineTank.Io}. Returns true if the click was used,
     * false (pass) when the tank can neither take from nor give to the held container, so the item's own use runs (a
     * water bucket still places water). On the client it predicts from the filter and Io ({@link #accepts}).
     */
    public static boolean useItem(Level level, BlockPos pos, Player player, InteractionHand hand, FluidAccess access) {
        final ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty() || access == null) return false;
        final boolean water = isWaterBottle(held);
        final boolean milkBottle = CoreFluids.isMilkBottle(held);
        Fluid inBucket = water || milkBottle || held.is(Items.BUCKET) || held.is(Items.GLASS_BOTTLE) ? null : Transfer.itemFluid.of(held);
        if (inBucket == null && CoreFluids.present() && held.is(Items.MILK_BUCKET)) inBucket = CoreFluids.milk();
        final boolean bucketOf = inBucket != null && inBucket != Fluids.EMPTY && held.getItem() == inBucket.getBucket();
        if (!water && !milkBottle && !bucketOf && !held.is(Items.BUCKET) && !held.is(Items.GLASS_BOTTLE)) return false;
        if (level.isClientSide()) {
            if (water) return accepts(access, Fluids.WATER);
            if (milkBottle) return CoreFluids.present() && accepts(access, CoreFluids.milk());
            if (bucketOf) return accepts(access, inBucket);
            if (held.is(Items.GLASS_BOTTLE)) return gives(access, true) || CoreFluids.milkBottle() != null && givesMilk(access);
            return gives(access, false);
        }
        if (water) {
            if (access.fill(Fluids.WATER, BOTTLE, true) != BOTTLE) return false;
            access.fill(Fluids.WATER, BOTTLE, false);
            return done(level, pos, player, hand, held, new ItemStack(Items.GLASS_BOTTLE), access, SoundEvents.BOTTLE_EMPTY);
        }
        if (milkBottle) {
            if (!CoreFluids.present() || access.fill(CoreFluids.milk(), BOTTLE, true) != BOTTLE) return false;
            access.fill(CoreFluids.milk(), BOTTLE, false);
            return done(level, pos, player, hand, held, new ItemStack(Items.GLASS_BOTTLE), access, SoundEvents.BOTTLE_EMPTY);
        }
        if (bucketOf) {
            if (access.fill(inBucket, BUCKET, true) != BUCKET) return false;
            access.fill(inBucket, BUCKET, false);
            return done(level, pos, player, hand, held, new ItemStack(Items.BUCKET), access, SoundEvents.BUCKET_EMPTY);
        }
        if (held.is(Items.GLASS_BOTTLE)) {
            if (access.drain(Fluids.WATER, BOTTLE, true) == BOTTLE) {
                access.drain(Fluids.WATER, BOTTLE, false);
                return done(level, pos, player, hand, held, waterBottle(), access, SoundEvents.BOTTLE_FILL);
            }
            final Item bottle = CoreFluids.milkBottle();
            if (bottle != null && CoreFluids.present() && access.drain(CoreFluids.milk(), BOTTLE, true) == BOTTLE) {
                access.drain(CoreFluids.milk(), BOTTLE, false);
                return done(level, pos, player, hand, held, new ItemStack(bottle), access, SoundEvents.BOTTLE_FILL);
            }
            return false;
        }
        final Fluid f = access.drainable();
        final Item bucket = f == Fluids.EMPTY ? Items.AIR : f.getBucket();
        if (bucket == Items.AIR || access.drain(f, BUCKET, true) != BUCKET) return false;
        access.drain(f, BUCKET, false);
        return done(level, pos, player, hand, held, new ItemStack(bucket), access, SoundEvents.BUCKET_FILL);
    }

    /** Client-safe guess: some tank may take fluid ({@link FluidAccess#valid}: filter, Io, never an infinite tank). */
    public static boolean accepts(FluidAccess access, Fluid fluid) {
        for (int i = 0; i < access.tanks(); i++) if (access.valid(i, fluid)) return true;
        return false;
    }

    /** Client-safe guess: some tank may give a bucket (or a water bottle) from what it shows. */
    public static boolean gives(FluidAccess access, boolean bottle) {
        for (int i = 0; i < access.tanks(); i++) {
            final Fluid f = access.fluid(i);
            if (!access.drains(i) || f == Fluids.EMPTY || bottle && f != Fluids.WATER) continue;
            if (bottle || f.getBucket() != Items.AIR) return true;
        }
        return false;
    }

    private static boolean done(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack held, ItemStack result,
                                FluidAccess access, SoundEvent sound) {
        access.changed();
        player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, result));
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0f, 1.0f);
        return true;
    }

    /** True if stack is a bucket or bottle {@link #useItem} would try to fill or empty. */
    public static boolean isContainer(ItemStack held) {
        if (held.isEmpty()) return false;
        if (isWaterBottle(held) || CoreFluids.isMilkBottle(held) || held.is(Items.BUCKET) || held.is(Items.GLASS_BOTTLE)) return true;
        if (CoreFluids.present() && held.is(Items.MILK_BUCKET)) return true;
        final Fluid inBucket = Transfer.itemFluid.of(held);
        return inBucket != null && inBucket != Fluids.EMPTY && held.getItem() == inBucket.getBucket();
    }

    /** Client-safe guess: some tank may give milk into a milk bottle. */
    public static boolean givesMilk(FluidAccess access) {
        if (!CoreFluids.present()) return false;
        for (int i = 0; i < access.tanks(); i++) {
            if (access.drains(i) && CoreFluids.isMilk(access.fluid(i))) return true;
        }
        return false;
    }

    public static boolean isWaterBottle(ItemStack stack) {
        //? if >=1.20.5 {
        return stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
        //?} else {
        /*return stack.is(Items.POTION) && PotionUtils.getPotion(stack) == Potions.WATER;
        *///?}
    }

    public static ItemStack waterBottle() {
        //? if >=1.20.5 {
        return PotionContents.createItemStack(Items.POTION, Potions.WATER);
        //?} else {
        /*return PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
        *///?}
    }
}
