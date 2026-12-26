package io.github.ratherzenith.createoverprocessed.content.downpot;

import java.util.List;

import javax.annotation.Nonnull;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.item.ItemHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;

/**
 * DOWNPOT block entity.
 *
 * <ul>
 *   <li>One <b>input-only</b> slot, held by a {@link DownpotBehaviour} (a depot behaviour with the
 *       output routing changed). It merges repeated insertions, is rendered on top of the model and
 *       is exposed to every depot-aware component through {@code DirectBeltInputBehaviour} +
 *       {@code TransportedItemStackHandlerBehaviour}.</li>
 *   <li>Twenty <b>output-only</b> slots that act as the depot's cache: everything a processing
 *       component produces is written straight into them, including products a depot would keep
 *       lying on top. Arms insert into slot 0 and take from the output slots.</li>
 *   <li>While powered by redstone, the held input stack is moved into the output slots every tick.</li>
 *   <li>Moving an item into an output slot keeps the powered model active for ten ticks.</li>
 * </ul>
 */
public class DownpotBlockEntity extends SmartBlockEntity {

    public static final int OUTPUT_SLOTS = 20;

    public DownpotBehaviour downpotBehaviour;
    public final OutputInventory outputInventory = new OutputInventory();
    private final IItemHandler combinedHandler = new DownpotItemHandler();
    protected LazyOptional<IItemHandler> itemCapability;
    private long activeUntil;

    public DownpotBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        itemCapability = LazyOptional.of(() -> combinedHandler);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        downpotBehaviour = new DownpotBehaviour(this);
        downpotBehaviour.enableMerging();
        behaviours.add(downpotBehaviour);
        // Adds the belt input and item-handling interfaces, so processing components
        // (press, deployer, fan, ...) interact with it exactly like they do with a depot.
        downpotBehaviour.addSubBehaviours(behaviours);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide)
            return;

        boolean powered = level.hasNeighborSignal(worldPosition);
        if (powered)
            moveHeldItemToOutputs();

        boolean active = powered || level.getGameTime() < activeUntil;
        updateActiveState(active);
    }

    // --- inventories -----------------------------------------------------------------------------

    /** 1 input-only slot (the held item) followed by 20 output-only slots. */
    public class DownpotItemHandler implements IItemHandler {

        @Override
        public int getSlots() {
            return 1 + OUTPUT_SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            if (slot == 0)
                return downpotBehaviour == null ? ItemStack.EMPTY : downpotBehaviour.getHeldItemStack();
            return outputInventory.getStackInSlot(slot - 1);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || stack.isEmpty() || downpotBehaviour == null)
                return stack;
            ItemStack remainder = downpotBehaviour.insert(new TransportedItemStack(stack), simulate);
            if (!simulate && remainder != stack)
                notifyUpdate();
            return remainder;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot == 0 || amount <= 0)
                return ItemStack.EMPTY; // input slot is input-only
            return outputInventory.extractItem(slot - 1, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 0 ? (downpotBehaviour == null ? 64 : downpotBehaviour.getMaxStackSize())
                : outputInventory.getSlotLimit(slot - 1);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && downpotBehaviour != null && downpotBehaviour.isItemValid(stack);
        }
    }

    /** Output-only storage; internal code opens the insertion gate while moving items in. */
    public class OutputInventory extends ItemStackHandler {

        private boolean insertionAllowed;

        public OutputInventory() {
            super(OUTPUT_SLOTS);
        }

        public void allowInsertion() {
            insertionAllowed = true;
        }

        public void forbidInsertion() {
            insertionAllowed = false;
        }

        public boolean isEmpty() {
            for (int i = 0; i < getSlots(); i++)
                if (!getStackInSlot(i)
                    .isEmpty())
                    return false;
            return true;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return insertionAllowed ? super.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        protected void onContentsChanged(int slot) {
            notifyUpdate();
        }
    }

    /**
     * Inserts into the output slots on behalf of the behaviour's processing callback. Returns the
     * remainder, which the caller drops - serving as the depot's "cache" with twenty slots.
     */
    public ItemStack insertIntoOutputs(ItemStack stack) {
        if (stack.isEmpty())
            return ItemStack.EMPTY;
        int requested = stack.getCount();
        outputInventory.allowInsertion();
        ItemStack remainder = ItemHandlerHelper.insertItemStacked(outputInventory, stack, false);
        outputInventory.forbidInsertion();
        if (remainder.getCount() != requested)
            markActive();
        return remainder;
    }

    /**
     * Keeps the powered model visible for 10 ticks after an item enters an output slot and plays
     * Create's item hatch sound for the transfer.
     */
    private void markActive() {
        if (level == null || level.isClientSide)
            return;
        activeUntil = level.getGameTime() + 10;
        updateActiveState(true);
        AllSoundEvents.ITEM_HATCH.playOnServer(level, worldPosition);
    }

    private void updateActiveState(boolean active) {
        if (level == null)
            return;
        BlockState state = level.getBlockState(worldPosition);
        if (!state.hasProperty(DownpotBlock.POWERED))
            return;
        if (state.getValue(DownpotBlock.POWERED) == active)
            return;
        level.setBlock(worldPosition, state.setValue(DownpotBlock.POWERED, active), 2);
    }

    // --- item movement ---------------------------------------------------------------------------

    /** Redstone mode: move the held input stack into the output slots right away. */
    private void moveHeldItemToOutputs() {
        ItemStack held = downpotBehaviour.getHeldItemStack();
        if (held.isEmpty())
            return;

        ItemStack remainder = insertIntoOutputs(held.copy());

        if (remainder.getCount() == held.getCount())
            return; // outputs are full

        if (remainder.isEmpty())
            downpotBehaviour.removeHeldItem();
        else
            downpotBehaviour.setHeldItem(new TransportedItemStack(remainder));

        notifyUpdate();
    }

    // --- persistence / capabilities --------------------------------------------------------------

    @Override
    public void write(CompoundTag compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.put("OutputItems", outputInventory.serializeNBT());
    }

    @Override
    protected void read(CompoundTag compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        if (compound.contains("OutputItems"))
            outputInventory.deserializeNBT(compound.getCompound("OutputItems"));
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER)
            return itemCapability.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        itemCapability.invalidate();
    }

    @Override
    public void destroy() {
        super.destroy();
        ItemHelper.dropContents(level, worldPosition, outputInventory);
    }
}
