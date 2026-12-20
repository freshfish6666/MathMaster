package com.freshfish.mathmaster.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class AlgebraRingItem extends Item {
    public AlgebraRingItem(Properties properties) { super(properties.stacksTo(1)); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.mathmaster.algebra_ring.power").withStyle(ChatFormatting.RED));
        for (String key : List.of("digitization", "cost", "axioms"))
            lines.add(Component.translatable("tooltip.mathmaster.algebra_ring." + key).withStyle(ChatFormatting.GRAY));
    }
}
