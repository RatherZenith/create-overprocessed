package io.github.ratherzenith.createoverprocessed.content.steampress;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.kinetics.press.PressingBehaviour;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

import io.github.ratherzenith.createoverprocessed.content.SteamPressContent;

/**
 * Fallback renderer for the steam press (used when Flywheel visualization is off).
 *
 * <p>The head is drawn exactly like the mechanical press head: translated down by the press cycle.
 * The flywheel geometry lives in the block model itself; there is no separate rotating partial.
 */
public class SteamPressRenderer extends SafeBlockEntityRenderer<SteamPressBlockEntity> {

    public SteamPressRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(SteamPressBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        if (VisualizationManager.supportsVisualization(be.getLevel()))
            return;

        BlockState state = be.getBlockState();
        VertexConsumer vb = buffer.getBuffer(RenderType.cutoutMipped());

        PressingBehaviour pressingBehaviour = be.getPressingBehaviour();
        // The press block is a full cube, so the packed light at the block position itself is dark.
        // The visible part of the ram hangs below the block; sample the air space below instead.
        int headLight = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().below());
        // The steam press head model sits two pixels lower than Create's press head; shorten the
        // stroke so the bottom stop point on depots and belts is two pixels higher.
        float headOffset = renderedHeadOffset(pressingBehaviour, partialTicks);
        CachedBuffers.partial(SteamPressContent.STEAM_PRESS_HEAD, state)
            .translate(0, -headOffset, 0)
            .light(headLight)
            .renderInto(ms, vb);
    }

    /** Head travel for the model, shortened by two pixels at the bottom stop. */
    static float renderedHeadOffset(PressingBehaviour pressingBehaviour, float partialTicks) {
        float travel = Math.max(0f, pressingBehaviour.mode.headOffset - 2f / 16f);
        return pressingBehaviour.getRenderedHeadOffset(partialTicks) * travel;
    }

    @Override
    public boolean shouldRenderOffScreen(SteamPressBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
