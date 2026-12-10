package pt.cubinglf.scramble;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Cubo 3x3 ao nível das peças (convenção de Kociemba).
 * Esquinas: URF UFL ULB UBR DFR DLF DBL DRB. Arestas: UR UF UL UB DR DF DL DB FR FL BL BR.
 */
final class CubieCube {

    static final String FACES = "URFDLB";

    final byte[] cp = new byte[8];
    final byte[] co = new byte[8];
    final byte[] ep = new byte[12];
    final byte[] eo = new byte[12];

    CubieCube() {
        for (byte i = 0; i < 8; i++) {
            cp[i] = i;
        }
        for (byte i = 0; i < 12; i++) {
            ep[i] = i;
        }
    }

    private CubieCube(int[] cp, int[] co, int[] ep, int[] eo) {
        for (int i = 0; i < 8; i++) {
            this.cp[i] = (byte) cp[i];
            this.co[i] = (byte) co[i];
        }
        for (int i = 0; i < 12; i++) {
            this.ep[i] = (byte) ep[i];
            this.eo[i] = (byte) eo[i];
        }
    }

    // Movimentos básicos (U R F D L B), na forma "a posição i recebe a peça x".
    private static final CubieCube[] BASIC = {
            new CubieCube(new int[]{3, 0, 1, 2, 4, 5, 6, 7}, new int[8],
                    new int[]{3, 0, 1, 2, 4, 5, 6, 7, 8, 9, 10, 11}, new int[12]),
            new CubieCube(new int[]{4, 1, 2, 0, 7, 5, 6, 3}, new int[]{2, 0, 0, 1, 1, 0, 0, 2},
                    new int[]{8, 1, 2, 3, 11, 5, 6, 7, 4, 9, 10, 0}, new int[12]),
            new CubieCube(new int[]{1, 5, 2, 3, 0, 4, 6, 7}, new int[]{1, 2, 0, 0, 2, 1, 0, 0},
                    new int[]{0, 9, 2, 3, 4, 8, 6, 7, 1, 5, 10, 11}, new int[]{0, 1, 0, 0, 0, 1, 0, 0, 1, 1, 0, 0}),
            new CubieCube(new int[]{0, 1, 2, 3, 5, 6, 7, 4}, new int[8],
                    new int[]{0, 1, 2, 3, 5, 6, 7, 4, 8, 9, 10, 11}, new int[12]),
            new CubieCube(new int[]{0, 2, 6, 3, 4, 1, 5, 7}, new int[]{0, 1, 2, 0, 0, 2, 1, 0},
                    new int[]{0, 1, 10, 3, 4, 5, 9, 7, 8, 2, 6, 11}, new int[12]),
            new CubieCube(new int[]{0, 1, 3, 7, 4, 5, 2, 6}, new int[]{0, 0, 1, 2, 0, 0, 2, 1},
                    new int[]{0, 1, 2, 11, 4, 5, 6, 10, 8, 9, 3, 7}, new int[]{0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 1, 1}),
    };

    /** 18 movimentos: índice = face * 3 + (quartos de volta - 1). */
    static final CubieCube[] MOVES = new CubieCube[18];

    static {
        for (int f = 0; f < 6; f++) {
            CubieCube c = new CubieCube();
            for (int p = 0; p < 3; p++) {
                c.multiply(BASIC[f]);
                MOVES[f * 3 + p] = c.copy();
            }
        }
    }

    CubieCube copy() {
        CubieCube c = new CubieCube();
        System.arraycopy(cp, 0, c.cp, 0, 8);
        System.arraycopy(co, 0, c.co, 0, 8);
        System.arraycopy(ep, 0, c.ep, 0, 12);
        System.arraycopy(eo, 0, c.eo, 0, 12);
        return c;
    }

    /** this := this seguido de b. */
    void multiply(CubieCube b) {
        byte[] ncp = new byte[8];
        byte[] nco = new byte[8];
        for (int i = 0; i < 8; i++) {
            ncp[i] = cp[b.cp[i]];
            nco[i] = (byte) ((co[b.cp[i]] + b.co[i]) % 3);
        }
        byte[] nep = new byte[12];
        byte[] neo = new byte[12];
        for (int i = 0; i < 12; i++) {
            nep[i] = ep[b.ep[i]];
            neo[i] = (byte) ((eo[b.ep[i]] + b.eo[i]) % 2);
        }
        System.arraycopy(ncp, 0, cp, 0, 8);
        System.arraycopy(nco, 0, co, 0, 8);
        System.arraycopy(nep, 0, ep, 0, 12);
        System.arraycopy(neo, 0, eo, 0, 12);
    }

    void move(int m) {
        multiply(MOVES[m]);
    }

    /** Aplica uma sequência em notação (R U2 F' ...). */
    void apply(String alg) {
        for (String t : alg.trim().split("\\s+")) {
            if (!t.isEmpty()) {
                move(parse(t));
            }
        }
    }

