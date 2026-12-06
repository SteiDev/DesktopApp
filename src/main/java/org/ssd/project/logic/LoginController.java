package org.ssd.project.logic;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.AnchorPane;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.ssd.project.accounts.AuthService;
import org.ssd.project.accounts.User;
import org.ssd.project.logic.AuthUiSupport.StatusKind;

public class LoginController {
    private static final Logger log = LoggerFactory.getLogger(LoginController.class);
    static final int MAX_PASSWORD_BYTES = 72;

    @FXML private TextField emailField;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label statusLabel;
    @FXML private Button loginButton;
    @FXML private Button registerButton;
    @FXML private Button shutdownButton;

    @FXML private AnchorPane verificationModal;
    @FXML private Label verifyInfoLabel;
    @FXML private TextField verificationCodeField;
    @FXML private Label verifyStatusLabel;
    @FXML private Button verifyButton;
    @FXML private Button resendCodeButton;
    @FXML private Button cancelVerifyButton;

    private final AuthService authService;
    private String pendingEmail;

    public LoginController() {
        this(ScreenManager.getAuthService());
    }

    @SuppressFBWarnings(
            value = "EI_EXPOSE_REP2",
            justification = "AuthService is an injected shared service")
    public LoginController(AuthService authService) {
        this.authService = authService;
    }

    @FXML
    public void initialize() {
        if (loginButton != null) {
            loginButton.setOnAction(event -> handleLogin());
        }
        if (registerButton != null) {
            registerButton.setOnAction(event -> handleRegister());
        }
        if (passwordField != null) {
            passwordField.setOnAction(event -> handleLogin());
        }
        if (verifyButton != null) {
            verifyButton.setOnAction(event -> handleVerify());
        }
        if (verificationCodeField != null) {
            verificationCodeField.setOnAction(event -> handleVerify());
        }
        if (resendCodeButton != null) {
            resendCodeButton.setOnAction(event -> handleResendCode());
        }
        if (cancelVerifyButton != null) {
            cancelVerifyButton.setOnAction(event -> hideVerificationModal());
        }
        if (shutdownButton != null) {
            shutdownButton.setOnAction(event -> Platform.exit());
        }
    }

