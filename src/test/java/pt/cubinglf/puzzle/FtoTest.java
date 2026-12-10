package pt.cubinglf.puzzle;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import pt.cubinglf.model.Puzzle;
import pt.cubinglf.scramble.Scrambler;

class FtoTest {

    private final StickerPuzzle fto = StickerPuzzles.fto();
    private static final String[] MOVES = {"U", "R", "L", "F", "D", "BL", "BR", "B"};

    @Test
    void temNoveAutocolantesPorFace() {
        assertEquals(72, fto.size());
        int[] count = new int[8];
        for (int f : fto.solvedState()) {
            count[f]++;
        }
        assertArrayEquals(new int[] {9, 9, 9, 9, 9, 9, 9, 9}, count);
    }

    @Test
    void cadaMovimentoTemOrdemTresEOInversoDesfaz() {
        int[] solved = fto.solvedState();
        for (String m : MOVES) {
            int[] once = fto.apply(solved, m);
            assertFalse(java.util.Arrays.equals(solved, once), m);
            assertArrayEquals(solved, fto.applyScramble(solved, m + " " + m + " " + m), m + " x3");
            assertArrayEquals(solved, fto.applyScramble(solved, m + " " + m + "'"), m + " " + m + "'");
            int changed = 0;
            for (int i = 0; i < solved.length; i++) {
                if (once[i] != solved[i]) {
                    changed++;
                }
            }
            // A própria face roda (mas é toda da mesma cor); mudam as tiras das faces vizinhas.
            assertTrue(changed >= 9, m + ": " + changed);
        }
    }

    @Test
    void uNoSentidoHorarioVistoDeCimaLevaRParaL() {
        int[] s = fto.apply(fto.solvedState(), "U");
        String f = fto.facelets(s);
        // Faces: U R L F D BL BR B (índices 0..7), 9 autocolantes cada.
        String l = f.substring(18, 27);
        assertTrue(l.contains("R"), "a face L recebe autocolantes de R: " + l);
        String r = f.substring(9, 18);
        assertTrue(r.contains("B"), "a face R recebe autocolantes de B: " + r);
    }

    @Test
    void scrambleDe30MovimentosAleatoriosValido() {
        Scrambler sc = new Scrambler(new Random(5));
        for (int k = 0; k < 20; k++) {
            String s = sc.generate(Puzzle.FTO, pt.cubinglf.model.TrainingMode.FTO_MOVES);
            String[] t = s.split(" ");
            assertEquals(30, t.length, s);
            for (int i = 1; i < t.length; i++) {
                assertFalse(t[i].replace("'", "").equals(t[i - 1].replace("'", "")), "face repetida: " + s);
            }
            assertNotNull(fto.applyScramble(fto.solvedState(), s));
        }
    }

    @Test
    void planificacaoTemDoisQuadrados() {
        double[] b = fto.bounds();
        double w = b[2] - b[0];
        double h = b[3] - b[1];
        assertTrue(w > 2 * h && w < 2.4 * h, "dois quadrados lado a lado: " + w + " x " + h);
    }
}
