package pt.cubinglf.puzzle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Puzzle de rotação descrito pela geometria: faces (planos), planos de corte e movimentos
 * (rotação em torno de um eixo de todos os autocolantes acima de um limiar).
 *
 * <p>Os autocolantes são obtidos recortando cada face pelos planos de corte; as permutações dos
 * movimentos são calculadas rodando o centro de cada autocolante. A planificação é feita
 * "desdobrando" faces adjacentes em torno da aresta comum.
 */
public final class StickerPuzzle {

    /** Face: plano {@code normal · p = distance}; {@code upHint} define o "cima" na planificação. */
    public record Face(String name, Vec3 normal, double distance, Vec3 upHint, int rgb) {
    }

    /** Plano de corte {@code normal · p = offset}. */
    public record Plane(Vec3 normal, double offset) {
    }

    /**
     * Roda os autocolantes com {@code threshold < centro · eixo < upper} pelo ângulo dado (radianos).
     * Sem {@code upper}, roda tudo acima do limiar (uma face, uma volta larga ou o puzzle inteiro);
     * com {@code upper}, só uma fatia (ex.: M, ou a camada interior 2R).
     */
    public record Turn(Vec3 axis, double threshold, double angle, double upper) {

        public Turn(Vec3 axis, double threshold, double angle) {
            this(axis, threshold, angle, Double.POSITIVE_INFINITY);
        }

        /** Verdadeiro se um ponto com esta projeção no eixo roda. */
        public boolean contains(double projection) {
            return projection > threshold && projection < upper;
        }
    }

    /** Desdobramento: a face {@code face} é colada à face {@code parent} (-1 = raiz de um grupo). */
    public record Hinge(int face, int parent) {
    }

    private static final class Sticker {
        final int face;
        final Vec3 center;
        final double u;
        final double v;
        final List<Vec3> poly;
        double[] netX;
        double[] netY;

        Sticker(int face, Vec3 center, double u, double v, List<Vec3> poly) {
            this.face = face;
            this.center = center;
            this.u = u;
            this.v = v;
            this.poly = poly;
        }
    }

    private final List<Face> faces;
    private final List<Sticker> stickers = new ArrayList<>();
    private final Function<String, List<Turn>> parser;
    private final Map<String, int[]> cache = new ConcurrentHashMap<>();
    private final List<List<Vec3>> facePolys = new ArrayList<>();
    private final Vec3[] origins;
    private final Vec3[] rights;
    private final Vec3[] ups;
    private double minX = Double.MAX_VALUE;
    private double minY = Double.MAX_VALUE;
    private double maxX = -Double.MAX_VALUE;
    private double maxY = -Double.MAX_VALUE;

    public StickerPuzzle(List<Face> faces, List<Plane> cuts, List<Hinge> unfold,
                         Function<String, List<Turn>> parser) {
        this.faces = List.copyOf(faces);
        this.parser = parser;
        int nf = faces.size();
        origins = new Vec3[nf];
        rights = new Vec3[nf];
        ups = new Vec3[nf];
        for (int f = 0; f < nf; f++) {
            buildFace(f, cuts);
        }
        unfold(unfold);
    }

    private void buildFace(int fi, List<Plane> cuts) {
        Face f = faces.get(fi);
        Vec3 n = f.normal().normalize();
        Vec3 up = f.upHint().sub(n.scale(f.upHint().dot(n))).normalize();
        Vec3 right = up.cross(n);
        Vec3 o = n.scale(f.distance());
        origins[fi] = o;
        rights[fi] = right;
        ups[fi] = up;

        List<double[]> poly = Poly2.square(100);
        for (int gi = 0; gi < faces.size(); gi++) {
            if (gi == fi) {
                continue;
            }
            Face g = faces.get(gi);
            Vec3 ng = g.normal().normalize();
            double a = right.dot(ng);
            double b = up.dot(ng);
            if (Math.hypot(a, b) < 1e-9) {
                continue;
            }
            poly = Poly2.clip(poly, a, b, g.distance() - o.dot(ng));
        }
        facePolys.add(to3d(poly, o, right, up));

        List<List<double[]>> cells = new ArrayList<>();
        cells.add(poly);
        for (Plane cut : cuts) {
            Vec3 k = cut.normal().normalize();
            double a = right.dot(k);
            double b = up.dot(k);
            if (Math.hypot(a, b) < 1e-9) {
                continue;
            }
            double c = cut.offset() - o.dot(k);
            List<List<double[]>> next = new ArrayList<>();
            for (List<double[]> cell : cells) {
                for (List<double[]> part : List.of(Poly2.clip(cell, a, b, c), Poly2.clip(cell, -a, -b, -c))) {
                    if (part.size() >= 3 && Poly2.area(part) > 1e-7) {
                        next.add(part);
                    }
                }
            }
            cells = next;
        }
        for (List<double[]> cell : cells) {
            double[] c2 = Poly2.centroid(cell);
            Vec3 center = o.add(right.scale(c2[0])).add(up.scale(c2[1]));
            stickers.add(new Sticker(fi, center, c2[0], c2[1], to3d(cell, o, right, up)));
        }
    }

