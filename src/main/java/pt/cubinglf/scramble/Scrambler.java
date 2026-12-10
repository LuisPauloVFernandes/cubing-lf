package pt.cubinglf.scramble;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import pt.cubinglf.model.Puzzle;
import pt.cubinglf.model.TrainingMode;
import pt.cubinglf.puzzle.Clock;
import pt.cubinglf.puzzle.Square1;
import pt.cubinglf.puzzle.StickerPuzzle;
import pt.cubinglf.puzzle.StickerPuzzles;
import pt.cubinglf.puzzle.Vec3;

/**
 * Gera scrambles como a WCA:
 * <ul>
 *   <li>Estado aleatório: 2x2, 3x3 (Kociemba), 4x4 (redução em 4 fases), Pyraminx, Skewb,
 *       Square-1 e Clock.</li>
 *   <li>Movimentos aleatórios (como a WCA): 5x5, 6x6, 7x7 e Megaminx (notação Pochmann).</li>
 * </ul>
 */
public final class Scrambler {

    // Pares de faces opostas partilham o eixo (índice / 2).
    private static final String[] FACES = {"U", "D", "R", "L", "F", "B"};
    // U, R e F aceitam camadas largas até n/2; D, L e B até (n-1)/2 (notação WCA).
    private static final boolean[] MAIN_FACE = {true, false, true, false, true, false};
    private static final String[] MODS = {"", "'", "2"};

    private final Random rnd;

    public Scrambler(Random rnd) {
        this.rnd = rnd;
    }

    /** Constrói as tabelas dos solvers (demora alguns segundos); pode ser chamado em segundo plano. */
    public static void warmUp() {
        for (WarmUp w : warmUpSteps()) {
            w.task().run();
        }
    }

    /**
     * Um passo da preparação dos solvers: o texto para o splash, o trabalho e os puzzles que precisam
     * dele (para preparar primeiro o do puzzle escolhido).
     */
    public record WarmUp(String label, Runnable task, java.util.Set<Puzzle> puzzles) {

        /** Verdadeiro se o puzzle precisa deste passo para gerar o primeiro scramble. */
        public boolean neededBy(Puzzle p) {
            return puzzles.contains(p);
        }
    }

    /** Os passos da preparação, por ordem (o 3x3 primeiro: o 4x4 e os modos de treino também o usam). */
    public static List<WarmUp> warmUpSteps() {
        java.util.Set<Puzzle> three = java.util.EnumSet.of(Puzzle.CUBE_3, Puzzle.CUBE_3_OH, Puzzle.CUBE_3_BLD,
                Puzzle.CUBE_3_FMC, Puzzle.CUBE_3_MBLD, Puzzle.CUBE_4, Puzzle.CUBE_4_BLD);
        return List.of(
                new WarmUp("A preparar o solver do 3x3 (Kociemba)...", TwoPhaseSolver::warmUp, three),
                new WarmUp("A preparar o 2x2, o Pyraminx e o Skewb...", () -> {
                    Small.cube2();
                    Small.pyraminx();
                    Small.skewb();
                }, java.util.EnumSet.of(Puzzle.CUBE_2, Puzzle.PYRAMINX, Puzzle.SKEWB)),
                new WarmUp("A preparar o Square-1...", () -> Square1Solver.isCorner(0), java.util.EnumSet.of(Puzzle.SQUARE_1)),
                new WarmUp("A preparar o 4x4...", FourSolver::warmUp, java.util.EnumSet.of(Puzzle.CUBE_4, Puzzle.CUBE_4_BLD)),
                new WarmUp("A preparar o FTO...", FtoSolver::warmUp, java.util.EnumSet.of(Puzzle.FTO)));
    }

    /** Scramble para um puzzle num modo de treino ({@link TrainingMode#OFFICIAL} = scramble da WCA). */
    public String generate(Puzzle puzzle, TrainingMode mode) {
        if (mode == null || mode == TrainingMode.OFFICIAL || !mode.appliesTo(puzzle)) {
            return generate(puzzle);
        }
        return switch (mode) {
            case CUBE_SHAPE -> Square1Solver.cubeShapeScramble(rnd);
            case FTO_MOVES -> fto(30);
            case RU -> TrainingScrambles.randomMoves(rnd, "RU", puzzle == Puzzle.CUBE_2 ? 15 : 25);
            default -> TrainingScrambles.generate(mode, rnd);
        };
    }

