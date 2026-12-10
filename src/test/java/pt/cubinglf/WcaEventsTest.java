package pt.cubinglf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pt.cubinglf.model.Penalty;
import pt.cubinglf.model.Puzzle;
import pt.cubinglf.model.Solve;
import pt.cubinglf.model.TimeFormat;
import pt.cubinglf.puzzle.FewestMoves;
import pt.cubinglf.puzzle.PuzzleModels;
import pt.cubinglf.puzzle.StickerPuzzle;
import pt.cubinglf.scramble.Scrambler;
import pt.cubinglf.stats.Stats;
import pt.cubinglf.storage.SolveStore;

/** Modalidades WCA acrescentadas: 4BLD, 5BLD, Multi-cegas e Menos movimentos. */
class WcaEventsTest {

    private final Scrambler scrambler = new Scrambler(new SecureRandom());

    private static String inverse(String scramble) {
        List<String> out = new ArrayList<>();
        for (String t : scramble.trim().split("\\s+")) {
            out.add(t.endsWith("'") ? t.substring(0, t.length() - 1) : t.endsWith("2") ? t : t + "'");
        }
        Collections.reverse(out);
        return String.join(" ", out);
    }

    @Test
    void categoriasDoCubo() {
        assertEquals(Puzzle.CUBE_4, Puzzle.CUBE_4_BLD.cubeCategory());
        assertEquals(Puzzle.CUBE_5, Puzzle.CUBE_5_BLD.cubeCategory());
        assertEquals(Puzzle.CUBE_3, Puzzle.CUBE_3_MBLD.cubeCategory());
        assertEquals(Puzzle.CUBE_3, Puzzle.CUBE_3_FMC.cubeCategory());
        assertFalse(Puzzle.cubeCategories().contains(Puzzle.CUBE_4_BLD));
        assertTrue(Puzzle.CUBE_3_MBLD.isBlind());
        assertFalse(Puzzle.CUBE_3_FMC.isBlind());
    }

    @Test
    void scramblesAsCegasTemOrientacao() {
        StickerPuzzle four = PuzzleModels.get(Puzzle.CUBE_4_BLD);
        StickerPuzzle five = PuzzleModels.get(Puzzle.CUBE_5_BLD);
        for (int i = 0; i < 20; i++) {
            String s4 = scrambler.generate(Puzzle.CUBE_4_BLD);
            four.applyScramble(four.solvedState(), s4); // lança exceção se houver um movimento desconhecido
            String s5 = scrambler.generate(Puzzle.CUBE_5_BLD);
            five.applyScramble(five.solvedState(), s5);
            assertFalse(s5.matches(".*\\b[xyz]\\b.*"), "5BLD usa 3Rw/3Fw/3Uw: " + s5);
        }
        // a rotação x roda o cubo inteiro como um R
        int[] a = four.applyScramble(four.solvedState(), "x");
        int[] b = four.applyScramble(four.solvedState(), "R 3Lw'");
        assertEquals(java.util.Arrays.toString(b), java.util.Arrays.toString(a));
    }

    @Test
    void scrambleDoFmc() {
        for (int i = 0; i < 10; i++) {
            String s = scrambler.generate(Puzzle.CUBE_3_FMC);
            assertTrue(s.startsWith("R' U' F "), s);
            assertTrue(s.endsWith(" R' U' F"), s);
            String[] t = s.split(" ");
            assertFalse(t[3].startsWith("F") || t[3].startsWith("B"), s);
            assertFalse(t[t.length - 4].startsWith("R") || t[t.length - 4].startsWith("L"), s);
            FewestMoves.Check c = FewestMoves.check(s, inverse(s));
            assertTrue(c.solves());
            assertEquals(t.length, c.moves());
        }
    }

