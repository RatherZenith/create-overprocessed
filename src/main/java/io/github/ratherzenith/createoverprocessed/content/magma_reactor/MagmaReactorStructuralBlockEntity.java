package io.github.ratherzenith.createoverprocessed.content.magma_reactor;

import java.util.List;

import javax.annotation.Nonnull;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.capability.IFluidHandler;

/**
 * Block entity for one of the eight structural cells. It has no inventory or tank of its own; its
 * fluid capability resolves the controller's tank dynamically.
 */
public class MagmaReactorStructuralBlockEntity extends SmartBlockEntity {

    private BlockPos controller;
    private LazyOptional<IFluidHandler> fluidCapability;
    private int missingControllerTicks;

    public MagmaReactorStructuralBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        fluidCapability = LazyOptional.of(() -> new MagmaReactorBlockEntity.FillOnlyFluidHandler(() -> {
            MagmaReactorBlockEntity reactor = getControllerBE();
            return reactor == null ? null : reactor.getTank();
        }));
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public void setController(BlockPos controller) {
        this.controller = controller == null ? null : controller.immutable();
        setChanged();
    }

    public BlockPos getController() {
        return controller;
    }

    public MagmaReactorBlockEntity getControllerBE() {
        if (level == null)
            return null;
        if (controller == null)
            controller = MagmaReactorStructuralBlock.findController(level, worldPosition);
        if (controller == null)
            return null;
        if (!(level.getBlockState(controller)
            .getBlock() instanceof MagmaReactorBlock))
            return null;
        if (level.getBlockEntity(controller) instanceof MagmaReactorBlockEntity reactor)
            return reactor;
        return null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide)
            return;

        if (getControllerBE() != null) {
            missingControllerTicks = 0;
            return;
        }

        if (controller == null)
            controller = MagmaReactorStructuralBlock.findController(level, worldPosition);

        if (getControllerBE() != null) {
            missingControllerTicks = 0;
            return;
        }

        if (++missingControllerTicks > 20)
            level.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), 2);
    }

    @Override
    public void write(CompoundTag compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        if (controller != null)
            compound.put("Controller", NbtUtils.writeBlockPos(controller));
    }

    @Override
    protected void read(CompoundTag compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        controller = compound.contains("Controller")
            ? NbtUtils.readBlockPos(compound.getCompound("Controller"))
            : null;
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
}
