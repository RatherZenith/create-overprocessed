package io.github.ratherzenith.createoverprocessed.content.tickermanual;

import io.github.ratherzenith.createoverprocessed.content.TickerManualContent;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import net.minecraftforge.fml.ModList;

/**
 * TICKER MANUAL - while held or worn in a curio slot, the player counts as a stock keeper.
 *
 * <p>It is only active in the main hand, the off hand, or any Curios slot. Sitting in the hotbar,
 * the inventory or an armor slot does nothing.
 */
public class TickerManualItem extends Item {

    public TickerManualItem(Properties properties) {
        super(properties);
    }

    public static boolean isActive(Player player) {
        Item manual = TickerManualContent.TICKER_MANUAL.get();
        if (player.getMainHandItem()
            .is(manual) || player.getOffhandItem()
                .is(manual))
            return true;
        if (!ModList.get()
            .isLoaded("curios"))
            return false;
        return TickerManualCuriosCompat.isEquipped(player);
    }
}
