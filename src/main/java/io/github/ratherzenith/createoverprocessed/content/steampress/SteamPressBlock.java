package io.github.ratherzenith.createoverprocessed.content.steampress;

import com.simibubi.create.foundation.block.IBE;

import io.github.ratherzenith.createoverprocessed.content.SteamPressContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;

/**
 * STEAM PRESS - a steam powered variant of the press.
 *
 * <p>The model has an engine joint on each of its east and west sides, so the machine is meant to
 * sit between up to two horizontal steam engines facing it. Its {@code FACING} is therefore
 * perpendicular to the engine line and points along the belt / flywheel axis (the model's north is
 * the unrotated front, as requested).
 *
 * <p>Placement is handled by {@link SteamPressItem}: only a horizontal steam engine can be used as
 * the anchor, and the press is put directly in front of it with a fixed orientation.
 */
public class SteamPressBlock extends HorizontalDirectionalBlock implements IBE<SteamPressBlockEntity> {

    public SteamPressBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Real placement happens through SteamPressItem, which knows the engine to attach to.
        return defaultBlockState();
    }

    /** True when the press still has at least one valid horizontal engine on either joint side. */
    public static boolean hasEngine(LevelReader level, BlockPos pos, BlockState state) {
        Direction east = state.getValue(FACING)
            .getClockWise();
        for (Direction side : new Direction[] { east, east.getOpposite() })
            if (isEngineSide(state, side, level.getBlockState(pos.relative(side))))
                return true;
        return false;
    }

    /**
     * A valid engine sits on one of the press's local east/west sides and faces towards the press.
     * Floor and ceiling engines are rejected: only the four horizontal orientations are accepted.
     */
    public static boolean isEngineSide(BlockState pressState, Direction side, BlockState engineState) {
        if (!(engineState.getBlock() instanceof SteamEngineBlock))
            return false;
        if (engineState.getValue(SteamEngineBlock.FACE) != AttachFace.WALL)
            return false;
        Direction east = pressState.getValue(FACING)
            .getClockWise();
        if (side != east && side != east.getOpposite())
            return false;
        return SteamEngineBlock.getFacing(engineState) == side.getOpposite();
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return hasEngine(level, pos, state);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState, LevelAccessor level,
                                  BlockPos pos, BlockPos neighbourPos) {
        if (direction.getAxis()
            .isHorizontal() && !hasEngine(level, pos, state))
            level.scheduleTick(pos, this, 1);
        return super.updateShape(state, direction, neighbourState, level, pos, neighbourPos);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!canSurvive(state, level, pos))
            level.destroyBlock(pos, true);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public Class<SteamPressBlockEntity> getBlockEntityClass() {
        return SteamPressBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SteamPressBlockEntity> getBlockEntityType() {
        return SteamPressContent.STEAM_PRESS_BE.get();
    }
}
