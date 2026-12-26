package io.github.ratherzenith.createoverprocessed.content;

import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;
import io.github.ratherzenith.createoverprocessed.content.magma_reactor.MagmaReactorBlock;
import io.github.ratherzenith.createoverprocessed.content.magma_reactor.MagmaReactorBlockEntity;
import io.github.ratherzenith.createoverprocessed.content.magma_reactor.MagmaReactorBlockItem;
import io.github.ratherzenith.createoverprocessed.content.magma_reactor.MagmaReactorPartialModels;
import io.github.ratherzenith.createoverprocessed.content.magma_reactor.MagmaReactorParticles;
import io.github.ratherzenith.createoverprocessed.content.magma_reactor.MagmaReactorRenderer;
import io.github.ratherzenith.createoverprocessed.content.magma_reactor.MagmaReactorStructuralBlock;
import io.github.ratherzenith.createoverprocessed.content.magma_reactor.MagmaReactorStructuralBlockEntity;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.client.model.generators.ConfiguredModel;
import net.minecraftforge.eventbus.api.IEventBus;

public class MagmaReactorContent {

    private static final CreateRegistrate REGISTRATE = CreateOverprocessed.REGISTRATE;

    public static final BlockEntry<MagmaReactorBlock> MAGMA_REACTOR = REGISTRATE
        .block("magma_reactor", MagmaReactorBlock::new)
        .initialProperties(() -> Blocks.NETHERITE_BLOCK)
        .properties(p -> p.mapColor(MapColor.COLOR_BLACK)
            .sound(SoundType.NETHERITE_BLOCK)
            .explosionResistance(1200f)
            .noOcclusion()
            .requiresCorrectToolForDrops())
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .tag(BlockTags.NEEDS_DIAMOND_TOOL)
        .addLayer(() -> RenderType::cutoutMipped)
        .blockstate((c, p) -> p.getVariantBuilder(c.get())
            .forAllStates(state -> ConfiguredModel.builder()
                .modelFile(p.models()
                    .getExistingFile(CreateOverprocessed.asResource("block/magma_reactor/block")))
                .build()))
        .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 128.0))
        .onRegister(block -> BoilerHeater.REGISTRY.register(block,
            (level, pos, state) -> MagmaReactorBlock.boilerHeat(state)))
        .item(MagmaReactorBlockItem::new)
        .build()
        .register();

    public static final BlockEntry<MagmaReactorStructuralBlock> MAGMA_REACTOR_STRUCTURAL = REGISTRATE
        .block("magma_reactor_structural", MagmaReactorStructuralBlock::new)
        .initialProperties(() -> Blocks.NETHERITE_BLOCK)
        .properties(p -> p.mapColor(MapColor.COLOR_BLACK)
            .sound(SoundType.NETHERITE_BLOCK)
            .explosionResistance(1200f)
            .noOcclusion()
            .requiresCorrectToolForDrops())
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .tag(BlockTags.NEEDS_DIAMOND_TOOL)
        .blockstate((c, p) -> p.getVariantBuilder(c.get())
            .forAllStates(state -> ConfiguredModel.builder()
                .modelFile(p.models()
                    .getExistingFile(CreateOverprocessed.asResource("block/magma_reactor_structural")))
                .build()))
        .onRegister(block -> BoilerHeater.REGISTRY.register(block,
            (level, pos, state) -> MagmaReactorBlock.boilerHeat(state)))
        .lang("Magma Reactor")
        .register();

    public static final BlockEntityEntry<MagmaReactorBlockEntity> MAGMA_REACTOR_BE = REGISTRATE
        .blockEntity("magma_reactor", MagmaReactorBlockEntity::new)
        .validBlocks(MAGMA_REACTOR)
        .renderer(() -> MagmaReactorRenderer::new)
        .register();

    public static final BlockEntityEntry<MagmaReactorStructuralBlockEntity> MAGMA_REACTOR_STRUCTURAL_BE =
        REGISTRATE
            .blockEntity("magma_reactor_structural", MagmaReactorStructuralBlockEntity::new)
            .validBlocks(MAGMA_REACTOR_STRUCTURAL)
            .register();

    public static void init(IEventBus modEventBus) {
        MagmaReactorParticles.init(modEventBus);
        MagmaReactorPartialModels.init();
    }
}
