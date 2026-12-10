package pt.cubinglf.scramble;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import pt.cubinglf.puzzle.StickerPuzzle;
import pt.cubinglf.puzzle.StickerPuzzles;

class FourSolverTest {

    @BeforeAll
    static void rapido() {
        FourSolver.searchMillis = 0; // uma só tentativa por scramble nos testes
    }

    @Test
    void solucaoResolveEstadosAleatorios() {
        StickerPuzzle p = StickerPuzzles.cube(4);
        Random rnd = new Random(21);
        long start = System.nanoTime();
        int total = 0;
        for (int t = 0; t < 8; t++) {
            int[] state = FourSolver.randomState(rnd);
            List<String> sol = new FourSolver().solve(state, rnd);
            int[] s = state;
            for (String m : sol) {
                assertTrue(m.matches("[UDRLFB]['2]?|[URF]w['2]?"), m);
                s = p.apply(s, m);
            }
            assertArrayEquals(p.solvedState(), s, "não resolveu o estado " + t);
            total += FourSolver.simplify(sol).size();
        }
        System.out.println("4x4: 8 estados, média " + total / 8.0 + " movimentos, "
                + (System.nanoTime() - start) / 1_000_000 + " ms");
    }

    @Test
    void scrambleProduzUmEstadoAleatorio() {
        StickerPuzzle p = StickerPuzzles.cube(4);
        Random rnd = new Random(8);
        String s = FourSolver.randomStateScramble(rnd);
        int[] st = p.applyScramble(p.solvedState(), s);
        assertTrue(!Arrays.equals(p.solvedState(), st));
        assertTrue(s.split(" ").length <= 70, s);
        // A esquina DBL nunca se move (só Uw, Rw, Fw como movimentos largos).
        for (String m : s.split(" ")) {
            assertTrue(m.matches("[UDRLFB]['2]?|[URF]w['2]?"), m);
        }
    }

    @Test
    void simplificacaoJuntaMovimentosIguais() {
        assertTrue(FourSolver.simplify(List.of("R", "R", "U", "Rw", "Rw'", "F2", "F2")).equals(List.of("R2", "U")));
    }
}