    private static List<Vec3> to3d(List<double[]> poly, Vec3 o, Vec3 right, Vec3 up) {
        List<Vec3> out = new ArrayList<>(poly.size());
        for (double[] p : poly) {
            out.add(o.add(right.scale(p[0])).add(up.scale(p[1])));
        }
        return out;
    }

    // ------------------------------------------------------------ planificação

    /** Transformação afim p -> R·p + t (R guardada por colunas). */
    private record Affine(Vec3 c0, Vec3 c1, Vec3 c2, Vec3 t) {
        static final Affine IDENTITY = new Affine(new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1), new Vec3(0, 0, 0));

        Vec3 linear(Vec3 p) {
            return c0.scale(p.x()).add(c1.scale(p.y())).add(c2.scale(p.z()));
        }

        Vec3 apply(Vec3 p) {
            return linear(p).add(t);
        }

        /** this ∘ inner */
        Affine compose(Affine inner) {
            return new Affine(linear(inner.c0), linear(inner.c1), linear(inner.c2), apply(inner.t));
        }

        static Affine rotationAbout(Vec3 point, Vec3 k, double angle) {
            Vec3 c0 = new Vec3(1, 0, 0).rotate(k, angle);
            Vec3 c1 = new Vec3(0, 1, 0).rotate(k, angle);
            Vec3 c2 = new Vec3(0, 0, 1).rotate(k, angle);
            Affine r = new Affine(c0, c1, c2, new Vec3(0, 0, 0));
            return new Affine(c0, c1, c2, point.sub(r.linear(point)));
        }
    }

    private void unfold(List<Hinge> hinges) {
        int nf = faces.size();
        Affine[] tf = new Affine[nf];
        int[] root = new int[nf];
        List<Integer> roots = new ArrayList<>();
        for (Hinge h : hinges) {
            if (h.parent() < 0) {
                tf[h.face()] = Affine.IDENTITY;
                root[h.face()] = h.face();
                roots.add(h.face());
                continue;
            }
            int c = h.face();
            int p = h.parent();
            Vec3[] edge = sharedEdge(facePolys.get(c), facePolys.get(p));
            Vec3 k = edge[1].sub(edge[0]).normalize();
            Vec3 nc = faces.get(c).normal().normalize();
            Vec3 np = faces.get(p).normal().normalize();
            double ang = Math.acos(Math.max(-1, Math.min(1, nc.dot(np))));
            if (nc.rotate(k, ang).sub(np).length() > 1e-6) {
                ang = -ang;
            }
            tf[c] = tf[p].compose(Affine.rotationAbout(edge[0], k, ang));
            root[c] = root[p];
        }

        double offset = 0;
        for (int r : roots) {
            double gMinX = Double.MAX_VALUE;
            double gMaxX = -Double.MAX_VALUE;
            double gMinY = Double.MAX_VALUE;
            double gMaxY = -Double.MAX_VALUE;
            List<Sticker> group = new ArrayList<>();
            for (Sticker s : stickers) {
                if (tf[s.face] == null || root[s.face] != r) {
                    continue;
                }
                group.add(s);
                s.netX = new double[s.poly.size()];
                s.netY = new double[s.poly.size()];
                for (int i = 0; i < s.poly.size(); i++) {
                    Vec3 q = tf[s.face].apply(s.poly.get(i)).sub(origins[r]);
                    s.netX[i] = q.dot(rights[r]);
                    s.netY[i] = q.dot(ups[r]);
                    gMinX = Math.min(gMinX, s.netX[i]);
                    gMaxX = Math.max(gMaxX, s.netX[i]);
                    gMinY = Math.min(gMinY, s.netY[i]);
                    gMaxY = Math.max(gMaxY, s.netY[i]);
                }
            }
            double dx = (offset == 0 ? 0 : offset + 0.12 * (gMaxX - gMinX)) - gMinX;
            double dy = -(gMinY + gMaxY) / 2;
            for (Sticker s : group) {
                for (int i = 0; i < s.netX.length; i++) {
                    s.netX[i] += dx;
                    s.netY[i] += dy;
                    minX = Math.min(minX, s.netX[i]);
                    maxX = Math.max(maxX, s.netX[i]);
                    minY = Math.min(minY, s.netY[i]);
                    maxY = Math.max(maxY, s.netY[i]);
                }
            }
            offset = maxX;
        }
    }

    /**
     * Planificação por projeção (em vez de desdobrar): cada grupo de faces é visto de fora, na
     * direção {@code views[i]} (do centro para o observador), com {@code ups[i]} para cima. Os grupos
     * ficam lado a lado. Serve para o FTO, desenhado como no csTimer: as 4 faces à volta de um vértice
     * formam um quadrado.
     */
    public void projectNet(List<int[]> groups, List<Vec3> views, List<Vec3> ups) {
        minX = Double.MAX_VALUE;
        minY = Double.MAX_VALUE;
        maxX = -Double.MAX_VALUE;
        maxY = -Double.MAX_VALUE;
        double offset = 0;
        for (int gi = 0; gi < groups.size(); gi++) {
            Vec3 v = views.get(gi).normalize();
            Vec3 up = ups.get(gi).sub(v.scale(ups.get(gi).dot(v))).normalize();
            Vec3 right = up.cross(v);
            List<Sticker> group = new ArrayList<>();
            double gMinX = Double.MAX_VALUE;
            double gMaxX = -Double.MAX_VALUE;
            double gMinY = Double.MAX_VALUE;
            double gMaxY = -Double.MAX_VALUE;
            for (Sticker s : stickers) {
                boolean in = false;
                for (int f : groups.get(gi)) {
                    in |= s.face == f;
                }
                if (!in) {
                    continue;
                }
                group.add(s);
                s.netX = new double[s.poly.size()];
                s.netY = new double[s.poly.size()];
                for (int i = 0; i < s.poly.size(); i++) {
                    s.netX[i] = s.poly.get(i).dot(right);
                    s.netY[i] = s.poly.get(i).dot(up);
                    gMinX = Math.min(gMinX, s.netX[i]);
                    gMaxX = Math.max(gMaxX, s.netX[i]);
                    gMinY = Math.min(gMinY, s.netY[i]);
                    gMaxY = Math.max(gMaxY, s.netY[i]);
                }
            }
            double dx = (gi == 0 ? 0 : offset + 0.15 * (gMaxX - gMinX)) - gMinX;
            double dy = -(gMinY + gMaxY) / 2;
            for (Sticker s : group) {
                for (int i = 0; i < s.netX.length; i++) {
                    s.netX[i] += dx;
                    s.netY[i] += dy;
                    minX = Math.min(minX, s.netX[i]);
                    maxX = Math.max(maxX, s.netX[i]);
                    minY = Math.min(minY, s.netY[i]);
                    maxY = Math.max(maxY, s.netY[i]);
                }
            }
            offset = maxX;
        }
    }

    private static Vec3[] sharedEdge(List<Vec3> a, List<Vec3> b) {
        List<Vec3> common = new ArrayList<>();
        for (Vec3 p : a) {
            for (Vec3 q : b) {
                if (p.sub(q).length() < 1e-6) {
                    common.add(p);
                    break;
                }
            }
        }
        if (common.size() != 2) {
            throw new IllegalStateException("Faces sem aresta comum");
        }
        return new Vec3[]{common.get(0), common.get(1)};
    }

    // ------------------------------------------------------------ estado e movimentos

    public int size() {
        return stickers.size();
    }

    public int faceCount() {
        return faces.size();
    }

    public Face face(int i) {
        return faces.get(i);
    }

    public Vec3 center(int sticker) {
        return stickers.get(sticker).center;
    }

    public int[] solvedState() {
        int[] s = new int[stickers.size()];
        for (int i = 0; i < s.length; i++) {
            s[i] = stickers.get(i).face;
        }
        return s;
    }

    /** Permutação de um movimento: o autocolante na posição i vai para a posição perm[i]. */
    public int[] perm(String token) {
        return cache.computeIfAbsent(token, t -> {
            List<Turn> turns = parser.apply(t);
            if (turns == null) {
                throw new IllegalArgumentException("Movimento desconhecido: " + t);
            }
            int[] total = identity();
            for (Turn turn : turns) {
                int[] p = turnPerm(turn);
                int[] combined = new int[total.length];
                for (int i = 0; i < total.length; i++) {
                    combined[i] = p[total[i]];
                }
                total = combined;
            }
            return total;
        });
    }

    private int[] identity() {
        int[] p = new int[stickers.size()];
        for (int i = 0; i < p.length; i++) {
            p[i] = i;
        }
        return p;
    }

    private int[] turnPerm(Turn turn) {
        Vec3 k = turn.axis().normalize();
        int[] p = identity();
        for (int i = 0; i < p.length; i++) {
            Vec3 c = stickers.get(i).center;
            if (turn.contains(c.dot(k))) {
                p[i] = find(c.rotate(k, turn.angle()));
            }
        }
        return p;
    }

    private int find(Vec3 pos) {
        for (int j = 0; j < stickers.size(); j++) {
            if (stickers.get(j).center.sub(pos).length() < 1e-6) {
                return j;
            }
        }
        throw new IllegalStateException("Movimento não fecha sobre os autocolantes");
    }

    public int[] apply(int[] state, String token) {
        int[] p = perm(token);
        int[] next = new int[state.length];
        for (int i = 0; i < state.length; i++) {
            next[p[i]] = state[i];
        }
        return next;
    }

    /** Aplica um scramble completo (movimentos separados por espaços ou mudanças de linha). */
    public int[] applyScramble(int[] state, String scramble) {
        int[] s = state;
        for (String token : scramble.trim().split("\\s+")) {
            if (!token.isEmpty()) {
                s = apply(s, token);
            }
        }
        return s;
    }

    /** Índices dos autocolantes por face e, em cada face, linha a linha (de cima para baixo). */
    public int[] faceletOrder() {
        int[] out = new int[stickers.size()];
        int k = 0;
        for (int f = 0; f < faces.size(); f++) {
            int face = f;
            List<Integer> idx = new ArrayList<>();
            for (int i = 0; i < stickers.size(); i++) {
                if (stickers.get(i).face == face) {
                    idx.add(i);
                }
            }
            idx.sort(Comparator.<Integer>comparingLong(i -> -Math.round(stickers.get(i).v * 1000))
                    .thenComparingLong(i -> Math.round(stickers.get(i).u * 1000)));
            for (int i : idx) {
                out[k++] = i;
            }
        }
        return out;
    }

    /** Cores das faces lidas linha a linha em cada face (útil para testes), com a inicial do nome. */
    public String facelets(int[] state) {
        StringBuilder sb = new StringBuilder();
        for (int i : faceletOrder()) {
            sb.append(faces.get(state[i]).name().charAt(0));
        }
        return sb.toString();
    }

    // ------------------------------------------------------------ desenho

    /** Polígono do autocolante no espaço (vértices pela ordem do contorno). */
    public List<Vec3> polygon(int sticker) {
        return stickers.get(sticker).poly;
    }

    /** Face a que pertence a posição do autocolante. */
    public int stickerFace(int sticker) {
        return stickers.get(sticker).face;
    }

    /** Rotações de um movimento (para animar), ou null se o movimento não existir. */
    public List<Turn> turns(String token) {
        return parser.apply(token);
    }

    /** Verdadeiro se o autocolante nesta posição roda com o movimento {@code turn}. */
    public boolean moves(int sticker, Turn turn) {
        return turn.contains(stickers.get(sticker).center.dot(turn.axis().normalize()));
    }

    public double[] netX(int sticker) {
        return stickers.get(sticker).netX;
    }

    public double[] netY(int sticker) {
        return stickers.get(sticker).netY;
    }

    /** Limites da planificação: {minX, minY, maxX, maxY}. */
    public double[] bounds() {
        return new double[]{minX, minY, maxX, maxY};
    }
}
