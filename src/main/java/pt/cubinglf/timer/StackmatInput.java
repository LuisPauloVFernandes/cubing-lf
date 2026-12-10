package pt.cubinglf.timer;


import pt.cubinglf.I18n;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;

/** Lê o Stackmat a partir de uma entrada de áudio (microfone / linha), numa thread à parte. */
public final class StackmatInput implements AutoCloseable {

    private static final float RATE = 44_100f;
    private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);

    private final TargetDataLine line;
    private final Thread thread;
    private volatile boolean running = true;
    private volatile long lastPacketNanos;

    private StackmatInput(TargetDataLine line, Consumer<StackmatDecoder.Packet> listener) {
        this.line = line;
        StackmatDecoder decoder = new StackmatDecoder(RATE, p -> {
            lastPacketNanos = System.nanoTime();
            listener.accept(p);
        });
        thread = new Thread(() -> {
            byte[] buf = new byte[2048];
            while (running) {
                int n = line.read(buf, 0, buf.length);
                if (n > 0) {
                    decoder.acceptPcm16(buf, n);
                }
            }
        }, "stackmat");
        thread.setDaemon(true);
    }

    /** Entradas de áudio que podem gravar no formato usado. */
    public static List<String> devices() {
        List<String> out = new ArrayList<>();
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
        for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
            try {
                if (AudioSystem.getMixer(mi).isLineSupported(info)) {
                    out.add(mi.getName());
                }
            } catch (RuntimeException e) {
                // dispositivo com problemas: ignora
            }
        }
        return out;
    }

    /**
     * Abre a entrada com o nome indicado e começa a ler. O {@code listener} é chamado na thread de
     * leitura, por cada pacote válido.
     */
    public static StackmatInput open(String device, Consumer<StackmatDecoder.Packet> listener)
            throws LineUnavailableException {
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
        for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
            if (mi.getName().equals(device)) {
                TargetDataLine line = (TargetDataLine) AudioSystem.getMixer(mi).getLine(info);
                line.open(FORMAT, 4096);
                line.start();
                StackmatInput in = new StackmatInput(line, listener);
                in.thread.start();
                return in;
            }
        }
        throw new LineUnavailableException(I18n.t("Entrada de áudio não encontrada: ") + device);
    }

    /** Verdadeiro se chegou algum pacote válido no último segundo. */
    public boolean hasSignal() {
        return lastPacketNanos != 0 && System.nanoTime() - lastPacketNanos < 1_000_000_000L;
    }

    @Override
    public void close() {
        running = false;
        line.stop();
        line.close();
    }
}
