package pt.cubinglf.puzzle;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import pt.cubinglf.puzzle.StickerPuzzle.Face;
import pt.cubinglf.puzzle.StickerPuzzle.Hinge;
import pt.cubinglf.puzzle.StickerPuzzle.Plane;
import pt.cubinglf.puzzle.StickerPuzzle.Turn;

/** Definições geométricas dos puzzles (esquema de cores WCA). */
public final class StickerPuzzles {

    public static final int WHITE = 0xFFFFFF;
    public static final int YELLOW = 0xFFD500;
    public static final int GREEN = 0x00B341;
    public static final int BLUE = 0x0050EF;
    public static final int RED = 0xE8112D;
    public static final int ORANGE = 0xFF8A00;

    private static final Vec3 X = new Vec3(1, 0, 0);
    private static final Vec3 Y = new Vec3(0, 1, 0);
    private static final Vec3 Z = new Vec3(0, 0, 1);
    private static final double QUARTER = Math.PI / 2;
    private static final double THIRD = 2 * Math.PI / 3;

    private StickerPuzzles() {
    }

    /** Esquemas de cores dos cubos NxN (U, R, F, D, L, B). */
    public enum CubeScheme {
        /** Ocidental (BOY), o da WCA: branco em cima, verde à frente, amarelo em baixo. */
        WESTERN("Ocidental (padrão WCA)", WHITE, RED, GREEN, YELLOW, ORANGE, BLUE),
        /** Japonês: o azul fica em frente do branco e o amarelo atrás. */
        JAPANESE("Japonês (azul oposto ao branco)", WHITE, RED, GREEN, BLUE, ORANGE, YELLOW);

        private final String label;
        private final int[] colours;

        CubeScheme(String label, int... colours) {
            this.label = label;
            this.colours = colours;
        }

        public String label() {
            return label;
        }
    }

    private static volatile CubeScheme scheme = CubeScheme.WESTERN;

    /** Muda as cores dos cubos (os modelos já criados têm de ser refeitos: {@link PuzzleModels#clear()}). */
    public static void setCubeScheme(CubeScheme s) {
        scheme = s == null ? CubeScheme.WESTERN : s;
    }

    private static List<Face> cubeFaces(double half) {
        int[] c = scheme.colours;
        return List.of(
                new Face("U", Y, half, Z.scale(-1), c[0]),
                new Face("R", X, half, Y, c[1]),
                new Face("F", Z, half, Y, c[2]),
                new Face("D", Y.scale(-1), half, Z, c[3]),
                new Face("L", X.scale(-1), half, Y, c[4]),
                new Face("B", Z.scale(-1), half, Y, c[5]));
    }

    /** Planificação em cruz: U em cima, L F R B em linha, D em baixo. */
    private static List<Hinge> cubeNet() {
        return List.of(new Hinge(2, -1), new Hinge(0, 2), new Hinge(1, 2), new Hinge(3, 2),
                new Hinge(4, 2), new Hinge(5, 1));
    }

    private static final Pattern CUBE_MOVE = Pattern.compile("(\\d*)([URFDLB])(w?)(['2]?)");

    /** Cubo NxN com notação WCA (R, Rw, 3Rw, R', R2...). */
    public static StickerPuzzle cube(int n) {
        double half = n / 2.0;
        List<Face> faces = cubeFaces(half);
        List<Plane> cuts = new ArrayList<>();
        for (Vec3 axis : List.of(X, Y, Z)) {
            for (int k = 1; k < n; k++) {
                cuts.add(new Plane(axis, half - k));
            }
        }
        return new StickerPuzzle(faces, cuts, cubeNet(), token -> {
            int rot = token.isEmpty() ? -1 : "xyz".indexOf(token.charAt(0));
            if (rot >= 0 && token.length() <= 2) { // rotação do cubo inteiro: x como R, y como U, z como F
                Vec3 axis = faces.get(new int[] {1, 0, 2}[rot]).normal();
                return List.of(new Turn(axis, -half - 1e-9, angle(token.substring(1), QUARTER)));
            }
            int slice = token.isEmpty() ? -1 : "MES".indexOf(token.charAt(0));
            if (slice >= 0 && token.length() <= 2) { // camada do meio: M como L, E como D, S como F
                if (n % 2 == 0) {
                    return null;
                }
                Vec3 axis = faces.get(new int[] {4, 3, 2}[slice]).normal();
                return List.of(layer(axis, half, (n + 1) / 2, angle(token.substring(1), QUARTER)));
            }
            Matcher lower = Pattern.compile("([urfdlb])(['2]?)").matcher(token);
            if (lower.matches()) { // r = Rw (duas camadas)
                Vec3 axis = faces.get("urfdlb".indexOf(lower.group(1))).normal();
                return n < 3 ? null : List.of(new Turn(axis, half - 2 - 1e-9, angle(lower.group(2), QUARTER)));
            }
            Matcher m = CUBE_MOVE.matcher(token);
            if (!m.matches()) {
                return null;
            }
            boolean wide = !m.group(3).isEmpty();
            int depth = !m.group(1).isEmpty() ? Integer.parseInt(m.group(1)) : wide ? 2 : 1;
            if (depth < 1 || depth >= n + 1) {
                return null;
            }
            Vec3 axis = faces.get("URFDLB".indexOf(m.group(2))).normal();
            if (!wide && depth > 1) { // 2R = só a segunda camada (notação SiGN)
                return List.of(layer(axis, half, depth, angle(m.group(4), QUARTER)));
            }
            return List.of(new Turn(axis, half - depth - 1e-9, angle(m.group(4), QUARTER)));
        });
    }

