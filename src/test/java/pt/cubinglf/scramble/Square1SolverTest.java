package pt.cubinglf.scramble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import pt.cubinglf.puzzle.Square1;

class Square1SolverTest {

    @Test
    void solucaoResolveEstadosAleatorios() {
        Square1Solver solver = new Square1Solver();
        Random rnd = new Random(9);
        long start = System.nanoTime();
        int total = 0;
        for (int t = 0; t < 30; t++) {
            Square1Solver.State s = Square1Solver.randomState(rnd);
            List<Square1Solver.Step> sol = solver.solve(s, rnd, 8);
            assertNotNull(sol);
            Square1Solver.State c = s.copy();
            for (Square1Solver.Step st : sol) {
                c.turn(st.x(), st.y());
                if (st.slash()) {
                    assertTrue(c.canSlash());
                    c.slash();
                }
                if (st.slash()) {
                    total++;
                }
            }
            assertTrue(c.isSolved());
        }
        System.out.println("Square-1: 30 estados, média de " + total / 30.0 + " barras, "
                + (System.nanoTime() - start) / 1_000_000 + " ms");
    }

    @Test
    void scrambleLevaAoEstadoAleatorioNoModeloDeDesenho() {
        Random rnd = new Random(4);
        for (int t = 0; t < 20; t++) {
            Random copy = new Random(1000 + t);
            Square1Solver.State expected = Square1Solver.randomState(copy);
            String scramble = format(expected);
            Square1 model = Square1.fromScramble(scramble);
            for (int i = 0; i < 12; i++) {
                assertEquals(expected.p[i], model.topPiece(i), scramble);
                assertEquals(expected.p[12 + i], model.bottomPiece(i), scramble);
            }
            assertEquals(expected.middle, model.middleFlipped());
        }
        // e o gerador completo produz scrambles válidos
        for (int t = 0; t < 10; t++) {
            String s = Square1Solver.randomStateScramble(rnd);
            assertTrue(s.matches("(\\(-?\\d,-?\\d\\)|/)( (\\(-?\\d,-?\\d\\)|/))*"), s);
            Square1.fromScramble(s);
        }
    }

    /** Scramble que produz o estado dado (via solver), usando a mesma rotina que a aplicação. */
    private static String format(Square1Solver.State target) {
        Square1Solver solver = new Square1Solver();
        List<Square1Solver.Step> sol = solver.solve(target, new Random(1), 4);
        // inverso manual: (x,y)/ ... -> / (-x,-y) ...
        StringBuilder sb = new StringBuilder();
        for (int i = sol.size() - 1; i >= 0; i--) {
            Square1Solver.Step st = sol.get(i);
            if (st.slash()) {
                sb.append(" /");
            }
            sb.append(" (").append(-st.x()).append(',').append(-st.y()).append(')');
        }
        return sb.toString().replaceAll("\\((-?)(\\d{2,})", "($1$2").trim();
    }
}
