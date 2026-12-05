package javevolution.util;

/** Small easing / math helpers used across the UI and simulation. */
public final class Ease {
    private Ease() {
    }

    public static double clamp(double v, double min, double max) {
        return v < min ? min : (v > max ? max : v);
    }

    public static int clamp(int v, int min, int max) {
        return v < min ? min : (v > max ? max : v);
    }

    public static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    public static double smooth(double t) {
        t = clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static double outCubic(double t) {
        t = clamp(t, 0, 1);
        double u = 1 - t;
        return 1 - u * u * u;
    }

    public static double inOutCubic(double t) {
        t = clamp(t, 0, 1);
        return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
    }

    /** Frame-rate independent exponential approach. */
    public static double approach(double current, double target, double rate, double dt) {
        return current + (target - current) * (1 - Math.exp(-rate * dt));
    }

    public static double pulse(double time, double speed) {
        return 0.5 + 0.5 * Math.sin(time * speed);
    }
}
