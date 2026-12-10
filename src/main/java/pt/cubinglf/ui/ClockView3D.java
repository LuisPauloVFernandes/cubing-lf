package pt.cubinglf.ui;

import java.util.ArrayList;
import java.util.List;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.Line;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.transform.Affine;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;
import pt.cubinglf.puzzle.Clock;

/**
 * Rubik's Clock desenhado como no tutorial (Tutorial_Rubiks_Clock.tdraw, função {@code clock3d} de
 * {@code clock_draw.js}): projeção ortogonal, a face é o desenho plano do relógio com uma
 * transformação afim e a espessura são camadas do contorno (metade escura, faixa das rodas no meio,
 * metade clara), com as estrias das rodas viradas para nós.
 *
 * <p>Coordenadas do relógio em mm, y para cima: o mostrador i (linha i/3, coluna i%3, visto do seu
 * lado) fica em x = (coluna − 1)·D, y = (1 − linha)·D. A frente está em z = 0 e o verso em
 * z = −{@link #DEPTH}, visto de trás (x troca de sinal). Arrastar roda a vista; quando a frente
 * deixa de estar virada para nós, mostra-se o verso.
 */
public final class ClockView3D extends View3D {

    static final double D = 15.5;
    static final double DEPTH = 10;
    private static final double R = 26;
    private static final double RB = 7.6;
    private static final double R1 = 6.6;
    private static final double R2 = 5.0;
    private static final int LAYERS = 32;
    private static final double YAW0 = -28;
    private static final double PITCH0 = -18;
    private static final int[] CORNERS = {0, 2, 6, 8};
    private static final String[] PIN_NAMES = {"UL", "UR", "DL", "DR"};
    private static final double[][] PIN_POS = {{-0.5, 0.5}, {0.5, 0.5}, {-0.5, -0.5}, {0.5, -0.5}};

    // Cores do tutorial
    private static final Color NAVY = Color.color(0.0784, 0.1255, 0.2);
    private static final Color WHITE = Color.WHITE;
    private static final Color RED = Color.color(1, 0.2078, 0.2078);
    private static final Color FRONT = Color.color(0.1216, 0.3569, 0.8392);
    private static final Color BACK = Color.color(0.5490, 0.7725, 0.9608);
    private static final Color TICK = Color.color(0.7882, 0.8196, 0.8706);
    private static final Color SIDE_F = Color.color(0.0784, 0.2392, 0.5882);
    private static final Color SIDE_B = Color.color(0.38, 0.56, 0.76);
    private static final Color SEAM = Color.color(0.063, 0.102, 0.173);
    private static final Color WHEEL = Color.color(0.204, 0.224, 0.259);
    private static final Color KNURL = Color.color(0.549, 0.58, 0.627);
    private static final Color PIN_TOP = Color.color(1, 0.8353, 0);
    private static final Color PIN_DARK = Color.BLACK;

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

    private final double width;
    private final double height;
    private final double scale;
    private final Group content = new Group();
    private final Group[] hands = new Group[9];
    private Clock state;
    private String raised; // pinos levantados durante um movimento (null = todos em baixo na frente)
    private double yaw = YAW0;
    private double pitch = PITCH0;
    private double yawBeforeFlip = Double.NaN;
    private boolean frontVisible = true;
    private Timeline animation;

    public ClockView3D(double width, double height) {
        super(width, height, false);
        this.width = width;
        this.height = height;
        this.scale = Math.min(width, height) * 0.92 / (2 * (D * Math.sqrt(2) + RB + DEPTH * 0.5 + 1));
        getChildren().add(content);
        setClip(new Rectangle(width, height));
    }

    public void show(Clock c) {
        stopAnimation();
        state = c.copy();
        raised = null;
        build();
    }

    public void clear() {
        stopAnimation();
        content.getChildren().clear();
        state = null;
    }

    @Override
    public boolean isAnimating() {
        return animation != null;
    }

    @Override
    public void stopAnimation() {
        if (animation != null) {
            animation.stop();
            animation = null;
            if (!Double.isNaN(yawBeforeFlip)) {
                yaw = yawBeforeFlip;
                yawBeforeFlip = Double.NaN;
            }
            raised = null;
            build();
        }
    }

