package org.ssd.project.logic;

public final class ResourcePaths {
    private ResourcePaths() {
        throw new AssertionError("No instances of this class are allowed!");
    }

    private static final String FRONTEND_BASE = "/org/ssd/project/logic/";

    public static final String FXML_MAIN_MENU = FRONTEND_BASE + "main_menu.fxml";
    public static final String FXML_LOGIN = FRONTEND_BASE + "login.fxml";
    public static final String FXML_ACCOUNT = FRONTEND_BASE + "account.fxml";
    public static final String FXML_SETTINGS = FRONTEND_BASE + "settings.fxml";
    public static final String FXML_DASHBOARD = FRONTEND_BASE + "dashboard.fxml";
    public static final String FXML_EXERCISES = FRONTEND_BASE + "exercises.fxml";
    public static final String FXML_ORGAN = FRONTEND_BASE + "organ.fxml";
    public static final String FXML_PIANO = FRONTEND_BASE + "piano.fxml";
    public static final String FXML_QUIZ = FRONTEND_BASE + "quiz.fxml";
    public static final String FXML_SYNTH_LEAD = FRONTEND_BASE + "synth_lead.fxml";

    public static final String FONT = FRONTEND_BASE + "font.ttf";
}
