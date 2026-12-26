package io.github.ratherzenith.createoverprocessed.content.steampress;

import java.util.function.Consumer;

import com.simibubi.create.content.kinetics.press.PressingBehaviour;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import net.minecraft.client.renderer.LevelRenderer;

import io.github.ratherzenith.createoverprocessed.content.SteamPressContent;

/**
 * Flywheel visual for the steam press: only the moving head remains animated. The flywheel geometry
 * is part of the block model, so there is no separate rotating instance to light and transform.
 */
public class SteamPressVisual extends AbstractBlockEntityVisual<SteamPressBlockEntity> implements SimpleDynamicVisual {

    private final TransformedInstance head;
    /** Last packed light sampled for the instance; -1 forces a first update. */
    private int lastLight = -1;

    public SteamPressVisual(VisualizationContext context, SteamPressBlockEntity blockEntity, float partialTick) {
        super(context, blockEntity, partialTick);

        head = instancerProvider()
            .instancer(InstanceTypes.TRANSFORMED, Models.partial(SteamPressContent.STEAM_PRESS_HEAD))
            .createInstance();

        animate(partialTick);
    }

    @Override
    public void beginFrame(DynamicVisual.Context context) {
        // The press block is a full cube, so the packed light at the block position itself is dark.
        // The visible part of the ram hangs below the block; sample the air space below instead.
        int light = LevelRenderer.getLightColor(level, pos.below());
        if (light != lastLight) {
            lastLight = light;
            relight(pos.below(), head);
        }
        animate(context.partialTick());
    }

    private void animate(float partialTicks) {
        PressingBehaviour pressingBehaviour = blockEntity.getPressingBehaviour();
        // The head model is two pixels lower than Create's press head; shorten the stroke so the
        // bottom stop point on depots and belts is two pixels higher.
        float headOffset = SteamPressRenderer.renderedHeadOffset(pressingBehaviour, partialTicks);

        head.setIdentityTransform()
            .translate(getVisualPosition())
            .translate(0, -headOffset, 0)
            .setChanged();
    }

    @Override
    public void updateLight(float partialTick) {
        lastLight = LevelRenderer.getLightColor(level, pos.below());
        relight(pos.below(), head);
    }

    @Override
    protected void _delete() {
        head.delete();
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        consumer.accept(head);
    }
}
