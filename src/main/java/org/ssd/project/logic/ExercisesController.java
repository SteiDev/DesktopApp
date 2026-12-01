package org.ssd.project.logic;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javax.sound.midi.MidiChannel;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Synthesizer;

public class ExercisesController {

    @FXML private Button synthMenuBtn;
    @FXML private Button exercisesBtn;
    @FXML private Button dashboardBtn;
    @FXML private HBox backButton;

    @FXML private ToggleButton noteModeToggle;
    @FXML private ToggleButton intervalModeToggle;
    @FXML private ToggleButton chordModeToggle;

    @FXML private Label scoreLabel;
    @FXML private Label questionLabel;
    @FXML private Label promptLabel;
    @FXML private Label feedbackLabel;
    @FXML private Button playBtn;
    @FXML private Button nextBtn;
    @FXML private Button answer1Btn;
    @FXML private Button answer2Btn;
    @FXML private Button answer3Btn;
    @FXML private Button answer4Btn;

    private enum Mode {
        NOTES,
        INTERVALS,
        CHORDS
    }

    private static final int TOTAL_QUESTIONS = 10;
    private static final String[] NOTE_NAMES = {
        "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    };
    private static final String[] INTERVAL_NAMES = {
        "Minor 2nd", "Major 2nd", "Minor 3rd", "Major 3rd", "Perfect 4th", "Tritone",
        "Perfect 5th", "Minor 6th", "Major 6th", "Minor 7th", "Major 7th", "Octave"
    };
    private static final String[] CHORD_NAMES = {"Major", "Minor", "Diminished", "Augmented"};
    private static final int[][] CHORD_INTERVALS = {{0, 4, 7}, {0, 3, 7}, {0, 3, 6}, {0, 4, 8}};

    private final Random random = new Random();
    private final ScheduledExecutorService player =
            Executors.newSingleThreadScheduledExecutor(
                    task -> {
                        Thread thread = new Thread(task);
                        thread.setDaemon(true);
                        return thread;
                    });
    private final List<ScheduledFuture<?>> scheduled = new ArrayList<>();

    private Synthesizer midiSynth;
    private volatile MidiChannel channel;
    private Popup synthPopup;
    private Popup currentOpenPopup = null;
    private Button[] answerButtons;

    private Mode mode = Mode.NOTES;
    private int questionIndex;
    private int correctCount;
    private boolean answered;
    private boolean sessionFinished;
    private int[] currentNotes;
    private String correctAnswer;

    @FXML
    public void initialize() {
        answerButtons = new Button[] {answer1Btn, answer2Btn, answer3Btn, answer4Btn};

        Task<Void> initTask =
                new Task<Void>() {
                    @Override
                    protected Void call() throws Exception {
                        initMidi();
                        return null;
                    }
                };
        initTask.setOnSucceeded(e -> playCurrent());
        new Thread(initTask).start();

        setupSynthDropdown();
        setupDirectNavButtons();
        setupModeToggles();

        for (Button answerButton : answerButtons) {
            answerButton.setOnAction(e -> submitAnswer(answerButton));
        }
        playBtn.setOnAction(e -> playCurrent());
        nextBtn.setOnAction(e -> goNext());

        if (backButton != null) {
            backButton.setOnMouseClicked(
                    e -> {
                        hideOpenPopup();
                        closeMidi();
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_MAIN_MENU, "SoundLab - Main Menu");
                    });
        }

        startSession();
    }

    private void setupModeToggles() {
        ToggleGroup modeGroup = new ToggleGroup();
        for (ToggleButton toggle :
                new ToggleButton[] {noteModeToggle, intervalModeToggle, chordModeToggle}) {
            toggle.setToggleGroup(modeGroup);
            setupToggleStyling(toggle);
        }
        modeGroup
                .selectedToggleProperty()
                .addListener(
                        (obs, oldVal, newVal) -> {
                            if (newVal == null) {
                                if (oldVal != null) oldVal.setSelected(true);
                                return;
                            }
                            if (newVal == intervalModeToggle) {
                                mode = Mode.INTERVALS;
                            } else if (newVal == chordModeToggle) {
                                mode = Mode.CHORDS;
                            } else {
                                mode = Mode.NOTES;
                            }
                            startSession();
                        });
    }

