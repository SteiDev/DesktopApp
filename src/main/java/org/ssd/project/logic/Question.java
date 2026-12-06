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
        int correctIndex) {}
