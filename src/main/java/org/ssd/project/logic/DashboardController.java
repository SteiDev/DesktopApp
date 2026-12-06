package org.ssd.project.logic;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;

public class DashboardController {

    @FXML private Label quizzesCompletedLabel;
    @FXML private Label accuracyLabel;
    @FXML private Label recommendationLabel;
    @FXML private HBox backButton;

    @FXML private Button synthMenuBtn;
    @FXML private Button exercisesBtn;
    @FXML private Button dashboardBtn;

    private Popup synthPopup;
    private Popup currentOpenPopup = null;

    @FXML
    public void initialize() {
        List<QuizResultStore.Result> results = QuizResultStore.all();
        int overall = QuizResultStore.overallAccuracyPercent();
        List<AdviceEngine.Advice> advice = AdviceEngine.advise(results);

        if (quizzesCompletedLabel != null) {
            quizzesCompletedLabel.setText(
                    "Quizzes Completed: " + QuizResultStore.quizzesCompleted());
        }

        if (accuracyLabel != null) {
            accuracyLabel.setText(
                    overall < 0
                            ? "Answer Accuracy: no data yet"
                            : "Answer Accuracy: " + overall + "%");
        }

        populateAdvice(results, advice);

        setupSynthDropdownPopup();
        setupDirectNavButtons();

        if (backButton != null) {
            backButton.setOnMouseClicked(
                    event -> {
                        hideOpenPopup();
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_MAIN_MENU, "SoundLab - Main Menu");
                    });
        }
    }

    private void populateAdvice(
            List<QuizResultStore.Result> results, List<AdviceEngine.Advice> advice) {
        if (recommendationLabel == null) return;

        recommendationLabel.setText(AdviceEngine.format(advice, 5));
        recommendationLabel.setWrapText(true);

        if (!(recommendationLabel.getParent() instanceof VBox box)) {
            recommendationLabel.setText(
                    recommendationLabel.getText() + "\n\n" + breakdownText(results));
            return;
        }

        Label heading = recommendationLabel;
        for (Node n : box.getChildren()) {
            if (n instanceof Label l
                    && l != recommendationLabel
                    && l.getText() != null
                    && l.getText().toUpperCase().contains("RECOMMEND")) {
                heading = l;
                break;
            }
        }
        java.util.regex.Matcher m =
                java.util.regex.Pattern.compile("-fx-text-fill:\\s*([^;]+)")
                        .matcher(heading.getStyle());
        String titleFill = m.find() ? m.group(1).trim() : "#bfa1db";
        String base = recommendationLabel.getStyle().replaceAll("-fx-text-fill:[^;]*;?", "");

        VBox breakdownBox = new VBox(4.0);
        breakdownBox.getChildren().addAll(breakdownLabels(results, base, titleFill));

        QuizTopic target = targetTopic(advice);
        Button practise = new Button("PRACTISE NOW: " + target.title.toUpperCase());
        practise.setStyle(
                "-fx-background-color: #bfa1db; -fx-text-fill: #2b2633; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 18px; -fx-font-weight: bold; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-padding: 10px 20px; -fx-cursor: hand;");
        practise.setOnAction(
                e -> {
                    hideOpenPopup();
                    ExercisesController.preselect(target);
                    ScreenManager.switchTo(ResourcePaths.FXML_EXERCISES, "SoundLab - Exercises");
                });

        int index = box.getChildren().indexOf(recommendationLabel);
        box.getChildren().addAll(index + 1, List.of(breakdownBox, practise));
    }

    private List<Label> breakdownLabels(
            List<QuizResultStore.Result> results, String base, String titleFill) {
        Map<QuizTopic, int[]> sums = new EnumMap<>(QuizTopic.class);
        for (QuizResultStore.Result r : results) {
            int[] s = sums.computeIfAbsent(r.topic(), k -> new int[2]);
            s[0] += r.correct();
            s[1] += r.total();
        }

        String titleStyle = base + "; -fx-text-fill: " + titleFill + ";";
        String itemStyle = base + "; -fx-text-fill: white;";

        List<Label> labels = new java.util.ArrayList<>();
        labels.add(styled("ACCURACY BY TOPIC", titleStyle));
        for (QuizTopic.Group group : QuizTopic.Group.values()) {
            Label groupTitle = styled(group.label.toUpperCase(), titleStyle);
            groupTitle.setPadding(new javafx.geometry.Insets(10, 0, 0, 0));
            labels.add(groupTitle);
            for (QuizTopic topic : QuizTopic.values()) {
                if (topic.group != group) continue;
                int[] s = sums.get(topic);
                String value =
                        (s == null || s[1] == 0)
                                ? "not tried"
                                : Math.round(100.0 * s[0] / s[1]) + "% (" + s[0] + "/" + s[1] + ")";
                labels.add(styled("- " + topic.title + ": " + value, itemStyle));
            }
        }
        return labels;
    }

    private Label styled(String text, String style) {
        Label label = new Label(text);
        label.setStyle(style);
        label.setWrapText(true);
        return label;
    }

    private String breakdownText(List<QuizResultStore.Result> results) {
        StringBuilder text = new StringBuilder();
        for (Label l : breakdownLabels(results, "", "white")) {
            if (text.length() > 0) text.append("\n");
            text.append(l.getText());
        }
        return text.toString();
    }

    private QuizTopic targetTopic(List<AdviceEngine.Advice> advice) {
        for (AdviceEngine.Advice a : advice) {
            if (a.topic() != null && a.severity() == AdviceEngine.Advice.Severity.PRACTICE) {
                return a.topic();
            }
        }
        for (AdviceEngine.Advice a : advice) {
            if (a.topic() != null && a.severity() == AdviceEngine.Advice.Severity.TRY) {
                return a.topic();
            }
        }
        return QuizResultStore.recommended();
    }

    private String buildBreakdown(List<QuizResultStore.Result> results) {
        Map<QuizTopic, int[]> sums = new EnumMap<>(QuizTopic.class);
        for (QuizResultStore.Result r : results) {
            int[] s = sums.computeIfAbsent(r.topic(), k -> new int[2]);
            s[0] += r.correct();
            s[1] += r.total();
        }

        StringBuilder text = new StringBuilder("ACCURACY BY TOPIC");
        for (QuizTopic.Group group : QuizTopic.Group.values()) {
            text.append("\n\n").append(group.label.toUpperCase());
            for (QuizTopic topic : QuizTopic.values()) {
                if (topic.group != group) continue;
                int[] s = sums.get(topic);
                text.append("\n- ").append(topic.title).append(": ");
                if (s == null || s[1] == 0) {
                    text.append("not tried");
                } else {
                    text.append(Math.round(100.0 * s[0] / s[1]))
                            .append("% (")
                            .append(s[0])
                            .append("/")
                            .append(s[1])
                            .append(")");
                }
            }
        }
        return text.toString();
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

    private void setupSynthDropdownPopup() {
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
}
