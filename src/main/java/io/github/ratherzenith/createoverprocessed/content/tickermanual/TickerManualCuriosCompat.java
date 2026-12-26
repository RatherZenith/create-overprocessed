package io.github.ratherzenith.createoverprocessed.content.tickermanual;

import io.github.ratherzenith.createoverprocessed.content.TickerManualContent;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

/**
 * Curios integration. This class references Curios classes, so it must only ever be loaded when
 * Curios is installed (guarded by {@code ModList.isLoaded("curios")}).
 */
public final class TickerManualCuriosCompat {

    private TickerManualCuriosCompat() {
    }

    /**
     * Creates the Curios-aware item variant. Its class implements {@code ICurioItem}, which is what
     * makes Curios attach the curio capability to the item; no registry call is involved.
     */
    public static TickerManualItem createItem(Item.Properties properties) {
        return new CurioTickerManualItem(properties);
    }

    /** True when the manual currently sits in any curio slot (including cosmetic slots). */
    public static boolean isEquipped(Player player) {
        ICuriosItemHandler handler = CuriosApi.getCuriosInventory(player)
            .orElse(null);
        return handler != null && !handler.findCurios(TickerManualContent.TICKER_MANUAL.get())
            .isEmpty();
    }
}