    private void startSession() {
        questionIndex = 0;
        correctCount = 0;
        sessionFinished = false;
        playBtn.setDisable(false);
        generateQuestion();
    }

    private void generateQuestion() {
        answered = false;
        List<String> options;

        if (mode == Mode.INTERVALS) {
            int semitones = 1 + random.nextInt(12);
            int root = 55 + random.nextInt(13);
            currentNotes = new int[] {root, root + semitones};
            correctAnswer = INTERVAL_NAMES[semitones - 1];
            options = buildOptions(INTERVAL_NAMES, correctAnswer);
            promptLabel.setText("WHICH INTERVAL DO YOU HEAR?");
        } else if (mode == Mode.CHORDS) {
            int quality = random.nextInt(CHORD_NAMES.length);
            int root = 48 + random.nextInt(12);
            currentNotes = new int[CHORD_INTERVALS[quality].length];
            for (int i = 0; i < currentNotes.length; i++) {
                currentNotes[i] = root + CHORD_INTERVALS[quality][i];
            }
            correctAnswer = CHORD_NAMES[quality];
            options = buildOptions(CHORD_NAMES, correctAnswer);
            promptLabel.setText("WHICH CHORD DO YOU HEAR?");
        } else {
            int pitchClass = random.nextInt(12);
            currentNotes = new int[] {48 + (12 * random.nextInt(3)) + pitchClass};
            correctAnswer = NOTE_NAMES[pitchClass];
            options = buildOptions(NOTE_NAMES, correctAnswer);
            promptLabel.setText("WHICH NOTE DO YOU HEAR?");
        }

        for (int i = 0; i < answerButtons.length; i++) {
            answerButtons[i].setText(options.get(i));
            answerButtons[i].setDisable(false);
            styleAnswer(answerButtons[i], "idle");
        }
        questionLabel.setText("QUESTION " + (questionIndex + 1) + " / " + TOTAL_QUESTIONS);
        feedbackLabel.setText("");
        nextBtn.setDisable(true);
        nextBtn.setText("NEXT");
        updateScore();
        playCurrent();
    }

    private List<String> buildOptions(String[] pool, String correct) {
        List<String> others = new ArrayList<>(Arrays.asList(pool));
        others.remove(correct);
        Collections.shuffle(others, random);

        List<String> options = new ArrayList<>();
        options.add(correct);
        options.addAll(others.subList(0, 3));
        Collections.shuffle(options, random);
        return options;
    }

    private void submitAnswer(Button chosen) {
        if (answered) return;
        answered = true;

        boolean correct = chosen.getText().equals(correctAnswer);
        if (correct) correctCount++;

        for (Button answerButton : answerButtons) {
            if (answerButton.getText().equals(correctAnswer)) {
                styleAnswer(answerButton, "correct");
            } else if (answerButton == chosen) {
                styleAnswer(answerButton, "wrong");
            }
        }

        feedbackLabel.setText(
                correct ? "CORRECT!" : "WRONG - IT WAS " + correctAnswer.toUpperCase());
        nextBtn.setDisable(false);
        nextBtn.setText(questionIndex + 1 >= TOTAL_QUESTIONS ? "FINISH" : "NEXT");
        updateScore();
    }

    private void goNext() {
        if (sessionFinished) {
            startSession();
            return;
        }
        if (questionIndex + 1 >= TOTAL_QUESTIONS) {
            finishSession();
            return;
        }
        questionIndex++;
        generateQuestion();
    }

