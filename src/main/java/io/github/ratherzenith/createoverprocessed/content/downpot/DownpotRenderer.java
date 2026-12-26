package io.github.ratherzenith.createoverprocessed.content.downpot;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.mojang.blaze3d.vertex.PoseStack;

import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.logistics.depot.DepotRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Renders the input item on top of the model with Create's depot item rendering (including the
 * slide-in animation), so it looks exactly like an item sitting on a depot. Output slots are not
 * rendered.
 */
public class DownpotRenderer extends SafeBlockEntityRenderer<DownpotBlockEntity> {

    public DownpotRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(DownpotBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        DownpotBehaviour behaviour = be.downpotBehaviour;
        if (behaviour == null)
            return;

        List<TransportedItemStack> items = new ArrayList<>(behaviour.incoming);
        if (behaviour.heldItem != null)
            items.add(behaviour.heldItem);

        Vec3 itemPosition = VecHelper.getCenterOf(be.getBlockPos());
        var msr = TransformStack.of(ms);

        ms.pushPose();
        ms.translate(.5f, 15 / 16f, .5f);

        for (TransportedItemStack transported : items) {
            ms.pushPose();
            msr.nudge(0);
            float offset = Mth.lerp(partialTicks, transported.prevBeltPosition, transported.beltPosition);
            float sideOffset = Mth.lerp(partialTicks, transported.prevSideOffset, transported.sideOffset);

            if (transported.insertedFrom.getAxis()
                .isHorizontal()) {
                Vec3 offsetVec = Vec3.atLowerCornerOf(transported.insertedFrom.getOpposite()
                        .getNormal())
                    .scale(.5f - offset);
                ms.translate(offsetVec.x, offsetVec.y, offsetVec.z);
                boolean alongX = transported.insertedFrom.getClockWise()
                    .getAxis() == Direction.Axis.X;
                if (!alongX)
                    sideOffset *= -1;
                ms.translate(alongX ? sideOffset : 0, 0, alongX ? 0 : sideOffset);
            }

            DepotRenderer.renderItem(be.getLevel(), ms, buffer, light, overlay, transported.stack, transported.angle,
                new Random(0), itemPosition, false);
            ms.popPose();
        }

        ms.popPose();
    }
}
