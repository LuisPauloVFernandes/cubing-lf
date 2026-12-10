package pt.cubinglf.scramble;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import pt.cubinglf.puzzle.StickerPuzzle;
import pt.cubinglf.puzzle.StickerPuzzles;

/**
 * Scrambles de estado aleatório do FTO: gera um estado uniforme e resolve-o em 4 fases; o scramble
 * é o inverso da solução.
 *
 * <p>Peças (ver {@link StickerPuzzles#fto()}): 6 esquinas (com orientação), 12 arestas e 24 centros
 * em duas órbitas de 12. As faces dividem-se em duas metades tetraédricas: T1 = {U, F, BL, BR} e
 * T2 = {R, L, D, B}. Cada aresta fica entre uma face T1 e uma T2; os centros da órbita T1 ficam
 * sempre em faces T1 e os da órbita T2 em faces T2.
 *
 * <p>Cadeia de subgrupos (medida por pesquisa exaustiva das projeções):
 * <ol>
 *   <li><b>Fase 1</b> (todos os movimentos) → G2 = ⟨U, R, L, D, B⟩: as 3 arestas de D nas posições
 *       de D (numa rotação de D) e os 3 centros de D em D. Tabela exata.</li>
 *   <li><b>Fase 2</b> (G2) → G3 = ⟨U, R, L, D⟩: as arestas B–BL e B–BR no sítio e um centro de B (o
 *       único que estes movimentos não mexem) com a cor de B. Só 216 classes: tabela exata.</li>
 *   <li><b>Fase 3</b> (G3) → H = ⟨R, L, D, B⟩: em H cada aresta fica na sua face T2, os centros T2 só
 *       rodam dentro da face e cada esquina leva consigo dois centros T1 (um "bloco"). Objetivo:
 *       centros T2 resolvidos, arestas de R e L em rotações das suas faces e a de U–B no sítio, e cada
 *       centro T1 com a cor do autocolante da esquina do seu bloco. IDA* com uma tabela exata de
 *       arestas × centros T2 e quatro tabelas de blocos (uma por cor).</li>
 *   <li><b>Fase 4</b> (H): esquinas (11520 estados, que arrastam os centros T1) e a rotação das
 *       arestas em cada face T2 (81). Tabela exata.</li>
 * </ol>
 */
public final class FtoSolver {

    static final String[] NAMES = {"U", "U'", "R", "R'", "L", "L'", "F", "F'", "D", "D'", "BL", "BL'", "BR", "BR'",
            "B", "B'"};
    private static final int NM = 16;
    private static final int FACE_D = 4;
    private static final int FACE_B = 7;
    private static final boolean[] T1 = {true, false, false, true, false, true, true, false};
    private static final int[] G2_MOVES = {0, 1, 2, 3, 4, 5, 8, 9, 14, 15};
    private static final int[] G3_MOVES = {0, 1, 2, 3, 4, 5, 8, 9};
    private static final int[] H_MOVES = {2, 3, 4, 5, 8, 9, 14, 15};
    private static final int[] H_FACES = {1, 2, 4, 7}; // R, L, D, B
    private static final int[] T1_FACES = {0, 3, 5, 6};

    // Órbitas de autocolantes (posições) e o efeito de cada movimento nelas.
    private static int[][] edgeMv;
    private static int[][] c1Mv;
    private static int[][] c2Mv;
    private static int[][] cornerMv;
    private static int[] edgeFace;     // face T2 de cada posição de aresta
    private static int[] c1Color;      // cor de cada posição de centro T1 (resolvido)
    private static int[] c2Color;
    private static int[] cornerColor;  // cor de cada autocolante T1 de esquina (resolvido)
    private static int[] block;        // para cada centro T1: o autocolante de esquina do seu bloco

    // Esquinas: estados alcançáveis (11520), como permutação dos 12 autocolantes T1.
    private static int[][] cornerStates;
    private static Map<Long, Integer> cornerIndex;
    private static int[][] cornerMove;

