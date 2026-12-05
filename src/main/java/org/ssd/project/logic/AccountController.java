package org.ssd.project.logic;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.ssd.project.accounts.AuthService;
import org.ssd.project.accounts.User;
import org.ssd.project.logic.AuthUiSupport.StatusKind;

public class AccountController {
    private static final Logger log = LoggerFactory.getLogger(AccountController.class);

    @FXML private Label usernameLabel;
    @FXML private Label emailLabel;
    @FXML private Label passwordLabel;
    @FXML private Label statusLabel;
    @FXML private Button changeUsernameButton;
    @FXML private Button changePasswordButton;
    @FXML private Button logoutButton;
    @FXML private Button deleteAccountButton;
    @FXML private Button cancelDeleteButton;
    @FXML private Button confirmDeleteButton;
    @FXML private AnchorPane deleteModal;
    @FXML private Label deleteModalStatusLabel;
    @FXML private HBox backButton;

    @FXML private AnchorPane usernameModal;
    @FXML private TextField newUsernameField;
    @FXML private Label usernameModalStatusLabel;
    @FXML private Button cancelUsernameButton;
    @FXML private Button confirmUsernameButton;

    @FXML private AnchorPane passwordModal;
    @FXML private PasswordField currentPasswordField;
    @FXML private PasswordField newPasswordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private Label passwordModalStatusLabel;
    @FXML private Button cancelPasswordButton;
    @FXML private Button confirmPasswordButton;

    private final AuthService authService;

    public AccountController() {
        this(ScreenManager.getAuthService());
    }

    @SuppressFBWarnings(
            value = "EI_EXPOSE_REP2",
            justification = "AuthService is an injected shared service")
    public AccountController(AuthService authService) {
        this.authService = authService;
    }

    @FXML
    public void initialize() {
        Optional<User> current = Session.currentUser();
        if (current.isEmpty()) {
            Session.logout();
            ScreenManager.switchTo(ResourcePaths.FXML_LOGIN, "SoundLab - Login");
            return;
        }
        refreshUserLabels(current.get());

        if (changeUsernameButton != null) {
            changeUsernameButton.setOnAction(event -> openUsernameModal());
        }
        if (cancelUsernameButton != null) {
            cancelUsernameButton.setOnAction(
                    event -> hideModal(usernameModal, usernameModalStatusLabel));
        }
        if (confirmUsernameButton != null) {
            confirmUsernameButton.setOnAction(event -> handleChangeUsername());
        }
        if (newUsernameField != null) {
            newUsernameField.setOnAction(event -> handleChangeUsername());
        }

        if (changePasswordButton != null) {
            changePasswordButton.setOnAction(event -> openPasswordModal());
        }
        if (cancelPasswordButton != null) {
            cancelPasswordButton.setOnAction(
                    event -> hideModal(passwordModal, passwordModalStatusLabel));
        }
        if (confirmPasswordButton != null) {
            confirmPasswordButton.setOnAction(event -> handleChangePassword());
        }
        if (confirmPasswordField != null) {
            confirmPasswordField.setOnAction(event -> handleChangePassword());
        }

        if (backButton != null) {
            backButton.setOnMouseClicked(
                    event ->
                            ScreenManager.switchTo(
                                    ResourcePaths.FXML_MAIN_MENU, "SoundLab - Main Menu"));
        }

        if (logoutButton != null) {
            logoutButton.setOnAction(
                    event -> {
                        Session.logout();
                        ScreenManager.switchTo(ResourcePaths.FXML_LOGIN, "SoundLab - Login");
                    });
        }

        if (deleteAccountButton != null && deleteModal != null) {
            deleteAccountButton.setOnAction(
                    event -> {
                        AuthUiSupport.hideStatus(deleteModalStatusLabel);
                        showModal(deleteModal);
                    });
        }

        if (cancelDeleteButton != null && deleteModal != null) {
            cancelDeleteButton.setOnAction(event -> hideModal(deleteModal, deleteModalStatusLabel));
        }

        if (confirmDeleteButton != null) {
            confirmDeleteButton.setOnAction(event -> handleDeleteAccount());
        }
    }

