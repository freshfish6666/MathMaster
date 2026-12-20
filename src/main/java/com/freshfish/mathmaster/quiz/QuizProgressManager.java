package com.freshfish.mathmaster.quiz;

import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.init.ModAttachments;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public final class QuizProgressManager {
    private static final int UNSEEN_WEIGHT = 10;
    private static final int SEEN_ONCE_WEIGHT = 5;
    private static final int MASTERED_WEIGHT = 1;

    private QuizProgressManager() {
    }

    public static Optional<QuizBank.SelectedQuiz> selectQuestion(ServerPlayer player, QuizBank bank) {
        List<QuizQuestion> allQuestions = QuizQuestionManager.getQuestions(bank);
        if (allQuestions.isEmpty()) {
            return Optional.empty();
        }

        QuizProgressData progress = player.getData(ModAttachments.QUIZ_PROGRESS);
        List<IndexedQuestion> candidates = collectCandidates(allQuestions, bank, progress, true);
        if (candidates.isEmpty()) {
            candidates = collectCandidates(allQuestions, bank, progress, false);
        }

        int totalWeight = candidates.stream().mapToInt(IndexedQuestion::weight).sum();
        int roll = ThreadLocalRandom.current().nextInt(totalWeight);
        for (IndexedQuestion candidate : candidates) {
            roll -= candidate.weight();
            if (roll < 0) {
                return Optional.of(new QuizBank.SelectedQuiz(candidate.index() + 1, candidate.question()));
            }
        }

        IndexedQuestion fallback = candidates.get(candidates.size() - 1);
        return Optional.of(new QuizBank.SelectedQuiz(fallback.index() + 1, fallback.question()));
    }

    public static void recordCorrect(ServerPlayer player, QuizBank bank, ResourceLocation questionId) {
        QuizProgressData progress = player.getData(ModAttachments.QUIZ_PROGRESS);
        progress.recordCorrect(bank, questionId);
        MathAdvancements.award(player, "quiz/root");
        if (progress.answerStreak() == 10) MathAdvancements.award(player, "quiz/lucky");
        if (progress.answerStreak() == 30) MathAdvancements.award(player, "quiz/streak");

        Set<ResourceLocation> correctIds = progress.getCorrectQuestionIds(bank);
        List<QuizQuestion> loadedQuestions = QuizQuestionManager.getQuestions(bank);
        if (!loadedQuestions.isEmpty()
                && loadedQuestions.stream().allMatch(question -> correctIds.contains(question.id()))) {
            MathAdvancements.award(player, "quiz/complete_" + bank.dataId());
        }
        player.syncData(ModAttachments.QUIZ_PROGRESS);
    }

    public static void recordWrong(ServerPlayer player, QuizBank bank, ResourceLocation questionId,
                                   String[] wrongAnswers, int selectedIndex) {
        QuizProgressData progress = player.getData(ModAttachments.QUIZ_PROGRESS);
        progress.recordWrong();
        MathAdvancements.award(player, "quiz/root");
        if (progress.answerStreak() == -5) MathAdvancements.award(player, "quiz/consistent");
        if (MathAdvancements.completed(player, "quiz/elimination")) return;

        // Use the default-language answer's sorted position, stable across menu and pack reordering.
        int rank = 0;
        for (String answer : wrongAnswers) {
            if (answer.compareTo(wrongAnswers[selectedIndex]) < 0) rank++;
        }
        if (progress.markWrongOption(bank, questionId, rank)) {
            MathAdvancements.award(player, "quiz/elimination");
        }
    }

    private static List<IndexedQuestion> collectCandidates(
            List<QuizQuestion> questions,
            QuizBank bank,
            QuizProgressData progress,
            boolean excludeRecent
    ) {
        List<IndexedQuestion> candidates = new ArrayList<>();
        for (int index = 0; index < questions.size(); index++) {
            QuizQuestion question = questions.get(index);
            if (excludeRecent && progress.wasRecentlyCorrect(bank, question.id())) {
                continue;
            }
            candidates.add(new IndexedQuestion(index, question, weightFor(progress.getMastery(bank, question.id()))));
        }
        return candidates;
    }

    private static int weightFor(int mastery) {
        if (mastery <= 0) {
            return UNSEEN_WEIGHT;
        }
        return mastery == 1 ? SEEN_ONCE_WEIGHT : MASTERED_WEIGHT;
    }

    private record IndexedQuestion(int index, QuizQuestion question, int weight) {
    }
}
