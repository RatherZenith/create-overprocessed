package io.github.ratherzenith.createoverprocessed.content.magma_reactor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;

import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * Renders the 3x3 OBJ model centred on the controller block. The block state itself is invisible
 * ({@code ENTITYBLOCK_ANIMATED}), so this renderer owns the whole static model.
 */
public class MagmaReactorRenderer extends KineticBlockEntityRenderer<MagmaReactorBlockEntity> {

    public MagmaReactorRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(MagmaReactorBlockEntity be, float partialTicks, PoseStack ms,
                              MultiBufferSource buffer, int light, int overlay) {
        VertexConsumer vb = buffer.getBuffer(RenderType.cutoutMipped());

        // The reactor model only has the lower half of its drive shaft. Render Create's own
        // half-shaft partial at the bottom centre, like the bearing/fan renderers do.
        SuperByteBuffer shaft = CachedBuffers.partialFacing(
            AllPartialModels.SHAFT_HALF, be.getBlockState(), Direction.DOWN);
        renderRotatingBuffer(be, shaft, ms, vb, light);

        ms.pushPose();
        ms.translate(.5, 0, .5);
        CachedBuffers.partial(MagmaReactorPartialModels.MAGMA_REACTOR, be.getBlockState())
            .light(light)
            .renderInto(ms, vb);
        ms.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(MagmaReactorBlockEntity be) {
        return true;
    }
}
