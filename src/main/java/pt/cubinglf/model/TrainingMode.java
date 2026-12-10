package pt.cubinglf.model;


import pt.cubinglf.I18n;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Modos de treino: scrambles que só baralham uma parte do puzzle (ex.: só a última camada).
 * {@link #OFFICIAL} é o scramble normal da WCA. Cada modo tem as suas sessões e estatísticas.
 */
public enum TrainingMode {
    OFFICIAL(I18n.t("Oficial (WCA)"), "", I18n.t("Scramble normal de estado aleatório")),

    EASY_CROSS(I18n.t("Cruz fácil"), "cruz", I18n.t("Cruz resolúvel em 2 a 4 movimentos; o resto aleatório"), Puzzle.CUBE_3, Puzzle.CUBE_3_OH),
    F2L(I18n.t("F2L (cruz feita)"), "f2l", I18n.t("Cruz resolvida; o resto aleatório"), Puzzle.CUBE_3, Puzzle.CUBE_3_OH),
    LSLL(I18n.t("Último par + LL"), "lsll", I18n.t("F2L feito menos o par da frente-direita; última camada aleatória"),
            Puzzle.CUBE_3, Puzzle.CUBE_3_OH),
    LL(I18n.t("Última camada (OLL + PLL)"), "ll", I18n.t("F2L feito; última camada aleatória"), Puzzle.CUBE_3, Puzzle.CUBE_3_OH),
    ZBLL(I18n.t("ZBLL / COLL"), "zbll", I18n.t("F2L feito e arestas da última camada orientadas"), Puzzle.CUBE_3, Puzzle.CUBE_3_OH),
    OLL_CORNERS("OCLL", "ocll", I18n.t("Última camada com arestas orientadas e esquinas por orientar; tudo permutado"),
            Puzzle.CUBE_3, Puzzle.CUBE_3_OH),
    PLL("PLL", "pll", I18n.t("Última camada orientada; só falta permutar"), Puzzle.CUBE_3, Puzzle.CUBE_3_OH),
    CLL(I18n.t("Esquinas da LL"), "cll", I18n.t("Só as esquinas da última camada baralhadas"), Puzzle.CUBE_3, Puzzle.CUBE_3_OH),
    ELL(I18n.t("Arestas da LL"), "ell", I18n.t("Só as arestas da última camada baralhadas"), Puzzle.CUBE_3, Puzzle.CUBE_3_OH),
    CORNERS_ONLY(I18n.t("Só esquinas"), "esquinas", I18n.t("Arestas resolvidas; esquinas aleatórias (treino de BLD)"),
            Puzzle.CUBE_3, Puzzle.CUBE_3_BLD),
    EDGES_ONLY(I18n.t("Só arestas"), "arestas", I18n.t("Esquinas resolvidas; arestas aleatórias (treino de BLD)"),
            Puzzle.CUBE_3, Puzzle.CUBE_3_BLD),
    RU("<R, U>", "ru", I18n.t("Só movimentos R e U (25 movimentos aleatórios)"), Puzzle.CUBE_3, Puzzle.CUBE_3_OH, Puzzle.CUBE_2),
    LU("<L, U>", "lu", I18n.t("Só movimentos L e U (25 movimentos aleatórios)"), Puzzle.CUBE_3, Puzzle.CUBE_3_OH),
    RUF("<R, U, F>", "ruf", I18n.t("Só movimentos R, U e F (25 movimentos aleatórios)"), Puzzle.CUBE_3),

    CUBE_SHAPE(I18n.t("Forma de cubo"), "forma", I18n.t("Já em forma de cubo; só falta resolver as peças"), Puzzle.SQUARE_1),

    FTO_MOVES(I18n.t("Movimentos aleatórios"), "movs", I18n.t("30 movimentos aleatórios, como o tipo \"random move\" do csTimer"), Puzzle.FTO);

    private final String label;
    private final String code;
    private final String description;
    private final Set<Puzzle> puzzles;

    TrainingMode(String label, String code, String description, Puzzle... puzzles) {
        this.label = label;
        this.code = code;
        this.description = description;
        this.puzzles = puzzles.length == 0 ? Set.of(Puzzle.values()) : Set.of(puzzles);
    }

    public String label() {
        return label;
    }

    /** Código guardado no ficheiro de tempos ("" para o oficial). */
    public String code() {
        return code;
    }

    public String description() {
        return description;
    }

    public boolean appliesTo(Puzzle puzzle) {
        return puzzles.contains(puzzle);
    }

    /** Modos disponíveis para um puzzle (o oficial é sempre o primeiro). */
    public static List<TrainingMode> forPuzzle(Puzzle puzzle) {
        return Arrays.stream(values()).filter(m -> m.appliesTo(puzzle)).toList();
    }

    public static TrainingMode fromCode(String code) {
        for (TrainingMode m : values()) {
            if (m.code.equals(code)) {
                return m;
            }
        }
        return OFFICIAL;
    }

    @Override
    public String toString() {
        return label;
    }
}
