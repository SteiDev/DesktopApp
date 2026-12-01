package org.ssd.project.logic;

/** The three ear-training topics, used to group saved results. */
public enum QuizTopic {
    NOTES("Notes"),
    INTERVALS("Intervals"),
    CHORDS("Chords");

    public final String title;

    QuizTopic(String title) {
        this.title = title;
    }
}
