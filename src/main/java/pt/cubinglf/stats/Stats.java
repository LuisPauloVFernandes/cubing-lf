package pt.cubinglf.stats;

import java.util.List;

import pt.cubinglf.model.Solve;
import pt.cubinglf.model.TimeFormat;

/**
 * Estatísticas no estilo WCA. Todas as listas estão em ordem cronológica.
 * Devolvem {@link TimeFormat#NO_VALUE} quando não há solves suficientes
 * e {@link Solve#DNF_VALUE} quando o resultado é DNF.
 */
public final class Stats {

    private Stats() {
    }

    /** Melhor single. */
    public static long best(List<Solve> solves) {
        if (solves.isEmpty()) {
            return TimeFormat.NO_VALUE;
        }
        return solves.stream().mapToLong(Solve::effectiveMillis).min().getAsLong();
    }

    /**
     * Média aparada de uma janela: retira 5% (arredondado para cima) dos melhores e dos piores.
     * ao5 e ao12 retiram 1 de cada lado; ao100 retira 5. DNFs contam como piores;
     * se houver mais DNFs do que os retirados, a média é DNF.
     */
    public static long average(List<Solve> window) {
        int n = window.size();
        if (n < 3) {
            return TimeFormat.NO_VALUE;
        }
        int trim = (int) Math.ceil(n * 0.05);
        long[] values = window.stream().mapToLong(Solve::effectiveMillis).sorted().toArray();
        long dnfs = window.stream().filter(Solve::isDnf).count();
        if (dnfs > trim) {
            return Solve.DNF_VALUE;
        }
        long sum = 0;
        for (int i = trim; i < n - trim; i++) {
            sum += values[i];
        }
        return roundToHundredths(sum, n - 2 * trim);
    }

    /** Média simples (ex.: mo3). Qualquer DNF torna a média DNF. */
    public static long mean(List<Solve> window) {
        if (window.isEmpty()) {
            return TimeFormat.NO_VALUE;
        }
        long sum = 0;
        for (Solve s : window) {
            if (s.isDnf()) {
                return Solve.DNF_VALUE;
            }
            sum += s.effectiveMillis();
        }
        return roundToHundredths(sum, window.size());
    }

    /** Média de todos os solves, ignorando DNFs. */
    public static long sessionMean(List<Solve> solves) {
        List<Solve> valid = solves.stream().filter(s -> !s.isDnf()).toList();
        return mean(valid);
    }

    /** Média (ou mo3, se n == 3) dos últimos n solves. */
    public static long current(List<Solve> solves, int n) {
        if (solves.size() < n) {
            return TimeFormat.NO_VALUE;
        }
        return of(solves.subList(solves.size() - n, solves.size()), n);
    }

    /** Melhor média de n solves consecutivos. */
    public static long bestOf(List<Solve> solves, int n) {
        if (solves.size() < n) {
            return TimeFormat.NO_VALUE;
        }
        long best = Solve.DNF_VALUE;
        for (int i = 0; i + n <= solves.size(); i++) {
            best = Math.min(best, of(solves.subList(i, i + n), n));
        }
        return best;
    }

    /** Pior single (DNF se houver algum). */
    public static long worst(List<Solve> solves) {
        if (solves.isEmpty()) {
            return TimeFormat.NO_VALUE;
        }
        return solves.stream().mapToLong(Solve::effectiveMillis).max().getAsLong();
    }

    /** Mediana de todos os solves (DNFs contam como os piores). */
    public static long median(List<Solve> solves) {
        if (solves.isEmpty()) {
            return TimeFormat.NO_VALUE;
        }
        long[] v = solves.stream().mapToLong(Solve::effectiveMillis).sorted().toArray();
        int n = v.length;
        if (n % 2 == 1) {
            return v[n / 2];
        }
        if (v[n / 2] == Solve.DNF_VALUE) {
            return Solve.DNF_VALUE;
        }
        return (v[n / 2 - 1] + v[n / 2]) / 2;
    }

    /** Desvio padrão dos solves válidos (sem DNFs). */
    public static long standardDeviation(List<Solve> solves) {
        long[] v = solves.stream().filter(s -> !s.isDnf()).mapToLong(Solve::effectiveMillis).toArray();
        if (v.length < 2) {
            return TimeFormat.NO_VALUE;
        }
        double mean = java.util.Arrays.stream(v).average().orElse(0);
        double sq = java.util.Arrays.stream(v).mapToDouble(x -> (x - mean) * (x - mean)).sum();
        return Math.round(Math.sqrt(sq / (v.length - 1)));
    }

    /**
     * Valor da média de n que termina em cada solve (mo3 para n == 3, aparada nos outros casos).
     * As posições sem solves suficientes ficam com {@link TimeFormat#NO_VALUE}.
     */
    public static long[] rolling(List<Solve> solves, int n) {
        long[] out = new long[solves.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = i + 1 < n ? TimeFormat.NO_VALUE : of(solves.subList(i + 1 - n, i + 1), n);
        }
        return out;
    }

    /** Um novo recorde pessoal: o nome da estatística ("single", "ao5"...) e o novo valor. */
    public record Record(String name, long value) {
    }

    /**
     * Recordes batidos pelo último solve de {@code solves}: compara o melhor de cada estatística
     * com e sem esse solve. Só conta quando já havia um valor anterior (o primeiro não é recorde).
     */
    public static List<Record> newRecords(List<Solve> solves, int... averages) {
        List<Record> out = new java.util.ArrayList<>();
        if (solves.size() < 2) {
            return out;
        }
        List<Solve> before = solves.subList(0, solves.size() - 1);
        long last = solves.get(solves.size() - 1).effectiveMillis();
        long prevBest = best(before);
        if (last < prevBest) {
            out.add(new Record("single", last));
        }
        for (int n : averages) {
            if (before.size() < n) {
                continue;
            }
            long prev = bestOf(before, n);
            long now = current(solves, n);
            if (now < prev) {
                out.add(new Record(n == 3 ? "mo3" : "ao" + n, now));
            }
        }
        return out;
    }

    private static long of(List<Solve> window, int n) {
        return n == 3 ? mean(window) : average(window);
    }

    private static long roundToHundredths(long sum, int count) {
        return Math.round(sum / (count * 10.0)) * 10;
    }
}
