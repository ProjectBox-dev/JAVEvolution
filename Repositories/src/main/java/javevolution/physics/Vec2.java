package javevolution.physics;

/** Immutable 2D vector used by the physics API. */
public final class Vec2 {
    public static final Vec2 ZERO = new Vec2(0, 0);
    public static final Vec2 UP = new Vec2(0, 1);
    public static final Vec2 RIGHT = new Vec2(1, 0);

    public final double x;
    public final double y;

    public Vec2(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public Vec2 add(Vec2 o) {
        return new Vec2(x + o.x, y + o.y);
    }

    public Vec2 add(double dx, double dy) {
        return new Vec2(x + dx, y + dy);
    }

    public Vec2 sub(Vec2 o) {
        return new Vec2(x - o.x, y - o.y);
    }

    public Vec2 mul(double s) {
        return new Vec2(x * s, y * s);
    }

    public Vec2 neg() {
        return new Vec2(-x, -y);
    }

    public double dot(Vec2 o) {
        return x * o.x + y * o.y;
    }

    public double cross(Vec2 o) {
        return x * o.y - y * o.x;
    }

    public double lengthSq() {
        return x * x + y * y;
    }

    public double length() {
        return Math.sqrt(x * x + y * y);
    }

    public double distance(Vec2 o) {
        double dx = x - o.x;
        double dy = y - o.y;
        return Math.sqrt(dx * dx + dy * dy);
    }

    public Vec2 normalized() {
        double len = Math.sqrt(x * x + y * y);
        return len > 1e-12 ? new Vec2(x / len, y / len) : ZERO;
    }

    /** Rotates by the angle whose cosine/sine are given (avoids trig per call). */
    public Vec2 rotate(double cos, double sin) {
        return new Vec2(x * cos - y * sin, x * sin + y * cos);
    }

    public Vec2 rotate(double angle) {
        return rotate(Math.cos(angle), Math.sin(angle));
    }

    /** Left-hand perpendicular: (-y, x). */
    public Vec2 perp() {
        return new Vec2(-y, x);
    }

    public double angle() {
        return Math.atan2(y, x);
    }

    public boolean isFinite() {
        return Double.isFinite(x) && Double.isFinite(y);
    }

    @Override
    public String toString() {
        return String.format(java.util.Locale.ROOT, "(%.4f, %.4f)", x, y);
    }
}
