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
import pt.cubinglf.puzzle.StickerPuzzle;
import pt.cubinglf.puzzle.StickerPuzzle.Turn;
import pt.cubinglf.puzzle.Vec3;

/**
 * Vista 3D de um puzzle de autocolantes (cubos, Pyraminx, Skewb, Megaminx), com animação do
 * scramble movimento a movimento.
 *
 * <p>Cada posição tem um autocolante fixo no espaço; a cor vem do estado. Para animar um movimento,
 * os autocolantes que rodam passam para um grupo que roda até ao ângulo do movimento; no fim, o
 * grupo volta a zero e as cores passam a ser as do estado seguinte.
 */
public final class PuzzleView3D extends View3D {

    private static final Object LAYER = new Object();

    private StickerPuzzle puzzle;
    private Node[] nodes = new Node[0];
    private PhongMaterial[] materials = new PhongMaterial[0];
    private int[] state;
    private Timeline animation;

    /** Um autocolante: a parte colorida e o fundo preto, juntos para rodarem ao mesmo tempo. */
    private record Node(Group group, MeshView sticker) {
    }

    public PuzzleView3D(double width, double height) {
        super(width, height);
    }

    /** Mostra um puzzle num estado (sem animação). Reconstrói a malha se o puzzle mudou. */
    public void show(StickerPuzzle p, int[] newState) {
        stopAnimation();
        if (p != puzzle) {
            build(p);
        }
        state = newState.clone();
        paint();
    }

    public void clear() {
        stopAnimation();
        model.getChildren().clear();
        puzzle = null;
        nodes = new Node[0];
    }

    /**
     * Anima o scramble a partir do puzzle resolvido. {@code onDone} corre no fim (ou não corre,
     * se a animação for interrompida por outro {@link #show}).
     */
    public void animate(StickerPuzzle p, String scramble, Runnable onDone) {
        animateFrom(p, p.solvedState(), scramble, onDone);
    }

    /** Anima os movimentos a partir do estado indicado. */
    public void animateFrom(StickerPuzzle p, int[] from, String scramble, Runnable onDone) {
        show(p, from);
        List<String> moves = new ArrayList<>();
        for (String t : scramble.trim().split("\\s+")) {
            if (!t.isEmpty()) {
                moves.add(t);
            }
        }
        double perMove = Math.max(70, Math.min(260, 6000.0 / Math.max(1, moves.size())));
        step(moves, 0, perMove, onDone);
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
            for (Node n : nodes) {
                if (n.group().getParent() != model) {
                    ((Group) n.group().getParent()).getChildren().remove(n.group());
                    model.getChildren().add(n.group());
                }
            }
            model.getChildren().removeIf(c -> c instanceof Group g && g.getUserData() == LAYER);
        }
    }

    private void step(List<String> moves, int i, double millis, Runnable onDone) {
        if (i >= moves.size()) {
            animation = null;
            if (onDone != null) {
                onDone.run();
            }
            return;
        }
        String token = moves.get(i);
        List<Turn> turns = puzzle.turns(token);
        if (turns == null || turns.size() != 1) { // sem animação: aplica logo
            state = puzzle.apply(state, token);
            paint();
            step(moves, i + 1, millis, onDone);
            return;
        }
        Turn turn = turns.get(0);
        Group layer = new Group();
        layer.setUserData(LAYER);
        for (int s = 0; s < nodes.length; s++) {
            if (puzzle.moves(s, turn)) {
                model.getChildren().remove(nodes[s].group());
                layer.getChildren().add(nodes[s].group());
            }
        }
        Vec3 k = turn.axis().normalize();
        Rotate rot = new Rotate(0, new Point3D(k.x(), k.y(), k.z()));
        layer.getTransforms().add(rot);
        model.getChildren().add(layer);
        animation = new Timeline(new KeyFrame(ms(millis),
                new KeyValue(rot.angleProperty(), Math.toDegrees(rotationDegreesSign() * turn.angle()),
                        Interpolator.EASE_BOTH)));
        animation.setOnFinished(e -> {
            for (javafx.scene.Node n : new ArrayList<>(layer.getChildren())) {
                layer.getChildren().remove(n);
                model.getChildren().add(n);
            }
            model.getChildren().remove(layer);
            state = puzzle.apply(state, token);
            paint();
            step(moves, i + 1, millis, onDone);
        });
        animation.play();
    }

    /**
     * O grupo da camada está dentro do modelo (coordenadas do puzzle, mão direita); o Rotate do
     * JavaFX também é de mão direita nas suas coordenadas, por isso o sinal é o mesmo.
     */
    static double rotationDegreesSign() {
        return 1;
    }

    // ------------------------------------------------------------ malha

    private void build(StickerPuzzle p) {
        model.getChildren().clear();
        puzzle = p;
        // Pyraminx: a face da frente quase de frente (com 4 faces a vista do cubo mostra-o de lado).
        if (p.faceCount() == 4) {
            setDefaultView(12, 14);
        } else if (p.faceCount() == 8) {
            setDefaultView(16, 30); // FTO: quase de frente para o vértice U-R-L-F, como na planificação
        } else {
            setDefaultView(30, 28);
        }
        int n = p.size();
        nodes = new Node[n];
        materials = new PhongMaterial[p.faceCount() + 1]; // a última é o cinzento do destaque (StageMask)
        for (int f = 0; f < p.faceCount(); f++) {
            materials[f] = material(p.face(f).rgb());
        }
        materials[p.faceCount()] = material(0x55595F);
        PhongMaterial body = bodyMaterial();

        double radius = 0;
        for (int s = 0; s < n; s++) {
            for (Vec3 v : p.polygon(s)) {
                radius = Math.max(radius, v.length());
            }
        }
        double scale = 1.5 / radius; // o puzzle cabe numa esfera de raio 1,5
        for (int s = 0; s < n; s++) {
            List<Vec3> poly = p.polygon(s);
            Vec3 normal = p.face(p.stickerFace(s)).normal().normalize();
            MeshView back = mesh(poly, scale);
            back.setMaterial(body);
            MeshView front = mesh(inset(poly, normal, 0.86, 0.03), scale);
            Group g = new Group(back, front);
            nodes[s] = new Node(g, front);
            model.getChildren().add(g);
        }
    }

    private void paint() {
        for (int s = 0; s < nodes.length; s++) {
            nodes[s].sticker().setMaterial(materials[state[s]]);
        }
    }
}
