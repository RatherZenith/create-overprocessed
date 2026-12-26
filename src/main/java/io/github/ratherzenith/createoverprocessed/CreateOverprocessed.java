package io.github.ratherzenith.createoverprocessed;

import com.mojang.logging.LogUtils;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.simibubi.create.foundation.item.ItemDescription;

import io.github.ratherzenith.createoverprocessed.content.BathinContent;
import io.github.ratherzenith.createoverprocessed.content.DownpotContent;
import io.github.ratherzenith.createoverprocessed.content.HydraulicPressContent;
import io.github.ratherzenith.createoverprocessed.content.LogicHubContent;
import io.github.ratherzenith.createoverprocessed.content.MagmaReactorContent;
import io.github.ratherzenith.createoverprocessed.content.ModCreativeTabs;
import io.github.ratherzenith.createoverprocessed.content.SteamPressContent;
import io.github.ratherzenith.createoverprocessed.content.TickerManualContent;

import net.createmod.catnip.lang.FontHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Create: Overprocessed - an addon for the Create mod.
 *
 * <p>Registration goes through {@link #REGISTRATE}, a {@link CreateRegistrate} instance using this
 * mod's own id. This is the pattern Create itself uses and the one the official docs recommend for
 * addons.
 */
@Mod(CreateOverprocessed.MOD_ID)
public class CreateOverprocessed {

    public static final String MOD_ID = "createoverprocessed";
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final CreateRegistrate REGISTRATE = CreateRegistrate.create(MOD_ID)
        .defaultCreativeTab((ResourceKey<CreativeModeTab>) null)
        .setTooltipModifierFactory(item ->
            new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE));

    public CreateOverprocessed() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        REGISTRATE.registerEventListeners(modEventBus);
        ModCreativeTabs.init(modEventBus);

        BathinContent.init();
        HydraulicPressContent.init();
        DownpotContent.init();
        TickerManualContent.init();
        SteamPressContent.init();
        MagmaReactorContent.init(modEventBus);
        LogicHubContent.init();

        LOGGER.info("{} loaded", MOD_ID);
    }

    /** Helper for building namespaced resource locations. */
    public static ResourceLocation asResource(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
