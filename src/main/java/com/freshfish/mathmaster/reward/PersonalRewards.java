package com.freshfish.mathmaster.reward;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class PersonalRewards {
    private PersonalRewards() {}

    /** Inventory.add silently consumes creative overflow. Only offer the amount that fits. */
    public static void insert(ServerPlayer player, ItemStack remaining) {
        var inventory = player.getInventory();
        while (!remaining.isEmpty()) {
            int slot = inventory.getSlotWithRemainingSpace(remaining);
            if (slot < 0) slot = inventory.getFreeSlot();
            if (slot < 0) return;
            var current = inventory.getItem(slot);
            int count = Math.min(remaining.getCount(), inventory.getMaxStackSize(remaining) - current.getCount());
            if (count <= 0) return;
            if (current.isEmpty()) inventory.setItem(slot, remaining.split(count));
            else {
                current.grow(count);
                remaining.shrink(count);
            }
            inventory.setChanged();
        }
    }

    /** Repeated rewards with identical components share one balance. */
    public record Pending(ItemStack item, int count) {
        public static final Codec<Pending> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemStack.CODEC.fieldOf("item").forGetter(Pending::item),
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("count").forGetter(Pending::count)
        ).apply(instance, Pending::new));
    }

    public static void giveQuizItem(ServerPlayer player, ItemStack reward) {
        // A wrong answer can kill the player just before the reminder snack is awarded.
        if (player.isAlive() && !player.isSpectator()) insert(player, reward);
        if (reward.isEmpty()) return;
        // Hoppers and forced pickup can bypass ItemEntity.target. Keep overflow with its owner.
        var pending = new ArrayList<>(player.getData(ModAttachments.PENDING_QUIZ_REWARDS));
        for (int i = 0; i < pending.size(); i++) {
            var entry = pending.get(i);
            if (ItemStack.isSameItemSameComponents(entry.item, reward)) {
                pending.set(i, new Pending(entry.item, entry.count + reward.getCount()));
                player.setData(ModAttachments.PENDING_QUIZ_REWARDS, pending);
                return;
            }
        }
        if (pending.isEmpty() && player.isAlive()) {
            player.displayClientMessage(Component.translatable("message.mathmaster.quiz.reward_pending"), true);
        }
        pending.add(new Pending(reward.copyWithCount(1), reward.getCount()));
        player.setData(ModAttachments.PENDING_QUIZ_REWARDS, pending);
    }

    @SubscribeEvent
    public static void retry(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0
                || !player.isAlive() || player.isSpectator() || !player.hasData(ModAttachments.PENDING_QUIZ_REWARDS)) return;
        var pending = player.getData(ModAttachments.PENDING_QUIZ_REWARDS);
        var remaining = new ArrayList<Pending>();
        boolean changed = false;
        for (var entry : pending) {
            var stack = entry.item.copyWithCount(entry.count);
            insert(player, stack);
            if (stack.getCount() != entry.count) changed = true;
            if (!stack.isEmpty()) remaining.add(new Pending(entry.item, stack.getCount()));
        }
        if (!changed) return;
        if (remaining.isEmpty()) player.removeData(ModAttachments.PENDING_QUIZ_REWARDS);
        else player.setData(ModAttachments.PENDING_QUIZ_REWARDS, remaining);
        player.inventoryMenu.broadcastChanges();
    }
}
