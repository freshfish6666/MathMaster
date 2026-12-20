package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.event.QChain;
import com.freshfish.mathmaster.init.ModItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

public final class QChainItem extends Item {
    public QChainItem() {
        super(new Properties().durability(Tiers.DIAMOND.getUses()));
    }

    @Override public boolean isValidRepairItem(ItemStack chain, ItemStack material) {
        return material.is(ModItems.LINGXU_INGOT.get());
    }

    @Override public int getEnchantmentValue(ItemStack stack) {
        return Tiers.DIAMOND.getEnchantmentValue();
    }

    @Override public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return enchantment.is(Enchantments.UNBREAKING) || enchantment.is(Enchantments.MENDING);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player.isSpectator() || !player.isAlive() || player.getCooldowns().isOnCooldown(this)
                || player instanceof ServerPlayer server && !QChain.cast(server, hand)) {
            return InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.mathmaster.q_chain.hook", QChain.RANGE).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.mathmaster.q_chain.release").withStyle(ChatFormatting.DARK_GRAY));
    }
}
