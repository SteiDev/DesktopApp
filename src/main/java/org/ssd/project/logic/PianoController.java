package org.ssd.project.logic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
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
import javafx.scene.control.Slider;
import javafx.application.Platform;

public class PianoController {

    @FXML private Label activeNoteLabel;
    @FXML private StackPane pianoKeyboardContainer;
    @FXML private AnchorPane loadingOverlay;

    @FXML private Button synthMenuBtn;
    @FXML private Button exercisesBtn;
    @FXML private Button dashboardBtn;

    @FXML private ToggleButton sustainPedalToggle;
    @FXML private Slider velocitySlider;
    @FXML private HBox backButton;
    @FXML private Button pcOctDownBtn;
    @FXML private Button pcOctUpBtn;
    @FXML private Label pcRangeLabel;
    @FXML private Slider volumeSlider;

    @FXML private Button recordBtn;
    @FXML private Button recordingsBtn;
    @FXML private Label recordStatusLabel;

    private static final int LOWEST_NOTE = 36;
    private static final int HIGHEST_NOTE = 96;
    private static final int MAX_PC_BASE = 72;

    private static final String ACTION_BUTTON_STYLE =
            "-fx-background-color: #4b4459; -fx-text-fill: #bfa1db; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 16px; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand;";
    private static final String RECORDING_BUTTON_STYLE =
            "-fx-background-color: #c0504d; -fx-text-fill: white; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 16px; -fx-font-weight: bold; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand;";

    private int pcBaseMidi = 48;
    private final Map<Integer, Button> keyButtons = new HashMap<>();
    private final Map<String, Integer> heldNotes = new LinkedHashMap<>();

    private volatile SoundEngine engine;
    private RecordingControls recording;
    private Popup synthPopup;
    private Popup currentOpenPopup = null;

    private static final String[] WHITE_NOTES = {"C", "D", "E", "F", "G", "A", "B"};
    private static final int[] WHITE_OFFSETS = {0, 2, 4, 5, 7, 9, 11};
    private static final int[] BLACK_WHITE_INDEX = {0, 1, 3, 4, 5};
    private static final String[] BLACK_NOTES = {"C#", "D#", "F#", "G#", "A#"};
    private static final int[] BLACK_OFFSETS = {1, 3, 6, 8, 10};

    private static final double WHITE_KEY_W = 45.0;
    private static final double WHITE_KEY_H = 210.0;
    private static final double BLACK_KEY_W = 27.0;
    private static final double BLACK_KEY_H = 130.0;

