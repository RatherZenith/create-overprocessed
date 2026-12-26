package io.github.ratherzenith.createoverprocessed.content.magma_reactor;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * The flame/soul-flame particle used by the magma reactor's heating effect.
 *
 * <p>It deliberately does not move, glow or use translucency: the particles are a 40 tick
 * decoration that stays exactly where it was spawned, matching the old reactor look.</p>
 */
public class MagmaReactorHeatParticle extends TextureSheetParticle {

    private final SpriteSet sprites;

    private MagmaReactorHeatParticle(ClientLevel level, double x, double y, double z,
                                     SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;

        this.lifetime = 40;
        this.friction = 1.0f;
        this.gravity = 0.0f;
        this.hasPhysics = false;
        this.xd = 0;
        this.yd = 0;
        this.zd = 0;

        // Same size range as the previous reactor particles.
        this.quadSize = 0.11f + this.random.nextFloat() * 0.07f;

        // No tint: the vanilla flame / soul flame texture keeps its original colour.
        this.setSpriteFromAge(sprites);
    }

    public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
        return (type, level, x, y, z, vx, vy, vz) ->
            new MagmaReactorHeatParticle(level, x, y, z, sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(this.sprites);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float progress = Math.min(1f, ((float) this.age + partialTick) / this.lifetime);
        return this.quadSize * (1f - progress * progress * 0.5f);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }
}
