package org.ssd.project.logic;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.net.URL;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.Stage;
import org.ssd.project.accounts.AuthService;

public class ScreenManager {
    private static Stage primaryStage;
    private static AuthService authService;

    public static void initialize(Stage stage) {
        initialize(stage, null);
    }

    @SuppressFBWarnings(
            value = "EI_EXPOSE_STATIC_REP2",
            justification = "Stage and AuthService are shared application-wide singletons")
    public static void initialize(Stage stage, AuthService service) {
        primaryStage = stage;
        authService = service;
    }

    @SuppressFBWarnings(
            value = "MS_EXPOSE_REP",
            justification = "AuthService is a shared application service for UI controllers")
    public static AuthService getAuthService() {
        return authService;
    }

    public static void switchTo(String fxmlFileName, String title) {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> switchTo(fxmlFileName, title));
            return;
        }

        if (primaryStage == null) {
            System.err.println("ScreenManager primaryStage is not initialized.");
            return;
        }

        if (!Session.canOpen(fxmlFileName)) {
            if (Session.isGuest()) {
                askGuestToSignIn();
            } else {
                Session.logout();
                switchTo(ResourcePaths.FXML_LOGIN, "SoundLab - Login");
            }
            return;
        }

        try {
            URL resourceUrl = ScreenManager.class.getResource(fxmlFileName);
            if (resourceUrl == null) {
                System.err.println("FXML resource not found on classpath: " + fxmlFileName);
                return;
            }

            Parent root = FXMLLoader.load(resourceUrl);
            if (ResourcePaths.FXML_LOGIN.equals(fxmlFileName)) {
                setUpGuestEntry(root);
            }
            if (primaryStage.getScene() == null) {
                primaryStage.setScene(new Scene(root, 1920, 1080));
            } else {
                primaryStage.getScene().setRoot(root);
            }
            primaryStage.setTitle(title);
            primaryStage.show();
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("Failed to load screen: " + fxmlFileName);
        }
    }

    /** The login screen starts a fresh session; "Enter as Guest" switches to guest mode. */
    private static void setUpGuestEntry(Parent root) {
        Session.logout();

        Node guestOption = root.lookup("#guestOption");
        if (guestOption == null) {
            System.err.println("login.fxml has no element with fx:id=\"guestOption\"");
            return;
        }
        guestOption.setOnMouseClicked(
                e -> {
                    Session.startGuest();
                    switchTo(ResourcePaths.FXML_MAIN_MENU, "SoundLab - Main Menu (Guest)");
                });
    }

    private static void askGuestToSignIn() {
        ButtonType signIn = new ButtonType("Log In / Register", ButtonBar.ButtonData.OK_DONE);
        ButtonType stay = new ButtonType("Stay as Guest", ButtonBar.ButtonData.CANCEL_CLOSE);

        Alert alert =
                new Alert(
                        Alert.AlertType.INFORMATION,
                        "Exercises, results, the dashboard and account settings need an account.",
                        signIn,
                        stay);
        alert.setTitle("Account required");
        alert.setHeaderText(null);
        alert.initOwner(primaryStage);

        if (alert.showAndWait().orElse(stay) == signIn) {
            Session.logout();
            switchTo(ResourcePaths.FXML_LOGIN, "SoundLab - Login");
        }
    }
}
