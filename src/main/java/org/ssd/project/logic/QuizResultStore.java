package org.ssd.project.logic;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Finished quiz results. IN MEMORY ONLY: they are lost when the app closes. Replace the inside of
 * this class with JDBC/SQLite calls once the backend is ready.
 */
public final class QuizResultStore {

    public record Result(QuizTopic topic, int correct, int total, LocalDateTime finishedAt) {}

    private static final List<Result> RESULTS = new ArrayList<>();

    private QuizResultStore() {}

    public static void save(Result result) {
        RESULTS.add(result);
    }

    public static List<Result> all() {
        return List.copyOf(RESULTS);
    }

    /** Accuracy across all quizzes on a topic, or -1 if none were taken. */
    public static int accuracyPercent(QuizTopic topic) {
        int correct = 0;
        int total = 0;
        for (Result r : RESULTS) {
            if (r.topic() == topic) {
                correct += r.correct();
                total += r.total();
            }
        }
        return total == 0 ? -1 : Math.round(100f * correct / total);
    }

    /** An untried topic first, otherwise the one with the lowest accuracy. */
    public static QuizTopic recommended() {
        QuizTopic weakest = null;
        for (QuizTopic topic : QuizTopic.values()) {
            int accuracy = accuracyPercent(topic);
            if (accuracy < 0) return topic;
            if (weakest == null || accuracy < accuracyPercent(weakest)) weakest = topic;
        }
        return weakest;
    }
}