    static int parse(String token) {
        int f = FACES.indexOf(token.charAt(0));
        if (f < 0 || token.length() > 2) {
            throw new IllegalArgumentException(token);
        }
        int p = token.length() == 1 ? 0 : token.charAt(1) == '2' ? 1 : token.charAt(1) == '\'' ? 2 : -1;
        if (p < 0) {
            throw new IllegalArgumentException(token);
        }
        return f * 3 + p;
    }

    static String name(int m) {
        return FACES.charAt(m / 3) + new String[]{"", "2", "'"}[m % 3];
    }

    boolean isSolved() {
        for (int i = 0; i < 8; i++) {
            if (cp[i] != i || co[i] != 0) {
                return false;
            }
        }
        for (int i = 0; i < 12; i++) {
            if (ep[i] != i || eo[i] != 0) {
                return false;
            }
        }
        return true;
    }

    /** Estado aleatório uniforme entre os estados resolúveis. */
    static CubieCube random(Random rnd) {
        CubieCube c = new CubieCube();
        shuffle(c.cp, rnd);
        shuffle(c.ep, rnd);
        if (parity(c.cp) != parity(c.ep)) {
            byte t = c.ep[0];
            c.ep[0] = c.ep[1];
            c.ep[1] = t;
        }
        int sum = 0;
        for (int i = 0; i < 7; i++) {
            c.co[i] = (byte) rnd.nextInt(3);
            sum += c.co[i];
        }
        c.co[7] = (byte) ((3 - sum % 3) % 3);
        sum = 0;
        for (int i = 0; i < 11; i++) {
            c.eo[i] = (byte) rnd.nextInt(2);
            sum += c.eo[i];
        }
        c.eo[11] = (byte) (sum % 2);
        return c;
    }

    private static void shuffle(byte[] a, Random rnd) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            byte t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    static int parity(byte[] a) {
        int p = 0;
        for (int i = 0; i < a.length; i++) {
            for (int j = i + 1; j < a.length; j++) {
                if (a[j] < a[i]) {
                    p++;
                }
            }
        }
        return p % 2;
    }

    // ------------------------------------------------------------ coordenadas

    int twist() {
        int t = 0;
        for (int i = 0; i < 7; i++) {
            t = 3 * t + co[i];
        }
        return t;
    }

    void setTwist(int t) {
        int sum = 0;
        for (int i = 6; i >= 0; i--) {
            co[i] = (byte) (t % 3);
            sum += co[i];
            t /= 3;
        }
        co[7] = (byte) ((3 - sum % 3) % 3);
    }

    int flip() {
        int f = 0;
        for (int i = 0; i < 11; i++) {
            f = 2 * f + eo[i];
        }
        return f;
    }

    void setFlip(int f) {
        int sum = 0;
        for (int i = 10; i >= 0; i--) {
            eo[i] = (byte) (f % 2);
            sum += eo[i];
            f /= 2;
        }
        eo[11] = (byte) (sum % 2);
    }

    /** Máscaras das posições das 4 arestas do meio; o índice 0 é a posição resolvida. */
    static final int[] SLICE_MASKS = new int[495];
    private static final int[] SLICE_INDEX = new int[4096];

    static {
        List<Integer> masks = new ArrayList<>();
        masks.add(0xF00);
        for (int m = 0; m < 4096; m++) {
            if (Integer.bitCount(m) == 4 && m != 0xF00) {
                masks.add(m);
            }
        }
        for (int i = 0; i < masks.size(); i++) {
            SLICE_MASKS[i] = masks.get(i);
            SLICE_INDEX[masks.get(i)] = i;
        }
    }

    int slice() {
        int mask = 0;
        for (int i = 0; i < 12; i++) {
            if (ep[i] >= 8) {
                mask |= 1 << i;
            }
        }
        return SLICE_INDEX[mask];
    }

    void setSlice(int idx) {
        int mask = SLICE_MASKS[idx];
        byte s = 8;
        byte o = 0;
        for (int i = 0; i < 12; i++) {
            ep[i] = (mask & (1 << i)) != 0 ? s++ : o++;
        }
    }

    int cornerPerm() {
        return permToIndex(cp, 0, 8);
    }

    void setCornerPerm(int idx) {
        indexToPerm(idx, cp, 0, 8, 0);
    }

    /** Permutação das 8 arestas U/D (só válida quando as arestas do meio estão no meio). */
    int udEdgePerm() {
        return permToIndex(ep, 0, 8);
    }

    void setUdEdgePerm(int idx) {
        indexToPerm(idx, ep, 0, 8, 0);
        for (int i = 8; i < 12; i++) {
            ep[i] = (byte) i;
        }
    }

    int slicePerm() {
        return permToIndex(ep, 8, 4);
    }

    void setSlicePerm(int idx) {
        for (int i = 0; i < 8; i++) {
            ep[i] = (byte) i;
        }
        indexToPerm(idx, ep, 8, 4, 8);
    }

