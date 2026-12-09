package org.ssd.project.logic;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

public final class WaveSynth {

    public enum Wave {
        SAW,
        SQUARE,
        SINE
    }

    private static final float RATE = 44100f;
    private static final int FRAMES = 512;

    private static final class Voice {
        final double inc;
        final double amp;
        double phase;
        double level;
        volatile boolean releasing;

        Voice(int midi, int velocity) {
            inc = 440.0 * Math.pow(2, (midi - 69) / 12.0) / RATE;
            amp = velocity / 127.0;
        }
    }

    private final SourceDataLine line;
    private final Map<Integer, Voice> voices = new ConcurrentHashMap<>();
    private volatile Wave wave = Wave.SAW;
    private volatile double alpha = 0.5;
    private volatile boolean running = true;
    private double lowpass;
    private volatile double gain = 0.8;

    public static WaveSynth tryCreate() {
        try {
            return new WaveSynth();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public void setVolume(int value) {
        gain = Math.max(0, Math.min(127, value)) / 127.0;
    }

    private WaveSynth() throws Exception {
        AudioFormat format = new AudioFormat(RATE, 16, 2, true, false);
        line = AudioSystem.getSourceDataLine(format);
        line.open(format, 8192);
        line.start();
        setCutoff(100);
        Thread thread = new Thread(this::render, "wave-synth");
        thread.setDaemon(true);
        thread.start();
    }

    public void setWave(Wave wave) {
        this.wave = wave;
    }

    public void setCutoff(int value) {
        double hz = 300.0 * Math.pow(2, Math.max(0, Math.min(127, value)) / 127.0 * 5.4);
        alpha = 1 - Math.exp(-2 * Math.PI * hz / RATE);
    }

    public void noteOn(int midi, int velocity) {
        voices.put(midi, new Voice(midi, velocity));
    }

    public void noteOff(int midi) {
        Voice voice = voices.get(midi);
        if (voice != null) voice.releasing = true;
    }

    public void close() {
        running = false;
        voices.clear();
        line.close();
    }

    private void render() {
        byte[] buffer = new byte[FRAMES * 4];
        double attackStep = 1.0 / (0.005 * RATE);
        double releaseStep = 1.0 / (0.15 * RATE);
        while (running) {
            for (int i = 0; i < FRAMES; i++) {
                double mix = 0;
                for (Map.Entry<Integer, Voice> entry : voices.entrySet()) {
                    Voice v = entry.getValue();
                    if (v.releasing) {
                        v.level -= releaseStep;
                        if (v.level <= 0) {
                            voices.remove(entry.getKey(), v);
                            continue;
                        }
                    } else {
                        v.level = Math.min(1.0, v.level + attackStep);
                    }
                    v.phase += v.inc;
                    if (v.phase >= 1) v.phase -= 1;
                    double s =
                            switch (wave) {
                                case SAW -> 2 * v.phase - 1;
                                case SQUARE -> v.phase < 0.5 ? 1 : -1;
                                case SINE -> Math.sin(2 * Math.PI * v.phase);
                            };
                    mix += s * v.level * v.amp;
                }
                lowpass += alpha * (mix * 0.25 - lowpass);
                short out = (short) Math.max(-32767, Math.min(32767, lowpass * gain * 32767));
                buffer[i * 4] = (byte) out;
                buffer[i * 4 + 1] = (byte) (out >> 8);
                buffer[i * 4 + 2] = (byte) out;
                buffer[i * 4 + 3] = (byte) (out >> 8);
            }
            try {
                line.write(buffer, 0, buffer.length);
            } catch (RuntimeException e) {
                return;
            }
        }
    }
}
