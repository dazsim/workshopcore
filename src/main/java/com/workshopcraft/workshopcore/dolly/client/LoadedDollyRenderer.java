package com.workshopcraft.workshopcore.dolly.client;

//? if >=1.20.5 && <1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.workshopcraft.workshopcore.dolly.Dollies;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class LoadedDollyRenderer extends BlockEntityWithoutLevelRenderer {
    private static LoadedDollyRenderer instance;

    public static LoadedDollyRenderer get() {
        if (instance == null) {
            final Minecraft mc = Minecraft.getInstance();
            instance = new LoadedDollyRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels());
        }
        return instance;
    }

    private LoadedDollyRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet models) {
        super(dispatcher, models);
    }

    public static void render(
            ItemStack stack,
            ItemDisplayContext context,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        final Minecraft mc = Minecraft.getInstance();
        final ItemStack empty = new ItemStack(Dollies.item());
        final BakedModel model = mc.getItemRenderer().getModel(empty, mc.level, mc.player, 0);
        final boolean left = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        mc.getItemRenderer().render(empty, context, left, pose, buffers, light, overlay, model);
        Dollies.carried(stack).ifPresent(carried -> {
            pose.pushPose();
            pose.translate(0.21875F, 0.1F, 0.03125F);
            pose.scale(0.5625F, 0.5625F, 0.5625F);
            mc.getBlockRenderer().renderSingleBlock(carried.blockState(), pose, buffers, light, overlay);
            pose.popPose();
        });
    }

    @Override
    public void renderByItem(
            ItemStack stack,
            ItemDisplayContext context,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        render(stack, context, pose, buffers, light, overlay);
    }
}

final class LoadedDollyBakedModel implements BakedModel {
    private final BakedModel base;

    public LoadedDollyBakedModel(BakedModel base) {
        this.base = base;
    }

    @Override
    public List<net.minecraft.client.renderer.block.model.BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return base.getQuads(state, side, random);
    }

    @Override
    public boolean useAmbientOcclusion() {
        return base.useAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return base.isGui3d();
    }

    @Override
    public boolean usesBlockLight() {
        return base.usesBlockLight();
    }

    @Override
    public boolean isCustomRenderer() {
        return true;
    }

    @Override
    public net.minecraft.client.renderer.texture.TextureAtlasSprite getParticleIcon() {
        return base.getParticleIcon();
    }

    @Override
    public net.minecraft.client.renderer.block.model.ItemTransforms getTransforms() {
        return base.getTransforms();
    }

    @Override
    public net.minecraft.client.renderer.block.model.ItemOverrides getOverrides() {
        return base.getOverrides();
    }
}*/
//?} else {
public final class LoadedDollyRenderer {
    private LoadedDollyRenderer() {
    }
}
//?}
