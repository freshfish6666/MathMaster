package com.freshfish.mathmaster.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class PrimePistolItem extends Item {
    public PrimePistolItem(Properties properties) { super(properties.stacksTo(1)); }

    @Override public boolean isEnchantable(ItemStack stack) { return true; }
    @Override public int getEnchantmentValue() { return 12; }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        // Physical presses use a separate server-validated payload; vanilla hold-repeat never counts.
        return hand == InteractionHand.MAIN_HAND ? InteractionResultHolder.consume(player.getMainHandItem())
                : InteractionResultHolder.fail(player.getOffhandItem());
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.mathmaster.prime_pistol").withStyle(ChatFormatting.GRAY));
    }
}