    private void refreshUserLabels(User user) {
        if (usernameLabel != null) usernameLabel.setText("Username: " + user.username());
        if (emailLabel != null) emailLabel.setText("Email: " + user.email());
        if (passwordLabel != null) passwordLabel.setText("Password: ********");
    }

    private void openUsernameModal() {
        AuthUiSupport.hideStatus(usernameModalStatusLabel);
        if (newUsernameField != null) {
            newUsernameField.setText(Session.currentUser().map(User::username).orElse(""));
        }
        showModal(usernameModal);
        if (newUsernameField != null) {
            newUsernameField.requestFocus();
            newUsernameField.selectAll();
        }
    }

    private void openPasswordModal() {
        AuthUiSupport.hideStatus(passwordModalStatusLabel);
        if (currentPasswordField != null) currentPasswordField.clear();
        if (newPasswordField != null) newPasswordField.clear();
        if (confirmPasswordField != null) confirmPasswordField.clear();
        showModal(passwordModal);
        if (currentPasswordField != null) {
            currentPasswordField.requestFocus();
        }
    }

    private void handleChangeUsername() {
        Optional<User> current = Session.currentUser();
        if (authService == null || current.isEmpty()) {
            AuthUiSupport.showStatus(
                    usernameModalStatusLabel,
                    "Authentication service is unavailable.",
                    StatusKind.ERROR);
            return;
        }
        String newUsername = AuthUiSupport.textOf(newUsernameField).trim();
        Optional<String> validationError = validateUsernameChange(newUsername);
        if (validationError.isPresent()) {
            AuthUiSupport.showStatus(
                    usernameModalStatusLabel, validationError.get(), StatusKind.ERROR);
            return;
        }

        setUsernameModalBusy(true);
        AuthUiSupport.showStatus(usernameModalStatusLabel, "Saving...", StatusKind.INFO);

        long userId = current.get().id();
        AuthUiSupport.runBackground(
                "account-username-worker",
                () -> authService.changeUsername(userId, newUsername),
                updated -> {
                    setUsernameModalBusy(false);
                    if (updated.isPresent()) {
                        Session.updateUser(updated.get());
                        refreshUserLabels(updated.get());
                        hideModal(usernameModal, usernameModalStatusLabel);
                        AuthUiSupport.showStatus(
                                statusLabel, "Username updated.", StatusKind.SUCCESS);
                    } else {
                        AuthUiSupport.showStatus(
                                usernameModalStatusLabel,
                                "Could not update username.",
                                StatusKind.ERROR);
                    }
                },
                err -> {
                    setUsernameModalBusy(false);
                    log.error("Username update error", err);
                    AuthUiSupport.showStatus(
                            usernameModalStatusLabel,
                            "Could not update username.",
                            StatusKind.ERROR);
                });
    }

    private void handleChangePassword() {
        Optional<User> current = Session.currentUser();
        if (authService == null || current.isEmpty()) {
            AuthUiSupport.showStatus(
                    passwordModalStatusLabel,
                    "Authentication service is unavailable.",
                    StatusKind.ERROR);
            return;
        }
        String currentPassword = AuthUiSupport.textOf(currentPasswordField);
        String newPassword = AuthUiSupport.textOf(newPasswordField);
        String confirmPassword = AuthUiSupport.textOf(confirmPasswordField);

        Optional<String> validationError =
                validatePasswordChange(currentPassword, newPassword, confirmPassword);
        if (validationError.isPresent()) {
            AuthUiSupport.showStatus(
                    passwordModalStatusLabel, validationError.get(), StatusKind.ERROR);
            return;
        }

        setPasswordModalBusy(true);
        AuthUiSupport.showStatus(passwordModalStatusLabel, "Updating password...", StatusKind.INFO);

        long userId = current.get().id();
        AuthUiSupport.runBackground(
                "account-password-worker",
                () -> authService.changePassword(userId, currentPassword, newPassword),
                updated -> {
                    setPasswordModalBusy(false);
                    if (updated.isPresent()) {
                        Session.updateUser(updated.get());
                        hideModal(passwordModal, passwordModalStatusLabel);
                        AuthUiSupport.showStatus(
                                statusLabel, "Password updated.", StatusKind.SUCCESS);
                    } else {
                        AuthUiSupport.showStatus(
                                passwordModalStatusLabel,
                                "Current password is incorrect.",
                                StatusKind.ERROR);
                    }
                },
                err -> {
                    setPasswordModalBusy(false);
                    log.error("Password update error", err);
                    AuthUiSupport.showStatus(
                            passwordModalStatusLabel,
                            "Could not update password.",
                            StatusKind.ERROR);
                });
    }

