package io.github.ratherzenith.createoverprocessed.content.logic_hub;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * Block item that keeps the logic hub's face configuration and marks configured stacks with the
 * enchantment glint.
 */
public class LogicHubItem extends BlockItem {

    public LogicHubItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static boolean isConfigured(ItemStack stack) {
        CompoundTag blockEntityTag = stack.getTagElement("BlockEntityTag");
        if (blockEntityTag == null)
            return false;
        if (blockEntityTag.getBoolean("Configured"))
            return true;
        for (int setting : blockEntityTag.getIntArray("Settings")) {
            if (setting != 0)
                return true;
        }
        return false;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isConfigured(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        if (isConfigured(stack)) {
            tooltip.add(Component.translatable("block.createoverprocessed.logic_hub.configured")
                .withStyle(ChatFormatting.GRAY));
        }
    }
}
