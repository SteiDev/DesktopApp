package org.ssd.project.logic;

import java.io.IOException;
import java.nio.file.Path;
import javafx.application.Platform;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Sequencer;

public final class MidiPlayer {

    private static final int END_OF_TRACK = 47;
    private static final Object LOCK = new Object();
    private static MidiPlayer instance;

    private static MidiPlayer getOrCreate() throws MidiUnavailableException {
        synchronized (LOCK) {
            if (instance == null) {
                instance = new MidiPlayer();
            }
            return instance;
        }
    }

    public static void play(Path file, Runnable finished)
            throws MidiUnavailableException, IOException, InvalidMidiDataException {
        getOrCreate().playSequence(file, finished);
    }

    public static void stop() {
        MidiPlayer current;
        synchronized (LOCK) {
            current = instance;
        }
        if (current != null) {
            current.stopSequence();
        }
    }

    public static boolean isPlaying() {
        MidiPlayer current;
        synchronized (LOCK) {
            current = instance;
        }
        return current != null && current.sequencer.isRunning();
    }

    public static void shutdown() {
        MidiPlayer victim;
        synchronized (LOCK) {
            victim = instance;
            instance = null;
        }
        if (victim != null) {
            victim.sequencer.close();
        }
    }

    private final Sequencer sequencer;
    private volatile Runnable onFinished;

    private MidiPlayer() throws MidiUnavailableException {
        SoundEngine engine = SoundEngine.current();
        if (engine == null) throw new MidiUnavailableException("Sound engine is not ready");
        sequencer = MidiSystem.getSequencer(false);
        sequencer.open();
        sequencer.getTransmitter().setReceiver(engine.openReceiver());
        sequencer.addMetaEventListener(
                meta -> {
                    if (meta.getType() == END_OF_TRACK) {
                        SoundEngine active = SoundEngine.current();
                        if (active != null) active.silenceAll();
                        Runnable finished = onFinished;
                        if (finished != null) Platform.runLater(finished);
                    }
                });
    }

    private void playSequence(Path file, Runnable finished)
            throws IOException, InvalidMidiDataException {
        SoundEngine engine = SoundEngine.current();
        if (engine != null) {
            engine.setLiveMute(SoundEngine.Preset.SYNTH_LEAD, false);
        }
        stopSequence();
        sequencer.setSequence(MidiSystem.getSequence(file.toFile()));
        sequencer.setTickPosition(0);
        onFinished = finished;
        sequencer.start();
    }

    private void stopSequence() {
        if (sequencer.isRunning()) sequencer.stop();
        SoundEngine engine = SoundEngine.current();
        if (engine != null) {
            engine.silenceAll();
        }
    }
}
