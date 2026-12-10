package pt.cubinglf.scramble;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import pt.cubinglf.puzzle.StickerPuzzle;

/**
 * Solver ótimo por "encontro a meio caminho" para puzzles pequenos (2x2, Pyraminx, Skewb):
 * guarda todos os estados até {@code forwardDepth} movimentos do resolvido e procura a partir do
 * estado embaralhado até os encontrar. Serve para gerar scrambles de estado aleatório.
 */
final class MitmSolver {

    private final StickerPuzzle puzzle;
    private final String[] moves;
    private final int[][] perms;
    private final char[] axis;
    private final boolean[] ignored;
    private final int forwardDepth;
    private final Map<String, Integer> table = new HashMap<>();

    private int bestLength;
    private int[] bestPrefix;
    private int[] bestLeaf;

    /**
     * @param ignored autocolantes ignorados na comparação (ex.: pontas do Pyraminx), ou null
     */
    MitmSolver(StickerPuzzle puzzle, String[] moves, boolean[] ignored, int forwardDepth) {
        this.puzzle = puzzle;
        this.moves = moves;
        this.ignored = ignored != null ? ignored : new boolean[puzzle.size()];
        this.forwardDepth = forwardDepth;
        perms = new int[moves.length][];
        axis = new char[moves.length];
        for (int i = 0; i < moves.length; i++) {
            perms[i] = puzzle.perm(moves[i]);
            axis[i] = Character.toUpperCase(moves[i].charAt(0));
        }
        List<int[]> frontier = new ArrayList<>();
        int[] solved = puzzle.solvedState();
        frontier.add(solved);
        table.put(key(solved), 0);
        for (int d = 1; d <= forwardDepth; d++) {
            List<int[]> next = new ArrayList<>();
            for (int[] s : frontier) {
                for (int m = 0; m < moves.length; m++) {
                    int[] t = apply(s, m);
                    if (table.putIfAbsent(key(t), d) == null) {
                        next.add(t);
                    }
                }
            }
            frontier = next;
        }
    }

    private int[] apply(int[] s, int m) {
        int[] p = perms[m];
        int[] r = new int[s.length];
        for (int i = 0; i < s.length; i++) {
            r[p[i]] = s[i];
        }
        return r;
    }

    private String key(int[] s) {
        StringBuilder sb = new StringBuilder(s.length);
        for (int i = 0; i < s.length; i++) {
            if (!ignored[i]) {
                sb.append((char) ('a' + s[i]));
            }
        }
        return sb.toString();
    }

    /** Solução ótima (lista de movimentos) para o estado dado. */
    synchronized List<String> solve(int[] state) {
        bestLength = Integer.MAX_VALUE;
        for (int d = 0; ; d++) {
            dfs(state, 0, d, -1, new int[d]);
            if (bestLength <= d + forwardDepth) {
                break;
            }
        }
        List<String> out = new ArrayList<>();
        for (int m : bestPrefix) {
            out.add(moves[m]);
        }
        int[] s = bestLeaf;
        int dist = table.get(key(s));
        while (dist > 0) {
            for (int m = 0; m < moves.length; m++) {
                int[] t = apply(s, m);
                Integer td = table.get(key(t));
                if (td != null && td == dist - 1) {
                    out.add(moves[m]);
                    s = t;
                    dist--;
                    break;
                }
            }
        }
        return out;
    }

    private void dfs(int[] s, int depth, int limit, int lastMove, int[] path) {
        if (depth == limit) {
            Integer t = table.get(key(s));
            if (t != null && depth + t < bestLength) {
                bestLength = depth + t;
                bestPrefix = path.clone();
                bestLeaf = s;
            }
            return;
        }
        for (int m = 0; m < moves.length; m++) {
            if (lastMove >= 0 && axis[m] == axis[lastMove]) {
                continue;
            }
            path[depth] = m;
            dfs(apply(s, m), depth + 1, limit, m, path);
        }
    }

    /**
     * Scramble de estado aleatório: passeio aleatório longo até um estado, que é resolvido de forma
     * ótima; o scramble é o inverso da solução. Estados mais curtos do que {@code minLength} são rejeitados.
     */
    synchronized String randomStateScramble(Random rnd, int minLength) {
        while (true) {
            int[] s = puzzle.solvedState();
            for (int i = 0; i < 300; i++) {
                s = apply(s, rnd.nextInt(moves.length));
            }
            List<String> sol = solve(s);
            if (sol.size() >= minLength) {
                StringBuilder sb = new StringBuilder();
                for (int i = sol.size() - 1; i >= 0; i--) {
                    if (sb.length() > 0) {
                        sb.append(' ');
                    }
                    sb.append(invert(sol.get(i)));
                }
                return sb.toString();
            }
        }
    }

    static String invert(String move) {
        if (move.endsWith("'")) {
            return move.substring(0, move.length() - 1);
        }
        if (move.endsWith("2")) {
            return move;
        }
        return move + "'";
    }
}
