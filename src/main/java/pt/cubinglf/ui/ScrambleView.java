package pt.cubinglf.ui;


import pt.cubinglf.I18n;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import pt.cubinglf.model.Puzzle;
import pt.cubinglf.puzzle.Clock;
import pt.cubinglf.puzzle.PuzzleModels;
import pt.cubinglf.puzzle.Square1;
import pt.cubinglf.puzzle.StickerPuzzle;
import pt.cubinglf.puzzle.StickerPuzzles;

/** Desenha o estado do puzzle depois de aplicar o scramble. */
public final class ScrambleView extends Canvas {

    private static final Color OUTLINE = Color.web("#111317");
    /** Cor das peças fora da etapa (destaque dos modos de treino). */
    private static final Color MASKED = Color.web("#55595f");
    private static final Color[] SQ1_SIDES = {
            rgb(StickerPuzzles.BLUE), rgb(StickerPuzzles.RED), rgb(StickerPuzzles.GREEN), rgb(StickerPuzzles.ORANGE)};
    private static final Color[] SQ1_FACES = {rgb(StickerPuzzles.WHITE), rgb(StickerPuzzles.YELLOW)};

    public ScrambleView(double width, double height) {
        super(width, height);
    }

    private static Color rgb(int v) {
        return Color.rgb((v >> 16) & 0xFF, (v >> 8) & 0xFF, v & 0xFF);
    }

    public void clear() {
        getGraphicsContext2D().clearRect(0, 0, getWidth(), getHeight());
    }

