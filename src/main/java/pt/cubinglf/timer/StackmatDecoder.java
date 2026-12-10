package pt.cubinglf.timer;

import java.io.ByteArrayOutputStream;
import java.util.function.Consumer;

/**
 * Descodifica o sinal de um Stackmat (gerações 2 a 5) ligado à entrada de áudio.
 *
 * <p>O Stackmat envia, continuamente, pacotes série a 1200 baud (8 bits, sem paridade, 1 stop bit):
 * estado, 5 algarismos M SS cc (ou 6, com milésimos, nos modelos mais recentes), soma de controlo
 * (64 + soma dos algarismos), LF e CR. O estado é um de:
 * <ul>
 *   <li>{@code ' '} a contar; {@code 'S'} parado; {@code 'I'} reposto a zero;</li>
 *   <li>{@code 'A'} as duas mãos pousadas tempo suficiente (pronto a começar);</li>
 *   <li>{@code 'L'}, {@code 'R'} uma mão pousada; {@code 'C'} as duas mãos pousadas (ainda não pronto).</li>
 * </ul>
 *
 * <p>O nível lógico reconstrói-se a partir dos flancos (subidas e descidas bruscas do sinal). Como a polaridade
 * depende do cabo, correm dois descodificadores (normal e invertido); só passam pacotes com a soma de
 * controlo certa.
 */
public final class StackmatDecoder {

    /** Um pacote válido: estado e tempo em milissegundos. */
    public record Packet(char status, long millis) {

        public boolean running() {
            return status == ' ';
        }

        public boolean stopped() {
            return status == 'S';
        }

        public boolean reset() {
            return status == 'I';
        }

        /** As duas mãos pousadas e pronto a começar (luz verde). */
        public boolean ready() {
            return status == 'A';
        }

        /** Alguma mão pousada, mas ainda não pronto. */
        public boolean handsOn() {
            return status == 'L' || status == 'R' || status == 'C';
        }
    }

    private static final int BAUD = 1200;

    private final Uart normal;
    private final Uart inverted;
    private final double[] history;
    private int pos;
    private double peak = 0.02;

    /**
     * @param sampleRate taxa de amostragem da entrada de áudio (ex.: 44100)
     * @param listener   recebe cada pacote válido
     */
    public StackmatDecoder(float sampleRate, Consumer<Packet> listener) {
        double samplesPerBit = sampleRate / BAUD;
        normal = new Uart(samplesPerBit, listener);
        inverted = new Uart(samplesPerBit, listener);
        history = new double[Math.max(1, (int) Math.round(samplesPerBit / 8))];
    }

    /**
     * Recebe uma amostra (entre -1 e 1). Os flancos detetam-se pela variação do sinal em ~1/8 de bit:
     * a entrada de áudio corta a componente contínua, e o nível em si vai derivando para zero.
     */
    public void accept(double sample) {
        double diff = sample - history[pos];
        history[pos] = sample;
        pos = (pos + 1) % history.length;
        peak = Math.max(Math.abs(diff), peak * 0.9998); // envolvente que decai devagar
        double threshold = Math.max(0.01, peak * 0.3);
        int level = diff > threshold ? 1 : diff < -threshold ? 0 : -1; // -1 = mantém
        normal.accept(level);
        inverted.accept(level < 0 ? -1 : 1 - level);
    }

    /** Recebe amostras PCM de 16 bits com sinal, little-endian, mono. */
    public void acceptPcm16(byte[] buf, int len) {
        for (int i = 0; i + 1 < len; i += 2) {
            short v = (short) ((buf[i] & 0xFF) | (buf[i + 1] << 8));
            accept(v / 32768.0);
        }
    }

    /** Receptor série por software: procura bits de início e lê os bytes a meio de cada bit. */
    private static final class Uart {
        private final double spb;
        private final Consumer<Packet> listener;
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private int level = 1;
        private long n;
        private long byteStart = -1;
        private int bit;
        private int value;
        private long lastByteEnd;

        Uart(double samplesPerBit, Consumer<Packet> listener) {
            this.spb = samplesPerBit;
            this.listener = listener;
        }

        void accept(int newLevel) {
            int previous = level;
            if (newLevel >= 0) {
                level = newLevel;
            }
            n++;
            if (byteStart < 0) {
                if (previous == 1 && level == 0) { // flanco de descida: bit de início
                    if (bytes.size() > 0 && n - lastByteEnd > spb * 20) {
                        bytes.reset(); // pausa longa: começa um pacote novo
                    }
                    byteStart = n;
                    bit = 0;
                    value = 0;
                }
                return;
            }
            // Amostra a meio do bit: início = 0, dados = 1..8, stop = 9.
            double target = byteStart + spb * (bit + 0.5);
            if (n < target) {
                return;
            }
            if (bit == 0) {
                if (level != 0) {
                    byteStart = -1; // falso início
                    return;
                }
            } else if (bit <= 8) {
                value |= level << (bit - 1);
            } else {
                byteStart = -1;
                lastByteEnd = n;
                if (level == 1) {
                    receive(value);
                } else {
                    bytes.reset(); // erro de enquadramento
                }
                return;
            }
            bit++;
        }

        private void receive(int b) {
            bytes.write(b);
            if (b == '\r') {
                Packet p = parse(bytes.toByteArray());
                bytes.reset();
                if (p != null) {
                    listener.accept(p);
                }
            } else if (bytes.size() > 16) {
                bytes.reset();
            }
        }
    }

    /** Interpreta um pacote (já com o CR final); devolve null se for inválido. */
    static Packet parse(byte[] data) {
        int len = data.length;
        if (len < 2 || data[len - 1] != '\r' || data[len - 2] != '\n') {
            return null;
        }
        int body = len - 2; // estado + algarismos + soma
        int digits = body - 2;
        if (digits != 5 && digits != 6) {
            return null;
        }
        char status = (char) data[0];
        if (" ACILRS".indexOf(status) < 0) {
            return null;
        }
        int sum = 0;
        int[] d = new int[digits];
        for (int i = 0; i < digits; i++) {
            int c = data[1 + i];
            if (c < '0' || c > '9') {
                return null;
            }
            d[i] = c - '0';
            sum += d[i];
        }
        if ((data[1 + digits] & 0xFF) != 64 + sum) {
            return null;
        }
        long ms = d[0] * 60_000L + (d[1] * 10 + d[2]) * 1000L;
        ms += digits == 5 ? (d[3] * 10 + d[4]) * 10L : d[3] * 100L + d[4] * 10L + d[5];
        return new Packet(status, ms);
    }

    /** Pacote em bytes (útil para testes): estado e tempo, com 5 ou 6 algarismos. */
    static byte[] encode(char status, long millis, boolean thousandths) {
        long m = millis / 60_000;
        long s = millis / 1000 % 60;
        String digits = thousandths
                ? String.format("%d%02d%03d", m, s, millis % 1000)
                : String.format("%d%02d%02d", m, s, millis % 1000 / 10);
        int sum = 0;
        for (char c : digits.toCharArray()) {
            sum += c - '0';
        }
        String text = status + digits + (char) (64 + sum) + "\n\r";
        return text.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
    }
}
