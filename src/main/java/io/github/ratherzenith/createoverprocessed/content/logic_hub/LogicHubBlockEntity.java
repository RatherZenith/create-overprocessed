package io.github.ratherzenith.createoverprocessed.content.logic_hub;

import java.util.Arrays;
import java.util.List;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * State and redstone logic for the logic hub.
 *
 * <p>The six face settings are stored as a compact int array. The blockstate only carries the
 * five display textures for the multipart model; the actual gate configuration and input bits
 * stay in this block entity.</p>
 */
public class LogicHubBlockEntity extends SmartBlockEntity implements TransformableBlockEntity {

    private final LogicHubMode[] modes = new LogicHubMode[6];
    private final boolean[] inputs = new boolean[6];
    private FaceScrollOptionBehaviour[] faceBehaviours;
    private boolean configured;
    private boolean needsLogicUpdate;

    public LogicHubBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        Arrays.fill(modes, LogicHubMode.NONE);
        syncBehaviourValues();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        faceBehaviours = new FaceScrollOptionBehaviour[6];
        for (Direction face : Direction.values()) {
            FaceScrollOptionBehaviour behaviour = new FaceScrollOptionBehaviour(this, face);
            faceBehaviours[face.get3DDataValue()] = behaviour;
            behaviours.add(behaviour);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        needsLogicUpdate = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (needsLogicUpdate) {
            needsLogicUpdate = false;
            if (level != null && !level.isClientSide)
                updateLogic();
        }
    }

    public void updateLogic() {
        if (level == null || level.isClientSide)
            return;
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof LogicHubBlock))
            return;

        boolean[] previousOutputs = evaluateOutputs();
        boolean inputsChanged = readInputs();
        boolean visualChanged = refreshVisualState();
        boolean outputsChanged = !Arrays.equals(previousOutputs, evaluateOutputs());

        if (inputsChanged || visualChanged) {
            setChanged();
            sendData();
        }
        if (outputsChanged)
            level.updateNeighborsAt(worldPosition, state.getBlock());
    }

    /**
     * Re-reads all INPUT faces. Redstone wire is handled specially because vanilla wire does not
     * report a signal downwards through {@code getSignal}; reading its POWER property makes a
     * wire lying on top of the block usable as an input.
     */
    private boolean readInputs() {
        boolean changed = false;
        for (Direction face : Direction.values()) {
            int index = face.get3DDataValue();
            boolean powered = false;

            if (modes[index] == LogicHubMode.INPUT) {
                BlockPos neighbour = worldPosition.relative(face);
                BlockState neighbourState = level.getBlockState(neighbour);
                if (neighbourState.is(Blocks.REDSTONE_WIRE)) {
                    powered = neighbourState.getValue(RedStoneWireBlock.POWER) > 0;
                } else {
                    int signal = Math.max(
                        level.getSignal(neighbour, face),
                        level.getDirectSignal(neighbour, face)
                    );
                    powered = signal > 0;
                }
            }

            if (inputs[index] != powered) {
                inputs[index] = powered;
                changed = true;
            }
        }
        return changed;
    }

    private boolean[] evaluateOutputs() {
        boolean any = false;
        boolean all = true;
        for (Direction face : Direction.values()) {
            int index = face.get3DDataValue();
            if (modes[index] == LogicHubMode.INPUT) {
                boolean value = inputs[index];
                any |= value;
                all &= value;
            }
        }

        boolean[] outputs = new boolean[6];
        for (Direction face : Direction.values()) {
            int index = face.get3DDataValue();
            outputs[index] = modes[index].evaluate(all, any);
        }
        return outputs;
    }

    private boolean refreshVisualState() {
        if (level == null || level.isClientSide)
            return false;

        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof LogicHubBlock))
            return false;

        boolean[] outputs = evaluateOutputs();
        boolean changed = false;
        for (Direction face : Direction.values()) {
            LogicHubFaceTexture texture = faceTexture(face, outputs);
            EnumProperty<LogicHubFaceTexture> property = LogicHubBlock.faceProperty(face);
            if (state.getValue(property) != texture) {
                state = state.setValue(property, texture);
                changed = true;
            }
        }

        if (changed)
            level.setBlock(worldPosition, state, 2);
        return changed;
    }

    private LogicHubFaceTexture faceTexture(Direction face, boolean[] outputs) {
        int index = face.get3DDataValue();
        LogicHubMode mode = modes[index];
        if (mode == LogicHubMode.INPUT)
            return inputs[index] ? LogicHubFaceTexture.INPUT_POWERED : LogicHubFaceTexture.INPUT;
        if (mode.isGate())
            return outputs[index] ? LogicHubFaceTexture.OUTPUT_POWERED : LogicHubFaceTexture.OUTPUT;
        return LogicHubFaceTexture.NONE;
    }

    public void setMode(Direction face, LogicHubMode mode) {
        if (level == null || level.isClientSide)
            return;

        int index = face.get3DDataValue();
        if (modes[index] == mode)
            return;

        boolean[] previousOutputs = evaluateOutputs();
        modes[index] = mode;
        configured = true;

        boolean inputsChanged = readInputs();
        boolean visualChanged = refreshVisualState();
        boolean outputsChanged = !Arrays.equals(previousOutputs, evaluateOutputs());

        syncBehaviourValue(face);
        setChanged();
        sendData();

        if (outputsChanged)
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
    }

    private void syncBehaviourValues() {
        if (faceBehaviours == null)
            return;
        for (Direction face : Direction.values())
            syncBehaviourValue(face);
    }

    private void syncBehaviourValue(Direction face) {
        if (faceBehaviours == null)
            return;
        FaceScrollOptionBehaviour behaviour = faceBehaviours[face.get3DDataValue()];
        if (behaviour != null)
            behaviour.value = modes[face.get3DDataValue()].ordinal();
    }

    @Override
    public void transform(BlockEntity blockEntity, StructureTransform transform) {
        LogicHubMode[] old = modes.clone();
        for (Direction face : Direction.values()) {
            Direction newFace = LogicHubBlock.transformFace(face, transform);
            modes[newFace.get3DDataValue()] = old[face.get3DDataValue()];
        }

        syncBehaviourValues();
        if (level != null && !level.isClientSide)
            updateLogic();
        notifyUpdate();
    }

    @Override
    public void write(CompoundTag compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.putIntArray("Settings", settings());
        compound.putBoolean("Configured", configured);
    }

    @Override
    public void writeSafe(CompoundTag compound) {
        super.writeSafe(compound);
        compound.putIntArray("Settings", settings());
        compound.putBoolean("Configured", configured);
    }

    @Override
    protected void read(CompoundTag compound, boolean clientPacket) {
        super.read(compound, clientPacket);

        Arrays.fill(modes, LogicHubMode.NONE);
        int[] settings = compound.getIntArray("Settings");
        for (int i = 0; i < modes.length && i < settings.length; i++)
            modes[i] = LogicHubMode.byOrdinal(settings[i]);

        configured = compound.getBoolean("Configured");
        if (!configured) {
            for (LogicHubMode mode : modes) {
                if (mode != LogicHubMode.NONE) {
                    configured = true;
                    break;
                }
            }
        }

        syncBehaviourValues();
        needsLogicUpdate = true;
    }

    private int[] settings() {
        int[] settings = new int[6];
        for (int i = 0; i < settings.length; i++)
            settings[i] = modes[i].ordinal();
        return settings;
    }
}
