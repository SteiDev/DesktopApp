package org.ssd.project.logic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.application.Platform;

public class SynthLeadController {

    @FXML private Label activeNoteLabel;
    @FXML private Label rangeLabel;
    @FXML private StackPane leadKeyboardContainer;
    @FXML private AnchorPane loadingOverlay;

    @FXML private Button synthMenuBtn;
    @FXML private Button quizBtn;
    @FXML private Button dashboardBtn;
    @FXML private Button octDownBtn;
    @FXML private Button octUpBtn;

    @FXML private ToggleButton sawWaveToggle;
    @FXML private ToggleButton squareWaveToggle;
    @FXML private ToggleButton sineWaveToggle;

    @FXML private Slider cutoffSlider;
    @FXML private Slider glideSlider;
    @FXML private Slider volumeSlider;

    @FXML private Button recordBtn;
    @FXML private Button recordingsBtn;
    @FXML private Label recordStatusLabel;

    @FXML private HBox backButton;

    private volatile SoundEngine engine;
    private RecordingControls recording;
    private int baseMidiNote = 48;
    private static final int MIN_BASE_MIDI = 24;
    private static final int MAX_BASE_MIDI = 72;
    private static final int MIN_NOTE = 21;
    private static final int MAX_NOTE = 108;
    private volatile WaveSynth waves;

    private final Map<Integer, Button> keyButtons = new HashMap<>();
    private final Map<String, Integer> heldNotes = new LinkedHashMap<>();

    private Popup synthPopup;
    private Popup currentOpenPopup = null;

    private static final String[] WHITE_NOTES = {"C", "D", "E", "F", "G", "A", "B"};
    private static final int[] WHITE_OFFSETS = {0, 2, 4, 5, 7, 9, 11};
    private static final int[] BLACK_WHITE_INDEX = {0, 1, 3, 4, 5};
    private static final String[] BLACK_NOTES = {"C#", "D#", "F#", "G#", "A#"};
    private static final int[] BLACK_OFFSETS = {1, 3, 6, 8, 10};

    private static final double WHITE_KEY_W = 72.0;
    private static final double WHITE_KEY_H = 210.0;
    private static final double BLACK_KEY_W = 42.0;
    private static final double BLACK_KEY_H = 130.0;

    @FXML
    public void initialize() {
        buildLeadKeyboard(leadKeyboardContainer, baseMidiNote);
        updateRangeLabel();
        if (loadingOverlay != null) {
            loadingOverlay.setVisible(false);
            loadingOverlay.setManaged(false);
        }

        SoundEngine.start().thenAccept(ready -> {
            engine = ready;
            Platform.runLater(this::applyVolume);
        });

        if (volumeSlider != null) {
            volumeSlider.valueProperty().addListener((obs, o, n) -> applyVolume());
        }

        CompletableFuture.runAsync(() -> {
            waves = WaveSynth.tryCreate();
            Platform.runLater(this::applyVolume);
        });

        setupSynthDropdown();
        setupDirectNavButtons();
        setupToggleGroup(sawWaveToggle, squareWaveToggle, sineWaveToggle);
        setupToggleStyling(sawWaveToggle);
        setupToggleStyling(squareWaveToggle);
        setupToggleStyling(sineWaveToggle);

        recording =
                RecordingControls.attach(
                        synthMenuBtn,
                        recordBtn,
                        recordingsBtn,
                        recordStatusLabel,
                        () -> engine,
                        null,
                        null);

        if (activeNoteLabel != null) {
            LaptopKeyboard.bind(
                    activeNoteLabel,
                    new LaptopKeyboard.Listener() {
                        @Override
                        public void keyDown(String sourceId, int offset) {
                            pressLaptopKey(sourceId, offset);
                        }

                        @Override
                        public void keyUp(String sourceId) {
                            releaseNote(sourceId);
                        }

                        @Override
                        public void allUp() {
                            releaseAll();
                        }
                    },
                    () -> {
                        hideOpenPopup();
                        releaseAll();
                        if (recording != null) recording.close();
                        WaveSynth w = waves;
                        waves = null;
                        if (w != null) w.close();
                        SoundEngine current = engine;
                        if (current != null)
                            current.setLiveMute(SoundEngine.Preset.SYNTH_LEAD, false);
                    });
        }

        if (octDownBtn != null) octDownBtn.setOnAction(e -> shiftOctave(-1));
        if (octUpBtn != null) octUpBtn.setOnAction(e -> shiftOctave(1));

        if (backButton != null) {
            backButton.setOnMouseClicked(
                    e -> {
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_MAIN_MENU, "SoundLab - Main Menu");
                    });
        }