    /** Só a camada número {@code depth} a contar da face (1 = a própria face). */
    private static Turn layer(Vec3 axis, double half, int depth, double angle) {
        return new Turn(axis, half - depth + 1e-9, angle, half - depth + 1 + 1e-9);
    }

    private static double angle(String suffix, double unit) {
        return switch (suffix) {
            case "'" -> unit;
            case "2" -> -2 * unit;
            default -> -unit;
        };
    }

    /** Pyraminx: U L R B (duas camadas) e u l r b (pontas). */
    public static StickerPuzzle pyraminx() {
        double s = Math.sqrt(2.0 / 3);
        double t = Math.sqrt(2) / 3;
        Vec3 vu = new Vec3(0, 1, 0);
        Vec3 vl = new Vec3(-s, -1.0 / 3, t);
        Vec3 vr = new Vec3(s, -1.0 / 3, t);
        Vec3 vb = new Vec3(0, -1.0 / 3, -2 * t);
        List<Face> faces = List.of(
                new Face("F", vb.scale(-1), 1.0 / 3, Y, GREEN),
                new Face("L", vr.scale(-1), 1.0 / 3, Y, RED),
                new Face("R", vl.scale(-1), 1.0 / 3, Y, BLUE),
                new Face("D", vu.scale(-1), 1.0 / 3, Z, YELLOW));
        List<Plane> cuts = new ArrayList<>();
        for (Vec3 v : List.of(vu, vl, vr, vb)) {
            cuts.add(new Plane(v, 5.0 / 9));
            cuts.add(new Plane(v, 1.0 / 9));
        }
        List<Hinge> net = List.of(new Hinge(0, -1), new Hinge(1, 0), new Hinge(2, 0), new Hinge(3, 0));
        return new StickerPuzzle(faces, cuts, net, token -> {
            if (!token.matches("[ULRBulrb]'?")) {
                return null;
            }
            char c = token.charAt(0);
            Vec3 axis = switch (Character.toUpperCase(c)) {
                case 'U' -> vu;
                case 'L' -> vl;
                case 'R' -> vr;
                default -> vb;
            };
            double threshold = Character.isUpperCase(c) ? 1.0 / 9 : 5.0 / 9;
            return List.of(new Turn(axis, threshold, token.endsWith("'") ? THIRD : -THIRD));
        });
    }

    /** Skewb com notação WCA: R (canto DRB), U (UBL), L (DFL), B (DBL). */
    public static StickerPuzzle skewb() {
        List<Face> faces = cubeFaces(1);
        List<Plane> cuts = List.of(
                new Plane(new Vec3(1, 1, 1), 0), new Plane(new Vec3(1, 1, -1), 0),
                new Plane(new Vec3(1, -1, 1), 0), new Plane(new Vec3(-1, 1, 1), 0));
        return new StickerPuzzle(faces, cuts, cubeNet(), token -> {
            if (!token.matches("[RULB]'?")) {
                return null;
            }
            Vec3 axis = switch (token.charAt(0)) {
                case 'R' -> new Vec3(1, -1, -1);
                case 'U' -> new Vec3(-1, 1, -1);
                case 'L' -> new Vec3(-1, -1, 1);
                default -> new Vec3(-1, -1, -1);
            };
            return List.of(new Turn(axis, 0, token.endsWith("'") ? THIRD : -THIRD));
        });
    }

