package org.ssd.project.logic;

public enum QuizTopic {
    NOTES("Notes", Group.EAR_TRAINING),
    INTERVALS("Intervals", Group.EAR_TRAINING),
    INTERVAL_DIRECTION("Interval direction", Group.EAR_TRAINING),
    CHORDS("Chords", Group.EAR_TRAINING),
    SEVENTH_CHORDS("Seventh chords", Group.EAR_TRAINING),
    CHORDS_ON_PIANO("Chords on the piano", Group.THEORY),
    SCALES_MODES("Scales and modes", Group.THEORY);

    public enum Group {
        EAR_TRAINING("ear training"),
        THEORY("music theory");

        public final String label;

        Group(String label) {
            this.label = label;
        }
    }

    public final String title;
    public final Group group;

    QuizTopic(String title, Group group) {
        this.title = title;
        this.group = group;
    }
}
