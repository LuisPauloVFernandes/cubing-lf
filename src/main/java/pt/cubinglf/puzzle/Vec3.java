package pt.cubinglf.puzzle;

/** Vetor 3D imutável. */
public record Vec3(double x, double y, double z) {

    public Vec3 add(Vec3 o) {
        return new Vec3(x + o.x, y + o.y, z + o.z);
    }

    public Vec3 sub(Vec3 o) {
        return new Vec3(x - o.x, y - o.y, z - o.z);
    }

    public Vec3 scale(double s) {
        return new Vec3(x * s, y * s, z * s);
    }

    public double dot(Vec3 o) {
        return x * o.x + y * o.y + z * o.z;
    }

    public Vec3 cross(Vec3 o) {
        return new Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x);
    }

    public double length() {
        return Math.sqrt(dot(this));
    }

    public Vec3 normalize() {
        return scale(1 / length());
    }

    /** Roda este vetor em torno do eixo unitário {@code k} (regra da mão direita). */
    public Vec3 rotate(Vec3 k, double angle) {
        double c = Math.cos(angle);
        double s = Math.sin(angle);
        return scale(c).add(k.cross(this).scale(s)).add(k.scale(k.dot(this) * (1 - c)));
    }
}