    @FXML
    public void initialize() {
        buildPianoKeyboard(pianoKeyboardContainer, LOWEST_NOTE);
        updatePcRange();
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

        setupCustomDropdownPopups();
        setupPedalStyling(sustainPedalToggle);
        if (sustainPedalToggle != null) {
            sustainPedalToggle.selectedProperty().addListener((obs, was, isOn) -> applySustain());
        }
        if (pcOctDownBtn != null) pcOctDownBtn.setOnAction(e -> shiftPcOctave(-1));
        if (pcOctUpBtn != null) pcOctUpBtn.setOnAction(e -> shiftPcOctave(1));

        setupRecordingControls();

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
                        hidePopup();
                        releaseAll();
                        if (recording != null) recording.close();
                    });
        }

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
        SoundEngine current = engine;
        if (current != null && volumeSlider != null) {
            current.setVolume(SoundEngine.Preset.PIANO, (int) volumeSlider.getValue());
        }
    }

    private void setupRecordingControls() {
        recording =
                RecordingControls.attach(
                        synthMenuBtn,
                        recordBtn,
                        recordingsBtn,
                        recordStatusLabel,
                        () -> engine,
                        this::applySustain,
                        this::applySustain);
    }

    private void setupCustomDropdownPopups() {
        synthPopup =
                createCustomPopup(
                        new String[] {"Acoustic Grand Piano", "Organ", "Synth Lead"},
                        new Runnable[] {
                            () -> {},
                            () -> {
                                ScreenManager.switchTo(
                                        ResourcePaths.FXML_ORGAN, "SoundLab - 3-Manual Organ");
                            },
                            () -> {
                                ScreenManager.switchTo(
                                        ResourcePaths.FXML_SYNTH_LEAD, "SoundLab - Synth Lead");
                            }
                        });

        synthPopup.setAutoHide(false);

        if (synthMenuBtn != null)
            synthMenuBtn.setOnAction(e -> togglePopup(synthPopup, synthMenuBtn));
        if (dashboardBtn != null) {
            dashboardBtn.setOnAction(
                    e -> {
                        if (currentOpenPopup != null && currentOpenPopup.isShowing()) {
                            currentOpenPopup.hide();
                            currentOpenPopup = null;
                        }
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_DASHBOARD, "SoundLab - Learning Dashboard");
                    });
        }

        if (exercisesBtn != null) {
            exercisesBtn.setOnAction(
                    e -> {
                        if (currentOpenPopup != null && currentOpenPopup.isShowing()) {
                            currentOpenPopup.hide();
                            currentOpenPopup = null;
                        }
                        MainMenuController.openOnExercises();
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_MAIN_MENU, "SoundLab - Exercises");
                    });
        }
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

    private void buildPianoKeyboard(StackPane container, int baseMidiNote) {
        if (container == null) return;

        HBox whiteRow = new HBox(1.0);
        whiteRow.setAlignment(Pos.CENTER);

        Pane blackOverlay = new Pane();
        blackOverlay.setPickOnBounds(false);

        int totalWhiteKeys = 36;
        for (int i = 0; i < totalWhiteKeys; i++) {
            int oct = i / 7;
            int w = i % 7;
            int octaveStartMidi = baseMidiNote + (oct * 12);
            int octaveNum = (octaveStartMidi / 12) - 1;

            String noteName = WHITE_NOTES[w] + octaveNum;
            int midiNote = octaveStartMidi + WHITE_OFFSETS[w];

            if (i == 35) {
                octaveNum = 7;
                noteName = "C7";
                midiNote = baseMidiNote + (5 * 12);
            }

            final String finalNoteName = noteName;
            final int finalMidiNote = midiNote;

            Button whiteKey = new Button(noteName);
            whiteKey.setAlignment(Pos.BOTTOM_CENTER);
            whiteKey.setPrefSize(WHITE_KEY_W, WHITE_KEY_H);
            whiteKey.setMinSize(WHITE_KEY_W, WHITE_KEY_H);
            whiteKey.setMaxSize(WHITE_KEY_W, WHITE_KEY_H);
            String idleStyle =
                    "-fx-background-color: #e6dff0; -fx-text-fill: #3b3542; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 11px; -fx-padding: 0 0 12 0; -fx-border-color: #2b2633; -fx-border-width: 1px; -fx-cursor: hand;";
            String activeStyle =
                    "-fx-background-color: #bfa1db; -fx-text-fill: #1a1523; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 11px; -fx-padding: 0 0 12 0; -fx-border-color: #2b2633; -fx-border-width: 1px; -fx-cursor: hand;";
            registerKey(finalNoteName, finalMidiNote, whiteKey, idleStyle, activeStyle);

            whiteRow.getChildren().add(whiteKey);
        }

        for (int oct = 0; oct < 5; oct++) {
            int octaveStartMidi = baseMidiNote + (oct * 12);
            int octaveNum = (octaveStartMidi / 12) - 1;

            for (int b = 0; b < 5; b++) {
                int whiteIndexInKeyboard = (oct * 7) + BLACK_WHITE_INDEX[b];
                String noteName = BLACK_NOTES[b] + octaveNum;
                int midiNote = octaveStartMidi + BLACK_OFFSETS[b];

                final String finalNoteName = noteName;
                final int finalMidiNote = midiNote;

                Button blackKey = new Button(noteName);
                blackKey.setAlignment(Pos.BOTTOM_CENTER);
                blackKey.setPrefSize(BLACK_KEY_W, BLACK_KEY_H);
                blackKey.setMinSize(BLACK_KEY_W, BLACK_KEY_H);
                blackKey.setMaxSize(BLACK_KEY_W, BLACK_KEY_H);
                String idleStyle =
                        "-fx-background-color: #2b2633; -fx-text-fill: #bfa1db; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 9px; -fx-padding: 0 0 6 0; -fx-border-color: #1a1523; -fx-border-width: 1px; -fx-cursor: hand;";
                String activeStyle =
                        "-fx-background-color: #4b4459; -fx-text-fill: white; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 9px; -fx-padding: 0 0 6 0; -fx-border-color: #bfa1db; -fx-border-width: 1px; -fx-cursor: hand;";
                registerKey(finalNoteName, finalMidiNote, blackKey, idleStyle, activeStyle);

                double xPos =
                        (whiteIndexInKeyboard + 1) * (WHITE_KEY_W + 1.0)
                                - (BLACK_KEY_W / 2.0)
                                - 0.5;
                blackKey.setLayoutX(xPos);
                blackKey.setLayoutY(0);

                blackOverlay.getChildren().add(blackKey);
            }
        }

        double totalKeyboardWidth = (totalWhiteKeys * WHITE_KEY_W) + ((totalWhiteKeys - 1) * 1.0);
        Pane keyboardWrapper = new Pane();
        keyboardWrapper.setPrefSize(totalKeyboardWidth, WHITE_KEY_H);
        keyboardWrapper.setMinSize(totalKeyboardWidth, WHITE_KEY_H);
        keyboardWrapper.setMaxSize(totalKeyboardWidth, WHITE_KEY_H);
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
        keyButtons.put(midiNote, key);
        refreshKey(midiNote);

        key.setOnMousePressed(ev -> pressNote("mouse:" + midiNote, midiNote));
        key.setOnMouseReleased(ev -> releaseNote("mouse:" + midiNote));
    }

    private void refreshKey(int midiNote) {
        Button key = keyButtons.get(midiNote);
        if (key == null) return;

        boolean pressed = heldNotes.containsValue(midiNote);
        String style = (String) key.getProperties().get(pressed ? "activeStyle" : "idleStyle");
        if (midiNote >= pcBaseMidi && midiNote <= pcBaseMidi + LaptopKeyboard.SPAN) {
            style +=
                    " -fx-border-color: #2b2633 #2b2633 #8e5fbf #2b2633; -fx-border-width: 1 1 7 1;";
        }
        key.setStyle(style);
    }

    private void pressLaptopKey(String sourceId, int offset) {
        int midiNote = pcBaseMidi + offset;
        if (midiNote <= HIGHEST_NOTE) pressNote(sourceId, midiNote);
    }

    private void pressNote(String sourceId, int midiNote) {
        if (heldNotes.containsKey(sourceId)) return;

        boolean alreadySounding = heldNotes.containsValue(midiNote);
        heldNotes.put(sourceId, midiNote);

        SoundEngine current = engine;
        if (!alreadySounding && current != null) {
            int velocity = velocitySlider != null ? (int) velocitySlider.getValue() : 95;
            applySustain();
            current.noteOn(SoundEngine.Preset.PIANO, midiNote, velocity);
        }
        refreshKey(midiNote);
        updateActiveNoteLabel();
    }

    private void releaseNote(String sourceId) {
        Integer midiNote = heldNotes.remove(sourceId);
        if (midiNote == null) return;

        SoundEngine current = engine;
        if (!heldNotes.containsValue(midiNote) && current != null) {
            current.noteOff(SoundEngine.Preset.PIANO, midiNote);
        }
        refreshKey(midiNote);
        updateActiveNoteLabel();
    }

    private void releaseAll() {
        for (String sourceId : new ArrayList<>(heldNotes.keySet())) {
            releaseNote(sourceId);
        }
    }

    private void applySustain() {
        SoundEngine current = engine;
        if (current != null) {
            boolean on = sustainPedalToggle != null && sustainPedalToggle.isSelected();
            current.controlChange(SoundEngine.Preset.PIANO, 64, on ? 127 : 0);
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
        activeNoteLabel.setText("[ PIANO :" + names + " ]");
    }

    private void shiftPcOctave(int deltaOctaves) {
        int nextBase = pcBaseMidi + (deltaOctaves * 12);
        if (nextBase < LOWEST_NOTE || nextBase > MAX_PC_BASE) return;

        releaseAll();
        pcBaseMidi = nextBase;
        updatePcRange();
    }

    private void updatePcRange() {
        keyButtons.keySet().forEach(this::refreshKey);
        if (pcRangeLabel == null) return;

        int top = Math.min(HIGHEST_NOTE, pcBaseMidi + LaptopKeyboard.SPAN);
        String[] names = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
        pcRangeLabel.setText(
                "C" + (pcBaseMidi / 12 - 1) + " - " + names[top % 12] + (top / 12 - 1));
    }

    private void hidePopup() {
        if (currentOpenPopup != null) currentOpenPopup.hide();
        currentOpenPopup = null;
    }

    private void setupPedalStyling(ToggleButton toggle) {
        if (toggle == null) return;
        Runnable updateStyle =
                () -> {
                    if (toggle.isSelected()) {
                        toggle.setStyle(
                                "-fx-background-color: #bfa1db; -fx-text-fill: #2b2633; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 16px; -fx-font-weight: bold; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand;");
                    } else {
                        toggle.setStyle(
                                "-fx-background-color: #4b4459; -fx-text-fill: #bfa1db; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 16px; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand;");
                    }
                };
        updateStyle.run();
        toggle.selectedProperty().addListener((obs, oldVal, newVal) -> updateStyle.run());
    }
}
