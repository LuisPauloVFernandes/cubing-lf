package pt.cubinglf.puzzle;


import pt.cubinglf.I18n;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import pt.cubinglf.model.Puzzle;

/**
 * Reconstrução de um solve: a solução escrita depois de resolver, verificada com o scramble, com a
 * contagem de movimentos e o TPS (voltas por segundo). Nos cubos aceita a notação completa de
 * {@link Alg} (comutadores, fatias, comentários...); no Pyraminx, Skewb, Megaminx e FTO, os
 * movimentos da notação de cada puzzle separados por espaços (e comentários //).
 */
public final class Reconstruction {

    private Reconstruction() {
    }

    /**
     * Resultado. {@code moves} são os movimentos expandidos (prontos para o modelo), {@code count}
     * a contagem usada no TPS (STM nos cubos: rotações não contam), {@code counts} o texto com as
     * métricas, e {@code error} não é null se houver um movimento inválido.
     */
    public record Result(String moves, int count, String counts, boolean solves, String error) {

        /** Voltas por segundo para um tempo em milissegundos (0 se não houver tempo). */
        public double tps(long millis) {
            return millis <= 0 ? 0 : count * 1000.0 / millis;
        }
    }

    /** Puzzles com reconstrução: os que têm modelo de autocolantes (todos menos Square-1 e Clock). */
    public static boolean supports(Puzzle p) {
        return PuzzleModels.hasModel(p);
    }

    /** Verdadeiro para os cubos NxN (notação completa com fatias e comutadores). */
    public static boolean isCube(Puzzle p) {
        return switch (p.cubeCategory()) {
            case CUBE_2, CUBE_3, CUBE_4, CUBE_5, CUBE_6, CUBE_7 -> true;
            default -> false;
        };
    }

    public static Result check(Puzzle puzzle, String scramble, String solution) {
        StickerPuzzle model = PuzzleModels.get(puzzle);
        String moves;
        int count;
        String counts;
        try {
            if (isCube(puzzle)) {
                List<Alg.Move> list = Alg.parse(solution);
                moves = Alg.toString(list);
                count = Alg.count(list, Alg.Metric.STM);
                counts = Alg.counts(list);
            } else {
                List<String> tokens = tokens(solution);
                for (String t : tokens) {
                    try {
                        model.perm(t);
                    } catch (IllegalArgumentException e) {
                        throw new IllegalArgumentException(I18n.t("movimento desconhecido «") + t + "»");
                    }
                }
                moves = String.join(" ", tokens);
                count = tokens.size();
                counts = count + I18n.t(" movimentos");
            }
            int[] state = model.applyScramble(model.solvedState(), scramble);
            state = model.applyScramble(state, moves);
            return new Result(moves, count, counts, FewestMoves.isSolved(model, state), null);
        } catch (IllegalArgumentException e) {
            return new Result("", 0, "", false, e.getMessage());
        }
    }

    /** Movimentos separados por espaços, sem comentários. */
    static List<String> tokens(String text) {
        String t = text.replaceAll("/\\*(?s).*?\\*/", " ").replaceAll("//[^\\n]*", " ").replace('’', '\'');
        List<String> out = new ArrayList<>();
        for (String s : t.trim().split("\\s+")) {
            if (!s.isEmpty() && !s.equals(".")) {
                out.add(s);
            }
        }
        return out;
    }

    /** Texto curto para a lista e o histórico: "52 movimentos · 4.31 TPS". */
    public static String summary(Puzzle puzzle, String scramble, String solution, long millis) {
        Result r = check(puzzle, scramble, solution);
        if (r.error() != null) {
            return I18n.t("reconstrução com erro");
        }
        return r.count() + (isCube(puzzle) ? I18n.t(" STM") : I18n.t(" movimentos"))
                + String.format(Locale.ROOT, I18n.t(" · %.2f TPS"), r.tps(millis)) + (r.solves() ? "" : I18n.t(" · não resolve"));
    }
}
