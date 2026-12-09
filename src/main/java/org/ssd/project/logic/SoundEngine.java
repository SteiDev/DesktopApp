package org.ssd.project.logic;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sound.midi.MidiChannel;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Receiver;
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

    private static final class EngineState {
        final Synthesizer synth;
        final MidiChannel[] channels;
        final AtomicInteger phrase = new AtomicInteger();
        final int[] programs = new int[Preset.values().length];
        final int[] volumes = new int[Preset.values().length];
        final boolean[] muted = new boolean[Preset.values().length];
        volatile Listener listener;

        EngineState() throws MidiUnavailableException {
            synth = MidiSystem.getSynthesizer();
            synth.open();
            try {
                channels = synth.getChannels();
                for (Preset preset : Preset.values()) {
                    channels[preset.channel].programChange(preset.program);
                    programs[preset.ordinal()] = preset.program;
                    volumes[preset.ordinal()] = 100;
                }
            } catch (RuntimeException e) {
                synth.close();
                throw e;
            }     
        }
    }

    private static final int ATTEMPTS = 3;
    private static final Object LOCK = new Object();

    private static volatile EngineState state;
    private static CompletableFuture<Void> pending;
    private static boolean closed;

    private SoundEngine() {}

    public static CompletableFuture<SoundEngine> start() {
        CompletableFuture<Void> initFuture;
        synchronized (LOCK) {
            if (state != null) {
                return CompletableFuture.completedFuture(new SoundEngine());
            }
            if (pending != null && !pending.isCompletedExceptionally()) {
                initFuture = pending;
            } else {
                closed = false;
                initFuture = new CompletableFuture<>();
                pending = initFuture;
                Thread worker = new Thread(() -> open(initFuture), "sound-init");
                worker.setDaemon(true);
                worker.start();
            }
        }
        return initFuture.thenApply(ignored -> new SoundEngine());
    }

    public int volume(Preset preset) {
        EngineState active = state;
        return active == null ? 100 : active.volumes[preset.ordinal()];
    }

    public void setVolume(Preset preset, int value) {
        EngineState active = state;
        if (active == null) return;
        int v = Math.max(0, Math.min(127, value));
        active.volumes[preset.ordinal()] = v;
        if (!active.muted[preset.ordinal()]) active.channels[preset.channel].controlChange(7, v);
        Listener l = active.listener;
        if (l != null) l.onController(preset, 7, v);
    }

    public void setLiveMute(Preset preset, boolean mute) {
        EngineState active = state;
        if (active == null) return;
        active.muted[preset.ordinal()] = mute;
        active.channels[preset.channel].controlChange(
                7, mute ? 0 : active.volumes[preset.ordinal()]);
    }

    private static void open(CompletableFuture<Void> result) {
        Exception last = null;
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                EngineState created = new EngineState();
                synchronized (LOCK) {
                    if (closed) {
                        created.synth.close();
                        result.completeExceptionally(new IllegalStateException("Engine closed"));
                        return;
                    }
                    state = created;
                }
                result.complete(null);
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

    public static SoundEngine current() {
        synchronized (LOCK) {
            return state == null ? null : new SoundEngine();
        }
    }

    public static SoundEngine tryGet() {
        SoundEngine ready = current();
        if (ready == null) start();
        return ready;
    }

    public static void shutdown() {
        EngineState victim;
        synchronized (LOCK) {
            closed = true;
            victim = state;
            state = null;
            pending = null;
        }
        if (victim != null) {
            try {
                silenceState(victim);
            } catch (RuntimeException ignored) {
            }
            victim.synth.close();
        }
    }

    public int program(Preset preset) {
        EngineState active = state;
        return active == null ? preset.program : active.programs[preset.ordinal()];
    }

    public void setProgram(Preset preset, int program) {
        EngineState active = state;
        if (active == null) return;
        if (active.programs[preset.ordinal()] == program) return;
        active.programs[preset.ordinal()] = program;
        active.channels[preset.channel].programChange(program);
        Listener l = active.listener;
        if (l != null) l.onProgram(preset, program);
    }

    public Receiver openReceiver() throws MidiUnavailableException {
        EngineState active = state;
        if (active == null) {
            throw new MidiUnavailableException("Sound engine is not ready");
        }
        return active.synth.getReceiver();
    }

    public void setListener(Listener listener) {
        EngineState active = state;
        if (active != null) {
            active.listener = listener;
        }
    }

    public void noteOn(Preset preset, int midi, int velocity) {
        EngineState active = state;
        if (active == null) return;
        active.channels[preset.channel].noteOn(midi, velocity);
        Listener l = active.listener;
        if (l != null) l.onNote(preset, midi, velocity, true);
    }

    public void noteOff(Preset preset, int midi) {
        EngineState active = state;
        if (active == null) return;
        active.channels[preset.channel].noteOff(midi);
        Listener l = active.listener;
        if (l != null) l.onNote(preset, midi, 0, false);
    }

    public void controlChange(Preset preset, int controller, int value) {
        EngineState active = state;
        if (active == null) return;
        active.channels[preset.channel].controlChange(controller, value);
        Listener l = active.listener;
        if (l != null) l.onController(preset, controller, value);
    }

    public void silenceAll() {
        EngineState active = state;
        if (active != null) {
            silenceState(active);
        }
    }

    private static void silenceState(EngineState active) {
        active.phrase.incrementAndGet();
        for (Preset preset : Preset.values()) {
            active.channels[preset.channel].allNotesOff();
            active.channels[preset.channel].controlChange(64, 0);
        }
    }

    public void playPhrase(List<Integer> notes, boolean together, int noteMs) {
        EngineState active = state;
        if (active == null) return;
        int id = active.phrase.incrementAndGet();
        MidiChannel channel = active.channels[Preset.PIANO.channel];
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
                                if (active.phrase.get() != id) return;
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