    private void finishSession() {
        sessionFinished = true;
        QuizTopic topic =
                mode == Mode.INTERVALS
                        ? QuizTopic.INTERVALS
                        : mode == Mode.CHORDS ? QuizTopic.CHORDS : QuizTopic.NOTES;
        QuizResultStore.save(
                new QuizResultStore.Result(
                        topic, correctCount, TOTAL_QUESTIONS, LocalDateTime.now()));
        questionLabel.setText("");
        promptLabel.setText("SESSION COMPLETE");
        feedbackLabel.setText(
                String.format(
                        "FINAL SCORE: %d / %d  (%.0f%%)",
                        correctCount, TOTAL_QUESTIONS, 100.0 * correctCount / TOTAL_QUESTIONS));
        for (Button answerButton : answerButtons) {
            answerButton.setText("");
            answerButton.setDisable(true);
        }
        playBtn.setDisable(true);
        nextBtn.setText("NEW SESSION");
    }

    private void updateScore() {
        int answeredCount = questionIndex + (answered ? 1 : 0);
        if (answeredCount == 0) {
            scoreLabel.setText("SCORE: 0 / 0   ACCURACY: --");
        } else {
            scoreLabel.setText(
                    String.format(
                            "SCORE: %d / %d   ACCURACY: %.0f%%",
                            correctCount, answeredCount, 100.0 * correctCount / answeredCount));
        }
    }

    private void styleAnswer(Button button, String state) {
        String background = "#4b4459";
        String text = "#bfa1db";
        if ("correct".equals(state)) {
            background = "#6fcf97";
            text = "#1a1523";
        } else if ("wrong".equals(state)) {
            background = "#eb5757";
            text = "#1a1523";
        }
        button.setStyle(
                "-fx-background-color: "
                        + background
                        + "; "
                        + "-fx-text-fill: "
                        + text
                        + "; "
                        + "-fx-font-family: 'Super Mario World Text Box'; "
                        + "-fx-font-size: 24px; "
                        + "-fx-border-color: #2b2633; "
                        + "-fx-border-width: 3px; "
                        + "-fx-cursor: hand;");
    }

    private void setupToggleStyling(ToggleButton toggle) {
        Runnable updateStyle =
                () -> {
                    if (toggle.isSelected()) {
                        toggle.setStyle(
                                "-fx-background-color: #bfa1db; -fx-text-fill: #2b2633; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 15px; -fx-font-weight: bold; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand;");
                    } else {
                        toggle.setStyle(
                                "-fx-background-color: #4b4459; -fx-text-fill: #bfa1db; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 15px; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand;");
                    }
                };
        updateStyle.run();
        toggle.selectedProperty().addListener((obs, oldVal, newVal) -> updateStyle.run());
    }

    private void playCurrent() {
        MidiChannel activeChannel = channel;
        if (activeChannel == null || currentNotes == null || player.isShutdown()) return;

        for (ScheduledFuture<?> task : scheduled) {
            task.cancel(false);
        }
        scheduled.clear();
        activeChannel.allNotesOff();

        if (mode == Mode.INTERVALS) {
            schedulePlay(activeChannel, currentNotes[0], 0, 700);
            schedulePlay(activeChannel, currentNotes[1], 800, 900);
        } else {
            for (int note : currentNotes) {
                schedulePlay(activeChannel, note, 0, 1400);
            }
        }
    }

    private void schedulePlay(MidiChannel activeChannel, int note, long delayMs, long lengthMs) {
        scheduled.add(
                player.schedule(
                        () -> activeChannel.noteOn(note, 95), delayMs, TimeUnit.MILLISECONDS));
        scheduled.add(
                player.schedule(
                        () -> activeChannel.noteOff(note),
                        delayMs + lengthMs,
                        TimeUnit.MILLISECONDS));
    }

    private void setupSynthDropdown() {
        synthPopup =
                createCustomPopup(
                        new String[] {"Acoustic Grand Piano", "Organ", "Synth Lead"},
                        new Runnable[] {
                            () -> {
                                closeMidi();
                                ScreenManager.switchTo(
                                        ResourcePaths.FXML_PIANO,
                                        "SoundLab - Acoustic Grand Piano");
                            },
                            () -> {
                                closeMidi();
                                ScreenManager.switchTo(
                                        ResourcePaths.FXML_ORGAN, "SoundLab - 3-Manual Organ");
                            },
                            () -> {
                                closeMidi();
                                ScreenManager.switchTo(
                                        ResourcePaths.FXML_SYNTH_LEAD, "SoundLab - Synth Lead");
                            }
                        });
        synthPopup.setAutoHide(false);

        if (synthMenuBtn != null) {
            synthMenuBtn.setOnAction(e -> togglePopup(synthPopup, synthMenuBtn));
        }
    }

