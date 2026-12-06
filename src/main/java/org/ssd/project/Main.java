package org.ssd.project;

import io.github.cdimascio.dotenv.Dotenv;
import javafx.application.Application;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.ssd.project.accounts.AuthService;
import org.ssd.project.accounts.IStatsRepository;
import org.ssd.project.accounts.IUserRepository;
import org.ssd.project.accounts.SQLiteDatabase;
import org.ssd.project.accounts.SQLiteStatsRepository;
import org.ssd.project.accounts.SQLiteUserRepository;
import org.ssd.project.email.IEmailService;
import org.ssd.project.email.JakartaMailEmailService;
import org.ssd.project.email.SmtpConfig;
import org.ssd.project.logic.MidiPlayer;
import org.ssd.project.logic.QuizResultStore;
import org.ssd.project.logic.ResourcePaths;
import org.ssd.project.logic.ScreenManager;
import org.ssd.project.logic.SoundEngine;

public class Main extends Application {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    private AutoCloseable emailServiceResource;

    @Override
    public void start(Stage stage) {
        SoundEngine.start();

        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        IEmailService emailService = createEmailService(dotenv);
        SQLiteDatabase db = new SQLiteDatabase();
        IUserRepository userRepo = new SQLiteUserRepository(db);
        IStatsRepository statsRepo = new SQLiteStatsRepository(db);

        AuthService authService = new AuthService(userRepo, emailService);
        QuizResultStore.configure(statsRepo);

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
        QuizResultStore.shutdown();

        if (emailServiceResource != null) {
            try {
                emailServiceResource.close();
            } catch (Exception e) {
                log.warn("Error closing email service on shutdown: {}", e.toString());
            }
        }

        Thread closer =
                new Thread(
                        () -> {
                            try {
                                MidiPlayer.shutdown();
                            } finally {
                                SoundEngine.shutdown();
                            }
                        },
                        "audio-shutdown");
        closer.setDaemon(true);
        closer.start();
        try {
            closer.join(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        System.exit(0);
    }

    public static void main(String[] args) {
        launch();
    }
}
