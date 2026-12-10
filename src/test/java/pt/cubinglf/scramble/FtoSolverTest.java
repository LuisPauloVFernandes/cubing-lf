package pt.cubinglf.scramble;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import pt.cubinglf.puzzle.StickerPuzzle;
import pt.cubinglf.puzzle.StickerPuzzles;

class FtoSolverTest {

    @Test
    void resolveEstadosAleatorios() {
        long t0 = System.currentTimeMillis();
        FtoSolver.warmUp();
        System.out.println("FTO tabelas: " + (System.currentTimeMillis() - t0) + " ms");
        Random rnd = new Random(11);
        FtoSolver solver = new FtoSolver();
        int total = 0;
        int max = 0;
        long time = 0;
        int n = 30;
        for (int k = 0; k < n; k++) {
            FtoSolver.State s = FtoSolver.randomState(rnd);
            long a = System.currentTimeMillis();
            List<Integer> sol = solver.solve(s, 300);
            time += System.currentTimeMillis() - a;
            assertNotNull(sol, "sem solução para o estado " + k);
            FtoSolver.State t = s.copy();
            for (int m : sol) {
                t.apply(m);
            }
            assertTrue(t.isSolved(), "a solução não resolve o estado " + k);
            total += sol.size();
            max = Math.max(max, sol.size());
        }
        System.out.printf("FTO: média %.1f movimentos, máximo %d, %.0f ms por estado%n",
                total / (double) n, max, time / (double) n);
    }

    @Test
    void scrambleProduzOEstadoPeloModeloDeAutocolantes() {
        // O scramble aplicado ao puzzle resolvido tem de dar um estado que a solução (inversa) resolve.
        StickerPuzzle p = StickerPuzzles.fto();
        Random rnd = new Random(3);
        for (int k = 0; k < 5; k++) {
            String scr = FtoSolver.randomStateScramble(rnd);
            int[] st = p.applyScramble(p.solvedState(), scr);
            String[] t = scr.split(" ");
            StringBuilder inv = new StringBuilder();
            for (int i = t.length - 1; i >= 0; i--) {
                inv.append(t[i].endsWith("'") ? t[i].substring(0, t[i].length() - 1) : t[i] + "'").append(' ');
            }
            assertArrayEquals(p.solvedState(), p.applyScramble(st, inv.toString()));
            for (int i = 1; i < t.length; i++) {
                assertTrue(!t[i].replace("'", "").equals(t[i - 1].replace("'", "")), "face repetida: " + scr);
            }
        }
    }
}
