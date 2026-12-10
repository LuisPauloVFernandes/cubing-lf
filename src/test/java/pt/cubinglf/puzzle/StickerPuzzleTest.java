package pt.cubinglf.puzzle;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class StickerPuzzleTest {

    private static void assertCycle(StickerPuzzle p, String move, int order) {
        int[] s = p.solvedState();
        for (int i = 0; i < order; i++) {
            s = p.apply(s, move);
            if (i < order - 1) {
                assertFalse(Arrays.equals(s, p.solvedState()), move + " voltou cedo ao resolvido");
            }
        }
        assertArrayEquals(p.solvedState(), s, move + "^" + order);
    }

    @Test
    void numeroDeAutocolantes() {
        assertEquals(24, StickerPuzzles.cube(2).size());
        assertEquals(54, StickerPuzzles.cube(3).size());
        assertEquals(294, StickerPuzzles.cube(7).size());
        assertEquals(36, StickerPuzzles.pyraminx().size());
        assertEquals(30, StickerPuzzles.skewb().size());
        assertEquals(132, StickerPuzzles.megaminx().size());
    }

    @Test
    void ordemDosMovimentos() {
        StickerPuzzle c3 = StickerPuzzles.cube(3);
        for (String m : new String[]{"U", "R", "F", "D", "L", "B", "Rw", "Uw"}) {
            assertCycle(c3, m, 4);
        }
        StickerPuzzle c7 = StickerPuzzles.cube(7);
        assertCycle(c7, "3Rw", 4);
        assertCycle(c7, "Lw", 4);
        StickerPuzzle pyra = StickerPuzzles.pyraminx();
        for (String m : new String[]{"U", "L", "R", "B", "u", "l", "r", "b"}) {
            assertCycle(pyra, m, 3);
        }
        StickerPuzzle skewb = StickerPuzzles.skewb();
        for (String m : new String[]{"R", "U", "L", "B"}) {
            assertCycle(skewb, m, 3);
        }
        StickerPuzzle mega = StickerPuzzles.megaminx();
        assertCycle(mega, "U", 5);
        assertCycle(mega, "R++", 5);
        assertCycle(mega, "D--", 5);
    }

    @Test
    void movimentoSeguidoDoInversoVoltaAoInicio() {
        StickerPuzzle mega = StickerPuzzles.megaminx();
        int[] s = mega.applyScramble(mega.solvedState(), "R++ D-- U' U D++ R--");
        assertArrayEquals(mega.solvedState(), s);
        StickerPuzzle c4 = StickerPuzzles.cube(4);
        int[] t = c4.applyScramble(c4.solvedState(), "Rw U2 Fw' Fw Uw2 Uw2 U2 Rw'");
        assertArrayEquals(c4.solvedState(), t);
    }

    @Test
    void movimentoDesconhecidoDaErro() {
        assertThrows(IllegalArgumentException.class, () -> StickerPuzzles.cube(3).perm("X"));
        assertThrows(IllegalArgumentException.class, () -> StickerPuzzles.skewb().perm("F"));
    }

    @Test
    void sexyMoveTemOrdem6() {
        StickerPuzzle c3 = StickerPuzzles.cube(3);
        int[] s = c3.solvedState();
        for (int i = 0; i < 6; i++) {
            s = c3.applyScramble(s, "R U R' U'");
        }
        assertArrayEquals(c3.solvedState(), s);
    }

    @Test
    void planificacaoTemCoordenadas() {
        for (StickerPuzzle p : new StickerPuzzle[]{StickerPuzzles.cube(3), StickerPuzzles.pyraminx(),
                StickerPuzzles.skewb(), StickerPuzzles.megaminx()}) {
            double[] b = p.bounds();
            for (int i = 0; i < p.size(); i++) {
                assertEquals(p.netX(i).length, p.netY(i).length);
            }
            assertFalse(b[2] - b[0] <= 0 || b[3] - b[1] <= 0);
        }
    }
}
