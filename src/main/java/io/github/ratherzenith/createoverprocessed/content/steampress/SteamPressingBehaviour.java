package io.github.ratherzenith.createoverprocessed.content.steampress;

import com.simibubi.create.content.kinetics.press.PressingBehaviour;
import com.simibubi.create.foundation.particle.AirParticleData;

import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Pressing behaviour that vents steam when the ram reaches the item.
 *
 * <p>The trigger point is {@code CYCLE / 2}, i.e. exactly the moment {@link PressingBehaviour} plays
 * the mechanical press activation sound. Alongside that sound the press plays the vanilla fire
 * extinguish sound and emits a short steam jet from the vent on its facing side.
 */
public class SteamPressingBehaviour extends PressingBehaviour {

    private final SteamPressBlockEntity press;
    private boolean vented;

    public SteamPressingBehaviour(SteamPressBlockEntity press) {
        super(press);
        this.press = press;
    }

    @Override
    public void start(Mode mode) {
        vented = false;
        super.start(mode);
    }

    @Override
    public void tick() {
        super.tick();
        if (!running) {
            vented = false;
            return;
        }
        if (vented || runningTicks < CYCLE / 2 || specifics.getKineticSpeed() == 0)
            return;
        vented = true;
        vent();
    }

    private void vent() {
        Level level = getWorld();
        if (level == null)
            return;

        if (!level.isClientSide) {
            level.playSound(null, getPos(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 0.9f);
            return;
        }

        // The vent grille is on the model's north face, which the block's FACING points along.
        Direction facing = press.getBlockState()
            .getValue(SteamPressBlock.FACING);
        Vec3 normal = new Vec3(facing.getStepX(), 0, facing.getStepZ());
        Vec3 tangent = new Vec3(-normal.z, 0, normal.x);
        Vec3 ventCenter = Vec3.atCenterOf(getPos())
            .add(normal.scale(0.625))      // just at the front of the vent plate
            .add(0, -0.02, 0);
        RandomSource random = level.random;

        // Same particle as Create's backtank air release (AirParticleData, drag 1 / speed 0.05),
        // but aimed only along the facing direction for a short burst.
        for (int i = 0; i < 18; i++) {
            Vec3 origin = ventCenter
                .add(tangent.scale((random.nextDouble() - 0.5) * 0.55))
                .add(0, (random.nextDouble() - 0.5) * 0.5, 0)
                .add(normal.scale(random.nextDouble() * 0.06));
            double distance = 0.45 + random.nextDouble() * 0.55;
            Vec3 target = origin
                .add(normal.scale(distance))
                .add(tangent.scale((random.nextDouble() - 0.5) * 0.35))
                .add(0, (random.nextDouble() - 0.5) * 0.25, 0);
            Vec3 delta = target.subtract(origin);
            level.addParticle(new AirParticleData(1f, .05f), origin.x, origin.y, origin.z,
                delta.x, delta.y, delta.z);
        }
    }
}
