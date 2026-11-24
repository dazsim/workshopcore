package com.workshopcraft.workshopcore.dolly.client;

//? if >=1.20.5 && <1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.workshopcraft.workshopcore.dolly.Dollies;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
        BakedModel model = mc.getItemRenderer().getModel(empty, mc.level, mc.player, 0);
        if (model instanceof LoadedDollyBakedModel wrapped) {
            model = wrapped.base();
        }
        // ItemRenderer already applied this context's display transform and the -0.5
        // centering translation before the custom renderer ran.
        renderBase(model, empty, pose, buffers, light, overlay, stack.hasFoil());
        Dollies.carried(stack).ifPresent(carried -> {
            pose.pushPose();
            pose.translate(0.21875F, 0.1F, 0.03125F);
            pose.scale(0.5625F, 0.5625F, 0.5625F);
            mc.getBlockRenderer().renderSingleBlock(carried.blockState(), pose, buffers, light, overlay);
            pose.popPose();
        });
    }

    private static void renderBase(
            BakedModel model,
            ItemStack empty,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay,
            boolean foil) {
        final RenderType type = ItemBlockRenderTypes.getRenderType(empty, true);
        final VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(buffers, type, true, foil);
        final RandomSource random = RandomSource.create();
        for (Direction direction : Direction.values()) {
            random.setSeed(42L);
            putQuads(pose, consumer, model.getQuads(null, direction, random), light, overlay);
        }
        random.setSeed(42L);
        putQuads(pose, consumer, model.getQuads(null, null, random), light, overlay);
    }

    private static void putQuads(PoseStack pose, VertexConsumer consumer, List<BakedQuad> quads, int light, int overlay) {
        final PoseStack.Pose last = pose.last();
        for (BakedQuad quad : quads) {
            consumer.putBulkData(last, quad, 1.0F, 1.0F, 1.0F, 1.0F, light, overlay);
        }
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

    BakedModel base() {
        return base;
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
