package pt.cubinglf.puzzle;

import java.util.List;

import pt.cubinglf.model.Puzzle;

/**
 * Verificação de soluções de 3x3x3 Menos movimentos (FMC), como no regulamento WCA (artigo 12):
 * voltas de faces (R, U', F2...) e largas (Rw, Uw2...) contam 1 movimento; as rotações (x, y, z)
 * contam 0. As voltas de camadas do meio (M, E, S) não são permitidas. Máximo de 80 movimentos.
 * A solução pode ter comentários, grupos, comutadores e conjugados (ver {@link Alg}); conta-se a
 * expansão.
 */
public final class FewestMoves {

    public static final int MAX_MOVES = 80;
    public static final long TIME_LIMIT_MILLIS = 60 * 60_000L;

    private FewestMoves() {
    }

    /** Resultado da verificação. {@code error} não é null quando há um movimento inválido. */
    public record Check(int moves, boolean solves, String error) {

        /** Conta como resultado válido (resolve o cubo e não passa dos 80 movimentos). */
        public boolean valid() {
            return error == null && solves && moves <= MAX_MOVES && moves > 0;
        }
    }

    /** Conta os movimentos e verifica se a solução resolve o cubo baralhado com o scramble. */
    public static Check check(String scramble, String solution) {
        List<Alg.Move> moves;
        try {
            moves = Alg.parse(solution);
        } catch (IllegalArgumentException e) {
            return new Check(0, false, e.getMessage());
        }
        for (Alg.Move m : moves) {
            if (m.kind() == Alg.Kind.SLICE) {
                return new Check(0, false, "Voltas do meio não são permitidas no FMC: " + m);
            }
        }
        return new Check(Alg.count(moves, Alg.Metric.HTM), solves(Puzzle.CUBE_3, scramble, moves), null);
    }

    /** Verdadeiro se os movimentos resolvem o puzzle baralhado com o scramble. */
    public static boolean solves(Puzzle puzzle, String scramble, List<Alg.Move> moves) {
        StickerPuzzle model = PuzzleModels.get(puzzle);
        int[] state = model.applyScramble(model.solvedState(), scramble);
        state = model.applyScramble(state, Alg.toString(moves));
        return isSolved(model, state);
    }

    /** Resolvido em qualquer orientação: cada face com uma só cor (o estado guarda a cor de cada posição). */
    public static boolean isSolved(StickerPuzzle p, int[] state) {
        int[] colour = new int[p.faceCount()];
        java.util.Arrays.fill(colour, -1);
        for (int i = 0; i < state.length; i++) {
            int face = p.stickerFace(i);
            int c = state[i];
            if (colour[face] == -1) {
                colour[face] = c;
            } else if (colour[face] != c) {
                return false;
            }
        }
        return true;
    }
}
