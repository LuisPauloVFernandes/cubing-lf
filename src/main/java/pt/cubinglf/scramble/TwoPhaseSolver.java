package pt.cubinglf.scramble;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Algoritmo de duas fases de Kociemba para o 3x3.
 * Fase 1 leva o cubo ao subgrupo &lt;U, D, R2, L2, F2, B2&gt;; fase 2 resolve dentro dele.
 * As tabelas são construídas uma vez (cerca de 1 s) na primeira utilização.
 */
final class TwoPhaseSolver {

    private static final int N_TWIST = 2187;
    private static final int N_FLIP = 2048;
    private static final int N_SLICE = 495;
    private static final int N_PERM8 = 40320;
    private static final int N_SLICE_PERM = 24;
    /** Movimentos da fase 2: U U2 U' D D2 D' R2 L2 F2 B2. */
    private static final int[] P2_MOVES = {0, 1, 2, 9, 10, 11, 4, 13, 7, 16};
    private static final boolean[] IS_P2_MOVE = new boolean[18];

    private static final int[] twistMove = new int[N_TWIST * 18];
    private static final int[] flipMove = new int[N_FLIP * 18];
    private static final int[] sliceMove = new int[N_SLICE * 18];
    private static final int[] cornerPermMove = new int[N_PERM8 * 10];
    private static final int[] udEdgePermMove = new int[N_PERM8 * 10];
    private static final int[] slicePermMove = new int[N_SLICE_PERM * 10];

    private static final byte[] pruneTwistSlice;
    private static final byte[] pruneFlipSlice;
    private static final byte[] pruneCornerSlice;
    private static final byte[] pruneEdgeSlice;

    static {
        for (int m : P2_MOVES) {
            IS_P2_MOVE[m] = true;
        }
        CubieCube c = new CubieCube();
        for (int i = 0; i < N_TWIST; i++) {
            c.setTwist(i);
            for (int m = 0; m < 18; m++) {
                CubieCube d = c.copy();
                d.move(m);
                twistMove[i * 18 + m] = d.twist();
            }
        }
        c = new CubieCube();
        for (int i = 0; i < N_FLIP; i++) {
            c.setFlip(i);
            for (int m = 0; m < 18; m++) {
                CubieCube d = c.copy();
                d.move(m);
                flipMove[i * 18 + m] = d.flip();
            }
        }
        c = new CubieCube();
        for (int i = 0; i < N_SLICE; i++) {
            c.setSlice(i);
            for (int m = 0; m < 18; m++) {
                CubieCube d = c.copy();
                d.move(m);
                sliceMove[i * 18 + m] = d.slice();
            }
        }
        c = new CubieCube();
        for (int i = 0; i < N_PERM8; i++) {
            c.setCornerPerm(i);
            for (int k = 0; k < 10; k++) {
                CubieCube d = c.copy();
                d.move(P2_MOVES[k]);
                cornerPermMove[i * 10 + k] = d.cornerPerm();
            }
        }
        c = new CubieCube();
        for (int i = 0; i < N_PERM8; i++) {
            c.setUdEdgePerm(i);
            for (int k = 0; k < 10; k++) {
                CubieCube d = c.copy();
                d.move(P2_MOVES[k]);
                udEdgePermMove[i * 10 + k] = d.udEdgePerm();
            }
        }
        c = new CubieCube();
        for (int i = 0; i < N_SLICE_PERM; i++) {
            c.setSlicePerm(i);
            for (int k = 0; k < 10; k++) {
                CubieCube d = c.copy();
                d.move(P2_MOVES[k]);
                slicePermMove[i * 10 + k] = d.slicePerm();
            }
        }
        pruneTwistSlice = prune(twistMove, N_TWIST, sliceMove, N_SLICE, 18);
        pruneFlipSlice = prune(flipMove, N_FLIP, sliceMove, N_SLICE, 18);
        pruneCornerSlice = prune(cornerPermMove, N_PERM8, slicePermMove, N_SLICE_PERM, 10);
        pruneEdgeSlice = prune(udEdgePermMove, N_PERM8, slicePermMove, N_SLICE_PERM, 10);
    }

    /** Distâncias exatas (BFS) no produto de duas coordenadas. */
    private static byte[] prune(int[] moveA, int sizeA, int[] moveB, int sizeB, int nMoves) {
        int total = sizeA * sizeB;
        byte[] t = new byte[total];
        java.util.Arrays.fill(t, (byte) -1);
        t[0] = 0;
        int filled = 1;
        for (int depth = 0; filled < total; depth++) {
            boolean changed = false;
            for (int i = 0; i < total; i++) {
                if (t[i] != depth) {
                    continue;
                }
                int a = i / sizeB;
                int b = i % sizeB;
                for (int m = 0; m < nMoves; m++) {
                    int j = moveA[a * nMoves + m] * sizeB + moveB[b * nMoves + m];
                    if (t[j] == -1) {
                        t[j] = (byte) (depth + 1);
                        filled++;
                        changed = true;
                    }
                }
            }
            if (!changed) {
                break;
            }
        }
        return t;
    }

