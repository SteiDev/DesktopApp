package org.ssd.project.logic;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.ssd.project.accounts.User;

/** Who is using the app right now, and which screens they may open. */
public final class Session {

    /** Screens that need an account. Guests keep the synthesizers, login and the main menu. */
    private static final Set<String> ACCOUNT_ONLY =
            Set.of(
                    ResourcePaths.FXML_QUIZ,
                    ResourcePaths.FXML_EXERCISES,
                    ResourcePaths.FXML_DASHBOARD,
                    ResourcePaths.FXML_ACCOUNT);

    private static boolean guest = false;
    private static User currentUser = null;

    private Session() {}

    /** Call after a successful login or registration. */
    public static void login(User user) {
        currentUser = Objects.requireNonNull(user, "user must not be null");
        guest = false;
        if (!Long.valueOf(user.id()).equals(QuizResultStore.loadedUserId())) {
            QuizResultStore.loadForUser(user.id());
        }
    }

    /** Updates the active user after profile edits such as username or password changes. */
    public static void updateUser(User user) {
        currentUser = Objects.requireNonNull(user, "user must not be null");
        guest = false;
    }

    /** Call on logout or when returning to the login screen to clear the active session. */
    public static void logout() {
        currentUser = null;
        guest = false;
        QuizResultStore.clear();
    }

    /** Call when "Enter as Guest" is clicked. */
    public static void startGuest() {
        currentUser = null;
        guest = true;
        QuizResultStore.clear();
    }

    /** Call after a successful login, and on logout, to clear guest mode. */
    public static void endGuest() {
        guest = false;
    }

    public static Optional<User> currentUser() {
        return Optional.ofNullable(currentUser);
    }

    public static boolean isLoggedIn() {
        return !guest && currentUser != null;
    }

    public static boolean isGuest() {
        return guest;
    }

    public static boolean canOpen(String fxmlFileName) {
        if (!ACCOUNT_ONLY.contains(fxmlFileName)) {
            return true;
        }
        return !guest && currentUser != null;
    }
}
