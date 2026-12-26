package io.github.ratherzenith.createoverprocessed.content.tickermanual;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.player.Player;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Adds the stock keeper hat layer to the player renderers. */
@Mod.EventBusSubscriber(modid = CreateOverprocessed.MOD_ID, value = Dist.CLIENT,
    bus = Mod.EventBusSubscriber.Bus.MOD)
public class TickerManualClientEvents {

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins())
            addHatLayer(event.getPlayerSkin(skin));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void addHatLayer(EntityRenderer<? extends Player> renderer) {
        if (!(renderer instanceof LivingEntityRenderer livingRenderer))
            return;
        if (!(livingRenderer.getModel() instanceof PlayerModel))
            return;
        livingRenderer.addLayer((RenderLayer) new TickerManualHatLayer((RenderLayerParent) renderer));
    }
}
