package io.github.ratherzenith.createoverprocessed.content.logic_hub;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

import com.simibubi.create.api.contraption.transformable.TransformableBlock;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;

import io.github.ratherzenith.createoverprocessed.content.LogicHubContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A compact, six-faced redstone logic gate.
 *
 * <p>Every face has its own setting. The block's blockstate carries the five possible face
 * textures (none, input, powered input, output, powered output); the actual settings and input
 * bits live in the block entity. A multipart block model combines six independent face models,
 * so each face can display a different texture without a block entity renderer.</p>
 */
public class LogicHubBlock extends Block
    implements IBE<LogicHubBlockEntity>, IWrenchable, TransformableBlock {

    public static final Map<Direction, EnumProperty<LogicHubFaceTexture>> FACE_PROPERTIES;

    static {
        EnumMap<Direction, EnumProperty<LogicHubFaceTexture>> properties = new EnumMap<>(Direction.class);
        for (Direction face : Direction.values())
            properties.put(face, EnumProperty.create("face_" + face.getSerializedName(),
                LogicHubFaceTexture.class));
        FACE_PROPERTIES = Collections.unmodifiableMap(properties);
    }

    public LogicHubBlock(Properties properties) {
        super(properties);
        BlockState state = defaultBlockState();
        for (Direction face : Direction.values())
            state = state.setValue(FACE_PROPERTIES.get(face), LogicHubFaceTexture.NONE);
        registerDefaultState(state);
    }

    public static EnumProperty<LogicHubFaceTexture> faceProperty(Direction face) {
        return FACE_PROPERTIES.get(face);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        for (EnumProperty<LogicHubFaceTexture> property : FACE_PROPERTIES.values())
            builder.add(property);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide)
            scheduleLogicUpdate(level, pos);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof LogicHubBlockEntity logicHub)
            logicHub.updateLogic();
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                BlockPos fromPos, boolean isMoving) {
        if (!level.isClientSide)
            scheduleLogicUpdate(level, pos);
    }

    /**
     * Queues the gate evaluation for the next game tick.
     *
     * <p>Reacting to a neighbour change immediately lets a feedback loop (for example a NOR
     * output wired back into one of its own inputs) recurse through redstone updates until the
     * stack overflows. Deferring the evaluation by one tick turns that into a normal redstone
     * clock instead.</p>
     */
    private void scheduleLogicUpdate(Level level, BlockPos pos) {
        if (!level.getBlockTicks()
            .hasScheduledTick(pos, this))
            level.scheduleTick(pos, this, 1);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState,
                         boolean isMoving) {
        IBE.onRemove(state, level, pos, newState);
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        if (side == null)
            return 0;
        // The side passed here points from the querying neighbour towards this block; the face
        // that is actually emitting is the opposite one.
        return state.getValue(faceProperty(side.getOpposite()))
            == LogicHubFaceTexture.OUTPUT_POWERED ? 15 : 0;
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos,
                                      Direction side) {
        return true;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction face = context.getClickedFace();

        if (!level.isClientSide) {
            StructureTransform transform = new StructureTransform(pos, face.getAxis(),
                Rotation.CLOCKWISE_90, Mirror.NONE);
            BlockState rotated = transform.apply(state);
            level.setBlock(pos, rotated, 2);
            withBlockEntityDo(level, pos, logicHub -> logicHub.transform(logicHub, transform));
            level.updateNeighborsAt(pos, this);
            IWrenchable.playRotateSound(level, pos);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return new StructureTransform(BlockPos.ZERO, Direction.Axis.Y, rotation, Mirror.NONE)
            .apply(state);
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return new StructureTransform(BlockPos.ZERO, Direction.Axis.Y, Rotation.NONE, mirror)
            .apply(state);
    }

    @Override
    public BlockState transform(BlockState state, StructureTransform transform) {
        LogicHubFaceTexture[] old = new LogicHubFaceTexture[6];
        for (Direction face : Direction.values())
            old[face.get3DDataValue()] = state.getValue(faceProperty(face));

        BlockState result = state;
        for (Direction face : Direction.values()) {
            Direction newFace = transformFace(face, transform);
            result = result.setValue(faceProperty(newFace), old[face.get3DDataValue()]);
        }
        return result;
    }

    /**
     * Applies a Create structure transform (mirror first, then rotation) to a face direction.
     */
    public static Direction transformFace(Direction face, StructureTransform transform) {
        Direction result = face;
        if (transform.mirror != null)
            result = transform.mirror.mirror(result);
        if (transform.rotationAxis != null && transform.rotation != null) {
            for (int i = 0; i < transform.rotation.ordinal(); i++)
                result = result.getClockWise(transform.rotationAxis);
        }
        return result;
    }

    @Override
    public Class<LogicHubBlockEntity> getBlockEntityClass() {
        return LogicHubBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LogicHubBlockEntity> getBlockEntityType() {
        return LogicHubContent.LOGIC_HUB_BE.get();
    }
}
