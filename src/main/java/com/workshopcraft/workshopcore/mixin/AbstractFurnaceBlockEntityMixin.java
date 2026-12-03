package com.workshopcraft.workshopcore.mixin;

import com.workshopcraft.workshopcore.material.SaltRemainders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceBlockEntityMixin {
    //? if >=26.1 {
    @Inject(
            method = "serverTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;burn(Lnet/minecraft/core/NonNullList;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)V")
    )
    private static void workshopcore$captureRemainder(
            net.minecraft.server.level.ServerLevel level,
            BlockPos pos,
            BlockState state,
            AbstractFurnaceBlockEntity entity,
            CallbackInfo ci
    ) {
        SaltRemainders.captureInput(entity);
    }

    @Inject(
            method = "serverTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;burn(Lnet/minecraft/core/NonNullList;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)V",
                    shift = At.Shift.AFTER
            )
    )
    private static void workshopcore$applyRemainder(
            net.minecraft.server.level.ServerLevel level,
            BlockPos pos,
            BlockState state,
            AbstractFurnaceBlockEntity entity,
            CallbackInfo ci
    ) {
        SaltRemainders.applyCaptured(entity);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void workshopcore$saveRemainder(net.minecraft.world.level.storage.ValueOutput output, CallbackInfo ci) {
        ItemStack rem = SaltRemainders.get((AbstractFurnaceBlockEntity) (Object) this);
        if (rem.isEmpty()) return;
        net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(rem.getItem());
        if (id == null) return;
        output.putString(SaltRemainders.ITEM_KEY, id.toString());
        output.putInt(SaltRemainders.COUNT_KEY, rem.getCount());
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void workshopcore$loadRemainder(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
        String raw = input.getStringOr(SaltRemainders.ITEM_KEY, "");
        int count = input.getIntOr(SaltRemainders.COUNT_KEY, 0);
        SaltRemainders.set((AbstractFurnaceBlockEntity) (Object) this, stackFrom(raw, count));
    }
    //?} else if neoforge && >=1.21 {
    /*@Inject(
            method = "serverTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;burn(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/item/crafting/RecipeHolder;Lnet/minecraft/core/NonNullList;ILnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;)Z")
    )
    private static void workshopcore$captureRemainder(
            net.minecraft.world.level.Level level,
            BlockPos pos,
            BlockState state,
            AbstractFurnaceBlockEntity entity,
            CallbackInfo ci
    ) {
        SaltRemainders.captureInput(entity);
    }

    @Inject(
            method = "serverTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;burn(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/item/crafting/RecipeHolder;Lnet/minecraft/core/NonNullList;ILnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;)Z",
                    shift = At.Shift.AFTER
            )
    )
    private static void workshopcore$applyRemainder(
            net.minecraft.world.level.Level level,
            BlockPos pos,
            BlockState state,
            AbstractFurnaceBlockEntity entity,
            CallbackInfo ci
    ) {
        SaltRemainders.applyCaptured(entity);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void workshopcore$saveRemainder(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider, CallbackInfo ci) {
        writeTag(tag);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void workshopcore$loadRemainder(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider, CallbackInfo ci) {
        readTag(tag);
    }
    *///?} else if >=1.21 {
    /*@Inject(
            method = "serverTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;burn(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/item/crafting/RecipeHolder;Lnet/minecraft/core/NonNullList;I)Z")
    )
    private static void workshopcore$captureRemainder(
            net.minecraft.world.level.Level level,
            BlockPos pos,
            BlockState state,
            AbstractFurnaceBlockEntity entity,
            CallbackInfo ci
    ) {
        SaltRemainders.captureInput(entity);
    }

    @Inject(
            method = "serverTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;burn(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/item/crafting/RecipeHolder;Lnet/minecraft/core/NonNullList;I)Z",
                    shift = At.Shift.AFTER
            )
    )
    private static void workshopcore$applyRemainder(
            net.minecraft.world.level.Level level,
            BlockPos pos,
            BlockState state,
            AbstractFurnaceBlockEntity entity,
            CallbackInfo ci
    ) {
        SaltRemainders.applyCaptured(entity);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void workshopcore$saveRemainder(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider, CallbackInfo ci) {
        writeTag(tag);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void workshopcore$loadRemainder(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider, CallbackInfo ci) {
        readTag(tag);
    }
    *///?} else {
    /*@Inject(
            method = "serverTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;burn(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/item/crafting/Recipe;Lnet/minecraft/core/NonNullList;I)Z")
    )
    private static void workshopcore$captureRemainder(
            net.minecraft.world.level.Level level,
            BlockPos pos,
            BlockState state,
            AbstractFurnaceBlockEntity entity,
            CallbackInfo ci
    ) {
        SaltRemainders.captureInput(entity);
    }

    @Inject(
            method = "serverTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;burn(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/item/crafting/Recipe;Lnet/minecraft/core/NonNullList;I)Z",
                    shift = At.Shift.AFTER
            )
    )
    private static void workshopcore$applyRemainder(
            net.minecraft.world.level.Level level,
            BlockPos pos,
            BlockState state,
            AbstractFurnaceBlockEntity entity,
            CallbackInfo ci
    ) {
        SaltRemainders.applyCaptured(entity);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void workshopcore$saveRemainder(net.minecraft.nbt.CompoundTag tag, CallbackInfo ci) {
        writeTag(tag);
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void workshopcore$loadRemainder(net.minecraft.nbt.CompoundTag tag, CallbackInfo ci) {
        readTag(tag);
    }
    *///?}

    @Inject(method = "getSlotsForFace", at = @At("RETURN"), cancellable = true)
    private void workshopcore$remainderSlot(Direction direction, CallbackInfoReturnable<int[]> cir) {
        if (direction != Direction.DOWN) return;
        int[] slots = cir.getReturnValue();
        if (slots == null) return;
        for (int slot : slots) if (slot == SaltRemainders.SLOT) return;
        int[] next = new int[slots.length + 1];
        System.arraycopy(slots, 0, next, 0, slots.length);
        next[slots.length] = SaltRemainders.SLOT;
        cir.setReturnValue(next);
    }

    @Inject(method = "canTakeItemThroughFace", at = @At("HEAD"), cancellable = true)
    private void workshopcore$takeRemainder(int slot, ItemStack stack, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (slot == SaltRemainders.SLOT) cir.setReturnValue(true);
    }

    //? if neoforge && >=26.1 {
    @Inject(method = "setItem(ILnet/minecraft/world/item/ItemStack;Z)V", at = @At("HEAD"), cancellable = true)
    private void workshopcore$setRemainderSlot(int slot, ItemStack stack, boolean insideTransaction, CallbackInfo ci) {
        if (slot != SaltRemainders.SLOT) return;
        SaltRemainders.set((AbstractFurnaceBlockEntity) (Object) this, stack);
        ci.cancel();
    }
    //?} else if >=1.21 {
    /*@Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
    private void workshopcore$setRemainderSlot(int slot, ItemStack stack, CallbackInfo ci) {
        if (slot != SaltRemainders.SLOT) return;
        SaltRemainders.set((AbstractFurnaceBlockEntity) (Object) this, stack);
        ci.cancel();
    }
    *///?}

    //? if <1.21 {
    /*@Inject(method = "getItem", at = @At("HEAD"), cancellable = true)
    private void workshopcore$getRemainder(int slot, CallbackInfoReturnable<ItemStack> cir) {
        if (slot == SaltRemainders.SLOT) cir.setReturnValue(SaltRemainders.get((AbstractFurnaceBlockEntity) (Object) this));
    }

    @Inject(method = "removeItem", at = @At("HEAD"), cancellable = true)
    private void workshopcore$removeRemainder(int slot, int amount, CallbackInfoReturnable<ItemStack> cir) {
        if (slot == SaltRemainders.SLOT) cir.setReturnValue(SaltRemainders.remove((AbstractFurnaceBlockEntity) (Object) this, amount));
    }

    @Inject(method = "removeItemNoUpdate", at = @At("HEAD"), cancellable = true)
    private void workshopcore$takeRemainderStack(int slot, CallbackInfoReturnable<ItemStack> cir) {
        if (slot != SaltRemainders.SLOT) return;
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) (Object) this;
        ItemStack taken = SaltRemainders.get(furnace).copy();
        SaltRemainders.set(furnace, ItemStack.EMPTY);
        cir.setReturnValue(taken);
    }

    @Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
    private void workshopcore$setRemainder(int slot, ItemStack stack, CallbackInfo ci) {
        if (slot != SaltRemainders.SLOT) return;
        SaltRemainders.set((AbstractFurnaceBlockEntity) (Object) this, stack);
        ci.cancel();
    }
    *///?}

    //? if <26.1 {
    /*private void writeTag(net.minecraft.nbt.CompoundTag tag) {
        ItemStack rem = SaltRemainders.get((AbstractFurnaceBlockEntity) (Object) this);
        if (rem.isEmpty()) return;
        net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(rem.getItem());
        if (id == null) return;
        tag.putString(SaltRemainders.ITEM_KEY, id.toString());
        tag.putInt(SaltRemainders.COUNT_KEY, rem.getCount());
    }

    private void readTag(net.minecraft.nbt.CompoundTag tag) {
        String raw = tag.getString(SaltRemainders.ITEM_KEY);
        int count = tag.getInt(SaltRemainders.COUNT_KEY);
        SaltRemainders.set((AbstractFurnaceBlockEntity) (Object) this, stackFrom(raw, count));
    }
    *///?}

    private static ItemStack stackFrom(String raw, int count) {
        if (raw == null || raw.isEmpty() || count <= 0) return ItemStack.EMPTY;
        net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(raw);
        if (id == null || !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(id)) return ItemStack.EMPTY;
        //? if >=26.1 {
        net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
        //?} else {
        /*net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);
        *///?}
        if (item == null || item == net.minecraft.world.item.Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(item, count);
    }
}