    private void handleDeleteAccount() {
        Optional<User> current = Session.currentUser();
        if (authService == null || current.isEmpty()) {
            AuthUiSupport.showStatus(
                    deleteModalStatusLabel,
                    "Authentication service is unavailable.",
                    StatusKind.ERROR);
            return;
        }
        setDeleteModalBusy(true);
        AuthUiSupport.showStatus(deleteModalStatusLabel, "Deleting account...", StatusKind.INFO);

        User user = current.get();
        AuthUiSupport.runBackground(
                "account-delete-worker",
                () -> authService.deleteAccount(user),
                deleted -> {
                    setDeleteModalBusy(false);
                    if (Boolean.TRUE.equals(deleted)) {
                        Session.logout();
                        hideModal(deleteModal, deleteModalStatusLabel);
                        ScreenManager.switchTo(ResourcePaths.FXML_LOGIN, "SoundLab - Login");
                    } else {
                        AuthUiSupport.showStatus(
                                deleteModalStatusLabel,
                                "Could not delete account.",
                                StatusKind.ERROR);
                    }
                },
                err -> {
                    setDeleteModalBusy(false);
                    log.error("Account deletion error", err);
                    AuthUiSupport.showStatus(
                            deleteModalStatusLabel, "Could not delete account.", StatusKind.ERROR);
                });
    }

    private void setUsernameModalBusy(boolean busy) {
        if (confirmUsernameButton != null) confirmUsernameButton.setDisable(busy);
        if (cancelUsernameButton != null) cancelUsernameButton.setDisable(busy);
    }

    private void setPasswordModalBusy(boolean busy) {
        if (confirmPasswordButton != null) confirmPasswordButton.setDisable(busy);
        if (cancelPasswordButton != null) cancelPasswordButton.setDisable(busy);
    }

    private void setDeleteModalBusy(boolean busy) {
        if (confirmDeleteButton != null) confirmDeleteButton.setDisable(busy);
        if (cancelDeleteButton != null) cancelDeleteButton.setDisable(busy);
    }

    private static void showModal(AnchorPane modal) {
        if (modal != null) {
            modal.setVisible(true);
            modal.setManaged(true);
        }
    }

    private static void hideModal(AnchorPane modal, Label modalStatus) {
        if (modal != null) {
            modal.setVisible(false);
            modal.setManaged(false);
        }
        AuthUiSupport.hideStatus(modalStatus);
    }

    static Optional<String> validateUsernameChange(String newUsername) {
        if (newUsername == null || newUsername.isBlank()) {
            return Optional.of("Username must not be blank.");
        }
        return Optional.empty();
    }

    static Optional<String> validatePasswordChange(
            String currentPassword, String newPassword, String confirmPassword) {
        if (currentPassword == null || currentPassword.isEmpty()) {
            return Optional.of("Please enter your current password.");
        }
        if (newPassword == null || newPassword.isBlank()) {
            return Optional.of("New password must not be blank.");
        }
        if (newPassword.getBytes(StandardCharsets.UTF_8).length
                > LoginController.MAX_PASSWORD_BYTES) {
            return Optional.of("New password must be at most 72 bytes.");
        }
        if (!newPassword.equals(confirmPassword)) {
            return Optional.of("New passwords do not match.");
        }
        return Optional.empty();
    }
}
