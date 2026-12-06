package org.ssd.project.logic;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.util.Duration;
import javax.sound.midi.InvalidMidiDataException;

public final class RecordingControls {

    private static final String BUTTON_STYLE =
            "-fx-background-color: #4b4459; -fx-text-fill: #bfa1db; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 14px; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand;";
    private static final String RECORDING_STYLE =
            "-fx-background-color: #c0504d; -fx-text-fill: white; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 14px; -fx-font-weight: bold; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-cursor: hand;";
    private static final String STATUS_STYLE =
            "-fx-text-fill: #bfa1db; -fx-font-size: 14px; -fx-font-family: 'Super Mario World Text Box';";
    private static final String STATUS_WARN_STYLE =
            "-fx-text-fill: #eb5757; -fx-font-size: 14px; -fx-font-weight: bold; -fx-font-family: 'Super Mario World Text Box';";
    private static final String ROW_IDLE =
            "-fx-background-color: #3b3542; -fx-text-fill: #bfa1db; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 18px; -fx-padding: 8px 12px; -fx-cursor: hand;";
    private static final String ROW_HOVER =
            "-fx-background-color: #bfa1db; -fx-text-fill: #1a1523; -fx-font-family: 'Super Mario World Text Box'; -fx-font-size: 18px; -fx-padding: 8px 12px; -fx-cursor: hand;";

    private final MidiRecorder recorder = MidiRecorder.get();
    private final Supplier<SoundEngine> engine;
    private final Runnable onStart;
    private final Runnable onPlaybackEnd;
    private final Button recordBtn;
    private final Button recordingsBtn;
    private final Label status;
    private Timeline countdown;
    private long startedAtNanos;
    private Popup popup;

    private RecordingControls(
            Button recordBtn,
            Button recordingsBtn,
            Label status,
            Supplier<SoundEngine> engine,
            Runnable onStart,
            Runnable onPlaybackEnd) {
        this.recordBtn = recordBtn;
        this.recordingsBtn = recordingsBtn;
        this.status = status;
        this.engine = engine;
        this.onStart = onStart;
        this.onPlaybackEnd = onPlaybackEnd;
    }

    public static RecordingControls attach(
            Node anchor,
            Button recordBtn,
            Button recordingsBtn,
            Label status,
            Supplier<SoundEngine> engine,
            Runnable onStart,
            Runnable onPlaybackEnd) {
        if (recordBtn == null || recordingsBtn == null || status == null) {
            recordBtn = new Button("REC");
            recordingsBtn = new Button("RECORDINGS");
            status = new Label("");
            Parent parent = anchor == null ? null : anchor.getParent();
            if (parent instanceof Pane pane) {
                pane.getChildren().addAll(recordBtn, recordingsBtn, status);
            }
        }
        RecordingControls controls =
                new RecordingControls(
                        recordBtn, recordingsBtn, status, engine, onStart, onPlaybackEnd);
        controls.init();
        return controls;
    }

    private static boolean guest() {
        return Session.isGuest();
    }

    private void init() {
        recordBtn.setText("REC");
        recordBtn.setStyle(BUTTON_STYLE);
        recordBtn.setFocusTraversable(false);
        recordBtn.setOnAction(e -> toggleRecording());

        recordingsBtn.setText("RECORDINGS");
        recordingsBtn.setStyle(BUTTON_STYLE);
        recordingsBtn.setFocusTraversable(false);
        recordingsBtn.setOnAction(e -> showRecordings());

        status.setText("");
        status.setStyle(STATUS_STYLE);

        if (guest()) {
            recordBtn.setStyle(BUTTON_STYLE + " -fx-opacity: 0.5;");
            recordingsBtn.setStyle(BUTTON_STYLE + " -fx-opacity: 0.5;");
            status.setText("Log in to record");
        }
    }

    public void close() {
        stopRecording();
        stopPlayback();
        if (popup != null) popup.hide();
    }

    private void toggleRecording() {
        if (guest()) {
            status.setText("Log in to record");
            return;
        }
        if (recorder.isRecording()) stopRecording();
        else startRecording();
    }

