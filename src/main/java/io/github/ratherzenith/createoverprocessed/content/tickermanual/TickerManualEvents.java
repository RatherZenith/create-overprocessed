package io.github.ratherzenith.createoverprocessed.content.tickermanual;

import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBlockItem;
import com.simibubi.create.content.logistics.stockTicker.StockTickerBlock;
import com.simibubi.create.content.logistics.stockTicker.StockTickerBlockEntity;
import com.simibubi.create.content.logistics.stockTicker.StockTickerInteractionHandler;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;

/**
 * Lets a player with an active ticker manual use stock tickers without a seated keeper.
 *
 * <ul>
 *   <li>Right-click the ticker: opens the regular stock request screen, exactly as if the player
 *       had right-clicked the seated keeper.</li>
 *   <li>Sneak + right-click the ticker: opens the category management screen, exactly as if the
 *       player had right-clicked a ticker with a keeper present.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = CreateOverprocessed.MOD_ID)
public class TickerManualEvents {

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        BlockState state = level.getBlockState(event.getPos());
        if (!(state.getBlock() instanceof StockTickerBlock))
            return;
        if (player.isSpectator())
            return;
        // Logistics-linked items keep their own ticker interaction.
        if (player.getItemInHand(event.getHand())
            .getItem() instanceof LogisticallyLinkedBlockItem)
            return;
        if (!TickerManualItem.isActive(player))
            return;

        // Never let the ticker complain about a missing keeper.
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (level.isClientSide)
            return;

        if (!(level.getBlockEntity(event.getPos()) instanceof StockTickerBlockEntity ticker))
            return;
        if (!ticker.behaviour.mayInteractMessage(player))
            return;

        if (player.isShiftKeyDown())
            NetworkHooks.openScreen((ServerPlayer) player, ticker.new CategoryMenuProvider(), event.getPos());
        else
            StockTickerInteractionHandler.interactWithLogisticsManagerAt(player, level, event.getPos());
    }
}
