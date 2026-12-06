package org.ssd.project.logic;

import java.time.LocalDateTime;
import java.util.Random;

public final class ExerciseSession {

    private final QuizTopic topic;
    private final int length;
    private final Random rnd = new Random();

    private int asked;
    private int correct;
    private boolean answered;
    private boolean finished;
    private Question current;

    public ExerciseSession(QuizTopic topic, int length) {
        this.topic = topic;
        this.length = length;
    }

    public Question next() {
        if (finished || asked >= length) return null;
        current = QuestionFactory.create(topic, rnd);
        answered = false;
        asked++;
        return current;
    }

    public Question current() {
        return current;
    }

    public boolean answer(int choice) {
        if (current == null || answered || finished) return false;
        answered = true;
        boolean right = choice == current.correctIndex();
        if (right) correct++;
        if (asked >= length) {
            finished = true;
            QuizResultStore.save(
                    new QuizResultStore.Result(topic, correct, length, LocalDateTime.now()));
        }
        return right;
    }

    public void play() {
        if (current == null || current.notesToPlay().isEmpty()) return;
        SoundEngine engine = SoundEngine.tryGet();
        if (engine != null) engine.playPhrase(current.notesToPlay(), current.playTogether(), 450);
    }

    public QuizTopic topic() {
        return topic;
    }

    public int questionNumber() {
        return asked;
    }

    public int length() {
        return length;
    }

    public int correctCount() {
        return correct;
    }

    public boolean isFinished() {
        return finished;
    }
}
