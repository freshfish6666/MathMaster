package com.freshfish.mathmaster.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public final class EmptySetItem extends Item {
    public EmptySetItem(Properties properties) {
        super(properties.fireResistant());
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            List<Component> tooltipComponents,
            TooltipFlag tooltipFlag
    ) {
        tooltipComponents.add(Component.translatable("tooltip.mathmaster.empty_set")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
