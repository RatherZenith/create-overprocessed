package io.github.ratherzenith.createoverprocessed.content.magma_reactor;

import net.createmod.catnip.data.Pair;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * Block item for the magma reactor. A failed placement shows the required 3x3 footprint, matching
 * the large water wheel's "not enough space" feedback.
 */
public class MagmaReactorBlockItem extends BlockItem {

    public MagmaReactorBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult result = super.place(context);
        if (result == InteractionResult.FAIL)
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> showBounds(context));
        return result;
    }

    private void showBounds(BlockPlaceContext context) {
        if (context.getPlayer() == null)
            return;
        BlockPos pos = context.getClickedPos();
        Outliner.getInstance()
            .showAABB(Pair.of("magma_reactor", pos), new AABB(pos).inflate(1, 0, 1))
            .colored(0xFF_ff5d6c);
        context.getPlayer()
            .displayClientMessage(Component.translatable(
                "block.createoverprocessed.magma_reactor.not_enough_space"
            ).withStyle(ChatFormatting.RED), true);
    }
}
