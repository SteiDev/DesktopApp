package org.ssd.project.logic;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.ssd.project.accounts.IStatsRepository;
import org.ssd.project.accounts.User;

public final class QuizResultStore {

    public record Result(QuizTopic topic, int correct, int total, LocalDateTime finishedAt) {}

    private static final Logger log = LoggerFactory.getLogger(QuizResultStore.class);
    static final int DEFAULT_QUIZ_TOTAL = 10;

    private static final Object LOCK = new Object();
    private static final List<Result> RESULTS = new ArrayList<>();

    private static IStatsRepository statsRepository;
    private static ExecutorService ownedExecutor;
    private static Executor writeExecutor;
    private static Long loadedUserId;

    private static int baseCompletedCount;
    private static double baseAccuracy;
    private static int sessionCompletedCount;
    private static int sessionCorrectSum;
    private static int sessionTotalSum;
    private static boolean hasAccuracyData;
    private static double currentAccuracy;

    private QuizResultStore() {}

    public static void configure(IStatsRepository repository) {
        ExecutorService executor = createDefaultExecutor();
        configureInternal(repository, executor, executor);
    }

    static void configure(IStatsRepository repository, Executor executor) {
        configureInternal(repository, executor, null);
    }

    private static void configureInternal(
            IStatsRepository repository, Executor executor, ExecutorService owned) {
        ExecutorService previousOwned;
        synchronized (LOCK) {
            previousOwned = ownedExecutor;
            statsRepository = repository;
            writeExecutor = executor;
            ownedExecutor = owned;
        }
        if (previousOwned != null && previousOwned != owned) {
            shutdownExecutor(previousOwned);
        }
    }

    public static void loadForUser(long userId) {
        IStatsRepository repo;
        synchronized (LOCK) {
            repo = statsRepository;
            resetCountersLocked();
            loadedUserId = userId;
        }
        if (repo == null) {
            return;
        }

        flushPendingWrites();
        List<Integer> scores = repo.getQuizResults(userId);
        double storedAccuracy = repo.getAccuracy(userId);
        int storedCompleted = repo.getQuizzesCompleted(userId);

        synchronized (LOCK) {
            if (!Long.valueOf(userId).equals(loadedUserId)) {
                return;
            }
            RESULTS.clear();
            QuizTopic[] topics = QuizTopic.values();
            int nonNullCount = 0;
            int scoreSum = 0;
            int totalSum = 0;
            for (int i = 0; i < topics.length && i < scores.size(); i++) {
                Integer score = scores.get(i);
                if (score != null) {
                    int total = Math.max(DEFAULT_QUIZ_TOTAL, score);
                    RESULTS.add(new Result(topics[i], score, total, null));
                    nonNullCount++;
                    scoreSum += score;
                    totalSum += total;
                }
            }

            if (storedCompleted > 0) {
                baseCompletedCount = storedCompleted;
                baseAccuracy = clampUnit(storedAccuracy);
                currentAccuracy = baseAccuracy;
                hasAccuracyData = true;
            } else if (nonNullCount > 0) {
                baseCompletedCount = nonNullCount;
                baseAccuracy =
                        storedAccuracy > 0.0
                                ? clampUnit(storedAccuracy)
                                : (totalSum == 0 ? 0.0 : clampUnit((double) scoreSum / totalSum));
                currentAccuracy = baseAccuracy;
                hasAccuracyData = true;
            }
        }
    }

    public static void clear() {
        synchronized (LOCK) {
            resetCountersLocked();
            loadedUserId = null;
        }
    }

    private static void resetCountersLocked() {
        RESULTS.clear();
        baseCompletedCount = 0;
        baseAccuracy = 0.0;
        sessionCompletedCount = 0;
        sessionCorrectSum = 0;
        sessionTotalSum = 0;
        hasAccuracyData = false;
        currentAccuracy = 0.0;
    }

