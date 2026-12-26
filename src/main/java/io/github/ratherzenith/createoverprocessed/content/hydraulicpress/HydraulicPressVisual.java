package io.github.ratherzenith.createoverprocessed.content.hydraulicpress;

import java.util.function.Consumer;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.ShaftVisual;
import com.simibubi.create.content.kinetics.press.PressingBehaviour;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.OrientedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;

import io.github.ratherzenith.createoverprocessed.content.HydraulicPressContent;

/**
 * Flywheel visual for the hydraulic press: the through-shaft (from {@link ShaftVisual}) plus the
 * head, which only ever translates along Y with the press cycle - exactly like the mechanical
 * press's visual. The head model is four-fold symmetric, so no facing rotation is needed.
 */
public class HydraulicPressVisual extends ShaftVisual<HydraulicPressBlockEntity> implements SimpleDynamicVisual {

    private final OrientedInstance pressHead;

    public HydraulicPressVisual(VisualizationContext context, HydraulicPressBlockEntity blockEntity, float partialTick) {
        super(context, blockEntity, partialTick);

        pressHead = instancerProvider()
            .instancer(InstanceTypes.ORIENTED, Models.partial(HydraulicPressContent.HYDRAULIC_PRESS_HEAD))
            .createInstance();

        transformModels(partialTick);
    }

    @Override
    public void beginFrame(DynamicVisual.Context ctx) {
        transformModels(ctx.partialTick());
    }

    private void transformModels(float pt) {
        float renderedHeadOffset = getRenderedHeadOffset(pt);

        pressHead.position(getVisualPosition())
            .translatePosition(0, -renderedHeadOffset, 0)
            .setChanged();
    }

    private float getRenderedHeadOffset(float pt) {
        PressingBehaviour pressingBehaviour = blockEntity.getPressingBehaviour();
        return pressingBehaviour.getRenderedHeadOffset(pt)
            * pressingBehaviour.mode.headOffset;
    }

    @Override
    public void updateLight(float partialTick) {
        super.updateLight(partialTick);
        relight(pressHead);
    }

    @Override
    protected void _delete() {
        super._delete();
        pressHead.delete();
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        super.collectCrumblingInstances(consumer);
        consumer.accept(pressHead);
    }
}
