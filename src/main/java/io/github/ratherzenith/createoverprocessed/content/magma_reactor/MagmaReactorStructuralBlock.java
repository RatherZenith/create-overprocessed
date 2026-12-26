package io.github.ratherzenith.createoverprocessed.content.magma_reactor;

import com.simibubi.create.AllItems;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.block.IBE;

import io.github.ratherzenith.createoverprocessed.content.MagmaReactorContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One of the eight invisible cells surrounding the magma reactor controller. It carries a fluid
 * capability that forwards to the controller's tank.
 */
public class MagmaReactorStructuralBlock extends Block
    implements IBE<MagmaReactorStructuralBlockEntity>, IWrenchable, IProxyHoveringInformation {

    public static final EnumProperty<HeatLevel> HEAT_LEVEL = BlazeBurnerBlock.HEAT_LEVEL;

    public MagmaReactorStructuralBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HEAT_LEVEL, HeatLevel.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HEAT_LEVEL);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()) {
            BlockPos controllerPos = findController(level, pos);
            if (controllerPos != null
                && level.getBlockEntity(controllerPos) instanceof MagmaReactorBlockEntity controller) {
                if (controller.shouldExplodeOnBreak()) {
                    controller.beginExplosion();
                } else {
                    controller.onControllerRemoved();
                    level.destroyBlock(controllerPos, false);
                }
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!level.isClientSide && !state.is(newState.getBlock())) {
            BlockPos controllerPos = findController(level, pos);
            if (controllerPos != null
                && level.getBlockEntity(controllerPos) instanceof MagmaReactorBlockEntity controller) {
                controller.onStructureBroken();
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!AllItems.CREATIVE_BLAZE_CAKE.isIn(player.getItemInHand(hand)))
            return InteractionResult.PASS;

        if (!level.isClientSide
            && level.getBlockEntity(pos) instanceof MagmaReactorStructuralBlockEntity structural
            && structural.getControllerBE() != null)
            structural.getControllerBE()
                .toggleDebugHeat();
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockPos controllerPos = findController(level, pos);
        if (controllerPos == null || !(level.getBlockState(controllerPos)
            .getBlock() instanceof MagmaReactorBlock)) {
            if (!level.isClientSide)
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            return InteractionResult.SUCCESS;
        }

        UseOnContext controllerContext = new UseOnContext(
            level, context.getPlayer(), context.getHand(), context.getItemInHand(),
            new BlockHitResult(context.getClickLocation(), context.getClickedFace(), controllerPos,
                context.isInside())
        );
        BlockState controllerState = level.getBlockState(controllerPos);
        return ((IWrenchable) controllerState.getBlock()).onSneakWrenched(controllerState, controllerContext);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return MagmaReactorContent.MAGMA_REACTOR.asStack();
    }

    @Override
    public boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return false;
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof MagmaReactorStructuralBlockEntity structural
            && structural.getController() != null)
            return structural.getController();
        BlockPos controller = findController(level, pos);
        return controller == null ? pos : controller;
    }

    public static BlockPos findController(BlockGetter level, BlockPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0)
                    continue;
                BlockPos candidate = pos.offset(dx, 0, dz);
                if (level.getBlockState(candidate)
                    .getBlock() instanceof MagmaReactorBlock)
                    return candidate.immutable();
            }
        }
        return null;
    }

    @Override
    public Class<MagmaReactorStructuralBlockEntity> getBlockEntityClass() {
        return MagmaReactorStructuralBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends MagmaReactorStructuralBlockEntity> getBlockEntityType() {
        return MagmaReactorContent.MAGMA_REACTOR_STRUCTURAL_BE.get();
    }
}