    // Fase 1
    private static byte[] p1;
    private static int[] dEdges;
    // Fase 2
    private static byte[] p2;
    private static int[] bEdges;       // arestas B–BL e B–BR (posições de origem)
    private static int fixedBCenter;   // centro de B que G3 não mexe
    private static int nonDMask;       // centros T2 fora de D
    // Fase 3
    private static int[] e7Slots;      // as 7 posições de aresta que G3 mexe (fora de D)
    private static int[] e7Local;
    private static int[][] e7Move;
    private static int[][] c3States;
    private static Map<Long, Integer> c3Index;
    private static int[][] c3Move;
    private static byte[] p3Edge;      // [e7 * nC3 + c3]
    private static final int[] RANK3 = new int[4096];
    private static final int[] UNRANK3 = new int[220];
    private static int[][] maskMove;
    private static byte[][] blockDist; // [cor][esquina * 220 + rank]
    // Fase 4
    private static int[][][] faceArrangements;
    private static int[][] faceSlotsH;
    private static byte[] p4;

    private static volatile boolean ready;

    FtoSolver() {
    }

    /** Constrói as tabelas (alguns segundos); pode ser chamado em segundo plano. */
    public static synchronized void warmUp() {
        if (ready) {
            return;
        }
        StickerPuzzle p = StickerPuzzles.fto();
        buildOrbits(p);
        buildCorners();
        buildPhase1();
        buildPhase2();
        buildPhase3();
        buildPhase4();
        ready = true;
    }

    // ------------------------------------------------------------ órbitas

    private static void buildOrbits(StickerPuzzle p) {
        int n = p.size();
        int[][] perm = new int[NM][];
        for (int m = 0; m < NM; m++) {
            perm[m] = p.perm(NAMES[m]);
        }
        int[] orbit = new int[n];
        Arrays.fill(orbit, -1);
        int[] edgeSlots = null;
        int[] c1Slots = null;
        int[] c2Slots = null;
        int[] cornerSlots = null;
        int count = 0;
        for (int s = 0; s < n; s++) {
            if (orbit[s] >= 0) {
                continue;
            }
            List<Integer> members = new ArrayList<>();
            ArrayDeque<Integer> q = new ArrayDeque<>();
            q.add(s);
            orbit[s] = count;
            while (!q.isEmpty()) {
                int x = q.poll();
                members.add(x);
                for (int[] pm : perm) {
                    if (orbit[pm[x]] < 0) {
                        orbit[pm[x]] = count;
                        q.add(pm[x]);
                    }
                }
            }
            count++;
            members.sort(null);
            int[] arr = members.stream().mapToInt(Integer::intValue).toArray();
            boolean t1 = T1[p.stickerFace(s)];
            if (p.center(s).length() > 1.25) { // autocolantes de esquina
                if (t1) {
                    cornerSlots = arr;
                }
                continue;
            }
            // Arestas vs centros: um movimento de uma face da outra metade mexe 3 arestas mas 6 centros.
            int probe = t1 ? 8 : 0; // D (T2) ou U (T1)
            int moved = 0;
            for (int x : arr) {
                if (perm[probe][x] != x) {
                    moved++;
                }
            }
            if (moved == 6) {
                if (t1) {
                    c1Slots = arr;
                } else {
                    c2Slots = arr;
                }
            } else if (!t1) {
                edgeSlots = arr;
            }
        }
        edgeMv = localMoves(perm, edgeSlots);
        c1Mv = localMoves(perm, c1Slots);
        c2Mv = localMoves(perm, c2Slots);
        cornerMv = localMoves(perm, cornerSlots);
        edgeFace = faces(p, edgeSlots);
        c1Color = faces(p, c1Slots);
        c2Color = faces(p, c2Slots);
        cornerColor = faces(p, cornerSlots);

        // Blocos: o centro T1 que anda sempre colado a um autocolante de esquina (na mesma face) em H.
        block = new int[12];
        for (int j = 0; j < 12; j++) {
            block[j] = -1;
            for (int k = 0; k < 12; k++) {
                if (cornerColor[k] == c1Color[j] && rigid(k, j)) {
                    block[j] = k;
                }
            }
            if (block[j] < 0) {
                throw new IllegalStateException("FTO: centro sem bloco");
            }
        }
    }

