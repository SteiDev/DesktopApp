package org.ssd.project.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class AdviceEngine {

    public record Advice(String message, QuizTopic topic, Severity severity) {
        public enum Severity {
            PRACTICE,
            TRY,
            GOOD
        }
    }

    private static final int MIN_QUESTIONS = 5;
    private static final int MIN_GROUP_QUESTIONS = 15;
    private static final double WEAK = 0.60;
    private static final double STRONG = 0.85;

    private AdviceEngine() {}

    public static List<Advice> advise(List<QuizResultStore.Result> results) {
        Map<QuizTopic, int[]> sums = new EnumMap<>(QuizTopic.class);
        for (QuizResultStore.Result r : results) {
            int[] s = sums.computeIfAbsent(r.topic(), k -> new int[2]);
            s[0] += r.correct();
            s[1] += r.total();
        }

        List<Advice> out = new ArrayList<>();

        for (QuizTopic.Group group : QuizTopic.Group.values()) {
            int correct = 0;
            int total = 0;
            for (Map.Entry<QuizTopic, int[]> e : sums.entrySet()) {
                if (e.getKey().group == group) {
                    correct += e.getValue()[0];
                    total += e.getValue()[1];
                }
            }
            if (total >= MIN_GROUP_QUESTIONS && (double) correct / total < WEAK) {
                out.add(
                        new Advice(
                                "Your "
                                        + group.label
                                        + " results are low ("
                                        + Math.round(100.0 * correct / total)
                                        + "%). Practise more of these exercises.",
                                weakestIn(group, sums),
                                Advice.Severity.PRACTICE));
            }
        }

        sums.entrySet().stream()
                .filter(e -> e.getValue()[1] >= MIN_QUESTIONS && ratio(e.getValue()) < WEAK)
                .sorted(
                        Comparator.comparingDouble(
                                (Map.Entry<QuizTopic, int[]> e) -> ratio(e.getValue())))
                .forEach(
                        e ->
                                out.add(
                                        new Advice(
                                                e.getKey().title
                                                        + ": "
                                                        + Math.round(100 * ratio(e.getValue()))
                                                        + "% accuracy. Keep practising.",
                                                e.getKey(),
                                                Advice.Severity.PRACTICE)));

        for (QuizTopic topic : QuizTopic.values()) {
            int[] s = sums.get(topic);
            if (s == null || s[1] < MIN_QUESTIONS) {
                out.add(
                        new Advice(
                                "Try the " + topic.title + " exercises.",
                                topic,
                                Advice.Severity.TRY));
            }
        }

        sums.entrySet().stream()
                .filter(e -> e.getValue()[1] >= MIN_QUESTIONS && ratio(e.getValue()) >= STRONG)
                .forEach(
                        e ->
                                out.add(
                                        new Advice(
                                                "Great work on " + e.getKey().title + "!",
                                                e.getKey(),
                                                Advice.Severity.GOOD)));

        return out;
    }

    public static String format(List<Advice> advice, int max) {
        if (advice.isEmpty()) return "- Complete a quiz to get personalised advice";
        return advice.stream()
                .limit(max)
                .map(a -> "- " + a.message())
                .collect(Collectors.joining("\n"));
    }

    private static double ratio(int[] s) {
        return (double) s[0] / s[1];
    }

    private static QuizTopic weakestIn(QuizTopic.Group group, Map<QuizTopic, int[]> sums) {
        return sums.entrySet().stream()
                .filter(e -> e.getKey().group == group && e.getValue()[1] > 0)
                .min(
                        Comparator.comparingDouble(
                                (Map.Entry<QuizTopic, int[]> e) -> ratio(e.getValue())))
                .map(Map.Entry::getKey)
                .orElse(null);
    }
}