    private void handleLogin() {
        if (authService == null) {
            AuthUiSupport.showStatus(
                    statusLabel, "Authentication service is unavailable.", StatusKind.ERROR);
            return;
        }
        String email = AuthUiSupport.textOf(emailField);
        String password = AuthUiSupport.textOf(passwordField);

        Optional<String> validationError = validateLoginInput(email, password);
        if (validationError.isPresent()) {
            AuthUiSupport.showStatus(statusLabel, validationError.get(), StatusKind.ERROR);
            return;
        }

        setFormBusy(true);
        AuthUiSupport.showStatus(statusLabel, "Logging in...", StatusKind.INFO);

        AuthUiSupport.runBackground(
                "auth-login-worker",
                () -> {
                    Optional<User> loggedIn = authService.login(email, password);
                    loggedIn.ifPresent(u -> QuizResultStore.loadForUser(u.id()));
                    return loggedIn;
                },
                user -> {
                    setFormBusy(false);
                    if (user.isPresent()) {
                        Session.login(user.get());
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_MAIN_MENU, "SoundLab - Main Menu");
                    } else {
                        AuthUiSupport.showStatus(
                                statusLabel, "Invalid email or password.", StatusKind.ERROR);
                    }
                },
                err -> {
                    setFormBusy(false);
                    log.error("Login error", err);
                    AuthUiSupport.showStatus(
                            statusLabel, "Login failed. Please try again.", StatusKind.ERROR);
                });
    }

    private void handleRegister() {
        if (authService == null) {
            AuthUiSupport.showStatus(
                    statusLabel, "Authentication service is unavailable.", StatusKind.ERROR);
            return;
        }
        String email = AuthUiSupport.textOf(emailField).trim();
        String username = AuthUiSupport.textOf(usernameField).trim();
        String password = AuthUiSupport.textOf(passwordField);

        Optional<String> validationError = validateRegistrationInput(email, username, password);
        if (validationError.isPresent()) {
            AuthUiSupport.showStatus(statusLabel, validationError.get(), StatusKind.ERROR);
            return;
        }

        setFormBusy(true);
        AuthUiSupport.showStatus(statusLabel, "Sending verification code...", StatusKind.INFO);

        AuthUiSupport.runBackground(
                "auth-register-worker",
                () -> authService.startRegistration(username, email, password),
                result -> {
                    setFormBusy(false);
                    if (result == AuthService.StartResult.CODE_SENT) {
                        AuthUiSupport.hideStatus(statusLabel);
                        pendingEmail = email;
                        showVerificationModal(email);
                    } else if (result == AuthService.StartResult.TOO_SOON && pendingEmail != null) {
                        AuthUiSupport.hideStatus(statusLabel);
                        showVerificationModal(pendingEmail);
                        AuthUiSupport.showStatus(
                                verifyStatusLabel, messageForStartResult(result), StatusKind.ERROR);
                    } else {
                        AuthUiSupport.showStatus(
                                statusLabel, messageForStartResult(result), StatusKind.ERROR);
                    }
                },
                err -> {
                    setFormBusy(false);
                    if (err instanceof IllegalArgumentException iae) {
                        AuthUiSupport.showStatus(statusLabel, iae.getMessage(), StatusKind.ERROR);
                    } else {
                        log.error("Registration error", err);
                        AuthUiSupport.showStatus(
                                statusLabel,
                                "Registration failed. Please try again.",
                                StatusKind.ERROR);
                    }
                });
    }

    private void handleVerify() {
        if (authService == null || pendingEmail == null) {
            AuthUiSupport.showStatus(
                    verifyStatusLabel,
                    messageForVerifyResult(AuthService.VerifyResult.NO_PENDING),
                    StatusKind.ERROR);
            return;
        }
        String code = AuthUiSupport.textOf(verificationCodeField).trim();
        if (code.isEmpty()) {
            AuthUiSupport.showStatus(
                    verifyStatusLabel,
                    "Please enter the 6-digit verification code.",
                    StatusKind.ERROR);
            return;
        }

        setModalBusy(true);
        AuthUiSupport.showStatus(verifyStatusLabel, "Verifying code...", StatusKind.INFO);

        String emailToVerify = pendingEmail;
        AuthUiSupport.runBackground(
                "auth-verify-worker",
                () -> {
                    AuthService.VerifyOutcome outcome =
                            authService.completeRegistration(emailToVerify, code);
                    if (outcome.result() == AuthService.VerifyResult.OK && outcome.user() != null) {
                        QuizResultStore.loadForUser(outcome.user().id());
                    }
                    return outcome;
                },
                outcome -> {
                    setModalBusy(false);
                    if (outcome.result() == AuthService.VerifyResult.OK && outcome.user() != null) {
                        User created = outcome.user();
                        Session.login(created);
                        hideVerificationModal();
                        ScreenManager.switchTo(
                                ResourcePaths.FXML_MAIN_MENU, "SoundLab - Main Menu");
                    } else {
                        AuthUiSupport.showStatus(
                                verifyStatusLabel,
                                messageForVerifyResult(outcome.result()),
                                StatusKind.ERROR);
                    }
                },
                err -> {
                    setModalBusy(false);
                    log.error("Verification error", err);
                    AuthUiSupport.showStatus(
                            verifyStatusLabel,
                            "Verification failed. Please try again.",
                            StatusKind.ERROR);
                });
    }

    private void handleResendCode() {
        if (authService == null || pendingEmail == null) {
            AuthUiSupport.showStatus(
                    verifyStatusLabel,
                    messageForStartResult(AuthService.StartResult.NO_PENDING),
                    StatusKind.ERROR);
            return;
        }
        setModalBusy(true);
        AuthUiSupport.showStatus(
                verifyStatusLabel, "Resending verification code...", StatusKind.INFO);

        String emailToResend = pendingEmail;
        AuthUiSupport.runBackground(
                "auth-resend-worker",
                () -> authService.resendCode(emailToResend),
                result -> {
                    setModalBusy(false);
                    StatusKind kind =
                            result == AuthService.StartResult.CODE_SENT
                                    ? StatusKind.SUCCESS
                                    : StatusKind.ERROR;
                    String msg =
                            result == AuthService.StartResult.CODE_SENT
                                    ? "A new verification code has been sent."
                                    : messageForStartResult(result);
                    AuthUiSupport.showStatus(verifyStatusLabel, msg, kind);
                },
                err -> {
                    setModalBusy(false);
                    log.error("Resend code error", err);
                    AuthUiSupport.showStatus(
                            verifyStatusLabel,
                            "Could not resend code. Please try again.",
                            StatusKind.ERROR);
                });
    }

    private void showVerificationModal(String email) {
        if (verifyInfoLabel != null) {
            verifyInfoLabel.setText("Enter the 6-digit verification code sent to " + email + ".");
        }
        if (verificationCodeField != null) {
            verificationCodeField.clear();
        }
        AuthUiSupport.hideStatus(verifyStatusLabel);
        if (verificationModal != null) {
            verificationModal.setVisible(true);
            verificationModal.setManaged(true);
        }
        if (verificationCodeField != null) {
            verificationCodeField.requestFocus();
        }
    }

    private void hideVerificationModal() {
        if (verificationModal != null) {
            verificationModal.setVisible(false);
            verificationModal.setManaged(false);
        }
        AuthUiSupport.hideStatus(verifyStatusLabel);
    }

    private void setFormBusy(boolean busy) {
        if (loginButton != null) loginButton.setDisable(busy);
        if (registerButton != null) registerButton.setDisable(busy);
    }

    private void setModalBusy(boolean busy) {
        if (verifyButton != null) verifyButton.setDisable(busy);
        if (resendCodeButton != null) resendCodeButton.setDisable(busy);
        if (cancelVerifyButton != null) cancelVerifyButton.setDisable(busy);
    }

    static Optional<String> validateLoginInput(String email, String password) {
        if (email == null || email.isBlank()) {
            return Optional.of("Please enter your email address.");
        }
        if (password == null || password.isEmpty()) {
            return Optional.of("Please enter your password.");
        }
        return Optional.empty();
    }

    static Optional<String> validateRegistrationInput(
            String email, String username, String password) {
        if (email == null || email.isBlank()) {
            return Optional.of("Please enter an email address.");
        }
        if (!isValidEmail(email)) {
            return Optional.of("Please enter a valid email address.");
        }
        if (username == null || username.isBlank()) {
            return Optional.of("Please enter a username.");
        }
        if (password == null || password.isBlank()) {
            return Optional.of("Please enter a password.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            return Optional.of("Password must be at most 72 bytes.");
        }
        return Optional.empty();
    }

    static boolean isValidEmail(String email) {
        if (email == null) return false;
        String trimmed = email.trim();
        if (trimmed.isEmpty() || trimmed.length() > 254) return false;
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isWhitespace(trimmed.charAt(i))) return false;
        }
        int at = trimmed.indexOf('@');
        if (at <= 0 || at != trimmed.lastIndexOf('@') || at == trimmed.length() - 1) {
            return false;
        }
        String domain = trimmed.substring(at + 1);
        int dot = domain.indexOf('.');
        return dot > 0 && dot < domain.length() - 1 && !domain.endsWith(".");
    }

    static String messageForStartResult(AuthService.StartResult result) {
        return switch (result) {
            case CODE_SENT -> "Verification code sent.";
            case EMAIL_TAKEN -> "An account with this email already exists.";
            case TOO_SOON -> "Please wait 60 seconds before requesting another code.";
            case NO_PENDING -> "No pending registration found. Please register again.";
        };
    }

    static String messageForVerifyResult(AuthService.VerifyResult result) {
        return switch (result) {
            case OK -> "Account verified.";
            case WRONG_CODE -> "Incorrect verification code. Please try again.";
            case EXPIRED -> "Verification code has expired. Please register again.";
            case TOO_MANY_ATTEMPTS -> "Too many incorrect attempts. Please register again.";
            case NO_PENDING -> "No pending registration found. Please register again.";
            case EMAIL_TAKEN -> "An account with this email already exists.";
        };
    }
}