    @Override
    protected void rotateBy(double dx, double dy) {
        if (animation != null) {
            return;
        }
        yaw += dx * 0.6;
        pitch = Math.max(-80, Math.min(80, pitch + dy * 0.6));
        build();
    }

    @Override
    public void resetView() {
        if (animation != null) {
            return;
        }
        yaw = YAW0;
        pitch = PITCH0;
        build();
    }

    /** Anima o scramble a partir do relógio resolvido (todos os mostradores às 12). */
    public void animate(String scramble, Runnable onDone) {
        animateFrom(new Clock(), scramble, onDone);
    }

    /** Anima os movimentos a partir do estado indicado. */
    public void animateFrom(Clock from, String scramble, Runnable onDone) {
        show(from);
        step(Clock.tokens(scramble), 0, onDone);
    }

    private void step(List<String> tokens, int i, Runnable onDone) {
        if (i >= tokens.size()) {
            animation = null;
            raised = null;
            build();
            if (onDone != null) {
                onDone.run();
            }
            return;
        }
        String token = tokens.get(i);
        Clock.Move mv = Clock.parse(token);
        Timeline t = new Timeline();
        if (mv == null) { // y2: vira o relógio em torno do eixo vertical
            raised = null;
            build();
            yawBeforeFlip = yaw;
            SimpleDoubleProperty angle = new SimpleDoubleProperty(yaw);
            angle.addListener((obs, old, v) -> {
                yaw = v.doubleValue();
                build();
            });
            t.getKeyFrames().add(new KeyFrame(ms(600),
                    new KeyValue(angle, yaw + 180, Interpolator.EASE_BOTH)));
        } else {
            raised = mv.pins();
            build();
            boolean[] turning = new boolean[9];
            for (int d : Clock.turningDials(mv.pins())) {
                turning[d] = true;
            }
            if (frontVisible) {
                for (int d = 0; d < 9; d++) {
                    if (turning[d]) {
                        addTurn(t, hands[d], -30.0 * mv.amount(), mv.amount());
                    }
                }
            } else { // vê-se o verso: só rodam as esquinas (sentido contrário, vistas de trás)
                for (int c : CORNERS) {
                    if (turning[c]) {
                        addTurn(t, hands[c + 2 - 2 * (c % 3)], 30.0 * mv.amount(), mv.amount());
                    }
                }
            }
        }
        animation = t;
        t.setOnFinished(e -> {
            state.apply(token);
            if (!Double.isNaN(yawBeforeFlip)) {
                yaw = yawBeforeFlip; // depois do y2 a frente é o antigo verso
                yawBeforeFlip = Double.NaN;
            }
            raised = null;
            build();
            step(tokens, i + 1, onDone);
        });
        if (t.getKeyFrames().isEmpty()) {
            t.getKeyFrames().add(new KeyFrame(javafx.util.Duration.millis(1)));
        }
        t.play();
    }

    private static void addTurn(Timeline t, Group hand, double degrees, int amount) {
        Rotate r = new Rotate(0);
        hand.getTransforms().add(r);
        t.getKeyFrames().add(new KeyFrame(ms(160 + 45 * Math.abs(amount)),
                new KeyValue(r.angleProperty(), degrees, Interpolator.EASE_BOTH)));
    }

    // ------------------------------------------------------------ geometria

    /** Centro do mostrador i visto do lado indicado (coordenadas do relógio, em mm). */
    static double[] dialCenter(int i, boolean front) {
        double x = (i % 3 - 1) * D;
        double y = (1 - i / 3) * D;
        return new double[] {front ? x : -x, y, front ? 0 : -DEPTH};
    }

    /** Direção do ponteiro para o valor v (horas), vista no espaço: {dx, dy}. */
    static double[] handDirection(int v, boolean front) {
        double a = Math.toRadians(30 * v);
        return new double[] {front ? Math.sin(a) : -Math.sin(a), Math.cos(a)};
    }

