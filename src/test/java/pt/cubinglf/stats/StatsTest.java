package pt.cubinglf.stats;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import pt.cubinglf.model.Penalty;
import pt.cubinglf.model.Puzzle;
import pt.cubinglf.model.Solve;
import pt.cubinglf.model.TimeFormat;

class StatsTest {

    private static Solve s(long ms) {
        return new Solve(Puzzle.CUBE_3, 0, ms, Penalty.NONE, "R U");
    }

    private static Solve s(long ms, Penalty p) {
        return new Solve(Puzzle.CUBE_3, 0, ms, p, "R U");
    }

    @Test
    void ao5RetiraMelhorEPior() {
        List<Solve> l = List.of(s(10_000), s(12_000), s(11_000), s(9_000), s(20_000));
        assertEquals(11_000, Stats.average(l));
    }

    @Test
    void ao5ComUmDnfContaComoPior() {
        List<Solve> l = List.of(s(10_000), s(12_000, Penalty.DNF), s(11_000), s(9_000), s(13_000));
        assertEquals(11_330, Stats.average(l)); // (10+11+13)/3 = 11.333 -> 11.33
    }

    @Test
    void ao5ComDoisDnfsEDnf() {
        List<Solve> l = List.of(s(10_000, Penalty.DNF), s(12_000, Penalty.DNF), s(11_000), s(9_000), s(13_000));
        assertEquals(Solve.DNF_VALUE, Stats.average(l));
    }

    @Test
    void maisDoisEntraNaMedia() {
        List<Solve> l = List.of(s(10_000, Penalty.PLUS_TWO), s(10_000), s(10_000), s(1_000), s(30_000));
        assertEquals(10_670, Stats.average(l)); // (12+10+10)/3
    }

    @Test
    void ao100Retira5DeCadaLado() {
        List<Solve> l = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            l.add(s(10_000));
        }
        for (int i = 0; i < 5; i++) {
            l.set(i, s(1_000));
            l.set(99 - i, s(1_000, Penalty.DNF));
        }
        assertEquals(10_000, Stats.average(l));
    }

    @Test
    void mo3ComDnfEDnf() {
        assertEquals(Solve.DNF_VALUE, Stats.mean(List.of(s(1_000), s(2_000, Penalty.DNF), s(3_000))));
        assertEquals(2_000, Stats.mean(List.of(s(1_000), s(2_000), s(3_000))));
    }

    @Test
    void atualEMelhorMedia() {
        List<Solve> l = List.of(s(20_000), s(10_000), s(10_000), s(10_000), s(10_000), s(10_000), s(30_000));
        assertEquals(TimeFormat.NO_VALUE, Stats.current(l.subList(0, 4), 5));
        assertEquals(10_000, Stats.bestOf(l, 5));
        assertEquals(10_000, Stats.current(l, 5));
        assertEquals(10_000, Stats.best(l));
    }

    @Test
    void mediaDaSessaoIgnoraDnf() {
        assertEquals(15_000, Stats.sessionMean(List.of(s(10_000), s(20_000), s(1, Penalty.DNF))));
        assertEquals(TimeFormat.NO_VALUE, Stats.sessionMean(List.of()));
    }

    @Test
    void formatacao() {
        assertEquals("9.99", TimeFormat.format(9_999));
        assertEquals("1:05.20", TimeFormat.format(65_200));
        assertEquals("12.34+", TimeFormat.format(s(10_340, Penalty.PLUS_TWO)));
        assertEquals("DNF(8.00)", TimeFormat.format(s(8_000, Penalty.DNF)));
        assertEquals("-", TimeFormat.format(TimeFormat.NO_VALUE));
    }
}
