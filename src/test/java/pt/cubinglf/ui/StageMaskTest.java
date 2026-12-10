package pt.cubinglf.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import pt.cubinglf.model.Puzzle;
import pt.cubinglf.model.TrainingMode;
import pt.cubinglf.puzzle.PuzzleModels;
import pt.cubinglf.puzzle.StickerPuzzle;

class StageMaskTest {

    private static long visible(TrainingMode m) {
        StickerPuzzle c = PuzzleModels.get(Puzzle.CUBE_3);
        StageMask.set(Puzzle.CUBE_3, m, true);
        return Arrays.stream(StageMask.start(Puzzle.CUBE_3, c)).filter(v -> v != StageMask.grey(c)).count();
    }

    @Test
    void autocolantesVisiveisPorEtapa() {
        assertEquals(54, visible(TrainingMode.OFFICIAL));
        assertEquals(6 + 4 * 2, visible(TrainingMode.EASY_CROSS), "centros + 4 arestas de baixo");
        assertEquals(54 - 20, visible(TrainingMode.F2L), "tudo menos a camada de cima (o centro U fica)");
        assertEquals(6 + 20, visible(TrainingMode.PLL), "centros + camada de cima");
        assertEquals(6 + 8, visible(TrainingMode.OLL_CORNERS), "centros + autocolantes de cima da última camada");
        assertEquals(54 - 24, visible(TrainingMode.CORNERS_ONLY), "sem as 12 arestas");
        assertEquals(54 - 24, visible(TrainingMode.EDGES_ONLY), "sem as 8 esquinas");
    }

    @Test
    void desligadoOuOutroPuzzle() {
        StickerPuzzle c = PuzzleModels.get(Puzzle.CUBE_3);
        StageMask.set(Puzzle.CUBE_3, TrainingMode.PLL, false);
        assertEquals(0, Arrays.stream(StageMask.start(Puzzle.CUBE_3, c)).filter(v -> v == StageMask.grey(c)).count());
        StageMask.set(Puzzle.CUBE_3, TrainingMode.PLL, true);
        StickerPuzzle two = PuzzleModels.get(Puzzle.CUBE_2);
        assertEquals(0, Arrays.stream(StageMask.start(Puzzle.CUBE_2, two)).filter(v -> v == StageMask.grey(two)).count());
        StageMask.set(null, TrainingMode.OFFICIAL, true);
    }
}
