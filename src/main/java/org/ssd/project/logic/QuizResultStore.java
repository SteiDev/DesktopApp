package org.ssd.project.logic;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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

    public static int overallAccuracyPercent() {
        int correct = 0;
        int total = 0;
        for (Result r : RESULTS) {
            correct += r.correct();
            total += r.total();
        }
        return total == 0 ? -1 : Math.round(100f * correct / total);
    }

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