    public void show(Puzzle puzzle, String scramble) {
        clear();
        if (scramble == null) { // vazio = puzzle resolvido (passo a passo, no início)
            return;
        }
        GraphicsContext g = getGraphicsContext2D();
        try {
            switch (puzzle) {
                case SQUARE_1 -> drawSquare1(g, Square1.fromScramble(scramble));
                case CLOCK -> drawClock(g, Clock.fromScramble(scramble));
                default -> {
                    StickerPuzzle model = PuzzleModels.get(puzzle);
                    drawNet(g, model, model.applyScramble(StageMask.start(puzzle, model), scramble));
                }
            }
        } catch (RuntimeException e) {
            clear();
            g.setFill(Color.web("#8a8f99"));
            g.setFont(Font.font(13));
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.CENTER);
            g.fillText(I18n.t("Não foi possível desenhar o scramble"), getWidth() / 2, getHeight() / 2);
        }
    }

    // ------------------------------------------------------------ planificações

    private void drawNet(GraphicsContext g, StickerPuzzle model, int[] state) {
        double[] b = model.bounds();
        double margin = 6;
        double scale = Math.min((getWidth() - 2 * margin) / (b[2] - b[0]), (getHeight() - 2 * margin) / (b[3] - b[1]));
        double ox = (getWidth() - (b[2] - b[0]) * scale) / 2 - b[0] * scale;
        double oy = (getHeight() + (b[3] - b[1]) * scale) / 2 + b[1] * scale;
        g.setStroke(OUTLINE);
        g.setLineWidth(Math.max(1, Math.min(2, scale * 0.06)));
        for (int i = 0; i < model.size(); i++) {
            double[] nx = model.netX(i);
            double[] ny = model.netY(i);
            double[] xs = new double[nx.length];
            double[] ys = new double[ny.length];
            for (int k = 0; k < nx.length; k++) {
                xs[k] = ox + nx[k] * scale;
                ys[k] = oy - ny[k] * scale;
            }
            g.setFill(state[i] >= model.faceCount() ? MASKED : rgb(model.face(state[i]).rgb()));
            g.fillPolygon(xs, ys, xs.length);
            g.strokePolygon(xs, ys, xs.length);
        }
    }

    // ------------------------------------------------------------ Square-1

    private void drawSquare1(GraphicsContext g, Square1 sq) {
        // Raio máximo da peça com a faixa lateral: √2 · 1.22 ≈ 1.73 vezes r.
        double r = Math.min((getHeight() / 2 - 4) / 1.73, (getWidth() / 4 - 6) / 1.73);
        double cy = getHeight() / 2;
        drawSq1Layer(g, sq, true, getWidth() * 0.27, cy, r);
        drawSq1Layer(g, sq, false, getWidth() * 0.73, cy, r);
    }

    private void drawSq1Layer(GraphicsContext g, Square1 sq, boolean top, double cx, double cy, double r) {
        double re = 1 / Math.cos(Math.toRadians(15));
        double rc = Math.sqrt(2);
        double band = 1.22;
        g.setStroke(OUTLINE);
        g.setLineWidth(1.5);
        for (int s = 0; s < 12; s++) {
            int piece = top ? sq.topPiece(s) : sq.bottomPiece(s);
            int prev = top ? sq.topPiece((s + 11) % 12) : sq.bottomPiece((s + 11) % 12);
            if (piece == prev) {
                continue; // não é o início de uma peça
            }
            double a = 15 + 30 * s;
            Color face = SQ1_FACES[top ? sq.topColor(s) : sq.bottomColor(s)];
            if (Square1.isCorner(piece)) {
                int s2 = (s + 1) % 12;
                double[][] kite = {{0, 0}, polar(a, re), polar(a + 30, rc), polar(a + 60, re)};
                fill(g, kite, face, cx, cy, r, top);
                Color c1 = SQ1_SIDES[top ? sq.topSide(s) : sq.bottomSide(s)];
                Color c2 = SQ1_SIDES[top ? sq.topSide(s2) : sq.bottomSide(s2)];
                fill(g, bandQuad(polar(a, re), polar(a + 30, rc), band), c1, cx, cy, r, top);
                fill(g, bandQuad(polar(a + 30, rc), polar(a + 60, re), band), c2, cx, cy, r, top);
            } else {
                double[][] tri = {{0, 0}, polar(a, re), polar(a + 30, re)};
                fill(g, tri, face, cx, cy, r, top);
                Color c = SQ1_SIDES[top ? sq.topSide(s) : sq.bottomSide(s)];
                fill(g, bandQuad(polar(a, re), polar(a + 30, re), band), c, cx, cy, r, top);
            }
        }
        // Linha de corte (a "/" roda a metade direita).
        g.setStroke(Color.web("#ff5c5c"));
        g.setLineWidth(1.5);
        double[] p1 = polar(15, 1.45);
        double[] p2 = polar(195, 1.45);
        double m = top ? 1 : -1;
        g.strokeLine(cx + m * p1[0] * r, cy + p1[1] * r, cx + m * p2[0] * r, cy + p2[1] * r);
    }

    /** Ângulo em graus no sentido horário a partir de trás (topo do desenho). */
    private static double[] polar(double deg, double radius) {
        double a = Math.toRadians(deg);
        return new double[]{Math.sin(a) * radius, -Math.cos(a) * radius};
    }

    private static double[][] bandQuad(double[] p, double[] q, double band) {
        return new double[][]{p, q, {q[0] * band, q[1] * band}, {p[0] * band, p[1] * band}};
    }

    /** A camada de baixo é desenhada vista de baixo (espelhada). */
    private static void fill(GraphicsContext g, double[][] pts, Color color, double cx, double cy, double r, boolean top) {
        double[] xs = new double[pts.length];
        double[] ys = new double[pts.length];
        for (int i = 0; i < pts.length; i++) {
            xs[i] = cx + (top ? 1 : -1) * pts[i][0] * r;
            ys[i] = cy + pts[i][1] * r;
        }
        g.setFill(color);
        g.fillPolygon(xs, ys, xs.length);
        g.strokePolygon(xs, ys, xs.length);
    }

    // ------------------------------------------------------------ Clock

    /** Frente e verso lado a lado, com o desenho plano do tutorial (ver {@link ClockPlano}). */
    private void drawClock(GraphicsContext g, Clock clock) {
        double half = ClockPlano.R + 1; // meia largura de um lado, em mm
        double mm = Math.min(getWidth() / (4 * half + 8), (getHeight() - 6) / (2 * half));
        double gap = (getWidth() - 4 * half * mm) / 3;
        double cy = getHeight() / 2;
        ClockPlano.draw(g, gap + half * mm, cy, mm, true, clock);
        ClockPlano.draw(g, 2 * gap + 3 * half * mm, cy, mm, false, clock);
    }
}
