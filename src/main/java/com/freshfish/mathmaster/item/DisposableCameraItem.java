package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.CameraFlash;
import com.freshfish.mathmaster.init.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class DisposableCameraItem extends Item {
    public DisposableCameraItem(Properties properties) {
        super(properties.setNoRepair());
    }

    @Override public boolean isEnchantable(ItemStack stack) { return false; }
    @Override public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) { return false; }

    @SubscribeEvent
    public static void preventCombining(AnvilUpdateEvent event) {
        // The anvil's same-item merge bypasses setNoRepair.
        if (event.getLeft().is(ModItems.DISPOSABLE_CAMERA.get())
                && event.getRight().is(ModItems.DISPOSABLE_CAMERA.get())) event.setCanceled(true);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (!user.isAlive() || user.isSpectator() || user.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        if (user instanceof ServerPlayer player) {
            CameraFlash.fire(player);
            player.getCooldowns().addCooldown(this, 10 * 20);
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
