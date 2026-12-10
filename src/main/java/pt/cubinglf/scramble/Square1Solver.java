package pt.cubinglf.scramble;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Scrambles de Square-1 em estado aleatório (como a WCA), com um solver de duas fases:
 * <ol>
 *   <li>Forma: leva o puzzle à forma de cubo (tabela exata de distâncias em número de "/").</li>
 *   <li>Peças: resolve as peças mantendo a forma de cubo, com movimentos (3a,3b) / e
 *       tabelas de distâncias das esquinas e das arestas.</li>
 * </ol>
 *
 * <p>Estado: 12 posições em cima e 12 em baixo (vistas de cima, sentido horário a partir do corte).
 * Peças: esquinas 0–3 (cima) e 8–11 (baixo), arestas 4–7 (cima) e 12–15 (baixo). A posição k de
 * cima troca com a 5-k de baixo na "/". Mesma convenção que {@code puzzle.Square1}.
 */
final class Square1Solver {

    static boolean isCorner(int piece) {
        return piece % 8 < 4;
    }

    private static final int[] SOLVED_LAYER = {0, 0, 4, 1, 1, 5, 2, 2, 6, 3, 3, 7};

    /** Estado: posições 0–11 em cima, 12–23 em baixo. */
    static final class State {
        final int[] p = new int[24];
        boolean middle;

        State copy() {
            State s = new State();
            System.arraycopy(p, 0, s.p, 0, 24);
            s.middle = middle;
            return s;
        }

        static State solved() {
            State s = new State();
            for (int i = 0; i < 12; i++) {
                s.p[i] = SOLVED_LAYER[i];
                s.p[12 + i] = SOLVED_LAYER[i] + 8;
            }
            return s;
        }

        /** Cima x posições (horário visto de cima), baixo y (horário visto de baixo). */
        void turn(int x, int y) {
            int[] old = p.clone();
            for (int s = 0; s < 12; s++) {
                p[Math.floorMod(s + x, 12)] = old[s];
                p[12 + Math.floorMod(s - y, 12)] = old[12 + s];
            }
        }

        boolean canSlash() {
            return p[11] != p[0] && p[5] != p[6] && p[23] != p[12] && p[17] != p[18];
        }

        void slash() {
            for (int k = 0; k < 6; k++) {
                int t = p[k];
                p[k] = p[12 + 5 - k];
                p[12 + 5 - k] = t;
            }
            middle = !middle;
        }

        boolean isSolved() {
            return !middle && Arrays.equals(p, solved().p);
        }
    }

    // ------------------------------------------------------------ fase 1: forma

    /** Posições onde começa uma peça, como máscara de 12 bits. */
    private static int startMask(int[] p, int off) {
        int m = 0;
        for (int s = 0; s < 12; s++) {
            if (p[off + s] != p[off + (s + 11) % 12]) {
                m |= 1 << s;
            }
        }
        return m;
    }

    private static int rotateMask(int m, int k) {
        k = Math.floorMod(k, 12);
        return ((m << k) | (m >>> (12 - k))) & 0xFFF;
    }

    private static int canonical(int m) {
        int best = m;
        for (int k = 1; k < 12; k++) {
            best = Math.min(best, rotateMask(m, k));
        }
        return best;
    }

    private static boolean twistable(int mask) {
        return (mask & 1) != 0 && (mask & (1 << 6)) != 0;
    }

    /** Aplica "/" a duas máscaras (cima, baixo) já alinhadas. */
    private static int[] slashMasks(int top, int bot) {
        int[] t = segments(top, 0);
        int[] b = segments(bot, 100);
        for (int k = 0; k < 6; k++) {
            int x = t[k];
            t[k] = b[5 - k];
            b[5 - k] = x;
        }
        return new int[]{startMask(t, 0), startMask(b, 0)};
    }

    /** Identificador de peça por posição a partir da máscara de inícios. */
    private static int[] segments(int mask, int base) {
        int[] id = new int[12];
        int first = Integer.numberOfTrailingZeros(mask);
        int cur = base;
        for (int i = 0; i < 12; i++) {
            int s = (first + i) % 12;
            if ((mask & (1 << s)) != 0) {
                cur++;
            }
            id[s] = cur;
        }
        return id;
    }

    private static final int SQUARE_MASK = canonical(startMask(State.solved().p, 0));
    private static final Map<Integer, Integer> SHAPE_DIST = new HashMap<>();

