package javevolution.physics;

/**
 * Powered muscle: a distance constraint whose rest length is driven by an
 * activation value. 0 = fully extended, 1 = fully contracted. The force is
 * capped by {@link #strength} (newtons).
 */
public final class Muscle extends DistanceJoint {
    public final double minLength;
    public final double maxLength;
    public final double strength;
    private double activation;
    private double stepDt = 1.0 / 120;
    private double impulseAccum;

    public Muscle(Body a, Body b, Vec2 anchorA, Vec2 anchorB,
                  double minLength, double maxLength, double strength) {
        super(a, b, anchorA, anchorB, maxLength);
        this.minLength = Math.max(1e-4, Math.min(minLength, maxLength));
        this.maxLength = Math.max(this.minLength, maxLength);
        this.strength = Math.max(0, strength);
        setActivation(0.5);
    }

    public void setActivation(double value) {
        activation = clamp(value, 0, 1);
        restLength = maxLength + (minLength - maxLength) * activation;
    }

    public double activation() {
        return activation;
    }

    @Override
    public void prepare(double dt) {
        stepDt = dt;
        impulseAccum = 0;
        super.prepare(dt);
    }

    @Override
    public void solveVelocity() {
        if (!enabled || effectiveMass == 0) {
            return;
        }
        double vx = b.vx() - b.angularVelocity() * rBy - (a.vx() - a.angularVelocity() * rAy);
        double vy = b.vy() + b.angularVelocity() * rBx - (a.vy() + a.angularVelocity() * rAx);
        double vn = vx * nx + vy * ny;
        double lambda = -effectiveMass * (vn + bias);
        double maxImpulse = strength * stepDt;
        double old = impulseAccum;
        impulseAccum = clamp(old + lambda, -maxImpulse, maxImpulse);
        applyImpulse(impulseAccum - old);
    }

    /** Muscles are soft by design: position stabilization is handled by the joint chain. */
    @Override
    public void solvePosition() {
    }
}
