package com.freshfish.mathmaster.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class CelestialDialItem extends Item {
    public CelestialDialItem(Properties properties) { super(properties); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.mathmaster.celestial_dial.sun").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.mathmaster.celestial_dial.moon").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.mathmaster.celestial_dial.sky").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.mathmaster.celestial_dial.sea").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.mathmaster.celestial_dial.lore")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
