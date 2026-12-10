package pt.cubinglf.puzzle;


import pt.cubinglf.I18n;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rubik's Clock. Cada lado tem 9 mostradores (0 = 12 horas), guardados como vistos desse lado,
 * por linhas: 0 1 2 / 3 4 5 / 6 7 8. Os mostradores dos cantos são partilhados com o outro lado
 * (espelhados e com sentido contrário).
 */
public final class Clock {

    private static final String[] FIRST = {"UR", "DR", "DL", "UL", "U", "R", "D", "L", "ALL"};
    private static final String[] SECOND = {"U", "R", "D", "L", "ALL"};
    private static final Pattern MOVE = Pattern.compile("(UR|DR|DL|UL|U|R|D|L|ALL)(\\d)([+-])");
    private static final int[] CORNERS = {0, 2, 6, 8};

    private int[] front = new int[9];
    private int[] back = new int[9];

    public int front(int i) {
        return front[i];
    }

    public int back(int i) {
        return back[i];
    }

    /** Mostradores rodados com os pinos indicados levantados (vistos de frente). */
    private static int[] dials(String pins) {
        boolean ul = false;
        boolean ur = false;
        boolean dl = false;
        boolean dr = false;
        switch (pins) {
            case "UR" -> ur = true;
            case "DR" -> dr = true;
            case "DL" -> dl = true;
            case "UL" -> ul = true;
            case "U" -> { ul = true; ur = true; }
            case "R" -> { ur = true; dr = true; }
            case "D" -> { dl = true; dr = true; }
            case "L" -> { ul = true; dl = true; }
            case "ALL" -> { ul = true; ur = true; dl = true; dr = true; }
            default -> throw new IllegalArgumentException(pins);
        }
        boolean[] on = new boolean[9];
        if (ul) mark(on, 0, 1, 3, 4);
        if (ur) mark(on, 1, 2, 4, 5);
        if (dl) mark(on, 3, 4, 6, 7);
        if (dr) mark(on, 4, 5, 7, 8);
        int count = 0;
        for (boolean b : on) {
            if (b) count++;
        }
        int[] out = new int[count];
        int k = 0;
        for (int i = 0; i < 9; i++) {
            if (on[i]) out[k++] = i;
        }
        return out;
    }

    private static void mark(boolean[] on, int... idx) {
        for (int i : idx) {
            on[i] = true;
        }
    }

    public void turn(String pins, int amount) {
        for (int i : dials(pins)) {
            front[i] = Math.floorMod(front[i] + amount, 12);
        }
        for (int c : CORNERS) {
            int mirror = c + 2 - 2 * (c % 3); // troca esquerda/direita
            back[mirror] = Math.floorMod(-front[c], 12);
        }
    }

    /** y2: vira o relógio, o lado de trás passa a ser a frente. */
    public void flip() {
        int[] t = front;
        front = back;
        back = t;
    }

    public static Clock fromScramble(String scramble) {
        Clock c = new Clock();
        for (String token : tokens(scramble)) {
            c.apply(token);
        }
        return c;
    }

    /** Movimentos de um scramble, pela ordem. */
    public static java.util.List<String> tokens(String scramble) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String token : scramble.trim().split("\\s+")) {
            if (!token.isEmpty()) {
                out.add(token);
            }
        }
        return out;
    }

    /** Movimento já interpretado: pinos levantados e quantidade (horas; + = horário visto de frente). */
    public record Move(String pins, int amount) {
    }

    /** Interpreta um movimento ("UR3+", "ALL2-"); devolve null para "y2". */
    public static Move parse(String token) {
        if (token.equals("y2")) {
            return null;
        }
        Matcher m = MOVE.matcher(token);
        if (!m.matches()) {
            throw new IllegalArgumentException(I18n.t("Movimento de Clock inválido: ") + token);
        }
        return new Move(m.group(1), Integer.parseInt(m.group(2)) * (m.group(3).equals("+") ? 1 : -1));
    }

    /** Aplica um movimento ou "y2". */
    public void apply(String token) {
        Move mv = parse(token);
        if (mv == null) {
            flip();
        } else {
            turn(mv.pins(), mv.amount());
        }
    }

    /** Mostradores da frente que rodam com estes pinos levantados (índices 0–8). */
    public static int[] turningDials(String pins) {
        return dials(pins);
    }

    public Clock copy() {
        Clock c = new Clock();
        c.front = front.clone();
        c.back = back.clone();
        return c;
    }

    /** Scramble WCA: cada roda recebe um valor aleatório de -5 a +6 (equivale a estado aleatório). */
    public static String randomScramble(Random rnd) {
        StringBuilder sb = new StringBuilder();
        for (String p : FIRST) {
            sb.append(p).append(amount(rnd)).append(' ');
        }
        sb.append("y2");
        for (String p : SECOND) {
            sb.append(' ').append(p).append(amount(rnd));
        }
        return sb.toString();
    }

    private static String amount(Random rnd) {
        int v = rnd.nextInt(12) - 5;
        return v >= 0 ? v + "+" : (-v) + "-";
    }
}
