package io.github.ratherzenith.createoverprocessed.content.downpot;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.logistics.funnel.AbstractFunnelBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.item.ItemHelper;

import net.createmod.catnip.math.VecHelper;
import net.createmod.catnip.nbt.NBTHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.items.ItemHandlerHelper;

/**
 * Depot behaviour for the downpot, based on Create's {@code DepotBehaviour} but with the output
 * routing changed:
 *
 * <ul>
 *   <li>There is no internal 8-slot output buffer. <b>Everything a processing component produces is
 *       written straight into the block's twenty output slots</b> - including products that a depot
 *       would keep lying on top (e.g. pressing a single item, whose product is returned as a
 *       "converted" held item).</li>
 *   <li>Only the <i>leftover input</i> of a partially consumed stack stays on top, so unfinished
 *       stacks continue to be processed.</li>
 *   <li>If the output slots cannot take everything, the remainder is dropped at the block (same
 *       behaviour the depot has for an overflowing buffer).</li>
 *   <li>All other depot mechanics (merging input, belt insertion, belt funnels, belt processing,
 *       height animation, NBT) are kept.</li>
 * </ul>
 */
public class DownpotBehaviour extends BlockEntityBehaviour {

    public static final BehaviourType<DownpotBehaviour> TYPE = new BehaviourType<>();

    public TransportedItemStack heldItem;
    public final List<TransportedItemStack> incoming = new ArrayList<>();
    public TransportedItemStackHandlerBehaviour transportedHandler;
    public Supplier<Integer> maxStackSize;
    public Supplier<Boolean> canAcceptItems = () -> true;
    public Predicate<Direction> canFunnelsPullFrom = $ -> true;
    public Predicate<ItemStack> acceptedItems = $ -> true;
    public boolean allowMerge;

    private final DownpotBlockEntity downpot;

    public DownpotBehaviour(DownpotBlockEntity blockEntity) {
        super(blockEntity);
        downpot = blockEntity;
        maxStackSize = () -> heldItem != null ? heldItem.stack.getMaxStackSize() : 64;
    }

    public void enableMerging() {
        allowMerge = true;
    }

    public boolean canMergeItems() {
        return allowMerge;
    }

    public int getMaxStackSize() {
        return maxStackSize.get() == 0 ? 64 : maxStackSize.get();
    }

