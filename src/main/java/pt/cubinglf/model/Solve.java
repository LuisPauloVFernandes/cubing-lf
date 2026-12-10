package pt.cubinglf.model;

/**
 * Um solve registado.
 *
 * @param puzzle      puzzle (modalidade) resolvido
 * @param timestamp   momento em que terminou (epoch millis)
 * @param timeMillis  tempo medido, sem penalização; no FMC, o número de movimentos × 1000 (assim as
 *                    médias dão as décimas de movimento, como a média de 3 da WCA)
 * @param penalty     penalização aplicada
 * @param scramble    embaralhamento usado (no Multi-cegas, um por linha)
 * @param session     número da sessão (1, 2, ...) dentro do puzzle
 * @param comment     comentário livre (vazio se não houver)
 * @param mode        código do modo de treino ("" = scramble oficial), ver {@link TrainingMode}
 * @param cube        id do cubo da coleção usado ("" se não foi indicado)
 * @param detail      FMC: a solução escrita; Multi-cegas: "resolvidos/tentados" (ex.: "9/10")
 */
public record Solve(Puzzle puzzle, long timestamp, long timeMillis, Penalty penalty, String scramble,
        int session, String comment, String mode, String cube, String detail) {

    /** Valor usado para representar DNF nas comparações (pior que qualquer tempo). */
    public static final long DNF_VALUE = Long.MAX_VALUE;

    /** Multi-cegas: cada ponto vale este valor na ordenação (mais pontos = melhor, depois menos tempo). */
    public static final long MBLD_POINT = 10_000_000_000L;
    private static final int MBLD_MAX_POINTS = 1000;

    public Solve {
        scramble = scramble == null ? "" : scramble;
        comment = comment == null ? "" : comment;
        mode = mode == null ? "" : mode;
        cube = cube == null ? "" : cube;
        detail = detail == null ? "" : detail;
        session = Math.max(1, session);
    }

    public Solve(Puzzle puzzle, long timestamp, long timeMillis, Penalty penalty, String scramble,
            int session, String comment, String mode, String cube) {
        this(puzzle, timestamp, timeMillis, penalty, scramble, session, comment, mode, cube, "");
    }

    /** Solve na sessão 1 e sem comentário. */
    public Solve(Puzzle puzzle, long timestamp, long timeMillis, Penalty penalty, String scramble) {
        this(puzzle, timestamp, timeMillis, penalty, scramble, 1, "", "", "", "");
    }

    /**
     * Valor para comparar e calcular médias: o tempo com +2 somado, ou {@link #DNF_VALUE} se for DNF.
     * No FMC são os movimentos × 1000. No Multi-cegas junta os pontos e o tempo num só número
     * (menor = melhor): {@code (1000 − pontos) × MBLD_POINT + tempo}.
     */
    public long effectiveMillis() {
        long t = switch (penalty) {
            case NONE -> timeMillis;
            case PLUS_TWO -> timeMillis + 2000;
            case DNF -> DNF_VALUE;
        };
        if (t == DNF_VALUE || !puzzle.isMultiBlind()) {
            return t;
        }
        MultiResult r = multiResult();
        return r == null || r.isDnf() ? DNF_VALUE : (MBLD_MAX_POINTS - r.points()) * MBLD_POINT + t;
    }

    /** DNF marcado à mão ou, no Multi-cegas, um resultado que a WCA conta como DNF. */
    public boolean isDnf() {
        return effectiveMillis() == DNF_VALUE;
    }

    /** Resultado do Multi-cegas, ou null se o solve não for de Multi-cegas. */
    public MultiResult multiResult() {
        return puzzle.isMultiBlind() ? MultiResult.parse(detail) : null;
    }

    /** Movimentos da solução do FMC. */
    public int moves() {
        return (int) (timeMillis / 1000);
    }

    public Solve withPenalty(Penalty newPenalty) {
        return new Solve(puzzle, timestamp, timeMillis, newPenalty, scramble, session, comment, mode, cube, detail);
    }

    public Solve withComment(String newComment) {
        return new Solve(puzzle, timestamp, timeMillis, penalty, scramble, session, newComment, mode, cube, detail);
    }

    public Solve withDetail(String newDetail) {
        return new Solve(puzzle, timestamp, timeMillis, penalty, scramble, session, comment, mode, cube, newDetail);
    }

    /** Reconstrução escrita (a solução do solve), nas modalidades em que o detalhe é isso. */
    public String reconstruction() {
        return puzzle.isMultiBlind() || puzzle.isFewestMoves() ? "" : detail;
    }

    public TrainingMode trainingMode() {
        return TrainingMode.fromCode(mode);
    }

    public Solve withSession(int newSession) {
        return new Solve(puzzle, timestamp, timeMillis, penalty, scramble, newSession, comment, mode, cube, detail);
    }

    /**
     * Resultado de Multi-cegas (regulamento WCA 9f12c / H1): pontos = resolvidos − não resolvidos.
     * É DNF com menos de 2 cubos resolvidos ou com pontos negativos.
     */
    public record MultiResult(int solved, int attempted) {

        public int points() {
            return solved - (attempted - solved);
        }

        public boolean isDnf() {
            return solved < 2 || points() < 0;
        }

        /** Tempo máximo da tentativa: 10 minutos por cubo, até 60 minutos. */
        public static long timeLimitMillis(int attempted) {
            return Math.min(attempted, 6) * 600_000L;
        }

        public static MultiResult parse(String text) {
            if (text == null) {
                return null;
            }
            var m = java.util.regex.Pattern.compile("\\s*(\\d+)\\s*/\\s*(\\d+)\\s*").matcher(text);
            if (!m.matches()) {
                return null;
            }
            int s = Integer.parseInt(m.group(1));
            int a = Integer.parseInt(m.group(2));
            return a >= 2 && s <= a && a <= 999 ? new MultiResult(s, a) : null;
        }

        @Override
        public String toString() {
            return solved + "/" + attempted;
        }
    }
}
