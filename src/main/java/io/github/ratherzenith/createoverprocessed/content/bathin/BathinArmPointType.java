package io.github.ratherzenith.createoverprocessed.content.bathin;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;

import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Mechanical arm interaction point for the bathin, registered under the bathin id in
 * {@code CreateBuiltInRegistries.ARM_INTERACTION_POINT_TYPE}.
 *
 * <p>The arm interacts through the block's item handler capability, exactly like it does with a
 * basin: deposit goes into the I/O slot (the output slot refuses insertion), and take can pull
 * from both the I/O and the output slot.
 *
 * <p>The interaction position is the centre of the open top face rather than the block centre, so
 * the arm hovers over the bowl instead of dipping into the spinning mixer.
 */
public class BathinArmPointType extends ArmInteractionPointType {

    @Override
    public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof BathinBlock;
    }

    @Override
    public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
        return new BathinArmPoint(this, level, pos, state);
    }

    public static class BathinArmPoint extends ArmInteractionPoint {

        public BathinArmPoint(ArmInteractionPointType type, Level level, BlockPos pos, BlockState state) {
            super(type, level, pos, state);
        }

        @Override
        protected Vec3 getInteractionPositionVector() {
            // Centre of the top face (rim height), like Create's top-face interaction points.
            return VecHelper.getCenterOf(pos)
                .add(0, .5, 0);
        }
    }
}
