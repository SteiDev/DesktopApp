package org.ssd.project;

import io.github.cdimascio.dotenv.Dotenv;
import java.util.Optional;
import java.util.Scanner;
import javafx.application.Application;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import org.ssd.project.accounts.*;
import org.ssd.project.email.IEmailService;
import org.ssd.project.email.JakartaMailEmailService;
import org.ssd.project.email.SmtpConfig;
import org.ssd.project.logic.MidiPlayer;
import org.ssd.project.logic.ResourcePaths;
import org.ssd.project.logic.ScreenManager;
import org.ssd.project.logic.SoundEngine;

public class Main extends Application {
    @Override
    public void start(Stage stage) {
        SoundEngine.start();

        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        SmtpConfig smtpConfig = SmtpConfig.fromEnvironment(dotenv::get);
        IEmailService emailService = new JakartaMailEmailService(smtpConfig);
        SQLiteDatabase db = new SQLiteDatabase();
        IUserRepository userRepo = new SQLiteUserRepository(db);

        AuthService authService = new AuthService(userRepo, emailService);

        try {
            Font.loadFont(getClass().getResourceAsStream(ResourcePaths.FONT), 20);
        } catch (Exception e) {
        }

        ScreenManager.initialize(stage);
        ScreenManager.switchTo(ResourcePaths.FXML_LOGIN, "SoundLab - Login");
    }

    @Override
    public void stop() {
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

    private static void runVerificationDemo(AuthService authService) {
        Scanner scanner = new Scanner(System.in);
        System.out.print("Username: ");
        String username = scanner.nextLine().trim();
        System.out.print("Email: ");
        String email = scanner.nextLine().trim();
        System.out.print("Password: ");
        String password = scanner.nextLine();

        AuthService.StartResult started = authService.startRegistration(username, email, password);
        if (started != AuthService.StartResult.CODE_SENT) {
            System.out.println("Could not start registration: " + started);
            return;
        }
        System.out.print("Enter the code sent to your email: ");
        String code = scanner.nextLine().trim();
        System.out.println(authService.completeRegistration(email, code));
        Optional<User> self = authService.findUserByEmail(email);
        if (self.isEmpty()) {
            System.out.println("Failed to get the account");
        } else {
            authService.deleteAccount(self.get());
        }
    }

    public static void main(String[] args) {
        launch();
    }
}