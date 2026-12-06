package org.ssd.project.logic;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Popup;

public class ExercisesController {

    @FXML private Button synthMenuBtn;
    @FXML private Button exercisesBtn;
    @FXML private Button dashboardBtn;
    @FXML private HBox backButton;

    @FXML private ToggleButton noteModeToggle;
    @FXML private ToggleButton intervalModeToggle;
    @FXML private ToggleButton directionModeToggle;
    @FXML private ToggleButton chordModeToggle;
    @FXML private ToggleButton seventhModeToggle;
    @FXML private ToggleButton pianoModeToggle;
    @FXML private ToggleButton scaleModeToggle;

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

    @FXML private HBox pianoKeysBox;

    private static final int TOTAL_QUESTIONS = 10;

    private static final String WHITE_KEY_STYLE =
            "-fx-background-color: #e6dff0; -fx-border-color: #2b2633; -fx-border-width: 2px;";
    private static final String BLACK_KEY_STYLE =
            "-fx-background-color: #2b2633; -fx-border-color: #1a1523; -fx-border-width: 2px;";
    private static final String LIT_KEY_STYLE =
            "-fx-background-color: #bfa1db; -fx-border-color: #6a3fa0; -fx-border-width: 3px;";

    private final Map<ToggleButton, QuizTopic> topicByToggle = new LinkedHashMap<>();
    private QuizTopic selectedTopic = QuizTopic.NOTES;

    private Button[] answerButtons;
    private ExerciseSession session;
    private Question currentQuestion;

    private Popup synthPopup;
    private Popup currentOpenPopup;

    private static QuizTopic pendingTopic;

    public static void preselect(QuizTopic topic) {
        pendingTopic = topic;
    }

    @FXML
    public void initialize() {
        answerButtons = new Button[] {answer1Btn, answer2Btn, answer3Btn, answer4Btn};

        setupSynthDropdown();
        setupDirectNavButtons();
        setupModeToggles();

        for (int i = 0; i < answerButtons.length; i++) {
            final int choice = i;
            answerButtons[i].setOnAction(e -> submitAnswer(choice));
        }

        playBtn.setOnAction(
                e -> {
                    if (session != null && currentQuestion != null && !session.isFinished()) {
                        session.play();
                    }
                });

        nextBtn.setOnAction(e -> goNext());

        if (backButton != null) {
            backButton.setOnMouseClicked(
                    e -> {
                        hideOpenPopup();
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_MAIN_MENU, "SoundLab - Main Menu");
                    });
        }

