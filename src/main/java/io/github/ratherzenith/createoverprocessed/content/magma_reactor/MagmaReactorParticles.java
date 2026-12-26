package io.github.ratherzenith.createoverprocessed.content.magma_reactor;

import io.github.ratherzenith.createoverprocessed.CreateOverprocessed;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Particle types used by the magma reactor's heating effect.
 *
 * <p>The vanilla flame particles live for less than a second. The reactor needs a longer lived
 * decoration, so it registers two sprite based particle types whose providers are set up on the
 * client in {@link MagmaReactorClientEvents}.</p>
 */
public final class MagmaReactorParticles {

    private static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
        DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, CreateOverprocessed.MOD_ID);

    public static final RegistryObject<SimpleParticleType> HEAT =
        PARTICLE_TYPES.register("magma_reactor_heat", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> SUPERHEAT =
        PARTICLE_TYPES.register("magma_reactor_superheat", () -> new SimpleParticleType(false));

    private MagmaReactorParticles() {
    }

    public static void init(IEventBus modEventBus) {
        PARTICLE_TYPES.register(modEventBus);
    }
}
