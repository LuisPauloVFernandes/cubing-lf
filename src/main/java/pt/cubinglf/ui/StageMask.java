package pt.cubinglf.ui;

import pt.cubinglf.model.Puzzle;
import pt.cubinglf.model.TrainingMode;
import pt.cubinglf.puzzle.StickerPuzzle;
import pt.cubinglf.puzzle.Vec3;

/**
 * Destaque da etapa nos modos de treino do 3x3 (ideia dos "stages" do alg.cubing.net): as peças que
 * não interessam para a etapa ficam a cinzento na planificação e no 3D. Por exemplo, na "Cruz fácil"
 * só se veem as arestas de baixo e os centros; na "PLL" a F2L fica cinzenta.
 *
 * <p>Funciona marcando a cinzento os autocolantes no puzzle resolvido (com a cor {@link #grey(StickerPuzzle)},
 * um índice a seguir às faces): os movimentos levam as marcas consigo, e os desenhos só têm de pintar
 * essa cor extra.
 */
public final class StageMask {

    private static Puzzle puzzle;
    private static TrainingMode mode = TrainingMode.OFFICIAL;
    private static boolean enabled = true;

    private StageMask() {
    }

    /** Puzzle e modo de treino atuais (chamado pela janela principal). */
    public static void set(Puzzle p, TrainingMode m, boolean on) {
        puzzle = p;
        mode = m == null ? TrainingMode.OFFICIAL : m;
        enabled = on;
    }

    /** Índice da cor cinzenta: a seguir às cores das faces. */
    public static int grey(StickerPuzzle model) {
        return model.faceCount();
    }

    /** Estado inicial para desenhar: o resolvido, com as peças fora da etapa a cinzento. */
    public static int[] start(Puzzle p, StickerPuzzle model) {
        int[] s = model.solvedState();
        if (!enabled || p != puzzle || p.cubeCategory() != Puzzle.CUBE_3 || model.size() != 54) {
            return s;
        }
        for (int i = 0; i < s.length; i++) {
            if (!visible(mode, model, i)) {
                s[i] = grey(model);
            }
        }
        return s;
    }

    /** Verdadeiro se o modo de treino tem destaque (os outros mostram o cubo todo). */
    public static boolean hasMask(TrainingMode m) {
        return switch (m) {
            case EASY_CROSS, F2L, LL, ZBLL, OLL_CORNERS, PLL, CLL, ELL, CORNERS_ONLY, EDGES_ONLY -> true;
            default -> false;
        };
    }

    /**
     * Se o autocolante resolvido {@code i} se vê no modo. As peças classificam-se pela posição do
     * cubinho (camada de cima y = 1, de baixo y = −1) e pelo número de faces (centro, aresta, esquina).
     */
    static boolean visible(TrainingMode m, StickerPuzzle model, int i) {
        Vec3 c = model.center(i);
        int x = clamp(c.x());
        int y = clamp(c.y());
        int z = clamp(c.z());
        int faces = Math.abs(x) + Math.abs(y) + Math.abs(z);
        boolean centre = faces == 1;
        boolean edge = faces == 2;
        boolean corner = faces == 3;
        boolean onUFace = c.y() > 1.4; // autocolante na face de cima (U)
        return switch (m) {
            case EASY_CROSS -> centre || (edge && y == -1);
            case F2L -> centre || y <= 0;
            case LL, ZBLL, PLL, CLL, ELL -> centre || y == 1;
            case OLL_CORNERS -> centre || (y == 1 && onUFace);
            case CORNERS_ONLY -> !edge;
            case EDGES_ONLY -> !corner;
            default -> true;
        };
    }

    private static int clamp(double v) {
        return v > 0.5 ? 1 : v < -0.5 ? -1 : 0;
    }
}
