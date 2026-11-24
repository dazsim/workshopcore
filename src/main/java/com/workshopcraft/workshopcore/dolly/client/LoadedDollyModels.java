package com.workshopcraft.workshopcore.dolly.client;

import com.workshopcraft.workshopcore.CoreFeatures;
import com.workshopcraft.workshopcore.Ids;
import com.workshopcraft.workshopcore.WorkshopCore;
import com.workshopcraft.workshopcore.dolly.Dollies;
import com.workshopcraft.workshopcore.machine.internal.FeatureState;

public final class LoadedDollyModels {
    private LoadedDollyModels() {
    }

    public static void registerFabric() {
        if (!FeatureState.requested(CoreFeatures.DOLLY)) return;
        //? if fabric && >=26.1 {
        /*net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin.register(ctx ->
                ctx.modifyItemModelAfterBake().register((model, context) -> {
                    if (!Dollies.ITEM_ID.equals(context.itemId())) return model;
                    return new LoadedDollyItemModel(model);
                }));*/
        //?} else if fabric && >=1.20.5 {
        /*net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry.INSTANCE.register(
                Dollies.item(), LoadedDollyRenderer::render);
        net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin.register(ctx ->
                ctx.modifyModelAfterBake().register((model, context) -> {
                    if (model == null) return model;
                    final var resourceId = context.resourceId();
                    if (resourceId != null && (resourceId.equals(Dollies.ITEM_ID)
                            || resourceId.equals(Ids.of(WorkshopCore.MOD_ID, "item/dolly")))) {
                        return new LoadedDollyBakedModel(model);
                    }
                    final var top = context.topLevelId();
                    if (top != null && "inventory".equals(top.getVariant()) && Dollies.ITEM_ID.equals(top.id())) {
                        return new LoadedDollyBakedModel(model);
                    }
                    return model;
                }));*/
        //?} else if fabric {
        /*net.minecraft.client.renderer.item.ItemProperties.register(
                Dollies.item(),
                Ids.of(WorkshopCore.MOD_ID, "loaded"),
                (stack, level, entity, seed) -> Dollies.carried(stack).isPresent() ? 1.0F : 0.0F);*/
        //?}
    }

    //? if neoforge && >=26.1 {
    public static void wrapNeo(net.neoforged.neoforge.client.event.ModelEvent.ModifyBakingResult event) {
        if (!FeatureState.requested(CoreFeatures.DOLLY)) return;
        final var models = event.getBakingResult().itemStackModels();
        final var base = models.get(Dollies.ITEM_ID);
        if (base != null) models.put(Dollies.ITEM_ID, new LoadedDollyItemModel(base));
    }
    //?} else if neoforge && >=1.20.5 {
    /*public static void wrapNeo(net.neoforged.neoforge.client.event.ModelEvent.ModifyBakingResult event) {
        if (!FeatureState.requested(CoreFeatures.DOLLY)) return;
        final var models = event.getModels();
        final var key = new net.minecraft.client.resources.model.ModelResourceLocation(Dollies.ITEM_ID, "inventory");
        final var base = models.get(key);
        if (base != null) models.put(key, new LoadedDollyBakedModel(base));
    }

    public static void registerNeoExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        if (!FeatureState.requested(CoreFeatures.DOLLY)) return;
        event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return LoadedDollyRenderer.get();
            }
        }, Dollies.item());
    }*/
    //?} else if forge {
    /*public static void registerForgeProperties() {
        if (!FeatureState.requested(CoreFeatures.DOLLY)) return;
        net.minecraft.client.renderer.item.ItemProperties.register(
                Dollies.item(),
                Ids.of(WorkshopCore.MOD_ID, "loaded"),
                (stack, level, entity, seed) -> Dollies.carried(stack).isPresent() ? 1.0F : 0.0F);
    }*/
    //?}
}
