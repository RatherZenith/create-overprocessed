package io.github.ratherzenith.createoverprocessed.content.magma_reactor;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.annotation.Nonnull;

import com.simibubi.create.content.equipment.armor.NetheriteDivingHandler;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import com.simibubi.create.foundation.utility.CreateLang;

import io.github.ratherzenith.createoverprocessed.content.MagmaReactorContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/**
 * The magma reactor's controller block entity.
 *
 * <p>The controller owns the 128 bucket lava tank, the heat value and the 3x3 structure. The eight
 * structural cells expose a fill-only fluid capability that forwards to this tank.</p>
 */
public class MagmaReactorBlockEntity extends KineticBlockEntity {

    public static final int CAPACITY = 128_000;
    public static final int MIN_LAVA = 64_000;
    public static final float MIN_RPM = 128f;
    public static final float SUPERHEAT_THRESHOLD = 2560f;
    public static final float HEAT_THRESHOLD = 500f;
    public static final float EXPLOSION_HEAT_THRESHOLD = 1200f;

    public final LavaTank tank;
    private LazyOptional<IFluidHandler> fluidCapability;

    public float heat;
    private float lavaUseAccumulator;
    private float lastSpeed;
    private boolean speedArmed;
    private boolean exploding;
    private boolean removingStructure;

