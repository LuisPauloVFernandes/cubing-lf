package pt.cubinglf.puzzle;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import pt.cubinglf.model.Puzzle;

/** Modelos geométricos partilhados (planificação e 3D), construídos só quando são precisos. */
public final class PuzzleModels {

    private static final Map<Puzzle, StickerPuzzle> CACHE = new ConcurrentHashMap<>();

    private PuzzleModels() {
    }

    /** Esquece os modelos (por exemplo, depois de mudar as cores dos cubos). */
    public static void clear() {
        CACHE.clear();
    }

    /** Verdadeiro se o puzzle tem modelo de autocolantes (todos menos o Square-1 e o Clock). */
    public static boolean hasModel(Puzzle p) {
        return p != Puzzle.SQUARE_1 && p != Puzzle.CLOCK;
    }

    public static StickerPuzzle get(Puzzle p) {
        return CACHE.computeIfAbsent(p.cubeCategory(), PuzzleModels::build);
    }

    private static StickerPuzzle build(Puzzle p) {
        return switch (p) {
            case CUBE_2 -> StickerPuzzles.cube(2);
            case CUBE_3 -> StickerPuzzles.cube(3);
            case CUBE_4 -> StickerPuzzles.cube(4);
            case CUBE_5 -> StickerPuzzles.cube(5);
            case CUBE_6 -> StickerPuzzles.cube(6);
            case CUBE_7 -> StickerPuzzles.cube(7);
            case PYRAMINX -> StickerPuzzles.pyraminx();
            case SKEWB -> StickerPuzzles.skewb();
            case MEGAMINX -> StickerPuzzles.megaminx();
            case FTO -> StickerPuzzles.fto();
            default -> throw new IllegalArgumentException(p.name());
        };
    }
}
