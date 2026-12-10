package pt.cubinglf.scramble;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import pt.cubinglf.puzzle.StickerPuzzle;
import pt.cubinglf.puzzle.StickerPuzzles;
import pt.cubinglf.puzzle.Vec3;

/**
 * Scrambles de 4x4 em estado aleatório (como a WCA), por redução a 3x3 em quatro fases:
 * <ol>
 *   <li>Centros R/L nas faces R e L (todos os movimentos).</li>
 *   <li>Centros F/B nas faces F e B, arestas "boas" nas posições boas e paridade das
 *       arestas par (evita a paridade OLL). Movimentos que mantêm os centros R/L.</li>
 *   <li>Centros resolvidos, arestas emparelhadas e paridade PLL corrigida, com
 *       &lt;U, D, R, L, F2, B2, Uw2, Rw2, Fw2&gt; (preservam a classe boa/má de cada aresta).</li>
 *   <li>Resolver como 3x3 com o algoritmo de Kociemba.</li>
 * </ol>
 * Notação WCA: faces exteriores e Uw, Rw, Fw (a esquina DBL nunca se move).
 *
 * <p>As peças são identificadas a partir do motor geométrico ({@link StickerPuzzles#cube(int)}).
 * As "posições" de arestas (wings) são as 24 de uma das duas órbitas de autocolantes de aresta.
 */
final class FourSolver {

    static final String[] MOVES = new String[27];

    static {
        int k = 0;
        for (char f : "URFDLB".toCharArray()) {
            for (String s : new String[]{"", "2", "'"}) {
                MOVES[k++] = f + s;
            }
        }
        for (char f : "URF".toCharArray()) {
            for (String s : new String[]{"", "2", "'"}) {
                MOVES[k++] = f + "w" + s;
            }
        }
    }

    /** Chave de "face" para não repetir a mesma camada seguida: 0–5 exteriores, 6–8 largas. */
    private static int faceKey(int m) {
        return m / 3;
    }

    private static final StickerPuzzle PUZZLE = StickerPuzzles.cube(4);
    private static final int[] FL = PUZZLE.faceletOrder();
    private static final int[][] STICKER_PERM = new int[27][];
    private static final int[] FACE_OF = new int[96];

    private static final int[] CENTER = new int[24];
    private static final int[] WING = new int[24];
    private static final int[] PARTNER = new int[24];
    private static final int[] SLOT = new int[24];
    private static final int[][] CPERM = new int[27][24];
    private static final int[][] WPERM = new int[27][24];
    private static final int[] HOME_OF = new int[36];
    private static final boolean[] GOOD = new boolean[24];
    private static final int GOOD_MASK;