    /** Força a construção das tabelas (para fazer em segundo plano no arranque). */
    static void warmUp() {
        // o bloco estático já fez o trabalho
    }

    // ------------------------------------------------------------ pesquisa

    private final int[] solution = new int[40];
    private CubieCube cube;
    private int maxLength;
    private int length;

    /** Devolve uma solução com no máximo {@code maxLength} movimentos, ou null. */
    List<Integer> solve(CubieCube c, int maxLength) {
        this.cube = c;
        this.maxLength = maxLength;
        int tw = c.twist();
        int fl = c.flip();
        int sl = c.slice();
        for (int d1 = 0; d1 <= maxLength; d1++) {
            if (phase1(tw, fl, sl, d1, 0, -1)) {
                List<Integer> out = new ArrayList<>(length);
                for (int i = 0; i < length; i++) {
                    out.add(solution[i]);
                }
                return out;
            }
        }
        return null;
    }

    private static boolean skipFace(int face, int lastFace) {
        // Não repete a mesma face e só aceita faces opostas numa ordem (U antes de D, etc.).
        return lastFace >= 0 && (face == lastFace || face == lastFace - 3);
    }

    private boolean phase1(int tw, int fl, int sl, int togo, int depth, int lastFace) {
        if (togo == 0) {
            if (tw != 0 || fl != 0 || sl != 0) {
                return false;
            }
            if (depth > 0 && IS_P2_MOVE[solution[depth - 1]]) {
                return false; // esta solução já foi tentada com menos movimentos
            }
            return phase2Start(depth);
        }
        for (int face = 0; face < 6; face++) {
            if (skipFace(face, lastFace)) {
                continue;
            }
            for (int p = 0; p < 3; p++) {
                int m = face * 3 + p;
                int ntw = twistMove[tw * 18 + m];
                int nfl = flipMove[fl * 18 + m];
                int nsl = sliceMove[sl * 18 + m];
                int dist = Math.max(pruneTwistSlice[ntw * N_SLICE + nsl], pruneFlipSlice[nfl * N_SLICE + nsl]);
                if (dist >= togo) {
                    continue;
                }
                solution[depth] = m;
                if (phase1(ntw, nfl, nsl, togo - 1, depth + 1, face)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean phase2Start(int depth1) {
        CubieCube c = cube.copy();
        for (int i = 0; i < depth1; i++) {
            c.move(solution[i]);
        }
        int cpi = c.cornerPerm();
        int ue = c.udEdgePerm();
        int sp = c.slicePerm();
        int lastFace = depth1 > 0 ? solution[depth1 - 1] / 3 : -1;
        int start = Math.max(pruneCornerSlice[cpi * N_SLICE_PERM + sp], pruneEdgeSlice[ue * N_SLICE_PERM + sp]);
        for (int d2 = start; d2 <= maxLength - depth1; d2++) {
            if (phase2(cpi, ue, sp, d2, depth1, lastFace)) {
                length = depth1 + d2;
                return true;
            }
        }
        return false;
    }

    private boolean phase2(int cpi, int ue, int sp, int togo, int depth, int lastFace) {
        if (togo == 0) {
            return cpi == 0 && ue == 0 && sp == 0;
        }
        for (int k = 0; k < 10; k++) {
            int m = P2_MOVES[k];
            int face = m / 3;
            if (skipFace(face, lastFace)) {
                continue;
            }
            int ncp = cornerPermMove[cpi * 10 + k];
            int nue = udEdgePermMove[ue * 10 + k];
            int nsp = slicePermMove[sp * 10 + k];
            int dist = Math.max(pruneCornerSlice[ncp * N_SLICE_PERM + nsp], pruneEdgeSlice[nue * N_SLICE_PERM + nsp]);
            if (dist >= togo) {
                continue;
            }
            solution[depth] = m;
            if (phase2(ncp, nue, nsp, togo - 1, depth + 1, face)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------ scrambles

    /** Scramble de estado aleatório: o inverso de uma solução de um cubo aleatório. */
    static String randomStateScramble(Random rnd) {
        TwoPhaseSolver solver = new TwoPhaseSolver();
        while (true) {
            CubieCube c = CubieCube.random(rnd);
            List<Integer> sol = solver.solve(c, 22);
            if (sol != null && sol.size() >= 2) {
                return inverse(sol);
            }
        }
    }

    static String inverse(List<Integer> moves) {
        StringBuilder sb = new StringBuilder();
        for (int i = moves.size() - 1; i >= 0; i--) {
            int m = moves.get(i);
            int inv = (m / 3) * 3 + (2 - m % 3);
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(CubieCube.name(inv));
        }
        return sb.toString();
    }
}