    /** Verdadeiro se o par (autocolante de esquina k, centro j) se move como um bloco rígido em H. */
    private static boolean rigid(int k, int j) {
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[] {k, j});
        seen.add(k * 12 + j);
        while (!q.isEmpty()) {
            int[] pr = q.poll();
            for (int m : H_MOVES) {
                int a = cornerMv[m][pr[0]];
                int b = c1Mv[m][pr[1]];
                if (seen.add(a * 12 + b)) {
                    q.add(new int[] {a, b});
                }
            }
        }
        return seen.size() == 12;
    }

    private static int[][] localMoves(int[][] perm, int[] slots) {
        int[] local = new int[200];
        Arrays.fill(local, -1);
        for (int i = 0; i < slots.length; i++) {
            local[slots[i]] = i;
        }
        int[][] out = new int[NM][slots.length];
        for (int m = 0; m < NM; m++) {
            for (int i = 0; i < slots.length; i++) {
                out[m][i] = local[perm[m][slots[i]]];
            }
        }
        return out;
    }

    private static int[] faces(StickerPuzzle p, int[] slots) {
        int[] out = new int[slots.length];
        for (int i = 0; i < slots.length; i++) {
            out[i] = p.stickerFace(slots[i]);
        }
        return out;
    }

    /** Aplica um movimento a um vetor "posição → peça/cor" de uma órbita. */
    private static int[] move(int[] state, int[] mv) {
        int[] out = new int[state.length];
        for (int i = 0; i < state.length; i++) {
            out[mv[i]] = state[i];
        }
        return out;
    }

    private static long key(int[] a) {
        long k = 0;
        for (int x : a) {
            k = k * 13 + x;
        }
        return k;
    }

    private static long colorKey(int[] a) {
        long k = 0;
        for (int x : a) {
            k = k * 8 + x;
        }
        return k;
    }

    private static int moveMask(int mask, int[] mv) {
        int out = 0;
        for (int i = 0; i < 12; i++) {
            if ((mask >> i & 1) != 0) {
                out |= 1 << mv[i];
            }
        }
        return out;
    }

    private static int[] identity12() {
        int[] a = new int[12];
        for (int i = 0; i < 12; i++) {
            a[i] = i;
        }
        return a;
    }

    private static int maskOf(int[] colors, int color) {
        int m = 0;
        for (int i = 0; i < colors.length; i++) {
            if (colors[i] == color) {
                m |= 1 << i;
            }
        }
        return m;
    }

    // ------------------------------------------------------------ esquinas

    private static void buildCorners() {
        cornerIndex = new HashMap<>();
        List<int[]> states = new ArrayList<>();
        int[] id = identity12();
        cornerIndex.put(key(id), 0);
        states.add(id);
        for (int i = 0; i < states.size(); i++) {
            for (int m = 0; m < NM; m++) {
                int[] nx = move(states.get(i), cornerMv[m]);
                long k = key(nx);
                if (!cornerIndex.containsKey(k)) {
                    cornerIndex.put(k, states.size());
                    states.add(nx);
                }
            }
        }
        cornerStates = states.toArray(new int[0][]);
        cornerMove = new int[cornerStates.length][NM];
        for (int i = 0; i < cornerStates.length; i++) {
            for (int m = 0; m < NM; m++) {
                cornerMove[i][m] = cornerIndex.get(key(move(cornerStates[i], cornerMv[m])));
            }
        }
    }

    // ------------------------------------------------------------ fase 1

    private static int p1Index(int a, int b, int c, int mask) {
        return ((a * 12 + b) * 12 + c) * 4096 + mask;
    }

    private static int p1Move(int idx, int m) {
        int t = idx >> 12;
        return p1Index(edgeMv[m][t / 144], edgeMv[m][t / 12 % 12], edgeMv[m][t % 12], moveMask(idx & 4095, c2Mv[m]));
    }

    private static void buildPhase1() {
        List<Integer> d = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            if (edgeFace[i] == FACE_D) {
                d.add(i);
            }
        }
        dEdges = d.stream().mapToInt(Integer::intValue).toArray();
        p1 = new byte[1728 * 4096];
        Arrays.fill(p1, (byte) -1);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        int idx = p1Index(dEdges[0], dEdges[1], dEdges[2], maskOf(c2Color, FACE_D));
        for (int r = 0; r < 3; r++) { // as 3 rotações de D
            if (p1[idx] < 0) {
                p1[idx] = 0;
                q.add(idx);
            }
            idx = p1Move(idx, 8);
        }
        bfsAll(p1, q);
    }

    /** BFS com os 16 movimentos sobre uma tabela indexada por {@link #p1Move}-like (fase 1). */
    private static void bfsAll(byte[] dist, ArrayDeque<Integer> q) {
        while (!q.isEmpty()) {
            int x = q.poll();
            for (int m = 0; m < NM; m++) {
                int y = p1Move(x, m);
                if (dist[y] < 0) {
                    dist[y] = (byte) (dist[x] + 1);
                    q.add(y);
                }
            }
        }
    }

    // ------------------------------------------------------------ fase 2

    private static int p2Index(int a, int b, int mask) {
        return (a * 12 + b) * 4096 + mask;
    }

    private static int p2Move(int idx, int m) {
        int t = idx >> 12;
        return p2Index(edgeMv[m][t / 12], edgeMv[m][t % 12], moveMask(idx & 4095, c2Mv[m]));
    }

    private static void buildPhase2() {
        // Arestas de B que G3 não mexe, e o centro de B que G3 não mexe.
        List<Integer> be = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            if (edgeFace[i] == FACE_B && unmovedBy(edgeMv, i, G3_MOVES)) {
                be.add(i);
            }
        }
        bEdges = be.stream().mapToInt(Integer::intValue).toArray();
        fixedBCenter = -1;
        for (int i = 0; i < 12; i++) {
            if (c2Color[i] == FACE_B && unmovedBy(c2Mv, i, G3_MOVES)) {
                fixedBCenter = i;
            }
        }
        if (bEdges.length != 2 || fixedBCenter < 0) {
            throw new IllegalStateException("FTO: estrutura inesperada da fase 2");
        }
        nonDMask = 4095 & ~maskOf(c2Color, FACE_D);
        p2 = new byte[144 * 4096];
        Arrays.fill(p2, (byte) -1);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        // Objetivo: arestas de B no sítio e o centro fixo de B com a cor de B (máscara dos 3 centros
        // de B dentro dos 9 centros fora de D).
        for (int mask = 0; mask < 4096; mask++) {
            if (Integer.bitCount(mask) == 3 && (mask & ~nonDMask) == 0 && (mask >> fixedBCenter & 1) != 0) {
                int idx = p2Index(bEdges[0], bEdges[1], mask);
                p2[idx] = 0;
                q.add(idx);
            }
        }
        while (!q.isEmpty()) {
            int x = q.poll();
            for (int m : G2_MOVES) {
                int y = p2Move(x, m);
                if (p2[y] < 0) {
                    p2[y] = (byte) (p2[x] + 1);
                    q.add(y);
                }
            }
        }
    }

    private static boolean unmovedBy(int[][] mv, int slot, int[] moves) {
        for (int m : moves) {
            if (mv[m][slot] != slot) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------ fase 3

    private static int rank7(int[] perm) {
        int r = 0;
        for (int i = 0; i < 7; i++) {
            int smaller = 0;
            for (int j = i + 1; j < 7; j++) {
                if (perm[j] < perm[i]) {
                    smaller++;
                }
            }
            r = r * (7 - i) + smaller;
        }
        return r;
    }

    private static int[] unrank7(int r) {
        int[] code = new int[7];
        for (int i = 6; i >= 0; i--) {
            code[i] = r % (7 - i);
            r /= 7 - i;
        }
        List<Integer> avail = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5, 6));
        int[] perm = new int[7];
        for (int i = 0; i < 7; i++) {
            perm[i] = avail.remove(code[i]);
        }
        return perm;
    }

    private static void buildPhase3() {
        // As 7 arestas que G3 mexe fora de D (as de R, as de L e a de U–B).
        e7Local = new int[12];
        Arrays.fill(e7Local, -1);
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            if (edgeFace[i] != FACE_D && !unmovedBy(edgeMv, i, G3_MOVES)) {
                e7Local[i] = slots.size();
                slots.add(i);
            }
        }
        e7Slots = slots.stream().mapToInt(Integer::intValue).toArray();
        if (e7Slots.length != 7) {
            throw new IllegalStateException("FTO: esperava 7 arestas na fase 3");
        }
        e7Move = new int[5040][G3_MOVES.length];
        for (int r = 0; r < 5040; r++) {
            int[] perm = unrank7(r);
            for (int mi = 0; mi < G3_MOVES.length; mi++) {
                int[] mv = edgeMv[G3_MOVES[mi]];
                int[] np = new int[7];
                for (int i = 0; i < 7; i++) {
                    np[e7Local[mv[e7Slots[i]]]] = perm[i];
                }
                e7Move[r][mi] = rank7(np);
            }
        }
        // Centros T2: arranjos alcançáveis em G3 (560).
        c3Index = new HashMap<>();
        List<int[]> st = new ArrayList<>();
        st.add(c2Color.clone());
        c3Index.put(colorKey(c2Color), 0);
        for (int i = 0; i < st.size(); i++) {
            for (int m : G3_MOVES) {
                int[] nx = move(st.get(i), c2Mv[m]);
                long k = colorKey(nx);
                if (!c3Index.containsKey(k)) {
                    c3Index.put(k, st.size());
                    st.add(nx);
                }
            }
        }
        c3States = st.toArray(new int[0][]);
        int nc3 = c3States.length;
        c3Move = new int[nc3][G3_MOVES.length];
        for (int i = 0; i < nc3; i++) {
            for (int mi = 0; mi < G3_MOVES.length; mi++) {
                c3Move[i][mi] = c3Index.get(colorKey(move(c3States[i], c2Mv[G3_MOVES[mi]])));
            }
        }
        // Tabela exata arestas × centros T2. Objetivo: centros resolvidos; arestas de R e de L em
        // rotações das suas faces (9 estados), a de U–B no sítio.
        p3Edge = new byte[5040 * nc3];
        Arrays.fill(p3Edge, (byte) -1);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        int solved7 = rank7(new int[] {0, 1, 2, 3, 4, 5, 6});
        List<Integer> targets = new ArrayList<>(List.of(solved7));
        int rIdx = indexOf(G3_MOVES, 2);
        int lIdx = indexOf(G3_MOVES, 4);
        for (int a = 0; a < 3; a++) {
            int x = solved7;
            for (int k = 0; k < a; k++) {
                x = e7Move[x][rIdx];
            }
            for (int b = 0; b < 3; b++) {
                if (!targets.contains(x)) {
                    targets.add(x);
                }
                x = e7Move[x][lIdx];
            }
        }
        for (int t : targets) {
            p3Edge[t * nc3] = 0;
            q.add(t * nc3);
        }
        while (!q.isEmpty()) {
            int x = q.poll();
            int e = x / nc3;
            int c = x % nc3;
            for (int mi = 0; mi < G3_MOVES.length; mi++) {
                int y = e7Move[e][mi] * nc3 + c3Move[c][mi];
                if (p3Edge[y] < 0) {
                    p3Edge[y] = (byte) (p3Edge[x] + 1);
                    q.add(y);
                }
            }
        }

        // Blocos esquina–centro T1, uma tabela por cor.
        Arrays.fill(RANK3, -1);
        int r3 = 0;
        for (int mask = 0; mask < 4096; mask++) {
            if (Integer.bitCount(mask) == 3) {
                RANK3[mask] = r3;
                UNRANK3[r3++] = mask;
            }
        }
        maskMove = new int[4096][G3_MOVES.length];
        for (int mask = 0; mask < 4096; mask++) {
            for (int mi = 0; mi < G3_MOVES.length; mi++) {
                maskMove[mask][mi] = moveMask(mask, c1Mv[G3_MOVES[mi]]);
            }
        }
        int nc = cornerStates.length;
        blockDist = new byte[4][nc * 220];
        for (int ci = 0; ci < 4; ci++) {
            int color = T1_FACES[ci];
            byte[] dist = blockDist[ci];
            Arrays.fill(dist, (byte) -1);
            ArrayDeque<Integer> bq = new ArrayDeque<>();
            for (int c = 0; c < nc; c++) {
                int[] cs = cornerStates[c];
                int mask = 0;
                for (int j = 0; j < 12; j++) {
                    if (cornerColor[cs[block[j]]] == color) {
                        mask |= 1 << j;
                    }
                }
                int idx = c * 220 + RANK3[mask];
                dist[idx] = 0;
                bq.add(idx);
            }
            while (!bq.isEmpty()) {
                int idx = bq.poll();
                int c = idx / 220;
                int mask = UNRANK3[idx % 220];
                for (int mi = 0; mi < G3_MOVES.length; mi++) {
                    int ni = cornerMove[c][G3_MOVES[mi]] * 220 + RANK3[maskMove[mask][mi]];
                    if (dist[ni] < 0) {
                        dist[ni] = (byte) (dist[idx] + 1);
                        bq.add(ni);
                    }
                }
            }
        }
    }

    private static int indexOf(int[] a, int v) {
        for (int i = 0; i < a.length; i++) {
            if (a[i] == v) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------ fase 4

    private static void buildPhase4() {
        faceSlotsH = new int[4][3];
        faceArrangements = new int[4][3][3];
        for (int f = 0; f < 4; f++) {
            int face = H_FACES[f];
            int k = 0;
            for (int i = 0; i < 12; i++) {
                if (edgeFace[i] == face) {
                    faceSlotsH[f][k++] = i;
                }
            }
            int[] e = identity12();
            for (int r = 0; r < 3; r++) {
                for (int j = 0; j < 3; j++) {
                    faceArrangements[f][r][j] = e[faceSlotsH[f][j]];
                }
                e = move(e, edgeMv[face * 2]);
            }
        }
        int nc = cornerStates.length;
        p4 = new byte[nc * 81];
        Arrays.fill(p4, (byte) -1);
        p4[0] = 0;
        ArrayDeque<Integer> q = new ArrayDeque<>(List.of(0));
        while (!q.isEmpty()) {
            int x = q.poll();
            for (int m : H_MOVES) {
                int y = p4Move(x, m);
                if (p4[y] < 0) {
                    p4[y] = (byte) (p4[x] + 1);
                    q.add(y);
                }
            }
        }
    }

    private static int p4Move(int idx, int m) {
        int face = m / 2;
        int f = indexOf(H_FACES, face);
        int off = idx % 81;
        if (f >= 0) {
            int pow = new int[] {1, 3, 9, 27}[f];
            int r = off / pow % 3;
            int nr = (r + (m % 2 == 0 ? 1 : 2)) % 3;
            off += (nr - r) * pow;
        }
        return cornerMove[idx / 81][m] * 81 + off;
    }

    // ------------------------------------------------------------ estado

    /** Estado ao nível das peças: posição → peça (arestas, esquinas) ou cor (centros). */
    static final class State {
        int[] edges;
        int[] corners;
        int[] c1;
        int[] c2;

        State copy() {
            State s = new State();
            s.edges = edges.clone();
            s.corners = corners.clone();
            s.c1 = c1.clone();
            s.c2 = c2.clone();
            return s;
        }

        void apply(int m) {
            edges = move(edges, edgeMv[m]);
            corners = move(corners, cornerMv[m]);
            c1 = move(c1, c1Mv[m]);
            c2 = move(c2, c2Mv[m]);
        }

        boolean isSolved() {
            return Arrays.equals(edges, identity12()) && Arrays.equals(corners, identity12())
                    && Arrays.equals(c1, c1Color) && Arrays.equals(c2, c2Color);
        }
    }

    /** Estado uniforme: esquinas (11520), arestas em permutação par, centros em qualquer arranjo. */
    static State randomState(Random rnd) {
        warmUp();
        State s = new State();
        s.corners = cornerStates[rnd.nextInt(cornerStates.length)].clone();
        s.edges = identity12();
        shuffle(s.edges, rnd);
        if (parity(s.edges) != 0) {
            int t = s.edges[0];
            s.edges[0] = s.edges[1];
            s.edges[1] = t;
        }
        s.c1 = c1Color.clone();
        shuffle(s.c1, rnd);
        s.c2 = c2Color.clone();
        shuffle(s.c2, rnd);
        return s;
    }

    private static void shuffle(int[] a, Random rnd) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    private static int parity(int[] a) {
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

    // ------------------------------------------------------------ pesquisa

    private static boolean opposite(int f, int g) {
        return (f + 4) % 8 == g;
    }

    /** Pode seguir-se o movimento m depois de um movimento na face last? */
    private static boolean allowed(int m, int last) {
        int f = m / 2;
        return last < 0 || (f != last && !(opposite(f, last) && f < last));
    }

    private static int p1Of(State s) {
        int[] pos = new int[12];
        for (int i = 0; i < 12; i++) {
            pos[s.edges[i]] = i;
        }
        return p1Index(pos[dEdges[0]], pos[dEdges[1]], pos[dEdges[2]], maskOf(s.c2, FACE_D));
    }

    private static int p2Of(State s) {
        int[] pos = new int[12];
        for (int i = 0; i < 12; i++) {
            pos[s.edges[i]] = i;
        }
        return p2Index(pos[bEdges[0]], pos[bEdges[1]], maskOf(s.c2, FACE_B));
    }

    /** Soluções da fase 1 (comprimento mínimo até mínimo + extra), no máximo {@code max}. */
    private static List<int[]> phase1Solutions(State s, int extra, int max) {
        List<int[]> out = new ArrayList<>();
        int start = p1Of(s);
        int h = p1[start];
        for (int len = h; len <= h + extra && out.size() < max; len++) {
            p1Search(start, len, new int[len], 0, -1, out, max);
        }
        return out;
    }

    private static void p1Search(int idx, int togo, int[] path, int depth, int last, List<int[]> out, int max) {
        if (out.size() >= max) {
            return;
        }
        if (togo == 0) {
            if (p1[idx] == 0) {
                out.add(path.clone());
            }
            return;
        }
        for (int m = 0; m < NM; m++) {
            if (!allowed(m, last)) {
                continue;
            }
            int ni = p1Move(idx, m);
            if (p1[ni] >= 0 && p1[ni] < togo) {
                path[depth] = m;
                p1Search(ni, togo - 1, path, depth + 1, m / 2, out, max);
            }
        }
    }

    /** Caminho ótimo da fase 2 (tabela exata). */
    private static List<Integer> phase2(State s, int last) {
        int idx = p2Of(s);
        if (p2[idx] < 0) {
            return null;
        }
        List<Integer> out = new ArrayList<>();
        while (p2[idx] > 0) {
            int next = -1;
            for (int pass = 0; pass < 2 && next < 0; pass++) {
                for (int m : G2_MOVES) {
                    if (pass == 0 && !allowed(m, last)) {
                        continue;
                    }
                    int y = p2Move(idx, m);
                    if (p2[y] == p2[idx] - 1) {
                        next = m;
                        idx = y;
                        break;
                    }
                }
            }
            out.add(next);
            last = next / 2;
        }
        return out;
    }

    private int nodes;
    private int budget;
    private final int[] p3Path = new int[40];
    private int nc3;

    private int h3(int e7, int c3, int corner, int[] masks) {
        int h = p3Edge[e7 * nc3 + c3];
        for (int ci = 0; ci < 4; ci++) {
            h = Math.max(h, blockDist[ci][corner * 220 + RANK3[masks[ci]]]);
        }
        return h;
    }

    private boolean p3Search(int e7, int c3, int corner, int[] masks, int togo, int depth, int last) {
        if (++nodes > budget) {
            return false;
        }
        int h = h3(e7, c3, corner, masks);
        if (h == 0 && togo == 0) {
            return true;
        }
        if (h > togo || togo == 0) {
            return false;
        }
        int[] nm = new int[4];
        for (int mi = 0; mi < G3_MOVES.length; mi++) {
            int m = G3_MOVES[mi];
            if (!allowed(m, last)) {
                continue;
            }
            for (int ci = 0; ci < 4; ci++) {
                nm[ci] = maskMove[masks[ci]][mi];
            }
            p3Path[depth] = m;
            if (p3Search(e7Move[e7][mi], c3Move[c3][mi], cornerMove[corner][m], nm, togo - 1, depth + 1, m / 2)) {
                return true;
            }
        }
        return false;
    }

    private static int p4Of(State s) {
        int corner = cornerIndex.get(key(s.corners));
        int off = 0;
        for (int f = 3; f >= 0; f--) {
            int r = -1;
            for (int k = 0; k < 3; k++) {
                boolean eq = true;
                for (int j = 0; j < 3; j++) {
                    eq &= s.edges[faceSlotsH[f][j]] == faceArrangements[f][k][j];
                }
                if (eq) {
                    r = k;
                }
            }
            if (r < 0) {
                return -1;
            }
            off = off * 3 + r;
        }
        return corner * 81 + off;
    }

    private static List<Integer> phase4(State s, int last) {
        int idx = p4Of(s);
        if (idx < 0 || p4[idx] < 0) {
            return null;
        }
        List<Integer> out = new ArrayList<>();
        while (p4[idx] > 0) {
            int next = -1;
            for (int pass = 0; pass < 2 && next < 0; pass++) {
                for (int m : H_MOVES) {
                    if (pass == 0 && !allowed(m, last)) {
                        continue;
                    }
                    int y = p4Move(idx, m);
                    if (p4[y] == p4[idx] - 1) {
                        next = m;
                        idx = y;
                        break;
                    }
                }
            }
            out.add(next);
            last = next / 2;
        }
        return out;
    }

    private static int lastFace(List<Integer> moves) {
        return moves.isEmpty() ? -1 : moves.get(moves.size() - 1) / 2;
    }

    /**
     * Resolve o estado; devolve a lista de movimentos (índices de {@link #NAMES}), já simplificada,
     * ou null se não encontrar dentro do esforço indicado. Experimenta várias soluções da fase 1 e
     * fica com a solução total mais curta encontrada até ao fim do tempo.
     */
    List<Integer> solve(State start, long millis) {
        warmUp();
        nc3 = c3States.length;
        long deadline = System.currentTimeMillis() + millis;
        List<Integer> best = null;
        for (int[] s1 : phase1Solutions(start, 2, 300)) {
            State s = start.copy();
            List<Integer> sol = new ArrayList<>();
            for (int m : s1) {
                s.apply(m);
                sol.add(m);
            }
            List<Integer> s2 = phase2(s, lastFace(sol));
            if (s2 == null) {
                continue;
            }
            for (int m : s2) {
                s.apply(m);
                sol.add(m);
            }
            int[] pos = new int[12];
            int[] perm7 = new int[7];
            boolean ok = true;
            for (int i = 0; i < 7; i++) {
                int piece = s.edges[e7Slots[i]];
                perm7[i] = e7Local[piece];
                ok &= perm7[i] >= 0;
            }
            Integer c3 = c3Index.get(colorKey(s.c2));
            if (!ok || c3 == null) {
                continue; // não ficou em G3 (não deveria acontecer)
            }
            int e7 = rank7(perm7);
            int corner = cornerIndex.get(key(s.corners));
            int[] masks = new int[4];
            for (int ci = 0; ci < 4; ci++) {
                masks[ci] = maskOf(s.c1, T1_FACES[ci]);
            }
            int h = h3(e7, c3, corner, masks);
            int limit = best == null ? 22 : best.size() - sol.size() - 3;
            for (int len = h; len <= limit; len++) {
                nodes = 0;
                budget = 2_000_000;
                if (p3Search(e7, c3, corner, masks, len, 0, lastFace(sol))) {
                    State s3 = s.copy();
                    List<Integer> full = new ArrayList<>(sol);
                    for (int i = 0; i < len; i++) {
                        s3.apply(p3Path[i]);
                        full.add(p3Path[i]);
                    }
                    List<Integer> s4 = phase4(s3, lastFace(full));
                    if (s4 != null) {
                        full.addAll(s4);
                        full = simplify(full);
                        if (best == null || full.size() < best.size()) {
                            best = full;
                        }
                    }
                    break;
                }
                if (nodes > budget) {
                    break;
                }
            }
            if (best != null && System.currentTimeMillis() > deadline) {
                break;
            }
        }
        return best;
    }

    /** Junta movimentos seguidos da mesma face (X X = X', X X' = nada), também através de faces opostas. */
    static List<Integer> simplify(List<Integer> moves) {
        List<Integer> out = new ArrayList<>(moves);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int i = 0; i + 1 < out.size(); i++) {
                int a = out.get(i);
                int j = i + 1;
                while (j < out.size() && opposite(out.get(j) / 2, a / 2)) {
                    j++; // faces opostas comutam
                }
                if (j < out.size() && out.get(j) / 2 == a / 2) {
                    int amount = ((a % 2 == 0 ? 1 : 2) + (out.get(j) % 2 == 0 ? 1 : 2)) % 3;
                    out.remove(j);
                    out.remove(i);
                    if (amount != 0) {
                        out.add(i, (a / 2) * 2 + (amount == 1 ? 0 : 1));
                    }
                    changed = true;
                    break;
                }
            }
        }
        return out;
    }

    /** Scramble de estado aleatório (o inverso de uma solução de um estado uniforme). */
    public static String randomStateScramble(Random rnd) {
        FtoSolver solver = new FtoSolver();
        while (true) {
            State s = randomState(rnd);
            List<Integer> sol = solver.solve(s, searchMillis);
            if (sol == null || sol.size() < 4) {
                continue;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = sol.size() - 1; i >= 0; i--) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append(NAMES[sol.get(i) ^ 1]); // inverso
            }
            return sb.toString();
        }
    }

    /** Tempo de pesquisa por scramble (ms): continua à procura de soluções mais curtas até lá. */
    static long searchMillis = 300;
}