    static {
        // BFS sobre pares de formas (a menos de rotação de cada camada); custo = número de "/".
        List<Integer> frontier = new ArrayList<>();
        int start = SQUARE_MASK << 12 | SQUARE_MASK;
        SHAPE_DIST.put(start, 0);
        frontier.add(start);
        for (int d = 1; !frontier.isEmpty(); d++) {
            List<Integer> next = new ArrayList<>();
            for (int key : frontier) {
                int top = key >>> 12;
                int bot = key & 0xFFF;
                for (int rt = 0; rt < 12; rt++) {
                    int t = rotateMask(top, rt);
                    if (!twistable(t)) {
                        continue;
                    }
                    for (int rb = 0; rb < 12; rb++) {
                        int b = rotateMask(bot, rb);
                        if (!twistable(b)) {
                            continue;
                        }
                        int[] after = slashMasks(t, b);
                        int k = canonical(after[0]) << 12 | canonical(after[1]);
                        if (SHAPE_DIST.putIfAbsent(k, d) == null) {
                            next.add(k);
                        }
                    }
                }
            }
            frontier = next;
        }
    }

    private static int shapeDistance(State s) {
        Integer d = SHAPE_DIST.get(canonical(startMask(s.p, 0)) << 12 | canonical(startMask(s.p, 12)));
        return d == null ? -1 : d;
    }

    // ------------------------------------------------------------ fase 2: peças em forma de cubo

    // Alinhamento da fase 2: cima com aresta na posição 0 (A E E ...), baixo com esquina na posição 0.
    // Neste alinhamento a "/" mantém a forma de cubo.
    private static final int TOP_MASK;
    private static final int BOT_MASK;
    private static final int[] CORNER_SLOTS = {1, 4, 7, 10, 12, 15, 18, 21};
    private static final int[] EDGE_SLOTS = {0, 3, 6, 9, 14, 17, 20, 23};
    private static final int N_PERM = 40320;
    /**
     * Movimentos da fase 2 (estado normalizado: cima aresta-primeiro, baixo esquina-primeiro):
     * 0–15: (3a, 3b) /, mantém o alinhamento;
     * 16–31: (3a+2, 3b+2) / e depois (1,1) para voltar ao alinhamento normalizado
     * (cima esquina-primeiro e baixo aresta-primeiro também permitem "/" sem sair do cubo).
     * Sem os segundos, cada aresta ficava presa à esquina vizinha.
     */
    private static final int N_MOVES = 32;

    static int moveX(int m) {
        return m < 16 ? 3 * (m / 4) : 3 * ((m - 16) / 4) + 2;
    }

    static int moveY(int m) {
        return m < 16 ? 3 * (m % 4) : 3 * ((m - 16) % 4) + 2;
    }

    /** Aplica o movimento m da fase 2 a um estado normalizado. */
    static void applyMove(State s, int m) {
        s.turn(moveX(m), moveY(m));
        s.slash();
        if (m >= 16) {
            s.turn(1, 1);
        }
    }

    private static final int N_SPLIT = 70;

    private static final int[] cornerMove = new int[N_PERM * N_MOVES];
    private static final int[] edgeMove = new int[N_PERM * N_MOVES];
    /** Divisão cima/baixo (quais das 8 posições têm as peças 0–3) de cada permutação: 0..69. */
    private static final int[] SPLIT_OF_PERM = new int[N_PERM];
    private static final int[] SPLIT_INDEX = new int[256];
    private static final int[] SPLIT_MASK = new int[N_SPLIT];
    /** Esquinas × divisão das arestas × camada do meio. */
    private static byte[] cornerPrune;
    /** Arestas × divisão das esquinas × camada do meio. */
    private static byte[] edgePrune;
    /** Pares (esquinas, arestas) do alvo, para as 16 rotações (3a, 3b). */
    private static final long[] TARGETS = new long[16];

