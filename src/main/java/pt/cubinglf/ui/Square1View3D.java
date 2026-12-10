package pt.cubinglf.ui;

import java.util.ArrayList;
import java.util.List;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Point3D;
import javafx.scene.Group;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;
import pt.cubinglf.puzzle.Square1;
import pt.cubinglf.puzzle.StickerPuzzles;
import pt.cubinglf.puzzle.Vec3;

/**
 * Square-1 em 3D: peças em prisma (esquinas em papagaio de 60°, arestas em triângulo de 30°) e a
 * camada do meio em duas metades. Anima as voltas das camadas e o "/".
 *
 * <p>Geometria (y para cima, frente em +z): a posição s de cada camada começa no ângulo
 * 15° + 30°·s, medido no sentido horário visto de cima a partir de trás (a mesma convenção do
 * desenho 2D, onde a camada de baixo aparece espelhada). A "/" roda 180° a metade direita
 * (posições 0–5 de cima e de baixo e a metade direita do meio) em torno do eixo horizontal a 105°,
 * perpendicular à linha de corte.
 */
public final class Square1View3D extends View3D {

    private static final double RE = 1 / Math.cos(Math.toRadians(15)); // raio até ao meio de uma aresta
    private static final double RC = Math.sqrt(2);                      // raio até a uma esquina do cubo
    private static final double MID = 0.22;                             // meia espessura da camada do meio
    private static final double SCALE = 0.86;
    /** Eixo da "/": horizontal, a 105° (perpendicular à linha de corte a 15°/195°). */
    static final Vec3 SLASH_AXIS = dir(105, 1, 0);

    private static final int[] SIDE_RGB = {StickerPuzzles.BLUE, StickerPuzzles.RED, StickerPuzzles.GREEN,
            StickerPuzzles.ORANGE};
    private static final int[] FACE_RGB = {StickerPuzzles.WHITE, StickerPuzzles.YELLOW};

    private final PhongMaterial[] sideMat = new PhongMaterial[4];
    private final PhongMaterial[] faceMat = new PhongMaterial[2];
    private final PhongMaterial body = bodyMaterial();

    private Square1 state;
    private Timeline animation;

    /** Peça construída: o grupo e a que parte pertence (para escolher o que roda). */
    private record Piece(Group group, int layer, int start, int size) {
        static final int TOP = 0;
        static final int BOTTOM = 1;
        static final int MIDDLE_LEFT = 2;
        static final int MIDDLE_RIGHT = 3;
    }

    private final List<Piece> pieces = new ArrayList<>();

    public Square1View3D(double width, double height) {
        super(width, height);
        for (int i = 0; i < 4; i++) {
            sideMat[i] = material(SIDE_RGB[i]);
        }
        for (int i = 0; i < 2; i++) {
            faceMat[i] = material(FACE_RGB[i]);
        }
    }

    /** Ponto à distância {@code r} do eixo, no ângulo {@code deg} (horário visto de cima, 0 = trás). */
    static Vec3 dir(double deg, double r, double y) {
        double a = Math.toRadians(deg);
        return new Vec3(r * Math.sin(a), y, -r * Math.cos(a));
    }

    public void show(Square1 sq) {
        stopAnimation();
        state = sq.copy();
        build();
    }

