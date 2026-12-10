package pt.cubinglf.ui;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import pt.cubinglf.puzzle.Clock;

/**
 * Desenho plano do Rubik's Clock como no tutorial (função {@code clock} de {@code clock_draw.js}):
 * corpo redondo com as quatro rodas, mostradores brancos com aro azul-escuro, marcas das horas, a
 * marca vermelha das 12, ponteiros azul-escuros e os quatro pinos amarelos (em cima: com o cilindro).
 * Coordenadas em mm (D = 15,5), y para cima.
 */
final class ClockPlano {

    static final double D = 15.5;
    static final double R = 26;
    static final double RB = 7.6;
    private static final double R1 = 6.6;
    private static final double R2 = 5.0;

    private static final Color NAVY = Color.color(0.0784, 0.1255, 0.2);
    private static final Color RED = Color.color(1, 0.2078, 0.2078);
    static final Color FRONT = Color.color(0.1216, 0.3569, 0.8392);
    static final Color BACK = Color.color(0.5490, 0.7725, 0.9608);
    private static final Color TICK = Color.color(0.7882, 0.8196, 0.8706);
    private static final Color PIN_TOP = Color.color(1, 0.8353, 0);

    // Pino desenhado pelo utilizador no manual (clock_pin_user.json), relativo ao ponto do pino.
    private static final double[][] PIN_TOP_PATH = {
            {0, 0.1977, 2.4},
            {2, 1.1629, 2.4, 1.9454, 1.6201, 1.9454, 0.6581},
            {2, 1.9454, -0.3039, 1.1629, -1.0837, 0.1977, -1.0837},
            {2, -0.7675, -1.0837, -1.55, -0.3039, -1.55, 0.6581},
            {2, -1.55, 1.6201, -0.7675, 2.4, 0.1977, 2.4}};
    private static final double[][] PIN_CYLINDER_PATH = {
            {0, 1.9454, 0.6581},
            {1, 1.968, -2.0147},
            {2, 1.968, -2.9767, 1.1856, -3.7565, 0.2203, -3.7565},
            {2, -0.7449, -3.7565, -1.5273, -2.9767, -1.5273, -2.0147},
            {1, -1.55, 0.6581},
            {2, -1.55, -0.3039, -0.7675, -1.0837, 0.1977, -1.0837},
            {2, 1.1629, -1.0837, 1.9454, -0.3039, 1.9454, 0.6581}};
    private static final double PIN_TOP_CX = 0.1977;
    private static final double PIN_TOP_CY = 0.65815;
    /** UL, UR, DL, DR (vistos do lado desenhado). */
    private static final double[][] PIN_POS = {{-0.5, 0.5}, {0.5, 0.5}, {-0.5, -0.5}, {0.5, -0.5}};

    private ClockPlano() {
    }

    /**
     * Desenha um lado do relógio com o centro em (cx, cy) do canvas e {@code mm} píxeis por mm.
     * Na frente os pinos estão em baixo e, por isso, no verso estão em cima.
     */
    static void draw(GraphicsContext g, double cx, double cy, double mm, boolean front, Clock clock) {
        g.save();
        g.translate(cx, cy);
        g.scale(mm, -mm);
        Color body = front ? FRONT : BACK;
        double lw = 0.35;
        double[][] corners = {{-D, D}, {D, D}, {-D, -D}, {D, -D}};
        g.setStroke(NAVY);
        g.setLineWidth(lw);
        circle(g, 0, 0, R, body, true);
        for (double[] c : corners) {
            circle(g, c[0], c[1], RB, body, true);
        }
        circle(g, 0, 0, R - lw / 2, body, false);
        for (double[] c : corners) {
            circle(g, c[0], c[1], RB - lw / 2, body, false);
        }
        for (int i = 0; i < 9; i++) {
            double x = (i % 3 - 1) * D;
            double y = (1 - i / 3) * D;
            circle(g, x, y, R1, NAVY, false);
            circle(g, x, y, R2, Color.WHITE, false);
            double rr = (R1 + R2) / 2;
            for (int t = 0; t < 12; t++) {
                double a = t * Math.PI / 6;
                double tx = x + Math.sin(a) * rr;
                double ty = y + Math.cos(a) * rr;
                if (t == 0) {
                    g.setFill(RED);
                    g.fillRect(tx - 0.32, ty - 0.6, 0.64, 1.2);
                } else {
                    circle(g, tx, ty, t % 3 == 0 ? 0.3 : 0.17, TICK, false);
                }
            }
            int v = front ? clock.front(i) : clock.back(i);
            double a = v * Math.PI / 6;
            double ux = Math.sin(a);
            double uy = Math.cos(a);
            double px = uy;
            double py = -ux;
            double len = 4.15;
            double w = 0.72;
            double tail = 1.0;
            g.setFill(NAVY);
            g.fillPolygon(new double[] {x + ux * len, x + px * w, x - ux * tail, x - px * w},
                    new double[] {y + uy * len, y + py * w, y - uy * tail, y - py * w}, 4);
            circle(g, x, y, 0.5, NAVY, false);
        }
        g.setStroke(Color.BLACK);
        g.setLineWidth(0.34);
        g.setLineCap(StrokeLineCap.BUTT);
        g.setLineJoin(StrokeLineJoin.MITER);
        for (double[] p : PIN_POS) {
            double x = p[0] * D;
            double y = p[1] * D;
            if (!front) { // em cima: cilindro e tampa
                path(g, PIN_CYLINDER_PATH, x, y, Color.BLACK);
                path(g, PIN_TOP_PATH, x, y, PIN_TOP);
            } else { // em baixo: só a tampa, centrada no ponto do pino
                path(g, PIN_TOP_PATH, x - PIN_TOP_CX, y - PIN_TOP_CY, PIN_TOP);
            }
        }
        g.restore();
    }

    private static void circle(GraphicsContext g, double x, double y, double r, Color fill, boolean stroke) {
        g.setFill(fill);
        g.fillOval(x - r, y - r, 2 * r, 2 * r);
        if (stroke) {
            g.strokeOval(x - r, y - r, 2 * r, 2 * r);
        }
    }

    private static void path(GraphicsContext g, double[][] segments, double dx, double dy, Color fill) {
        g.beginPath();
        for (double[] s : segments) {
            switch ((int) s[0]) {
                case 0 -> g.moveTo(s[1] + dx, s[2] + dy);
                case 1 -> g.lineTo(s[1] + dx, s[2] + dy);
                default -> g.bezierCurveTo(s[1] + dx, s[2] + dy, s[3] + dx, s[4] + dy, s[5] + dx, s[6] + dy);
            }
        }
        g.closePath();
        g.setFill(fill);
        g.fill();
        g.stroke();
    }
}
