package io.github.ratherzenith.createoverprocessed.content.bathin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nonnull;

import com.simibubi.create.content.fluids.spout.FillingBySpout;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.processing.basin.BasinBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour.TankSegment;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.InvManipulationBehaviour;
import com.simibubi.create.foundation.fluid.FluidHelper;
import com.simibubi.create.foundation.item.ItemHelper;

import net.createmod.catnip.data.IntAttached;
import net.createmod.catnip.nbt.NBTHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.wrapper.CombinedInvWrapper;

/**
 * Bathin block entity: a kinetic block carrying basin-like logistics plus spout-style filling.
 *
 * <ul>
 *   <li>one I/O item slot (insert + extract) and one output-only slot. Each slot holds up to
 *       {@link #MAX_ITEMS_PER_SLOT} of the same item, regardless of that item's own max stack size
 *       (see {@link BathinInventory}). Only the output slot is pushed out of the canal.</li>
 *   <li>one 16 bucket fluid tank (fill and drain).</li>
 *   <li>a filling process: an internal cooldown counts down only while the machine can actually
 *       work (items in the I/O slot, fluid in the tank, rotation); at zero it runs one instant
 *       spout-style filling pass over up to {@code parallel} items (the parallelism depends on the
 *       RPM), then resets. Missing items, fluid or rotation freezes the cooldown, and any of the
 *       three idling for longer than {@link #IDLE_RESET_TICKS} ticks parks it back at full.</li>
 *   <li>basin-like output: the canal opens towards a valid target and pushes the output slot, with
 *       the basin output animation. Items only, never fluid.</li>
 * </ul>
 */
public class BathinBlockEntity extends KineticBlockEntity {

    public static final int IO_SLOTS = 1;
    public static final int OUTPUT_SLOTS = 1;
    public static final int TANK_CAPACITY = 16000; // 16 buckets
    public static final int OUTPUT_ANIMATION_TIME = 10;
    /** Cooldown is reset to this after each filling pass, and parked here while the machine idles. */
    public static final int FILLING_COOLDOWN = 320;
    /**
     * If items, fluid or rotation stay absent for more than this many consecutive ticks, the
     * cooldown is reset to {@link #FILLING_COOLDOWN} until all three are available again.
     */
    public static final int IDLE_RESET_TICKS = 20;
    /**
     * The idle timers stop counting here (one past {@link #IDLE_RESET_TICKS}). Reaching it resets
     * the cooldown once; the freeze in {@link #tickFilling()} then keeps it untouched for the rest
     * of the idle period, because whenever a timer has climbed this far its condition is still
     * holding this very tick.
     */
    private static final int IDLE_TIMER_MAX = IDLE_RESET_TICKS + 1;
    /** Max items per slot (I/O and output), regardless of the item's own max stack size. */
    public static final int MAX_ITEMS_PER_SLOT = 16;

    public BathinInventory ioInventory;     // input + output
    public BathinInventory outputInventory; // output only

    public SmartFluidTankBehaviour tank;

    /** Items currently flying out of the canal (client animation, same idea as the basin). */
    public List<IntAttached<ItemStack>> visualizedOutputItems =
        Collections.synchronizedList(new ArrayList<>());

    protected LazyOptional<IItemHandlerModifiable> itemCapability;

    private int tickCounter;
    private int fillingCooldown = FILLING_COOLDOWN;
    // Idle timers, clamped at IDLE_TIMER_MAX: consecutive ticks without items / fluid / rotation.
    private int emptyIoTime;
    private int emptyTankTime;
    private int stoppedTime;

