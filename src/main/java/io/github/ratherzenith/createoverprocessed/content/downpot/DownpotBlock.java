package io.github.ratherzenith.createoverprocessed.content.downpot;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllShapes;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.Create;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.logistics.depot.SharedDepotBlockMethods;
import com.simibubi.create.foundation.block.IBE;

import io.github.ratherzenith.createoverprocessed.content.DownpotContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * DOWNPOT - a depot variant with no facing.
 *
 * <p>It behaves like Create's depot for everything that touches the item: belts and funnels insert
 * into the input slot, items dropped on top land in it, players can interact with it, and all
 * depot-aware processing components (press, deployer, fan, ...) see it through the same behaviours
 * the depot registers.
 *
 * <p>Internally it keeps one input-only slot (which merges repeated insertions) and twenty
 * output-only slots that act as the depot's cache: anything a processing component produces lands
 * there. A redstone signal moves the input stack into the outputs, and an output insertion keeps
 * the powered model active for ten ticks.
 */
public class DownpotBlock extends Block implements IBE<DownpotBlockEntity>, IWrenchable {

    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public DownpotBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(POWERED, false));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(POWERED,
            context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return AllShapes.CASING_13PX.get(Direction.UP);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (hit.getDirection() != Direction.UP)
            return InteractionResult.PASS;
        if (level.isClientSide)
            return InteractionResult.SUCCESS;

        DownpotBlockEntity be = getBlockEntity(level, pos);
        if (be == null || be.downpotBehaviour == null)
            return InteractionResult.PASS;

        DownpotBehaviour behaviour = be.downpotBehaviour;
        ItemStack heldItem = player.getItemInHand(hand);
        boolean wasEmptyHanded = heldItem.isEmpty();
        boolean shouldntPlaceItem = AllBlocks.MECHANICAL_ARM.isIn(heldItem);

        // Take what is on the input slot, plus anything cached in the outputs.
        ItemStack mainItemStack = behaviour.getHeldItemStack();
        if (!mainItemStack.isEmpty()) {
            player.getInventory()
                .placeItemBackInInventory(mainItemStack);
            behaviour.removeHeldItem();
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, .2f,
                1f + Create.RANDOM.nextFloat());
        }
        for (int slot = 0; slot < DownpotBlockEntity.OUTPUT_SLOTS; slot++)
            player.getInventory()
                .placeItemBackInInventory(be.outputInventory.extractItem(slot, 64, false));

        if (!wasEmptyHanded && !shouldntPlaceItem) {
            TransportedItemStack transported = new TransportedItemStack(heldItem);
            transported.insertedFrom = player.getDirection();
            transported.prevBeltPosition = .25f;
            transported.beltPosition = .25f;
            behaviour.setHeldItem(transported);
            player.setItemInHand(hand, ItemStack.EMPTY);
            AllSoundEvents.DEPOT_SLIDE.playOnServer(level, pos);
        }

        be.notifyUpdate();
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public void updateEntityAfterFallOn(BlockGetter level, Entity entity) {
        super.updateEntityAfterFallOn(level, entity);
        SharedDepotBlockMethods.onLanded(level, entity);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        DownpotBlockEntity be = getBlockEntity(level, pos);
        if (be == null || be.downpotBehaviour == null)
            return 0;

        DownpotBehaviour behaviour = be.downpotBehaviour;
        int count = behaviour.getHeldItemStack()
            .getCount();
        float fill = count / (float) Math.max(1, behaviour.getMaxStackSize());
        return Mth.clamp((int) Math.floor(fill * 14.0F) + (fill > 0 ? 1 : 0), 0, 15);
    }

    @Override
    public Class<DownpotBlockEntity> getBlockEntityClass() {
        return DownpotBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends DownpotBlockEntity> getBlockEntityType() {
        return DownpotContent.DOWNPOT_BE.get();
    }
}
