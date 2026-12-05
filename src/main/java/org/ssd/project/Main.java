package org.ssd.project;

import io.github.cdimascio.dotenv.Dotenv;
import javafx.application.Application;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.ssd.project.accounts.AuthService;
import org.ssd.project.accounts.IUserRepository;
import org.ssd.project.accounts.SQLiteDatabase;
import org.ssd.project.accounts.SQLiteUserRepository;
import org.ssd.project.email.IEmailService;
import org.ssd.project.email.JakartaMailEmailService;
import org.ssd.project.email.SmtpConfig;
import org.ssd.project.logic.ResourcePaths;
import org.ssd.project.logic.ScreenManager;

public class Main extends Application {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    private AutoCloseable emailServiceResource;

    @Override
    public void start(Stage stage) {
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        IEmailService emailService = createEmailService(dotenv);
        SQLiteDatabase db = new SQLiteDatabase();
        IUserRepository userRepo = new SQLiteUserRepository(db);

        AuthService authService = new AuthService(userRepo, emailService);

        // Correct font loading via InputStream
        try {
            Font.loadFont(getClass().getResourceAsStream(ResourcePaths.FONT), 20);
        } catch (Exception e) {
            log.warn("Could not load custom font {}: {}", ResourcePaths.FONT, e.toString());
        }

        ScreenManager.initialize(stage, authService);
        ScreenManager.switchTo(ResourcePaths.FXML_LOGIN, "SoundLab - Login");
    }

    private IEmailService createEmailService(Dotenv dotenv) {
        try {
            SmtpConfig smtpConfig = SmtpConfig.fromEnvironment(dotenv::get);
            JakartaMailEmailService mailService = new JakartaMailEmailService(smtpConfig);
            this.emailServiceResource = mailService;
            return mailService;
        } catch (IllegalArgumentException e) {
            log.warn("SMTP configuration incomplete ({}); email sending disabled", e.getMessage());
            return IEmailService.noOp();
        }
    }

    @Override
    public void stop() {
        if (emailServiceResource != null) {
            try {
                emailServiceResource.close();
            } catch (Exception e) {
                log.warn("Error closing email service on shutdown: {}", e.toString());
            }
        }
    }

    public static void main(String[] args) {
        launch();
    }
}
