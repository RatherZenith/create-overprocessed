package io.github.ratherzenith.createoverprocessed.content;

import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;
import io.github.ratherzenith.createoverprocessed.content.downpot.DownpotArmPointType;
import io.github.ratherzenith.createoverprocessed.content.downpot.DownpotBlock;
import io.github.ratherzenith.createoverprocessed.content.downpot.DownpotBlockEntity;
import io.github.ratherzenith.createoverprocessed.content.downpot.DownpotRenderer;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Registry;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * Registration for the "downpot" block.
 *
 * <ul>
 *   <li>a depot variant: no facing, full 13px plate shape like a depot.</li>
 *   <li>one input-only slot (merging, rendered on top) and twenty output-only slots.</li>
 *   <li>mechanical arms can deposit into the input and take from the outputs.</li>
 * </ul>
 */
public class DownpotContent {

    private static final CreateRegistrate REGISTRATE = CreateOverprocessed.REGISTRATE;

    public static final BlockEntry<DownpotBlock> DOWNPOT = REGISTRATE
        .block("downpot", DownpotBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p.mapColor(MapColor.METAL)
            .strength(2.0f, 6.0f)
            .sound(SoundType.METAL)
            .requiresCorrectToolForDrops())
        // Model contains cut-out transparent pixels.
        .addLayer(() -> RenderType::cutoutMipped)
        .simpleItem()
        .register();

    public static final BlockEntityEntry<DownpotBlockEntity> DOWNPOT_BE = REGISTRATE
        .blockEntity("downpot", DownpotBlockEntity::new)
        .validBlocks(DOWNPOT)
        .renderer(() -> DownpotRenderer::new)
        .register();

    public static void init() {
        Registry.register(CreateBuiltInRegistries.ARM_INTERACTION_POINT_TYPE,
            CreateOverprocessed.asResource("downpot"), new DownpotArmPointType());
    }
}
