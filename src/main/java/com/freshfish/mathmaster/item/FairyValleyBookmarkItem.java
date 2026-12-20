package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.dimension.FairyValleyPhases;
import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class FairyValleyBookmarkItem extends Item {
    public FairyValleyBookmarkItem(Properties properties) { super(properties); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var bookmark = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.success(bookmark);
        if (!FairyValleyPhases.isInValley(serverPlayer)) {
            player.displayClientMessage(Component.translatable("message.mathmaster.fairy_valley.outside"), true);
            return InteractionResultHolder.fail(bookmark);
        }
        var serverLevel = serverPlayer.serverLevel();
        var phases = FairyValleyPhases.get(serverLevel);
        long region = FairyValleyLayout.region(player.getBlockX(), player.getBlockZ());
        if (phases.isFlowerLocked(region)) {
            player.displayClientMessage(Component.translatable("message.mathmaster.fairy_valley.flower_locked"), true);
            return InteractionResultHolder.fail(bookmark);
        }
        if (phases.isRestoring(region)) {
            player.displayClientMessage(Component.translatable("message.mathmaster.fairy_valley.restoring"), true);
            return InteractionResultHolder.fail(bookmark);
        }
        if (!phases.tryStartBookmarkCooldown(serverLevel, region)) return InteractionResultHolder.fail(bookmark);
        boolean unveiled = phases.toggle(serverLevel, player.blockPosition(), serverPlayer);
        player.displayClientMessage(Component.translatable(unveiled
                ? "message.mathmaster.fairy_valley.unveiled" : "message.mathmaster.fairy_valley.restored"), true);
        player.getCooldowns().addCooldown(this, FairyValleyPhases.BOOKMARK_COOLDOWN_TICKS);
        return InteractionResultHolder.consume(bookmark);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof FairyValleyFlower flower)) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        var result = flower.awaken(serverPlayer);
        String message = switch (result) {
            case AWAKENED -> "message.mathmaster.fairy_valley.flower_awakened";
            case BLOCKED -> "message.mathmaster.fairy_valley.flower_blocked";
            case ALREADY_AWAKE -> "message.mathmaster.fairy_valley.flower_already_awake";
            case VALLEY_LIMIT -> "message.mathmaster.fairy_valley.flower_limit";
            case UNAVAILABLE -> null;
        };
        if (message != null) player.displayClientMessage(Component.translatable(message), true);
        if (result != FairyValleyFlower.Awakening.AWAKENED) return InteractionResult.FAIL;
        player.getCooldowns().addCooldown(this, FairyValleyPhases.BOOKMARK_COOLDOWN_TICKS);
        return InteractionResult.CONSUME;
    }
}
