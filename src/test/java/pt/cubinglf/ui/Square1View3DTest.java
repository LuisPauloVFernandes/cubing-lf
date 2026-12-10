package pt.cubinglf.ui;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import pt.cubinglf.puzzle.Vec3;

/** A geometria 3D do Square-1 tem de bater com o modelo: "/" troca a posição k de cima com 5−k de baixo. */
class Square1View3DTest {

    private static void near(Vec3 a, Vec3 b, String msg) {
        assertTrue(a.sub(b).length() < 1e-9, msg + ": " + a + " vs " + b);
    }

    @Test
    void barraLevaPosicaoKDeCimaParaCincoMenosKDeBaixo() {
        for (int k = 0; k < 6; k++) {
            for (double f : new double[] {0.1, 0.5, 0.9}) { // pontos ao longo da posição
                Vec3 top = Square1View3D.dir(15 + 30 * (k + f), 0.8, 0.6);
                Vec3 rotated = top.rotate(Square1View3D.SLASH_AXIS.normalize(), Math.PI);
                // Na camada de baixo a ordem dentro da posição fica invertida.
                Vec3 bottom = Square1View3D.dir(15 + 30 * (5 - k + 1 - f), 0.8, -0.6);
                near(rotated, bottom, "posição " + k);
            }
        }
    }

    @Test
    void voltaDeCimaNoSentidoHorarioVistoDeCima() {
        // turn(x, 0) leva a posição s para s + x; no 3D é uma rotação de −30°·x em torno de +y.
        Vec3 p = Square1View3D.dir(15 + 30 * 2.5, 1, 0.6);
        Vec3 q = p.rotate(new Vec3(0, 1, 0), Math.toRadians(-30 * 3));
        near(q, Square1View3D.dir(15 + 30 * 5.5, 1, 0.6), "cima");
    }

    @Test
    void voltaDeBaixoNoSentidoHorarioVistoDeBaixo() {
        // turn(0, y) leva a posição s de baixo para s − y; no 3D é +30°·y em torno de +y.
        Vec3 p = Square1View3D.dir(15 + 30 * 4.5, 1, -0.6);
        Vec3 q = p.rotate(new Vec3(0, 1, 0), Math.toRadians(30 * 2));
        near(q, Square1View3D.dir(15 + 30 * 2.5, 1, -0.6), "baixo");
    }
}
