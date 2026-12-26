package io.github.ratherzenith.createoverprocessed.content.steampress;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.press.PressingBehaviour;
import com.simibubi.create.content.kinetics.press.PressingBehaviour.PressingBehaviourSpecifics;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.recipe.RecipeApplier;
import com.simibubi.create.foundation.utility.CreateLang;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.wrapper.RecipeWrapper;

/**
 * STEAM PRESS block entity.
 *
 * <p>The press has no shaft and no fluid tank. Instead it reads up to two adjacent horizontal steam
 * engines (one on each side) and derives its working speed from their boilers:
 *
 * <ol>
 *   <li>all connected boilers passive -> idle;</li>
 *   <li>at least one active boiler, but the fastest engine below 16 RPM -> idle;</li>
 *   <li>at least one active boiler and engine speed &gt;= 16 RPM -> press speed = engine RPM * 4,
 *       bulk pressing on, sequenced multi-step pressing off;</li>
 *   <li>two engines, both boilers active, both at 64 RPM -> press speed 512 RPM, bulk pressing and
 *       sequenced multi-step pressing on.</li>
 * </ol>
 *
 * <p>World and basin modes are refused; only belt processing is supported, like the hydraulic press.
 */
public class SteamPressBlockEntity extends SmartBlockEntity
    implements PressingBehaviourSpecifics, IHaveGoggleInformation {

    private static final RecipeWrapper pressingInv = new RecipeWrapper(new ItemStackHandler(1));

    public PressingBehaviour pressingBehaviour;

    /** Synced to the client: 0 while the press is idle. */
    private float inputSpeed;
    /** Synced to the client: highest raw engine RPM, used by the goggle readout. */
    private float engineRpm;
    /** Sequenced multi-step pressing is only enabled at 512 RPM. */
    private boolean multiStep;

    public SteamPressBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        // The head travels 1.375 blocks down and the cage reaches above the block.
        return new AABB(worldPosition).expandTowards(0, -1.5, 0)
            .expandTowards(0, 1, 0);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        pressingBehaviour = new SteamPressingBehaviour(this);
        behaviours.add(pressingBehaviour);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide)
            return;
        refreshEngines();
    }

    // --- engine / boiler evaluation ----------------------------------------------------------

    private void refreshEngines() {
        BlockState pressState = getBlockState();
        Direction east = pressState.getValue(SteamPressBlock.FACING)
            .getClockWise();

        List<EngineState> engines = new ArrayList<>(2);
        for (Direction side : new Direction[] { east, east.getOpposite() }) {
            BlockPos enginePos = worldPosition.relative(side);
            BlockState engineState = level.getBlockState(enginePos);
            if (!SteamPressBlock.isEngineSide(pressState, side, engineState))
                continue;
            if (!(level.getBlockEntity(enginePos) instanceof SteamEngineBlockEntity engine))
                continue;

            // One engine drives either its powered shaft or a press, never both.
            BlockState shaftState = level.getBlockState(SteamEngineBlock.getShaftPos(engineState, enginePos));
            if (AllBlocks.POWERED_SHAFT.has(shaftState))
                continue;

            FluidTankBlockEntity tank = engine.getTank();
            if (tank == null)
                continue;

            int boilerSize = tank.getTotalTankSize();
            float efficiency = tank.boiler.getEngineEfficiency(boilerSize);
            boolean passive = tank.boiler.isPassive(boilerSize);
            int rpm = efficiency <= 0 ? 0 : engineRpmFromEfficiency(efficiency);
            engines.add(new EngineState(rpm, passive));
        }

        boolean anyEngine = !engines.isEmpty();
        boolean allPassive = true;
        float maxRpm = 0;
        for (EngineState engine : engines) {
            allPassive &= engine.passive();
            maxRpm = Math.max(maxRpm, engine.rpm());
        }

        boolean working = anyEngine && !allPassive && maxRpm >= 16f;
        boolean newMultiStep = working && engines.size() == 2
            && !engines.get(0)
                .passive()
            && !engines.get(1)
                .passive()
            && engines.get(0)
                .rpm() >= 64
            && engines.get(1)
                .rpm() >= 64;
        float newInputSpeed = working ? (newMultiStep ? 512f : maxRpm * 4f) : 0f;

        if (!Mth.equal(newInputSpeed, inputSpeed) || !Mth.equal(maxRpm, engineRpm) || newMultiStep != multiStep) {
            inputSpeed = newInputSpeed;
            engineRpm = maxRpm;
            multiStep = newMultiStep;
            sendData();
        }
    }

    /** Mirrors {@code PoweredShaftBlockEntity}'s speed steps: 16 / 32 / 48 / 64 RPM. */
    private static int engineRpmFromEfficiency(float efficiency) {
        int speedModifier = 1 + (efficiency >= 1f ? 3 : Math.min(2, (int) Math.floor(efficiency * 4)));
        return 16 * speedModifier;
    }

    private record EngineState(int rpm, boolean passive) {
    }

    // --- pressing ----------------------------------------------------------------------------

    @Override
    public boolean tryProcessInBasin(boolean simulate) {
        return false;
    }

    @Override
    public boolean tryProcessInWorld(ItemEntity itemEntity, boolean simulate) {
        return false;
    }

    @Override
    public boolean tryProcessOnBelt(TransportedItemStack input, List<ItemStack> outputList, boolean simulate) {
        if (!isWorking())
            return false;

        Optional<PressingRecipe> recipe = getRecipe(input.stack);
        if (recipe.isEmpty())
            return false;
        if (simulate)
            return true;

        pressingBehaviour.particleItems.add(input.stack);

        // Bulk pressing is always on while the press runs. Sequenced assembly chains all consecutive
        // pressing steps only in the 512 RPM mode.
        List<ItemStack> outputs = multiStep ? applyChainedPressing(input.stack, recipe.get())
            : RecipeApplier.applyRecipeOn(level, input.stack, recipe.get(), true);
        outputList.addAll(outputs);
        return true;
    }

    private List<ItemStack> applyChainedPressing(ItemStack stack, PressingRecipe firstRecipe) {
        List<ItemStack> byproducts = new ArrayList<>();
        ItemStack current = stack.copy();

        List<ItemStack> results = RecipeApplier.applyRecipeOn(level, current, firstRecipe, true);
        if (results.isEmpty())
            return List.of(stack.copy());
        current = results.remove(0);
        byproducts.addAll(results);

        while (isAssemblyInProgress(current)) {
            Optional<PressingRecipe> next = SequencedAssemblyRecipe.getRecipe(level, current,
                AllRecipeTypes.PRESSING.getType(), PressingRecipe.class);
            if (next.isEmpty())
                break;

            results = RecipeApplier.applyRecipeOn(level, current, next.get(), true);
            if (results.isEmpty())
                break;
            current = results.remove(0);
            byproducts.addAll(results);
        }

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
        return isWorking();
    }

    @Override
    public void onPressingCompleted() {
        // Belt processing only: nothing to schedule after a stroke.
    }

    @Override
    public float getKineticSpeed() {
        return inputSpeed;
    }

    @Override
    public int getParticleAmount() {
        return 15;
    }

    public PressingBehaviour getPressingBehaviour() {
        return pressingBehaviour;
    }

    public boolean isWorking() {
        return inputSpeed > 0;
    }

    public float getInputSpeed() {
        return inputSpeed;
    }

    public float getEngineRpm() {
        return engineRpm;
    }

    public boolean isMultiStep() {
        return multiStep;
    }

    // --- persistence / goggles ----------------------------------------------------------------

    @Override
    public void write(CompoundTag compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.putFloat("InputSpeed", inputSpeed);
        compound.putFloat("EngineRpm", engineRpm);
        compound.putBoolean("MultiStep", multiStep);
    }

    @Override
    protected void read(CompoundTag compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        inputSpeed = compound.getFloat("InputSpeed");
        engineRpm = compound.getFloat("EngineRpm");
        multiStep = compound.getBoolean("MultiStep");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        // Use CreateLang.builder() + Component so our own namespace keys are not prefixed with
        // "create."; forGoggles adds the same indentation Create's own overlays use (keeps the text
        // clear of the goggles icon in the top left).
        CreateLang.builder()
            .add(Component.translatable("createoverprocessed.gui.steam_press.engine_speed", format(engineRpm)))
            .style(ChatFormatting.GOLD)
            .forGoggles(tooltip);
        CreateLang.builder()
            .add(Component.translatable("createoverprocessed.gui.steam_press.press_speed", format(inputSpeed)))
            .style(isWorking() ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY)
            .forGoggles(tooltip, 1);
        if (multiStep)
            CreateLang.builder()
                .add(Component.translatable("createoverprocessed.gui.steam_press.sequenced"))
                .style(ChatFormatting.GREEN)
                .forGoggles(tooltip, 1);
        return true;
    }

    private static String format(float value) {
        return String.format(java.util.Locale.ROOT, "%.0f", value);
    }
}