    static {
        State t = State.solved();
        t.turn(1, 0);
        TOP_MASK = startMask(t.p, 0);
        BOT_MASK = startMask(t.p, 12);

        int[][] cPerm = new int[N_MOVES][];
        int[][] ePerm = new int[N_MOVES][];
        for (int m = 0; m < N_MOVES; m++) {
            State s = t.copy();
            applyMove(s, m);
            if (startMask(s.p, 0) != TOP_MASK || startMask(s.p, 12) != BOT_MASK) {
                throw new IllegalStateException("Movimento " + m + " sai da forma de cubo");
            }
            cPerm[m] = positionMap(t, s, CORNER_SLOTS);
            ePerm[m] = positionMap(t, s, EDGE_SLOTS);
        }
        byte[] perm = new byte[8];
        byte[] next = new byte[8];
        for (int i = 0; i < N_PERM; i++) {
            CubieCube.indexToPerm(i, perm, 0, 8, 0);
            for (int m = 0; m < N_MOVES; m++) {
                for (int k = 0; k < 8; k++) {
                    next[cPerm[m][k]] = perm[k];
                }
                cornerMove[i * N_MOVES + m] = CubieCube.permToIndex(next, 0, 8);
                for (int k = 0; k < 8; k++) {
                    next[ePerm[m][k]] = perm[k];
                }
                edgeMove[i * N_MOVES + m] = CubieCube.permToIndex(next, 0, 8);
            }
        }
        for (int a = 0; a < 4; a++) {
            for (int b = 0; b < 4; b++) {
                State r = t.copy();
                r.turn(3 * a, 3 * b);
                TARGETS[a * 4 + b] = (long) cornerIndex(r) << 32 | edgeIndex(r);
            }
        }
        int n = 0;
        for (int mask = 0; mask < 256; mask++) {
            if (Integer.bitCount(mask) == 4) {
                SPLIT_INDEX[mask] = n;
                SPLIT_MASK[n++] = mask;
            }
        }
        for (int i = 0; i < N_PERM; i++) {
            CubieCube.indexToPerm(i, perm, 0, 8, 0);
            int mask = 0;
            for (int k = 0; k < 8; k++) {
                if (perm[k] < 4) {
                    mask |= 1 << k;
                }
            }
            SPLIT_OF_PERM[i] = SPLIT_INDEX[mask];
        }
        int[] cornerSplitMove = splitMoves(cPerm);
        int[] edgeSplitMove = splitMoves(ePerm);
        long[] cTargets = new long[16];
        long[] eTargets = new long[16];
        for (int i = 0; i < 16; i++) {
            int cp = (int) (TARGETS[i] >>> 32);
            int ep = (int) (TARGETS[i] & 0xFFFFFFFFL);
            cTargets[i] = (long) cp << 32 | SPLIT_OF_PERM[ep];
            eTargets[i] = (long) ep << 32 | SPLIT_OF_PERM[cp];
        }
        cornerPrune = productPrune(invert(cornerMove, N_PERM), invert(edgeSplitMove, N_SPLIT), cTargets);
        edgePrune = productPrune(invert(edgeMove, N_PERM), invert(cornerSplitMove, N_SPLIT), eTargets);
    }

    private static int[] splitMoves(int[][] posMap) {
        int[] out = new int[N_SPLIT * N_MOVES];
        for (int s = 0; s < N_SPLIT; s++) {
            for (int m = 0; m < N_MOVES; m++) {
                int mask = 0;
                for (int k = 0; k < 8; k++) {
                    if ((SPLIT_MASK[s] & (1 << k)) != 0) {
                        mask |= 1 << posMap[m][k];
                    }
                }
                out[s * N_MOVES + m] = SPLIT_INDEX[mask];
            }
        }
        return out;
    }

    /** Tabela inversa: inv[y][m] = x tal que forward[x][m] = y. */
    private static int[] invert(int[] forward, int size) {
        int[] inv = new int[forward.length];
        for (int x = 0; x < size; x++) {
            for (int m = 0; m < N_MOVES; m++) {
                inv[forward[x * N_MOVES + m] * N_MOVES + m] = x;
            }
        }
        return inv;
    }

    /**
     * Distâncias até ao alvo no produto (permutação × divisão × meio). Como o inverso de "(a,b) /"
     * não é um movimento da mesma forma, a BFS parte do alvo pelos predecessores.
     */
    private static byte[] productPrune(int[] invPerm, int[] invSplit, long[] targets) {
        int size = N_PERM * N_SPLIT * 2;
        byte[] t = new byte[size];
        Arrays.fill(t, (byte) -1);
        int[] queue = new int[size];
        int head = 0;
        int tail = 0;
        for (long tg : targets) {
            int idx = ((int) (tg >>> 32) * N_SPLIT + (int) (tg & 0xFFFFFFFFL)) * 2;
            if (t[idx] == -1) {
                t[idx] = 0;
                queue[tail++] = idx;
            }
        }
        while (head < tail) {
            int idx = queue[head++];
            int ml = idx & 1;
            int ps = idx >> 1;
            int p = ps / N_SPLIT;
            int s = ps % N_SPLIT;
            byte d = t[idx];
            for (int m = 0; m < N_MOVES; m++) {
                int j = (invPerm[p * N_MOVES + m] * N_SPLIT + invSplit[s * N_MOVES + m]) * 2 + (1 - ml);
                if (t[j] == -1) {
                    t[j] = (byte) (d + 1);
                    queue[tail++] = j;
                }
            }
        }
        return t;
    }