    static int permToIndex(byte[] a, int off, int n) {
        int idx = 0;
        for (int i = 0; i < n; i++) {
            int cnt = 0;
            for (int j = i + 1; j < n; j++) {
                if (a[off + j] < a[off + i]) {
                    cnt++;
                }
            }
            idx = idx * (n - i) + cnt;
        }
        return idx;
    }

    static void indexToPerm(int idx, byte[] a, int off, int n, int base) {
        int[] d = new int[n];
        for (int i = n - 1; i >= 0; i--) {
            d[i] = idx % (n - i);
            idx /= (n - i);
        }
        List<Integer> avail = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            avail.add(base + i);
        }
        for (int i = 0; i < n; i++) {
            a[off + i] = (byte) (int) avail.remove(d[i]);
        }
    }

    // ------------------------------------------------------------ autocolantes (para testes)

    private static final int[][] CORNER_FACELET = {
            {8, 9, 20}, {6, 18, 38}, {0, 36, 47}, {2, 45, 11},
            {29, 26, 15}, {27, 44, 24}, {33, 53, 42}, {35, 17, 51}};
    private static final int[][] EDGE_FACELET = {
            {5, 10}, {7, 19}, {3, 37}, {1, 46}, {32, 16}, {28, 25}, {30, 43}, {34, 52},
            {23, 12}, {21, 41}, {50, 39}, {48, 14}};
    private static final String[] CORNER_COLOR = {"URF", "UFL", "ULB", "UBR", "DFR", "DLF", "DBL", "DRB"};
    private static final String[] EDGE_COLOR = {"UR", "UF", "UL", "UB", "DR", "DF", "DL", "DB", "FR", "FL", "BL", "BR"};

    /** Inverso de {@link #toFacelets()}; devolve null se os autocolantes não formarem peças válidas. */
    static CubieCube fromFacelets(String f) {
        CubieCube c = new CubieCube();
        boolean[] usedC = new boolean[8];
        for (int i = 0; i < 8; i++) {
            int ori = -1;
            for (int k = 0; k < 3; k++) {
                char ch = f.charAt(CORNER_FACELET[i][k]);
                if (ch == 'U' || ch == 'D') {
                    ori = k;
                }
            }
            if (ori < 0) {
                return null;
            }
            int found = -1;
            for (int j = 0; j < 8; j++) {
                boolean match = true;
                for (int n = 0; n < 3; n++) {
                    if (f.charAt(CORNER_FACELET[i][(n + ori) % 3]) != CORNER_COLOR[j].charAt(n)) {
                        match = false;
                    }
                }
                if (match) {
                    found = j;
                }
            }
            if (found < 0 || usedC[found]) {
                return null;
            }
            usedC[found] = true;
            c.cp[i] = (byte) found;
            c.co[i] = (byte) ori;
        }
        boolean[] usedE = new boolean[12];
        for (int i = 0; i < 12; i++) {
            char a = f.charAt(EDGE_FACELET[i][0]);
            char b = f.charAt(EDGE_FACELET[i][1]);
            int found = -1;
            for (int j = 0; j < 12; j++) {
                if (EDGE_COLOR[j].charAt(0) == a && EDGE_COLOR[j].charAt(1) == b) {
                    found = j;
                    c.eo[i] = 0;
                } else if (EDGE_COLOR[j].charAt(0) == b && EDGE_COLOR[j].charAt(1) == a) {
                    found = j;
                    c.eo[i] = 1;
                }
            }
            if (found < 0 || usedE[found]) {
                return null;
            }
            usedE[found] = true;
            c.ep[i] = (byte) found;
        }
        return c;
    }

    /** Verifica se é um estado resolúvel (torção, orientação e paridades). */
    boolean isValid() {
        int twist = 0;
        int flip = 0;
        for (int i = 0; i < 8; i++) {
            twist += co[i];
        }
        for (int i = 0; i < 12; i++) {
            flip += eo[i];
        }
        return twist % 3 == 0 && flip % 2 == 0 && parity(cp) == parity(ep);
    }

    /** Autocolantes na ordem U1..U9 R1..R9 F1..F9 D1..D9 L1..L9 B1..B9. */
    String toFacelets() {
        char[] f = new char[54];
        for (int i = 0; i < 6; i++) {
            f[9 * i + 4] = FACES.charAt(i);
        }
        for (int i = 0; i < 8; i++) {
            for (int n = 0; n < 3; n++) {
                f[CORNER_FACELET[i][(n + co[i]) % 3]] = CORNER_COLOR[cp[i]].charAt(n);
            }
        }
        for (int i = 0; i < 12; i++) {
            for (int n = 0; n < 2; n++) {
                f[EDGE_FACELET[i][(n + eo[i]) % 2]] = EDGE_COLOR[ep[i]].charAt(n);
            }
        }
        return new String(f);
    }
}
