package pt.cubinglf.stats;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pt.cubinglf.model.Penalty;
import pt.cubinglf.model.Puzzle;
import pt.cubinglf.model.Solve;
import pt.cubinglf.model.TimeFormat;
import pt.cubinglf.storage.SolveStore;

class HistoryStatsTest {

    private static Solve s(long ms) {
        return new Solve(Puzzle.CUBE_3, 0, ms, Penalty.NONE, "R U");
    }

    private static Solve dnf(long ms) {
        return new Solve(Puzzle.CUBE_3, 0, ms, Penalty.DNF, "R U");
    }

    @Test
    void medianaPiorEDesvio() {
        List<Solve> l = List.of(s(10_000), s(12_000), s(14_000), dnf(9_000));
        assertEquals(Solve.DNF_VALUE, Stats.worst(l));
        assertEquals(13_000, Stats.median(l));
        assertEquals(12_000, Stats.median(l.subList(0, 3)));
        assertEquals(2_000, Stats.standardDeviation(l)); // 10, 12, 14 → desvio 2
        assertEquals(TimeFormat.NO_VALUE, Stats.median(List.of()));
    }

    @Test
    void mediasMoveis() {
        List<Solve> l = List.of(s(10_000), s(20_000), s(30_000), s(40_000));
        assertArrayEquals(new long[] {TimeFormat.NO_VALUE, TimeFormat.NO_VALUE, 20_000, 30_000}, Stats.rolling(l, 3));
    }

    @Test
    void recordes() {
        List<Solve> l = new ArrayList<>(List.of(s(15_000)));
        assertTrue(Stats.newRecords(l, 5).isEmpty(), "o primeiro solve não é recorde");
        l.add(s(16_000));
        assertTrue(Stats.newRecords(l, 5).isEmpty());
        l.add(s(14_000));
        assertEquals(List.of(new Stats.Record("single", 14_000)), Stats.newRecords(l, 5));
        l.add(dnf(1_000));
        assertTrue(Stats.newRecords(l, 5).isEmpty(), "um DNF nunca é recorde");
        l.add(s(15_000));
        l.add(s(13_000)); // ao5 antes: 15, 15, 16 → 15.33; agora 14, 15, 16 → 15.00
        List<Stats.Record> r = Stats.newRecords(l, 5);
        assertEquals("single", r.get(0).name());
        assertEquals(2, r.size());
        assertEquals("ao5", r.get(1).name());
        assertEquals(15_000, r.get(1).value());
    }

    @Test
    void lerTempoEscrito() {
        assertEquals(12_340, TimeFormat.parse("12.34"));
        assertEquals(12_340, TimeFormat.parse("12,34"));
        assertEquals(62_340, TimeFormat.parse("1:02.34"));
        assertEquals(12_340, TimeFormat.parse("1234"));
        assertEquals(62_340, TimeFormat.parse("10234"));
        assertEquals(9_000, TimeFormat.parse("9.0"));
        assertEquals(90, TimeFormat.parse("9")); // só algarismos: os dois últimos são centésimos
        assertEquals(12_345, TimeFormat.parse("12.345"));
        assertEquals(TimeFormat.NO_VALUE, TimeFormat.parse("abc"));
        assertEquals(TimeFormat.NO_VALUE, TimeFormat.parse("1:75.00"));
        assertEquals(TimeFormat.NO_VALUE, TimeFormat.parse("0"));
    }

    @Test
    void ficheiroComSessoesELeituraDoFormatoAntigo(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("tempos.tsv");
        Files.writeString(f, "puzzle\tdata\ttempo_ms\tpenalizacao\tscramble\nCUBE_3\t5\t12340\tNONE\tR U\n");
        SolveStore store = new SolveStore(f);
        assertEquals(0, store.load());
        assertEquals(1, store.forSession(Puzzle.CUBE_3, 1).size());
        store.add(new Solve(Puzzle.CUBE_3, 6, 9000, Penalty.PLUS_TWO, "F\nB", 2, "bom\tsolve", "", ""));
        store.add(new Solve(Puzzle.CUBE_3, 7, 5000, Penalty.NONE, "R U", 1, "", "pll", "abc123"));
        store.save();

        SolveStore again = new SolveStore(f);
        assertEquals(0, again.load());
        assertEquals(2, again.lastSession(Puzzle.CUBE_3));
        Solve back = again.forSession(Puzzle.CUBE_3, 2).get(0);
        assertEquals("F\nB", back.scramble());
        assertEquals("bom solve", back.comment());
        assertEquals(Penalty.PLUS_TWO, back.penalty());
        assertEquals(1, again.forSession(Puzzle.CUBE_3, pt.cubinglf.model.TrainingMode.PLL, 1).size());
        assertEquals(1, again.forSession(Puzzle.CUBE_3, 1).size(), "o PLL não entra no oficial");
        assertEquals(1, again.forCube("abc123").size(), "o cubo usado fica guardado");
    }
}