    private void build() {
        content.getChildren().clear();
        if (state == null) {
            return;
        }
        double a = Math.toRadians(yaw);
        double b = Math.toRadians(pitch);
        double ca = Math.cos(a);
        double sa = Math.sin(a);
        double cb = Math.cos(b);
        double sb = Math.sin(b);
        frontVisible = ca >= 0;

        Group g = new Group();
        double cx = -DEPTH / 2 * cb * sa; // centro do corpo (z = −DEPTH/2) no meio da vista
        double cy = DEPTH / 2 * sb;
        g.getTransforms().addAll(new Translate(width / 2, height / 2), new Scale(scale, -scale),
                new Translate(-cx, -cy));

        // Espessura: camadas do contorno, da mais afastada para a mais próxima; primeiro os
        // contornos de todas, depois só o preenchimento, que deixa a silhueta.
        for (int pass = 0; pass < 2; pass++) {
            for (int n = 0; n <= LAYERS; n++) {
                int k = frontVisible ? LAYERS - n : n;
                g.getChildren().add(layer(k, pass == 1, plane(-DEPTH * k / LAYERS, 1, ca, sa, cb, sb)));
            }
        }

        // Estrias das rodas: as viradas para nós e fora do corpo.
        for (int c : CORNERS) {
            double[] p0 = dialCenter(c, true);
            for (int j = 0; j < 28; j++) {
                double th = j * 2 * Math.PI / 28 + 0.06;
                double nx = Math.cos(th);
                double ny = Math.sin(th);
                if (-nx * sa + ny * sb * ca < 0.12) {
                    continue;
                }
                double px = p0[0] + RB * nx;
                double py = p0[1] + RB * ny;
                if (Math.hypot(px, py) < R + 0.3) {
                    continue;
                }
                double z0 = -DEPTH * 0.33;
                double z1 = -DEPTH * 0.67;
                Line l = new Line(px * ca + (py * sb + z0 * cb) * sa, py * cb - z0 * sb,
                        px * ca + (py * sb + z1 * cb) * sa, py * cb - z1 * sb);
                l.setStroke(KNURL);
                l.setStrokeWidth(0.32);
                l.setStrokeLineCap(StrokeLineCap.ROUND);
                g.getChildren().add(l);
            }
        }

        Group face = face(frontVisible);
        face.getTransforms().add(frontVisible ? plane(0, 1, ca, sa, cb, sb) : plane(-DEPTH, -1, ca, sa, cb, sb));
        g.getChildren().add(face);
        content.getChildren().add(g);
    }

    /** Transformação de um plano z = constante (mirror = −1 para o verso, visto de trás). */
    private static Affine plane(double z, double mirror, double ca, double sa, double cb, double sb) {
        return new Affine(mirror * ca, sb * sa, z * cb * sa, 0, cb, -z * sb);
    }

    private static Group layer(int k, boolean fillOnly, Affine tr) {
        boolean band = Math.abs((double) k / LAYERS - 0.5) < 0.17;
        Color main = band ? SEAM : ((double) k / LAYERS < 0.5 ? SIDE_F : SIDE_B);
        Color wheel = band ? WHEEL : main;
        Group l = new Group();
        l.getChildren().add(circle(0, 0, R, main, fillOnly ? null : NAVY, 0.7));
        for (int c : CORNERS) {
            double[] p = dialCenter(c, true);
            l.getChildren().add(circle(p[0], p[1], RB, wheel, fillOnly ? null : NAVY, 0.7));
        }
        l.getTransforms().add(tr);
        return l;
    }

