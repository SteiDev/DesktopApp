import javax.sound.sampled.*;

final class AudioCheck {
    private AudioCheck() {}

    public static void main(String[] args) throws Exception {
        Mixer.Info[] mixers = AudioSystem.getMixerInfo();
        System.out.println("Mixers found: " + mixers.length);
        for (Mixer.Info info : mixers) {
            Mixer m = AudioSystem.getMixer(info);
            System.out.println(
                    info.getName()
                            + " | "
                            + info.getDescription()
                            + " | output lines: "
                            + m.getSourceLineInfo().length);
        }
        AudioFormat f = new AudioFormat(44100, 16, 2, true, false);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(f)) {
            line.open(f);
            System.out.println("Default output opened OK");
        }
    }
}