    public MagmaReactorBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type,
                                   BlockPos pos, BlockState state) {
        super(type, pos, state);
        tank = new LavaTank(CAPACITY, this::onTankChanged);
        fluidCapability = LazyOptional.of(() -> new FillOnlyFluidHandler(() -> tank));
    }

    public boolean isController() {
        return true;
    }

    public LavaTank getTank() {
        return tank;
    }

    public float getMaxHeat() {
        return Math.abs(getSpeed()) * 10f;
    }

    /** Test hook used by Create's Creative Blaze Cake. */
    public void toggleDebugHeat() {
        heat = heat != 0f ? 0f : SUPERHEAT_THRESHOLD;
        boolean canOperate = !isColdBiome() && tank.getFluidAmount() >= MIN_LAVA
            && Math.abs(getSpeed()) >= MIN_RPM;
        updateHeatState(canOperate);
        setChanged();
        sendData();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null)
            return;

        if (level.isClientSide) {
            // Client-side block entities tick every game tick, unlike Block#animateTick which is
            // only sampled for random nearby blocks. Emitting here guarantees the 7 game tick
            // cadence requested for the reactor's decorative particles.
            if (level.getGameTime() % 7 == 0)
                spawnHeatParticles();
            return;
        }

        if (exploding)
            return;

        float speed = getSpeed();
        float absSpeed = Math.abs(speed);

        // The first time the reactor reaches its minimum speed, treat that as start-up. After that,
        // any change of the input speed is fatal.
        if (!speedArmed) {
            if (absSpeed >= MIN_RPM) {
                speedArmed = true;
                lastSpeed = speed;
            }
        } else if (Math.abs(speed - lastSpeed) > 1.0e-4f) {
            if (heat > EXPLOSION_HEAT_THRESHOLD) {
                beginExplosion();
                return;
            }
            // A speed change below the threshold is not fatal, but it becomes the new baseline.
            lastSpeed = speed;
        } else {
            lastSpeed = speed;
        }

        boolean cold = isColdBiome();
        boolean enoughLava = tank.getFluidAmount() >= MIN_LAVA;
        boolean forcedCooling = cold || !enoughLava;
        boolean canOperate = !forcedCooling && absSpeed >= MIN_RPM;

        if (canOperate) {
            float maxHeat = absSpeed * 10f;
            if (heat < maxHeat)
                heat = Math.min(maxHeat, heat + 1f);
            consumeLava(absSpeed);
        } else {
            float cooling = 0f;
            if (forcedCooling)
                cooling += 5f;
            if (absSpeed < MIN_RPM)
                cooling += (MIN_RPM - absSpeed) / 50f;
            if (cooling > 0f)
                heat = Math.max(0f, heat - cooling);
        }

        if (!canOperate)
            lavaUseAccumulator = 0;

        updateHeatState(canOperate);

        if (level.getGameTime() % 20 == 0) {
            setChanged();
            sendData();
        }
    }

    private void spawnHeatParticles() {
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof MagmaReactorBlock)
            || !state.hasProperty(MagmaReactorBlock.HEAT_LEVEL))
            return;

        HeatLevel heat = state.getValue(MagmaReactorBlock.HEAT_LEVEL);
        if (heat != HeatLevel.KINDLED && heat != HeatLevel.SEETHING)
            return;

        double centreX = worldPosition.getX() + .5;
        double centreZ = worldPosition.getZ() + .5;
        double y = worldPosition.getY() + 13 / 16d;

        if (heat == HeatLevel.SEETHING) {
            emitHeatParticles(MagmaReactorParticles.SUPERHEAT.get(), 8, centreX, centreZ, y);
            emitHeatParticles(MagmaReactorParticles.HEAT.get(), 4, centreX, centreZ, y);
        } else {
            emitHeatParticles(MagmaReactorParticles.HEAT.get(), 10, centreX, centreZ, y);
        }
    }

    private void emitHeatParticles(SimpleParticleType type, int count,
                                   double centreX, double centreZ, double y) {
        for (int i = 0; i < count; i++) {
            double x = centreX + (level.random.nextDouble() - .5) * 2.75;
            double z = centreZ + (level.random.nextDouble() - .5) * 2.75;
            level.addParticle(type, x, y, z, 0, 0, 0);
        }
    }

    private boolean isColdBiome() {
        if (level == null)
            return false;
        Biome biome = level.getBiome(worldPosition)
            .value();
        return biome.coldEnoughToSnow(worldPosition);
    }

    private void consumeLava(float rpm) {
        lavaUseAccumulator += rpm * 6f; // (rpm * 120 mB/s) / 20 ticks
        int requested = (int) lavaUseAccumulator;
        if (requested <= 0)
            return;

        FluidStack drained = tank.drain(requested, IFluidHandler.FluidAction.EXECUTE);
        lavaUseAccumulator -= drained.getAmount();
        if (drained.getAmount() > 0)
            setChanged();
    }

    private void updateHeatState(boolean canOperate) {
        HeatLevel target = HeatLevel.NONE;
        if (canOperate) {
            if (heat >= SUPERHEAT_THRESHOLD)
                target = HeatLevel.SEETHING;
            else if (heat >= HEAT_THRESHOLD)
                target = HeatLevel.KINDLED;
        }
        setHeatState(target);
    }

    private void setHeatState(HeatLevel target) {
        if (level == null)
            return;

        BlockState controllerState = level.getBlockState(worldPosition);
        if (controllerState.hasProperty(MagmaReactorBlock.HEAT_LEVEL)
            && controllerState.getValue(MagmaReactorBlock.HEAT_LEVEL) != target) {
            level.setBlock(worldPosition,
                controllerState.setValue(MagmaReactorBlock.HEAT_LEVEL, target), 3);
            notifyBasinAbove(worldPosition);
        }

        for (BlockPos offset : MagmaReactorBlock.STRUCTURE_OFFSETS) {
            BlockPos pos = worldPosition.offset(offset);
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof MagmaReactorStructuralBlock))
                continue;
            if (!state.hasProperty(MagmaReactorStructuralBlock.HEAT_LEVEL)
                || state.getValue(MagmaReactorStructuralBlock.HEAT_LEVEL) == target)
                continue;
            level.setBlock(pos, state.setValue(MagmaReactorStructuralBlock.HEAT_LEVEL, target), 3);
            notifyBasinAbove(pos);
        }
    }

    private void notifyBasinAbove(BlockPos pos) {
        if (level != null && level.getBlockEntity(pos.above()) instanceof BasinBlockEntity basin)
            basin.notifyChangeOfContents();
    }

    /**
     * Creates any missing structural cells at the controller's Y level. Called after placement and
     * when the controller chunk is loaded.
     */
    public void ensureStructure() {
        if (level == null || level.isClientSide || exploding)
            return;

        HeatLevel target = level.getBlockState(worldPosition)
            .getValue(MagmaReactorBlock.HEAT_LEVEL);

        for (BlockPos offset : MagmaReactorBlock.STRUCTURE_OFFSETS) {
            BlockPos pos = worldPosition.offset(offset);
            BlockState state = level.getBlockState(pos);

            if (state.getBlock() instanceof MagmaReactorStructuralBlock) {
                if (level.getBlockEntity(pos) instanceof MagmaReactorStructuralBlockEntity structural)
                    structural.setController(worldPosition);
                continue;
            }

            if (!state.canBeReplaced()) {
                level.destroyBlock(worldPosition, false);
                return;
            }

            level.setBlockAndUpdate(pos,
                MagmaReactorContent.MAGMA_REACTOR_STRUCTURAL.getDefaultState()
                    .setValue(MagmaReactorStructuralBlock.HEAT_LEVEL, target));
            notifyBasinAbove(pos);
            if (level.getBlockEntity(pos) instanceof MagmaReactorStructuralBlockEntity structural)
                structural.setController(worldPosition);
        }
    }

    public boolean shouldExplodeOnBreak() {
        return !exploding && heat > EXPLOSION_HEAT_THRESHOLD && Math.abs(getSpeed()) > 0f;
    }

    public boolean isExploding() {
        return exploding;
    }

    public boolean isRemovingStructure() {
        return removingStructure;
    }

    /**
     * Removes the 3x3 structure without dropping anything and schedules the actual explosion for
     * the next server tick.
     */
    public void beginExplosion() {
        if (level == null || level.isClientSide || exploding)
            return;

        exploding = true;
        removingStructure = true;
        BlockPos pos = worldPosition.immutable();
        removeStructureBlocks();

        if (!(level instanceof ServerLevel serverLevel))
            return;

        serverLevel.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        serverLevel.getServer().execute(() -> detonate(serverLevel, pos));
    }

    private static void detonate(ServerLevel level, BlockPos pos) {
        double x = pos.getX() + .5;
        double y = pos.getY() + .5;
        double z = pos.getZ() + .5;

        // Use a custom explosion with lava damage as its damage source. This keeps the block
        // destruction and knockback of a normal explosion but attributes damage to lava.
        Explosion explosion = new Explosion(level, null, level.damageSources().lava(), null,
            x, y, z, 120f, false, Explosion.BlockInteraction.DESTROY);
        explosion.explode();
        explosion.finalizeExplosion(true);

        double radius = 240;
        AABB area = new AABB(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius);
        Vec3 centre = new Vec3(x, y, z);
        for (Entity entity : level.getEntities((Entity) null, area, e -> e instanceof LivingEntity)) {
            LivingEntity living = (LivingEntity) entity;
            if (!living.isAlive())
                continue;
            if (living instanceof Player player
                && (player.isCreative() || player.isSpectator()))
                continue;

            boolean fireImmune = isFireImmune(living);
            if (!fireImmune && living.getHealth() < 100f && !isBoss(living)
                // Only kill entities that the explosion actually had a path to.
                && Explosion.getSeenPercent(centre, living) > 0f) {
                living.hurt(level.damageSources().lava(), Float.MAX_VALUE);
                // A totem may have absorbed the first hit; keep the killing blow lava based.
                if (living.isAlive()) {
                    living.invulnerableTime = 0;
                    living.hurt(level.damageSources().lava(), Float.MAX_VALUE);
                }
            }

            // The blast is made of fire and lava, so survivors keep burning for a while.
            if (!fireImmune && living.isAlive()
                && living.distanceToSqr(x, y, z) <= 10 * 10)
                living.setSecondsOnFire(10);
        }

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlockAndUpdate(pos.offset(dx, 0, dz), Blocks.LAVA.defaultBlockState());
            }
        }

        // Scatter lava and fire through a 10-block radius, replacing only air.
        for (int i = 0; i < 180; i++) {
            int dx = level.random.nextInt(21) - 10;
            int dy = level.random.nextInt(21) - 10;
            int dz = level.random.nextInt(21) - 10;
            if (dx * dx + dy * dy + dz * dz > 100)
                continue;

            BlockPos target = pos.offset(dx, dy, dz);
            if (!level.isInWorldBounds(target) || !level.getBlockState(target).isAir())
                continue;

            level.setBlockAndUpdate(target, level.random.nextBoolean()
                ? Blocks.LAVA.defaultBlockState()
                : Blocks.FIRE.defaultBlockState());
        }

        spawnExplosionParticles(level, x, y, z);
    }

    private static void spawnExplosionParticles(ServerLevel level, double x, double y, double z) {
        // Several expanding layers of flame and smoke. The shells make the particles start outside
        // the centre and fly further outwards, giving the blast a much stronger sense of scale.
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 5, 2.0, 1.0, 2.0, 0);
        level.sendParticles(ParticleTypes.EXPLOSION, x, y, z, 30, 4.0, 2.0, 4.0, 0);
        sendExplosionShell(level, x, y, z, ParticleTypes.FLAME, 90, 7, 1.0, 8.0, .75);
        sendExplosionShell(level, x, y, z, ParticleTypes.LARGE_SMOKE, 70, 5, 1.5, 9.0, .40);
        sendExplosionShell(level, x, y, z, ParticleTypes.CAMPFIRE_COSY_SMOKE, 40, 2, 2.0, 10.0, .12);
        level.sendParticles(ParticleTypes.LAVA, x, y, z, 220, 6.0, 4.0, 6.0, .65);
        level.sendParticles(ParticleTypes.POOF, x, y, z, 90, 5.0, 3.0, 5.0, .30);

        scheduleShockwave(level, x, y, z);
    }

    /**
     * Spawns a fast, expanding ring of flame and smoke that reaches roughly 30 blocks. The ring is
     * built from several delayed emissions at increasing radii, which reads as a shockwave moving
     * outwards instead of a single static cloud.
     */
    private static void scheduleShockwave(ServerLevel level, double x, double y, double z) {
        int startTick = level.getServer()
            .getTickCount();

        for (int step = 0; step < 12; step++) {
            double radius = 2.0 + step * 2.5;
            int points = Math.max(28, (int) (radius * 3.0));
            int delay = step;
            level.getServer()
                .tell(new TickTask(startTick + delay, () -> {
                    spawnShockwaveRing(level, x, y + 1.0, z, ParticleTypes.FLAME, radius, points, 5, .80);
                    if (delay % 2 == 0)
                        spawnShockwaveRing(level, x, y + 1.3, z,
                            ParticleTypes.LARGE_SMOKE, radius, Math.max(20, points / 2), 3, .45);
                }));
        }

        // A slower, longer lived smoke trail behind the leading edge.
        for (int step = 0; step < 8; step++) {
            double radius = 3.0 + step * 3.0;
            int points = Math.max(18, (int) (radius * 2.0));
            int delay = step * 2;
            level.getServer()
                .tell(new TickTask(startTick + delay, () ->
                    spawnShockwaveRing(level, x, y + 1.5, z,
                        ParticleTypes.CAMPFIRE_COSY_SMOKE, radius, points, 2, .20)));
        }
    }

    private static void spawnShockwaveRing(ServerLevel level, double x, double y, double z,
                                            ParticleOptions particle, double radius, int points,
                                            int count, double speed) {
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2 * i) / points;
            double px = x + Math.cos(angle) * radius;
            double pz = z + Math.sin(angle) * radius;
            double py = y + (level.random.nextDouble() - .5) * 1.5;
            level.sendParticles(particle, px, py, pz, count, .25, .35, .25, speed);
        }
    }

    private static void sendExplosionShell(ServerLevel level, double x, double y, double z,
                                            ParticleOptions particle, int points, int count,
                                            double minRadius, double maxRadius, double speed) {
        for (int i = 0; i < points; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2;
            double vertical = (level.random.nextDouble() - .5) * .7;
            double shellRadius = minRadius + level.random.nextDouble() * (maxRadius - minRadius);
            double px = x + Math.cos(angle) * shellRadius;
            double py = y + vertical * shellRadius;
            double pz = z + Math.sin(angle) * shellRadius;
            level.sendParticles(particle, px, py, pz, count, .35, .35, .35, speed);
        }
    }

    private static boolean isFireImmune(LivingEntity entity) {
        return entity.fireImmune()
            || entity.getPersistentData()
                .getBoolean(NetheriteDivingHandler.FIRE_IMMUNE_KEY);
    }

    private static boolean isBoss(LivingEntity entity) {
        return entity instanceof EnderDragon || entity instanceof WitherBoss || entity instanceof Warden;
    }

    public void onStructureBroken() {
        if (level == null || level.isClientSide || exploding || removingStructure)
            return;

        if (shouldExplodeOnBreak()) {
            beginExplosion();
            return;
        }

        removingStructure = true;
        removeStructureBlocks();
        if (level instanceof ServerLevel serverLevel)
            MagmaReactorBlock.spawnBreakParticles(serverLevel, worldPosition);
        level.destroyBlock(worldPosition, true);
    }

    public void onControllerRemoved() {
        if (level == null || level.isClientSide || exploding || removingStructure)
            return;

        removingStructure = true;
        removeStructureBlocks();
    }

    private void removeStructureBlocks() {
        if (level == null || level.isClientSide)
            return;
        for (BlockPos offset : MagmaReactorBlock.STRUCTURE_OFFSETS) {
            BlockPos pos = worldPosition.offset(offset);
            if (level.getBlockState(pos)
                .getBlock() instanceof MagmaReactorStructuralBlock)
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide)
            level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return super.createRenderBoundingBox().inflate(2, 0, 2);
    }

    @Override
    public void write(CompoundTag compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.putFloat("Heat", heat);
        compound.put("Tank", tank.writeToNBT(new CompoundTag()));
    }

    @Override
    protected void read(CompoundTag compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        heat = compound.getFloat("Heat");
        tank.readFromNBT(compound.getCompound("Tank"));
    }

    private void onTankChanged(FluidStack fluidStack) {
        if (level != null)
            setChanged();
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER)
            return fluidCapability.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        fluidCapability.invalidate();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean added = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        CreateLang.builder()
            .add(Component.translatable("createoverprocessed.gui.magma_reactor.heat",
                String.format("%.1f", heat), String.format("%.1f", getMaxHeat())))
            .forGoggles(tooltip);
        return containedFluidTooltip(tooltip, isPlayerSneaking, fluidCapability) || added;
    }

    /** The internal tank; it accepts lava and is drained internally to feed the reactor. */
    public static class LavaTank extends SmartFluidTank {

        public LavaTank(int capacity, Consumer<FluidStack> updateCallback) {
            super(capacity, updateCallback);
        }

        @Override
        public boolean isFluidValid(FluidStack stack) {
            return !stack.isEmpty() && stack.getFluid()
                .is(FluidTags.LAVA);
        }
    }

    /**
     * External capability wrapper: lava can be inserted, but the tank cannot be drained through a
     * pipe. Internal lava consumption uses {@link LavaTank} directly.
     */
    public static class FillOnlyFluidHandler implements IFluidHandler {

        private final Supplier<LavaTank> tank;

        public FillOnlyFluidHandler(Supplier<LavaTank> tank) {
            this.tank = tank;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Nonnull
        @Override
        public FluidStack getFluidInTank(int tankIndex) {
            LavaTank current = tank.get();
            return current == null ? FluidStack.EMPTY : current.getFluid();
        }

        @Override
        public int getTankCapacity(int tankIndex) {
            LavaTank current = tank.get();
            return current == null ? 0 : current.getCapacity();
        }

        @Override
        public boolean isFluidValid(int tankIndex, @Nonnull FluidStack stack) {
            return !stack.isEmpty() && stack.getFluid()
                .is(FluidTags.LAVA);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            LavaTank current = tank.get();
            return current == null ? 0 : current.fill(resource, action);
        }

        @Nonnull
        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Nonnull
        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }
}