    /** Movimentos da fase 2 e da fase 3 (índices em MOVES). */
    private static final int[] G1 = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 21, 22, 23, 19, 25};
    private static final int[] G2 = {0, 1, 2, 3, 4, 5, 9, 10, 11, 12, 13, 14, 7, 16, 19, 22, 25};

    static int sticker(int face, int row, int col) {
        return FL[face * 16 + row * 4 + col];
    }

    static {
        for (int m = 0; m < 27; m++) {
            STICKER_PERM[m] = PUZZLE.perm(MOVES[m]);
        }
        for (int i = 0; i < 96; i++) {
            FACE_OF[FL[i]] = i / 16;
        }
        // Centros: posição i pertence à face i / 4.
        for (int f = 0; f < 6; f++) {
            for (int r = 1; r <= 2; r++) {
                for (int c = 1; c <= 2; c++) {
                    CENTER[f * 4 + (r - 1) * 2 + (c - 1)] = sticker(f, r, c);
                }
            }
        }
        // Arestas: uma órbita de 24 autocolantes (as wings não mudam de orientação no lugar).
        List<Integer> wingStickers = new ArrayList<>();
        for (int f = 0; f < 6; f++) {
            for (int r = 0; r < 4; r++) {
                for (int c = 0; c < 4; c++) {
                    boolean rb = r == 0 || r == 3;
                    boolean cb = c == 0 || c == 3;
                    if (rb != cb) {
                        wingStickers.add(sticker(f, r, c));
                    }
                }
            }
        }
        boolean[] inOrbit = new boolean[96];
        List<Integer> queue = new ArrayList<>();
        queue.add(wingStickers.get(0));
        inOrbit[wingStickers.get(0)] = true;
        for (int qi = 0; qi < queue.size(); qi++) {
            int s = queue.get(qi);
            for (int m = 0; m < 27; m++) {
                int t = STICKER_PERM[m][s];
                if (!inOrbit[t]) {
                    inOrbit[t] = true;
                    queue.add(t);
                }
            }
        }
        int w = 0;
        for (int s : wingStickers) {
            if (inOrbit[s]) {
                WING[w++] = s;
            }
        }
        if (w != 24) {
            throw new IllegalStateException("Órbita de arestas inesperada: " + w);
        }
        int[][] slotIds = new int[6][6];
        for (int[] row : slotIds) {
            Arrays.fill(row, -1);
        }
        int nSlots = 0;
        for (int i = 0; i < 24; i++) {
            Vec3 c = PUZZLE.center(WING[i]);
            int best = -1;
            double bestDist = Double.MAX_VALUE;
            for (int s : wingStickers) {
                if (FACE_OF[s] == FACE_OF[WING[i]]) {
                    continue;
                }
                double d = PUZZLE.center(s).sub(c).length();
                if (d < bestDist) {
                    bestDist = d;
                    best = s;
                }
            }
            PARTNER[i] = best;
            int a = Math.min(FACE_OF[WING[i]], FACE_OF[best]);
            int b = Math.max(FACE_OF[WING[i]], FACE_OF[best]);
            if (slotIds[a][b] < 0) {
                slotIds[a][b] = nSlots++;
            }
            SLOT[i] = slotIds[a][b];
        }
        int[] solved = PUZZLE.solvedState();
        Arrays.fill(HOME_OF, -1);
        for (int i = 0; i < 24; i++) {
            HOME_OF[solved[WING[i]] * 6 + solved[PARTNER[i]]] = i;
        }
        for (int m = 0; m < 27; m++) {
            for (int i = 0; i < 24; i++) {
                CPERM[m][i] = indexOf(CENTER, STICKER_PERM[m][CENTER[i]]);
                WPERM[m][i] = indexOf(WING, STICKER_PERM[m][WING[i]]);
            }
        }
        // Posições "boas": órbita da posição 0 sob os movimentos da fase 3.
        boolean[] seen = new boolean[24];
        List<Integer> q = new ArrayList<>();
        q.add(0);
        seen[0] = true;
        for (int qi = 0; qi < q.size(); qi++) {
            for (int m : G2) {
                int t = WPERM[m][q.get(qi)];
                if (!seen[t]) {
                    seen[t] = true;
                    q.add(t);
                }
            }
        }
        int mask = 0;
        int[] goodPerSlot = new int[12];
        for (int i = 0; i < 24; i++) {
            GOOD[i] = seen[i];
            if (seen[i]) {
                mask |= 1 << i;
                goodPerSlot[SLOT[i]]++;
            }
        }
        for (int g : goodPerSlot) {
            if (g != 1) {
                throw new IllegalStateException("As posições boas não são uma por aresta");
            }
        }
        GOOD_MASK = mask;
    }

    private static int indexOf(int[] a, int v) {
        for (int i = 0; i < a.length; i++) {
            if (a[i] == v) {
                return i;
            }
        }
        throw new IllegalStateException("Posição não encontrada");
    }

    // ------------------------------------------------------------ máscaras de 24 bits

    private static final int[][] BINOM = new int[25][25];

    static {
        for (int n = 0; n <= 24; n++) {
            BINOM[n][0] = 1;
            for (int k = 1; k <= n; k++) {
                BINOM[n][k] = BINOM[n - 1][k - 1] + (k <= n - 1 ? BINOM[n - 1][k] : 0);
            }
        }
    }

    /** Ordem colex de uma máscara (combinação). */
    private static int rank(int mask) {
        int r = 0;
        int i = 0;
        while (mask != 0) {
            int p = Integer.numberOfTrailingZeros(mask);
            i++;
            r += BINOM[p][i];
            mask &= mask - 1;
        }
        return r;
    }

    /** Rank rápido para máscaras de 24 bits: parte baixa e parte alta tabeladas. */
    private static final int[] RANK_LOW = new int[4096];
    private static final int[][] RANK_HIGH = new int[13][4096];

    static {
        for (int v = 0; v < 4096; v++) {
            RANK_LOW[v] = rank(v);
            for (int cl = 0; cl <= 12; cl++) {
                int r = 0;
                int i = cl;
                int m = v;
                while (m != 0) {
                    int p = Integer.numberOfTrailingZeros(m) + 12;
                    i++;
                    r += p >= i ? BINOM[p][i] : 0;
                    m &= m - 1;
                }
                RANK_HIGH[cl][v] = r;
            }
        }
    }

    private static int rank24(int mask) {
        int low = mask & 0xFFF;
        return RANK_LOW[low] + RANK_HIGH[Integer.bitCount(low)][mask >>> 12];
    }

    /** Tabelas para permutar máscaras de 24 bits por um movimento (3 bytes). */
    private static int[][][] maskTables(int[][] perm) {
        int[][][] t = new int[27][3][256];
        for (int m = 0; m < 27; m++) {
            for (int b = 0; b < 3; b++) {
                for (int v = 0; v < 256; v++) {
                    int out = 0;
                    for (int k = 0; k < 8; k++) {
                        if ((v & (1 << k)) != 0) {
                            out |= 1 << perm[m][8 * b + k];
                        }
                    }
                    t[m][b][v] = out;
                }
            }
        }
        return t;
    }

    private static final int[][][] CMASK = maskTables(CPERM);
    private static final int[][][] WMASK = maskTables(WPERM);

    private static int moveMask(int[][][] t, int m, int mask) {
        return t[m][0][mask & 0xFF] | t[m][1][(mask >>> 8) & 0xFF] | t[m][2][mask >>> 16];
    }

    private static int parityOf(int[] perm) {
        int p = 0;
        boolean[] seen = new boolean[perm.length];
        for (int i = 0; i < perm.length; i++) {
            if (!seen[i]) {
                int len = 0;
                for (int j = i; !seen[j]; j = perm[j]) {
                    seen[j] = true;
                    len++;
                }
                p ^= (len - 1) & 1;
            }
        }
        return p;
    }

    // ------------------------------------------------------------ fase 1

    private static final int RL_TARGET = 0xF << 4 | 0xF << 16; // centros das faces R (4–7) e L (16–19)
    private static final byte[] P1 = new byte[BINOM[24][8]];

    static {
        Arrays.fill(P1, (byte) -1);
        int[] queue = new int[P1.length];
        int head = 0;
        int tail = 0;
        P1[rank24(RL_TARGET)] = 0;
        queue[tail++] = RL_TARGET;
        while (head < tail) {
            int mask = queue[head++];
            int d = P1[rank24(mask)];
            for (int m = 0; m < 27; m++) {
                int n = moveMask(CMASK, m, mask);
                int r = rank24(n);
                if (P1[r] == -1) {
                    P1[r] = (byte) (d + 1);
                    queue[tail++] = n;
                }
            }
        }
    }

    // ------------------------------------------------------------ fase 2

    // ------------------------------------------------------------ fase 2

    /** As 16 posições de centro de U, F, D, B (as de R/L ficam fixas na fase 2). */
    private static final int[] UDFB = {0, 1, 2, 3, 8, 9, 10, 11, 12, 13, 14, 15, 20, 21, 22, 23};
    private static final int[] POS16 = new int[24];
    private static final int F_FACE16 = 0xF0;   // posições 4–7 (face F)
    private static final int B_FACE16 = 0xF000; // posições 12–15 (face B)
    private static final int[] RANK16 = new int[1 << 16];
    private static final int[] RANK8_P2 = new int[256];
    /** Por movimento de G1: imagem de cada byte de uma máscara das 16 posições. */
    private static final int[][][] M16 = new int[G1.length][2][256];
    private static final int[] WP_DELTA = new int[27];
    /** Centros da fase 2: onde estão as 4 cores F e as 4 cores B (entre as 16 posições), × paridade das arestas. */
    private static final byte[] P2_CENTER = new byte[12870 * 70 * 2];
    private static final byte[] P2_EDGE = new byte[BINOM[24][12]];

    static {
        Arrays.fill(POS16, -1);
        for (int k = 0; k < 16; k++) {
            POS16[UDFB[k]] = k;
        }
        Arrays.fill(RANK16, -1);
        int n = 0;
        for (int mask = 0; mask < (1 << 16); mask++) {
            if (Integer.bitCount(mask) == 8) {
                RANK16[mask] = n++;
            }
        }
        Arrays.fill(RANK8_P2, -1);
        n = 0;
        for (int mask = 0; mask < 256; mask++) {
            if (Integer.bitCount(mask) == 4) {
                RANK8_P2[mask] = n++;
            }
        }
        for (int gi = 0; gi < G1.length; gi++) {
            for (int b = 0; b < 2; b++) {
                for (int v = 0; v < 256; v++) {
                    int out = 0;
                    for (int k = 0; k < 8; k++) {
                        if ((v & (1 << k)) != 0) {
                            int to = POS16[CPERM[G1[gi]][UDFB[8 * b + k]]];
                            if (to < 0) {
                                throw new IllegalStateException("Movimento da fase 2 mexe nos centros R/L");
                            }
                            out |= 1 << to;
                        }
                    }
                    M16[gi][b][v] = out;
                }
            }
        }
        for (int m = 0; m < 27; m++) {
            WP_DELTA[m] = parityOf(WPERM[m]);
        }
        // Arranjos F/B que a fase 3 consegue resolver: os alcançáveis a partir do resolvido com G2.
        List<Integer> reach = new ArrayList<>();
        reach.add(F_FACE16);
        for (int qi = 0; qi < reach.size(); qi++) {
            for (int m : G2) {
                int nf = perm16(m, reach.get(qi));
                if (!reach.contains(nf)) {
                    reach.add(nf);
                }
            }
        }
        int size = P2_CENTER.length;
        Arrays.fill(P2_CENTER, (byte) -1);
        int[] qMask = new int[size];
        byte[] qWp = new byte[size];
        int head = 0;
        int tail = 0;
        for (int f : reach) {
            int b = (F_FACE16 | B_FACE16) & ~f;
            int idx = p2c(f, b, 0);
            if (P2_CENTER[idx] == -1) {
                P2_CENTER[idx] = 0;
                qMask[tail] = f << 16 | b;
                qWp[tail++] = 0;
            }
        }
        while (head < tail) {
            int f = qMask[head] >>> 16;
            int b = qMask[head] & 0xFFFF;
            int wp = qWp[head++];
            byte d = P2_CENTER[p2c(f, b, wp)];
            for (int gi = 0; gi < G1.length; gi++) {
                int nf = move16(gi, f);
                int nb = move16(gi, b);
                int nwp = wp ^ WP_DELTA[G1[gi]];
                int j = p2c(nf, nb, nwp);
                if (P2_CENTER[j] == -1) {
                    P2_CENTER[j] = (byte) (d + 1);
                    qMask[tail] = nf << 16 | nb;
                    qWp[tail++] = (byte) nwp;
                }
            }
        }
        Arrays.fill(P2_EDGE, (byte) -1);
        int[] queue = new int[P2_EDGE.length];
        head = 0;
        tail = 0;
        P2_EDGE[rank24(GOOD_MASK)] = 0;
        queue[tail++] = GOOD_MASK;
        while (head < tail) {
            int mask = queue[head++];
            int d = P2_EDGE[rank24(mask)];
            for (int m : G1) {
                int nm = moveMask(WMASK, m, mask);
                int r = rank24(nm);
                if (P2_EDGE[r] == -1) {
                    P2_EDGE[r] = (byte) (d + 1);
                    queue[tail++] = nm;
                }
            }
        }
    }

    private static int perm16(int m, int mask) {
        int out = 0;
        for (int k = 0; k < 16; k++) {
            if ((mask & (1 << k)) != 0) {
                out |= 1 << POS16[CPERM[m][UDFB[k]]];
            }
        }
        return out;
    }

    private static int move16(int gi, int mask) {
        return M16[gi][0][mask & 0xFF] | M16[gi][1][mask >>> 8];
    }

    /** Bits de {@code sub} reindexados pelas posições de {@code set} (como PEXT). */
    private static int compress(int sub, int set) {
        int out = 0;
        int k = 0;
        for (int s = set; s != 0; s &= s - 1) {
            int bit = Integer.lowestOneBit(s);
            if ((sub & bit) != 0) {
                out |= 1 << k;
            }
            k++;
        }
        return out;
    }

    private static int p2c(int f, int b, int wp) {
        return ((RANK16[f | b] * 70 + RANK8_P2[compress(f, f | b)]) * 2) + wp;
    }

    private interface Step {
        int next(int index, int moveIndex);
    }

    /** BFS genérica sobre índices 0..table.length-1 (movimentos fechados para o inverso). */
    private static void bfs(byte[] table, int[] targets, Step step, int nMoves) {
        Arrays.fill(table, (byte) -1);
        int[] queue = new int[table.length];
        int head = 0;
        int tail = 0;
        for (int t : targets) {
            if (table[t] == -1) {
                table[t] = 0;
                queue[tail++] = t;
            }
        }
        while (head < tail) {
            int idx = queue[head++];
            byte d = table[idx];
            for (int gi = 0; gi < nMoves; gi++) {
                int j = step.next(idx, gi);
                if (table[j] == -1) {
                    table[j] = (byte) (d + 1);
                    queue[tail++] = j;
                }
            }
        }
    }

    // ------------------------------------------------------------ fase 3

    // Centros por eixo: 8 posições (as 4 da primeira face + as 4 da oposta).
    private static final int[][] AXIS = {
            {0, 1, 2, 3, 12, 13, 14, 15},   // U/D
            {8, 9, 10, 11, 20, 21, 22, 23}, // F/B
            {4, 5, 6, 7, 16, 17, 18, 19}};  // R/L
    private static final int[] RANK8 = new int[256];
    private static final int[][] AXIS_MOVE = new int[3][70 * G2.length];
    private static final int[] PLL_DELTA = new int[G2.length];
    private static final byte[] P3_CENTER = new byte[70 * 70 * 70 * 2];

    // Arestas: posições boas e más numeradas 0..11.
    private static final int[] GOOD_IDX = new int[24];
    private static final int[] BAD_IDX = new int[24];
    private static final int[] GOOD_POS = new int[12];
    private static final int[] BAD_POS = new int[12];
    private static final int[][] GOOD_PERM = new int[G2.length][12];
    private static final int[][] BAD_PERM = new int[G2.length][12];
    private static final int[] TRIPLE_RANK = new int[12 * 12 * 12];
    private static final int[] TRIPLE_UNRANK = new int[1320];
    private static final int[] GOOD_TRIPLE_MOVE = new int[1320 * G2.length];
    private static final int[] BAD_TRIPLE_MOVE = new int[1320 * G2.length];
    private static final byte[] P3_EDGE = new byte[1320 * 1320];
    /** Para cada aresta (slot) d: índice da sua wing boa e da sua wing má. */
    private static final int[] HOME_GOOD = new int[12];
    private static final int[] HOME_BAD = new int[12];

    static {
        Arrays.fill(RANK8, -1);
        int n = 0;
        int[] unrank8 = new int[70];
        for (int mask = 0; mask < 256; mask++) {
            if (Integer.bitCount(mask) == 4) {
                RANK8[mask] = n;
                unrank8[n++] = mask;
            }
        }
        for (int a = 0; a < 3; a++) {
            int[] pos = new int[24];
            Arrays.fill(pos, -1);
            for (int k = 0; k < 8; k++) {
                pos[AXIS[a][k]] = k;
            }
            for (int r = 0; r < 70; r++) {
                for (int gi = 0; gi < G2.length; gi++) {
                    int out = 0;
                    for (int k = 0; k < 8; k++) {
                        if ((unrank8[r] & (1 << k)) != 0) {
                            int to = pos[CPERM[G2[gi]][AXIS[a][k]]];
                            if (to < 0) {
                                throw new IllegalStateException("Movimento da fase 3 mistura eixos");
                            }
                            out |= 1 << to;
                        }
                    }
                    AXIS_MOVE[a][r * G2.length + gi] = RANK8[out];
                }
            }
        }
        int g = 0;
        int b = 0;
        for (int i = 0; i < 24; i++) {
            if (GOOD[i]) {
                GOOD_IDX[i] = g;
                GOOD_POS[g++] = i;
                BAD_IDX[i] = -1;
            } else {
                BAD_IDX[i] = b;
                BAD_POS[b++] = i;
                GOOD_IDX[i] = -1;
            }
        }
        for (int i = 0; i < 24; i++) {
            if (GOOD[i]) {
                HOME_GOOD[SLOT[i]] = GOOD_IDX[i];
            } else {
                HOME_BAD[SLOT[i]] = BAD_IDX[i];
            }
        }
        for (int gi = 0; gi < G2.length; gi++) {
            int m = G2[gi];
            for (int k = 0; k < 12; k++) {
                int tg = WPERM[m][GOOD_POS[k]];
                int tb = WPERM[m][BAD_POS[k]];
                if (!GOOD[tg] || GOOD[tb]) {
                    throw new IllegalStateException("Movimento da fase 3 troca arestas boas e más");
                }
                GOOD_PERM[gi][k] = GOOD_IDX[tg];
                BAD_PERM[gi][k] = BAD_IDX[tb];
            }
            // Paridade PLL: paridade das wings boas ⊕ paridade das esquinas.
            int cornerDelta = (m < 18 && m % 3 != 1) ? 1 : 0; // quartos de volta exteriores
            PLL_DELTA[gi] = parityOf(GOOD_PERM[gi]) ^ cornerDelta;
        }
        int[] axisSolved = new int[3];
        int[] solved = PUZZLE.solvedState();
        int[] firstColor = {0, 2, 1}; // U, F, R
        for (int a = 0; a < 3; a++) {
            int mask = 0;
            for (int k = 0; k < 8; k++) {
                if (solved[CENTER[AXIS[a][k]]] == firstColor[a]) {
                    mask |= 1 << k;
                }
            }
            axisSolved[a] = RANK8[mask];
        }
        bfs(P3_CENTER, new int[]{centerIndex(axisSolved[0], axisSolved[1], axisSolved[2], 0)}, (idx, gi) -> {
            int p = idx & 1;
            int rest = idx >> 1;
            int rl = rest % 70;
            int fb = (rest / 70) % 70;
            int ud = rest / 4900;
            return centerIndex(AXIS_MOVE[0][ud * G2.length + gi], AXIS_MOVE[1][fb * G2.length + gi],
                    AXIS_MOVE[2][rl * G2.length + gi], p ^ PLL_DELTA[gi]);
        }, G2.length);

        // Triplos ordenados de posições (12·11·10 = 1320).
        Arrays.fill(TRIPLE_RANK, -1);
        n = 0;
        for (int x = 0; x < 12; x++) {
            for (int y = 0; y < 12; y++) {
                for (int z = 0; z < 12; z++) {
                    if (x != y && y != z && x != z) {
                        TRIPLE_RANK[x * 144 + y * 12 + z] = n;
                        TRIPLE_UNRANK[n++] = x * 144 + y * 12 + z;
                    }
                }
            }
        }
        for (int t = 0; t < 1320; t++) {
            int v = TRIPLE_UNRANK[t];
            int x = v / 144;
            int y = (v / 12) % 12;
            int z = v % 12;
            for (int gi = 0; gi < G2.length; gi++) {
                GOOD_TRIPLE_MOVE[t * G2.length + gi] =
                        TRIPLE_RANK[GOOD_PERM[gi][x] * 144 + GOOD_PERM[gi][y] * 12 + GOOD_PERM[gi][z]];
                BAD_TRIPLE_MOVE[t * G2.length + gi] =
                        TRIPLE_RANK[BAD_PERM[gi][x] * 144 + BAD_PERM[gi][y] * 12 + BAD_PERM[gi][z]];
            }
        }
        // Alvo: cada uma das 3 wings boas seguidas tem a sua parceira má no mesmo slot.
        List<Integer> targets = new ArrayList<>();
        for (int tg = 0; tg < 1320; tg++) {
            int v = TRIPLE_UNRANK[tg];
            int[] gs = {v / 144, (v / 12) % 12, v % 12};
            int[] bs = new int[3];
            for (int k = 0; k < 3; k++) {
                int slot = SLOT[GOOD_POS[gs[k]]];
                bs[k] = HOME_BAD[slot];
            }
            targets.add(tg * 1320 + TRIPLE_RANK[bs[0] * 144 + bs[1] * 12 + bs[2]]);
        }
        bfs(P3_EDGE, targets.stream().mapToInt(Integer::intValue).toArray(), (idx, gi) ->
                GOOD_TRIPLE_MOVE[(idx / 1320) * G2.length + gi] * 1320
                        + BAD_TRIPLE_MOVE[(idx % 1320) * G2.length + gi], G2.length);
    }

    private static int centerIndex(int ud, int fb, int rl, int p) {
        return ((ud * 70 + fb) * 70 + rl) * 2 + p;
    }

    /** Força a construção das tabelas. */
    static void warmUp() {
        // feito nos blocos estáticos
    }

    // ------------------------------------------------------------ pesquisa

    /** Três partições das 12 arestas em grupos de 3; a heurística é o máximo de todos os grupos. */
    private static final int[][] GROUPS = {
            {0, 1, 2}, {3, 4, 5}, {6, 7, 8}, {9, 10, 11},
            {0, 4, 8}, {1, 5, 9}, {2, 6, 10}, {3, 7, 11},
            {0, 5, 10}, {1, 6, 11}, {2, 7, 9}, {3, 4, 8}};

    /**
     * Peso da heurística na fase 3 (×10). Com 10 a solução é ótima mas pode demorar muito;
     * acima de 10 a pesquisa é muito mais rápida e a solução fica um pouco mais longa.
     */
    static int weight10 = 10;


    private static int[] apply(int[] state, int m) {
        int[] p = STICKER_PERM[m];
        int[] next = new int[state.length];
        for (int i = 0; i < state.length; i++) {
            next[p[i]] = state[i];
        }
        return next;
    }

    private static int rlMask(int[] st) {
        int mask = 0;
        for (int i = 0; i < 24; i++) {
            int c = st[CENTER[i]];
            if (c == 1 || c == 4) {
                mask |= 1 << i;
            }
        }
        return mask;
    }

    private static int[] wings(int[] st) {
        int[] w = new int[24];
        for (int i = 0; i < 24; i++) {
            w[i] = HOME_OF[st[WING[i]] * 6 + st[PARTNER[i]]];
            if (w[i] < 0) {
                throw new IllegalStateException("Aresta inválida");
            }
        }
        return w;
    }

    // Estado da pesquisa partilhado entre as fases 2 e 3.
    private final int[] path2 = new int[64];
    private final int[] path3 = new int[64];
    private int len2;
    private int len3;
    private int[] afterPhase1;
    private int lastPhase1;
    private long nodes;
    private long budget;
    private boolean aborted;

    /** Solução completa (nomes dos movimentos) para o estado dado. */
    List<String> solve(int[] start, Random rnd) {
        budget = initialBudget;
        for (int attempt = 0; ; attempt++) {
            List<String> out = new ArrayList<>();
            int[] st = start;

            // Fase 1: descida aleatória pela tabela exata.
            int mask = rlMask(st);
            int d = P1[rank24(mask)];
            int last = -1;
            while (d > 0) {
                List<Integer> options = new ArrayList<>();
                for (int m = 0; m < 27; m++) {
                    if (last >= 0 && faceKey(m) == faceKey(last)) {
                        continue;
                    }
                    if (P1[rank24(moveMask(CMASK, m, mask))] == d - 1) {
                        options.add(m);
                    }
                }
                int m = options.get(rnd.nextInt(options.size()));
                mask = moveMask(CMASK, m, mask);
                st = apply(st, m);
                out.add(MOVES[m]);
                last = m;
                d--;
            }
            afterPhase1 = st;
            lastPhase1 = last;

            // Fase 2: primeira solução, com os movimentos experimentados por uma ordem aleatória.
            int fMask = 0;
            int bMask = 0;
            for (int k = 0; k < 16; k++) {
                int c = st[CENTER[UDFB[k]]];
                if (c == 2) {
                    fMask |= 1 << k;
                } else if (c == 5) {
                    bMask |= 1 << k;
                }
            }
            int[] w = wings(st);
            int goodMask = 0;
            for (int i = 0; i < 24; i++) {
                if (GOOD[w[i]]) {
                    goodMask |= 1 << i;
                }
            }
            int wp = parityOf(inversePositions(w));
            int hc2 = P2_CENTER[p2c(fMask, bMask, wp)];
            int he2 = P2_EDGE[rank24(goodMask)];
            if (hc2 < 0 || he2 < 0) {
                throw new IllegalStateException("Estado inalcançável na fase 2");
            }
            for (int i = 0; i < order2.length; i++) {
                order2[i] = i;
            }
            shuffle(order2, rnd);
            boolean ok = false;
            int h2 = Math.max(hc2, he2);
            for (int depth = h2; depth <= 20 && !ok; depth++) {
                ok = phase2(fMask, bMask, wp, goodMask, depth, 0, last);
            }
            // Fase 3 com limite de nós; se falhar, recomeça com outras escolhas (e mais nós de vez em quando).
            if (!ok || !tryPhase3()) {
                if (attempt % 3 == 2) {
                    budget *= 2;
                }
                continue;
            }
            for (int i = 0; i < len2; i++) {
                st = apply(st, path2[i]);
                out.add(MOVES[path2[i]]);
            }
            for (int i = 0; i < len3; i++) {
                st = apply(st, path3[i]);
                out.add(MOVES[path3[i]]);
            }

            // Fase 4: 3x3.
            CubieCube cube = CubieCube.fromFacelets(facelets3(st, false));
            if (cube == null || !cube.isValid()) {
                throw new IllegalStateException("Redução inválida");
            }
            List<Integer> sol3 = new TwoPhaseSolver().solve(cube, 22);
            if (sol3 == null) {
                sol3 = new TwoPhaseSolver().solve(cube, 30);
            }
            for (int m : sol3) {
                out.add(CubieCube.name(m));
            }
            return out;
        }
    }

    private final int[] order2 = new int[G1.length];

    /** Limite inicial de nós da fase 3 (duplica a cada 3 tentativas falhadas). */
    static long initialBudget = 50_000;

    /** inv[peça] = posição; a paridade é a mesma da permutação direta. */
    private static int[] inversePositions(int[] w) {
        int[] inv = new int[24];
        for (int i = 0; i < 24; i++) {
            inv[w[i]] = i;
        }
        return inv;
    }

    private boolean phase2(int f, int b, int wp, int gm, int togo, int depth, int last) {
        if (togo == 0) {
            if (P2_CENTER[p2c(f, b, wp)] == 0 && gm == GOOD_MASK) {
                len2 = depth;
                return true;
            }
            return false;
        }
        for (int oi = 0; oi < G1.length; oi++) {
            int gi = order2[oi];
            int m = G1[gi];
            if (last >= 0 && faceKey(m) == faceKey(last)) {
                continue;
            }
            int nf = move16(gi, f);
            int nb = move16(gi, b);
            int nwp = wp ^ WP_DELTA[m];
            int ngm = moveMask(WMASK, m, gm);
            int hc = P2_CENTER[p2c(nf, nb, nwp)];
            int he = P2_EDGE[rank24(ngm)];
            if (hc < 0 || he < 0 || Math.max(hc, he) >= togo) {
                continue;
            }
            path2[depth] = m;
            if (phase2(nf, nb, nwp, ngm, togo - 1, depth + 1, m)) {
                return true;
            }
        }
        return false;
    }

    /** Tenta a fase 3 a partir do fim da solução atual da fase 2, com limite de nós. */
    private boolean tryPhase3() {
        int[] st = afterPhase1;
        for (int i = 0; i < len2; i++) {
            st = apply(st, path2[i]);
        }
        int last = len2 > 0 ? path2[len2 - 1] : lastPhase1;
        int[] w = wings(st);
        int[] ax = new int[3];
        int[] firstColor = {0, 2, 1};
        for (int a = 0; a < 3; a++) {
            int m8 = 0;
            for (int k = 0; k < 8; k++) {
                if (st[CENTER[AXIS[a][k]]] == firstColor[a]) {
                    m8 |= 1 << k;
                }
            }
            ax[a] = RANK8[m8];
        }
        int[] goodPerm = new int[12];
        int[] posGood = new int[12]; // posição (índice bom) da wing boa de cada aresta
        int[] posBad = new int[12];
        for (int i = 0; i < 24; i++) {
            int piece = w[i];
            if (GOOD[i]) {
                goodPerm[GOOD_IDX[i]] = GOOD_IDX[piece];
                posGood[SLOT[piece]] = GOOD_IDX[i];
            } else {
                posBad[SLOT[piece]] = BAD_IDX[i];
            }
        }
        CubieCube corners = CubieCube.fromFacelets(facelets3(st, true));
        int p = parityOf(goodPerm) ^ CubieCube.parity(corners.cp);
        int[] gt = new int[GROUPS.length];
        int[] bt = new int[GROUPS.length];
        for (int k = 0; k < GROUPS.length; k++) {
            gt[k] = TRIPLE_RANK[posGood[GROUPS[k][0]] * 144 + posGood[GROUPS[k][1]] * 12 + posGood[GROUPS[k][2]]];
            bt[k] = TRIPLE_RANK[posBad[GROUPS[k][0]] * 144 + posBad[GROUPS[k][1]] * 12 + posBad[GROUPS[k][2]]];
        }
        int ci = centerIndex(ax[0], ax[1], ax[2], p);
        int h3 = heuristic3(ci, gt, bt);
        if (h3 < 0) {
            return false;
        }
        // Estados fáceis: pesquisa exata curta.
        if (exact3(ci, gt, bt, last, 0, 30_000)) {
            return true;
        }
        return beam3(ci, gt, bt, last);
    }

    /** IDA* da fase 3 a partir de um estado, escrevendo em path3 a partir de {@code offset}. */
    private boolean exact3(int ci, int[] gt, int[] bt, int last, int offset, long nodeLimit) {
        int h = heuristic3(ci, gt, bt);
        if (h < 0) {
            return false;
        }
        long saved = budget;
        budget = nodeLimit;
        nodes = 0;
        aborted = false;
        try {
            for (int depth = h; depth <= 40; depth++) {
                if (phase3(ci, gt, bt, depth, offset, last)) {
                    return true;
                }
                if (aborted) {
                    return false;
                }
            }
            return false;
        } finally {
            budget = saved;
        }
    }

    /** Nó da pesquisa em feixe da fase 3. */
    private record BeamNode(int ci, int[] gt, int[] bt, int last, BeamNode parent, int move, int score) {
    }

    private static final int BEAM_WIDTH = 3000;

    private static int beamScore(int ci, int[] gt, int[] bt) {
        int s = 3 * P3_CENTER[ci];
        for (int k = 0; k < GROUPS.length; k++) {
            s += P3_EDGE[gt[k] * 1320 + bt[k]];
        }
        return s;
    }

    /**
     * Pesquisa em feixe guiada pela soma das distâncias (centros e todos os grupos de arestas);
     * quando um estado do feixe fica perto do fim, termina com a pesquisa exata.
     */
    private boolean beam3(int ci0, int[] gt0, int[] bt0, int last0) {
        List<BeamNode> beam = new ArrayList<>();
        beam.add(new BeamNode(ci0, gt0, bt0, last0, null, -1, beamScore(ci0, gt0, bt0)));
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int depth = 0; depth < 40; depth++) {
            // Tentar acabar a partir dos melhores estados que já estão perto.
            int tries = 0;
            for (BeamNode n : beam) {
                if (tries >= 6) {
                    break;
                }
                if (heuristic3(n.ci, n.gt, n.bt) <= 7) {
                    tries++;
                    if (exact3(n.ci, n.gt, n.bt, n.last, depth, 100_000)) {
                        int k = depth;
                        for (BeamNode x = n; x.parent != null; x = x.parent) {
                            path3[--k] = x.move;
                        }
                        return true;
                    }
                }
            }
            List<BeamNode> next = new ArrayList<>();
            for (BeamNode n : beam) {
                int p = n.ci & 1;
                int rest = n.ci >> 1;
                int rl = rest % 70;
                int fbc = (rest / 70) % 70;
                int ud = rest / 4900;
                for (int gi = 0; gi < G2.length; gi++) {
                    int m = G2[gi];
                    if (n.last >= 0 && faceKey(m) == faceKey(n.last)) {
                        continue;
                    }
                    int nci = centerIndex(AXIS_MOVE[0][ud * G2.length + gi], AXIS_MOVE[1][fbc * G2.length + gi],
                            AXIS_MOVE[2][rl * G2.length + gi], p ^ PLL_DELTA[gi]);
                    if (P3_CENTER[nci] < 0) {
                        continue;
                    }
                    int[] ngt = new int[GROUPS.length];
                    int[] nbt = new int[GROUPS.length];
                    for (int k = 0; k < GROUPS.length; k++) {
                        ngt[k] = GOOD_TRIPLE_MOVE[n.gt[k] * G2.length + gi];
                        nbt[k] = BAD_TRIPLE_MOVE[n.bt[k] * G2.length + gi];
                    }
                    // Os 4 primeiros grupos cobrem as 12 arestas: chega para identificar o estado.
                    String key = nci + ":" + ngt[0] + "," + ngt[1] + "," + ngt[2] + "," + ngt[3]
                            + ":" + nbt[0] + "," + nbt[1] + "," + nbt[2] + "," + nbt[3];
                    if (!seen.add(key)) {
                        continue;
                    }
                    next.add(new BeamNode(nci, ngt, nbt, m, n, m, beamScore(nci, ngt, nbt)));
                }
            }
            next.sort(java.util.Comparator.comparingInt(BeamNode::score));
            beam = next.size() > BEAM_WIDTH ? new ArrayList<>(next.subList(0, BEAM_WIDTH)) : next;
            if (beam.isEmpty()) {
                return false;
            }
        }
        return false;
    }

    /** Heurística da fase 3, ou -1 se o estado for inalcançável. */
    private static int heuristic3(int ci, int[] gt, int[] bt) {
        int h = P3_CENTER[ci];
        if (h < 0) {
            return -1;
        }
        for (int k = 0; k < GROUPS.length; k++) {
            int e = P3_EDGE[gt[k] * 1320 + bt[k]];
            if (e < 0) {
                return -1;
            }
            h = Math.max(h, e);
        }
        return h;
    }

    private boolean phase3(int ci, int[] gt, int[] bt, int togo, int depth, int last) {
        if (togo == 0) {
            if (heuristic3(ci, gt, bt) == 0) {
                len3 = depth;
                return true;
            }
            return false;
        }
        if (++nodes > budget) {
            aborted = true;
            return false;
        }
        int p = ci & 1;
        int rest = ci >> 1;
        int rl = rest % 70;
        int fbc = (rest / 70) % 70;
        int ud = rest / 4900;
        int[] ngt = new int[GROUPS.length];
        int[] nbt = new int[GROUPS.length];
        for (int gi = 0; gi < G2.length && !aborted; gi++) {
            int m = G2[gi];
            if (last >= 0 && faceKey(m) == faceKey(last)) {
                continue;
            }
            int nci = centerIndex(AXIS_MOVE[0][ud * G2.length + gi], AXIS_MOVE[1][fbc * G2.length + gi],
                    AXIS_MOVE[2][rl * G2.length + gi], p ^ PLL_DELTA[gi]);
            int hc = P3_CENTER[nci];
            if (hc < 0 || hc * weight10 >= togo * 10) {
                continue;
            }
            boolean ok = true;
            for (int k = 0; k < GROUPS.length && ok; k++) {
                ngt[k] = GOOD_TRIPLE_MOVE[gt[k] * G2.length + gi];
                nbt[k] = BAD_TRIPLE_MOVE[bt[k] * G2.length + gi];
                int e = P3_EDGE[ngt[k] * 1320 + nbt[k]];
                ok = e >= 0 && e * weight10 < togo * 10;
            }
            if (!ok) {
                continue;
            }
            path3[depth] = m;
            if (phase3(nci, ngt.clone(), nbt.clone(), togo - 1, depth + 1, m)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Autocolantes de um 3x3 equivalente: esquinas do 4x4 e, para cada aresta, a wing da coluna/linha 1.
     * Com {@code cornersOnly}, as arestas são preenchidas com um padrão válido qualquer (só interessam as esquinas).
     */
    private static String facelets3(int[] st, boolean cornersOnly) {
        int[] map = {0, 1, 3};
        String solved = new CubieCube().toFacelets();
        char[] f = new char[54];
        for (int face = 0; face < 6; face++) {
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    int idx = face * 9 + r * 3 + c;
                    boolean corner = r != 1 && c != 1;
                    boolean center = r == 1 && c == 1;
                    if (center) {
                        f[idx] = "URFDLB".charAt(face);
                    } else if (corner || !cornersOnly) {
                        f[idx] = "URFDLB".charAt(st[sticker(face, map[r], map[c])]);
                    } else {
                        f[idx] = solved.charAt(idx);
                    }
                }
            }
        }
        return new String(f);
    }

    // ------------------------------------------------------------ estado aleatório e scramble

    /** Estado aleatório uniforme (com a esquina DBL fixa, como na notação WCA). */
    static int[] randomState(Random rnd) {
        int[] solved = PUZZLE.solvedState();
        int[] st = solved.clone();
        // Centros: as 24 cores baralhadas.
        int[] colors = new int[24];
        for (int i = 0; i < 24; i++) {
            colors[i] = solved[CENTER[i]];
        }
        shuffle(colors, rnd);
        for (int i = 0; i < 24; i++) {
            st[CENTER[i]] = colors[i];
        }
        // Arestas: permutação aleatória das 24 wings.
        int[] wingPerm = new int[24];
        for (int i = 0; i < 24; i++) {
            wingPerm[i] = i;
        }
        shuffle(wingPerm, rnd);
        for (int i = 0; i < 24; i++) {
            int piece = wingPerm[i];
            st[WING[i]] = solved[WING[piece]];
            st[PARTNER[i]] = solved[PARTNER[piece]];
        }
        // Esquinas: 3x3 aleatório com DBL (índice 6) fixa.
        CubieCube c = new CubieCube();
        int[] others = {0, 1, 2, 3, 4, 5, 7};
        int[] perm = others.clone();
        shuffle(perm, rnd);
        for (int k = 0; k < 7; k++) {
            c.cp[others[k]] = (byte) perm[k];
        }
        int sum = 0;
        for (int k = 0; k < 6; k++) {
            c.co[others[k]] = (byte) rnd.nextInt(3);
            sum += c.co[others[k]];
        }
        c.co[7] = (byte) ((3 - sum % 3) % 3);
        c.co[6] = 0;
        String f3 = c.toFacelets();
        int[] map = {0, 1, 3};
        for (int face = 0; face < 6; face++) {
            for (int r = 0; r < 3; r += 2) {
                for (int col = 0; col < 3; col += 2) {
                    st[sticker(face, map[r], map[col])] = "URFDLB".indexOf(f3.charAt(face * 9 + r * 3 + col));
                }
            }
        }
        return st;
    }

    private static void shuffle(int[] a, Random rnd) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    /** Tempo gasto a procurar soluções mais curtas para o mesmo estado (fica-se com a melhor). */
    static long searchMillis = 1500;

    static String randomStateScramble(Random rnd) {
        int[] st = randomState(rnd);
        long start = System.currentTimeMillis();
        List<String> best = null;
        do {
            List<String> sol = simplify(new FourSolver().solve(st, rnd));
            if (best == null || sol.size() < best.size()) {
                best = sol;
            }
        } while (System.currentTimeMillis() - start < searchMillis);
        List<String> inv = new ArrayList<>();
        for (int i = best.size() - 1; i >= 0; i--) {
            inv.add(MitmSolver.invert(best.get(i)));
        }
        return String.join(" ", inv);
    }

    /** Junta movimentos seguidos da mesma camada (R R -> R2, R R' -> nada). */
    static List<String> simplify(List<String> moves) {
        List<String> out = new ArrayList<>();
        for (String m : moves) {
            if (!out.isEmpty()) {
                String prev = out.get(out.size() - 1);
                if (base(prev).equals(base(m))) {
                    int q = (amount(prev) + amount(m)) % 4;
                    out.remove(out.size() - 1);
                    if (q != 0) {
                        out.add(base(m) + new String[]{"", "", "2", "'"}[q]);
                    }
                    continue;
                }
            }
            out.add(m);
        }
        return out;
    }

    private static String base(String m) {
        return m.replaceAll("['2]$", "");
    }

    private static int amount(String m) {
        return m.endsWith("2") ? 2 : m.endsWith("'") ? 3 : 1;
    }

    static StickerPuzzle puzzle() {
        return PUZZLE;
    }
}
