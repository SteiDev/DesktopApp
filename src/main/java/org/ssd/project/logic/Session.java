package org.ssd.project.logic;

import java.util.Set;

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

    private Session() {}

    /** Call when "Enter as Guest" is clicked. */
    public static void startGuest() {
        guest = true;
    }

    /** Call after a successful login, and on logout, to clear guest mode. */
    public static void endGuest() {
        guest = false;
    }

    public static boolean isGuest() {
        return guest;
    }

    public static boolean canOpen(String fxmlFileName) {
        return !guest || !ACCOUNT_ONLY.contains(fxmlFileName);
    }
}