    /**
     * FTO (Face-Turning Octahedron) com a notação e as cores do csTimer: U, R, L, F em cima/frente e
     * os opostos D, BL, BR, B; cada movimento roda 120° no sentido horário visto de fora da face
     * ({@code '} = anti-horário). Faces a distância 1 do centro; cortes a ±1/3 em cada eixo, o que dá
     * 9 autocolantes por face.
     */
    public static StickerPuzzle fto() {
        double s6 = Math.sqrt(6) / 3;
        double s2 = Math.sqrt(2) / 3;
        Vec3 u = new Vec3(0, 1, 0);
        Vec3 r = new Vec3(s6, 1.0 / 3, s2);
        Vec3 l = new Vec3(-s6, 1.0 / 3, s2);
        Vec3 f = new Vec3(0, -1.0 / 3, Math.sqrt(8) / 3);
        String[] names = {"U", "R", "L", "F", "D", "BL", "BR", "B"};
        Vec3[] normals = {u, r, l, f, u.scale(-1), r.scale(-1), l.scale(-1), f.scale(-1)};
        int[] colors = {WHITE, RED, 0x8E3FBF, GREEN, YELLOW, ORANGE, 0xB4B4B4, BLUE};
        List<Face> faces = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            // "Cima" de cada face na planificação: não é usado (a planificação é por projeção).
            Vec3 hint = Math.abs(normals[i].y()) > 0.9 ? Z : Y;
            faces.add(new Face(names[i], normals[i], 1, hint, colors[i]));
        }
        List<Plane> cuts = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            cuts.add(new Plane(normals[i], 1.0 / 3));
            cuts.add(new Plane(normals[i], -1.0 / 3));
        }
        StickerPuzzle p = new StickerPuzzle(faces, cuts, List.of(), token -> {
            if (!token.matches("(U|R|L|F|D|BL|BR|B)'?")) {
                return null;
            }
            String name = token.replace("'", "");
            int idx = java.util.Arrays.asList(names).indexOf(name);
            return List.of(new Turn(normals[idx], 1.0 / 3, token.endsWith("'") ? THIRD : -THIRD));
        });
        // Como no csTimer: à esquerda as faces à volta do vértice U-R-L-F (U em cima, F em baixo),
        // à direita as do vértice oposto (B em cima, D em baixo).
        Vec3 vertex = u.add(r).add(l).add(f);
        p.projectNet(List.of(new int[] {0, 1, 2, 3}, new int[] {4, 5, 6, 7}),
                List.of(vertex, vertex.scale(-1)), List.of(u, f.scale(-1)));
        return p;
    }

    /** Megaminx com notação Pochmann (R++, R--, D++, D--, U, U'). */
    public static StickerPuzzle megaminx() {
        double cos = 1 / Math.sqrt(5);
        double sin = 2 / Math.sqrt(5);
        String[] names = {"U", "F", "R", "BR", "BL", "L", "D", "DR", "DBR", "B", "DBL", "DL"};
        // Esquema WCA: U branco, F verde, R vermelho, BR azul, BL amarelo, L roxo, D cinzento,
        // dR amarelo-claro, DBR rosa, B verde-claro, DBL laranja, dL azul-claro.
        int[] colors = {WHITE, 0x0A9A3C, RED, 0x0B4FA0, YELLOW, 0x8C6FC7,
                0x6B6B6B, 0xFFEB8A, 0xFFB6C1, 0x34B521, ORANGE, 0x1A8FCC};
        List<Face> faces = new ArrayList<>();
        faces.add(new Face("U", Y, 1, Z.scale(-1), colors[0]));
        for (int i = 0; i < 5; i++) {
            double a = Math.toRadians(72 * i);
            faces.add(new Face(names[1 + i], new Vec3(sin * Math.sin(a), cos, sin * Math.cos(a)), 1, Y, colors[1 + i]));
        }
        faces.add(new Face("D", Y.scale(-1), 1, Z, colors[6]));
        for (int i = 0; i < 5; i++) {
            double a = Math.toRadians(36 + 72 * i);
            faces.add(new Face(names[7 + i], new Vec3(sin * Math.sin(a), -cos, sin * Math.cos(a)), 1, Y, colors[7 + i]));
        }
        double cut = 0.75;
        List<Plane> cuts = new ArrayList<>();
        for (Face f : faces) {
            cuts.add(new Plane(f.normal(), cut));
        }
        // Planificação WCA: flor de F (U, R, dR, dL, L) e flor de B (BR, BL, DBL, D, DBR).
        List<Hinge> net = List.of(
                new Hinge(1, -1), new Hinge(0, 1), new Hinge(2, 1), new Hinge(5, 1), new Hinge(7, 1), new Hinge(11, 1),
                new Hinge(9, -1), new Hinge(3, 9), new Hinge(4, 9), new Hinge(8, 9), new Hinge(10, 9), new Hinge(6, 9));
        Vec3 up = faces.get(0).normal();
        Vec3 down = faces.get(6).normal();
        Vec3 dbr = faces.get(8).normal();
        double fifth = 2 * Math.PI / 5;
        return new StickerPuzzle(faces, cuts, net, token -> switch (token) {
            case "R++" -> List.of(new Turn(dbr, -cut, -2 * fifth));
            case "R--" -> List.of(new Turn(dbr, -cut, 2 * fifth));
            case "D++" -> List.of(new Turn(down, -cut, -2 * fifth));
            case "D--" -> List.of(new Turn(down, -cut, 2 * fifth));
            case "U" -> List.of(new Turn(up, cut, -fifth));
            case "U'" -> List.of(new Turn(up, cut, fifth));
            default -> null;
        });
    }
}