    private static int heuristic(int cp, int ep, int ml) {
        int a = cornerPrune[(cp * N_SPLIT + SPLIT_OF_PERM[ep]) * 2 + ml];
        int b = edgePrune[(ep * N_SPLIT + SPLIT_OF_PERM[cp]) * 2 + ml];
        return a < 0 || b < 0 ? -1 : Math.max(a, b);
    }

    /** Para cada posição k (entre as dadas), para onde vai a peça que lá estava. */
    private static int[] positionMap(State before, State after, int[] slots) {
        int[] map = new int[8];
        for (int k = 0; k < 8; k++) {
            int piece = before.p[slots[k]];
            for (int j = 0; j < 8; j++) {
                if (after.p[slots[j]] == piece) {
                    map[k] = j;
                }
            }
        }
        return map;
    }

    private static int cornerIndex(State s) {
        byte[] a = new byte[8];
        for (int k = 0; k < 8; k++) {
            int piece = s.p[CORNER_SLOTS[k]];
            a[k] = (byte) (piece < 8 ? piece : piece - 4);
        }
        return CubieCube.permToIndex(a, 0, 8);
    }

    private static int edgeIndex(State s) {
        byte[] a = new byte[8];
        for (int k = 0; k < 8; k++) {
            int piece = s.p[EDGE_SLOTS[k]];
            a[k] = (byte) (piece < 8 ? piece - 4 : piece - 8);
        }
        return CubieCube.permToIndex(a, 0, 8);
    }

    private final int[] path = new int[64];

