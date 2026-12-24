package com.freshfish.mathmaster.antiaddiction;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.reward.PersonalRewards;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class AntiAddictionManager {
    private static final long WINDOW_MILLIS = 10 * 60 * 1000L;
    private static final int CLEANUP_INTERVAL_TICKS = 60 * 20;
    // Menu actions and both lifecycle callbacks run on the server thread. Keep the window across reconnects.
    private static final Map<UUID, Deque<Long>> RECENT_ANSWERS = new HashMap<>();
    private static final List<Item> SNACKS = List.of(Items.APPLE, Items.BREAD, Items.COOKED_COD);

    private AntiAddictionManager() {
    }

    public static void onQuestionAnswered(ServerPlayer player, int difficulty) {
        long now = Util.getMillis();
        Deque<Long> times = RECENT_ANSWERS.computeIfAbsent(player.getUUID(), uuid -> new ArrayDeque<>());
        prune(times, now);
        times.addLast(now);

        if (times.size() > getThreshold(difficulty)) {
            RECENT_ANSWERS.remove(player.getUUID());
            sendReminder(player);
            giveSnack(player);
        }
    }

    private static void prune(Deque<Long> times, long now) {
        while (!times.isEmpty() && now - times.getFirst() > WINDOW_MILLIS) {
            times.removeFirst();
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (RECENT_ANSWERS.isEmpty() || event.getServer().getTickCount() % CLEANUP_INTERVAL_TICKS != 0) return;
        long now = Util.getMillis();
        RECENT_ANSWERS.values().removeIf(times -> {
            prune(times, now);
            return times.isEmpty();
        });
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        RECENT_ANSWERS.clear();
    }

    private static int getThreshold(int difficulty) {
        if (difficulty <= 1) {
            return 24;
        } else if (difficulty <= 5) {
            return 20;
        } else if (difficulty <= 10) {
            return 16;
        } else {
            return 12;
        }
    }

    private static void sendReminder(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("message.mathmaster.anti_addiction"));
    }

    private static void giveSnack(ServerPlayer player) {
        ItemStack stack = new ItemStack(SNACKS.get(ThreadLocalRandom.current().nextInt(SNACKS.size())));
        PersonalRewards.giveQuizItem(player, stack);
    }
}
