package io.github.ratherzenith.createoverprocessed.content.logic_hub;

import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/**
 * One of the six face sliders of the logic hub.
 *
 * <p>Create's {@code SmartBlockEntity} stores behaviours by {@link BehaviourType}, and the stock
 * scroll behaviour always uses the same type. A unique type per face keeps all six sliders alive
 * in the block entity's behaviour map, while {@link #netId()} lets the slider packet address the
 * correct face.</p>
 */
public class FaceScrollOptionBehaviour extends ScrollOptionBehaviour<LogicHubMode> {

    private static final BehaviourType<FaceScrollOptionBehaviour>[] TYPES = new BehaviourType[6];

    static {
        for (Direction face : Direction.values())
            TYPES[face.get3DDataValue()] = new BehaviourType<>("logic_hub_" + face.getSerializedName());
    }

    private final Direction face;

    public FaceScrollOptionBehaviour(LogicHubBlockEntity blockEntity, Direction face) {
        super(LogicHubMode.class,
            Component.translatable("block.createoverprocessed.logic_hub.face."
                + face.getSerializedName()),
            blockEntity,
            new FaceValueBoxTransform(face));
        this.face = face;
        withCallback(value -> blockEntity.setMode(face, LogicHubMode.byOrdinal(value)));
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPES[face.get3DDataValue()];
    }

    @Override
    public int netId() {
        return face.get3DDataValue();
    }

    @Override
    public String getClipboardKey() {
        return "logic_hub_" + face.getSerializedName();
    }

    // The face setting is stored as part of the block entity's Settings array. Keeping the
    // stock "ScrollValue" key would make all six behaviours overwrite each other.
    @Override
    public void write(CompoundTag nbt, boolean clientPacket) {
    }

    @Override
    public void read(CompoundTag nbt, boolean clientPacket) {
    }
}
