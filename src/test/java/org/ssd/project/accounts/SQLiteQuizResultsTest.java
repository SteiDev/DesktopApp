package org.ssd.project.accounts;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests for setQuizResults / getQuizResults, their input validation and the quiz_results table. */
class SQLiteQuizResultsTest {

    private static final String HASH = "stored-as-is";
    private static final double DELTA = 1e-9;
    private static final int QUIZ_COUNT = IStatsRepository.QUIZ_COUNT;

    @TempDir Path tempDir;

    private Path dbFile;
    private SQLiteDatabase database;
    private IUserRepository users;
    private IStatsRepository stats;

    @BeforeEach
    void setUp() {
        dbFile = tempDir.resolve("quiz-results-test.db");
        database = new SQLiteDatabase(dbFile.toString());
        users = new SQLiteUserRepository(database);
        stats = new SQLiteStatsRepository(database);
    }

    /* ---------- helpers ---------- */

    private void executeRaw(String sql) throws SQLException {
        try (Connection conn = database.connect();
                Statement st = conn.createStatement()) {
            st.executeUpdate(sql);
        }
    }

    private int count(String table) throws SQLException {
        try (Connection conn = database.connect();
                Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private User createUser(String name, String email) {
        return users.create(name, email, HASH).orElseThrow();
    }

    private User createAlice() {
        return createUser("alice", "alice@example.com");
    }

    /* ---------- initial state ---------- */

    @Nested
    @DisplayName("initial state")
    class InitialState {

        @Test
        @DisplayName("a new user has a list of 20 entries, all null")
        void newUser_allNull() {
            User user = createAlice();

            List<Integer> results = stats.getQuizResults(user.id());

            assertAll(
                    () -> assertEquals(QUIZ_COUNT, results.size()),
                    () -> assertTrue(results.stream().allMatch(r -> r == null)));
        }

        @Test
        @DisplayName("creating a user does not create any quiz_results rows")
        void newUser_noRows() throws SQLException {
            createAlice();

            assertEquals(0, count("quiz_results"));
        }

        @Test
        @DisplayName("an unknown user id returns 20 nulls instead of throwing")
        void unknownUser_allNull() {
            List<Integer> results = stats.getQuizResults(9999L);

            assertAll(
                    () -> assertEquals(QUIZ_COUNT, results.size()),
                    () -> assertTrue(results.stream().allMatch(r -> r == null)));
        }
    }

    /* ---------- set and get ---------- */

    @Nested
    @DisplayName("saving and reading results")
    class SetAndGet {

        @Test
        @DisplayName("set then get returns the stored score at the matching index")
        void roundTrip() {
            User user = createAlice();

            stats.setQuizResults(user.id(), 3, 8);

            List<Integer> results = stats.getQuizResults(user.id());
            assertAll(
                    () -> assertEquals(8, results.get(2)),
                    () -> assertEquals(QUIZ_COUNT, results.size()));
        }

        @Test
        @DisplayName("quiz 1 is index 0 and quiz 20 is index 19")
        void boundaryIndexes() {
            User user = createAlice();

            stats.setQuizResults(user.id(), 1, 5);
            stats.setQuizResults(user.id(), QUIZ_COUNT, 9);

            List<Integer> results = stats.getQuizResults(user.id());
            assertAll(
                    () -> assertEquals(5, results.get(0)),
                    () -> assertEquals(9, results.get(QUIZ_COUNT - 1)));
        }

        @Test
        @DisplayName("quizzes that were not taken stay null")
        void untakenQuizzesStayNull() {
            User user = createAlice();

            stats.setQuizResults(user.id(), 2, 7);

            List<Integer> results = stats.getQuizResults(user.id());
            assertAll(
                    () -> assertNull(results.get(0)),
                    () -> assertEquals(7, results.get(1)),
                    () -> assertNull(results.get(2)),
                    () -> assertNull(results.get(QUIZ_COUNT - 1)));
        }

        @Test
        @DisplayName("all 20 quizzes can be stored and read back in order")
        void allTwentyQuizzes() {
            User user = createAlice();

            for (int quiz = 1; quiz <= QUIZ_COUNT; quiz++) {
                stats.setQuizResults(user.id(), quiz, quiz * 10);
            }

            List<Integer> results = stats.getQuizResults(user.id());
            assertEquals(QUIZ_COUNT, results.size());
            for (int quiz = 1; quiz <= QUIZ_COUNT; quiz++) {
                assertEquals(quiz * 10, results.get(quiz - 1), "quiz " + quiz);
            }
        }

        @Test
        @DisplayName("results can be saved in any order")
        void outOfOrder() {
            User user = createAlice();

            stats.setQuizResults(user.id(), 10, 100);
            stats.setQuizResults(user.id(), 1, 10);
            stats.setQuizResults(user.id(), 5, 50);

            List<Integer> results = stats.getQuizResults(user.id());
            assertAll(
                    () -> assertEquals(10, results.get(0)),
                    () -> assertEquals(50, results.get(4)),
                    () -> assertEquals(100, results.get(9)));
        }

        @Test
        @DisplayName("supports a score of 0 and Integer.MAX_VALUE")
        void scoreBoundaries() {
            User user = createAlice();

            stats.setQuizResults(user.id(), 1, 0);
            stats.setQuizResults(user.id(), 2, Integer.MAX_VALUE);

            List<Integer> results = stats.getQuizResults(user.id());
            assertAll(
                    () -> assertEquals(0, results.get(0)),
                    () -> assertEquals(Integer.MAX_VALUE, results.get(1)));
        }

        @Test
        @DisplayName("a score of 0 is stored and is not confused with 'not taken'")
        void zeroIsNotNull() {
            User user = createAlice();

            stats.setQuizResults(user.id(), 4, 0);

            assertEquals(0, stats.getQuizResults(user.id()).get(3));
        }

        @Test
        @DisplayName("each call returns a fresh list that can be modified without side effects")
        void returnedListIsIndependent() {
            User user = createAlice();
            stats.setQuizResults(user.id(), 1, 6);

            List<Integer> first = stats.getQuizResults(user.id());
            first.set(0, 999);

            assertEquals(6, stats.getQuizResults(user.id()).get(0));
        }
    }

    /* ---------- overwrite ---------- */

    @Nested
    @DisplayName("overwriting")
    class Overwrite {

        @Test
        @DisplayName("saving the same quiz again replaces the old score")
        void replacesScore() {
            User user = createAlice();

            stats.setQuizResults(user.id(), 2, 4);
            stats.setQuizResults(user.id(), 2, 9);

            assertEquals(9, stats.getQuizResults(user.id()).get(1));
        }

        @Test
        @DisplayName("overwriting does not create a second row")
        void noDuplicateRows() throws SQLException {
            User user = createAlice();

            stats.setQuizResults(user.id(), 2, 4);
            stats.setQuizResults(user.id(), 2, 9);
            stats.setQuizResults(user.id(), 2, 1);

            assertEquals(1, count("quiz_results"));
        }

        @Test
        @DisplayName("overwriting one quiz leaves the others untouched")
        void otherQuizzesUntouched() {
            User user = createAlice();
            stats.setQuizResults(user.id(), 1, 3);
            stats.setQuizResults(user.id(), 2, 4);

            stats.setQuizResults(user.id(), 2, 10);

            List<Integer> results = stats.getQuizResults(user.id());
            assertAll(
                    () -> assertEquals(3, results.get(0)), () -> assertEquals(10, results.get(1)));
        }
    }

    /* ---------- validation ---------- */

    @Nested
    @DisplayName("input validation")
    class Validation {

        @Test
        @DisplayName("rejects quiz numbers outside 1..20")
        void invalidQuizNumber_throws() {
            User user = createAlice();

            assertAll(
                    () ->
                            assertThrows(
                                    IllegalArgumentException.class,
                                    () -> stats.setQuizResults(user.id(), 0, 5)),
                    () ->
                            assertThrows(
                                    IllegalArgumentException.class,
                                    () -> stats.setQuizResults(user.id(), -1, 5)),
                    () ->
                            assertThrows(
                                    IllegalArgumentException.class,
                                    () -> stats.setQuizResults(user.id(), QUIZ_COUNT + 1, 5)),
                    () ->
                            assertThrows(
                                    IllegalArgumentException.class,
                                    () -> stats.setQuizResults(user.id(), Integer.MAX_VALUE, 5)));
        }

        @Test
        @DisplayName("rejects a negative score")
        void negativeScore_throws() {
            User user = createAlice();

            assertThrows(
                    IllegalArgumentException.class, () -> stats.setQuizResults(user.id(), 1, -1));
        }

        @Test
        @DisplayName("a rejected score keeps the old value")
        void negativeScore_keepsOldValue() {
            User user = createAlice();
            stats.setQuizResults(user.id(), 1, 7);

            assertThrows(
                    IllegalArgumentException.class, () -> stats.setQuizResults(user.id(), 1, -5));

            assertEquals(7, stats.getQuizResults(user.id()).get(0));
        }

        @Test
        @DisplayName("rejected input writes nothing to the database")
        void invalidInput_writesNothing() throws SQLException {
            User user = createAlice();

            assertThrows(
                    IllegalArgumentException.class, () -> stats.setQuizResults(user.id(), 0, 5));
            assertThrows(
                    IllegalArgumentException.class,
                    () -> stats.setQuizResults(user.id(), QUIZ_COUNT + 1, 5));
            assertThrows(
                    IllegalArgumentException.class, () -> stats.setQuizResults(user.id(), 1, -1));

            assertEquals(0, count("quiz_results"));
        }

        @Test
        @DisplayName("throws for a user id that does not exist and writes nothing")
        void unknownUser_throws() throws SQLException {
            assertThrows(IllegalStateException.class, () -> stats.setQuizResults(9999L, 1, 5));

            assertEquals(0, count("quiz_results"));
        }
    }

    /* ---------- independence ---------- */

    @Nested
    @DisplayName("independence")
    class Independence {

        @Test
        @DisplayName("results belong to one user and do not leak to others")
        void resultsArePerUser() {
            User alice = createAlice();
            User bob = createUser("bob", "bob@example.com");

            stats.setQuizResults(alice.id(), 1, 9);
            stats.setQuizResults(bob.id(), 1, 2);
            stats.setQuizResults(bob.id(), 5, 6);

            List<Integer> aliceResults = stats.getQuizResults(alice.id());
            List<Integer> bobResults = stats.getQuizResults(bob.id());
            assertAll(
                    () -> assertEquals(9, aliceResults.get(0)),
                    () -> assertNull(aliceResults.get(4)),
                    () -> assertEquals(2, bobResults.get(0)),
                    () -> assertEquals(6, bobResults.get(4)));
        }

        @Test
        @DisplayName("two users can both have a result for the same quiz")
        void sameQuizTwoUsers() throws SQLException {
            User alice = createAlice();
            User bob = createUser("bob", "bob@example.com");

            stats.setQuizResults(alice.id(), 3, 5);
            stats.setQuizResults(bob.id(), 3, 8);

            assertEquals(2, count("quiz_results"));
        }

        @Test
        @DisplayName("saving quiz results does not change quizzes_completed or accuracy")
        void doesNotTouchStatsColumns() {
            User user = createAlice();
            stats.setQuizzesCompleted(user.id(), 4);
            stats.setAccuracy(user.id(), 0.75);

            stats.setQuizResults(user.id(), 1, 10);
            stats.setQuizResults(user.id(), 2, 8);

            assertAll(
                    () -> assertEquals(4, stats.getQuizzesCompleted(user.id())),
                    () -> assertEquals(0.75, stats.getAccuracy(user.id()), DELTA));
        }

        @Test
        @DisplayName("updating quizzes_completed or accuracy does not change quiz results")
        void statsColumnsDoNotTouchResults() {
            User user = createAlice();
            stats.setQuizResults(user.id(), 1, 10);

            stats.setQuizzesCompleted(user.id(), 6);
            stats.setAccuracy(user.id(), 0.5);

            assertEquals(10, stats.getQuizResults(user.id()).get(0));
        }
    }

    /* ---------- database constraints ---------- */

    @Nested
    @DisplayName("table constraints")
    class Constraints {

        @Test
        @DisplayName("the database itself rejects a quiz number outside 1..20")
        void checkQuizNumber() {
            User user = createAlice();

            assertAll(
                    () ->
                            assertThrows(
                                    SQLException.class,
                                    () ->
                                            executeRaw(
                                                    "INSERT INTO quiz_results VALUES ("
                                                            + user.id()
                                                            + ", 0, 5)")),
                    () ->
                            assertThrows(
                                    SQLException.class,
                                    () ->
                                            executeRaw(
                                                    "INSERT INTO quiz_results VALUES ("
                                                            + user.id()
                                                            + ", 21, 5)")));
        }

        @Test
        @DisplayName("the database itself rejects a negative score")
        void checkScore() {
            User user = createAlice();

            assertThrows(
                    SQLException.class,
                    () -> executeRaw("INSERT INTO quiz_results VALUES (" + user.id() + ", 1, -1)"));
        }

        @Test
        @DisplayName("the database itself rejects a second row for the same user and quiz")
        void primaryKey() throws SQLException {
            User user = createAlice();
            executeRaw("INSERT INTO quiz_results VALUES (" + user.id() + ", 1, 5)");

            assertThrows(
                    SQLException.class,
                    () -> executeRaw("INSERT INTO quiz_results VALUES (" + user.id() + ", 1, 6)"));
        }

        @Test
        @DisplayName("the database itself rejects a result for a user that does not exist")
        void foreignKey() {
            assertThrows(
                    SQLException.class,
                    () -> executeRaw("INSERT INTO quiz_results VALUES (9999, 1, 5)"));
        }
    }

    /* ---------- persistence and deletion ---------- */

    @Nested
    @DisplayName("lifecycle")
    class Lifecycle {

        @Test
        @DisplayName("results persist across repository instances on the same file")
        void persistAcrossInstances() {
            User user = createAlice();
            stats.setQuizResults(user.id(), 1, 7);
            stats.setQuizResults(user.id(), 20, 3);

            IStatsRepository reopened =
                    new SQLiteStatsRepository(new SQLiteDatabase(dbFile.toString()));

            List<Integer> results = reopened.getQuizResults(user.id());
            assertAll(
                    () -> assertEquals(7, results.get(0)),
                    () -> assertEquals(3, results.get(QUIZ_COUNT - 1)));
        }

        @Test
        @DisplayName("deleting a user cascades to their quiz results")
        void deleteUser_removesResults() throws SQLException {
            User user = createAlice();
            stats.setQuizResults(user.id(), 1, 7);
            stats.setQuizResults(user.id(), 2, 8);

            assertTrue(users.deleteById(user.id()));

            assertEquals(0, count("quiz_results"));
        }

        @Test
        @DisplayName("deleting one user keeps the quiz results of the others")
        void deleteUser_keepsOtherUsersResults() throws SQLException {
            User alice = createAlice();
            User bob = createUser("bob", "bob@example.com");
            stats.setQuizResults(alice.id(), 1, 7);
            stats.setQuizResults(bob.id(), 1, 4);
            stats.setQuizResults(bob.id(), 2, 6);

            users.deleteById(alice.id());

            List<Integer> bobResults = stats.getQuizResults(bob.id());
            assertAll(
                    () -> assertEquals(2, count("quiz_results")),
                    () -> assertEquals(4, bobResults.get(0)),
                    () -> assertEquals(6, bobResults.get(1)));
        }

        @Test
        @DisplayName("after a user is deleted, reading their results returns 20 nulls")
        void deleteUser_resultsAreNull() {
            User user = createAlice();
            stats.setQuizResults(user.id(), 1, 7);

            users.deleteById(user.id());

            List<Integer> results = stats.getQuizResults(user.id());
            assertAll(
                    () -> assertEquals(QUIZ_COUNT, results.size()),
                    () -> assertTrue(results.stream().allMatch(r -> r == null)));
        }
    }
}
