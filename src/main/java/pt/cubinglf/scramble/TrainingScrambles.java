package pt.cubinglf.scramble;

import java.util.List;
import java.util.Random;

import pt.cubinglf.model.TrainingMode;

/**
 * Scrambles de treino do 3x3: gera um estado aleatório só com algumas peças baralhadas
 * e devolve o inverso de uma solução de Kociemba (como nos scrambles oficiais).
 */
final class TrainingScrambles {

    // Posições (convenção de Kociemba).
    private static final int[] U_CORNERS = {0, 1, 2, 3};
    private static final int[] U_EDGES = {0, 1, 2, 3};
    private static final int[] ALL_CORNERS = {0, 1, 2, 3, 4, 5, 6, 7};
    private static final int[] ALL_EDGES = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};
    private static final int[] NOT_CROSS = {0, 1, 2, 3, 8, 9, 10, 11};
    private static final int[] NONE = {};

    private TrainingScrambles() {
    }

    static String generate(TrainingMode mode, Random rnd) {
        return switch (mode) {
            case F2L -> solveAndInvert(rnd, () -> constrained(rnd, ALL_CORNERS, true, NOT_CROSS, true));
            case EASY_CROSS -> solveAndInvert(rnd, () -> easyCross(rnd));
            case LSLL -> solveAndInvert(rnd, () -> constrained(rnd, new int[] {0, 1, 2, 3, 4}, true,
                    new int[] {0, 1, 2, 3, 8}, true));
            case LL -> solveAndInvert(rnd, () -> constrained(rnd, U_CORNERS, true, U_EDGES, true));
            case ZBLL -> solveAndInvert(rnd, () -> constrained(rnd, U_CORNERS, true, U_EDGES, false));
            case OLL_CORNERS -> solveAndInvert(rnd, () -> ocll(rnd));
            case PLL -> solveAndInvert(rnd, () -> constrained(rnd, U_CORNERS, false, U_EDGES, false));
            case CLL -> solveAndInvert(rnd, () -> constrained(rnd, U_CORNERS, true, NONE, false));
            case ELL -> solveAndInvert(rnd, () -> constrained(rnd, NONE, false, U_EDGES, true));
            case CORNERS_ONLY -> solveAndInvert(rnd, () -> constrained(rnd, ALL_CORNERS, true, NONE, false));
            case EDGES_ONLY -> solveAndInvert(rnd, () -> constrained(rnd, NONE, false, ALL_EDGES, true));
            case RU -> randomMoves(rnd, "RU", 25);
            case LU -> randomMoves(rnd, "LU", 25);
            case RUF -> randomMoves(rnd, "RUF", 25);
            default -> throw new IllegalArgumentException("Modo sem scramble de 3x3: " + mode);
        };
    }

    private static String solveAndInvert(Random rnd, java.util.function.Supplier<CubieCube> states) {
        TwoPhaseSolver solver = new TwoPhaseSolver();
        while (true) {
            CubieCube c = states.get();
            List<Integer> sol = solver.solve(c, 22);
            if (sol != null && sol.size() >= 2) {
                return TwoPhaseSolver.inverse(sol);
            }
        }
    }

    /**
     * Estado aleatório em que só as peças das posições indicadas estão baralhadas (entre si).
     * As outras ficam resolvidas. Se {@code twist}/{@code flip} for falso, as peças baralhadas
     * mantêm a orientação. A paridade é corrigida trocando duas peças baralhadas.
     */
    static CubieCube constrained(Random rnd, int[] corners, boolean twist, int[] edges, boolean flip) {
        CubieCube c = new CubieCube();
        shuffle(c.cp, corners, rnd);
        shuffle(c.ep, edges, rnd);
        if (CubieCube.parity(c.cp) != CubieCube.parity(c.ep)) {
            if (edges.length >= 2) {
                swap(c.ep, edges[0], edges[1]);
            } else {
                swap(c.cp, corners[0], corners[1]);
            }
        }
        if (twist) {
            int sum = 0;
            for (int i = 0; i < corners.length - 1; i++) {
                c.co[corners[i]] = (byte) rnd.nextInt(3);
                sum += c.co[corners[i]];
            }
            c.co[corners[corners.length - 1]] = (byte) ((3 - sum % 3) % 3);
        }
        if (flip) {
            int sum = 0;
            for (int i = 0; i < edges.length - 1; i++) {
                c.eo[edges[i]] = (byte) rnd.nextInt(2);
                sum += c.eo[edges[i]];
            }
            c.eo[edges[edges.length - 1]] = (byte) (sum % 2);
        }
        return c;
    }

    /** OCLL: arestas da LL orientadas, esquinas da LL por orientar (não todas orientadas). */
    private static CubieCube ocll(Random rnd) {
        while (true) {
            CubieCube c = constrained(rnd, U_CORNERS, true, U_EDGES, false);
            if (c.co[0] + c.co[1] + c.co[2] + c.co[3] != 0) {
                return c;
            }
        }
    }

    /**
     * Cruz fácil: as 4 arestas da cruz ficam como depois de 2 a 4 movimentos aleatórios;
     * as restantes peças ficam aleatórias.
     */
    private static CubieCube easyCross(Random rnd) {
        CubieCube moved = new CubieCube();
        int moves = 2 + rnd.nextInt(3);
        int lastFace = -1;
        for (int i = 0; i < moves; i++) {
            int face;
            do {
                face = rnd.nextInt(6);
            } while (face == lastFace);
            lastFace = face;
            moved.move(face * 3 + rnd.nextInt(3));
        }
        CubieCube c = CubieCube.random(rnd);
        // Posições ocupadas pelas arestas da cruz (peças 4–7) no cubo movido.
        boolean[] cross = new boolean[12];
        for (int pos = 0; pos < 12; pos++) {
            if (moved.ep[pos] >= 4 && moved.ep[pos] <= 7) {
                cross[pos] = true;
            }
        }
        // As outras 8 arestas, por uma ordem aleatória, nas posições restantes.
        byte[] others = {0, 1, 2, 3, 8, 9, 10, 11};
        for (int i = others.length - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            byte t = others[i];
            others[i] = others[j];
            others[j] = t;
        }
        int k = 0;
        int flipSum = 0;
        int lastFree = -1;
        for (int pos = 0; pos < 12; pos++) {
            if (cross[pos]) {
                c.ep[pos] = moved.ep[pos];
                c.eo[pos] = moved.eo[pos];
            } else {
                c.ep[pos] = others[k++];
                c.eo[pos] = (byte) rnd.nextInt(2);
                lastFree = pos;
            }
            flipSum += c.eo[pos];
        }
        if (flipSum % 2 != 0) {
            c.eo[lastFree] ^= 1;
        }
        if (CubieCube.parity(c.cp) != CubieCube.parity(c.ep)) {
            swap(c.cp, 0, 1); // as esquinas são livres: trocar duas mantém a cruz
        }
        return c;
    }

    private static void shuffle(byte[] a, int[] positions, Random rnd) {
        for (int i = positions.length - 1; i > 0; i--) {
            swap(a, positions[i], positions[rnd.nextInt(i + 1)]);
        }
    }

    private static void swap(byte[] a, int i, int j) {
        byte t = a[i];
        a[i] = a[j];
        a[j] = t;
    }

    /** Movimentos aleatórios num subgrupo, sem repetir a mesma face seguida. */
    static String randomMoves(Random rnd, String faces, int length) {
        String[] mods = {"", "2", "'"};
        StringBuilder sb = new StringBuilder();
        int last = -1;
        for (int i = 0; i < length; i++) {
            int f;
            do {
                f = rnd.nextInt(faces.length());
            } while (f == last);
            last = f;
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(faces.charAt(f)).append(mods[rnd.nextInt(3)]);
        }
        return sb.toString();
    }
}