    public String generate(Puzzle puzzle) {
        return switch (puzzle) {
            case CUBE_2 -> Small.cube2().randomStateScramble(rnd, 4);
            case CUBE_3, CUBE_3_OH -> TwoPhaseSolver.randomStateScramble(rnd);
            case CUBE_3_BLD -> TwoPhaseSolver.randomStateScramble(rnd) + blindOrientation();
            case CUBE_3_FMC -> fewestMoves();
            case CUBE_3_MBLD -> multiBlind(2);
            case CUBE_4 -> FourSolver.randomStateScramble(rnd);
            case CUBE_4_BLD -> FourSolver.randomStateScramble(rnd)
                    + orientation(new String[] {"x", "z"}, "y");
            case CUBE_5 -> cube(5, 60);
            case CUBE_5_BLD -> cube(5, 60) + orientation(new String[] {"3Rw", "3Fw"}, "3Uw");
            case CUBE_6 -> cube(6, 80);
            case CUBE_7 -> cube(7, 100);
            case PYRAMINX -> Small.pyraminx().randomStateScramble(rnd, 6) + pyraminxTips();
            case SKEWB -> Small.skewb().randomStateScramble(rnd, 7);
            case MEGAMINX -> megaminx();
            case SQUARE_1 -> Square1Solver.randomStateScramble(rnd);
            case CLOCK -> Clock.randomScramble(rnd);
            case FTO -> FtoSolver.randomStateScramble(rnd);
        };
    }

    /** Orientação aleatória no fim do 3BLD (24 orientações com movimentos largos). */
    private String blindOrientation() {
        return orientation(new String[] {"Rw", "Fw"}, "Uw");
    }

    /**
     * Uma das 24 orientações do cubo, como a WCA põe no fim dos scrambles às cegas: primeiro escolhe
     * a face de cima (nada, a1, a1 2, a1', a2, a2'), depois roda à volta dela (nada, b, b2, b').
     * 3BLD usa Rw/Fw/Uw, 4BLD as rotações x/z/y e 5BLD 3Rw/3Fw/3Uw.
     */
    private String orientation(String[] a, String b) {
        String[] first = {"", a[0], a[0] + "2", a[0] + "'", a[1], a[1] + "'"};
        String[] second = {"", b, b + "2", b + "'"};
        String x = first[rnd.nextInt(first.length)];
        String y = second[rnd.nextInt(second.length)];
        return (x.isEmpty() ? "" : " " + x) + (y.isEmpty() ? "" : " " + y);
    }

    /**
     * FMC como a WCA: começa e acaba em R' U' F, e o meio é um scramble de estado aleatório que não
     * começa por F/B nem acaba em R/L (para não cancelar nem comutar com as pontas).
     */
    String fewestMoves() {
        while (true) {
            String s = TwoPhaseSolver.randomStateScramble(rnd);
            String[] t = s.split(" ");
            char first = t[0].charAt(0);
            char last = t[t.length - 1].charAt(0);
            if (first != 'F' && first != 'B' && last != 'R' && last != 'L') {
                return "R' U' F " + s + " R' U' F";
            }
        }
    }

