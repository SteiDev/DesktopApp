package org.ssd.project.logic;

public final class Theory {

    static final String[] NOTE_NAMES = {
        "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    };

    static final String[] INTERVAL_NAMES = {
        "Minor 2nd", "Major 2nd", "Minor 3rd", "Major 3rd", "Perfect 4th", "Tritone",
        "Perfect 5th", "Minor 6th", "Major 6th", "Minor 7th", "Major 7th", "Octave"
    };

    static final String[] TRIAD_NAMES = {"Major", "Minor", "Diminished", "Augmented"};
    static final int[][] TRIADS = {{0, 4, 7}, {0, 3, 7}, {0, 3, 6}, {0, 4, 8}};

    static final String[] SEVENTH_NAMES = {
        "Major 7th", "Dominant 7th", "Minor 7th", "Half-diminished 7th", "Diminished 7th"
    };
    static final int[][] SEVENTHS = {
        {0, 4, 7, 11}, {0, 4, 7, 10}, {0, 3, 7, 10}, {0, 3, 6, 10}, {0, 3, 6, 9}
    };

    static final String[] MODE_NAMES = {
        "Major (Ionian)",
        "Dorian",
        "Phrygian",
        "Lydian",
        "Mixolydian",
        "Natural minor (Aeolian)",
        "Locrian",
        "Harmonic minor"
    };
    static final int[][] MODES = {
        {0, 2, 4, 5, 7, 9, 11},
        {0, 2, 3, 5, 7, 9, 10},
        {0, 1, 3, 5, 7, 8, 10},
        {0, 2, 4, 6, 7, 9, 11},
        {0, 2, 4, 5, 7, 9, 10},
        {0, 2, 3, 5, 7, 8, 10},
        {0, 1, 3, 5, 6, 8, 10},
        {0, 2, 3, 5, 7, 8, 11}
    };

    private Theory() {}

    public static String pitchClass(int midi) {
        return NOTE_NAMES[midi % 12];
    }

    public static String noteName(int midi) {
        return NOTE_NAMES[midi % 12] + (midi / 12 - 1);
    }
}
