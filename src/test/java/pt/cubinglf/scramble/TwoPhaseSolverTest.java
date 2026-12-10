package pt.cubinglf.scramble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import pt.cubinglf.puzzle.StickerPuzzle;
import pt.cubinglf.puzzle.StickerPuzzles;

class TwoPhaseSolverTest {

    @Test
    void movimentosDasPecasBatemCertoComOMotorGeometrico() {
        StickerPuzzle geo = StickerPuzzles.cube(3);
        Random rnd = new Random(7);
        for (int t = 0; t < 50; t++) {
            StringBuilder alg = new StringBuilder();
            for (int i = 0; i < 25; i++) {
                alg.append(CubieCube.name(rnd.nextInt(18))).append(' ');
            }
            CubieCube c = new CubieCube();
            c.apply(alg.toString());
            String expected = c.toFacelets();
            String actual = geo.facelets(geo.applyScramble(geo.solvedState(), alg.toString()));
            assertEquals(expected, actual, alg.toString());
        }
    }

    @Test
    void resolveCubosAleatorios() {
        TwoPhaseSolver solver = new TwoPhaseSolver();
        Random rnd = new Random(1);
        long start = System.nanoTime();
        for (int t = 0; t < 30; t++) {
            CubieCube c = CubieCube.random(rnd);
            List<Integer> sol = solver.solve(c, 22);
            assertNotNull(sol);
            assertTrue(sol.size() <= 22);
            CubieCube d = c.copy();
            for (int m : sol) {
                d.move(m);
            }
            assertTrue(d.isSolved());
        }
        long ms = (System.nanoTime() - start) / 1_000_000;
        System.out.println("30 cubos resolvidos em " + ms + " ms");
    }

    @Test
    void scrambleProduzOEstadoPedido() {
        Random rnd = new Random(3);
        for (int t = 0; t < 10; t++) {
            String scramble = TwoPhaseSolver.randomStateScramble(rnd);
            CubieCube c = new CubieCube();
            c.apply(scramble);
            assertTrue(!c.isSolved());
            String[] moves = scramble.split(" ");
            assertTrue(moves.length >= 2 && moves.length <= 22, scramble);
        }
    }
}
