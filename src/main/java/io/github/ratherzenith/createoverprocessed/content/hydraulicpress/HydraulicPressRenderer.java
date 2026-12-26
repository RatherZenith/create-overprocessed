package io.github.ratherzenith.createoverprocessed.content.hydraulicpress;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.press.PressingBehaviour;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.platform.ForgeCatnipServices;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraftforge.fluids.FluidStack;

import io.github.ratherzenith.createoverprocessed.content.HydraulicPressContent;

/**
 * Block entity renderer for the hydraulic press.
 *
 * <p>Draws the fluid level in the two sight windows (always, since Flywheel does not render
 * fluids), and - when Flywheel visualization is off - the shaft and the translating press head.
 */
public class HydraulicPressRenderer extends KineticBlockEntityRenderer<HydraulicPressBlockEntity> {

    /** The two 6x6 sheets sit inside the side tanks - i.e. on the block's facing sides. */
    private static final float SHEET_MIN_Z = 5 / 16f;
    private static final float SHEET_MAX_Z = 11 / 16f;
    private static final float SHEET_MIN_Y = 5 / 16f;
    private static final float SHEET_HEIGHT = 6 / 16f;
    /** Thickness of the thin fluid sheet placed in each tank. */
    private static final float SHEET_THICKNESS = 1 / 16f;
    /** Each sheet sits one pixel inside the block boundary. */
    private static final float SHEET_INSET = 1 / 16f;

    public HydraulicPressRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRenderOffScreen(HydraulicPressBlockEntity be) {
        return true;
    }

    @Override
    protected void renderSafe(HydraulicPressBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
        renderFluidWindows(be, ms, buffer, light);

        if (VisualizationManager.supportsVisualization(be.getLevel()))
            return;

        PressingBehaviour pressingBehaviour = be.getPressingBehaviour();
        float renderedHeadOffset = pressingBehaviour.getRenderedHeadOffset(partialTicks)
            * pressingBehaviour.mode.headOffset;

        CachedBuffers.partial(HydraulicPressContent.HYDRAULIC_PRESS_HEAD, be.getBlockState())
            .translate(0, -renderedHeadOffset, 0)
            .light(light)
            .renderInto(ms, buffer.getBuffer(RenderType.cutoutMipped()));
    }

    /**
     * Renders the fluid level inside the casing's two side tanks. The tanks sit on the block's
     * facing sides, so the sheets are parallel to the facing and rotate with it. Each sheet is a
     * thin vertical 6x6 plane, inset one pixel from the block boundary, that grows upwards from the
     * bottom of the tank according to the fill percentage and uses the fluid's own still texture, so
     * the fluid type is recognisable.
     */
    private void renderFluidWindows(HydraulicPressBlockEntity be, PoseStack ms, MultiBufferSource buffer, int light) {
        FluidStack fluid = be.tank.getFluid();
        if (fluid.isEmpty())
            return;

        float fill = Mth.clamp(fluid.getAmount() / (float) HydraulicPressBlockEntity.TANK_CAPACITY, 0, 1);
        if (fill <= 0)
            return;

        float yMax = SHEET_MIN_Y + SHEET_HEIGHT * fill;

        // Rotate around the block centre by the same y rotation the blockstate applies to the model,
        // so the two sheets always stay on the facing sides as the block is turned.
        ms.pushPose();
        ms.translate(.5f, .5f, .5f);
        ms.mulPose(Axis.YP.rotationDegrees(-windowAngle(be.getBlockState())));
        ms.translate(-.5f, -.5f, -.5f);

        // One sheet per tank; both are inset one pixel from their side of the block.
        float maxX = 1 - SHEET_INSET;
        ForgeCatnipServices.FLUID_RENDERER.renderFluidBox(fluid, maxX - SHEET_THICKNESS, SHEET_MIN_Y,
            SHEET_MIN_Z, maxX, yMax, SHEET_MAX_Z, buffer, ms, light, false, false);
        float minX = SHEET_INSET;
        ForgeCatnipServices.FLUID_RENDERER.renderFluidBox(fluid, minX, SHEET_MIN_Y, SHEET_MIN_Z,
            minX + SHEET_THICKNESS, yMax, SHEET_MAX_Z, buffer, ms, light, false, false);

        ms.popPose();
    }

    /** The y rotation (degrees) the blockstate applies to the casing model. */
    private static float windowAngle(BlockState state) {
        return switch (state.getValue(HorizontalKineticBlock.HORIZONTAL_FACING)) {
            case SOUTH -> 90;
            case WEST -> 180;
            case NORTH -> 270;
            default -> 0; // EAST
        };
    }

    @Override
    protected BlockState getRenderedBlockState(HydraulicPressBlockEntity be) {
        return shaft(getRotationAxisOf(be));
    }
}
