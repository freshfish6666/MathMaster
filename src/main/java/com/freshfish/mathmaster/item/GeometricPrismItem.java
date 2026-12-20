package com.freshfish.mathmaster.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class GeometricPrismItem extends Item {
    public GeometricPrismItem(Properties properties) { super(properties.stacksTo(1)); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.mathmaster.geometric_prism.power").withStyle(ChatFormatting.BLUE));
        lines.add(Component.translatable("tooltip.mathmaster.geometric_prism.beam").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.mathmaster.geometric_prism.dodge").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.mathmaster.geometric_prism.pollution").withStyle(ChatFormatting.GRAY));
    }
}
