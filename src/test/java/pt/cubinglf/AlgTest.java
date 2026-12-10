package pt.cubinglf;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import pt.cubinglf.model.Puzzle;
import pt.cubinglf.puzzle.Alg;
import pt.cubinglf.puzzle.Alg.Metric;
import pt.cubinglf.puzzle.PuzzleModels;
import pt.cubinglf.puzzle.StickerPuzzle;

class AlgTest {

    private static String expand(String s) {
        return Alg.toString(Alg.parse(s));
    }

    @Test
    void comutadoresConjugadosERepeticoes() {
        assertEquals("R U R' U'", expand("[R, U]"));
        assertEquals("R U R'", expand("[R: U]"));
        assertEquals("R U R' U' R U R' U'", expand("(R U R' U')2"));
        assertEquals("U R U' R'", expand("[R, U]'"));
        assertEquals("F R U R' U' F'", expand("[F: [R, U]]"));
        assertEquals("R U R' F2", expand("R U // comentário\nR' /* outro */ F2 ."));
        assertEquals("R' Rw 3Rw' r M2 x' 2R", expand("R3 Rw 3Rw' r M2 x' 2R"));
        assertEquals("R2", expand("R2'"));
    }

    @Test
    void errosComPosicao() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Alg.parse("R U Q"));
        assertTrue(e.getMessage().contains("Q"), e.getMessage());
        assertThrows(IllegalArgumentException.class, () -> Alg.parse("[R U]"));
        assertThrows(IllegalArgumentException.class, () -> Alg.parse("(R U"));
        assertThrows(IllegalArgumentException.class, () -> Alg.parse("Rx"));
        assertFalse(Alg.isValid("R ]"));
    }

    @Test
    void inverterSimplificarEspelhar() {
        assertEquals("F R U' R' U R U R2 F' R U R U' R'", // o inverso de [R, U] é [U, R]
                Alg.toString(Alg.invert(Alg.parse("[R, U] R' F R2 U' R' U' R U R' F'"))));
        assertEquals("R2", Alg.toString(Alg.simplify(Alg.parse("R R"))));
        assertEquals("", Alg.toString(Alg.simplify(Alg.parse("R U U' R'"))));
        assertEquals("L", Alg.toString(Alg.simplify(Alg.parse("R L R'"))), "camadas do mesmo eixo comutam");
        assertEquals("R U2 F", Alg.toString(Alg.simplify(Alg.parse("R U U F"))));
        assertEquals("L' U' L U", Alg.toString(Alg.mirrorM(Alg.parse("R U R' U'"))));
        assertEquals("Lw' M x", Alg.toString(Alg.mirrorM(Alg.parse("Rw M x"))));
        assertEquals("B' U' F", Alg.toString(Alg.mirrorS(Alg.parse("F U B'"))));
    }

    @Test
    void metricas() {
        var sune = Alg.parse("R U R' U R U2 R'");
        assertEquals(7, Alg.count(sune, Metric.HTM));
        assertEquals(8, Alg.count(sune, Metric.QTM));
        var m = Alg.parse("M2 U M' x y R");
        assertEquals(2 + 1 + 2 + 1, Alg.count(m, Metric.HTM));
        assertEquals(4 + 1 + 2 + 1, Alg.count(m, Metric.QTM));
        assertEquals(4, Alg.count(m, Metric.STM));
        assertEquals(6, Alg.count(m, Metric.ETM));
    }

    @Test
    void fatiasNoModeloDoCubo() {
        StickerPuzzle c = PuzzleModels.get(Puzzle.CUBE_3);
        int[] solved = c.solvedState();
        assertArrayEquals(c.applyScramble(solved, "Lw L'"), c.applyScramble(solved, "M"), "M = Lw L'");
        assertArrayEquals(c.applyScramble(solved, "Dw D'"), c.applyScramble(solved, "E"));
        assertArrayEquals(c.applyScramble(solved, "Fw F'"), c.applyScramble(solved, "S"));
        assertArrayEquals(c.applyScramble(solved, "Rw"), c.applyScramble(solved, "r"));
        assertArrayEquals(c.applyScramble(solved, "Rw R'"), c.applyScramble(solved, "2R"));
        StickerPuzzle four = PuzzleModels.get(Puzzle.CUBE_4);
        assertArrayEquals(four.applyScramble(four.solvedState(), "Rw R'"), four.applyScramble(four.solvedState(), "2R"));
        assertArrayEquals(four.applyScramble(four.solvedState(), "3Rw Rw'"), four.applyScramble(four.solvedState(), "3R"));
        // a expansão de um algoritmo com fatias resolve no modelo
        String alg = Alg.toString(Alg.parse("[M', U2] (S E)2"));
        int[] s = c.applyScramble(solved, alg);
        s = c.applyScramble(s, Alg.toString(Alg.invert(Alg.parse(alg))));
        assertArrayEquals(solved, s);
    }
}
