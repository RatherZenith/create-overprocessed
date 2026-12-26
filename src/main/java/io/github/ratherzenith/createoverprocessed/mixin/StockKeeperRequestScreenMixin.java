package io.github.ratherzenith.createoverprocessed.mixin;

import com.simibubi.create.content.logistics.stockTicker.StockKeeperRequestScreen;

import io.github.ratherzenith.createoverprocessed.content.tickermanual.TickerManualItem;

import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Create's stock request screen closes itself every tick while no stock keeper (a seated mob or a
 * blaze burner) is next to the ticker. That is the intended behaviour of the shop UI, but the
 * ticker manual is supposed to grant keeper access, so the close call is skipped while the manual
 * is held or worn.
 */
@Mixin(StockKeeperRequestScreen.class)
public class StockKeeperRequestScreenMixin {

    @Redirect(
        method = "containerTick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;closeContainer()V"))
    private void createoverprocessed$keepRequestScreenOpen(Player player) {
        if (!TickerManualItem.isActive(player))
            player.closeContainer();
    }
}
