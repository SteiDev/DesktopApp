package org.ssd.project.logic;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sound.midi.MidiChannel;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Synthesizer;

public final class SoundEngine {

    public enum Preset {
        PIANO(0, 0),
        ORGAN_CHOIR(1, 16),
        ORGAN_GREAT(2, 19),
        ORGAN_SWELL(3, 20),
        SYNTH_LEAD(4, 81);

        public final int channel;
        public final int program;

        Preset(int channel, int program) {
            this.channel = channel;
            this.program = program;
        }
    }

    public interface Listener {
        void onNote(Preset preset, int midi, int velocity, boolean on);

        void onController(Preset preset, int controller, int value);

        default void onProgram(Preset preset, int program) {}
    }

    private static final int ATTEMPTS = 3;

    private static SoundEngine instance;
    private static CompletableFuture<SoundEngine> pending;
    private static boolean closed;

    public static synchronized CompletableFuture<SoundEngine> start() {
        if (instance != null) return CompletableFuture.completedFuture(instance);
        if (pending != null && !pending.isCompletedExceptionally()) return pending;
        closed = false;
        CompletableFuture<SoundEngine> result = new CompletableFuture<>();
        pending = result;
        Thread worker = new Thread(() -> open(result), "sound-init");
        worker.setDaemon(true);
        worker.start();
        return result;
    }

    public void setLiveMute(Preset preset, boolean mute) {
        channels[preset.channel].controlChange(7, mute ? 0 : 100);
    }

    private static void open(CompletableFuture<SoundEngine> result) {
        Exception last = null;
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                SoundEngine created = new SoundEngine();
                synchronized (SoundEngine.class) {
                    if (closed) {
                        created.synth.close();
                        result.completeExceptionally(new IllegalStateException("Engine closed"));
                        return;
                    }
                    instance = created;
                }
                result.complete(created);
                return;
            } catch (Exception e) {
                last = e;
                try {
                    Thread.sleep(700);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        if (last != null) last.printStackTrace();
        result.completeExceptionally(
                last == null ? new IllegalStateException("Interrupted") : last);
    }

    public static synchronized SoundEngine current() {
        return instance;
    }

    public static SoundEngine tryGet() {
        SoundEngine ready = current();
        if (ready == null) start();
        return ready;
    }

    public static void shutdown() {
        SoundEngine victim;
        synchronized (SoundEngine.class) {
            closed = true;
            victim = instance;
            instance = null;
            pending = null;
        }
        if (victim != null) {
            try {
                victim.silenceAll();
            } catch (RuntimeException ignored) {
            }
            victim.synth.close();
        }
    }

    private final Synthesizer synth;
    private final MidiChannel[] channels;
    private final AtomicInteger phrase = new AtomicInteger();
    private final int[] programs = new int[Preset.values().length];
    private volatile Listener listener;

    private SoundEngine() throws MidiUnavailableException {
        synth = MidiSystem.getSynthesizer();
        synth.open();
        try {
            channels = synth.getChannels();
            for (Preset preset : Preset.values()) {
                channels[preset.channel].programChange(preset.program);
                programs[preset.ordinal()] = preset.program;
            }
        } catch (RuntimeException e) {
            synth.close();
            throw e;
        }
    }

    public int program(Preset preset) {
        return programs[preset.ordinal()];
    }

    public void setProgram(Preset preset, int program) {
        if (programs[preset.ordinal()] == program) return;
        programs[preset.ordinal()] = program;
        channels[preset.channel].programChange(program);
        Listener l = listener;
        if (l != null) l.onProgram(preset, program);
    }

    public Synthesizer synthesizer() {
        return synth;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void noteOn(Preset preset, int midi, int velocity) {
        channels[preset.channel].noteOn(midi, velocity);
        Listener l = listener;
        if (l != null) l.onNote(preset, midi, velocity, true);
    }

    public void noteOff(Preset preset, int midi) {
        channels[preset.channel].noteOff(midi);
        Listener l = listener;
        if (l != null) l.onNote(preset, midi, 0, false);
    }

    public void controlChange(Preset preset, int controller, int value) {
        channels[preset.channel].controlChange(controller, value);
        Listener l = listener;
        if (l != null) l.onController(preset, controller, value);
    }

    public void silenceAll() {
        phrase.incrementAndGet();
        for (Preset preset : Preset.values()) {
            channels[preset.channel].allNotesOff();
            channels[preset.channel].controlChange(64, 0);
        }
    }

    public void playPhrase(List<Integer> notes, boolean together, int noteMs) {
        int id = phrase.incrementAndGet();
        MidiChannel channel = channels[Preset.PIANO.channel];
        Thread.startVirtualThread(
                () -> {
                    try {
                        if (together) {
                            for (int n : notes) channel.noteOn(n, 85);
                            try {
                                Thread.sleep(noteMs * 3L);
                            } finally {
                                for (int n : notes) channel.noteOff(n);
                            }
                        } else {
                            for (int n : notes) {
                                if (phrase.get() != id) return;
                                channel.noteOn(n, 85);
                                try {
                                    Thread.sleep(noteMs);
                                } finally {
                                    channel.noteOff(n);
                                }
                            }
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
    }
}
