package io.github.ratherzenith.createoverprocessed.content.logic_hub;

import com.mojang.blaze3d.vertex.PoseStack;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Places a value-box slider on one fixed face of the logic hub. Unlike Create's sided value box
 * transform, this is not re-oriented to whichever face the player is looking at: each of the six
 * settings has its own box on its own face.
 */
public class FaceValueBoxTransform extends ValueBoxTransform {

    private final Direction face;

    public FaceValueBoxTransform(Direction face) {
        this.face = face;
    }

    public Direction getFace() {
        return face;
    }

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        Vec3 location = VecHelper.voxelSpace(8, 8, 15.5);
        location = VecHelper.rotateCentered(location, AngleHelper.horizontalAngle(face), Direction.Axis.Y);
        location = VecHelper.rotateCentered(location, AngleHelper.verticalAngle(face), Direction.Axis.X);
        return location;
    }

    @Override
    public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
        float yRot = AngleHelper.horizontalAngle(face) + 180;
        float xRot = face == Direction.UP ? 90 : face == Direction.DOWN ? 270 : 0;
        TransformStack.of(ms)
            .rotateYDegrees(yRot)
            .rotateXDegrees(xRot);
    }
}
