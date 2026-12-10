package pt.cubinglf.scramble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import pt.cubinglf.model.Puzzle;
import pt.cubinglf.model.TrainingMode;

class TrainingScramblesTest {

    private final Scrambler scrambler = new Scrambler(new Random(42));

    private CubieCube after(TrainingMode mode) {
        String s = scrambler.generate(Puzzle.CUBE_3, mode);
        CubieCube c = new CubieCube();
        c.apply(s);
        assertFalse(c.isSolved(), mode + ": " + s);
        return c;
    }

    private static boolean cornerSolved(CubieCube c, int i) {
        return c.cp[i] == i && c.co[i] == 0;
    }

    private static boolean edgeSolved(CubieCube c, int i) {
        return c.ep[i] == i && c.eo[i] == 0;
    }

    private static boolean firstTwoLayers(CubieCube c) {
        for (int i = 4; i < 8; i++) {
            if (!cornerSolved(c, i)) {
                return false;
            }
        }
        for (int i = 4; i < 12; i++) {
            if (!edgeSolved(c, i)) {
                return false;
            }
        }
        return true;
    }

    @Test
    void ultimaCamada() {
        for (int k = 0; k < 10; k++) {
            assertTrue(firstTwoLayers(after(TrainingMode.LL)));
            CubieCube pll = after(TrainingMode.PLL);
            assertTrue(firstTwoLayers(pll));
            for (int i = 0; i < 4; i++) {
                assertEquals(0, pll.co[i]);
                assertEquals(0, pll.eo[i]);
            }
            CubieCube zbll = after(TrainingMode.ZBLL);
            assertTrue(firstTwoLayers(zbll));
            for (int i = 0; i < 4; i++) {
                assertEquals(0, zbll.eo[i]);
            }
            CubieCube ocll = after(TrainingMode.OLL_CORNERS);
            assertTrue(ocll.co[0] + ocll.co[1] + ocll.co[2] + ocll.co[3] > 0);
            CubieCube cll = after(TrainingMode.CLL);
            for (int i = 0; i < 12; i++) {
                assertTrue(edgeSolved(cll, i));
            }
            CubieCube ell = after(TrainingMode.ELL);
            for (int i = 0; i < 8; i++) {
                assertTrue(cornerSolved(ell, i));
            }
        }
    }

    @Test
    void f2lESoPecas() {
        for (int k = 0; k < 10; k++) {
            CubieCube f2l = after(TrainingMode.F2L);
            for (int i = 4; i < 8; i++) {
                assertTrue(edgeSolved(f2l, i), "cruz feita");
            }
            CubieCube lsll = after(TrainingMode.LSLL);
            for (int i : new int[] {5, 6, 7}) {
                assertTrue(cornerSolved(lsll, i));
            }
            for (int i : new int[] {4, 5, 6, 7, 9, 10, 11}) {
                assertTrue(edgeSolved(lsll, i));
            }
            CubieCube corners = after(TrainingMode.CORNERS_ONLY);
            CubieCube edges = after(TrainingMode.EDGES_ONLY);
            for (int i = 0; i < 12; i++) {
                assertTrue(edgeSolved(corners, i));
            }
            for (int i = 0; i < 8; i++) {
                assertTrue(cornerSolved(edges, i));
            }
        }
    }

    /** Menor número de movimentos para resolver as 4 arestas da cruz (procura até 4). */
    private static int crossDistance(CubieCube c, int depth, int max, int lastFace) {
        boolean solved = true;
        for (int i = 0; i < 12; i++) {
            if (c.ep[i] >= 4 && c.ep[i] <= 7 && (c.ep[i] != i || c.eo[i] != 0)) {
                solved = false;
            }
        }
        if (solved) {
            return depth;
        }
        if (depth == max) {
            return Integer.MAX_VALUE;
        }
        int best = Integer.MAX_VALUE;
        for (int m = 0; m < 18; m++) {
            if (m / 3 == lastFace) {
                continue;
            }
            CubieCube n = c.copy();
            n.move(m);
            best = Math.min(best, crossDistance(n, depth + 1, max, m / 3));
        }
        return best;
    }

    @Test
    void cruzFacil() {
        for (int k = 0; k < 5; k++) {
            assertTrue(crossDistance(after(TrainingMode.EASY_CROSS), 0, 4, -1) <= 4);
        }
    }

    @Test
    void subgrupos() {
        assertTrue(scrambler.generate(Puzzle.CUBE_3, TrainingMode.RU).matches("([RU]['2]? ?)+"));
        assertTrue(scrambler.generate(Puzzle.CUBE_3, TrainingMode.LU).matches("([LU]['2]? ?)+"));
        assertTrue(scrambler.generate(Puzzle.CUBE_2, TrainingMode.RU).matches("([RU]['2]? ?)+"));
        assertTrue(scrambler.generate(Puzzle.CUBE_3, TrainingMode.RUF).matches("([RUF]['2]? ?)+"));
    }

    @Test
    void square1FormaDeCubo() {
        Random rnd = new Random(1);
        for (int k = 0; k < 20; k++) {
            Square1Solver.State s = Square1Solver.randomCubeShapeState(rnd);
            assertTrue(s.canSlash(), "em forma de cubo dá sempre para fazer /");
        }
        for (int k = 0; k < 5; k++) {
            assertFalse(scrambler.generate(Puzzle.SQUARE_1, TrainingMode.CUBE_SHAPE).isBlank());
        }
    }

    @Test
    void modoQueNaoSeAplicaUsaOOficial() {
        String s = scrambler.generate(Puzzle.PYRAMINX, TrainingMode.PLL);
        assertFalse(s.isBlank());
    }
}