    private boolean phase2(int cp, int ep, int ml, int togo, int depth) {
        if (togo == 0) {
            if (ml != 0) {
                return false;
            }
            long key = (long) cp << 32 | ep;
            for (long t : TARGETS) {
                if (t == key) {
                    return true;
                }
            }
            return false;
        }
        for (int m = 0; m < N_MOVES; m++) {
            if (m == 0 && depth > 0) {
                continue; // (0,0) / logo a seguir a "/" desfaz-se
            }
            int ncp = cornerMove[cp * N_MOVES + m];
            int nep = edgeMove[ep * N_MOVES + m];
            int nml = 1 - ml;
            int h = heuristic(ncp, nep, nml);
            if (h < 0 || h >= togo) {
                continue;
            }
            path[depth] = m;
            if (phase2(ncp, nep, nml, togo - 1, depth + 1)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------ solução completa

    /** Passo de uma solução: rodar (x, y) e depois, se slash, fazer "/". */
    record Step(int x, int y, boolean slash) {
    }

    /** Solução (lista de passos) que leva o estado ao resolvido. */
    List<Step> solve(State start, Random rnd, int attempts) {
        // Cada tentativa escolhe outro caminho na fase 1; cerca de metade chega com a paridade errada.
        List<Step> best = null;
        for (int a = 0; a < 20 * attempts && (best == null || a < attempts); a++) {
            // Se as primeiras tentativas falham (paridade), começa com 1 ou 2 movimentos ao acaso.
            int detours = a < 4 ? 0 : a < 12 ? 1 : 2;
            List<Step> sol = attempt(start, rnd, best == null ? Integer.MAX_VALUE : slashes(best), detours);
            if (sol != null && (best == null || slashes(sol) < slashes(best))) {
                best = sol;
            }
        }
        return best;
    }

    private List<Step> attempt(State start, Random rnd, int bestSoFar, int detours) {
        List<Step> steps = new ArrayList<>();
        State s = start.copy();
        for (int i = 0; i < detours; i++) {
            List<int[]> options = new ArrayList<>();
            for (int x = 0; x < 12; x++) {
                for (int y = 0; y < 12; y++) {
                    State t = s.copy();
                    t.turn(x, y);
                    if (t.canSlash()) {
                        options.add(new int[]{x, y});
                    }
                }
            }
            int[] pick = options.get(rnd.nextInt(options.size()));
            s.turn(pick[0], pick[1]);
            s.slash();
            steps.add(new Step(pick[0], pick[1], true));
        }
        int d = shapeDistance(s);
        if (d < 0) {
            return null;
        }
        // Fase 1: descida aleatória pela tabela de formas.
        while (d > 0) {
            List<int[]> options = new ArrayList<>();
            for (int x = 0; x < 12; x++) {
                for (int y = 0; y < 12; y++) {
                    State t = s.copy();
                    t.turn(x, y);
                    if (!t.canSlash()) {
                        continue;
                    }
                    t.slash();
                    if (shapeDistance(t) == d - 1) {
                        options.add(new int[]{x, y});
                    }
                }
            }
            int[] pick = options.get(rnd.nextInt(options.size()));
            s.turn(pick[0], pick[1]);
            s.slash();
            steps.add(new Step(pick[0], pick[1], true));
            d--;
        }
        if (steps.size() >= bestSoFar) {
            return null;
        }
        // Alinhamento para a fase 2.
        int ax = -1;
        int ay = -1;
        for (int x = 0; x < 12 && ax < 0; x++) {
            if (rotatedMask(s.p, 0, x) == TOP_MASK) {
                ax = x;
            }
        }
        for (int y = 0; y < 12 && ay < 0; y++) {
            if (rotatedMask(s.p, 12, -y) == BOT_MASK) {
                ay = y;
            }
        }
        s.turn(ax, ay);
        int cp = cornerIndex(s);
        int ep = edgeIndex(s);
        int ml = s.middle ? 1 : 0;
        // Paridade: na forma de cubo, (paridade das esquinas) ⊕ (paridade das arestas) não muda.
        if ((parity(cp) ^ parity(ep)) != TARGET_PARITY_DIFF) {
            return null;
        }
        int h = heuristic(cp, ep, ml);
        if (h < 0) {
            return null;
        }
        int limit = bestSoFar == Integer.MAX_VALUE ? 40 : bestSoFar - steps.size() - 1;
        for (int depth = h; depth <= limit; depth++) {
            if (phase2(cp, ep, ml, depth, 0)) {
                State check = s.copy();
                int px = ax;
                int py = ay;
                for (int i = 0; i < depth; i++) {
                    int m = path[i];
                    steps.add(new Step(px + moveX(m), py + moveY(m), true));
                    applyMove(check, m);
                    // A rotação (1,1) de normalização não se faz fisicamente: junta-se à seguinte.
                    px = m >= 16 ? 1 : 0;
                    py = m >= 16 ? 1 : 0;
                }
                // Rodar até ao resolvido (a menos de rotação múltipla de 3 já está no alvo).
                int[] fin = finalTurn(check);
                steps.add(new Step(px + fin[0], py + fin[1], false));
                return steps;
            }
        }
        return null;
    }

    private static final int TARGET_PARITY_DIFF = parity((int) (TARGETS[0] >>> 32)) ^ parity((int) (TARGETS[0] & 0xFFFFFFFFL));

    private static int parity(int permIndex) {
        byte[] a = new byte[8];
        CubieCube.indexToPerm(permIndex, a, 0, 8, 0);
        return CubieCube.parity(a);
    }

    private static int rotatedMask(int[] p, int off, int k) {
        return rotateMask(startMask(p, off), k);
    }

    private static int[] finalTurn(State s) {
        for (int x = 0; x < 12; x++) {
            for (int y = 0; y < 12; y++) {
                State t = s.copy();
                t.turn(x, y);
                if (t.isSolved()) {
                    return new int[]{x, y};
                }
            }
        }
        throw new IllegalStateException("Fase 2 não chegou ao resolvido");
    }

    private static int slashes(List<Step> steps) {
        int n = 0;
        for (Step s : steps) {
            if (s.slash()) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------ estado aleatório e scramble

    static State randomState(Random rnd) {
        while (true) {
            List<Integer> pieces = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                pieces.add(i);
            }
            java.util.Collections.shuffle(pieces, rnd);
            int[] slots = new int[24];
            int pos = 0;
            boolean ok = true;
            for (int piece : pieces) {
                int len = isCorner(piece) ? 2 : 1;
                if (pos < 12 && pos + len > 12) {
                    ok = false; // uma esquina ficaria entre as duas camadas
                    break;
                }
                for (int k = 0; k < len; k++) {
                    slots[pos++] = piece;
                }
            }
            if (!ok) {
                continue;
            }
            State s = new State();
            System.arraycopy(slots, 0, s.p, 0, 24);
            s.middle = rnd.nextBoolean();
            s.turn(rnd.nextInt(12), rnd.nextInt(12));
            if (shapeDistance(s) >= 0) {
                return s;
            }
        }
    }

    /** Scramble WCA de estado aleatório: o inverso da solução, no formato "(x,y) / ...". */
    /** Estado aleatório já em forma de cubo (esquinas e arestas baralhadas nas suas posições). */
    static State randomCubeShapeState(Random rnd) {
        List<Integer> corners = new ArrayList<>(List.of(0, 1, 2, 3, 8, 9, 10, 11));
        List<Integer> edges = new ArrayList<>(List.of(4, 5, 6, 7, 12, 13, 14, 15));
        java.util.Collections.shuffle(corners, rnd);
        java.util.Collections.shuffle(edges, rnd);
        State s = new State();
        int c = 0;
        int e = 0;
        for (int layer = 0; layer < 2; layer++) {
            for (int i = 0; i < 12; i += 3) {
                int corner = corners.get(c++);
                s.p[layer * 12 + i] = corner;
                s.p[layer * 12 + i + 1] = corner;
                s.p[layer * 12 + i + 2] = edges.get(e++);
            }
        }
        s.middle = rnd.nextBoolean();
        s.turn(3 * rnd.nextInt(4), 3 * rnd.nextInt(4));
        return s;
    }

    /** Scramble de treino: estado aleatório que já está em forma de cubo. */
    static String cubeShapeScramble(Random rnd) {
        Square1Solver solver = new Square1Solver();
        while (true) {
            State s = randomCubeShapeState(rnd);
            if (s.isSolved()) {
                continue;
            }
            List<Step> sol = solver.solve(s, rnd, 8);
            if (sol != null) {
                return format(invert(sol));
            }
        }
    }

    static String randomStateScramble(Random rnd) {
        Square1Solver solver = new Square1Solver();
        while (true) {
            State s = randomState(rnd);
            if (s.isSolved()) {
                continue;
            }
            List<Step> sol = solver.solve(s, rnd, 8);
            if (sol != null) {
                return format(invert(sol));
            }
        }
    }

    /** Inverte a solução e junta rotações seguidas; devolve [x, y, slash?] por passo. */
    private static List<int[]> invert(List<Step> sol) {
        // Sequência de átomos: rotações e barras.
        List<int[]> atoms = new ArrayList<>();
        for (Step st : sol) {
            atoms.add(new int[]{st.x(), st.y()});
            if (st.slash()) {
                atoms.add(null);
            }
        }
        List<int[]> inv = new ArrayList<>();
        for (int i = atoms.size() - 1; i >= 0; i--) {
            int[] a = atoms.get(i);
            inv.add(a == null ? null : new int[]{-a[0], -a[1]});
        }
        // Junta rotações consecutivas e remove "/ /" seguidas.
        List<int[]> merged = new ArrayList<>();
        for (int[] a : inv) {
            if (a == null) {
                if (!merged.isEmpty() && merged.get(merged.size() - 1) == null) {
                    merged.remove(merged.size() - 1);
                } else {
                    merged.add(null);
                }
            } else if (!merged.isEmpty() && merged.get(merged.size() - 1) != null) {
                int[] last = merged.get(merged.size() - 1);
                last[0] += a[0];
                last[1] += a[1];
            } else {
                merged.add(new int[]{a[0], a[1]});
            }
            // Uma rotação nula entre barras pode desaparecer e deixar "/ /".
            int n = merged.size();
            if (n >= 3 && merged.get(n - 1) == null && merged.get(n - 3) == null) {
                int[] mid = merged.get(n - 2);
                if (Math.floorMod(mid[0], 12) == 0 && Math.floorMod(mid[1], 12) == 0) {
                    merged.remove(n - 1);
                    merged.remove(n - 2);
                    merged.remove(n - 3);
                }
            }
        }
        return merged;
    }

    private static int norm(int v) {
        int m = Math.floorMod(v, 12);
        return m > 6 ? m - 12 : m;
    }

    private static String format(List<int[]> atoms) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < atoms.size(); i++) {
            int[] a = atoms.get(i);
            if (a == null) {
                if (i == 0 || atoms.get(i - 1) == null) {
                    // "/" sem rotação antes: escreve-se (0,0) para manter o formato
                    if (sb.length() > 0) {
                        sb.append(' ');
                    }
                    sb.append("(0,0)");
                }
                sb.append(" /");
                continue;
            }
            int x = norm(a[0]);
            int y = norm(a[1]);
            if (x == 0 && y == 0 && i == atoms.size() - 1) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append('(').append(x).append(',').append(y).append(')');
        }
        return sb.toString().trim();
    }
}
