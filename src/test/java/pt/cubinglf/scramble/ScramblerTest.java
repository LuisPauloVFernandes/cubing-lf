package pt.cubinglf.scramble;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;

import org.junit.jupiter.api.Test;

import pt.cubinglf.model.Puzzle;
import pt.cubinglf.puzzle.Clock;
import pt.cubinglf.puzzle.Square1;
import pt.cubinglf.puzzle.StickerPuzzle;
import pt.cubinglf.puzzle.StickerPuzzles;

class ScramblerTest {

    private final Scrambler scrambler = new Scrambler(new Random(42));

    @org.junit.jupiter.api.BeforeAll
    static void rapido() {
        FourSolver.searchMillis = 0;
    }

    @Test
    void cubo3x3DeEstadoAleatorio() {
        for (int t = 0; t < 20; t++) {
            String[] moves = scrambler.generate(Puzzle.CUBE_3).split(" ");
            assertTrue(moves.length >= 15 && moves.length <= 22, String.join(" ", moves));
            for (int i = 0; i < moves.length; i++) {
                assertTrue(moves[i].matches("[UDRLFB]['2]?"), moves[i]);
                if (i > 0) {
                    assertFalse(moves[i].charAt(0) == moves[i - 1].charAt(0), String.join(" ", moves));
                }
            }
        }
    }

    @Test
    void bldTerminaComOrientacaoLarga() {
        for (int t = 0; t < 20; t++) {
            String s = scrambler.generate(Puzzle.CUBE_3_BLD);
            assertTrue(s.matches("[UDRLFB]['2]?( [UDRLFB]['2]?)*( (Rw|Fw)['2]?)?( Uw['2]?)?"), s);
        }
    }

    @Test
    void cubo2x2DeEstadoAleatorio() {
        StickerPuzzle c2 = StickerPuzzles.cube(2);
        for (int t = 0; t < 20; t++) {
            String s = scrambler.generate(Puzzle.CUBE_2);
            String[] moves = s.split(" ");
            assertTrue(moves.length >= 4 && moves.length <= 11, s);
            for (String m : moves) {
                assertTrue(m.matches("[RUF]['2]?"), m);
            }
            assertFalse(Arrays.equals(c2.solvedState(), c2.applyScramble(c2.solvedState(), s)));
        }
    }

    @Test
    void pyraminxESkewbDeEstadoAleatorio() {
        for (int t = 0; t < 20; t++) {
            String pyra = scrambler.generate(Puzzle.PYRAMINX);
            assertTrue(pyra.matches("[ULRB]'?( [ULRB]'?){5,10}( [ulrb]'?)*"), pyra);
            String skewb = scrambler.generate(Puzzle.SKEWB);
            assertTrue(skewb.matches("[RULB]'?( [RULB]'?){6,10}"), skewb);
        }
    }

    @Test
    void solverPequenoResolveDeFacto() {
        StickerPuzzle skewb = StickerPuzzles.skewb();
        Random rnd = new Random(5);
        MitmSolver solver = Scrambler.Small.skewb();
        for (int t = 0; t < 10; t++) {
            int[] s = skewb.solvedState();
            String[] moves = {"R", "R'", "U", "U'", "L", "L'", "B", "B'"};
            for (int i = 0; i < 50; i++) {
                s = skewb.apply(s, moves[rnd.nextInt(8)]);
            }
            for (String m : solver.solve(s)) {
                s = skewb.apply(s, m);
            }
            assertArrayEquals(skewb.solvedState(), s);
        }
    }

    @Test
    void cubosGrandesUsamCamadasLargasValidas() {
        for (String m : scrambler.generate(Puzzle.CUBE_4).split(" ")) {
            assertTrue(m.matches("[UDRLFB]['2]?|[URF]w['2]?"), m); // no 4x4 não há Lw, Dw, Bw
        }
        for (String m : scrambler.generate(Puzzle.CUBE_7).split(" ")) {
            assertTrue(m.matches("[UDRLFB]['2]?|[UDRLFB]w['2]?|3[UDRLFB]w['2]?"), m);
        }
        assertEquals(100, scrambler.generate(Puzzle.CUBE_7).split(" ").length);
    }

    @Test
    void megaminxTem7Linhas() {
        String[] lines = scrambler.generate(Puzzle.MEGAMINX).split("\n");
        assertEquals(7, lines.length);
        for (String line : lines) {
            assertTrue(line.matches("(R(\\+\\+|--) D(\\+\\+|--) ){5}U'?"), line);
            assertEquals(line.endsWith("U'"), line.contains("D-- U'"));
        }
    }

    @Test
    void square1EClock() {
        String sq = scrambler.generate(Puzzle.SQUARE_1);
        assertTrue(sq.matches("\\(-?\\d,-?\\d\\)( /( \\(-?\\d,-?\\d\\))?)*"), sq);
        int slashes = sq.length() - sq.replace("/", "").length();
        assertTrue(slashes >= 6 && slashes <= 20, sq);
        Square1.fromScramble(sq); // não pode falhar (todas as "/" são possíveis)

        String clock = scrambler.generate(Puzzle.CLOCK);
        assertTrue(clock.matches("UR\\d[+-] DR\\d[+-] DL\\d[+-] UL\\d[+-] U\\d[+-] R\\d[+-] D\\d[+-] L\\d[+-] ALL\\d[+-] y2"
                + " U\\d[+-] R\\d[+-] D\\d[+-] L\\d[+-] ALL\\d[+-]"), clock);
        Clock.fromScramble(clock);
    }

    @Test
    void todosOsPuzzlesGeramScramble() {
        for (Puzzle p : Puzzle.values()) {
            assertFalse(scrambler.generate(p).isBlank(), p.name());
        }
    }
}
