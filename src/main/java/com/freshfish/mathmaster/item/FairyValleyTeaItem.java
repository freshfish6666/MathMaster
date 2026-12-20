package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.pollution.PurifyingDrinks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

public final class FairyValleyTeaItem extends Item {
    public FairyValleyTeaItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player.getCooldowns().isOnCooldown(this) || player instanceof ServerPlayer server
                && !server.getData(ModAttachments.PURIFYING_DRINKS).canDrinkTea(server)) {
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            if (!player.getData(ModAttachments.PURIFYING_DRINKS).drinkTea(player)) return stack;
            CriteriaTriggers.CONSUME_ITEM.trigger(player, stack);
            player.awardStat(Stats.ITEM_USED.get(this));
            player.gameEvent(GameEvent.DRINK);
        }
        // The honey bottle already leaves its glass in the crafting grid.
        stack.consume(1, entity);
        return stack;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 32;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.mathmaster.fairy_valley_tea.effect",
                PurifyingDrinks.TEA_INSTANT, PurifyingDrinks.PULSE_SECONDS, PurifyingDrinks.TEA_SECONDS)
                .withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.mathmaster.fairy_valley_tea.cooldown",
                PurifyingDrinks.TEA_SECONDS).withStyle(ChatFormatting.GRAY));
    }
}
