package io.github.ratherzenith.createoverprocessed.content.bathin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour.TankSegment;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.transform.TransformStack;

import io.github.ratherzenith.createoverprocessed.content.BathinContent;

import net.createmod.catnip.data.IntAttached;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.createmod.catnip.platform.ForgeCatnipServices;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.fluids.FluidStack;

/**
 * Vanilla fallback renderer, used only when Flywheel visualization is off. Draws the through-shaft
 * and the mixer, the fluid surface (CPU, like the basin), and the basin-style animation of items
 * being pushed out of the canal.
 */
public class BathinRenderer extends KineticBlockEntityRenderer<BathinBlockEntity> {

    public BathinRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(BathinBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        if (!VisualizationManager.supportsVisualization(be.getLevel())) {
            BlockState state = be.getBlockState();
            Axis axis = KineticBlockEntityRenderer.getRotationAxisOf(be);
            VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.cutoutMipped());

            // Through-shaft: the vanilla shaft model of the current axis. The "shaft" partial is
            // authored around Y, so spinning that one around X/Z would tumble it rather than rotate
            // it; the block model of AllBlocks.SHAFT is oriented per axis instead.
            renderRotatingKineticBlock(be, KineticBlockEntityRenderer.shaft(axis), ms, vertexConsumer, light);

            // The mixer is authored around X. Partial models are drawn as authored (no blockstate
            // rotation is applied to them), so on the Z axis it must be turned onto Z before the
            // kinetic spin is applied.
            SuperByteBuffer mixer = CachedBuffers.partial(BathinContent.BATHIN_MIXER, state);
            if (axis == Axis.Z)
                mixer.rotateCentered(AngleHelper.rad(90), Direction.UP);
            renderRotatingBuffer(be, mixer, ms, vertexConsumer, light);
        }
        renderFluids(be, partialTicks, ms, buffer, light);
        renderOutputItems(be, partialTicks, ms, buffer, light, overlay);
    }

    /** Same movement as the basin's spout animation: items arc out of the canal towards the output. */
    private void renderOutputItems(BathinBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                                   int light, int overlay) {
        BlockState blockState = be.getBlockState();
        if (!(blockState.getBlock() instanceof BathinBlock))
            return;

        Direction direction = blockState.getValue(BathinBlock.FACING);
        Vec3 directionVec = Vec3.atLowerCornerOf(direction.getNormal());
        Vec3 outVec = VecHelper.getCenterOf(BlockPos.ZERO)
            .add(directionVec.scale(.55)
                .subtract(0, 1 / 2f, 0));

        for (IntAttached<ItemStack> intAttached : be.visualizedOutputItems) {
            float progress = 1 - (intAttached.getFirst() - partialTicks) / BathinBlockEntity.OUTPUT_ANIMATION_TIME;

            ms.pushPose();
            TransformStack.of(ms)
                .translate(outVec)
                .translate(new Vec3(0, Math.max(-.55f, -(progress * progress * 2)), 0))
                .translate(directionVec.scale(progress * .5f))
                .rotateYDegrees(AngleHelper.horizontalAngle(direction))
                .rotateXDegrees(progress * 180);

            Minecraft mc = Minecraft.getInstance();
            mc.getItemRenderer()
                .renderStatic(intAttached.getValue(), ItemDisplayContext.GROUND, light, overlay, ms, buffer,
                    mc.level, 0);
            ms.popPose();
        }
    }

    private void renderFluids(BathinBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light) {
        if (be.tank == null)
            return;
        float total = be.getTotalFluidUnits(partialTicks);
        if (total < 1)
            return;

        float fluidLevel = Mth.clamp(total / (float) BathinBlockEntity.TANK_CAPACITY, 0, 1);
        fluidLevel = 1 - (1 - fluidLevel) * (1 - fluidLevel);

        float xMin = 2 / 16f, xMax = 2 / 16f;
        float yMin = 2 / 16f, yMax = yMin + 12 / 16f * fluidLevel;
        float zMin = 2 / 16f, zMax = 14 / 16f;

        for (TankSegment segment : be.tank.getTanks()) {
            FluidStack rendered = segment.getRenderedFluid();
            if (rendered.isEmpty())
                continue;
            float units = segment.getTotalUnits(partialTicks);
            if (units < 1)
                continue;
            float partial = Mth.clamp(units / total, 0, 1);
            xMax += partial * 12 / 16f;
            ForgeCatnipServices.FLUID_RENDERER.renderFluidBox(rendered, xMin, yMin, zMin, xMax, yMax, zMax,
                buffer, ms, light, false, false);
            xMin = xMax;
        }
    }

    @Override
    public int getViewDistance() {
        return 16;
    }
}
