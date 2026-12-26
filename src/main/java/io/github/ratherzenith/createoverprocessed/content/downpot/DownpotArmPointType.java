package io.github.ratherzenith.createoverprocessed.content.downpot;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Mechanical arm interaction point for the downpot, using Create's depot interaction height.
 *
 * <p>Arms interact through the block's item handler: deposits go into the input slot, and takes
 * only ever come from the output slots (the handler refuses extraction from the input).
 */
public class DownpotArmPointType extends ArmInteractionPointType {

    @Override
    public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof DownpotBlock;
    }

    @Override
    public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
        return new DownpotArmPoint(this, level, pos, state);
    }

    public static class DownpotArmPoint extends ArmInteractionPoint {

        public DownpotArmPoint(ArmInteractionPointType type, Level level, BlockPos pos, BlockState state) {
            super(type, level, pos, state);
        }

        @Override
        protected Vec3 getInteractionPositionVector() {
            // Same height the depot uses for its interaction point.
            return Vec3.atLowerCornerOf(pos)
                .add(.5f, 14 / 16f, .5f);
        }
    }
}
