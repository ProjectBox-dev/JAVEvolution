package javevolution.creature;

import java.util.Locale;

/**
 * Connection between two parts. Bones are rigid distance constraints, hinges are
 * point pivots and muscles are force-limited distance constraints with a driving
 * activation range.
 */
public final class Connector {
    public enum Kind {
        BONE, MUSCLE, HINGE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Kind parse(String value) {
            if (value == null) {
                return BONE;
            }
            return switch (value.toLowerCase(Locale.ROOT)) {
                case "muscle" -> MUSCLE;
                case "hinge", "joint", "pin" -> HINGE;
                default -> BONE;
            };
        }
    }

    public int id;
    public Kind kind = Kind.BONE;
    public int a;
    public int b;
    /** Normalised local anchors: -1..1 across the part extents. */
    public double ax;
    public double ay;
    public double bx;
    public double by;
    /** Muscle contraction range, expressed as a fraction of the resting length. */
    public double minRatio = 0.55;
    public double maxRatio = 1.15;
    public double strength = 32;
    /** Optional angle limits for hinges. */
    public boolean limit;
    public double limitRange = 0.45;

    public Connector() {
    }

    public Connector(Kind kind, int a, int b) {
        this.kind = kind;
        this.a = a;
        this.b = b;
    }

    public Connector copy() {
        Connector c = new Connector(kind, a, b);
        c.id = id;
        c.ax = ax;
        c.ay = ay;
        c.bx = bx;
        c.by = by;
        c.minRatio = minRatio;
        c.maxRatio = maxRatio;
        c.strength = strength;
        c.limit = limit;
        c.limitRange = limitRange;
        return c;
    }

    public void clampValues() {
        ax = clamp(ax, -1, 1);
        ay = clamp(ay, -1, 1);
        bx = clamp(bx, -1, 1);
        by = clamp(by, -1, 1);
        minRatio = clamp(minRatio, 0.25, 1.0);
        maxRatio = clamp(Math.max(maxRatio, minRatio), 0.3, 1.8);
        strength = clamp(strength, 1, 500);
        limitRange = clamp(limitRange, 0.02, Math.PI);
    }

    private static double clamp(double v, double min, double max) {
        return v < min ? min : Math.min(v, max);
    }
}
