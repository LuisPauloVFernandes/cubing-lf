package pt.cubinglf.timer;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/**
 * Avisos sonoros da inspeção, como os do juiz na WCA: aos 8 s, aos 12 s, aos 15 s (+2) e aos 17 s (DNF).
 * Os sons são sintetizados (não há ficheiros de áudio) e tocados numa thread à parte.
 */
public final class InspectionSounds {

    /** Momentos dos avisos, em milissegundos de inspeção. */
    public static final long[] MARKS = {8_000, 12_000, 15_000, 17_000};

    private static final float RATE = 44_100f;

    private final ExecutorService player = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "sons");
        t.setDaemon(true);
        return t;
    });
    private boolean enabled = true;
    private int nextMark;

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Recomeça a contagem dos avisos (chamar quando a inspeção começa). */
    public void reset() {
        nextMark = 0;
    }

    /** Toca o aviso que corresponda ao tempo de inspeção decorrido, se ainda não tiver tocado. */
    public void update(long inspectionMillis) {
        int mark = -1;
        while (nextMark < MARKS.length && inspectionMillis >= MARKS[nextMark]) {
            mark = nextMark++;
        }
        if (mark >= 0 && enabled) {
            int m = mark;
            player.execute(() -> play(m));
        }
    }

    private static void play(int mark) {
        switch (mark) {
            case 0 -> tones(new double[] {880}, 120);                 // 8 s: um bip
            case 1 -> tones(new double[] {880, 0, 880}, 110);         // 12 s: dois bips
            case 2 -> tones(new double[] {523, 392}, 220);            // 15 s: +2
            default -> tones(new double[] {330, 0, 330, 0, 330}, 140); // 17 s: DNF
        }
    }

    /** Toca uma sequência de tons (0 = silêncio), cada um com a duração indicada. */
    private static void tones(double[] freqs, int millis) {
        AudioFormat fmt = new AudioFormat(RATE, 16, 1, true, false);
        int samples = (int) (RATE * millis / 1000);
        byte[] buf = new byte[samples * 2 * freqs.length];
        int k = 0;
        for (double f : freqs) {
            for (int i = 0; i < samples; i++) {
                double env = Math.min(1, Math.min(i, samples - i) / (RATE * 0.005)); // sem estalidos
                short v = (short) (f == 0 ? 0 : Math.sin(2 * Math.PI * f * i / RATE) * env * 9000);
                buf[k++] = (byte) v;
                buf[k++] = (byte) (v >> 8);
            }
        }
        try (SourceDataLine line = AudioSystem.getSourceDataLine(fmt)) {
            line.open(fmt);
            line.start();
            line.write(buf, 0, buf.length);
            line.drain();
        } catch (Exception e) {
            // sem placa de som: ignora
        }
    }
}
