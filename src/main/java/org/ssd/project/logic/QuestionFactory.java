package org.ssd.project.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class QuestionFactory {

    private QuestionFactory() {}

    public static Question create(QuizTopic topic, Random rnd) {
        return switch (topic) {
            case NOTES -> note(rnd);
            case INTERVALS -> interval(rnd);
            case INTERVAL_DIRECTION -> direction(rnd);
            case CHORDS -> chord(rnd);
            case SEVENTH_CHORDS -> seventh(rnd);
            case CHORDS_ON_PIANO -> chordOnPiano(rnd);
            case SCALES_MODES -> scaleMode(rnd);
        };
    }

    private static Question note(Random rnd) {
        int midi = 60 + rnd.nextInt(12);
        return build(
                QuizTopic.NOTES,
                "Which note is playing?",
                List.of(midi),
                false,
                Set.of(),
                Theory.pitchClass(midi),
                List.of(Theory.NOTE_NAMES),
                4,
                rnd);
    }

    private static Question interval(Random rnd) {
        int low = 55 + rnd.nextInt(15);
        int semitones = 1 + rnd.nextInt(12);
        return build(
                QuizTopic.INTERVALS,
                "Which interval is playing?",
                List.of(low, low + semitones),
                false,
                Set.of(),
                Theory.INTERVAL_NAMES[semitones - 1],
                List.of(Theory.INTERVAL_NAMES),
                4,
                rnd);
    }

    private static Question direction(Random rnd) {
        boolean up = rnd.nextBoolean();
        int start = 55 + rnd.nextInt(20);
        int semitones = 1 + rnd.nextInt(12);
        List<Integer> notes =
                up ? List.of(start, start + semitones) : List.of(start + semitones, start);
        return build(
                QuizTopic.INTERVAL_DIRECTION,
                "Is the second note higher or lower than the first?",
                notes,
                false,
                Set.of(),
                up ? "Up" : "Down",
                List.of("Up", "Down"),
                2,
                rnd);
    }

    private static Question chord(Random rnd) {
        int root = 48 + rnd.nextInt(12);
        int type = rnd.nextInt(Theory.TRIADS.length);
        return build(
                QuizTopic.CHORDS,
                "Which chord is playing?",
                chordNotes(root, Theory.TRIADS[type]),
                true,
                Set.of(),
                Theory.TRIAD_NAMES[type],
                List.of(Theory.TRIAD_NAMES),
                4,
                rnd);
    }

    private static Question seventh(Random rnd) {
        int root = 48 + rnd.nextInt(12);
        int type = rnd.nextInt(Theory.SEVENTHS.length);
        return build(
                QuizTopic.SEVENTH_CHORDS,
                "Which seventh chord is playing?",
                chordNotes(root, Theory.SEVENTHS[type]),
                true,
                Set.of(),
                Theory.SEVENTH_NAMES[type],
                List.of(Theory.SEVENTH_NAMES),
                4,
                rnd);
    }

    private static Question chordOnPiano(Random rnd) {
        int root = 48 + rnd.nextInt(18);
        int type = rnd.nextInt(Theory.TRIADS.length);
        List<Integer> notes = chordNotes(root, Theory.TRIADS[type]);
        return build(
                QuizTopic.CHORDS_ON_PIANO,
                "Which chord is highlighted? Root: " + Theory.pitchClass(root),
                notes,
                true,
                new HashSet<>(notes),
                Theory.TRIAD_NAMES[type],
                List.of(Theory.TRIAD_NAMES),
                4,
                rnd);
    }

    private static Question scaleMode(Random rnd) {
        int root = 60 + rnd.nextInt(12);
        int mode = rnd.nextInt(Theory.MODES.length);
        List<Integer> notes = new ArrayList<>(chordNotes(root, Theory.MODES[mode]));
        notes.add(root + 12);
        return build(
                QuizTopic.SCALES_MODES,
                "Which scale or mode is this? Starting on " + Theory.pitchClass(root),
                notes,
                false,
                Set.of(),
                Theory.MODE_NAMES[mode],
                List.of(Theory.MODE_NAMES),
                4,
                rnd);
    }

    private static List<Integer> chordNotes(int root, int[] intervals) {
        List<Integer> notes = new ArrayList<>();
        for (int interval : intervals) notes.add(root + interval);
        return notes;
    }

    private static Question build(
            QuizTopic topic,
            String prompt,
            List<Integer> notes,
            boolean together,
            Set<Integer> highlight,
            String correct,
            List<String> pool,
            int count,
            Random rnd) {
        List<String> wrong = new ArrayList<>(pool);
        wrong.remove(correct);
        Collections.shuffle(wrong, rnd);
        List<String> options = new ArrayList<>(wrong.subList(0, Math.min(count - 1, wrong.size())));
        options.add(correct);
        Collections.shuffle(options, rnd);
        return new Question(
                topic,
                prompt,
                List.copyOf(notes),
                together,
                Set.copyOf(highlight),
                List.copyOf(options),
                options.indexOf(correct));
    }
}
