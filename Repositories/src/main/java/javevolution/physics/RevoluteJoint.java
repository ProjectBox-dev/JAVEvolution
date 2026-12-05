package javevolution.physics;

/** Point-to-point (pin) joint with optional angle limits and a motor. */
public class RevoluteJoint extends Joint {
    protected final double localAx;
    protected final double localAy;
    protected final double localBx;
    protected final double localBy;

    public boolean enableLimit;
    public double lowerAngle = -Math.PI;
    public double upperAngle = Math.PI;
    public boolean enableMotor;
    public double motorSpeed;
    public double maxMotorTorque = 100;

    protected double rAx;
    protected double rAy;
    protected double rBx;
    protected double rBy;
    protected double invK11;
    protected double invK12;
    protected double invK22;
    protected double biasX;
    protected double biasY;
    protected double motorMass;
    protected double motorImpulse;
    protected double limitImpulse;
    protected double limitMass;
    protected double lastDt = 1.0 / 60;

    public RevoluteJoint(Body a, Body b, Vec2 worldAnchor) {
        super(a, b);
        double dx = worldAnchor.x - a.x();
        double dy = worldAnchor.y - a.y();
        double cosA = Math.cos(a.angle());
        double sinA = Math.sin(a.angle());
        localAx = dx * cosA + dy * sinA;
        localAy = -dx * sinA + dy * cosA;

        dx = worldAnchor.x - b.x();
        dy = worldAnchor.y - b.y();
        double cosB = Math.cos(b.angle());
        double sinB = Math.sin(b.angle());
        localBx = dx * cosB + dy * sinB;
        localBy = -dx * sinB + dy * cosB;
    }

    public RevoluteJoint(Body a, Body b) {
        this(a, b, new Vec2(a.x(), a.y()));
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

    public double jointAngle() {
        return b.angle() - a.angle();
    }

    @Override
    public void prepare(double dt) {
        if (!enabled) {
            return;
        }
        lastDt = dt;
        double cosA = Math.cos(a.angle());
        double sinA = Math.sin(a.angle());
        double cosB = Math.cos(b.angle());
        double sinB = Math.sin(b.angle());
        rAx = localAx * cosA - localAy * sinA;
        rAy = localAx * sinA + localAy * cosA;
        rBx = localBx * cosB - localBy * sinB;
        rBy = localBx * sinB + localBy * cosB;

        double invMassSum = a.invMass() + b.invMass();
        double k11 = invMassSum + a.invInertia() * rAy * rAy + b.invInertia() * rBy * rBy;
        double k12 = -a.invInertia() * rAx * rAy - b.invInertia() * rBx * rBy;
        double k22 = invMassSum + a.invInertia() * rAx * rAx + b.invInertia() * rBx * rBx;
        double det = k11 * k22 - k12 * k12;
        if (Math.abs(det) > 1e-12) {
            double invDet = 1.0 / det;
            invK11 = k22 * invDet;
            invK12 = -k12 * invDet;
            invK22 = k11 * invDet;
        } else {
            invK11 = 0;
            invK12 = 0;
            invK22 = 0;
        }

        double cx = (b.x() + rBx) - (a.x() + rAx);
        double cy = (b.y() + rBy) - (a.y() + rAy);
        biasX = BETA / dt * clamp(cx, -MAX_CORRECTION, MAX_CORRECTION);
        biasY = BETA / dt * clamp(cy, -MAX_CORRECTION, MAX_CORRECTION);

        motorImpulse = 0;
        limitImpulse = 0;
        limitMass = 1.0 / Math.max(1e-12, a.invInertia() + b.invInertia());
        motorMass = limitMass;
    }

    @Override
    public void solveVelocity() {
        if (!enabled) {
            return;
        }
        double dvx = (b.vx() - b.angularVelocity() * rBy) - (a.vx() - a.angularVelocity() * rAy);
        double dvy = (b.vy() + b.angularVelocity() * rBx) - (a.vy() + a.angularVelocity() * rAx);
        double rhsX = dvx + biasX;
        double rhsY = dvy + biasY;
        double px = -(invK11 * rhsX + invK12 * rhsY);
        double py = -(invK12 * rhsX + invK22 * rhsY);
        applyImpulse(px, py);

        if (enableMotor) {
            double wRel = b.angularVelocity() - a.angularVelocity();
            double lambda = -motorMass * (wRel - motorSpeed);
            double maxImpulse = Math.max(0, maxMotorTorque) * lastDt;
            double old = motorImpulse;
            motorImpulse = clamp(old + lambda, -maxImpulse, maxImpulse);
            lambda = motorImpulse - old;
            applyAngular(lambda);
        }

        if (enableLimit) {
            double angle = b.angle() - a.angle();
            double wRel = b.angularVelocity() - a.angularVelocity();
            if (angle < lowerAngle) {
                double bias = BETA / lastDt * (angle - lowerAngle);
                double lambda = -limitMass * (wRel + bias);
                double old = limitImpulse;
                limitImpulse = Math.max(0, old + lambda);
                applyAngular(limitImpulse - old);
            } else if (angle > upperAngle) {
                double bias = BETA / lastDt * (angle - upperAngle);
                double lambda = -limitMass * (wRel + bias);
                double old = limitImpulse;
                limitImpulse = Math.min(0, old + lambda);
                applyAngular(limitImpulse - old);
            } else {
                limitImpulse = 0;
            }
        }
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

        double cx = (b.x() + rbx) - (a.x() + rax);
        double cy = (b.y() + rby) - (a.y() + ray);
        if (cx * cx + cy * cy > 1e-12) {
            cx = clamp(cx, -MAX_CORRECTION, MAX_CORRECTION);
            cy = clamp(cy, -MAX_CORRECTION, MAX_CORRECTION);
            double px = -(invK11 * cx + invK12 * cy);
            double py = -(invK12 * cx + invK22 * cy);
            a.adjustPosition(-px * a.invMass(), -py * a.invMass(),
                    -a.invInertia() * (rax * py - ray * px));
            b.adjustPosition(px * b.invMass(), py * b.invMass(),
                    b.invInertia() * (rbx * py - rby * px));
        }

        if (enableLimit) {
            double angle = b.angle() - a.angle();
            double error = 0;
            if (angle < lowerAngle) {
                error = angle - lowerAngle;
            } else if (angle > upperAngle) {
                error = angle - upperAngle;
            }
            double totalInv = a.invInertia() + b.invInertia();
            if (error != 0 && totalInv > 0) {
                double correction = -clamp(error, -MAX_CORRECTION, MAX_CORRECTION) * 0.4;
                a.rotate(-correction * a.invInertia() / totalInv);
                b.rotate(correction * b.invInertia() / totalInv);
            }
        }
    }

    private void applyImpulse(double px, double py) {
        a.adjustVelocity(-px * a.invMass(), -py * a.invMass(),
                -a.invInertia() * (rAx * py - rAy * px));
        b.adjustVelocity(px * b.invMass(), py * b.invMass(),
                b.invInertia() * (rBx * py - rBy * px));
    }

    private void applyAngular(double lambda) {
        a.adjustVelocity(0, 0, -a.invInertia() * lambda);
        b.adjustVelocity(0, 0, b.invInertia() * lambda);
    }
}
