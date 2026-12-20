package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.event.RefutationShieldHandler;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** Offhand shield: earn a counterattack with effective melee hits, then activate it explicitly. */
public final class RefutationShieldItem extends ShieldItem {
    public static final int DURABILITY = 168, MAX_CHARGE = 300, MISS_REFUND = 150, PROTECTION_TICKS = 20;
    private static final String CHARGE_KEY = "mathmaster_refutation_charge";

    public RefutationShieldItem(Properties properties) { super(properties.durability(DURABILITY)); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.OFF_HAND || player.getCooldowns().isOnCooldown(this))
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        if (player instanceof ServerPlayer serverPlayer)
            RefutationShieldHandler.INSTANCE.activate(serverPlayer, player.getItemInHand(hand));
        return super.use(level, player, hand);
    }

    public static int charge(ItemStack stack) {
        if (!(stack.getItem() instanceof RefutationShieldItem)) return 0;
        return Mth.clamp(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(CHARGE_KEY), 0, MAX_CHARGE);
    }

    public static void setCharge(ItemStack stack, int charge) {
        if (stack.getItem() instanceof RefutationShieldItem)
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(CHARGE_KEY, Mth.clamp(charge, 0, MAX_CHARGE)));
    }

    @Override public boolean isValidRepairItem(ItemStack shield, ItemStack repair) {
        return repair.is(ModItems.PRIME_INGOT.get());
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.mathmaster.refutation_shield.description").withStyle(ChatFormatting.GRAY));
    }
}
