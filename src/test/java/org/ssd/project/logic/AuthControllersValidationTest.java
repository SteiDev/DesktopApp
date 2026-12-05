package org.ssd.project.logic;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.ssd.project.accounts.AuthService;

class AuthControllersValidationTest {

    @Test
    void loginInputValidation() {
        assertAll(
                () -> assertTrue(LoginController.validateLoginInput("", "secret").isPresent()),
                () -> assertTrue(LoginController.validateLoginInput("  ", "secret").isPresent()),
                () -> assertTrue(LoginController.validateLoginInput("a@b.com", "").isPresent()),
                () -> assertTrue(LoginController.validateLoginInput("a@b.com", null).isPresent()),
                () ->
                        assertTrue(
                                LoginController.validateLoginInput("a@b.com", "secret").isEmpty()));
    }

    @Test
    void registrationInputValidation() {
        String tooLongPassword = "a".repeat(73);
        assertAll(
                () ->
                        assertTrue(
                                LoginController.validateRegistrationInput("", "alice", "pw")
                                        .isPresent()),
                () ->
                        assertTrue(
                                LoginController.validateRegistrationInput("invalid", "alice", "pw")
                                        .isPresent()),
                () ->
                        assertTrue(
                                LoginController.validateRegistrationInput("a@b.com", "  ", "pw")
                                        .isPresent()),
                () ->
                        assertTrue(
                                LoginController.validateRegistrationInput("a@b.com", "alice", "   ")
                                        .isPresent()),
                () ->
                        assertTrue(
                                LoginController.validateRegistrationInput(
                                                "a@b.com", "alice", tooLongPassword)
                                        .isPresent()),
                () ->
                        assertTrue(
                                LoginController.validateRegistrationInput(
                                                "alice@example.com", "alice", "S3cret!")
                                        .isEmpty()));
    }

    @Test
    void emailFormatChecks() {
        assertAll(
                () -> assertTrue(LoginController.isValidEmail("alice@example.com")),
                () -> assertTrue(LoginController.isValidEmail("  user.name+1@sub.domain.org ")),
                () -> assertFalse(LoginController.isValidEmail(null)),
                () -> assertFalse(LoginController.isValidEmail("")),
                () -> assertFalse(LoginController.isValidEmail("alice")),
                () -> assertFalse(LoginController.isValidEmail("alice@")),
                () -> assertFalse(LoginController.isValidEmail("@example.com")),
                () -> assertFalse(LoginController.isValidEmail("alice@localhost")),
                () -> assertFalse(LoginController.isValidEmail("alice@example.com.")),
                () -> assertFalse(LoginController.isValidEmail("a b@example.com")),
                () -> assertFalse(LoginController.isValidEmail("a@b@example.com")));
    }

    @Test
    void resultMessagesAreNonBlank() {
        for (AuthService.StartResult r : AuthService.StartResult.values()) {
            assertFalse(LoginController.messageForStartResult(r).isBlank());
        }
        for (AuthService.VerifyResult r : AuthService.VerifyResult.values()) {
            assertFalse(LoginController.messageForVerifyResult(r).isBlank());
        }
    }

    @Test
    void accountChangeValidations() {
        String tooLong = "x".repeat(73);
        assertAll(
                () -> assertTrue(AccountController.validateUsernameChange(null).isPresent()),
                () -> assertTrue(AccountController.validateUsernameChange("  ").isPresent()),
                () -> assertTrue(AccountController.validateUsernameChange("bob").isEmpty()),
                () ->
                        assertTrue(
                                AccountController.validatePasswordChange("", "new", "new")
                                        .isPresent()),
                () ->
                        assertTrue(
                                AccountController.validatePasswordChange("old", "  ", "  ")
                                        .isPresent()),
                () ->
                        assertTrue(
                                AccountController.validatePasswordChange("old", tooLong, tooLong)
                                        .isPresent()),
                () ->
                        assertTrue(
                                AccountController.validatePasswordChange("old", "new1", "new2")
                                        .isPresent()),
                () ->
                        assertTrue(
                                AccountController.validatePasswordChange("old", "new1", "new1")
                                        .isEmpty()));
    }
}
