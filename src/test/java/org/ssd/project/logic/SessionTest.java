package org.ssd.project.logic;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.ssd.project.accounts.User;

class SessionTest {
    private static final User ALICE = new User(1L, "alice", "alice@example.com", "hash");
    private static final User ALICE_RENAMED =
            new User(1L, "alice2", "alice@example.com", "newhash");

    @BeforeEach
    @AfterEach
    void resetSession() {
        Session.logout();
    }

    @Test
    void loggedOutSessionCannotOpenAccountOnlyScreens() {
        assertAll(
                () -> assertFalse(Session.isLoggedIn()),
                () -> assertFalse(Session.isGuest()),
                () -> assertTrue(Session.currentUser().isEmpty()),
                () -> assertTrue(Session.canOpen(ResourcePaths.FXML_LOGIN)),
                () -> assertTrue(Session.canOpen(ResourcePaths.FXML_MAIN_MENU)),
                () -> assertTrue(Session.canOpen(ResourcePaths.FXML_PIANO)),
                () -> assertFalse(Session.canOpen(ResourcePaths.FXML_ACCOUNT)),
                () -> assertFalse(Session.canOpen(ResourcePaths.FXML_DASHBOARD)),
                () -> assertFalse(Session.canOpen(ResourcePaths.FXML_EXERCISES)),
                () -> assertFalse(Session.canOpen(ResourcePaths.FXML_QUIZ)));
    }

    @Test
    void loginSetsCurrentUserAndGrantsAccountAccess() {
        Session.startGuest();
        Session.login(ALICE);

        assertAll(
                () -> assertTrue(Session.isLoggedIn()),
                () -> assertFalse(Session.isGuest()),
                () -> assertEquals(ALICE, Session.currentUser().orElseThrow()),
                () -> assertTrue(Session.canOpen(ResourcePaths.FXML_ACCOUNT)),
                () -> assertTrue(Session.canOpen(ResourcePaths.FXML_DASHBOARD)),
                () -> assertTrue(Session.canOpen(ResourcePaths.FXML_EXERCISES)),
                () -> assertTrue(Session.canOpen(ResourcePaths.FXML_QUIZ)));
    }

    @Test
    void updateUserReplacesCurrentUser() {
        Session.login(ALICE);
        Session.updateUser(ALICE_RENAMED);

        assertEquals(ALICE_RENAMED, Session.currentUser().orElseThrow());
    }

    @Test
    void startGuestClearsUserAndRestrictsAccountScreens() {
        Session.login(ALICE);
        Session.startGuest();

        assertAll(
                () -> assertTrue(Session.isGuest()),
                () -> assertFalse(Session.isLoggedIn()),
                () -> assertTrue(Session.currentUser().isEmpty()),
                () -> assertTrue(Session.canOpen(ResourcePaths.FXML_PIANO)),
                () -> assertTrue(Session.canOpen(ResourcePaths.FXML_ORGAN)),
                () -> assertTrue(Session.canOpen(ResourcePaths.FXML_SYNTH_LEAD)),
                () -> assertFalse(Session.canOpen(ResourcePaths.FXML_ACCOUNT)),
                () -> assertFalse(Session.canOpen(ResourcePaths.FXML_DASHBOARD)));
    }

    @Test
    void logoutClearsUserAndGuestState() {
        Session.login(ALICE);
        Session.logout();

        assertAll(
                () -> assertFalse(Session.isLoggedIn()),
                () -> assertFalse(Session.isGuest()),
                () -> assertTrue(Session.currentUser().isEmpty()));
    }

    @Test
    void loginRejectsNullUser() {
        assertThrows(NullPointerException.class, () -> Session.login(null));
    }
}
