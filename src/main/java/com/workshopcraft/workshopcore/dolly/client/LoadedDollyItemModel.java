package com.workshopcraft.workshopcore.dolly.client;

//? if >=26.1 {
import com.mojang.blaze3d.vertex.PoseStack;
import com.workshopcraft.workshopcore.dolly.CarriedBlock;
import com.workshopcraft.workshopcore.dolly.Dollies;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Renders the carried block state on the dolly bed when the item is loaded. */
public final class LoadedDollyItemModel implements ItemModel {
    static final Matrix4f CARRY = new Matrix4f().translation(0.21875F, 0.1F, 0.03125F).scale(0.5625F);

    private static final SpecialModelRenderer<BlockState> BLOCK = new SpecialModelRenderer<>() {
        @Override
        public BlockState extractArgument(ItemStack stack) {
            return Dollies.carried(stack).map(CarriedBlock::blockState).orElse(null);
        }

        @Override
        public void submit(
                BlockState state,
                PoseStack pose,
                SubmitNodeCollector collector,
                int light,
                int overlay,
                boolean foil,
                int outline) {
            if (state == null || state.isAir()) return;
            final BlockModelRenderState scratch = new BlockModelRenderState();
            Minecraft.getInstance().getModelManager().getBlockModelSet().get(state).update(scratch, state, BlockDisplayContext.create(), 42L);
            scratch.submit(pose, collector, light, overlay, outline);
        }

        @Override
        public void getExtents(Consumer<Vector3fc> out) {
            out.accept(new Vector3f(0.0F, 0.0F, 0.0F));
            out.accept(new Vector3f(1.0F, 1.0F, 1.0F));
        }
    };

    private final ItemModel empty;

    public LoadedDollyItemModel(ItemModel empty) {
        this.empty = empty;
    }

    @Override
    public void update(
            ItemStackRenderState state,
            ItemStack stack,
            ItemModelResolver resolver,
            ItemDisplayContext context,
            ClientLevel level,
            ItemOwner owner,
            int seed) {
        empty.update(state, stack, resolver, context, level, owner, seed);
        final var carried = Dollies.carried(stack);
        if (carried.isEmpty()) return;
        state.appendModelIdentityElement(carried.get());
        state.setOversizedInGui(true);
        final ItemStackRenderState.LayerRenderState layer = state.newLayer();
        layer.setLocalTransform(CARRY);
        // Each layer applies its own item display transform. Use the dolly model's
        // so the carried block follows third person, first person, ground, GUI, fixed and head.
        layer.setItemTransform(DollyDisplays.get(context));
        layer.setExtents(() -> new Vector3fc[] {new Vector3f(0.0F, 0.0F, 0.0F), new Vector3f(1.0F, 1.0F, 1.0F)});
        layer.setupSpecialModel(BLOCK, carried.get().blockState());
    }
}
//?} else {
/*public final class LoadedDollyItemModel {
    private LoadedDollyItemModel() {
    }
}*/
//?}
