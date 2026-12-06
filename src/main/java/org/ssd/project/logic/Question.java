package org.ssd.project.logic;

import java.util.List;
import java.util.Set;

public record Question(
        QuizTopic topic,
        String prompt,
        List<Integer> notesToPlay,
        boolean playTogether,
        Set<Integer> highlightKeys,
        List<String> options,
        int correctIndex) {

    public Question {
        notesToPlay = notesToPlay == null ? List.of() : List.copyOf(notesToPlay);
        highlightKeys = highlightKeys == null ? Set.of() : Set.copyOf(highlightKeys);
        options = options == null ? List.of() : List.copyOf(options);
    }

    @Override
    public List<Integer> notesToPlay() {
        return List.copyOf(notesToPlay);
    }

    @Override
    public Set<Integer> highlightKeys() {
        return Set.copyOf(highlightKeys);
    }

    @Override
    public List<String> options() {
        return List.copyOf(options);
    }
}
