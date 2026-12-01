package org.ssd.project.logic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javax.sound.midi.MidiChannel;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Synthesizer;

public class OrganController {

    @FXML private Label activeNoteLabel;
    @FXML private StackPane swellManualContainer;
    @FXML private StackPane greatManualContainer;
    @FXML private StackPane choirManualContainer;
    @FXML private AnchorPane loadingOverlay;

    @FXML private HBox swellRow;
    @FXML private HBox greatRow;
    @FXML private HBox choirRow;
    @FXML private Label swellRangeLabel;
    @FXML private Label greatRangeLabel;
    @FXML private Label choirRangeLabel;
    @FXML private Button swellOctDownBtn;
    @FXML private Button swellOctUpBtn;
    @FXML private Button greatOctDownBtn;
    @FXML private Button greatOctUpBtn;
    @FXML private Button choirOctDownBtn;
    @FXML private Button choirOctUpBtn;
    @FXML private Button swellKeysBtn;
    @FXML private Button greatKeysBtn;
    @FXML private Button choirKeysBtn;

    @FXML private Button synthMenuBtn;
    @FXML private Button exercisesBtn;
    @FXML private Button dashboardBtn;

    @FXML private ToggleButton swToGtToggle;
    @FXML private ToggleButton chToGtToggle;
    @FXML private ToggleButton tremulantToggle;
    @FXML private ToggleButton principal8Toggle;
    @FXML private ToggleButton octave4Toggle;
    @FXML private ToggleButton mixtureToggle;

    @FXML private HBox backButton;

    private Synthesizer midiSynth;
    private final MidiChannel[] organChannels = new MidiChannel[3];
    private Popup synthPopup;
    private Popup currentOpenPopup = null;

    private static final String[] WHITE_NOTES = {"C", "D", "E", "F", "G", "A", "B"};
    private static final int[] WHITE_OFFSETS = {0, 2, 4, 5, 7, 9, 11};
    private static final int[] BLACK_WHITE_INDEX = {0, 1, 3, 4, 5};
    private static final String[] BLACK_NOTES = {"C#", "D#", "F#", "G#", "A#"};
    private static final int[] BLACK_OFFSETS = {1, 3, 6, 8, 10};

    private static final double WHITE_KEY_W = 102.0;
    private static final double WHITE_KEY_H = 165.0;
    private static final double BLACK_KEY_W = 62.0;
    private static final double BLACK_KEY_H = 102.0;

    private static final int CH_CHOIR = 0;
    private static final int CH_GREAT = 1;
    private static final int CH_SWELL = 2;
    private static final int[] MANUAL_PROGRAMS = {16, 19, 20};

    private static final int MIN_NOTE = 21;
    private static final int MAX_NOTE = 108;
    private static final int MIN_BASE_MIDI = 24;
    private static final int MAX_BASE_MIDI = 84;

