package io.github.ratherzenith.createoverprocessed.content;

import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;
import io.github.ratherzenith.createoverprocessed.content.logic_hub.LogicHubBlock;
import io.github.ratherzenith.createoverprocessed.content.logic_hub.LogicHubBlockEntity;
import io.github.ratherzenith.createoverprocessed.content.logic_hub.LogicHubItem;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

public class LogicHubContent {

    private static final CreateRegistrate REGISTRATE = CreateOverprocessed.REGISTRATE;

    public static final BlockEntry<LogicHubBlock> LOGIC_HUB = REGISTRATE
        .block("logic_hub", LogicHubBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p.mapColor(MapColor.METAL)
            .sound(SoundType.METAL)
            .requiresCorrectToolForDrops())
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .addLayer(() -> RenderType::cutoutMipped)
        .item(LogicHubItem::new)
        .build()
        .lang("Logic Hub")
        .register();

    public static final BlockEntityEntry<LogicHubBlockEntity> LOGIC_HUB_BE = REGISTRATE
        .blockEntity("logic_hub", LogicHubBlockEntity::new)
        .validBlocks(LOGIC_HUB)
        .register();

    public static void init() {
        // Registration happens through the static fields above.
    }
}