    /** O desenho plano do relógio (função {@code clock} do tutorial) de um dos lados. */
    private Group face(boolean front) {
        Group out = new Group();
        Color body = front ? FRONT : BACK;
        double lw = 0.35;
        out.getChildren().add(circle(0, 0, R, body, NAVY, lw));
        for (int c : CORNERS) {
            double[] p = dialCenter(c, true);
            out.getChildren().add(circle(p[0], p[1], RB, body, NAVY, lw));
        }
        out.getChildren().add(circle(0, 0, R - lw / 2, body, null, 0));
        for (int c : CORNERS) {
            double[] p = dialCenter(c, true);
            out.getChildren().add(circle(p[0], p[1], RB - lw / 2, body, null, 0));
        }
        for (int i = 0; i < 9; i++) {
            double[] p = dialCenter(i, true);
            double cx = p[0];
            double cy = p[1];
            out.getChildren().add(circle(cx, cy, R1, NAVY, null, 0));
            out.getChildren().add(circle(cx, cy, R2, WHITE, null, 0));
            double rr = (R1 + R2) / 2;
            for (int t = 0; t < 12; t++) {
                double ang = t * Math.PI / 6;
                double x = cx + Math.sin(ang) * rr;
                double y = cy + Math.cos(ang) * rr;
                if (t == 0) {
                    Rectangle mark = new Rectangle(x - 0.32, y - 0.6, 0.64, 1.2);
                    mark.setFill(RED);
                    out.getChildren().add(mark);
                } else {
                    out.getChildren().add(circle(x, y, t % 3 == 0 ? 0.3 : 0.17, TICK, null, 0));
                }
            }
            int v = front ? state.front(i) : state.back(i);
            Polygon needle = new Polygon(0, 4.15, 0.72, 0, 0, -1.0, -0.72, 0);
            needle.setFill(NAVY);
            Group hand = new Group(needle, circle(0, 0, 0.5, NAVY, null, 0));
            hand.getTransforms().addAll(new Translate(cx, cy), new Rotate(-30.0 * v));
            hands[i] = hand;
            out.getChildren().add(hand);
        }
        for (int k = 0; k < 4; k++) {
            double x = PIN_POS[k][0] * D;
            double y = PIN_POS[k][1] * D;
            boolean up;
            if (front) {
                up = raisedFront(PIN_NAMES[k]);
            } else { // visto de trás, o pino desta posição é o do outro lado (L ↔ R), ao contrário
                String other = PIN_NAMES[k].charAt(0) + (PIN_NAMES[k].charAt(1) == 'L' ? "R" : "L");
                up = !raisedFront(other);
            }
            if (up) {
                out.getChildren().add(pinPath(PIN_CYLINDER_PATH, x, y, PIN_DARK));
                out.getChildren().add(pinPath(PIN_TOP_PATH, x, y, PIN_TOP));
            } else {
                out.getChildren().add(pinPath(PIN_TOP_PATH, x - PIN_TOP_CX, y - PIN_TOP_CY, PIN_TOP));
            }
        }
        return out;
    }

    private boolean raisedFront(String pin) {
        return raised != null && pinRaised(raised, pin);
    }

    private static boolean pinRaised(String move, String pinName) {
        return switch (move) {
            case "ALL" -> true;
            case "U" -> pinName.startsWith("U");
            case "D" -> pinName.startsWith("D");
            case "L" -> pinName.endsWith("L");
            case "R" -> pinName.endsWith("R");
            default -> move.equals(pinName);
        };
    }

    private static Node pinPath(double[][] segments, double dx, double dy, Color fill) {
        List<PathElement> els = new ArrayList<>();
        for (double[] s : segments) {
            switch ((int) s[0]) {
                case 0 -> els.add(new MoveTo(s[1] + dx, s[2] + dy));
                case 1 -> els.add(new LineTo(s[1] + dx, s[2] + dy));
                default -> els.add(new CubicCurveTo(s[1] + dx, s[2] + dy, s[3] + dx, s[4] + dy, s[5] + dx, s[6] + dy));
            }
        }
        els.add(new ClosePath());
        Path p = new Path(els);
        p.setFill(fill);
        p.setStroke(PIN_DARK);
        p.setStrokeWidth(0.34);
        p.setStrokeLineCap(StrokeLineCap.BUTT);
        p.setStrokeLineJoin(StrokeLineJoin.MITER);
        return p;
    }

    private static Circle circle(double x, double y, double r, Color fill, Color stroke, double w) {
        Circle c = new Circle(x, y, r, fill);
        if (stroke != null) {
            c.setStroke(stroke);
            c.setStrokeWidth(w);
        }
        return c;
    }
}