    private static final int[] MIXTURE_OFFSETS = {24, 31, 36, 43};
    private static final String[] CHROMATIC_NAMES = {
        "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    };

    private static final List<KeyCode> TOP_ZONE_KEYS =
            Arrays.asList(
                    KeyCode.Q,
                    KeyCode.DIGIT2,
                    KeyCode.W,
                    KeyCode.DIGIT3,
                    KeyCode.E,
                    KeyCode.R,
                    KeyCode.DIGIT5,
                    KeyCode.T,
                    KeyCode.DIGIT6,
                    KeyCode.Y,
                    KeyCode.DIGIT7,
                    KeyCode.U,
                    KeyCode.I,
                    KeyCode.DIGIT9,
                    KeyCode.O,
                    KeyCode.DIGIT0,
                    KeyCode.P);
    private static final List<KeyCode> LOW_ZONE_KEYS =
            Arrays.asList(
                    KeyCode.Z,
                    KeyCode.S,
                    KeyCode.X,
                    KeyCode.D,
                    KeyCode.C,
                    KeyCode.V,
                    KeyCode.G,
                    KeyCode.B,
                    KeyCode.H,
                    KeyCode.N,
                    KeyCode.J,
                    KeyCode.M,
                    KeyCode.COMMA,
                    KeyCode.L,
                    KeyCode.PERIOD,
                    KeyCode.SEMICOLON,
                    KeyCode.SLASH);

    private static final String ROW_IDLE_STYLE =
            "-fx-background-color: #3b3542; -fx-padding: 14px 20px; -fx-border-color: #2b2633; -fx-border-width: 3px;";
    private static final String ROW_ACTIVE_STYLE =
            "-fx-background-color: #3b3542; -fx-padding: 14px 20px; -fx-border-color: #bfa1db; -fx-border-width: 3px;";

    private final Map<String, Integer> manualBase = new HashMap<>();

    // Default pair: Manual 1 (CHOIR) on LOW (ASDF/ZXCV) + Manual 2 (GREAT) on TOP (QWERTY/numbers)
    private String lowOwner = "CHOIR";
    private String topOwner = "GREAT";
    // Active manuals, oldest choice first
    private final Deque<String> activeManuals = new ArrayDeque<>(List.of("CHOIR", "GREAT"));

    private static class HeldKey {
        final String manual;
        final String label;
        final List<int[]> notes = new ArrayList<>();

        HeldKey(String manual, String label) {
            this.manual = manual;
            this.label = label;
        }
    }

    private final Map<String, HeldKey> heldKeys = new LinkedHashMap<>();
    private final int[][] soundingCount = new int[3][128];

    private final Map<String, Button> keyButtons = new HashMap<>();
    private final Map<KeyCode, String> keyboardKeyIds = new HashMap<>();
    private Scene keyScene;
    private EventHandler<KeyEvent> keyPressedHandler;
    private EventHandler<KeyEvent> keyReleasedHandler;

    @FXML
    public void initialize() {
        manualBase.put("SWELL", 72);
        manualBase.put("GREAT", 60);
        manualBase.put("CHOIR", 48);

        Task<Void> initTask =
                new Task<Void>() {
                    @Override
                    protected Void call() throws Exception {
                        initMidi();
                        Platform.runLater(
                                () -> {
                                    buildManual(
                                            swellManualContainer, "SWELL", manualBase.get("SWELL"));
                                    buildManual(
                                            greatManualContainer, "GREAT", manualBase.get("GREAT"));
                                    buildManual(
                                            choirManualContainer, "CHOIR", manualBase.get("CHOIR"));
                                    updateRangeLabel("SWELL");
                                    updateRangeLabel("GREAT");
                                    updateRangeLabel("CHOIR");
                                    refreshKeyBindings();
                                    applyTremulant();
                                });
                        return null;
                    }
                };

        initTask.setOnSucceeded(
                e -> {
                    if (loadingOverlay != null) {
                        loadingOverlay.setVisible(false);
                        loadingOverlay.setManaged(false);
                    }
                });

        new Thread(initTask).start();

        setupSynthDropdown();
        setupDirectNavButtons();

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

        setupStopStyling(swToGtToggle, "'Hack', monospace");
        setupStopStyling(chToGtToggle, "'Hack', monospace");
        setupStopStyling(tremulantToggle, "'Super Mario World Text Box'");
        setupStopStyling(principal8Toggle, "'Super Mario World Text Box'");
        setupStopStyling(octave4Toggle, "'Super Mario World Text Box'");
        setupStopStyling(mixtureToggle, "'Super Mario World Text Box'");

        if (tremulantToggle != null) {
            tremulantToggle
                    .selectedProperty()
                    .addListener((obs, oldVal, newVal) -> applyTremulant());
        }

        if (swellOctDownBtn != null) swellOctDownBtn.setOnAction(e -> shiftOctave("SWELL", -1));
        if (swellOctUpBtn != null) swellOctUpBtn.setOnAction(e -> shiftOctave("SWELL", 1));
        if (greatOctDownBtn != null) greatOctDownBtn.setOnAction(e -> shiftOctave("GREAT", -1));
        if (greatOctUpBtn != null) greatOctUpBtn.setOnAction(e -> shiftOctave("GREAT", 1));
        if (choirOctDownBtn != null) choirOctDownBtn.setOnAction(e -> shiftOctave("CHOIR", -1));
        if (choirOctUpBtn != null) choirOctUpBtn.setOnAction(e -> shiftOctave("CHOIR", 1));

        if (swellKeysBtn != null) swellKeysBtn.setOnAction(e -> toggleManualInTwoHandPair("SWELL"));
        if (greatKeysBtn != null) greatKeysBtn.setOnAction(e -> toggleManualInTwoHandPair("GREAT"));
        if (choirKeysBtn != null) choirKeysBtn.setOnAction(e -> toggleManualInTwoHandPair("CHOIR"));

        if (activeNoteLabel != null) {
            activeNoteLabel
                    .sceneProperty()
                    .addListener(
                            (obs, oldScene, newScene) -> {
                                if (newScene != null) {
                                    attachKeyboard(newScene);
                                } else if (oldScene != null) {
                                    hideOpenPopup();
                                    closeMidi();
                                }
                            });
        }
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

        if (exercisesBtn != null) {
            exercisesBtn.setOnAction(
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
                            () -> {},
                            () -> {
                                ScreenManager.switchTo(
                                        ResourcePaths.FXML_SYNTH_LEAD, "SoundLab - Synth Lead");
                            }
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

    // Two manuals are playable at a time, one per hand. Any pair is allowed.
    // Choosing an OFF manual replaces whichever active one was chosen longest ago.
    // The higher manual of the pair gets TOP (QWERTY/numbers), the other gets LOW (ZXCV/ASDF).
    private void toggleManualInTwoHandPair(String clickedManual) {
        if (activeManuals.contains(clickedManual)) return;

        releaseAll();
        activeManuals.removeFirst();
        activeManuals.addLast(clickedManual);

        String first = activeManuals.getFirst();
        String second = activeManuals.getLast();
        boolean firstIsLower = manualRank(first) < manualRank(second);
        lowOwner = firstIsLower ? first : second;
        topOwner = firstIsLower ? second : first;

        refreshKeyBindings();
    }

    private int manualRank(String manual) {
        if ("CHOIR".equals(manual)) return 1;
        if ("GREAT".equals(manual)) return 2;
        return 3;
    }

    private void refreshKeyBindings() {
        for (String manual : new String[] {"SWELL", "GREAT", "CHOIR"}) {
            boolean isLow = manual.equals(lowOwner);
            boolean isTop = manual.equals(topOwner);

            Button button =
                    "SWELL".equals(manual)
                            ? swellKeysBtn
                            : "CHOIR".equals(manual) ? choirKeysBtn : greatKeysBtn;
            HBox row =
                    "SWELL".equals(manual)
                            ? swellRow
                            : "CHOIR".equals(manual) ? choirRow : greatRow;

            if (button != null) {
                button.setText("KEYS: " + (isTop ? "TOP" : isLow ? "LOW" : "OFF"));
            }
            if (row != null) {
                row.setStyle((isTop || isLow) ? ROW_ACTIVE_STYLE : ROW_IDLE_STYLE);
            }
        }
    }

    private void buildManual(StackPane container, String manualName, int baseMidiNote) {
        if (container == null) return;

        HBox whiteRow = new HBox(2.0);
        Pane blackOverlay = new Pane();
        blackOverlay.setPickOnBounds(false);

        int octaves = 2;
        for (int oct = 0; oct < octaves; oct++) {
            int octaveStartMidi = baseMidiNote + (oct * 12);
            int octaveNum = (octaveStartMidi / 12) - 1;

            for (int w = 0; w < 7; w++) {
                String noteName = WHITE_NOTES[w] + octaveNum;
                int midiNote = octaveStartMidi + WHITE_OFFSETS[w];

                Button whiteKey = new Button(noteName);
                whiteKey.setAlignment(Pos.BOTTOM_CENTER);
                whiteKey.setPrefSize(WHITE_KEY_W, WHITE_KEY_H);
                String idleStyle =
                        "-fx-background-color: #e6dff0; -fx-text-fill: #3b3542; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 13px; -fx-padding: 0 0 10 0; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand;";
                String activeStyle =
                        "-fx-background-color: #bfa1db; -fx-text-fill: #1a1523; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 13px; -fx-padding: 0 0 10 0; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand;";
                whiteKey.setStyle(idleStyle);
                registerKey(manualName, midiNote, whiteKey, idleStyle, activeStyle);

                whiteKey.setOnMousePressed(
                        ev -> {
                            whiteKey.setStyle(activeStyle);
                            triggerManualNote(manualName, noteName, midiNote, true);
                        });
                whiteKey.setOnMouseReleased(
                        ev -> {
                            whiteKey.setStyle(idleStyle);
                            triggerManualNote(manualName, noteName, midiNote, false);
                        });

                whiteRow.getChildren().add(whiteKey);
            }

            for (int b = 0; b < 5; b++) {
                int whiteIndexInKeyboard = (oct * 7) + BLACK_WHITE_INDEX[b];
                String noteName = BLACK_NOTES[b] + octaveNum;
                int midiNote = octaveStartMidi + BLACK_OFFSETS[b];

                Button blackKey = new Button(BLACK_NOTES[b]);
                blackKey.setAlignment(Pos.BOTTOM_CENTER);
                blackKey.setPrefSize(BLACK_KEY_W, BLACK_KEY_H);
                String idleStyle =
                        "-fx-background-color: #2b2633; -fx-text-fill: #bfa1db; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 11px; -fx-padding: 0 0 8 0; -fx-border-color: #1a1523; -fx-border-width: 3px; -fx-cursor: hand;";
                String activeStyle =
                        "-fx-background-color: #4b4459; -fx-text-fill: white; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 11px; -fx-padding: 0 0 8 0; -fx-border-color: #bfa1db; -fx-border-width: 3px; -fx-cursor: hand;";
                blackKey.setStyle(idleStyle);
                registerKey(manualName, midiNote, blackKey, idleStyle, activeStyle);

                double xPos =
                        (whiteIndexInKeyboard + 1) * (WHITE_KEY_W + 2.0)
                                - (BLACK_KEY_W / 2.0)
                                - 1.0;
                blackKey.setLayoutX(xPos);
                blackKey.setLayoutY(0);

                blackKey.setOnMousePressed(
                        ev -> {
                            blackKey.setStyle(activeStyle);
                            triggerManualNote(manualName, noteName, midiNote, true);
                        });
                blackKey.setOnMouseReleased(
                        ev -> {
                            blackKey.setStyle(idleStyle);
                            triggerManualNote(manualName, noteName, midiNote, false);
                        });

                blackOverlay.getChildren().add(blackKey);
            }
        }

        container.getChildren().addAll(whiteRow, blackOverlay);
    }

    private void triggerManualNote(String manual, String noteName, int baseMidi, boolean noteOn) {
        String id = manual + ":" + baseMidi;

        if (!noteOn) {
            stopKey(id);
            return;
        }
        if (heldKeys.containsKey(id)) return;

        List<Integer> channelsToPlay = new ArrayList<>();
        channelsToPlay.add(channelOf(manual));
        if ("GREAT".equals(manual)) {
            if (swToGtToggle != null && swToGtToggle.isSelected()) {
                channelsToPlay.add(CH_SWELL);
            }
            if (chToGtToggle != null && chToGtToggle.isSelected()) {
                channelsToPlay.add(CH_CHOIR);
            }
        }

        HeldKey held = new HeldKey(manual, noteName);
        List<Integer> notesToPlay = notesForStops(baseMidi);
        for (int ch : channelsToPlay) {
            for (int n : notesToPlay) {
                held.notes.add(new int[] {ch, n});
                soundNote(ch, n, true);
            }
        }
        heldKeys.put(id, held);

        setKeyVisual(id, true);
        updateActiveNoteLabel();
    }

    private List<Integer> notesForStops(int baseMidi) {
        List<Integer> notes = new ArrayList<>();

        if (principal8Toggle == null
                || principal8Toggle.isSelected()
                || (!octave4Toggle.isSelected() && !mixtureToggle.isSelected())) {
            notes.add(baseMidi);
        }
        if (octave4Toggle != null && octave4Toggle.isSelected()) {
            notes.add(baseMidi + 12);
        }
        if (mixtureToggle != null && mixtureToggle.isSelected()) {
            for (int offset : MIXTURE_OFFSETS) {
                int n = baseMidi + offset;
                while (n > MAX_NOTE) n -= 12;
                notes.add(n);
            }
        }

        notes.removeIf(n -> n < MIN_NOTE || n > MAX_NOTE);
        return notes;
    }

    private void soundNote(int channelIndex, int note, boolean on) {
        MidiChannel channel = organChannels[channelIndex];
        if (channel == null) return;

        if (on) {
            if (soundingCount[channelIndex][note]++ == 0) {
                channel.noteOn(note, 100);
            }
        } else {
            if (soundingCount[channelIndex][note] > 0 && --soundingCount[channelIndex][note] == 0) {
                channel.noteOff(note);
            }
        }
    }

    private void stopKey(String id) {
        HeldKey held = heldKeys.remove(id);
        if (held == null) return;

        for (int[] s : held.notes) {
            soundNote(s[0], s[1], false);
        }
        setKeyVisual(id, false);
        updateActiveNoteLabel();
    }

    private void releaseManual(String manual) {
        for (String id : new ArrayList<>(heldKeys.keySet())) {
            if (id.startsWith(manual + ":")) stopKey(id);
        }
    }

    private void releaseAll() {
        for (String id : new ArrayList<>(heldKeys.keySet())) {
            stopKey(id);
        }
        keyboardKeyIds.clear();
    }

    private void applyTremulant() {
        boolean on = tremulantToggle != null && tremulantToggle.isSelected();
        for (MidiChannel channel : organChannels) {
            if (channel != null) channel.controlChange(1, on ? 95 : 0);
        }
    }

    private int channelOf(String manual) {
        if ("SWELL".equals(manual)) return CH_SWELL;
        if ("CHOIR".equals(manual)) return CH_CHOIR;
        return CH_GREAT;
    }

    private String noteNameOf(int midi) {
        return CHROMATIC_NAMES[midi % 12] + ((midi / 12) - 1);
    }

    private void registerKey(
            String manual, int midiNote, Button key, String idleStyle, String activeStyle) {
        key.getProperties().put("idleStyle", idleStyle);
        key.getProperties().put("activeStyle", activeStyle);
        keyButtons.put(manual + ":" + midiNote, key);
    }

    private void setKeyVisual(String id, boolean pressed) {
        Button key = keyButtons.get(id);
        if (key == null) return;
        key.setStyle((String) key.getProperties().get(pressed ? "activeStyle" : "idleStyle"));
    }

    private void updateActiveNoteLabel() {
        if (activeNoteLabel == null) return;

        if (heldKeys.isEmpty()) {
            activeNoteLabel.setText("[ READY ]");
        } else if (heldKeys.size() > 6) {
            activeNoteLabel.setText("[ " + heldKeys.size() + " KEYS ]");
        } else {
            StringBuilder text = new StringBuilder();
            for (String manual : new String[] {"SWELL", "GREAT", "CHOIR"}) {
                StringBuilder names = new StringBuilder();
                for (HeldKey held : heldKeys.values()) {
                    if (held.manual.equals(manual)) names.append(" ").append(held.label);
                }
                if (names.length() > 0) {
                    if (text.length() > 0) text.append(" | ");
                    text.append(manual).append(" :").append(names);
                }
            }
            activeNoteLabel.setText("[ " + text + " ]");
        }
    }

    private StackPane containerOf(String manual) {
        if ("SWELL".equals(manual)) return swellManualContainer;
        if ("CHOIR".equals(manual)) return choirManualContainer;
        return greatManualContainer;
    }

    private void updateRangeLabel(String manual) {
        Label label =
                "SWELL".equals(manual)
                        ? swellRangeLabel
                        : "CHOIR".equals(manual) ? choirRangeLabel : greatRangeLabel;
        if (label == null) return;
        int base = manualBase.get(manual);
        label.setText("C" + ((base / 12) - 1) + " - B" + (base / 12));
    }

    private void shiftOctave(String manual, int octaves) {
        int newBase = manualBase.get(manual) + (octaves * 12);
        if (newBase < MIN_BASE_MIDI || newBase > MAX_BASE_MIDI) return;

        releaseManual(manual);
        manualBase.put(manual, newBase);

        keyButtons.keySet().removeIf(id -> id.startsWith(manual + ":"));
        StackPane container = containerOf(manual);
        if (container != null) {
            container.getChildren().clear();
            buildManual(container, manual, newBase);
        }
        updateRangeLabel(manual);
    }

    private void attachKeyboard(Scene scene) {
        detachKeyboard();
        keyScene = scene;

        keyPressedHandler =
                ev -> {
                    if (ev.isControlDown() || ev.isAltDown() || ev.isMetaDown()) return;
                    KeyCode code = ev.getCode();

                    if (code == KeyCode.ESCAPE) {
                        releaseAll();
                        ev.consume();
                        return;
                    }

                    String manual;
                    int offset;
                    int topIndex = TOP_ZONE_KEYS.indexOf(code);
                    int lowIndex = LOW_ZONE_KEYS.indexOf(code);
                    if (topIndex >= 0) {
                        manual = topOwner;
                        offset = topIndex;
                    } else if (lowIndex >= 0) {
                        manual = lowOwner;
                        offset = lowIndex;
                    } else {
                        return;
                    }
                    if (manual == null) return;
                    ev.consume();
                    if (offset > 23) return;
                    if (keyboardKeyIds.containsKey(code)) return;

                    int midi = manualBase.get(manual) + offset;
                    keyboardKeyIds.put(code, manual + ":" + midi);
                    triggerManualNote(manual, noteNameOf(midi), midi, true);
                };

        keyReleasedHandler =
                ev -> {
                    String id = keyboardKeyIds.remove(ev.getCode());
                    if (id == null) return;
                    ev.consume();
                    stopKey(id);
                };

        scene.addEventFilter(KeyEvent.KEY_PRESSED, keyPressedHandler);
        scene.addEventFilter(KeyEvent.KEY_RELEASED, keyReleasedHandler);
    }

    private void detachKeyboard() {
        if (keyScene != null) {
            keyScene.removeEventFilter(KeyEvent.KEY_PRESSED, keyPressedHandler);
            keyScene.removeEventFilter(KeyEvent.KEY_RELEASED, keyReleasedHandler);
            keyScene = null;
        }
    }

    private void setupStopStyling(ToggleButton toggle, String fontFamily) {
        if (toggle == null) return;
        Runnable updateStyle =
                () -> {
                    if (toggle.isSelected()) {
                        toggle.setStyle(
                                "-fx-background-color: #bfa1db; -fx-text-fill: #2b2633; -fx-font-family: "
                                        + fontFamily
                                        + "; -fx-font-size: 15px; -fx-font-weight: bold; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand;");
                    } else {
                        toggle.setStyle(
                                "-fx-background-color: #4b4459; -fx-text-fill: #bfa1db; -fx-font-family: "
                                        + fontFamily
                                        + "; -fx-font-size: 15px; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand;");
                    }
                };
        updateStyle.run();
        toggle.selectedProperty().addListener((obs, oldVal, newVal) -> updateStyle.run());
    }

    private void initMidi() {
        try {
            midiSynth = MidiSystem.getSynthesizer();
            midiSynth.open();
            MidiChannel[] channels = midiSynth.getChannels();
            if (channels != null && channels.length > organChannels.length) {
                for (int i = 0; i < organChannels.length; i++) {
                    organChannels[i] = channels[i];
                    organChannels[i].programChange(MANUAL_PROGRAMS[i]);
                }
            }
        } catch (Exception e) {
            System.err.println("MIDI Synth unavailable: " + e.getMessage());
        }
    }

    private void closeMidi() {
        releaseAll();
        detachKeyboard();
        if (midiSynth != null && midiSynth.isOpen()) {
            midiSynth.close();
        }
    }
}
