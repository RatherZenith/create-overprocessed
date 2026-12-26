package io.github.ratherzenith.createoverprocessed.content;

import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;
import io.github.ratherzenith.createoverprocessed.content.hydraulicpress.HydraulicPressBlock;
import io.github.ratherzenith.createoverprocessed.content.hydraulicpress.HydraulicPressBlockEntity;
import io.github.ratherzenith.createoverprocessed.content.hydraulicpress.HydraulicPressItem;
import io.github.ratherzenith.createoverprocessed.content.hydraulicpress.HydraulicPressRenderer;
import io.github.ratherzenith.createoverprocessed.content.hydraulicpress.HydraulicPressVisual;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * Registration for the "hydraulic_press" working block.
 *
 * <ul>
 *   <li>horizontal through-shaft, perpendicular to the facing (X while facing N/S, Z while facing
 *       E/W); stress impact {@code 32.0} (i.e. RPM x 32).</li>
 *   <li>full 1x1x1 collision, but <b>not</b> a redstone conductor.</li>
 *   <li>a Flywheel visual (head animation) plus a vanilla fallback renderer (shaft + head).</li>
 * </ul>
 */
public class HydraulicPressContent {

    private static final CreateRegistrate REGISTRATE = CreateOverprocessed.REGISTRATE;

    /** The moving head assembly, from {@code assets/createoverprocessed/models/block/hydraulic_press/head.json}. */
    public static final PartialModel HYDRAULIC_PRESS_HEAD =
        PartialModel.of(CreateOverprocessed.asResource("block/hydraulic_press/head"));

    public static final BlockEntry<HydraulicPressBlock> HYDRAULIC_PRESS = REGISTRATE
        .block("hydraulic_press", HydraulicPressBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p.mapColor(MapColor.METAL)
            .strength(2.0f, 6.0f)
            .sound(SoundType.METAL)
            .requiresCorrectToolForDrops()
            .noOcclusion()
            .isRedstoneConductor(($1, $2, $3) -> false))
        // Stress impact 32.0 = RPM x 32 (4x the mechanical press).
        .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 32.0))
        // Same render layer as Create's basin/press: keeps texture alpha working in-world.
        .addLayer(() -> RenderType::cutoutMipped)
        .item(HydraulicPressItem::new)
        .build()
        .register();

    public static final BlockEntityEntry<HydraulicPressBlockEntity> HYDRAULIC_PRESS_BE = REGISTRATE
        .blockEntity("hydraulic_press", HydraulicPressBlockEntity::new)
        .visual(() -> HydraulicPressVisual::new)
        .validBlocks(HYDRAULIC_PRESS)
        .renderer(() -> HydraulicPressRenderer::new)
        .register();

    public static void init() {
    }
}
