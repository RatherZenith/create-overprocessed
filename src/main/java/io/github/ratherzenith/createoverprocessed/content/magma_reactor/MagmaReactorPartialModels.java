package io.github.ratherzenith.createoverprocessed.content.magma_reactor;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;

/**
 * Partial models have to be created before Flywheel's model registration event. Keeping them in a
 * class that is loaded by the common registration code also makes that timing explicit.
 */
public final class MagmaReactorPartialModels {

    public static final PartialModel MAGMA_REACTOR =
        PartialModel.of(CreateOverprocessed.asResource("block/magma_reactor/block"));

    private MagmaReactorPartialModels() {
    }

    public static void init() {
        // Force class initialisation.
    }
}
