package io.github.ratherzenith.createoverprocessed.content.hydraulicpress;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;

import io.github.ratherzenith.createoverprocessed.content.HydraulicPressContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * HYDRAULIC PRESS - a press variant whose shaft runs <b>perpendicular</b> to its facing.
 *
 * <p>Orientation rules (same convention as the bathin):
 * <ul>
 *   <li>{@code HORIZONTAL_FACING} is the side the machine faces (4-way).</li>
 *   <li>The shaft is the horizontal axis perpendicular to it:
 *       {@code FACING.getClockWise().getAxis()} - X while facing north/south, Z while facing
 *       east/west. Kinetic network, visuals and renderers all derive the axis from the state.</li>
 *   <li>The facing points towards the player on placement; if a neighbouring shaft can connect,
 *       the facing is turned so the shaft lines up with it (auto-alignment).</li>
 *   <li>A wrench on the top/bottom face cycles the facing by 90 degrees.</li>
 * </ul>
 */
public class HydraulicPressBlock extends HorizontalKineticBlock implements IBE<HydraulicPressBlockEntity> {

    public HydraulicPressBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Facing towards the player by default.
        Direction facing = context.getHorizontalDirection()
            .getOpposite();

        // The shaft is perpendicular to the facing: turn 90 degrees if a neighbour shaft lines up
        // with the player's viewing axis, so the machine can be powered straight away.
        Direction shaftSide = getPreferredHorizontalFacing(context);
        if (shaftSide != null && facing.getAxis() == shaftSide.getAxis())
            facing = shaftSide.getClockWise();

        return defaultBlockState().setValue(HORIZONTAL_FACING, facing);
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING)
            .getClockWise()
            .getAxis();
    }

    @Override
    public Class<HydraulicPressBlockEntity> getBlockEntityClass() {
        return HydraulicPressBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends HydraulicPressBlockEntity> getBlockEntityType() {
        return HydraulicPressContent.HYDRAULIC_PRESS_BE.get();
    }
}
