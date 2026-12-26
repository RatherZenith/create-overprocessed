package io.github.ratherzenith.createoverprocessed.content;

import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;
import io.github.ratherzenith.createoverprocessed.content.bathin.BathinArmPointType;
import io.github.ratherzenith.createoverprocessed.content.bathin.BathinBlock;
import io.github.ratherzenith.createoverprocessed.content.bathin.BathinBlockEntity;
import io.github.ratherzenith.createoverprocessed.content.bathin.BathinRenderer;
import io.github.ratherzenith.createoverprocessed.content.bathin.BathinVisual;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * Registration for the "bathin" example working block.
 *
 * <ul>
 *   <li>horizontal through-shaft, perpendicular to the canal facing (X while facing N/S,
 *       Z while facing E/W); stress impact {@code 8.0} (i.e. RPM x 8).</li>
 *   <li>full 1x1x1 collision, but <b>not</b> a redstone conductor.</li>
 *   <li>a Flywheel visual (mixer animation) plus a vanilla fallback renderer (mixer + fluid).</li>
 *   <li>an open container: belt ends, chutes, funnels and basin spouts can hand items (and fluids,
 *       through the tank) straight over, and mechanical arms can deposit into and take from it.</li>
 * </ul>
 */
public class BathinContent {

    private static final CreateRegistrate REGISTRATE = CreateOverprocessed.REGISTRATE;

    /** The rotating mixer, from {@code assets/createoverprocessed/models/block/bathin/bathin_mixer.json}. */
    public static final PartialModel BATHIN_MIXER =
        PartialModel.of(new ResourceLocation(CreateOverprocessed.MOD_ID, "block/bathin/bathin_mixer"));

    public static final BlockEntry<BathinBlock> BATHIN = REGISTRATE
        .block("bathin", BathinBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p.mapColor(MapColor.METAL)
            .strength(2.0f, 6.0f)
            .sound(SoundType.METAL)
            .requiresCorrectToolForDrops()
            .noOcclusion()
            .isRedstoneConductor(($1, $2, $3) -> false))
        // Stress impact 8.0 = RPM x 8. CStress.setImpact is Create-only; addons must go through
        // the public API registry instead.
        .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 8.0))
        // Same render layer as Create's basin: without it the block renders with RenderType.solid()
        // which ignores texture alpha, hiding the cavity modelled with transparent faces.
        .addLayer(() -> RenderType::cutoutMipped)
        .simpleItem()
        .register();

    public static final BlockEntityEntry<BathinBlockEntity> BATHIN_BE = REGISTRATE
        .blockEntity("bathin", BathinBlockEntity::new)
        .visual(() -> BathinVisual::new)
        .validBlocks(BATHIN)
        .renderer(() -> BathinRenderer::new)
        .register();

    /**
     * Registers the mechanical arm interaction point. Same timing as Create itself (mod
     * construction), because the arm point type registry freezes after all mods are constructed.
     */
    public static void init() {
        Registry.register(CreateBuiltInRegistries.ARM_INTERACTION_POINT_TYPE,
            CreateOverprocessed.asResource("bathin"), new BathinArmPointType());
    }
}
