package pt.cubinglf.puzzle;


import pt.cubinglf.I18n;
import java.util.Arrays;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Square-1. Cada camada tem 12 posições de 30°, numeradas no sentido horário (visto de cima)
 * a partir da linha de corte. As posições 0–5 formam a metade direita, que roda com "/".
 *
 * <p>Cada posição guarda: peça, cor lateral desse segmento e cor de topo (0 = cima, 1 = baixo).
 * Uma esquina ocupa duas posições, uma aresta uma.
 */
public final class Square1 {

    /** Lados: 0 = trás, 1 = direita, 2 = frente, 3 = esquerda. */
    public static final int BACK = 0;
    public static final int RIGHT = 1;
    public static final int FRONT = 2;
    public static final int LEFT = 3;

    private static final Pattern MOVE = Pattern.compile("\\(\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*\\)");

    private final int[] topPiece = new int[12];
    private final int[] topSide = new int[12];
    private final int[] topColor = new int[12];
    private final int[] botPiece = new int[12];
    private final int[] botSide = new int[12];
    private final int[] botColor = new int[12];
    private boolean middleFlipped;

    public Square1() {
        // Padrão resolvido: esquina, esquina, aresta, ... a partir da linha de corte.
        int[] piece = {0, 0, 4, 1, 1, 5, 2, 2, 6, 3, 3, 7};
        int[] side = {BACK, RIGHT, RIGHT, RIGHT, FRONT, FRONT, FRONT, LEFT, LEFT, LEFT, BACK, BACK};
        for (int i = 0; i < 12; i++) {
            topPiece[i] = piece[i];
            botPiece[i] = piece[i] + 8;
            topSide[i] = side[i];
            botSide[i] = side[i];
            topColor[i] = 0;
            botColor[i] = 1;
        }
    }

    public static boolean isCorner(int piece) {
        return piece % 8 < 4;
    }

    public int topPiece(int slot) {
        return topPiece[slot];
    }

    public int topSide(int slot) {
        return topSide[slot];
    }

    public int topColor(int slot) {
        return topColor[slot];
    }

    public int bottomPiece(int slot) {
        return botPiece[slot];
    }

    public int bottomSide(int slot) {
        return botSide[slot];
    }

    public int bottomColor(int slot) {
        return botColor[slot];
    }

    public boolean middleFlipped() {
        return middleFlipped;
    }

    /** Roda a camada de cima x posições (horário visto de cima) e a de baixo y (horário visto de baixo). */
    public void turn(int x, int y) {
        rotate(topPiece, x);
        rotate(topSide, x);
        rotate(topColor, x);
        rotate(botPiece, -y);
        rotate(botSide, -y);
        rotate(botColor, -y);
    }

    private static void rotate(int[] a, int k) {
        int[] old = a.clone();
        for (int s = 0; s < 12; s++) {
            a[Math.floorMod(s + k, 12)] = old[s];
        }
    }

    public boolean canSlash() {
        return topPiece[11] != topPiece[0] && topPiece[5] != topPiece[6]
                && botPiece[11] != botPiece[0] && botPiece[5] != botPiece[6];
    }

    /** "/": a metade direita roda 180°; a posição k de cima troca com a posição 5-k de baixo. */
    public void slash() {
        if (!canSlash()) {
            throw new IllegalStateException(I18n.t("Camadas desalinhadas: não é possível fazer /"));
        }
        for (int k = 0; k < 6; k++) {
            int j = 5 - k;
            swap(topPiece, botPiece, k, j);
            swap(topSide, botSide, k, j);
            swap(topColor, botColor, k, j);
        }
        middleFlipped = !middleFlipped;
    }

    private static void swap(int[] a, int[] b, int i, int j) {
        int t = a[i];
        a[i] = b[j];
        b[j] = t;
    }

    /** Um passo do scramble: "/" ou uma volta (cima, baixo). */
    public record Step(boolean slash, int top, int bottom) {
    }

    /** Aplica um passo. */
    public void apply(Step step) {
        if (step.slash()) {
            slash();
        } else {
            turn(step.top(), step.bottom());
        }
    }

    /** Aplica um scramble no formato WCA: "(1,0) / (-3,3) / ...". */
    public static Square1 fromScramble(String scramble) {
        Square1 sq = new Square1();
        for (Step step : steps(scramble)) {
            sq.apply(step);
        }
        return sq;
    }

    /** Passos de um scramble no formato WCA. */
    public static java.util.List<Step> steps(String scramble) {
        java.util.List<Step> out = new java.util.ArrayList<>();
        int pos = 0;
        String s = scramble.trim();
        Matcher m = MOVE.matcher(s);
        while (pos < s.length()) {
            char c = s.charAt(pos);
            if (Character.isWhitespace(c)) {
                pos++;
            } else if (c == '/') {
                out.add(new Step(true, 0, 0));
                pos++;
            } else if (m.find(pos) && m.start() == pos) {
                out.add(new Step(false, Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))));
                pos = m.end();
            } else {
                throw new IllegalArgumentException(I18n.t("Scramble de Square-1 inválido: ") + scramble);
            }
        }
        return out;
    }

    /** Scramble por movimentos aleatórios com o número de "/" indicado. */
    public static String randomScramble(Random rnd, int slashes) {
        Square1 sq = new Square1();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < slashes; i++) {
            int x;
            int y;
            Square1 trial;
            do {
                x = rnd.nextInt(12) - 5;
                y = rnd.nextInt(12) - 5;
                trial = sq.copy();
                trial.turn(x, y);
            } while ((x == 0 && y == 0 && i > 0) || !trial.canSlash());
            sq = trial;
            sq.slash();
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append('(').append(x).append(',').append(y).append(") /");
        }
        return sb.toString();
    }

    public Square1 copy() {
        Square1 c = new Square1();
        System.arraycopy(topPiece, 0, c.topPiece, 0, 12);
        System.arraycopy(topSide, 0, c.topSide, 0, 12);
        System.arraycopy(topColor, 0, c.topColor, 0, 12);
        System.arraycopy(botPiece, 0, c.botPiece, 0, 12);
        System.arraycopy(botSide, 0, c.botSide, 0, 12);
        System.arraycopy(botColor, 0, c.botColor, 0, 12);
        c.middleFlipped = middleFlipped;
        return c;
    }

    public boolean isSolved() {
        return Arrays.equals(topPiece, new Square1().topPiece) && Arrays.equals(botPiece, new Square1().botPiece)
                && !middleFlipped;
    }
}
