package org.ssd.project.logic;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.ssd.project.accounts.IStatsRepository;
import org.ssd.project.accounts.IUserRepository;
import org.ssd.project.accounts.SQLiteDatabase;
import org.ssd.project.accounts.SQLiteStatsRepository;
import org.ssd.project.accounts.SQLiteUserRepository;
import org.ssd.project.accounts.User;

class QuizResultStoreTest {

    private static final double DELTA = 1e-9;

    @TempDir Path tempDir;

    private Path dbPath;
    private IUserRepository users;
    private IStatsRepository stats;
    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        dbPath = tempDir.resolve("quiz-store-test.db");
        SQLiteDatabase database = new SQLiteDatabase(dbPath.toString());
        users = new SQLiteUserRepository(database);
        stats = new SQLiteStatsRepository(database);
        alice = users.create("alice", "alice@example.com", "hash1").orElseThrow();
        bob = users.create("bob", "bob@example.com", "hash2").orElseThrow();
        QuizResultStore.configure(stats, Runnable::run);
        Session.logout();
    }

    @AfterEach
    void tearDown() {
        Session.logout();
        QuizResultStore.configure(null, Runnable::run);
        QuizResultStore.clear();
    }

    @Test
    void newUserStartsWithNoResultsAndNegativeOverallAccuracy() {
        Session.login(alice);

        assertAll(
                () -> assertTrue(QuizResultStore.all().isEmpty()),
                () -> assertEquals(0, QuizResultStore.quizzesCompleted()),
                () -> assertEquals(-1, QuizResultStore.overallAccuracyPercent()),
                () -> assertEquals(-1, QuizResultStore.accuracyPercent(QuizTopic.NOTES)),
                () -> assertEquals(QuizTopic.NOTES, QuizResultStore.recommended()));
    }

    @Test
    void savePersistsQuizResultAndAccuracyViaRepository() {
        Session.login(alice);

        QuizResultStore.save(
                new QuizResultStore.Result(QuizTopic.INTERVALS, 7, 10, LocalDateTime.now()));

        List<Integer> persisted = stats.getQuizResults(alice.id());
        assertAll(
                () -> assertEquals(7, persisted.get(QuizTopic.INTERVALS.ordinal())),
                () -> assertNull(persisted.get(QuizTopic.NOTES.ordinal())),
                () -> assertEquals(0.7, stats.getAccuracy(alice.id()), DELTA),
                () -> assertEquals(1, stats.getQuizzesCompleted(alice.id())),
                () -> assertEquals(70, QuizResultStore.overallAccuracyPercent()));
    }

    @Test
    void resultsAndAccuracyPersistAcrossSessionsAndReopenedDatabase() {
        Session.login(alice);
        QuizResultStore.save(
                new QuizResultStore.Result(QuizTopic.NOTES, 8, 10, LocalDateTime.now()));
        QuizResultStore.save(
                new QuizResultStore.Result(QuizTopic.CHORDS, 6, 10, LocalDateTime.now()));
        Session.logout();

        assertAll(
                () -> assertTrue(QuizResultStore.all().isEmpty()),
                () -> assertEquals(-1, QuizResultStore.overallAccuracyPercent()));

        IStatsRepository reopened =
                new SQLiteStatsRepository(new SQLiteDatabase(dbPath.toString()));
        QuizResultStore.configure(reopened, Runnable::run);
        Session.login(alice);

        assertAll(
                () -> assertEquals(2, QuizResultStore.quizzesCompleted()),
                () -> assertEquals(70, QuizResultStore.overallAccuracyPercent()),
                () -> assertEquals(80, QuizResultStore.accuracyPercent(QuizTopic.NOTES)),
                () -> assertEquals(60, QuizResultStore.accuracyPercent(QuizTopic.CHORDS)),
                () -> assertEquals(-1, QuizResultStore.accuracyPercent(QuizTopic.INTERVALS)),
                () -> assertEquals(QuizTopic.INTERVALS, QuizResultStore.recommended()),
                () -> assertEquals(2, QuizResultStore.all().size()));
    }

    @Test
    void retakingSameTopicAcrossSessionsKeepsCumulativeAccuracyExact() {
        Session.login(alice);
        QuizResultStore.save(
                new QuizResultStore.Result(QuizTopic.NOTES, 6, 10, LocalDateTime.now()));
        Session.logout();

        Session.login(alice);
        QuizResultStore.save(
                new QuizResultStore.Result(QuizTopic.NOTES, 10, 10, LocalDateTime.now()));

        assertAll(
                () -> assertEquals(2, QuizResultStore.quizzesCompleted()),
                () -> assertEquals(80, QuizResultStore.overallAccuracyPercent()),
                () -> assertEquals(0.8, stats.getAccuracy(alice.id()), DELTA),
                () ->
                        assertEquals(
                                10,
                                stats.getQuizResults(alice.id()).get(QuizTopic.NOTES.ordinal())));
    }

    @Test
    void accountsRemainIsolatedOnSwitchAndGuestMode() {
        Session.login(alice);
        QuizResultStore.save(
                new QuizResultStore.Result(QuizTopic.NOTES, 9, 10, LocalDateTime.now()));
        Session.logout();

        Session.login(bob);
        assertAll(
                () -> assertEquals(0, QuizResultStore.quizzesCompleted()),
                () -> assertEquals(-1, QuizResultStore.overallAccuracyPercent()),
                () -> assertTrue(QuizResultStore.all().isEmpty()));

        QuizResultStore.save(
                new QuizResultStore.Result(QuizTopic.SCALES_MODES, 4, 10, LocalDateTime.now()));
        Session.startGuest();
        assertAll(
                () -> assertEquals(0, QuizResultStore.quizzesCompleted()),
                () -> assertEquals(-1, QuizResultStore.overallAccuracyPercent()),
                () -> assertTrue(QuizResultStore.all().isEmpty()));

        Session.login(alice);
        assertAll(
                () -> assertEquals(1, QuizResultStore.quizzesCompleted()),
                () -> assertEquals(90, QuizResultStore.overallAccuracyPercent()),
                () -> assertEquals(90, QuizResultStore.accuracyPercent(QuizTopic.NOTES)),
                () -> assertEquals(-1, QuizResultStore.accuracyPercent(QuizTopic.SCALES_MODES)));
    }

    @Test
    void loadsResultsWhenSetQuizResultsAndSetAccuracyWereWrittenDirectly() {
        stats.setQuizResults(alice.id(), QuizTopic.SEVENTH_CHORDS.ordinal() + 1, 5);
        stats.setAccuracy(alice.id(), 0.5);

        Session.login(alice);

        assertAll(
                () -> assertEquals(1, QuizResultStore.quizzesCompleted()),
                () -> assertEquals(50, QuizResultStore.overallAccuracyPercent()),
                () -> assertEquals(50, QuizResultStore.accuracyPercent(QuizTopic.SEVENTH_CHORDS)));
    }

    @Test
    void zeroScoreIsPersistedAndDistinctFromUntried() {
        Session.login(alice);
        QuizResultStore.save(
                new QuizResultStore.Result(QuizTopic.NOTES, 0, 10, LocalDateTime.now()));
        Session.logout();

        Session.login(alice);
        assertAll(
                () -> assertEquals(1, QuizResultStore.quizzesCompleted()),
                () -> assertEquals(0, QuizResultStore.overallAccuracyPercent()),
                () -> assertEquals(0, QuizResultStore.accuracyPercent(QuizTopic.NOTES)),
                () -> assertEquals(0, stats.getQuizResults(alice.id()).get(0)));
    }

    @Test
    void exerciseSessionPersistsOnCompletion() {
        Session.login(alice);
        ExerciseSession exercise = new ExerciseSession(QuizTopic.INTERVAL_DIRECTION, 3);

        int expectedCorrect = 0;
        for (int i = 0; i < 3; i++) {
            Question q = exercise.next();
            if (exercise.answer(q.correctIndex())) {
                expectedCorrect++;
            }
        }

        final int score = expectedCorrect;
        assertAll(
                () -> assertTrue(exercise.isFinished()),
                () ->
                        assertEquals(
                                score,
                                stats.getQuizResults(alice.id())
                                        .get(QuizTopic.INTERVAL_DIRECTION.ordinal())),
                () -> assertEquals(1, stats.getQuizzesCompleted(alice.id())),
                () -> assertEquals(1.0, stats.getAccuracy(alice.id()), DELTA));
    }

    @Test
    void backgroundExecutorFlushesBeforeShutdown() {
        QuizResultStore.configure(stats);
        Session.login(alice);
        QuizResultStore.save(
                new QuizResultStore.Result(QuizTopic.CHORDS_ON_PIANO, 8, 10, LocalDateTime.now()));
        QuizResultStore.shutdown();

        assertAll(
                () ->
                        assertEquals(
                                8,
                                stats.getQuizResults(alice.id())
                                        .get(QuizTopic.CHORDS_ON_PIANO.ordinal())),
                () -> assertEquals(0.8, stats.getAccuracy(alice.id()), DELTA));
    }

    @Test
    void rejectsNullResultAndWorksWithoutRepository() {
        QuizResultStore.configure(null, Runnable::run);
        assertThrows(NullPointerException.class, () -> QuizResultStore.save(null));

        QuizResultStore.save(
                new QuizResultStore.Result(QuizTopic.NOTES, 3, 4, LocalDateTime.now()));
        QuizResultStore.save(
                new QuizResultStore.Result(QuizTopic.INTERVALS, 1, 4, LocalDateTime.now()));

        assertAll(
                () -> assertEquals(2, QuizResultStore.quizzesCompleted()),
                () -> assertEquals(50, QuizResultStore.overallAccuracyPercent()),
                () -> assertEquals(75, QuizResultStore.accuracyPercent(QuizTopic.NOTES)),
                () -> assertEquals(25, QuizResultStore.accuracyPercent(QuizTopic.INTERVALS)));
    }
}
