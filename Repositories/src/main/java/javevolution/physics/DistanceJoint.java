package javevolution.physics;

/** Rigid or soft distance constraint. Used for bones and as a base for muscles. */
public class DistanceJoint extends Joint {
    protected final double localAx;
    protected final double localAy;
    protected final double localBx;
    protected final double localBy;
    /** Anchor distance in world space with zero offset. */
    public double restLength;

    protected double nx = 1;
    protected double ny;
    protected double rAx;
    protected double rAy;
    protected double rBx;
    protected double rBy;
    protected double effectiveMass;
    protected double bias;

    public DistanceJoint(Body a, Body b, Vec2 anchorA, Vec2 anchorB, double restLength) {
        super(a, b);
        localAx = anchorA.x;
        localAy = anchorA.y;
        localBx = anchorB.x;
        localBy = anchorB.y;
        if (restLength < 0) {
            Vec2 pa = new Vec2(a.x() + localAx * Math.cos(a.angle()) - localAy * Math.sin(a.angle()),
                    a.y() + localAx * Math.sin(a.angle()) + localAy * Math.cos(a.angle()));
            Vec2 pb = new Vec2(b.x() + localBx * Math.cos(b.angle()) - localBy * Math.sin(b.angle()),
                    b.y() + localBx * Math.sin(b.angle()) + localBy * Math.cos(b.angle()));
            this.restLength = pa.distance(pb);
        } else {
            this.restLength = restLength;
        }
    }

    public DistanceJoint(Body a, Body b) {
        this(a, b, Vec2.ZERO, Vec2.ZERO, -1);
    }

    public Vec2 anchorA() {
        double cos = Math.cos(a.angle());
        double sin = Math.sin(a.angle());
        return new Vec2(a.x() + localAx * cos - localAy * sin, a.y() + localAx * sin + localAy * cos);
    }

    public Vec2 anchorB() {
        double cos = Math.cos(b.angle());
        double sin = Math.sin(b.angle());
        return new Vec2(b.x() + localBx * cos - localBy * sin, b.y() + localBx * sin + localBy * cos);
    }

    public double currentLength() {
        return anchorA().distance(anchorB());
    }

    @Override
    public void prepare(double dt) {
        if (!enabled) {
            return;
        }
        double cosA = Math.cos(a.angle());
        double sinA = Math.sin(a.angle());
        double cosB = Math.cos(b.angle());
        double sinB = Math.sin(b.angle());
        rAx = localAx * cosA - localAy * sinA;
        rAy = localAx * sinA + localAy * cosA;
        rBx = localBx * cosB - localBy * sinB;
        rBy = localBx * sinB + localBy * cosB;

        double dx = (b.x() + rBx) - (a.x() + rAx);
        double dy = (b.y() + rBy) - (a.y() + rAy);
        double len = Math.hypot(dx, dy);
        if (len > 1e-9) {
            nx = dx / len;
            ny = dy / len;
        } else {
            nx = 1;
            ny = 0;
        }

        double crA = rAx * ny - rAy * nx;
        double crB = rBx * ny - rBy * nx;
        double k = a.invMass() + b.invMass()
                + a.invInertia() * crA * crA + b.invInertia() * crB * crB;
        effectiveMass = k > 0 ? 1.0 / k : 0;

        double c = clamp(len - restLength, -MAX_CORRECTION, MAX_CORRECTION);
        bias = BETA / dt * c;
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
        applyImpulse(lambda);
    }

    @Override
    public void solvePosition() {
        if (!enabled) {
            return;
        }
        double cosA = Math.cos(a.angle());
        double sinA = Math.sin(a.angle());
        double cosB = Math.cos(b.angle());
        double sinB = Math.sin(b.angle());
        double rax = localAx * cosA - localAy * sinA;
        double ray = localAx * sinA + localAy * cosA;
        double rbx = localBx * cosB - localBy * sinB;
        double rby = localBx * sinB + localBy * cosB;
        double dx = (b.x() + rbx) - (a.x() + rax);
        double dy = (b.y() + rby) - (a.y() + ray);
        double len = Math.hypot(dx, dy);
        if (len < 1e-9) {
            return;
        }
        double ux = dx / len;
        double uy = dy / len;
        double c = clamp(len - restLength, -MAX_CORRECTION, MAX_CORRECTION);
        double crA = rax * uy - ray * ux;
        double crB = rbx * uy - rby * ux;
        double k = a.invMass() + b.invMass()
                + a.invInertia() * crA * crA + b.invInertia() * crB * crB;
        if (k <= 0) {
            return;
        }
        double lambda = -c / k;
        double px = ux * lambda;
        double py = uy * lambda;
        a.adjustPosition(-px * a.invMass(), -py * a.invMass(),
                -a.invInertia() * (rax * py - ray * px));
        b.adjustPosition(px * b.invMass(), py * b.invMass(),
                b.invInertia() * (rbx * py - rby * px));
    }

    protected void applyImpulse(double lambda) {
        double px = nx * lambda;
        double py = ny * lambda;
        a.adjustVelocity(-px * a.invMass(), -py * a.invMass(),
                -a.invInertia() * (rAx * py - rAy * px));
        b.adjustVelocity(px * b.invMass(), py * b.invMass(),
                b.invInertia() * (rBx * py - rBy * px));
    }
}
