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
    private static MidiPlayer instance;

    public static synchronized MidiPlayer get() throws MidiUnavailableException {
        if (instance == null) instance = new MidiPlayer();
        return instance;
    }

    public static synchronized void shutdown() {
        if (instance != null) {
            instance.sequencer.close();
            instance = null;
        }
    }

    private final SoundEngine engine;
    private final Sequencer sequencer;
    private volatile Runnable onFinished;

    private MidiPlayer() throws MidiUnavailableException {
        engine = SoundEngine.current();
        if (engine == null) throw new MidiUnavailableException("Sound engine is not ready");
        sequencer = MidiSystem.getSequencer(false);
        sequencer.open();
        sequencer.getTransmitter().setReceiver(engine.synthesizer().getReceiver());
        sequencer.addMetaEventListener(
                meta -> {
                    if (meta.getType() == END_OF_TRACK) {
                        engine.silenceAll();
                        Runnable finished = onFinished;
                        if (finished != null) Platform.runLater(finished);
                    }
                });
    }

    public void play(Path file, Runnable finished) throws IOException, InvalidMidiDataException {
        engine.setLiveMute(SoundEngine.Preset.SYNTH_LEAD, false);
        stop();
        sequencer.setSequence(MidiSystem.getSequence(file.toFile()));
        sequencer.setTickPosition(0);
        onFinished = finished;
        sequencer.start();
    }

    public void stop() {
        if (sequencer.isRunning()) sequencer.stop();
        engine.silenceAll();
    }

    public boolean isPlaying() {
        return sequencer.isRunning();
    }
}
