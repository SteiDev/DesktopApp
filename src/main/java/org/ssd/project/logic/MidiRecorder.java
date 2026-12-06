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
    private static final MidiRecorder INSTANCE = new MidiRecorder();

    public static MidiRecorder get() {
        return INSTANCE;
    }

    private final Set<Integer> sounding = new HashSet<>();
    private Sequence sequence;
    private Track track;
    private SoundEngine engine;
    private long startNanos;
    private int noteEvents;
    private boolean recording;

    private MidiRecorder() {}

    public synchronized void start(SoundEngine soundEngine) throws InvalidMidiDataException {
        sequence = new Sequence(Sequence.PPQ, PPQ);
        track = sequence.createTrack();
        for (SoundEngine.Preset preset : SoundEngine.Preset.values()) {
            add(ShortMessage.PROGRAM_CHANGE, preset.channel, soundEngine.program(preset), 0, 0);
        }
        sounding.clear();
        noteEvents = 0;
        startNanos = System.nanoTime();
        engine = soundEngine;
        recording = true;
        soundEngine.setListener(this);
    }

    public synchronized boolean isRecording() {
        return recording;
    }

    @Override
    public synchronized void onProgram(SoundEngine.Preset preset, int program) {
        if (!recording || elapsedMs() > MAX_MS) return;
        add(ShortMessage.PROGRAM_CHANGE, preset.channel, program, 0, ticks(elapsedMs()));
    }

    @Override
    public synchronized void onNote(SoundEngine.Preset preset, int midi, int velocity, boolean on) {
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

    @Override
    public synchronized void onController(SoundEngine.Preset preset, int controller, int value) {
        if (!recording || elapsedMs() > MAX_MS) return;
        add(ShortMessage.CONTROL_CHANGE, preset.channel, controller, value, ticks(elapsedMs()));
    }

    public synchronized Path stop(Path file) throws IOException {
        if (!recording) return null;
        recording = false;
        engine.setListener(null);
        long endTick = ticks(Math.min(elapsedMs(), MAX_MS));
        for (int key : sounding) {
            add(ShortMessage.NOTE_OFF, key / 128, key % 128, 0, endTick);
        }
        sounding.clear();
        if (noteEvents == 0) return null;
        Files.createDirectories(file.getParent());
        MidiSystem.write(sequence, 1, file.toFile());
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
