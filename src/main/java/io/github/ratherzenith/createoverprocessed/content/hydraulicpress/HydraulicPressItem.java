package io.github.ratherzenith.createoverprocessed.content.hydraulicpress;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Item of the abandoned hydraulic press, carrying the deprecation hint in its tooltip. */
public class HydraulicPressItem extends BlockItem {

    public HydraulicPressItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("item.createoverprocessed.hydraulic_press.tooltip")
            .withStyle(ChatFormatting.DARK_GRAY));
    }
}
