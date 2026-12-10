package pt.cubinglf.timer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import pt.cubinglf.timer.StackmatDecoder.Packet;

class StackmatDecoderTest {

    /**
     * Sinal de áudio como o de um Stackmat: série a 1200 baud, nível alto em repouso, com um filtro
     * passa-alto (a placa de som corta a componente contínua) e ruído.
     */
    private static double[] signal(float rate, List<byte[]> packets, boolean invert, double noise, long seed) {
        double spb = rate / 1200.0;
        List<Integer> bits = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            bits.add(1);
        }
        for (byte[] p : packets) {
            for (byte b : p) {
                bits.add(0);
                for (int k = 0; k < 8; k++) {
                    bits.add((b >> k) & 1);
                }
                bits.add(1);
            }
            for (int i = 0; i < 30; i++) {
                bits.add(1); // pausa entre pacotes
            }
        }
        int total = (int) (bits.size() * spb);
        double[] out = new double[total];
        Random rnd = new Random(seed);
        double alpha = 0.995; // passa-alto de 1.ª ordem (corte ~35 Hz a 44,1 kHz)
        double prevIn = invert ? -0.4 : 0.4; // o sinal já estava em repouso antes do início
        double prevOut = 0;
        double lp = 0;
        for (int i = 0; i < total; i++) {
            int bit = bits.get((int) (i / spb));
            double in = (bit == 1) != invert ? 0.4 : -0.4;
            double hp = alpha * (prevOut + in - prevIn);
            prevIn = in;
            prevOut = hp;
            lp += 0.5 * (hp - lp); // passa-baixo da entrada de áudio
            out[i] = lp + rnd.nextGaussian() * noise;
        }
        return out;
    }

    private static List<Packet> decode(float rate, double[] samples) {
        List<Packet> got = new ArrayList<>();
        StackmatDecoder d = new StackmatDecoder(rate, got::add);
        for (double s : samples) {
            d.accept(s);
        }
        return got;
    }

    @ParameterizedTest
    @CsvSource({"44100,false", "44100,true", "48000,false", "48000,true", "22050,true"})
    void descodificaPacotes(float rate, boolean invert) {
        List<byte[]> packets = List.of(
                StackmatDecoder.encode('I', 0, false), // o primeiro pode perder-se enquanto o nível se ajusta
                StackmatDecoder.encode('I', 0, false),
                StackmatDecoder.encode('A', 0, false),
                StackmatDecoder.encode(' ', 1_230, false),
                StackmatDecoder.encode(' ', 65_430, false),
                StackmatDecoder.encode('S', 72_345, true));
        List<Packet> got = decode(rate, signal(rate, packets, invert, 0.02, 1));
        assertTrue(got.size() >= 5, got.toString());
        assertEquals(List.of(new Packet('I', 0), new Packet('A', 0), new Packet(' ', 1_230),
                new Packet(' ', 65_430), new Packet('S', 72_345)), got.subList(got.size() - 5, got.size()));
    }

    /** Um solve completo, a chegar como áudio PCM de 16 bits em blocos (como numa placa de som). */
    @Test
    void solveCompletoEmPcm() {
        List<byte[]> packets = new ArrayList<>();
        packets.add(StackmatDecoder.encode('I', 0, false));
        packets.add(StackmatDecoder.encode('C', 0, false));
        packets.add(StackmatDecoder.encode('A', 0, false));
        for (long t = 0; t <= 9_870; t += 470) {
            packets.add(StackmatDecoder.encode(' ', t, false));
        }
        packets.add(StackmatDecoder.encode('S', 9_870, false));
        packets.add(StackmatDecoder.encode('S', 9_870, false));
        double[] s = signal(44100, packets, true, 0.01, 7);
        byte[] pcm = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            short v = (short) Math.max(-32768, Math.min(32767, Math.round(s[i] * 32767)));
            pcm[2 * i] = (byte) v;
            pcm[2 * i + 1] = (byte) (v >> 8);
        }
        List<Packet> got = new ArrayList<>();
        StackmatDecoder d = new StackmatDecoder(44100, got::add);
        for (int off = 0; off < pcm.length; off += 2048) {
            int len = Math.min(2048, pcm.length - off);
            d.acceptPcm16(java.util.Arrays.copyOfRange(pcm, off, off + len), len);
        }
        assertTrue(got.size() >= packets.size() - 1, got.size() + " de " + packets.size());
        assertEquals(new Packet('S', 9_870), got.get(got.size() - 1));
        assertTrue(got.stream().anyMatch(Packet::ready));
        assertEquals(9_870 / 470 + 1, got.stream().filter(Packet::running).count());
    }

    @Test
    void ruidoSemSinalNaoDaPacotes() {
        Random rnd = new Random(3);
        double[] noise = new double[44100 * 3];
        for (int i = 0; i < noise.length; i++) {
            noise[i] = rnd.nextGaussian() * 0.3;
        }
        assertTrue(decode(44100, noise).isEmpty());
    }

    @Test
    void validaSomaDeControlo() {
        byte[] ok = StackmatDecoder.encode('S', 9_870, false);
        assertEquals(new Packet('S', 9_870), StackmatDecoder.parse(ok));
        ok[3]++; // muda um algarismo sem corrigir a soma
        assertNull(StackmatDecoder.parse(ok));
        assertNull(StackmatDecoder.parse("X01234@\n\r".getBytes()));
    }
}
