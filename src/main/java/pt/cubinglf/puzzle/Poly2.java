package pt.cubinglf.puzzle;

import java.util.ArrayList;
import java.util.List;

/** Operações sobre polígonos convexos 2D (lista de pontos {x, y}). */
final class Poly2 {

    private static final double EPS = 1e-9;

    private Poly2() {
    }

    static List<double[]> square(double half) {
        List<double[]> p = new ArrayList<>();
        p.add(new double[]{-half, -half});
        p.add(new double[]{half, -half});
        p.add(new double[]{half, half});
        p.add(new double[]{-half, half});
        return p;
    }

    /** Recorta o polígono pelo semiplano a·x + b·y ≤ c (Sutherland–Hodgman). */
    static List<double[]> clip(List<double[]> poly, double a, double b, double c) {
        List<double[]> out = new ArrayList<>();
        int n = poly.size();
        for (int i = 0; i < n; i++) {
            double[] p = poly.get(i);
            double[] q = poly.get((i + 1) % n);
            double fp = a * p[0] + b * p[1] - c;
            double fq = a * q[0] + b * q[1] - c;
            boolean pin = fp <= EPS;
            boolean qin = fq <= EPS;
            if (pin) {
                addPoint(out, p);
            }
            if (pin != qin) {
                double t = fp / (fp - fq);
                addPoint(out, new double[]{p[0] + t * (q[0] - p[0]), p[1] + t * (q[1] - p[1])});
            }
        }
        if (out.size() > 1 && close(out.get(0), out.get(out.size() - 1))) {
            out.remove(out.size() - 1);
        }
        return out;
    }

    private static void addPoint(List<double[]> out, double[] p) {
        if (out.isEmpty() || !close(out.get(out.size() - 1), p)) {
            out.add(p);
        }
    }

    private static boolean close(double[] a, double[] b) {
        return Math.abs(a[0] - b[0]) < 1e-9 && Math.abs(a[1] - b[1]) < 1e-9;
    }

    static double area(List<double[]> poly) {
        double s = 0;
        for (int i = 0; i < poly.size(); i++) {
            double[] p = poly.get(i);
            double[] q = poly.get((i + 1) % poly.size());
            s += p[0] * q[1] - q[0] * p[1];
        }
        return Math.abs(s) / 2;
    }

    static double[] centroid(List<double[]> poly) {
        double a = 0;
        double cx = 0;
        double cy = 0;
        for (int i = 0; i < poly.size(); i++) {
            double[] p = poly.get(i);
            double[] q = poly.get((i + 1) % poly.size());
            double cr = p[0] * q[1] - q[0] * p[1];
            a += cr;
            cx += (p[0] + q[0]) * cr;
            cy += (p[1] + q[1]) * cr;
        }
        return new double[]{cx / (3 * a), cy / (3 * a)};
    }
}
