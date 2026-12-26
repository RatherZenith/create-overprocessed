package io.github.ratherzenith.createoverprocessed.content.bathin;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;

import io.github.ratherzenith.createoverprocessed.content.BathinContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * BATHIN - a basin-like kinetic working block, rotatable in all four horizontal directions.
 *
 * <p>Orientation rules:
 * <ul>
 *   <li>{@link #FACING} is the horizontal side the output canal faces (4-way, same convention as
 *       Create's basin).</li>
 *   <li>The shaft is the horizontal axis <b>perpendicular</b> to it:
 *       {@code FACING.getClockWise().getAxis()} - X while facing north/south, Z while facing
 *       east/west. Everything kinetic (network, visuals, renderers) derives the axis from the
 *       block state, so it follows automatically when the block is rotated.</li>
 *   <li>The canal points towards the player on placement; if a neighbouring shaft can connect,
 *       the facing is turned 90 degrees so the shaft lines up with it. A wrench on the top/bottom
 *       face cycles the facing by 90 degrees (Create's default for horizontal kinetic blocks).</li>
 *   <li>{@code CANAL} picks between {@code bathin/block} (closed) and
 *       {@code bathin/block_directional} (canal modelled); the block entity opens it while the
 *       facing side has a valid output target.</li>
 * </ul>
 */
public class BathinBlock extends HorizontalKineticBlock implements IBE<BathinBlockEntity> {

    /** The side the output canal faces; the shaft is perpendicular to it. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Whether the output canal is open (directional model). */
    public static final BooleanProperty CANAL = BooleanProperty.create("canal");

    public BathinBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
            .setValue(FACING, Direction.SOUTH)
            .setValue(CANAL, false));
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(CANAL);
        super.createBlockStateDefinition(builder);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Canal towards the player (Create's default for horizontal kinetic blocks).
        Direction facing = context.getHorizontalDirection()
            .getOpposite();

        // The shaft is perpendicular to the canal, so when a neighbouring shaft wants to connect
        // along the player's viewing axis, turn the canal 90 degrees onto the other horizontal axis.
        Direction shaftSide = getPreferredHorizontalFacing(context);
        if (shaftSide != null && facing.getAxis() == shaftSide.getAxis())
            facing = shaftSide.getClockWise();

        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING)
            .getClockWise()
            .getAxis();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public Class<BathinBlockEntity> getBlockEntityClass() {
        return BathinBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BathinBlockEntity> getBlockEntityType() {
        return BathinContent.BATHIN_BE.get();
    }
}
