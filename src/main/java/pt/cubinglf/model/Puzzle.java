package pt.cubinglf.model;


import pt.cubinglf.I18n;
/** Puzzles suportados. Cada puzzle tem a sua própria lista de tempos. */
public enum Puzzle {
    CUBE_2("2x2x2"),
    CUBE_3("3x3x3"),
    CUBE_3_OH(I18n.t("3x3x3 Uma mão")),
    CUBE_3_BLD(I18n.t("3x3x3 Às cegas")),
    CUBE_3_FMC(I18n.t("3x3x3 Menos movimentos")),
    CUBE_3_MBLD(I18n.t("3x3x3 Multi-cegas")),
    CUBE_4("4x4x4"),
    CUBE_4_BLD(I18n.t("4x4x4 Às cegas")),
    CUBE_5("5x5x5"),
    CUBE_5_BLD(I18n.t("5x5x5 Às cegas")),
    CUBE_6("6x6x6"),
    CUBE_7("7x7x7"),
    PYRAMINX(I18n.t("Pyraminx")),
    SKEWB(I18n.t("Skewb")),
    MEGAMINX(I18n.t("Megaminx")),
    SQUARE_1(I18n.t("Square-1")),
    CLOCK(I18n.t("Clock")),
    FTO("FTO");

    private final String label;

    Puzzle(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }

    /**
     * Categoria do cubo físico. "Uma mão", "Às cegas", "Multi-cegas" e "Menos movimentos" são
     * modalidades de competição: usam um 3x3x3 (ou o 4x4x4/5x5x5 nas cegas), e é esse o cubo da coleção.
     */
    public Puzzle cubeCategory() {
        return switch (this) {
            case CUBE_3_OH, CUBE_3_BLD, CUBE_3_FMC, CUBE_3_MBLD -> CUBE_3;
            case CUBE_4_BLD -> CUBE_4;
            case CUBE_5_BLD -> CUBE_5;
            default -> this;
        };
    }

    /** Modalidade às cegas (sem inspeção: a memorização conta no tempo). */
    public boolean isBlind() {
        return this == CUBE_3_BLD || this == CUBE_4_BLD || this == CUBE_5_BLD || this == CUBE_3_MBLD;
    }

    /** 3x3x3 Menos movimentos: 60 minutos e o resultado é o número de movimentos da solução. */
    public boolean isFewestMoves() {
        return this == CUBE_3_FMC;
    }

    /** 3x3x3 Multi-cegas: vários cubos numa tentativa; o resultado é "resolvidos/tentados" e o tempo. */
    public boolean isMultiBlind() {
        return this == CUBE_3_MBLD;
    }

    /** Categorias de cubo para a coleção (sem as modalidades de competição). */
    public static java.util.List<Puzzle> cubeCategories() {
        return java.util.Arrays.stream(values()).filter(p -> p.cubeCategory() == p).toList();
    }

    /** Converte o nome guardado em ficheiro; devolve 3x3x3 se o nome for desconhecido. */
    public static Puzzle fromName(String name) {
        try {
            return valueOf(name);
        } catch (IllegalArgumentException | NullPointerException e) {
            return CUBE_3;
        }
    }
}