    public static void save(Result result) {
        Objects.requireNonNull(result, "result must not be null");
        IStatsRepository repo;
        Long userId;
        Executor executor;
        int quizNumber = quizNumberFor(result.topic());
        int score = Math.max(0, result.correct());
        int total = Math.max(0, result.total());
        double updatedAccuracy;
        int updatedCompleted;

        synchronized (LOCK) {
            RESULTS.add(result);
            sessionCompletedCount++;
            sessionCorrectSum += score;
            sessionTotalSum += total;

            double baseCorrect = baseAccuracy * baseCompletedCount * DEFAULT_QUIZ_TOTAL;
            int baseQuestions = baseCompletedCount * DEFAULT_QUIZ_TOTAL;
            int totalQuestions = baseQuestions + sessionTotalSum;

            updatedCompleted = baseCompletedCount + sessionCompletedCount;
            updatedAccuracy =
                    totalQuestions == 0
                            ? 0.0
                            : clampUnit((baseCorrect + sessionCorrectSum) / totalQuestions);
            currentAccuracy = updatedAccuracy;
            hasAccuracyData = true;

            repo = statsRepository;
            userId =
                    loadedUserId != null
                            ? loadedUserId
                            : Session.currentUser().map(User::id).orElse(null);
            executor = writeExecutor;
        }

        if (repo != null && userId != null) {
            long targetUserId = userId;
            Runnable task =
                    () -> {
                        try {
                            repo.setQuizResults(targetUserId, quizNumber, score);
                            repo.setAccuracy(targetUserId, updatedAccuracy);
                            repo.setQuizzesCompleted(targetUserId, updatedCompleted);
                        } catch (RuntimeException e) {
                            log.error(
                                    "Failed to persist quiz results for user id={}: {}",
                                    targetUserId,
                                    e.toString());
                        }
                    };
            if (executor != null) {
                executor.execute(task);
            } else {
                task.run();
            }
        }
    }

    public static List<Result> all() {
        synchronized (LOCK) {
            return List.copyOf(RESULTS);
        }
    }

    public static int quizzesCompleted() {
        synchronized (LOCK) {
            return baseCompletedCount + sessionCompletedCount;
        }
    }

    public static int accuracyPercent(QuizTopic topic) {
        int correct = 0;
        int total = 0;
        synchronized (LOCK) {
            for (Result r : RESULTS) {
                if (r.topic() == topic) {
                    correct += r.correct();
                    total += r.total();
                }
            }
        }
        return total == 0 ? -1 : Math.round(100f * correct / total);
    }

    public static int overallAccuracyPercent() {
        synchronized (LOCK) {
            if (!hasAccuracyData) {
                return -1;
            }
            return (int) Math.round(100.0 * currentAccuracy);
        }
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

    static Long loadedUserId() {
        synchronized (LOCK) {
            return loadedUserId;
        }
    }

    public static void shutdown() {
        ExecutorService toClose;
        synchronized (LOCK) {
            toClose = ownedExecutor;
            ownedExecutor = null;
            if (writeExecutor == toClose) {
                writeExecutor = null;
            }
        }
        if (toClose != null) {
            shutdownExecutor(toClose);
        }
    }

    static int quizNumberFor(QuizTopic topic) {
        Objects.requireNonNull(topic, "topic must not be null");
        int quizNumber = topic.ordinal() + 1;
        if (quizNumber < 1 || quizNumber > IStatsRepository.QUIZ_COUNT) {
            throw new IllegalArgumentException(
                    "Topic " + topic + " maps outside 1.." + IStatsRepository.QUIZ_COUNT);
        }
        return quizNumber;
    }

    static double clampUnit(double value) {
        if (Double.isNaN(value) || value < 0.0) {
            return 0.0;
        }
        return Math.min(1.0, value);
    }

    private static ExecutorService createDefaultExecutor() {
        return Executors.newSingleThreadExecutor(
                runnable -> {
                    Thread thread = new Thread(runnable, "quiz-stats-writer");
                    thread.setDaemon(true);
                    return thread;
                });
    }

    private static void flushPendingWrites() {
        ExecutorService executor;
        synchronized (LOCK) {
            executor = ownedExecutor;
        }
        if (executor == null || executor.isShutdown()) {
            return;
        }
        try {
            Future<?> marker = executor.submit(() -> {});
            marker.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            log.warn("Error waiting for pending stats writes: {}", e.toString());
        }
    }

    private static void shutdownExecutor(ExecutorService executor) {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