    public BathinBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        ioInventory = new BathinInventory(IO_SLOTS, this);
        outputInventory = new BathinInventory(OUTPUT_SLOTS, this).forbidInsertion();
        itemCapability = LazyOptional.of(() -> new CombinedInvWrapper(ioInventory, outputInventory));
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new DirectBeltInputBehaviour(this));

        tank = new SmartFluidTankBehaviour(SmartFluidTankBehaviour.INPUT, this, 1, TANK_CAPACITY, true);
        behaviours.add(tank);

        super.addBehaviours(behaviours);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null)
            return;

        if (level.isClientSide) {
            visualizedOutputItems.forEach(IntAttached::decrement);
            visualizedOutputItems.removeIf(IntAttached::isOrBelowZero);
            return;
        }

        tickFilling();

        if (++tickCounter >= 20) {
            tickCounter = 0;
            updateOutput();
        }
    }

    // --- filling --------------------------------------------------------------------------------

    /**
     * Counts the cooldown down while the machine can actually work (items in the I/O slot, fluid in
     * the tank, rotation) and runs one pass when it reaches zero.
     *
     * <p>While any of those three is missing, the cooldown freezes. If any of them stays missing
     * long enough for its idle timer to saturate ({@link #IDLE_TIMER_MAX} ticks), the cooldown is
     * reset to {@link #FILLING_COOLDOWN} <b>once</b>; the freeze then leaves it untouched until all
     * three are available again.
     */
    private void tickFilling() {
        boolean hasItems = hasItemsToProcess();
        boolean hasFluid = hasFluidToFill();
        boolean spinning = getSpeed() != 0;

        emptyIoTime = hasItems ? 0 : Math.min(emptyIoTime + 1, IDLE_TIMER_MAX);
        emptyTankTime = hasFluid ? 0 : Math.min(emptyTankTime + 1, IDLE_TIMER_MAX);
        stoppedTime = spinning ? 0 : Math.min(stoppedTime + 1, IDLE_TIMER_MAX);

        // One-shot reset when a timer saturates. Writing it again is pointless: a saturated timer
        // means its condition still holds right now, so the freeze below would return anyway.
        if (emptyIoTime == IDLE_TIMER_MAX || emptyTankTime == IDLE_TIMER_MAX
            || stoppedTime == IDLE_TIMER_MAX) {
            fillingCooldown = FILLING_COOLDOWN;
        }

        // Freeze while the machine cannot work, so idling never eats into the cooldown.
        if (!hasItems || !hasFluid || !spinning)
            return;

        float speed = Math.abs(getSpeed());
        fillingCooldown -= cooldownRate(speed);
        if (fillingCooldown > 0)
            return;

        // Reset regardless of the outcome, as asked, to avoid needless work every tick.
        fillingCooldown = FILLING_COOLDOWN;
        doFilling(parallelCount(speed));
    }

    private boolean hasItemsToProcess() {
        for (int slot = 0; slot < ioInventory.getSlots(); slot++)
            if (!ioInventory.getStackInSlot(slot)
                .isEmpty())
                return true;
        return false;
    }

    /** Whether the tank holds any fluid at all; without it the cooldown freezes. */
    private boolean hasFluidToFill() {
        if (tank == null)
            return false;
        return !tank.getPrimaryHandler()
            .getFluid()
            .isEmpty();
    }

    /** Per-tick cooldown decrement for the given RPM. 0 means "cannot work". */
    private static int cooldownRate(float rpm) {
        if (rpm <= 0)
            return 0;
        if (rpm < 32)
            return 1;
        if (rpm < 64)
            return 2;
        if (rpm < 128)
            return 4;
        return 8; // 128..256 and >=256
    }

    /** How many I/O slots one filling pass may touch for the given RPM. */
    private static int parallelCount(float rpm) {
        if (rpm <= 0)
            return 0;
        if (rpm < 32)
            return 1;
        if (rpm < 64)
            return 2;
        if (rpm < 128)
            return 4;
        if (rpm < 256)
            return 8;
        return 16;
    }

    /** Runs one filling pass: fills up to {@code parallel} items from the I/O slot(s). */
    private void doFilling(int parallel) {
        boolean changed = false;
        for (int i = 0; i < parallel; i++) {
            if (!tryFillOne())
                break;
            changed = true;
        }
        if (changed) {
            sendData();
            setChanged();
        }
    }

    /** Fills one item from the first non-empty I/O slot. */
    private boolean tryFillOne() {
        for (int slot = 0; slot < ioInventory.getSlots(); slot++) {
            if (!ioInventory.getStackInSlot(slot)
                .isEmpty())
                return tryFill(slot);
        }
        return false;
    }

    /** One spout-style instant filling of a single item in one I/O slot. */
    private boolean tryFill(int slot) {
        ItemStack stack = ioInventory.getStackInSlot(slot);
        if (stack.isEmpty())
            return false;

        FluidStack fluid = tank == null ? FluidStack.EMPTY
            : tank.getPrimaryHandler()
                .getFluid();
        if (fluid.isEmpty())
            return false;
        if (!FillingBySpout.canItemBeFilled(level, stack))
            return false;

        int required = FillingBySpout.getRequiredAmountForItem(level, stack, fluid.copy());
        if (required == -1 || required > fluid.getAmount())
            return false;

        // FillingBySpout mutates the stacks it is handed, so pass copies: this only computes the
        // result, leaving the real item and fluid untouched.
        ItemStack result = FillingBySpout.fillItem(level, required, stack.copy(), fluid.copy());
        if (result.isEmpty())
            return false;

        // The result must land in the output slot. Simulate first: if it does not fit, skip, so a
        // processed item never falls back into the I/O slot.
        outputInventory.allowInsertion();
        boolean fits = false;
        for (int i = 0; i < outputInventory.getSlots(); i++) {
            if (outputInventory.insertItem(i, result.copy(), true)
                .getCount() < result.getCount()) {
                fits = true;
                break;
            }
        }
        if (!fits) {
            outputInventory.forbidInsertion();
            return false;
        }

        // Commit: consume the fluid and one input item, then place the result.
        tank.getPrimaryHandler()
            .setFluid(FluidHelper.copyStackWithAmount(fluid, fluid.getAmount() - required));
        ItemHandlerHelper.insertItemStacked(outputInventory, result.copy(), false);
        outputInventory.forbidInsertion();

        ItemStack remaining = stack.copy();
        remaining.shrink(1);
        ioInventory.setStackInSlot(slot, remaining);
        return true;
    }

    /**
     * A single slot holding up to {@link #MAX_ITEMS_PER_SLOT} of the <b>same</b> item regardless of
     * that item's own max stack size: 16 stone, 16 snowballs, 16 identical diamond swords, ...
     * Used for both the I/O slot and the output slot. Insertion can be blocked for automation.
     */
    public static class BathinInventory extends ItemStackHandler {

        private final BathinBlockEntity blockEntity;
        private boolean insertionAllowed = true;

        public BathinInventory(int slots, BathinBlockEntity blockEntity) {
            super(slots);
            this.blockEntity = blockEntity;
        }

        public BathinInventory allowInsertion() {
            insertionAllowed = true;
            return this;
        }

        public BathinInventory forbidInsertion() {
            insertionAllowed = false;
            return this;
        }

        @Override
        public int getSlotLimit(int slot) {
            return MAX_ITEMS_PER_SLOT;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!insertionAllowed || stack.isEmpty())
                return stack;

            ItemStack existing = getStackInSlot(slot);
            int limit = getSlotLimit(slot);
            if (!existing.isEmpty()) {
                if (!sameItem(existing, stack))
                    return stack;
                limit -= existing.getCount();
            }
            if (limit <= 0)
                return stack;

            int toInsert = Math.min(limit, stack.getCount());
            if (!simulate) {
                ItemStack placed = existing.isEmpty() ? stack.copy() : existing.copy();
                placed.setCount((existing.isEmpty() ? 0 : existing.getCount()) + toInsert);
                setStackInSlot(slot, placed);
            }

            if (toInsert >= stack.getCount())
                return ItemStack.EMPTY;
            ItemStack remainder = stack.copy();
            remainder.setCount(stack.getCount() - toInsert);
            return remainder;
        }

        /** Same item and identical tags, so damaged/named items do not merge. */
        private static boolean sameItem(ItemStack a, ItemStack b) {
            return a.getItem() == b.getItem() && ItemStack.isSameItemSameTags(a, b);
        }

        @Override
        protected void onContentsChanged(int slot) {
            blockEntity.notifyUpdate();
        }
    }

    // --- basin-like output ----------------------------------------------------------------------

    /**
     * Opens the canal while the side it faces has a valid output target, then pushes the output
     * slot. The facing itself is entirely player-controlled (placement + wrench), so unlike before
     * this never rotates the block; the canal just opens and closes. Uses Create's own
     * {@link BasinBlock#canOutputTo} judgement, so only real open outputs (funnels, belts, depots)
     * count - not every container.
     */
    private void updateOutput() {
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof BathinBlock))
            return;

        Direction facing = state.getValue(BathinBlock.FACING);
        boolean open = BasinBlock.canOutputTo(level, worldPosition, facing);

        if (state.getValue(BathinBlock.CANAL) != open) {
            level.setBlockAndUpdate(worldPosition, state.setValue(BathinBlock.CANAL, open));
            notifyUpdate();
        }
        if (open)
            pushOutputs(facing);
    }

    /** Pushes the output slot into the block one level below the canal side. Items only. */
    private void pushOutputs(Direction facing) {
        BlockPos targetPos = worldPosition.below()
            .relative(facing);
        BlockEntity be = level.getBlockEntity(targetPos);

        InvManipulationBehaviour inserter = be == null ? null
            : BlockEntityBehaviour.get(level, targetPos, InvManipulationBehaviour.TYPE);
        IItemHandler targetInv = be == null ? null
            : be.getCapability(ForgeCapabilities.ITEM_HANDLER, facing.getOpposite())
                .orElse(inserter == null ? null : inserter.getInventory());

        if (targetInv == null)
            return;

        for (int slot = 0; slot < outputInventory.getSlots(); slot++) {
            ItemStack stack = outputInventory.getStackInSlot(slot);
            if (stack.isEmpty())
                continue;
            if (ItemHandlerHelper.insertItemStacked(targetInv, stack.copy(), true)
                .getCount() == stack.getCount())
                continue;

            if (visualizedOutputItems.size() < 3)
                visualizedOutputItems.add(IntAttached.withZero(stack.copy()));

            ItemStack remainder = ItemHandlerHelper.insertItemStacked(targetInv, stack.copy(), false);
            outputInventory.setStackInSlot(slot, remainder);
        }

        sendData();
        setChanged();
    }

    public float getTotalFluidUnits(float partialTicks) {
        if (tank == null)
            return 0;
        float total = 0;
        int rendered = 0;
        for (TankSegment segment : tank.getTanks()) {
            if (segment.getRenderedFluid().isEmpty())
                continue;
            float units = segment.getTotalUnits(partialTicks);
            if (units < 1)
                continue;
            total += units;
            rendered++;
        }
        if (rendered == 0 || total < 1)
            return 0;
        return total;
    }

    public int getFillingCooldown() {
        return fillingCooldown;
    }

    @Override
    public void write(CompoundTag compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.put("InputItems", ioInventory.serializeNBT());
        compound.put("OutputItems", outputInventory.serializeNBT());
        compound.putInt("FillingCooldown", fillingCooldown);

        if (!clientPacket)
            return;
        compound.put("VisualizedItems", NBTHelper.writeCompoundList(visualizedOutputItems,
            ia -> ia.getValue()
                .serializeNBT()));
        visualizedOutputItems.clear();
    }

    @Override
    protected void read(CompoundTag compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        ioInventory.deserializeNBT(compound.getCompound("InputItems"));
        outputInventory.deserializeNBT(compound.getCompound("OutputItems"));
        if (compound.contains("FillingCooldown"))
            fillingCooldown = compound.getInt("FillingCooldown");

        if (!clientPacket)
            return;
        NBTHelper.iterateCompoundList(compound.getList("VisualizedItems", Tag.TAG_COMPOUND),
            c -> visualizedOutputItems.add(IntAttached.with(OUTPUT_ANIMATION_TIME, ItemStack.of(c))));
    }

    @Override
    public void destroy() {
        super.destroy();
        ItemHelper.dropContents(level, worldPosition, ioInventory);
        ItemHelper.dropContents(level, worldPosition, outputInventory);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        itemCapability.invalidate();
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER)
            return itemCapability.cast();
        if (cap == ForgeCapabilities.FLUID_HANDLER && tank != null)
            return tank.getCapability()
                .cast();
        return super.getCapability(cap, side);
    }
}