    private void setupDirectNavButtons() {
        if (exercisesBtn != null) {
            exercisesBtn.setOnAction(
                    e -> {
                        hideOpenPopup();
                        closeMidi();
                        MainMenuController.openOnExercises();
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_MAIN_MENU, "SoundLab - Exercises");
                    });
        }

        if (dashboardBtn != null) {
            dashboardBtn.setOnAction(
                    e -> {
                        hideOpenPopup();
                        closeMidi();
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_DASHBOARD, "SoundLab - Learning Dashboard");
                    });
        }
    }

    private void hideOpenPopup() {
        if (currentOpenPopup != null && currentOpenPopup.isShowing()) {
            currentOpenPopup.hide();
        }
        currentOpenPopup = null;
    }

    private Popup createCustomPopup(String[] options, Runnable[] actions) {
        Popup popup = new Popup();
        popup.setAutoHide(true);

        VBox contentBox = new VBox(2.0);
        contentBox.setStyle(
                "-fx-background-color: #3b3542; "
                        + "-fx-border-color: #2b2633; "
                        + "-fx-border-width: 3px; "
                        + "-fx-padding: 6px;");

        for (int i = 0; i < options.length; i++) {
            final String text = options[i];
            final Runnable action = actions[i];

            Label optLabel = new Label(text);
            optLabel.setMaxWidth(Double.MAX_VALUE);

            String idleStyle =
                    "-fx-background-color: #3b3542; "
                            + "-fx-text-fill: #bfa1db; "
                            + "-fx-font-family: 'Super Mario World Text Box'; "
                            + "-fx-font-size: 18px; "
                            + "-fx-padding: 8px 12px; "
                            + "-fx-cursor: hand;";

            String hoverStyle =
                    "-fx-background-color: #bfa1db; "
                            + "-fx-text-fill: #1a1523; "
                            + "-fx-font-family: 'Super Mario World Text Box'; "
                            + "-fx-font-size: 18px; "
                            + "-fx-padding: 8px 12px; "
                            + "-fx-cursor: hand;";

            optLabel.setStyle(idleStyle);
            optLabel.setOnMouseEntered(ev -> optLabel.setStyle(hoverStyle));
            optLabel.setOnMouseExited(ev -> optLabel.setStyle(idleStyle));

            optLabel.setOnMouseClicked(
                    ev -> {
                        popup.hide();
                        currentOpenPopup = null;
                        action.run();
                    });

            contentBox.getChildren().add(optLabel);
        }

        popup.getContent().add(contentBox);
        return popup;
    }

    private void togglePopup(Popup popup, Button owner) {
        if (currentOpenPopup != null && currentOpenPopup.isShowing()) {
            currentOpenPopup.hide();
        }

        if (currentOpenPopup == popup) {
            currentOpenPopup = null;
        } else {
            popup.show(
                    owner,
                    owner.localToScreen(0, owner.getHeight()).getX(),
                    owner.localToScreen(0, owner.getHeight()).getY() + 3);
            currentOpenPopup = popup;
        }
    }

    private void initMidi() {
        try {
            midiSynth = MidiSystem.getSynthesizer();
            midiSynth.open();
            MidiChannel[] channels = midiSynth.getChannels();
            if (channels != null && channels.length > 0) {
                channels[0].programChange(0);
                channel = channels[0];
            }
        } catch (Exception e) {
            System.err.println("MIDI Exercises Synth unavailable: " + e.getMessage());
        }
    }

    private void closeMidi() {
        for (ScheduledFuture<?> task : scheduled) {
            task.cancel(false);
        }
        scheduled.clear();
        player.shutdownNow();
        if (channel != null) {
            channel.allNotesOff();
        }
        if (midiSynth != null && midiSynth.isOpen()) {
            midiSynth.close();
        }
    }
}