    private void startRecording() {
        if (guest()) {
            status.setText("Log in to record");
            return;
        }
        SoundEngine current = SoundEngine.current();
        if (current == null) {
            SoundEngine.start();
            status.setText("No audio engine - see console");
            return;
        }
        stopPlayback();
        try {
            recorder.start(current);
        } catch (InvalidMidiDataException e) {
            status.setText("Could not start recording");
            return;
        }
        if (onStart != null) onStart.run();
        recordBtn.setStyle(RECORDING_STYLE);
        startedAtNanos = System.nanoTime();
        countdown = new Timeline(new KeyFrame(Duration.millis(200), e -> tick()));
        countdown.setCycleCount(Animation.INDEFINITE);
        countdown.play();
        tick();
    }

    private void tick() {
        long elapsedMs = (System.nanoTime() - startedAtNanos) / 1_000_000;
        long leftMs = MidiRecorder.MAX_MS - elapsedMs;
        if (leftMs <= 0) {
            stopRecording();
            return;
        }
        long secondsLeft = (leftMs + 999) / 1000;
        recordBtn.setText("STOP " + secondsLeft + "s");
        status.setText(String.format("REC %d:%02d left", secondsLeft / 60, secondsLeft % 60));
        status.setStyle(secondsLeft <= 5 ? STATUS_WARN_STYLE : STATUS_STYLE);
    }

    private void stopRecording() {
        if (!recorder.isRecording()) return;
        if (countdown != null) countdown.stop();
        recordBtn.setText("REC");
        recordBtn.setStyle(BUTTON_STYLE);
        status.setStyle(STATUS_STYLE);
        try {
            Path saved = recorder.stop(RecordingLibrary.newFile());
            status.setText(saved == null ? "Nothing recorded" : "Saved " + saved.getFileName());
        } catch (IOException e) {
            status.setText("Could not save recording");
        }
    }

    private void showRecordings() {
        if (guest()) {
            status.setText("Log in to record");
            return;
        }
        if (popup != null && popup.isShowing()) {
            popup.hide();
            return;
        }
        List<RecordingLibrary.Entry> entries = RecordingLibrary.list();
        if (entries.isEmpty()) {
            status.setText("No recordings yet");
            return;
        }

        VBox box = new VBox(2.0);
        box.setStyle(
                "-fx-background-color: #3b3542; -fx-border-color: #2b2633; -fx-border-width: 3px; -fx-padding: 6px;");
        box.getChildren().add(row("Stop playback", this::stopPlayback));
        int count = Math.min(entries.size(), 8);
        for (int i = 0; i < count; i++) {
            RecordingLibrary.Entry entry = entries.get(i);
            String label = entry.name() + "  " + Math.max(1, entry.durationMs() / 1000) + "s";
            box.getChildren().add(row(label, () -> play(entry)));
        }

        popup = new Popup();
        popup.setAutoHide(true);
        popup.getContent().add(box);
        popup.show(
                recordingsBtn,
                recordingsBtn.localToScreen(0, recordingsBtn.getHeight()).getX(),
                recordingsBtn.localToScreen(0, recordingsBtn.getHeight()).getY() + 3);
    }

    private Label row(String text, Runnable action) {
        Label label = new Label(text);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setStyle(ROW_IDLE);
        label.setOnMouseEntered(e -> label.setStyle(ROW_HOVER));
        label.setOnMouseExited(e -> label.setStyle(ROW_IDLE));
        label.setOnMouseClicked(
                e -> {
                    popup.hide();
                    action.run();
                });
        return label;
    }

    private void play(RecordingLibrary.Entry entry) {
        stopRecording();
        try {
            MidiPlayer.get()
                    .play(
                            entry.file(),
                            () -> {
                                if (onPlaybackEnd != null) onPlaybackEnd.run();
                                status.setText("Playback finished");
                            });
            status.setText("Playing " + entry.name());
        } catch (Exception e) {
            status.setText("Could not play recording");
        }
    }

    private void stopPlayback() {
        try {
            MidiPlayer player = MidiPlayer.get();
            if (player.isPlaying()) {
                player.stop();
                if (onPlaybackEnd != null) onPlaybackEnd.run();
                status.setText("Playback stopped");
            }
        } catch (Exception ignored) {
        }
    }
}