    /** Multi-cegas: n scrambles de 3BLD, um por linha. */
    public String multiBlind(int n) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(TwoPhaseSolver.randomStateScramble(rnd) + blindOrientation());
        }
        return String.join("\n", out);
    }

    private String pyraminxTips() {
        StringBuilder sb = new StringBuilder();
        for (String tip : new String[]{"u", "l", "r", "b"}) {
            int r = rnd.nextInt(3);
            if (r == 1) {
                sb.append(' ').append(tip);
            } else if (r == 2) {
                sb.append(' ').append(tip).append('\'');
            }
        }
        return sb.toString();
    }

    String cube(int n, int length) {
        List<String> moves = new ArrayList<>(length);
        Set<Integer> usedOnAxis = new HashSet<>();
        int lastAxis = -1;
        while (moves.size() < length) {
            int face = rnd.nextInt(6);
            int maxDepth = MAIN_FACE[face] ? n / 2 : (n - 1) / 2;
            int depth = 1 + rnd.nextInt(maxDepth);
            int axis = face / 2;
            int key = face * 10 + depth;
            if (axis == lastAxis) {
                if (usedOnAxis.contains(key)) {
                    continue; // ex.: R L R, ou R R
                }
            } else {
                usedOnAxis.clear();
                lastAxis = axis;
            }
            usedOnAxis.add(key);
            moves.add(notation(FACES[face], depth) + MODS[rnd.nextInt(3)]);
        }
        return String.join(" ", moves);
    }

    private static String notation(String face, int depth) {
        if (depth == 1) {
            return face;
        }
        return (depth == 2 ? "" : String.valueOf(depth)) + face + "w";
    }

    /**
     * FTO por movimentos aleatórios, como o tipo "random move" do csTimer: faces agrupadas por eixo
     * (faces opostas); nunca a mesma face seguida nem a mesma face duas vezes no mesmo eixo seguido.
     */
    String fto(int length) {
        String[][] axes = {{"U", "D"}, {"F", "B"}, {"L", "BR"}, {"R", "BL"}};
        List<String> moves = new ArrayList<>(length);
        Set<String> usedOnAxis = new HashSet<>();
        int lastAxis = -1;
        while (moves.size() < length) {
            int axis = rnd.nextInt(4);
            String face = axes[axis][rnd.nextInt(2)];
            if (axis == lastAxis) {
                if (usedOnAxis.contains(face)) {
                    continue;
                }
            } else {
                usedOnAxis.clear();
                lastAxis = axis;
            }
            usedOnAxis.add(face);
            moves.add(face + (rnd.nextBoolean() ? "" : "'"));
        }
        return String.join(" ", moves);
    }

    /** Notação Pochmann: 7 linhas de R/D seguidas de U ou U'. */
    String megaminx() {
        List<String> lines = new ArrayList<>(7);
        for (int line = 0; line < 7; line++) {
            StringBuilder sb = new StringBuilder();
            boolean lastDPlus = false;
            for (int i = 0; i < 5; i++) {
                sb.append("R").append(rnd.nextBoolean() ? "++" : "--").append(' ');
                lastDPlus = rnd.nextBoolean();
                sb.append("D").append(lastDPlus ? "++" : "--").append(' ');
            }
            sb.append(lastDPlus ? "U" : "U'");
            lines.add(sb.toString());
        }
        return String.join("\n", lines);
    }

    /** Solvers dos puzzles pequenos, construídos só quando são precisos. */
    static final class Small {
        private static volatile MitmSolver cube2;
        private static volatile MitmSolver pyraminx;
        private static volatile MitmSolver skewb;

        static MitmSolver cube2() {
            if (cube2 == null) {
                synchronized (Small.class) {
                    if (cube2 == null) {
                        cube2 = new MitmSolver(StickerPuzzles.cube(2),
                                new String[]{"R", "R2", "R'", "U", "U2", "U'", "F", "F2", "F'"}, null, 6);
                    }
                }
            }
            return cube2;
        }

        static MitmSolver pyraminx() {
            if (pyraminx == null) {
                synchronized (Small.class) {
                    if (pyraminx == null) {
                        StickerPuzzle p = StickerPuzzles.pyraminx();
                        // As pontas resolvem-se à parte: ignoram-se na comparação de estados.
                        boolean[] tips = new boolean[p.size()];
                        Vec3[] vertices = {new Vec3(0, 1, 0), new Vec3(-Math.sqrt(2.0 / 3), -1.0 / 3, Math.sqrt(2) / 3),
                                new Vec3(Math.sqrt(2.0 / 3), -1.0 / 3, Math.sqrt(2) / 3), new Vec3(0, -1.0 / 3, -2 * Math.sqrt(2) / 3)};
                        for (int i = 0; i < p.size(); i++) {
                            for (Vec3 v : vertices) {
                                if (p.center(i).dot(v) > 5.0 / 9) {
                                    tips[i] = true;
                                }
                            }
                        }
                        pyraminx = new MitmSolver(p, new String[]{"U", "U'", "L", "L'", "R", "R'", "B", "B'"}, tips, 6);
                    }
                }
            }
            return pyraminx;
        }

        static MitmSolver skewb() {
            if (skewb == null) {
                synchronized (Small.class) {
                    if (skewb == null) {
                        skewb = new MitmSolver(StickerPuzzles.skewb(),
                                new String[]{"R", "R'", "U", "U'", "L", "L'", "B", "B'"}, null, 6);
                    }
                }
            }
            return skewb;
        }
    }
}
