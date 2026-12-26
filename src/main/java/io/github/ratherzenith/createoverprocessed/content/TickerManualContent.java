package io.github.ratherzenith.createoverprocessed.content;

import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.ItemEntry;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;
import io.github.ratherzenith.createoverprocessed.content.tickermanual.TickerManualCuriosCompat;
import io.github.ratherzenith.createoverprocessed.content.tickermanual.TickerManualItem;

import net.minecraft.world.item.Item;

import net.minecraftforge.fml.ModList;

/**
 * Registration for the "ticker_manual" item.
 *
 * <p>Stack size 1. While held or worn in a curio slot the player counts as a stock keeper; this is
 * checked in {@link TickerManualItem#isActive}. Curios is an optional dependency: when it is
 * installed the item is created as a subclass implementing {@code ICurioItem}, which is how Curios
 * discovers wearables.
 */
public class TickerManualContent {

    private static final CreateRegistrate REGISTRATE = CreateOverprocessed.REGISTRATE;

    public static final ItemEntry<TickerManualItem> TICKER_MANUAL = REGISTRATE
        .item("ticker_manual", TickerManualContent::createItem)
        .properties(p -> p.stacksTo(1))
        .register();

    public static void init() {
    }

    private static TickerManualItem createItem(Item.Properties properties) {
        // TickerManualCuriosCompat is only loaded when Curios is installed, so its Curios imports do
        // not cause a NoClassDefFoundError otherwise.
        return ModList.get()
            .isLoaded("curios") ? TickerManualCuriosCompat.createItem(properties)
                : new TickerManualItem(properties);
    }
}
