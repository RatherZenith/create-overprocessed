package io.github.ratherzenith.createoverprocessed.content;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** The mod's own creative tab; every block and item of the mod is listed here. */
public class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CreateOverprocessed.MOD_ID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.createoverprocessed.main"))
            .icon(() -> new ItemStack(BathinContent.BATHIN.get()))
            .displayItems((parameters, output) -> {
                output.accept(BathinContent.BATHIN.get());
                output.accept(DownpotContent.DOWNPOT.get());
                output.accept(TickerManualContent.TICKER_MANUAL.get());
                output.accept(SteamPressContent.STEAM_PRESS.get());
                output.accept(MagmaReactorContent.MAGMA_REACTOR.get());
                output.accept(LogicHubContent.LOGIC_HUB.get());
            })
            .build());

    public static void init(IEventBus modEventBus) {
        TABS.register(modEventBus);
    }
}