    @Test
    void verificacaoDaSolucao() {
        String scramble = "R U F";
        assertTrue(FewestMoves.check(scramble, "F' U' R'").valid());
        FewestMoves.Check rot = FewestMoves.check(scramble, "F' x B' R’ y"); // depois de x, a face U fica atrás (B)
        assertTrue(rot.valid(), "rotações não contam e o cubo pode acabar noutra orientação");
        assertEquals(3, rot.moves());
        assertFalse(FewestMoves.check(scramble, "F' U' R").solves());
        assertNotNull(FewestMoves.check(scramble, "M F' U' R'").error(), "M não é permitido");
        assertTrue(FewestMoves.check("Rw", "L' x'").valid(), "Rw = x L, por isso L' x' resolve; x conta 0");
        assertEquals(1, FewestMoves.check("Rw", "L' x'").moves());
        assertEquals(1, FewestMoves.check("Rw", "Rw'").moves(), "Rw conta 1 movimento");
        assertTrue(FewestMoves.check("Rw", "Rw'").valid());
        assertFalse(FewestMoves.check("R", "Rw' x").solves(), "R Rw' deixa a camada do meio rodada");
    }

    @Test
    void resultadoDoMultiCegas() {
        assertEquals(8, Solve.MultiResult.parse("9/10").points());
        assertFalse(Solve.MultiResult.parse("2/2").isDnf());
        assertTrue(Solve.MultiResult.parse("1/2").isDnf(), "1/2 é DNF");
        assertFalse(Solve.MultiResult.parse("2/4").isDnf(), "0 pontos com 2 resolvidos vale");
        assertTrue(Solve.MultiResult.parse("2/5").isDnf(), "pontos negativos");
        assertEquals(null, Solve.MultiResult.parse("3/2"));
        assertEquals(3_600_000, Solve.MultiResult.timeLimitMillis(10));
        assertEquals(1_200_000, Solve.MultiResult.timeLimitMillis(2));

        Solve a = mbld("9/10", 3_000_000); // 8 pontos em 50:00
        Solve b = mbld("8/8", 2_400_000); // 8 pontos em 40:00 — melhor
        Solve c = mbld("7/7", 1_000_000); // 7 pontos
        Solve d = mbld("1/2", 300_000); // DNF
        assertEquals(b.effectiveMillis(), Stats.best(List.of(a, b, c, d)));
        assertTrue(d.isDnf());
        assertEquals("9/10 50:00", TimeFormat.format(a));
        assertEquals("DNF(1/2 5:00)", TimeFormat.format(d));
        assertEquals("8 pts 40:00", TimeFormat.format(Puzzle.CUBE_3_MBLD, b.effectiveMillis()));
    }

    private static Solve mbld(String result, long ms) {
        return new Solve(Puzzle.CUBE_3_MBLD, 0, ms, Penalty.NONE, "R\nU", 1, "", "", "", result);
    }

    @Test
    void movimentosDoFmc() {
        Solve a = fmc(28);
        Solve b = fmc(30);
        Solve c = fmc(27);
        assertEquals("28", TimeFormat.format(a));
        assertEquals("28.33", TimeFormat.format(Puzzle.CUBE_3_FMC, Stats.mean(List.of(a, b, c))));
        assertEquals("DNF", TimeFormat.format(a.withPenalty(Penalty.DNF)));
        assertEquals("27", TimeFormat.format(Puzzle.CUBE_3_FMC, Stats.best(List.of(a, b, c))));
    }

    private static Solve fmc(int moves) {
        return new Solve(Puzzle.CUBE_3_FMC, 0, moves * 1000L, Penalty.NONE, "R", 1, "", "", "", "R'");
    }

    @Test
    void detalheFicaGravado(@TempDir Path dir) throws Exception {
        SolveStore store = new SolveStore(dir.resolve("tempos.tsv"));
        store.add(new Solve(Puzzle.CUBE_3_FMC, 1, 28_000, Penalty.NONE, "R' U' F", 1, "", "", "", "F' U\nR"));
        store.add(mbld("9/10", 3_000_000));
        store.save();
        SolveStore again = new SolveStore(dir.resolve("tempos.tsv"));
        assertEquals(0, again.load());
        assertEquals("F' U\nR", again.forPuzzle(Puzzle.CUBE_3_FMC).get(0).detail());
        assertEquals("9/10", again.forPuzzle(Puzzle.CUBE_3_MBLD).get(0).detail());
        assertEquals("R\nU", again.forPuzzle(Puzzle.CUBE_3_MBLD).get(0).scramble());
    }

    @Test
    void multiCegasGeraVariosScrambles() {
        String s = scrambler.multiBlind(4);
        assertEquals(4, s.split("\n").length);
    }
}
