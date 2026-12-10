package pt.cubinglf.puzzle;


import pt.cubinglf.I18n;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Algoritmos de cubo em notação SiGN/WCA (ideia do alg.cubing.net, escrita de raiz):
 * <ul>
 *   <li>movimentos: R, R', R2, R3, Rw, 3Rw, r, 2R (camada interior), M, E, S, x, y, z;</li>
 *   <li>grupos e repetições {@code (R U R' U')3}, comutadores {@code [R, U]} = R U R' U',
 *       conjugados {@code [R: U]} = R U R', e as inversas com {@code '} depois do grupo;</li>
 *   <li>comentários {@code // até ao fim da linha} e {@code /* ... *}{@code /}; o ponto (pausa) é ignorado.</li>
 * </ul>
 * Lê para uma lista simples de movimentos e transforma: inverter, espelhar, simplificar e contar
 * nas métricas HTM (a da WCA), QTM, STM e ETM.
 */
public final class Alg {

    private Alg() {
    }

    /** Eixos: 0 = x (R/L/M), 1 = y (U/D/E), 2 = z (F/B/S). */
    private static final String AXIS = "RLMrlxUDEudyFBSfbz";

    /** Tipo de movimento, para as métricas. */
    public enum Kind { OUTER, SLICE, ROTATION }

    /** Um movimento: {@code family} é o nome sem quantidade (R, Rw, 3Rw, r, 2R, M, x...). */
    public record Move(String family, int amount) {

        /** Quantidade normalizada: 1, 2 ou -1 (0 = não mexe). */
        public int normalized() {
            int a = Math.floorMod(amount, 4);
            return a == 3 ? -1 : a;
        }

        public Move inverse() {
            return new Move(family, -amount);
        }

        public int axis() {
            return AXIS.indexOf(base()) / 6;
        }

        /** Letra da face, fatia ou rotação (R, r, M, x...). */
        public char base() {
            for (int i = 0; i < family.length(); i++) {
                if (Character.isLetter(family.charAt(i)) && family.charAt(i) != 'w') {
                    return family.charAt(i);
                }
            }
            return '?';
        }

        public Kind kind() {
            char b = base();
            if (b == 'x' || b == 'y' || b == 'z') {
                return Kind.ROTATION;
            }
            boolean innerSlice = Character.isDigit(family.charAt(0)) && !family.endsWith("w");
            return b == 'M' || b == 'E' || b == 'S' || innerSlice ? Kind.SLICE : Kind.OUTER;
        }

        @Override
        public String toString() {
            int a = normalized();
            return family + (a == 2 ? "2" : a == -1 ? "'" : "");
        }
    }

    // ------------------------------------------------------------------ leitura

    private static final Pattern MOVE =
            Pattern.compile("(\\d+[URFDLB]w|[URFDLB]w|\\d+[URFDLB]|[URFDLB]|[urfdlb]|[MES]|[xyz])(\\d*)('?)");

    /** Lê um algoritmo e expande grupos, comutadores e conjugados. Lança exceção com a posição do erro. */
    public static List<Move> parse(String text) {
        Parser p = new Parser(text.replace('’', '\'').replace('´', '\'').replace('′', '\''));
        List<Move> out = p.sequence();
        p.skip();
        if (p.pos < p.s.length()) {
            throw p.error(I18n.t("símbolo inesperado «") + p.s.charAt(p.pos) + "»");
        }
        return out;
    }

    /** Verdadeiro se o texto se lê sem erros. */
    public static boolean isValid(String text) {
        try {
            parse(text);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static final class Parser {
        final String s;
        int pos;

        Parser(String s) {
            this.s = s;
        }

        IllegalArgumentException error(String msg) {
            return new IllegalArgumentException(I18n.t("Posição ") + (pos + 1) + ": " + msg);
        }

        void skip() {
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (Character.isWhitespace(c) || c == '.') {
                    pos++;
                } else if (s.startsWith("//", pos)) {
                    while (pos < s.length() && s.charAt(pos) != '\n') {
                        pos++;
                    }
                } else if (s.startsWith("/*", pos)) {
                    int end = s.indexOf("*/", pos + 2);
                    if (end < 0) {
                        throw error(I18n.t("comentário /* sem */"));
                    }
                    pos = end + 2;
                } else {
                    return;
                }
            }
        }

        List<Move> sequence() {
            List<Move> out = new ArrayList<>();
            while (true) {
                skip();
                if (pos >= s.length()) {
                    return out;
                }
                char c = s.charAt(pos);
                if (c == ')' || c == ']' || c == ',' || c == ':') {
                    return out;
                }
                if (c == '(') {
                    pos++;
                    List<Move> inner = sequence();
                    expect(')');
                    out.addAll(repeat(inner));
                } else if (c == '[') {
                    pos++;
                    List<Move> a = sequence();
                    skip();
                    if (pos >= s.length() || (s.charAt(pos) != ',' && s.charAt(pos) != ':')) {
                        throw error(I18n.t("falta «,» (comutador) ou «:» (conjugado)"));
                    }
                    boolean commutator = s.charAt(pos) == ',';
                    pos++;
                    List<Move> b = sequence();
                    expect(']');
                    List<Move> r = new ArrayList<>(a);
                    r.addAll(b);
                    r.addAll(invert(a));
                    if (commutator) {
                        r.addAll(invert(b));
                    }
                    out.addAll(repeat(r));
                } else {
                    Matcher m = MOVE.matcher(s).region(pos, s.length());
                    if (!m.lookingAt()) {
                        throw error(I18n.t("movimento desconhecido «") + word() + "»");
                    }
                    int amount = m.group(2).isEmpty() ? 1 : Integer.parseInt(m.group(2));
                    out.add(new Move(m.group(1), m.group(3).isEmpty() ? amount : -amount));
                    pos = m.end();
                    if (pos < s.length() && Character.isLetterOrDigit(s.charAt(pos))) {
                        throw error(I18n.t("movimento desconhecido «") + word() + "»");
                    }
                }
            }
        }

        private String word() {
            int start = pos;
            while (start > 0 && Character.isLetterOrDigit(s.charAt(start - 1))) {
                start--;
            }
            int end = pos;
            while (end < s.length() && !Character.isWhitespace(s.charAt(end)) && "()[],:".indexOf(s.charAt(end)) < 0) {
                end++;
            }
            return s.substring(start, Math.max(end, start + 1));
        }

        private void expect(char c) {
            skip();
            if (pos >= s.length() || s.charAt(pos) != c) {
                throw error(I18n.t("falta «") + c + "»");
            }
            pos++;
        }

        /** Repetição e inversa depois de um grupo: (…)3, (…)', (…)2'. */
        private List<Move> repeat(List<Move> group) {
            int start = pos;
            while (pos < s.length() && Character.isDigit(s.charAt(pos))) {
                pos++;
            }
            int times = pos > start ? Integer.parseInt(s.substring(start, pos)) : 1;
            boolean prime = pos < s.length() && s.charAt(pos) == '\'';
            if (prime) {
                pos++;
            }
            List<Move> one = prime ? invert(group) : group;
            List<Move> out = new ArrayList<>();
            for (int i = 0; i < times; i++) {
                out.addAll(one);
            }
            return out;
        }
    }

    // ------------------------------------------------------------------ transformações

    public static String toString(List<Move> moves) {
        StringBuilder sb = new StringBuilder();
        for (Move m : moves) {
            if (m.normalized() == 0) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(m);
        }
        return sb.toString();
    }

    public static List<Move> invert(List<Move> moves) {
        List<Move> out = new ArrayList<>();
        for (Move m : moves) {
            out.add(m.inverse());
        }
        Collections.reverse(out);
        return out;
    }

    /**
     * Simplifica: junta movimentos seguidos da mesma camada (R R → R2, R R' → nada), também quando
     * há entre eles movimentos do mesmo eixo, que comutam (R L R' → L).
     */
    public static List<Move> simplify(List<Move> moves) {
        List<Move> out = new ArrayList<>();
        for (Move m : moves) {
            if (m.normalized() == 0) {
                continue;
            }
            boolean merged = false;
            for (int i = out.size() - 1; i >= 0 && out.get(i).axis() == m.axis(); i--) {
                if (out.get(i).family().equals(m.family())) {
                    Move sum = new Move(m.family(), out.get(i).normalized() + m.normalized());
                    if (sum.normalized() == 0) {
                        out.remove(i);
                    } else {
                        out.set(i, new Move(m.family(), sum.normalized()));
                    }
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                out.add(new Move(m.family(), m.normalized()));
            }
        }
        return out;
    }

    /** Espelha no plano M (troca direita e esquerda): R → L', U → U', x → x. */
    public static List<Move> mirrorM(List<Move> moves) {
        return mirror(moves, 0, "RL");
    }

    /** Espelha no plano S (troca frente e trás): F → B', U → U', z → z. */
    public static List<Move> mirrorS(List<Move> moves) {
        return mirror(moves, 2, "FB");
    }

    private static List<Move> mirror(List<Move> moves, int axis, String swap) {
        List<Move> out = new ArrayList<>();
        for (Move m : moves) {
            String f = m.family();
            int amount = m.amount();
            if (m.axis() == axis) {
                // No eixo do espelho as rotações e a fatia do meio ficam iguais; as faces trocam de lado.
                char b = m.base();
                int i = swap.indexOf(Character.toUpperCase(b));
                if (i >= 0) {
                    char other = swap.charAt(1 - i);
                    f = f.replace(b, Character.isLowerCase(b) ? Character.toLowerCase(other) : other);
                    amount = -amount;
                }
            } else {
                amount = -amount;
            }
            out.add(new Move(f, amount));
        }
        return out;
    }

    // ------------------------------------------------------------------ métricas

    /** Métricas de contagem, como no alg.cubing.net. */
    public enum Metric {
        /** Face/largas 1, fatias 2, rotações 0 (a contagem da WCA no FMC). */
        HTM,
        /** Como HTM mas os meios-giros contam 2. */
        QTM,
        /** Todas as voltas contam 1 (fatias incluídas), rotações 0. */
        STM,
        /** Tudo conta 1, rotações incluídas. */
        ETM
    }

    public static int count(List<Move> moves, Metric metric) {
        int total = 0;
        for (Move m : moves) {
            int a = m.normalized();
            if (a == 0) {
                continue;
            }
            int quarters = Math.abs(a);
            total += switch (m.kind()) {
                case ROTATION -> metric == Metric.ETM ? 1 : 0;
                case SLICE -> switch (metric) {
                    case HTM -> 2;
                    case QTM -> 2 * quarters;
                    default -> 1;
                };
                case OUTER -> metric == Metric.QTM ? quarters : 1;
            };
        }
        return total;
    }

    /** As quatro contagens numa linha: "28 HTM · 34 QTM · 28 STM · 30 ETM". */
    public static String counts(List<Move> moves) {
        return count(moves, Metric.HTM) + I18n.t(" HTM · ") + count(moves, Metric.QTM) + I18n.t(" QTM · ")
                + count(moves, Metric.STM) + I18n.t(" STM · ") + count(moves, Metric.ETM) + I18n.t(" ETM");
    }
}