        if (synthMenuBtn != null) {
            synthMenuBtn.setStyle(
                    "-fx-background-color: #bfa1db; "
                            + "-fx-text-fill: #2b2633; "
                            + "-fx-font-family: 'Super Mario World Text Box'; "
                            + "-fx-font-size: 16px; "
                            + "-fx-font-weight: bold; "
                            + "-fx-border-color: #2b2633; "
                            + "-fx-border-width: 3px; "
                            + "-fx-cursor: hand;");
        }
    }

    private void applyVolume() {
        if (volumeSlider == null) return;
        int v = (int) volumeSlider.getValue();
        SoundEngine current = engine;
        if (current != null) current.setVolume(SoundEngine.Preset.SYNTH_LEAD, v);
        WaveSynth w = waves;
        if (w != null) w.setVolume(v);
    }

    private void shiftOctave(int deltaOctaves) {
        int nextBase = baseMidiNote + (deltaOctaves * 12);
        if (nextBase < MIN_BASE_MIDI || nextBase > MAX_BASE_MIDI) return;

        releaseAll();

        baseMidiNote = nextBase;
        buildLeadKeyboard(leadKeyboardContainer, baseMidiNote);
        updateRangeLabel();
    }

    private int waveProgram() {
        if (squareWaveToggle != null && squareWaveToggle.isSelected()) return 80;
        if (sineWaveToggle != null && sineWaveToggle.isSelected()) return 78;
        return 81;
    }

    private void updateRangeLabel() {
        if (rangeLabel == null) return;
        int startMidi = Math.max(MIN_NOTE, baseMidiNote);
        int endMidi = Math.min(MAX_NOTE, baseMidiNote + (3 * 12));
        String startName = WHITE_NOTES[0] + ((startMidi / 12) - 1);
        String endName = WHITE_NOTES[0] + ((endMidi / 12) - 1);
        int laptopTop = baseMidiNote + LaptopKeyboard.SPAN;
        String laptopTopName = "E" + ((laptopTop / 12) - 1);
        rangeLabel.setText(
                "POLYPHONIC LEAD KEYBOARD ("
                        + startName
                        + " - "
                        + endName
                        + " : 37 KEYS)"
                        + "   |   LAPTOP KEYS: "
                        + startName
                        + " - "
                        + laptopTopName);
    }

    private void setupDirectNavButtons() {
        if (dashboardBtn != null) {
            dashboardBtn.setOnAction(
                    e -> {
                        hideOpenPopup();
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_DASHBOARD, "SoundLab - Learning Dashboard");
                    });
        }

        if (quizBtn != null) {
            quizBtn.setOnAction(
                    e -> {
                        hideOpenPopup();
                        MainMenuController.openOnExercises();
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_MAIN_MENU, "SoundLab - Exercises");
                    });
        }
    }

    private void setupSynthDropdown() {
        synthPopup =
                createCustomPopup(
                        new String[] {"Acoustic Grand Piano", "Organ", "Synth Lead"},
                        new Runnable[] {
                            () -> {
                                ScreenManager.switchTo(
                                        ResourcePaths.FXML_PIANO,
                                        "SoundLab - Acoustic Grand Piano");
                            },
                            () -> {
                                ScreenManager.switchTo(
                                        ResourcePaths.FXML_ORGAN, "SoundLab - 3-Manual Organ");
                            },
                            () -> {}
                        });
        synthPopup.setAutoHide(false);
        if (synthMenuBtn != null)
            synthMenuBtn.setOnAction(e -> togglePopup(synthPopup, synthMenuBtn));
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

    private void buildLeadKeyboard(StackPane container, int startMidi) {
        if (container == null) return;

        keyButtons.clear();

        HBox whiteRow = new HBox(2.0);
        whiteRow.setAlignment(Pos.CENTER);

        Pane blackOverlay = new Pane();
        blackOverlay.setPickOnBounds(false);

        int octaves = 3;
        int totalWhiteKeys = octaves * 7;

        for (int i = 0; i <= totalWhiteKeys; i++) {
            int oct = i / 7;
            int w = i % 7;
            int octaveStartMidi = startMidi + (oct * 12);
            int octaveNum = (octaveStartMidi / 12) - 1;

            String noteName = WHITE_NOTES[w] + octaveNum;
            int midiNote = octaveStartMidi + WHITE_OFFSETS[w];

            if (i == 21) {
                octaveNum = ((startMidi + (3 * 12)) / 12) - 1;
                noteName = "C" + octaveNum;
                midiNote = startMidi + (3 * 12);
            }

            if (midiNote < MIN_NOTE || midiNote > MAX_NOTE) continue;

            final String finalNoteName = noteName;
            final int finalMidiNote = midiNote;

            Button whiteKey = new Button(noteName);
            whiteKey.setAlignment(Pos.BOTTOM_CENTER);
            whiteKey.setPrefSize(WHITE_KEY_W, WHITE_KEY_H);
            whiteKey.setMinSize(WHITE_KEY_W, WHITE_KEY_H);
            whiteKey.setMaxSize(WHITE_KEY_W, WHITE_KEY_H);
            String idleStyle =
                    "-fx-background-color: #e6dff0; -fx-text-fill: #3b3542; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 13px; -fx-padding: 0 0 14 0; -fx-border-color: #2b2633; -fx-border-width: 2px; -fx-cursor: hand;";
            String activeStyle =
                    "-fx-background-color: #bfa1db; -fx-text-fill: #1a1523; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 13px; -fx-padding: 0 0 14 0; -fx-border-color: #2b2633; -fx-border-width: 2px; -fx-cursor: hand;";
            registerKey(finalNoteName, finalMidiNote, whiteKey, idleStyle, activeStyle);

            whiteRow.getChildren().add(whiteKey);
        }

        for (int oct = 0; oct < octaves; oct++) {
            int octaveStartMidi = startMidi + (oct * 12);
            int octaveNum = (octaveStartMidi / 12) - 1;

            for (int b = 0; b < 5; b++) {
                int whiteIndexInKeyboard = (oct * 7) + BLACK_WHITE_INDEX[b];
                String noteName = BLACK_NOTES[b] + octaveNum;
                int midiNote = octaveStartMidi + BLACK_OFFSETS[b];

                if (midiNote < MIN_NOTE || midiNote > MAX_NOTE) continue;

                final String finalNoteName = noteName;
                final int finalMidiNote = midiNote;

                Button blackKey = new Button(BLACK_NOTES[b]);
                blackKey.setAlignment(Pos.BOTTOM_CENTER);
                blackKey.setPrefSize(BLACK_KEY_W, BLACK_KEY_H);
                blackKey.setMinSize(BLACK_KEY_W, BLACK_KEY_H);
                blackKey.setMaxSize(BLACK_KEY_W, BLACK_KEY_H);
                String idleStyle =
                        "-fx-background-color: #2b2633; -fx-text-fill: #bfa1db; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 11px; -fx-padding: 0 0 10 0; -fx-border-color: #1a1523; -fx-border-width: 2px; -fx-cursor: hand;";
                String activeStyle =
                        "-fx-background-color: #4b4459; -fx-text-fill: white; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 11px; -fx-padding: 0 0 10 0; -fx-border-color: #bfa1db; -fx-border-width: 2px; -fx-cursor: hand;";
                registerKey(finalNoteName, finalMidiNote, blackKey, idleStyle, activeStyle);

                double xPos =
                        (whiteIndexInKeyboard + 1) * (WHITE_KEY_W + 2.0) - (BLACK_KEY_W / 2.0);
                blackKey.setLayoutX(xPos);
                blackKey.setLayoutY(0);

                blackOverlay.getChildren().add(blackKey);
            }
        }

        double totalWrapperWidth = ((totalWhiteKeys + 1) * WHITE_KEY_W) + (totalWhiteKeys * 2.0);
        Pane keyboardWrapper = new Pane();
        keyboardWrapper.setPrefSize(totalWrapperWidth, WHITE_KEY_H);
        keyboardWrapper.setMinSize(totalWrapperWidth, WHITE_KEY_H);
        keyboardWrapper.setMaxSize(totalWrapperWidth, WHITE_KEY_H);
        keyboardWrapper.getChildren().addAll(whiteRow, blackOverlay);

        StackPane.setAlignment(keyboardWrapper, Pos.CENTER);
        container.getChildren().clear();
        container.getChildren().add(keyboardWrapper);
    }

    private void registerKey(
            String noteName, int midiNote, Button key, String idleStyle, String activeStyle) {
        key.getProperties().put("idleStyle", idleStyle);
        key.getProperties().put("activeStyle", activeStyle);
        key.getProperties().put("noteName", noteName);
        key.setStyle(idleStyle);
        keyButtons.put(midiNote, key);

        key.setOnMousePressed(ev -> pressNote("mouse:" + midiNote, midiNote));
        key.setOnMouseReleased(ev -> releaseNote("mouse:" + midiNote));
    }

    private void pressLaptopKey(String sourceId, int offset) {
        pressNote(sourceId, baseMidiNote + offset);
    }

    private void pressNote(String sourceId, int midiNote) {
        if (heldNotes.containsKey(sourceId) || !keyButtons.containsKey(midiNote)) return;

        boolean alreadySounding = heldNotes.containsValue(midiNote);
        heldNotes.put(sourceId, midiNote);

        if (!alreadySounding) {
            int cutoff = cutoffSlider != null ? (int) cutoffSlider.getValue() : 100;
            WaveSynth w = waves;
            if (w != null) {
                w.setWave(waveSelection());
                w.setCutoff(cutoff);
                w.noteOn(midiNote, 110);
            }
            SoundEngine current = engine;
            if (current != null) {
                current.setLiveMute(SoundEngine.Preset.SYNTH_LEAD, w != null);
                current.setProgram(SoundEngine.Preset.SYNTH_LEAD, waveProgram());
                current.noteOn(SoundEngine.Preset.SYNTH_LEAD, midiNote, 110);
            }
            setKeyVisual(midiNote, true);
        }
        updateActiveNoteLabel();
    }

    private void releaseNote(String sourceId) {
        Integer midiNote = heldNotes.remove(sourceId);
        if (midiNote == null) return;

        if (!heldNotes.containsValue(midiNote)) {
            WaveSynth w = waves;
            if (w != null) w.noteOff(midiNote);
            SoundEngine current = engine;
            if (current != null) current.noteOff(SoundEngine.Preset.SYNTH_LEAD, midiNote);
            setKeyVisual(midiNote, false);
        }
        updateActiveNoteLabel();
    }

    private void releaseAll() {
        for (String sourceId : new ArrayList<>(heldNotes.keySet())) {
            releaseNote(sourceId);
        }
    }

    private void updateActiveNoteLabel() {
        if (activeNoteLabel == null) return;
        if (heldNotes.isEmpty()) {
            activeNoteLabel.setText("[ READY ]");
            return;
        }
        StringBuilder names = new StringBuilder();
        heldNotes.values().stream()
                .distinct()
                .sorted()
                .forEach(
                        n -> {
                            Button key = keyButtons.get(n);
                            if (key != null)
                                names.append(" ").append(key.getProperties().get("noteName"));
                        });
        activeNoteLabel.setText("[ LEAD :" + names + " ]");
    }

    private void setKeyVisual(int midiNote, boolean pressed) {
        Button key = keyButtons.get(midiNote);
        if (key != null)
            key.setStyle((String) key.getProperties().get(pressed ? "activeStyle" : "idleStyle"));
    }

    private void setupToggleGroup(ToggleButton... toggles) {
        for (ToggleButton t : toggles) {
            if (t == null) continue;
            t.setOnAction(
                    e -> {
                        for (ToggleButton other : toggles) {
                            if (other != t && other != null) {
                                other.setSelected(false);
                            }
                        }
                        if (!t.isSelected()) {
                            t.setSelected(true);
                        }
                    });
        }
    }

    private void setupToggleStyling(ToggleButton toggle) {
        if (toggle == null) return;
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

    private WaveSynth.Wave waveSelection() {
        if (squareWaveToggle != null && squareWaveToggle.isSelected()) return WaveSynth.Wave.SQUARE;
        if (sineWaveToggle != null && sineWaveToggle.isSelected()) return WaveSynth.Wave.SINE;
        return WaveSynth.Wave.SAW;
    }
}
