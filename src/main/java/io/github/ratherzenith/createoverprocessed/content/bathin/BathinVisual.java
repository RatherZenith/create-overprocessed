package io.github.ratherzenith.createoverprocessed.content.bathin;

import java.util.function.Consumer;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.content.kinetics.base.RotatingInstance;
import com.simibubi.create.foundation.render.AllInstanceTypes;

import io.github.ratherzenith.createoverprocessed.content.BathinContent;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.model.Models;

import net.minecraft.core.Direction;

/**
 * Flywheel visual: a shaft running through the block plus the mixer, both spinning around the
 * block's rotation axis (X, the shaft axis) in sync with the kinetic network.
 */
public class BathinVisual extends KineticBlockEntityVisual<BathinBlockEntity> {

    private final RotatingInstance shaft;
    private final RotatingInstance mixer;

    public BathinVisual(VisualizationContext context, BathinBlockEntity blockEntity, float partialTick) {
        super(context, blockEntity, partialTick);

        // Create's shaft model is authored around Y, so rotate it onto the block axis (UP -> X).
        shaft = instancerProvider()
            .instancer(AllInstanceTypes.ROTATING, Models.partial(AllPartialModels.SHAFT))
            .createInstance()
            .rotateToFace(rotationAxis())
            .setup(blockEntity)
            .setPosition(getVisualPosition());
        shaft.setChanged();

        // The mixer is authored around X, so align from EAST (+X) instead of the default UP.
        mixer = instancerProvider()
            .instancer(AllInstanceTypes.ROTATING, Models.partial(BathinContent.BATHIN_MIXER))
            .createInstance()
            .rotateToFace(Direction.EAST, rotationAxis())
            .setup(blockEntity)
            .setPosition(getVisualPosition());
        mixer.setChanged();
    }

    @Override
    public void update(float partialTick) {
        shaft.setup(blockEntity)
            .setChanged();
        mixer.setup(blockEntity)
            .setChanged();
    }

    @Override
    public void updateLight(float partialTick) {
        relight(shaft);
        relight(mixer);
    }

    @Override
    protected void _delete() {
        shaft.delete();
        mixer.delete();
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        consumer.accept(shaft);
        consumer.accept(mixer);
    }
}
