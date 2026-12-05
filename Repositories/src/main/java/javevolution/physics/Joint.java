package javevolution.physics;

/** Base class for constraints between two bodies. */
public abstract class Joint {
    protected static final double BETA = 0.2;
    protected static final double MAX_CORRECTION = 0.2;

    public final Body a;
    public final Body b;
    public boolean collideConnected;
    public boolean enabled = true;

    protected Joint(Body a, Body b) {
        if (a == null || b == null || a == b) {
            throw new IllegalArgumentException("joint needs two different bodies");
        }
        this.a = a;
        this.b = b;
    }

    /** Called once per step before velocity iterations. */
    public void prepare(double dt) {
    }

    /** Velocity level iterations. */
    public void solveVelocity() {
    }

    /** Position level stabilization iterations. */
    public void solvePosition() {
    }

    protected static double clamp(double value, double min, double max) {
        return value < min ? min : Math.min(value, max);
    }
}
