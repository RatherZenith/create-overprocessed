package io.github.ratherzenith.createoverprocessed.content;

import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;
import io.github.ratherzenith.createoverprocessed.content.steampress.SteamPressBlock;
import io.github.ratherzenith.createoverprocessed.content.steampress.SteamPressBlockEntity;
import io.github.ratherzenith.createoverprocessed.content.steampress.SteamPressItem;
import io.github.ratherzenith.createoverprocessed.content.steampress.SteamPressRenderer;
import io.github.ratherzenith.createoverprocessed.content.steampress.SteamPressVisual;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * Registration for the "steam_press" block.
 *
 * <p>No shaft and no fluid tank: the press is driven by up to two adjacent steam engines and reads
 * their boilers. The block itself is not part of the kinetic network; it only syncs the derived
 * press speed and raw engine RPM to the client for the animation.
 */
public class SteamPressContent {

    private static final CreateRegistrate REGISTRATE = CreateOverprocessed.REGISTRATE;

    /** The moving head assembly, from {@code models/block/steam_press/head.json}. */
    public static final PartialModel STEAM_PRESS_HEAD =
        PartialModel.of(CreateOverprocessed.asResource("block/steam_press/head"));

    public static final BlockEntry<SteamPressBlock> STEAM_PRESS = REGISTRATE
        .block("steam_press", SteamPressBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p.mapColor(MapColor.METAL)
            .strength(2.0f, 6.0f)
            .sound(SoundType.METAL)
            .requiresCorrectToolForDrops())
        .addLayer(() -> RenderType::cutoutMipped)
        .item(SteamPressItem::new)
        .build()
        .register();

    public static final BlockEntityEntry<SteamPressBlockEntity> STEAM_PRESS_BE = REGISTRATE
        .blockEntity("steam_press", SteamPressBlockEntity::new)
        .visual(() -> SteamPressVisual::new)
        .validBlocks(STEAM_PRESS)
        .renderer(() -> SteamPressRenderer::new)
        .register();

    public static void init() {
    }
}