        startSession();
    }

    private void startSession() {
        session = new ExerciseSession(selectedTopic, TOTAL_QUESTIONS);
        currentQuestion = null;

        playBtn.setDisable(false);
        nextBtn.setDisable(true);
        nextBtn.setText("NEXT");

        showNextQuestion();
    }

    private void showNextQuestion() {
        currentQuestion = session.next();

        if (currentQuestion == null) {
            showSummary(session.correctCount(), session.length());
            return;
        }

        resetAnswerButtons();

        promptLabel.setText(currentQuestion.prompt());
        questionLabel.setText("QUESTION " + session.questionNumber() + " / " + session.length());

        List<String> options = currentQuestion.options();
        for (int i = 0; i < answerButtons.length; i++) {
            if (i < options.size()) {
                answerButtons[i].setText(options.get(i));
                answerButtons[i].setDisable(false);
                styleAnswer(answerButtons[i], "idle");
            } else {
                answerButtons[i].setText("");
                answerButtons[i].setDisable(true);
            }
        }

        feedbackLabel.setText("");
        nextBtn.setDisable(true);
        nextBtn.setText("NEXT");

        updateScore();
        highlightPianoKeys(currentQuestion);
        session.play();
    }

    private void resetAnswerButtons() {
        for (Button button : answerButtons) {
            button.setDisable(false);
            styleAnswer(button, "idle");
        }
    }

    private void submitAnswer(int choice) {
        if (session == null || currentQuestion == null || session.isFinished()) return;
        if (choice >= currentQuestion.options().size()) return;

        boolean correct = session.answer(choice);
        int correctIndex = currentQuestion.correctIndex();
        String correctAnswer = currentQuestion.options().get(correctIndex);

        for (int i = 0; i < answerButtons.length; i++) {
            answerButtons[i].setDisable(true);
            if (i == correctIndex) {
                styleAnswer(answerButtons[i], "correct");
            } else if (i == choice && !correct) {
                styleAnswer(answerButtons[i], "wrong");
            }
        }

        feedbackLabel.setText(
                correct ? "CORRECT!" : "WRONG - IT WAS " + correctAnswer.toUpperCase());

        updateScore();

        if (session.isFinished()) {
            showSummary(session.correctCount(), session.length());
        } else {
            nextBtn.setDisable(false);
            nextBtn.setText("NEXT");
        }
    }

    private void goNext() {
        if (session == null) return;
        if (session.isFinished()) {
            startSession();
            return;
        }
        showNextQuestion();
    }

    private void showSummary(int correct, int total) {
        questionLabel.setText("");
        promptLabel.setText("SESSION COMPLETE");

        feedbackLabel.setText(
                String.format(
                        "FINAL SCORE: %d / %d  (%.0f%%)",
                        correct, total, total == 0 ? 0 : 100.0 * correct / total));

        for (Button button : answerButtons) {
            button.setText("");
            button.setDisable(true);
        }

        if (pianoKeysBox != null) {
            pianoKeysBox.setVisible(false);
            pianoKeysBox.setManaged(false);
        }

        playBtn.setDisable(true);
        nextBtn.setDisable(false);
        nextBtn.setText("NEW SESSION");

        updateScore();
    }

    private void updateScore() {
        if (session == null) {
            scoreLabel.setText("SCORE: 0 / 0   ACCURACY: --");
            return;
        }

        int answeredCount =
                session.isFinished() ? session.length() : Math.max(0, session.questionNumber() - 1);

        if (currentQuestion != null && !session.isFinished() && !nextBtn.isDisabled()) {
            answeredCount++;
        }

        int correct = session.correctCount();

        if (answeredCount == 0) {
            scoreLabel.setText("SCORE: 0 / 0   ACCURACY: --");
        } else {
            scoreLabel.setText(
                    String.format(
                            "SCORE: %d / %d   ACCURACY: %.0f%%",
                            correct, answeredCount, 100.0 * correct / answeredCount));
        }
    }

    private static boolean isBlackKey(int midi) {
        return switch (midi % 12) {
            case 1, 3, 6, 8, 10 -> true;
            default -> false;
        };
    }

    private void buildPianoStrip() {
        if (pianoKeysBox == null) return;
        pianoKeysBox.getChildren().clear();
        for (int midi = 48; midi <= 77; midi++) {
            boolean black = isBlackKey(midi);
            Label key = new Label(black ? "" : Theory.pitchClass(midi));
            key.setUserData(midi);
            key.setAlignment(Pos.BOTTOM_CENTER);
            key.setPrefSize(black ? 26 : 34, black ? 70 : 100);
            key.setMinSize(black ? 26 : 34, black ? 70 : 100);
            key.setStyle(black ? BLACK_KEY_STYLE : WHITE_KEY_STYLE);
            key.setTextFill(Color.web("#3b3542"));
            pianoKeysBox.getChildren().add(key);
        }
        pianoKeysBox.setVisible(false);
        pianoKeysBox.setManaged(false);
    }

    private void highlightPianoKeys(Question question) {
        if (pianoKeysBox == null) return;

        boolean show = question.topic() == QuizTopic.CHORDS_ON_PIANO;
        pianoKeysBox.setVisible(show);
        pianoKeysBox.setManaged(show);
        if (!show) return;

        for (Node node : pianoKeysBox.getChildren()) {
            int midi = (Integer) node.getUserData();
            if (question.highlightKeys().contains(midi)) {
                node.setStyle(LIT_KEY_STYLE);
            } else {
                node.setStyle(isBlackKey(midi) ? BLACK_KEY_STYLE : WHITE_KEY_STYLE);
            }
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

    private void register(ToggleButton toggle, QuizTopic topic) {
        if (toggle != null) topicByToggle.put(toggle, topic);
    }

    private void setupModeToggles() {
        register(noteModeToggle, QuizTopic.NOTES);
        register(intervalModeToggle, QuizTopic.INTERVALS);
        register(directionModeToggle, QuizTopic.INTERVAL_DIRECTION);
        register(chordModeToggle, QuizTopic.CHORDS);
        register(seventhModeToggle, QuizTopic.SEVENTH_CHORDS);
        register(pianoModeToggle, QuizTopic.CHORDS_ON_PIANO);
        register(scaleModeToggle, QuizTopic.SCALES_MODES);

        ToggleGroup modeGroup = new ToggleGroup();
        for (ToggleButton toggle : topicByToggle.keySet()) {
            toggle.setToggleGroup(modeGroup);
            setupToggleStyling(toggle);
        }

        if (pendingTopic != null) {
            selectedTopic = pendingTopic;
            pendingTopic = null;
            for (Map.Entry<ToggleButton, QuizTopic> entry : topicByToggle.entrySet()) {
                if (entry.getValue() == selectedTopic) entry.getKey().setSelected(true);
            }
        }

        modeGroup
                .selectedToggleProperty()
                .addListener(
                        (obs, oldVal, newVal) -> {
                            if (newVal == null) {
                                if (oldVal != null) oldVal.setSelected(true);
                                return;
                            }
                            selectedTopic = topicByToggle.get((ToggleButton) newVal);
                            startSession();
                        });

        buildPianoStrip();
    }

    private void setupToggleStyling(ToggleButton toggle) {
        Runnable updateStyle =
                () -> {
                    if (toggle.isSelected()) {
                        toggle.setStyle(
                                "-fx-background-color: #bfa1db;"
                                        + "-fx-text-fill: #2b2633;"
                                        + "-fx-font-family: 'Super Mario World Text Box';"
                                        + "-fx-font-size: 15px;"
                                        + "-fx-font-weight: bold;"
                                        + "-fx-border-color: #2b2633;"
                                        + "-fx-border-width: 3px;"
                                        + "-fx-cursor: hand;");
                    } else {
                        toggle.setStyle(
                                "-fx-background-color: #4b4459;"
                                        + "-fx-text-fill: #bfa1db;"
                                        + "-fx-font-family: 'Super Mario World Text Box';"
                                        + "-fx-font-size: 15px;"
                                        + "-fx-border-color: #2b2633;"
                                        + "-fx-border-width: 3px;"
                                        + "-fx-cursor: hand;");
                    }
                };

        updateStyle.run();
        toggle.selectedProperty().addListener((obs, oldVal, newVal) -> updateStyle.run());
    }

    private void setupSynthDropdown() {
        synthPopup =
                createCustomPopup(
                        new String[] {"Acoustic Grand Piano", "Organ", "Synth Lead"},
                        new Runnable[] {
                            () ->
                                    ScreenManager.switchTo(
                                            ResourcePaths.FXML_PIANO,
                                            "SoundLab - Acoustic Grand Piano"),
                            () ->
                                    ScreenManager.switchTo(
                                            ResourcePaths.FXML_ORGAN, "SoundLab - 3-Manual Organ"),
                            () ->
                                    ScreenManager.switchTo(
                                            ResourcePaths.FXML_SYNTH_LEAD, "SoundLab - Synth Lead")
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
                        MainMenuController.openOnExercises();
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_MAIN_MENU, "SoundLab - Exercises");
                    });
        }

        if (dashboardBtn != null) {
            dashboardBtn.setOnAction(
                    e -> {
                        hideOpenPopup();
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
                "-fx-background-color: #3b3542;"
                        + "-fx-border-color: #2b2633;"
                        + "-fx-border-width: 3px;"
                        + "-fx-padding: 6px;");

        for (int i = 0; i < options.length; i++) {
            final Runnable action = actions[i];

            Label optLabel = new Label(options[i]);
            optLabel.setMaxWidth(Double.MAX_VALUE);

            String idleStyle =
                    "-fx-background-color: #3b3542;"
                            + "-fx-text-fill: #bfa1db;"
                            + "-fx-font-family: 'Super Mario World Text Box';"
                            + "-fx-font-size: 18px;"
                            + "-fx-padding: 8px 12px;"
                            + "-fx-cursor: hand;";

            String hoverStyle =
                    "-fx-background-color: #bfa1db;"
                            + "-fx-text-fill: #1a1523;"
                            + "-fx-font-family: 'Super Mario World Text Box';"
                            + "-fx-font-size: 18px;"
                            + "-fx-padding: 8px 12px;"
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
}
