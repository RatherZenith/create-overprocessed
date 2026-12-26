package io.github.ratherzenith.createoverprocessed.content.steampress;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * Placement item of the steam press.
 *
 * <p>The press can only be placed by aiming at a steam engine. Floor/ceiling engines are refused;
 * the press is put directly in front of the horizontal engine with a fixed orientation, so the
 * player's own facing does not matter.
 *
 * <p>Because an engine may drive either a shaft or a press, placement is also refused while a
 * shaft occupies the engine's output position.
 */
public class SteamPressItem extends BlockItem {

    public SteamPressItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos enginePos = context.getClickedPos();
        BlockState engineState = level.getBlockState(enginePos);

        if (!(engineState.getBlock() instanceof SteamEngineBlock))
            return InteractionResult.PASS;
        // Only the four horizontal engine orientations are accepted.
        if (engineState.getValue(SteamEngineBlock.FACE) != AttachFace.WALL)
            return InteractionResult.FAIL;

        Direction engineFacing = SteamEngineBlock.getFacing(engineState);
        BlockPos placePos = enginePos.relative(engineFacing);

        if (!level.getBlockState(placePos)
            .canBeReplaced())
            return InteractionResult.FAIL;

        // A steam engine can only drive one powered shaft or one press, never both.
        BlockState shaftState = level.getBlockState(SteamEngineBlock.getShaftPos(engineState, enginePos));
        if (AllBlocks.POWERED_SHAFT.has(shaftState))
            return InteractionResult.FAIL;

        if (!level.isClientSide) {
            // The press is perpendicular to the engine: one of its side joints faces the engine.
            Direction pressFacing = engineFacing.getClockWise();
            BlockState pressState = getBlock().defaultBlockState()
                .setValue(SteamPressBlock.FACING, pressFacing);
            level.setBlockAndUpdate(placePos, pressState);
            level.playSound(null, placePos, SoundType.METAL.getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS,
                1.0f, 1.0f);

            if (context.getPlayer() != null && !context.getPlayer()
                .getAbilities().instabuild)
                context.getItemInHand()
                    .shrink(1);
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
