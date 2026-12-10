package pt.cubinglf.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import pt.cubinglf.puzzle.Clock;
import pt.cubinglf.puzzle.Vec3;

/** A animação (−30°·horas em torno de +z) tem de levar os ponteiros aos valores do modelo. */
class ClockView3DTest {

    private static Vec3 hand(int v, boolean front) {
        double[] d = ClockView3D.handDirection(v, front);
        return new Vec3(d[0], d[1], 0);
    }

    private static void near(Vec3 a, Vec3 b) {
        assertEquals(0, a.sub(b).length(), 1e-9, a + " vs " + b);
    }

    @Test
    void rodarUmaRodaBateComOModelo() {
        Vec3 z = new Vec3(0, 0, 1);
        for (String pins : new String[] {"UR", "DL", "U", "ALL"}) {
            for (int amount = -5; amount <= 6; amount++) {
                Clock before = Clock.fromScramble("UR2+ DL3- y2 U1+ y2");
                Clock after = before.copy();
                after.turn(pins, amount);
                double rad = Math.toRadians(-30 * amount);
                for (int d : Clock.turningDials(pins)) {
                    near(hand(before.front(d), true).rotate(z, rad), hand(after.front(d), true));
                }
                for (int c : new int[] {0, 2, 6, 8}) {
                    int mirror = c + 2 - 2 * (c % 3);
                    boolean turns = java.util.Arrays.stream(Clock.turningDials(pins)).anyMatch(x -> x == c);
                    if (turns) {
                        near(hand(before.back(mirror), false).rotate(z, rad), hand(after.back(mirror), false));
                    }
                }
            }
        }
    }

    @Test
    void esquinaDaFrenteEDeTrasSaoAMesmaPosicao() {
        for (int c : new int[] {0, 2, 6, 8}) {
            int mirror = c + 2 - 2 * (c % 3);
            double[] f = ClockView3D.dialCenter(c, true);
            double[] b = ClockView3D.dialCenter(mirror, false);
            assertArrayEquals(new double[] {f[0], f[1]}, new double[] {b[0], b[1]}, 1e-12);
        }
    }

    @Test
    void movimentosDoScramble() {
        assertEquals(new Clock.Move("UR", 3), Clock.parse("UR3+"));
        assertEquals(new Clock.Move("ALL", -2), Clock.parse("ALL2-"));
        assertEquals(null, Clock.parse("y2"));
        assertEquals(java.util.List.of("UR1+", "y2", "D3-"), Clock.tokens("  UR1+ y2\nD3- "));
    }
}
