package com.freshfish.mathmaster.reward;

import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.pollution.DigitalPollutionManager;
import com.freshfish.mathmaster.quiz.QuizBank;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Separate from both item claims and pollution, which resets on a pollution death. */
public record QuizPurification(long gameDay, int used) {
    public static final int DAILY_LIMIT = 50;
    public static final QuizPurification EMPTY = new QuizPurification(Long.MIN_VALUE, 0);
    public static final Codec<QuizPurification> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("game_day").forGetter(QuizPurification::gameDay),
            Codec.intRange(0, DAILY_LIMIT).fieldOf("used").forGetter(QuizPurification::used)
    ).apply(instance, QuizPurification::new));

    public static int points(QuizBank bank) {
        return switch (bank) {
            case GRADE_2_MATH -> 1;
            case JUNIOR_HIGH_MATH -> 2;
            case SENIOR_HIGH_MATH -> 3;
            case ADVANCED_MATH -> 5;
            case MILLENNIUM_PROBLEMS_MATH -> 10;
        };
    }

    public static void onCorrect(ServerPlayer player, QuizBank bank) {
        long day = Math.floorDiv(player.serverLevel().getServer().overworld().getDayTime(), 24000L);
        QuizPurification quota = player.getData(ModAttachments.QUIZ_PURIFICATION);
        int usedToday = quota.gameDay == day ? quota.used : 0;
        if (usedToday >= DAILY_LIMIT) return;

        int removed = DigitalPollutionManager.reduceAndCount(player, Math.min(points(bank), DAILY_LIMIT - usedToday));
        if (removed <= 0) return;

        int total = usedToday + removed;
        player.setData(ModAttachments.QUIZ_PURIFICATION, new QuizPurification(day, total));
        if (total == DAILY_LIMIT) MathAdvancements.award(player, "quiz/homework");
        player.sendSystemMessage(Component.translatable("message.mathmaster.quiz.purification", removed, DAILY_LIMIT - total));
    }
}