    public void addSubBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new DirectBeltInputBehaviour(blockEntity).allowingBeltFunnels()
            .setInsertionHandler(this::tryInsertingFromSide)
            .considerOccupiedWhen(this::isOccupied));
        transportedHandler = new TransportedItemStackHandlerBehaviour(blockEntity, this::applyToAllItems)
            .withStackPlacement(transported -> VecHelper.getCenterOf(blockEntity.getBlockPos()));
        behaviours.add(transportedHandler);
    }

    @Override
    public void tick() {
        super.tick();

        Level world = blockEntity.getLevel();

        for (Iterator<TransportedItemStack> iterator = incoming.iterator(); iterator.hasNext(); ) {
            TransportedItemStack ts = iterator.next();
            if (!tick(ts))
                continue;
            if (world.isClientSide && !blockEntity.isVirtual())
                continue;
            if (heldItem == null) {
                heldItem = ts;
            } else {
                if (!ItemHelper.canItemStackAmountsStack(heldItem.stack, ts.stack)) {
                    Vec3 vec = VecHelper.getCenterOf(blockEntity.getBlockPos());
                    Containers.dropItemStack(world, vec.x, vec.y + .5f, vec.z, ts.stack);
                } else {
                    heldItem.stack.grow(ts.stack.getCount());
                }
            }
            iterator.remove();
            blockEntity.notifyUpdate();
        }

        if (heldItem == null)
            return;
        if (!tick(heldItem))
            return;

        BlockPos pos = blockEntity.getBlockPos();

        if (world.isClientSide)
            return;
        if (handleBeltFunnelOutput())
            return;

        BeltProcessingBehaviour processingBehaviour =
            BlockEntityBehaviour.get(world, pos.above(2), BeltProcessingBehaviour.TYPE);
        if (processingBehaviour == null)
            return;
        if (!heldItem.locked && BeltProcessingBehaviour.isBlocked(world, pos))
            return;

        ItemStack previousItem = heldItem.stack;
        boolean wasLocked = heldItem.locked;
        ProcessingResult result = wasLocked ? processingBehaviour.handleHeldItem(heldItem, transportedHandler)
            : processingBehaviour.handleReceivedItem(heldItem, transportedHandler);
        if (heldItem == null || result == ProcessingResult.REMOVE) {
            heldItem = null;
            blockEntity.sendData();
            return;
        }

        heldItem.locked = result == ProcessingResult.HOLD;
        if (heldItem.locked != wasLocked || !previousItem.equals(heldItem.stack, false))
            blockEntity.sendData();
    }

    protected boolean tick(TransportedItemStack heldItem) {
        heldItem.prevBeltPosition = heldItem.beltPosition;
        heldItem.prevSideOffset = heldItem.sideOffset;
        float diff = .5f - heldItem.beltPosition;
        if (diff > 1 / 512f) {
            if (diff > 1 / 32f && !BeltHelper.isItemUpright(heldItem.stack))
                heldItem.angle += 1;
            heldItem.beltPosition += diff / 4f;
        }
        return diff < 1 / 16f;
    }

    private boolean handleBeltFunnelOutput() {
        BlockState funnel = getWorld().getBlockState(getPos().above());
        Direction funnelFacing = AbstractFunnelBlock.getFunnelFacing(funnel);
        if (funnelFacing == null || !canFunnelsPullFrom.test(funnelFacing.getOpposite()))
            return false;

        for (int slot = 0; slot < downpot.outputInventory.getSlots(); slot++) {
            ItemStack previousItem = downpot.outputInventory.getStackInSlot(slot);
            if (previousItem.isEmpty())
                continue;
            ItemStack afterInsert = blockEntity.getBehaviour(DirectBeltInputBehaviour.TYPE)
                .tryExportingToBeltFunnel(previousItem, null, false);
            if (afterInsert == null)
                return false;
            if (previousItem.getCount() != afterInsert.getCount()) {
                downpot.outputInventory.setStackInSlot(slot, afterInsert);
                blockEntity.notifyUpdate();
                return true;
            }
        }

        ItemStack previousItem = heldItem.stack;
        ItemStack afterInsert = blockEntity.getBehaviour(DirectBeltInputBehaviour.TYPE)
            .tryExportingToBeltFunnel(previousItem, null, false);
        if (afterInsert == null)
            return false;
        if (previousItem.getCount() != afterInsert.getCount()) {
            if (afterInsert.isEmpty())
                heldItem = null;
            else
                heldItem.stack = afterInsert;
            blockEntity.notifyUpdate();
            return true;
        }

        return false;
    }

    /**
     * Applies a processing result to the held item: the leftover input (if any) stays on top, every
     * produced stack goes into the output slots.
     */
    private void applyToAllItems(float maxDistanceFromCentre,
                                 Function<TransportedItemStack, TransportedResult> processFunction) {
        if (heldItem == null)
            return;
        if (.5f - heldItem.beltPosition > maxDistanceFromCentre)
            return;

        TransportedItemStack transportedItemStack = heldItem;
        ItemStack stackBefore = transportedItemStack.stack.copy();
        TransportedResult result = processFunction.apply(transportedItemStack);
        if (result == null || result.didntChangeFrom(stackBefore))
            return;

        heldItem = null;
        if (result.hasHeldOutput())
            setCenteredHeldItem(result.getHeldOutput());

        for (TransportedItemStack added : result.getOutputs()) {
            ItemStack remainder = downpot.insertIntoOutputs(added.stack);
            if (!remainder.isEmpty()) {
                Vec3 vec = VecHelper.getCenterOf(blockEntity.getBlockPos());
                Containers.dropItemStack(blockEntity.getLevel(), vec.x, vec.y + .5f, vec.z, remainder);
            }
        }

        blockEntity.notifyUpdate();
    }

    // --- item input --------------------------------------------------------------------------------

    public ItemStack getHeldItemStack() {
        return heldItem == null ? ItemStack.EMPTY : heldItem.stack;
    }

    public void setHeldItem(TransportedItemStack heldItem) {
        this.heldItem = heldItem;
    }

    public void removeHeldItem() {
        this.heldItem = null;
    }

    public void setCenteredHeldItem(TransportedItemStack heldItem) {
        this.heldItem = heldItem;
        this.heldItem.beltPosition = 0.5f;
        this.heldItem.prevBeltPosition = 0.5f;
    }

    public boolean isEmpty() {
        return heldItem == null;
    }

    public boolean isOutputEmpty() {
        return downpot.outputInventory.isEmpty();
    }

    public int getPresentStackSize() {
        int cumulative = getHeldItemStack().getCount();
        for (TransportedItemStack transported : incoming)
            cumulative += transported.stack.getCount();
        return cumulative;
    }

    public int getRemainingSpace() {
        int cumulative = getPresentStackSize();
        int max = Math.min(getMaxStackSize(), getHeldItemStack().getMaxStackSize());
        return max - cumulative;
    }

    public ItemStack insert(TransportedItemStack heldItem, boolean simulate) {
        if (!canAcceptItems.get())
            return heldItem.stack;
        if (!acceptedItems.test(heldItem.stack))
            return heldItem.stack;

        if (canMergeItems()) {
            int remainingSpace = getRemainingSpace();
            ItemStack inserted = heldItem.stack;
            if (remainingSpace <= 0)
                return inserted;
            if (this.heldItem != null && !ItemHelper.canItemStackAmountsStack(this.heldItem.stack, inserted))
                return inserted;

            ItemStack returned = ItemStack.EMPTY;
            if (remainingSpace < inserted.getCount()) {
                returned = ItemHandlerHelper.copyStackWithSize(heldItem.stack, inserted.getCount() - remainingSpace);
                if (!simulate) {
                    TransportedItemStack copy = heldItem.copy();
                    copy.stack.setCount(remainingSpace);
                    if (this.heldItem != null)
                        incoming.add(copy);
                    else
                        this.heldItem = copy;
                }
            } else {
                if (!simulate) {
                    if (this.heldItem != null)
                        incoming.add(heldItem);
                    else
                        this.heldItem = heldItem;
                }
            }
            return returned;
        }

        ItemStack returned = ItemStack.EMPTY;
        int maxCount = heldItem.stack.getMaxStackSize();
        boolean stackTooLarge = maxCount < heldItem.stack.getCount();
        if (stackTooLarge)
            returned = ItemHandlerHelper.copyStackWithSize(heldItem.stack, heldItem.stack.getCount() - maxCount);

        if (simulate)
            return returned;

        if (isEmpty()) {
            if (heldItem.insertedFrom.getAxis()
                .isHorizontal())
                AllSoundEvents.DEPOT_SLIDE.playOnServer(getWorld(), getPos());
            else
                AllSoundEvents.DEPOT_PLOP.playOnServer(getWorld(), getPos());
        }

        if (stackTooLarge) {
            heldItem = heldItem.copy();
            heldItem.stack.setCount(maxCount);
        }

        this.heldItem = heldItem;
        return returned;
    }

    private boolean isOccupied(Direction side) {
        if (!getHeldItemStack().isEmpty() && !canMergeItems())
            return true;
        if (!isOutputEmpty() && !canMergeItems())
            return true;
        if (!canAcceptItems.get())
            return true;
        return false;
    }

    private ItemStack tryInsertingFromSide(TransportedItemStack transportedStack, Direction side, boolean simulate) {
        ItemStack inserted = transportedStack.stack;

        if (isOccupied(side))
            return inserted;

        int size = transportedStack.stack.getCount();
        transportedStack = transportedStack.copy();
        transportedStack.beltPosition = side.getAxis()
            .isVertical() ? .5f : 0;
        transportedStack.insertedFrom = side;
        transportedStack.prevSideOffset = transportedStack.sideOffset;
        transportedStack.prevBeltPosition = transportedStack.beltPosition;
        ItemStack remainder = insert(transportedStack, simulate);
        if (remainder.getCount() != size)
            blockEntity.notifyUpdate();

        return remainder;
    }

    public boolean isItemValid(ItemStack stack) {
        return acceptedItems.test(stack);
    }

    // --- persistence -------------------------------------------------------------------------------

    @Override
    public void destroy() {
        super.destroy();
        Level level = getWorld();
        BlockPos pos = getPos();
        for (TransportedItemStack transported : incoming)
            Block.popResource(level, pos, transported.stack);
        if (!getHeldItemStack().isEmpty())
            Block.popResource(level, pos, getHeldItemStack());
    }

    @Override
    public void write(CompoundTag compound, boolean clientPacket) {
        if (heldItem != null)
            compound.put("HeldItem", heldItem.serializeNBT());
        if (canMergeItems() && !incoming.isEmpty())
            compound.put("Incoming", NBTHelper.writeCompoundList(incoming, TransportedItemStack::serializeNBT));
    }

    @Override
    public void read(CompoundTag compound, boolean clientPacket) {
        heldItem = null;
        if (compound.contains("HeldItem"))
            heldItem = TransportedItemStack.read(compound.getCompound("HeldItem"));
        if (canMergeItems()) {
            incoming.clear();
            ListTag list = compound.getList("Incoming", Tag.TAG_COMPOUND);
            incoming.addAll(NBTHelper.readCompoundList(list, TransportedItemStack::read));
        }
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }
}
