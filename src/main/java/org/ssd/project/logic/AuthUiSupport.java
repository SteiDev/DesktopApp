package org.ssd.project.logic;

import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javafx.concurrent.Task;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/** Shared UI helpers for async auth operations and retro status banners. */
final class AuthUiSupport {

    enum StatusKind {
        INFO("#bfa1db"),
        SUCCESS("#6fcf97"),
        ERROR("#eb5757");

        final String color;

        StatusKind(String color) {
            this.color = color;
        }
    }

    private static final String STATUS_BASE_STYLE =
            "-fx-background-color: #3b3542; -fx-font-family: 'Super Mario World Text Box'; "
                    + "-fx-font-size: 18px; -fx-padding: 10px 14px; "
                    + "-fx-border-color: #2b2633; -fx-border-width: 2px; -fx-text-fill: ";

    private AuthUiSupport() {}

    static void showStatus(Label label, String message, StatusKind kind) {
        if (label == null) return;
        label.setText(message);
        label.setStyle(STATUS_BASE_STYLE + kind.color + ";");
        label.setVisible(true);
        label.setManaged(true);
    }

    static void hideStatus(Label label) {
        if (label == null) return;
        label.setText("");
        label.setVisible(false);
        label.setManaged(false);
    }

    static String textOf(TextField field) {
        return field == null || field.getText() == null ? "" : field.getText();
    }

    static <T> void runBackground(
            String threadName,
            Callable<T> work,
            Consumer<T> onSuccess,
            Consumer<Throwable> onError) {
        Task<T> task =
                new Task<>() {
                    @Override
                    protected T call() throws Exception {
                        return work.call();
                    }
                };
        task.setOnSucceeded(e -> onSuccess.accept(task.getValue()));
        task.setOnFailed(e -> onError.accept(task.getException()));
        Thread thread = new Thread(task, threadName);
        thread.setDaemon(true);
        thread.start();
    }
}