    public void clear() {
        stopAnimation();
        model.getChildren().clear();
        pieces.clear();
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
            build();
        }
    }

    /** Anima o scramble a partir do puzzle resolvido. */
    public void animate(String scramble, Runnable onDone) {
        animateFrom(new Square1(), scramble, onDone);
    }

    /** Anima os passos a partir do estado indicado. */
    public void animateFrom(Square1 from, String scramble, Runnable onDone) {
        show(from);
        List<Square1.Step> steps = Square1.steps(scramble);
        step(steps, 0, onDone);
    }

    private void step(List<Square1.Step> steps, int i, Runnable onDone) {
        if (i >= steps.size()) {
            animation = null;
            if (onDone != null) {
                onDone.run();
            }
            return;
        }
        Square1.Step st = steps.get(i);
        Timeline t = new Timeline();
        if (st.slash()) {
            Group half = new Group();
            for (Piece p : pieces) {
                boolean right = switch (p.layer()) {
                    case Piece.TOP, Piece.BOTTOM -> p.start() + p.size() - 1 <= 5;
                    case Piece.MIDDLE_RIGHT -> true;
                    default -> false;
                };
                if (right) {
                    move(p.group(), half);
                }
            }
            Rotate r = new Rotate(0, new Point3D(SLASH_AXIS.x(), SLASH_AXIS.y(), SLASH_AXIS.z()));
            half.getTransforms().add(r);
            model.getChildren().add(half);
            t.getKeyFrames().add(new KeyFrame(ms(380),
                    new KeyValue(r.angleProperty(), 180, Interpolator.EASE_BOTH)));
        } else {
            addLayerTurn(t, Piece.TOP, -30.0 * st.top());     // horário visto de cima
            addLayerTurn(t, Piece.BOTTOM, 30.0 * st.bottom()); // horário visto de baixo
            if (t.getKeyFrames().isEmpty()) {
                state.apply(st);
                step(steps, i + 1, onDone);
                return;
            }
        }
        animation = t;
        t.setOnFinished(e -> {
            state.apply(st);
            build();
            step(steps, i + 1, onDone);
        });
        t.play();
    }

    private void addLayerTurn(Timeline t, int layer, double degrees) {
        if (degrees == 0) {
            return;
        }
        Group g = new Group();
        for (Piece p : pieces) {
            if (p.layer() == layer) {
                move(p.group(), g);
            }
        }
        Rotate r = new Rotate(0, Rotate.Y_AXIS);
        g.getTransforms().add(r);
        model.getChildren().add(g);
        double ms = 160 + 25 * Math.abs(degrees / 30);
        t.getKeyFrames().add(new KeyFrame(ms(ms), new KeyValue(r.angleProperty(), degrees,
                Interpolator.EASE_BOTH)));
    }

    private void move(Group piece, Group to) {
        model.getChildren().remove(piece);
        to.getChildren().add(piece);
    }

    // ------------------------------------------------------------ geometria

    private void build() {
        model.getChildren().clear();
        pieces.clear();
        if (state == null) {
            return;
        }
        for (int layer = 0; layer < 2; layer++) {
            boolean top = layer == 0;
            for (int s = 0; s < 12; s++) {
                int piece = top ? state.topPiece(s) : state.bottomPiece(s);
                int prev = top ? state.topPiece((s + 11) % 12) : state.bottomPiece((s + 11) % 12);
                if (piece == prev) {
                    continue; // não é o início de uma peça
                }
                boolean corner = Square1.isCorner(piece);
                int face = top ? state.topColor(s) : state.bottomColor(s);
                int side1 = top ? state.topSide(s) : state.bottomSide(s);
                int s2 = (s + 1) % 12;
                int side2 = top ? state.topSide(s2) : state.bottomSide(s2);
                double a = 15 + 30 * s;
                double y0 = top ? MID : -1;
                double y1 = top ? 1 : -MID;
                List<Vec3> outline = corner
                        ? List.of(dir(a, RE, 0), dir(a + 30, RC, 0), dir(a + 60, RE, 0))
                        : List.of(dir(a, RE, 0), dir(a + 30, RE, 0));
                int[] sides = corner ? new int[] {side1, side2} : new int[] {side1};
                Group g = prism(outline, y0, y1, top, faceMat[face], sides, false);
                pieces.add(new Piece(g, top ? Piece.TOP : Piece.BOTTOM, s, corner ? 2 : 1));
                model.getChildren().add(g);
            }
        }
        // Camada do meio: metade esquerda fixa, metade direita (roda com a "/").
        Group left = prism(List.of(dir(195, RE, 0), dir(225, RC, 0), dir(315, RC, 0), dir(15, RE, 0)),
                -MID, MID, true, null, new int[] {Square1.FRONT, Square1.LEFT, Square1.BACK}, true);
        Group right = prism(List.of(dir(15, RE, 0), dir(45, RC, 0), dir(135, RC, 0), dir(195, RE, 0)),
                -MID, MID, true, null, new int[] {Square1.BACK, Square1.RIGHT, Square1.FRONT}, true);
        if (state.middleFlipped()) {
            right.getTransforms().add(new Rotate(180, new Point3D(SLASH_AXIS.x(), SLASH_AXIS.y(), SLASH_AXIS.z())));
        }
        pieces.add(new Piece(left, Piece.MIDDLE_LEFT, 0, 0));
        pieces.add(new Piece(right, Piece.MIDDLE_RIGHT, 0, 0));
        model.getChildren().addAll(left, right);
    }

    /**
     * Prisma entre as alturas y0 e y1. {@code outline} é o contorno exterior (sem o centro): as
     * arestas entre pontos consecutivos são as faces laterais coloridas ({@code sides}). Sem
     * {@code closedOutline}, o contorno fecha pelo centro do puzzle (peças em cunha); com ele, fecha
     * diretamente do último ponto ao primeiro (as metades do meio, cortadas pela linha de corte).
     */
    private Group prism(List<Vec3> outline, double y0, double y1, boolean capUp, PhongMaterial capMat,
                        int[] sides, boolean closedOutline) {
        List<Vec3> ring = new ArrayList<>();
        if (!closedOutline) {
            ring.add(new Vec3(0, 0, 0));
        }
        ring.addAll(outline);
        Group g = new Group();
        Vec3 center = new Vec3(0, (y0 + y1) / 2, 0);
        for (Vec3 p : ring) {
            center = center.add(new Vec3(p.x() / ring.size(), 0, p.z() / ring.size()));
        }
        List<Vec3> bottomCap = new ArrayList<>();
        List<Vec3> topCap = new ArrayList<>();
        for (Vec3 p : ring) {
            bottomCap.add(new Vec3(p.x(), y0, p.z()));
            topCap.add(new Vec3(p.x(), y1, p.z()));
        }
        addFace(g, topCap, center, null);
        addFace(g, bottomCap, center, null);
        if (capMat != null) {
            addFace(g, capUp ? topCap : bottomCap, center, capMat);
        }
        int n = ring.size();
        for (int i = 0; i < n; i++) {
            Vec3 p = ring.get(i);
            Vec3 q = ring.get((i + 1) % n);
            List<Vec3> quad = List.of(new Vec3(p.x(), y0, p.z()), new Vec3(q.x(), y0, q.z()),
                    new Vec3(q.x(), y1, q.z()), new Vec3(p.x(), y1, p.z()));
            int outer = closedOutline ? i : i - 1; // índice da face lateral exterior (−1 = interior)
            addFace(g, quad, center, null);
            if (outer >= 0 && outer < sides.length) {
                addFace(g, quad, center, sideMat[sides[outer]]);
            }
        }
        return g;
    }

    /**
     * Face preta do corpo (com {@code mat} null) ou autocolante colorido por cima dela. Os vértices
     * ficam no sentido anti-horário vistos de fora da peça, que é como o JavaFX calcula a normal
     * usada na iluminação; {@code pieceCenter} indica qual é o lado de fora.
     */
    private void addFace(Group g, List<Vec3> poly, Vec3 pieceCenter, PhongMaterial mat) {
        Vec3 c = new Vec3(0, 0, 0);
        for (Vec3 v : poly) {
            c = c.add(v.scale(1.0 / poly.size()));
        }
        Vec3 normal = poly.get(1).sub(poly.get(0)).cross(poly.get(2).sub(poly.get(0))).normalize();
        if (normal.dot(c.sub(pieceCenter)) < 0) {
            List<Vec3> reversed = new ArrayList<>(poly);
            java.util.Collections.reverse(reversed);
            poly = reversed;
            normal = normal.scale(-1);
        }
        if (mat == null) {
            MeshView back = mesh(poly, SCALE);
            back.setMaterial(body);
            g.getChildren().add(back);
        } else {
            MeshView sticker = mesh(inset(poly, normal, 0.84, 0.03), SCALE);
            sticker.setMaterial(mat);
            g.getChildren().add(sticker);
        }
    }
}
