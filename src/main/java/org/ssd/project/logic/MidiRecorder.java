package org.ssd.project.logic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Track;

public final class MidiRecorder implements SoundEngine.Listener {

    public static final long MAX_MS = 30_000;
    private static final int PPQ = 480;

    private final Object lock = new Object();
    private final Set<Integer> sounding = new HashSet<>();
    private Sequence sequence;
    private Track track;
    private long startNanos;
    private int noteEvents;
    private boolean recording;

    public MidiRecorder() {}

    public void start(SoundEngine soundEngine) throws InvalidMidiDataException {
        synchronized (lock) {
            sequence = new Sequence(Sequence.PPQ, PPQ);
            track = sequence.createTrack();
            for (SoundEngine.Preset preset : SoundEngine.Preset.values()) {
                add(ShortMessage.PROGRAM_CHANGE, preset.channel, soundEngine.program(preset), 0, 0);
                add(ShortMessage.CONTROL_CHANGE, preset.channel, 7, soundEngine.volume(preset), 0);
            }
            sounding.clear();
            noteEvents = 0;
            startNanos = System.nanoTime();
            recording = true;
            soundEngine.setListener(this);
        }
    }

    public boolean isRecording() {
        synchronized (lock) {
            return recording;
        }
    }

    @Override
    public void onProgram(SoundEngine.Preset preset, int program) {
        synchronized (lock) {
            if (!recording || elapsedMs() > MAX_MS) return;
            add(ShortMessage.PROGRAM_CHANGE, preset.channel, program, 0, ticks(elapsedMs()));
        }
    }

    @Override
    public void onNote(SoundEngine.Preset preset, int midi, int velocity, boolean on) {
        synchronized (lock) {
            if (!recording || elapsedMs() > MAX_MS) return;
            int key = preset.channel * 128 + midi;
            if (on) sounding.add(key);
            else sounding.remove(key);
            add(
                    on ? ShortMessage.NOTE_ON : ShortMessage.NOTE_OFF,
                    preset.channel,
                    midi,
                    velocity,
                    ticks(elapsedMs()));
            noteEvents++;
        }
    }

    @Override
    public void onController(SoundEngine.Preset preset, int controller, int value) {
        synchronized (lock) {
            if (!recording || elapsedMs() > MAX_MS) return;
            add(ShortMessage.CONTROL_CHANGE, preset.channel, controller, value, ticks(elapsedMs()));
        }
    }

    public Path stop(Path file) throws IOException {
        Sequence captured;
        synchronized (lock) {
            if (!recording) return null;
            recording = false;
            SoundEngine active = SoundEngine.current();
            if (active != null) {
                active.setListener(null);
            }
            long endTick = ticks(Math.min(elapsedMs(), MAX_MS));
            for (int key : sounding) {
                add(ShortMessage.NOTE_OFF, key / 128, key % 128, 0, endTick);
            }
            sounding.clear();
            if (noteEvents == 0) return null;
            captured = sequence;
        }
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        MidiSystem.write(captured, 1, file.toFile());
        return file;
    }

    private long elapsedMs() {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    private long ticks(long ms) {
        return ms * 960 / 1000;
    }

    private void add(int command, int channel, int data1, int data2, long tick) {
        try {
            track.add(new MidiEvent(new ShortMessage(command, channel, data1, data2), tick));
        } catch (InvalidMidiDataException ignored) {
        }
    }
}
