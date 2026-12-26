package io.github.ratherzenith.createoverprocessed.content.magma_reactor;

import java.util.List;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.block.IBE;

import io.github.ratherzenith.createoverprocessed.content.MagmaReactorContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;

/**
 * The controller of the 3x3x1 magma reactor.
 *
 * <p>The controller sits in the middle of the structure. The eight surrounding cells are filled
 * with {@link MagmaReactorStructuralBlock}s, mirroring the way Create's large water wheel extends
 * its controller into a 3x3 footprint.</p>
 */
public class MagmaReactorBlock extends KineticBlock implements IBE<MagmaReactorBlockEntity>, IWrenchable {

    public static final EnumProperty<HeatLevel> HEAT_LEVEL = BlazeBurnerBlock.HEAT_LEVEL;

    public static final List<BlockPos> STRUCTURE_OFFSETS = List.of(
        new BlockPos(-1, 0, -1), new BlockPos(-1, 0, 0), new BlockPos(-1, 0, 1),
        new BlockPos(0, 0, -1), new BlockPos(0, 0, 1),
        new BlockPos(1, 0, -1), new BlockPos(1, 0, 0), new BlockPos(1, 0, 1)
    );

    public MagmaReactorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HEAT_LEVEL, HeatLevel.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HEAT_LEVEL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        for (BlockPos offset : STRUCTURE_OFFSETS) {
            if (!context.getLevel()
                .getBlockState(pos.offset(offset))
                .canBeReplaced()) {
                return null;
            }
        }
        return defaultBlockState();
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide)
            level.scheduleTick(pos, this, 1);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof MagmaReactorBlockEntity reactor)
            reactor.ensureStructure();
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!level.isClientSide && !state.is(newState.getBlock())
            && level.getBlockEntity(pos) instanceof MagmaReactorBlockEntity reactor) {
            reactor.onControllerRemoved();
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                       boolean willHarvest, FluidState fluid) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MagmaReactorBlockEntity reactor) {
            if (reactor.shouldExplodeOnBreak()) {
                reactor.beginExplosion();
                return false;
            }
            reactor.onControllerRemoved();
            if (level instanceof ServerLevel serverLevel)
                spawnBreakParticles(serverLevel, pos);
        }
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MagmaReactorBlockEntity reactor) {
            if (reactor.shouldExplodeOnBreak()) {
                reactor.beginExplosion();
                return InteractionResult.SUCCESS;
            }
            reactor.onControllerRemoved();
            if (level instanceof ServerLevel serverLevel)
                spawnBreakParticles(serverLevel, pos);
        }
        return dropWithWrench(state, context);
    }

    private static InteractionResult dropWithWrench(BlockState state, UseOnContext context) {
        Level world = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();

        if (!(world instanceof ServerLevel serverLevel))
            return InteractionResult.SUCCESS;

        BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(world, pos, state, player);
        MinecraftForge.EVENT_BUS.post(event);
        if (event.isCanceled())
            return InteractionResult.SUCCESS;

        if (player != null && !player.isCreative()) {
            Block.getDrops(state, serverLevel, pos, world.getBlockEntity(pos), player, context.getItemInHand())
                .forEach(stack -> player.getInventory()
                    .placeItemBackInInventory(stack));
        }

        state.spawnAfterBreak(serverLevel, pos, ItemStack.EMPTY, true);
        world.destroyBlock(pos, false);
        IWrenchable.playRemoveSound(world, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!AllItems.CREATIVE_BLAZE_CAKE.isIn(player.getItemInHand(hand)))
            return InteractionResult.PASS;

        if (!level.isClientSide) {
            MagmaReactorBlockEntity reactor = null;
            if (level.getBlockEntity(pos) instanceof MagmaReactorBlockEntity controller)
                reactor = controller;
            else if (level.getBlockEntity(pos) instanceof MagmaReactorStructuralBlockEntity structural)
                reactor = structural.getControllerBE();

            if (reactor != null)
                reactor.toggleDebugHeat();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    public static void spawnBreakParticles(ServerLevel level, BlockPos pos) {
        level.sendParticles(
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHERITE_BLOCK.defaultBlockState()),
            pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5,
            100, 1.25, .5, 1.25, .05
        );
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public boolean hasShaftTowards(net.minecraft.world.level.LevelReader world, BlockPos pos, BlockState state,
                                   Direction face) {
        return face == Direction.DOWN;
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    @Override
    public boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return false;
    }

    public static int boilerHeat(BlockState state) {
        HeatLevel heat = state.getValue(HEAT_LEVEL);
        if (heat == HeatLevel.SEETHING)
            return 2;
        if (heat.isAtLeast(HeatLevel.KINDLED))
            return 1;
        return -1;
    }

    @Override
    public Class<MagmaReactorBlockEntity> getBlockEntityClass() {
        return MagmaReactorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends MagmaReactorBlockEntity> getBlockEntityType() {
        return MagmaReactorContent.MAGMA_REACTOR_BE.get();
    }
}
