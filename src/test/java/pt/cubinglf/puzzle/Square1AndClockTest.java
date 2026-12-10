package pt.cubinglf.puzzle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class Square1AndClockTest {

    @Test
    void duasBarrasVoltamAoResolvido() {
        assertTrue(Square1.fromScramble("/ /").isSolved());
        assertFalse(Square1.fromScramble("/").isSolved());
        assertTrue(Square1.fromScramble("(1,0) (-1,0)").isSolved());
    }

    @Test
    void barraComCamadasDesalinhadasEImpossivel() {
        // (1,0) a partir do resolvido ainda permite "/"; (2,0) parte uma esquina.
        Square1.fromScramble("(1,0) /");
        assertThrows(IllegalStateException.class, () -> Square1.fromScramble("(2,0) /"));
    }

    @Test
    void sequenciaClassicaDeOrdemConhecida() {
        // "/ (3,3) /" repetido 4 vezes... (3,3) roda 90° em cima e em baixo
        Square1 sq = Square1.fromScramble("(3,3) (3,3) (3,3) (3,3)");
        assertTrue(sq.isSolved());
    }

    @Test
    void clockRodaOsMostradoresCertos() {
        Clock c = Clock.fromScramble("UR1+");
        int[] expectedFront = {0, 1, 1, 0, 1, 1, 0, 0, 0};
        for (int i = 0; i < 9; i++) {
            assertEquals(expectedFront[i], c.front(i), "frente " + i);
        }
        // O canto UR visto de trás fica à esquerda e roda ao contrário.
        assertEquals(11, c.back(0));
        assertEquals(0, c.back(2));
    }

    @Test
    void clockAllDozeVoltaAoInicio() {
        Clock c = Clock.fromScramble("ALL6+ ALL6+ y2 ALL5- ALL5- ALL2-");
        for (int i = 0; i < 9; i++) {
            assertEquals(0, c.front(i));
            assertEquals(0, c.back(i));
        }
    }
}
