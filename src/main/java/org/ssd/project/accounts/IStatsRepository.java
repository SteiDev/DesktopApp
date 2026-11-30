package org.ssd.project.accounts;

import java.util.List;

/** Stores and fetches per-user quiz statistics. */
public interface IStatsRepository {
    /* Do not forget to also change the quiz count in SQLiteDatabase if this is changed */
    int QUIZ_COUNT = 20;

    /**
     * Saves the score of one quiz (1..20) for a user, replacing any previous score for that quiz.
     *
     * @throws IllegalArgumentException if quizNumber is outside 1..20 or score is negative
     * @throws IllegalStateException if the user does not exist or the database fails
     */
    void setQuizResults(long userId, int quizNumber, int score);

    /**
     * Returns a list of size {@link #QUIZ_COUNT}: index 0 is quiz 1, index 19 is quiz 20. An entry
     * is null if the user has not completed that quiz yet.
     */
    List<Integer> getQuizResults(long userId);

    void setQuizzesCompleted(long userId, int quizzesCompleted);

    int getQuizzesCompleted(long userId);

    void setAccuracy(long userId, double accuracy);

    double getAccuracy(long userId);
}
