package io.github.ratherzenith.createoverprocessed.content.hydraulicpress;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.annotation.Nonnull;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.press.PressingBehaviour;
import com.simibubi.create.content.kinetics.press.PressingBehaviour.PressingBehaviourSpecifics;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.recipe.RecipeApplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.wrapper.RecipeWrapper;

/**
 * HYDRAULIC PRESS block entity: a mechanical press that runs on lava.
 *
 * <ul>
 *   <li>Same pressing animation and cycle as the mechanical press, but <b>belt processing only</b>:
 *       no world mode and no basin mode.</li>
 *   <li>Bulk processing is always on: one stroke handles the whole stack.</li>
 *   <li>Sequenced assembly: all consecutive pressing steps are chained, so a single stroke finishes
 *       every connected pressing step of the current assembly pass at once - regardless of how
 *       many steps there are.</li>
 *   <li>Fuel: a regular Forge {@link FluidTank} with a lava-only validator, 32 buckets. A stroke
 *       only starts while at least {@link #LAVA_PER_PRESS} (4 buckets) are stored, and consumes
 *       exactly that on start.</li>
 * </ul>
 */
public class HydraulicPressBlockEntity extends KineticBlockEntity
    implements PressingBehaviourSpecifics, IHaveGoggleInformation {

    /** 32 buckets of lava can be stored. */
    public static final int TANK_CAPACITY = 32000;
    /** One press stroke needs and consumes 4 buckets of lava. */
    public static final int LAVA_PER_PRESS = 4000;

    private static final RecipeWrapper pressingInv = new RecipeWrapper(new ItemStackHandler(1));

    public HydraulicPressingBehaviour pressingBehaviour;
    /** The internal fuel tank: a plain Forge fluid tank that only accepts lava. */
    public final LavaTank tank;
    protected LazyOptional<IFluidHandler> fluidCapability;

    public HydraulicPressBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        tank = new LavaTank(TANK_CAPACITY);
        fluidCapability = LazyOptional.of(() -> tank);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        // The head travels 1.375 blocks down and the head cage reaches above the block.
        return new AABB(worldPosition).expandTowards(0, -1.5, 0)
            .expandTowards(0, 1, 0);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);

        pressingBehaviour = new HydraulicPressingBehaviour(this);
        behaviours.add(pressingBehaviour);
    }

    public PressingBehaviour getPressingBehaviour() {
        return pressingBehaviour;
    }

    // --- fuel ------------------------------------------------------------------------------------

    /**
     * A regular Forge fluid tank with a lava-only validator: any other fluid is rejected on
     * insertion. Content changes are synced to the client for the goggle readout.
     */
    public class LavaTank extends FluidTank {

        public LavaTank(int capacity) {
            super(capacity, stack -> stack.getFluid()
                .is(FluidTags.LAVA));
        }

        @Override
        protected void onContentsChanged() {
            setChanged();
            if (level == null || level.isClientSide)
                return;
            sendData();
        }
    }

    /** Whether at least one press stroke can be paid for. */
    public boolean hasEnoughLava() {
        return tank.getFluidAmount() >= LAVA_PER_PRESS;
    }

    /** Consumes one stroke's worth of lava; returns false (and consumes nothing) if too little. */
    public boolean consumePressFuel() {
        if (!hasEnoughLava())
            return false;
        tank.drain(LAVA_PER_PRESS, IFluidHandler.FluidAction.EXECUTE);
        return true;
    }

    // --- pressing --------------------------------------------------------------------------------

    /** No basin mode: the hydraulic press never processes a basin. */
    @Override
    public boolean tryProcessInBasin(boolean simulate) {
        return false;
    }

    /** No world mode: the hydraulic press never processes loose item entities. */
    @Override
    public boolean tryProcessInWorld(ItemEntity itemEntity, boolean simulate) {
        return false;
    }

    @Override
    public boolean tryProcessOnBelt(TransportedItemStack input, List<ItemStack> outputList, boolean simulate) {
        // Validation pass: without fuel the machine must not hold the item, so the belt keeps moving.
        if (simulate && !hasEnoughLava())
            return false;

        Optional<PressingRecipe> recipe = getRecipe(input.stack);
        if (recipe.isEmpty())
            return false;
        if (simulate)
            return true;

        pressingBehaviour.particleItems.add(input.stack);

        List<ItemStack> outputs = applyPressing(input.stack, recipe.get());
        outputList.addAll(outputs);
        return true;
    }

    /**
     * Applies one press stroke. Plain pressing recipes are applied to the whole stack (bulk). In
     * sequenced assembly, <b>all</b> consecutive pressing steps are chained: a single stroke
     * completes every connected pressing step of the current assembly pass at once, no matter how
     * many there are.
     */
    private List<ItemStack> applyPressing(ItemStack stack, PressingRecipe recipe) {
        List<ItemStack> byproducts = new ArrayList<>();
        ItemStack current = stack.copy();
        int steps = 0;

        while (true) {
            Optional<PressingRecipe> next = SequencedAssemblyRecipe.getRecipe(level, current,
                AllRecipeTypes.PRESSING.getType(), PressingRecipe.class);
            if (next.isEmpty())
                break;

            List<ItemStack> results = RecipeApplier.applyRecipeOn(level, current, next.get(), true);
            if (results.isEmpty())
                return List.of(stack.copy()); // nothing advanced: leave the item as it was

            current = results.remove(0); // first output is the advanced item (or the final result)
            byproducts.addAll(results);
            steps++;

            // Follow only the same assembly pass: once the result is no longer an advancing
            // transitional item, the pass is finished and a fresh assembly must not be started.
            if (!isAssemblyInProgress(current))
                break;
        }

        if (steps == 0)
            return RecipeApplier.applyRecipeOn(level, stack, recipe, true);

        List<ItemStack> outputs = new ArrayList<>();
        if (!current.isEmpty())
            outputs.add(current);
        outputs.addAll(byproducts);
        return outputs;
    }

    private static boolean isAssemblyInProgress(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains("SequencedAssembly", Tag.TAG_COMPOUND);
    }

    public Optional<PressingRecipe> getRecipe(ItemStack item) {
        Optional<PressingRecipe> assemblyRecipe = SequencedAssemblyRecipe.getRecipe(level, item,
            AllRecipeTypes.PRESSING.getType(), PressingRecipe.class);
        if (assemblyRecipe.isPresent())
            return assemblyRecipe;

        pressingInv.setItem(0, item);
        return AllRecipeTypes.PRESSING.find(pressingInv, level);
    }

    @Override
    public boolean canProcessInBulk() {
        return true;
    }

    @Override
    public void onPressingCompleted() {
        // Belt processing only: nothing to schedule after a stroke.
    }

    @Override
    public float getKineticSpeed() {
        return getSpeed();
    }

    @Override
    public int getParticleAmount() {
        return 15;
    }

    // --- persistence / capabilities / goggles -----------------------------------------------------

    @Override
    public void write(CompoundTag compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.put("LavaTank", tank.writeToNBT(new CompoundTag()));
    }

    @Override
    protected void read(CompoundTag compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        if (compound.contains("LavaTank"))
            tank.readFromNBT(compound.getCompound("LavaTank"));
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER && fluidCapability.isPresent())
            return fluidCapability.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        fluidCapability.invalidate();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean added = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        added |= containedFluidTooltip(tooltip, isPlayerSneaking, fluidCapability);
        return added;
    }
}
