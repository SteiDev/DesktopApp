package org.ssd.project.logic;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;

public class MainMenuController {

    @FXML private Button synthTabBtn;
    @FXML private Button quizTabBtn;
    @FXML private Button dashboardTabBtn;

    @FXML private AnchorPane synthPane;
    @FXML private AnchorPane quizPane;
    @FXML private AnchorPane dashboardPane;

    @FXML private HBox pianoOption;
    @FXML private HBox organOption;
    @FXML private HBox leadOption;

    @FXML private HBox startQuizOption;
    @FXML private HBox reviewQuizOption;

    @FXML private HBox openDashboardOption;

    @FXML private HBox profileButton;
    @FXML private Button logoutButton;

    @FXML private Label usernameLabel;

    private static boolean openExercisesNext = false;

    /** Call before switching to main_menu.fxml to open it on the Exercises tab. */
    public static void openOnExercises() {
        openExercisesNext = true;
    }

    private static boolean consumeOpenExercisesNext() {
        boolean value = openExercisesNext;
        openExercisesNext = false;
        return value;
    }

    @FXML
    public void initialize() {
        if (consumeOpenExercisesNext()) showQuizTab();
        else showSynthTab();

        if (Session.isGuest()) {
            if (usernameLabel != null) usernameLabel.setText("Guest");
            if (logoutButton != null) logoutButton.setText("Log In / Register");
        } else {
            Session.currentUser()
                    .ifPresent(
                            user -> {
                                if (usernameLabel != null) {
                                    usernameLabel.setText(user.username());
                                }
                            });
        }

        if (synthTabBtn != null) {
            synthTabBtn.setOnAction(e -> showSynthTab());
        }
        if (quizTabBtn != null) {
            quizTabBtn.setOnAction(e -> showQuizTab());
        }
        if (dashboardTabBtn != null) {
            dashboardTabBtn.setOnAction(e -> showDashboardTab());
        }

        if (pianoOption != null) {
            pianoOption.setOnMouseClicked(
                    e ->
                            ScreenManager.switchTo(
                                    ResourcePaths.FXML_PIANO, "SoundLab - Acoustic Grand Piano"));
        }
        if (organOption != null) {
            organOption.setOnMouseClicked(
                    e ->
                            ScreenManager.switchTo(
                                    ResourcePaths.FXML_ORGAN, "SoundLab - 3-Manual Organ"));
        }
        if (leadOption != null) {
            leadOption.setOnMouseClicked(
                    e ->
                            ScreenManager.switchTo(
                                    ResourcePaths.FXML_SYNTH_LEAD, "SoundLab - Synth Lead"));
        }

        if (startQuizOption != null) {
            startQuizOption.setOnMouseClicked(
                    e ->
                            ScreenManager.switchTo(
                                    ResourcePaths.FXML_EXERCISES, "SoundLab - Exercises"));
        }
        if (reviewQuizOption != null) {
            reviewQuizOption.setOnMouseClicked(
                    e -> ScreenManager.switchTo(ResourcePaths.FXML_QUIZ, "SoundLab - Exercises"));
        }

        if (openDashboardOption != null) {
            openDashboardOption.setOnMouseClicked(
                    e ->
                            ScreenManager.switchTo(
                                    ResourcePaths.FXML_DASHBOARD, "SoundLab - Learning Dashboard"));
        }

        if (profileButton != null) {
            profileButton.setOnMouseClicked(
                    e ->
                            ScreenManager.switchTo(
                                    ResourcePaths.FXML_ACCOUNT, "SoundLab - User Account"));
        }
        if (logoutButton != null) {
            logoutButton.setOnAction(
                    e -> {
                        Session.logout();
                        ScreenManager.switchTo(ResourcePaths.FXML_LOGIN, "SoundLab - Login");
                    });
        }
    }

    private void showSynthTab() {
        if (synthPane != null) {
            synthPane.setVisible(true);
            synthPane.setManaged(true);
        }
        if (quizPane != null) {
            quizPane.setVisible(false);
            quizPane.setManaged(false);
        }
        if (dashboardPane != null) {
            dashboardPane.setVisible(false);
            dashboardPane.setManaged(false);
        }
        updateActiveTab(synthTabBtn);
    }

    private void showQuizTab() {
        if (synthPane != null) {
            synthPane.setVisible(false);
            synthPane.setManaged(false);
        }
        if (quizPane != null) {
            quizPane.setVisible(true);
            quizPane.setManaged(true);
        }
        if (dashboardPane != null) {
            dashboardPane.setVisible(false);
            dashboardPane.setManaged(false);
        }
        updateActiveTab(quizTabBtn);
    }

    private void showDashboardTab() {
        if (synthPane != null) {
            synthPane.setVisible(false);
            synthPane.setManaged(false);
        }
        if (quizPane != null) {
            quizPane.setVisible(false);
            quizPane.setManaged(false);
        }
        if (dashboardPane != null) {
            dashboardPane.setVisible(true);
            dashboardPane.setManaged(true);
        }
        updateActiveTab(dashboardTabBtn);
    }

    private void updateActiveTab(Button activeBtn) {
        String activeStyle =
                "-fx-background-color: #bfa1db; "
                        + "-fx-text-fill: #2b2633; "
                        + "-fx-font-family: 'Super Mario World Text Box'; "
                        + "-fx-font-size: 28px; "
                        + "-fx-font-weight: bold; "
                        + "-fx-border-color: #2b2633; "
                        + "-fx-border-width: 3px; "
                        + "-fx-cursor: hand; "
                        + "-fx-pref-height: 72px; "
                        + "-fx-padding: 0 45px; "
                        + "-fx-effect: dropshadow(three-pass-box, #1a1523, 0, 0, -3, 3);";

        String inactiveStyle =
                "-fx-background-color: #4b4459; "
                        + "-fx-text-fill: #bfa1db; "
                        + "-fx-font-family: 'Super Mario World Text Box'; "
                        + "-fx-font-size: 28px; "
                        + "-fx-border-color: #2b2633; "
                        + "-fx-border-width: 3px; "
                        + "-fx-cursor: hand; "
                        + "-fx-pref-height: 72px; "
                        + "-fx-padding: 0 45px; "
                        + "-fx-effect: dropshadow(three-pass-box, #1a1523, 0, 0, -3, 3);";

        if (synthTabBtn != null)
            synthTabBtn.setStyle(activeBtn == synthTabBtn ? activeStyle : inactiveStyle);
        if (quizTabBtn != null)
            quizTabBtn.setStyle(activeBtn == quizTabBtn ? activeStyle : inactiveStyle);
        if (dashboardTabBtn != null)
            dashboardTabBtn.setStyle(activeBtn == dashboardTabBtn ? activeStyle : inactiveStyle);
    }
}
