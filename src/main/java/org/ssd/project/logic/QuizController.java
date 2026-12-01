package org.ssd.project.logic;

import java.time.format.DateTimeFormatter;
import java.util.List;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** The "Review Past Quizzes & Stats" screen. Quizzes themselves are in ExercisesController. */
public class QuizController {

    @FXML private Label summaryLabel;
    @FXML private VBox resultsBox;
    @FXML private Button startBtn;
    @FXML private HBox backButton;

    private static final String BUTTON_STYLE =
            "-fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 20px; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand; -fx-padding: 12px 24px; -fx-background-color: #4b4459; -fx-text-fill: #bfa1db;";
    private static final String TEXT_STYLE =
            "-fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 20px; -fx-text-fill: #bfa1db;";

    @FXML
    public void initialize() {
        startBtn.setStyle(BUTTON_STYLE);
        startBtn.setOnAction(
                e -> ScreenManager.switchTo(ResourcePaths.FXML_EXERCISES, "SoundLab - Exercises"));
        backButton.setOnMouseClicked(
                e -> {
                    MainMenuController.openOnExercises();
                    ScreenManager.switchTo(ResourcePaths.FXML_MAIN_MENU, "SoundLab - Exercises");
                });
        showResults();
    }

    private void showResults() {
        List<QuizResultStore.Result> results = QuizResultStore.all();
        if (results.isEmpty()) {
            summaryLabel.setText("No finished quizzes yet.");
            return;
        }
        summaryLabel.setText(
                "Quizzes completed: "
                        + results.size()
                        + "\nRecommended next: "
                        + QuizResultStore.recommended().title);

        for (QuizTopic topic : QuizTopic.values()) {
            int accuracy = QuizResultStore.accuracyPercent(topic);
            addRow(topic.title + " accuracy: " + (accuracy < 0 ? "not tried" : accuracy + "%"));
        }
        addRow("RECENT QUIZZES");
        DateTimeFormatter format = DateTimeFormatter.ofPattern("dd MMM HH:mm");
        for (int i = results.size() - 1; i >= Math.max(0, results.size() - 5); i--) {
            QuizResultStore.Result r = results.get(i);
            addRow(
                    r.finishedAt().format(format)
                            + "   "
                            + r.topic().title
                            + "   "
                            + r.correct()
                            + " / "
                            + r.total());
        }
    }

    private void addRow(String text) {
        Label row = new Label(text);
        row.setStyle(TEXT_STYLE);
        resultsBox.getChildren().add(row);
    }
}
