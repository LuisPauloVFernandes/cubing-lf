package pt.cubinglf.model;

import java.util.Locale;

/** Formatação de tempos (centésimos truncados, como na WCA). */
public final class TimeFormat {

    /** Valor que indica "sem dados" (por exemplo, ainda não há 5 solves para um ao5). */
    public static final long NO_VALUE = -1;

    private TimeFormat() {
    }

    public static String format(long millis) {
        if (millis == NO_VALUE) {
            return "-";
        }
        if (millis == Solve.DNF_VALUE) {
            return "DNF";
        }
        long cs = millis / 10;
        long minutes = cs / 6000;
        long seconds = (cs / 100) % 60;
        long hundredths = cs % 100;
        if (minutes > 0) {
            return String.format(Locale.ROOT, "%d:%02d.%02d", minutes, seconds, hundredths);
        }
        return String.format(Locale.ROOT, "%d.%02d", seconds, hundredths);
    }

    /**
     * Lê um tempo escrito à mão: "12.34", "12,34", "1:02.34" ou só algarismos ("1234" = 12.34,
     * "10234" = 1:02.34). Devolve milissegundos, ou {@link #NO_VALUE} se o texto não for válido.
     */
    public static long parse(String text) {
        String t = text.trim().replace(',', '.');
        if (t.matches("\\d{1,7}")) {
            String padded = "0".repeat(Math.max(0, 5 - t.length())) + t;
            int len = padded.length();
            long cs = Long.parseLong(padded.substring(len - 2));
            long sec = Long.parseLong(padded.substring(len - 4, len - 2));
            long min = Long.parseLong(padded.substring(0, len - 4));
            long ms = ((min * 60 + sec) * 100 + cs) * 10;
            return sec >= 60 || ms == 0 ? NO_VALUE : ms;
        }
        var m = java.util.regex.Pattern.compile("(?:(\\d+):)?(\\d+)(?:\\.(\\d{1,3}))?").matcher(t);
        if (!m.matches()) {
            return NO_VALUE;
        }
        long min = m.group(1) == null ? 0 : Long.parseLong(m.group(1));
        long sec = Long.parseLong(m.group(2));
        if (m.group(1) != null && sec >= 60) {
            return NO_VALUE;
        }
        String frac = m.group(3) == null ? "0" : (m.group(3) + "00").substring(0, 3);
        long ms = (min * 60 + sec) * 1000 + Long.parseLong(frac);
        return ms > 0 ? ms : NO_VALUE;
    }

    /**
     * Formata um valor de estatística (ver {@link Solve#effectiveMillis()}) conforme a modalidade:
     * tempo, movimentos no FMC ("28" ou a média "28.33") ou pontos e tempo no Multi-cegas.
     */
    public static String format(Puzzle puzzle, long value) {
        if (value == NO_VALUE || value == Solve.DNF_VALUE || puzzle == null) {
            return format(value);
        }
        if (puzzle.isFewestMoves()) {
            return moves(value);
        }
        if (puzzle.isMultiBlind()) {
            long points = 1000 - value / Solve.MBLD_POINT;
            return points + " pts " + seconds(value % Solve.MBLD_POINT);
        }
        return format(value);
    }

    /** Movimentos do FMC: inteiros ("28") ou médias com duas casas ("28.33"). */
    public static String moves(long thousandths) {
        if (thousandths % 1000 == 0) {
            return String.valueOf(thousandths / 1000);
        }
        return String.format(Locale.ROOT, "%.2f", Math.round(thousandths / 10.0) / 100.0);
    }

    /** Tempo em segundos inteiros, como no Multi-cegas: "58:23" ou "1:00:00". */
    public static String seconds(long millis) {
        long s = millis / 1000;
        if (s >= 3600) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
        }
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    /**
     * Formata um solve mostrando a penalização: "12.34", "14.34+" ou "DNF(12.34)". No FMC, os
     * movimentos ("28" ou "DNF"); no Multi-cegas, "9/10 58:23" ou "DNF(3/6 45:12)".
     */
    public static String format(Solve solve) {
        if (solve.puzzle().isFewestMoves()) {
            return solve.penalty() == Penalty.DNF ? "DNF" : String.valueOf(solve.moves());
        }
        if (solve.puzzle().isMultiBlind()) {
            Solve.MultiResult r = solve.multiResult();
            long t = solve.timeMillis() + (solve.penalty() == Penalty.PLUS_TWO ? 2000 : 0);
            String text = (r == null ? "?" : r.toString()) + " " + seconds(t);
            return solve.isDnf() ? "DNF(" + text + ")" : text;
        }
        return switch (solve.penalty()) {
            case NONE -> format(solve.timeMillis());
            case PLUS_TWO -> format(solve.timeMillis() + 2000) + "+";
            case DNF -> "DNF(" + format(solve.timeMillis()) + ")";
        };
    }
}
