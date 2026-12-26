package io.github.ratherzenith.createoverprocessed.content.magma_reactor;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client-only registration for the reactor's long lived particles.
 */
@Mod.EventBusSubscriber(modid = CreateOverprocessed.MOD_ID,
    bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MagmaReactorClientEvents {

    private MagmaReactorClientEvents() {
    }

    @SubscribeEvent
    public static void registerParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(MagmaReactorParticles.HEAT.get(),
            MagmaReactorHeatParticle::provider);
        event.registerSpriteSet(MagmaReactorParticles.SUPERHEAT.get(),
            MagmaReactorHeatParticle::provider);
    }
}
