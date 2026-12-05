package javevolution.physics;

import java.util.List;
import java.util.Map;

/** Sequential impulse contact solver with warm starting and split position correction. */
final class ContactSolver {
    private ContactSolver() {
    }

    static void prepare(List<Manifold> manifolds, double dt, double slop, double baumgarte,
                        Map<Long, double[]> cache) {
        for (Manifold m : manifolds) {
            Body a = m.a;
            Body b = m.b;
            m.friction = Math.sqrt(Math.max(0, a.friction) * Math.max(0, b.friction));
            m.restitution = Math.max(a.restitution, b.restitution);
            Vec2 n = m.normal;
            double tx = -n.y;
            double ty = n.x;

            double[] warm = cache.get(m.key);
            for (int i = 0; i < m.points.size(); i++) {
                Manifold.ContactPoint p = m.points.get(i);
                double rAx = p.x - a.x();
                double rAy = p.y - a.y();
                double rBx = p.x - b.x();
                double rBy = p.y - b.y();
                p.rAx = rAx;
                p.rAy = rAy;
                p.rBx = rBx;
                p.rBy = rBy;

                double rnA = rAx * n.y - rAy * n.x;
                double rnB = rBx * n.y - rBy * n.x;
                double kn = a.invMass() + b.invMass()
                        + a.invInertia() * rnA * rnA + b.invInertia() * rnB * rnB;
                p.massNormal = kn > 0 ? 1.0 / kn : 0;

                double rtA = rAx * ty - rAy * tx;
                double rtB = rBx * ty - rBy * tx;
                double kt = a.invMass() + b.invMass()
                        + a.invInertia() * rtA * rtA + b.invInertia() * rtB * rtB;
                p.massTangent = kt > 0 ? 1.0 / kt : 0;

                p.normalImpulse = 0;
                p.tangentImpulse = 0;
                if (warm != null && warm.length >= (i + 1) * 2) {
                    p.normalImpulse = warm[i * 2];
                    p.tangentImpulse = warm[i * 2 + 1];
                }

                double vn = relativeNormalVelocity(a, b, p, n);
                p.velocityBias = vn < -1.0 ? -m.restitution * vn : 0;
                p.bias = baumgarte / dt * Math.max(0, -p.separation - slop);
            }
        }
    }

    static void warmStart(List<Manifold> manifolds) {
        for (Manifold m : manifolds) {
            Vec2 n = m.normal;
            double tx = -n.y;
            double ty = n.x;
            for (Manifold.ContactPoint p : m.points) {
                double px = n.x * p.normalImpulse + tx * p.tangentImpulse;
                double py = n.y * p.normalImpulse + ty * p.tangentImpulse;
                apply(m, p, px, py);
            }
        }
    }

    static void solveVelocity(List<Manifold> manifolds) {
        for (Manifold m : manifolds) {
            Vec2 n = m.normal;
            double tx = -n.y;
            double ty = n.x;
            for (Manifold.ContactPoint p : m.points) {
                double vn = relativeNormalVelocity(m.a, m.b, p, n);
                double lambda = -p.massNormal * (vn - p.velocityBias - p.bias);
                double oldNormal = p.normalImpulse;
                p.normalImpulse = Math.max(0, oldNormal + lambda);
                lambda = p.normalImpulse - oldNormal;
                apply(m, p, n.x * lambda, n.y * lambda);

                double vx = m.b.vx() - m.b.angularVelocity() * p.rBy
                        - (m.a.vx() - m.a.angularVelocity() * p.rAy);
                double vy = m.b.vy() + m.b.angularVelocity() * p.rBx
                        - (m.a.vy() + m.a.angularVelocity() * p.rAx);
                double vt = vx * tx + vy * ty;
                double lambdaT = -p.massTangent * vt;
                double maxFriction = m.friction * p.normalImpulse;
                double oldTangent = p.tangentImpulse;
                p.tangentImpulse = clamp(oldTangent + lambdaT, -maxFriction, maxFriction);
                lambdaT = p.tangentImpulse - oldTangent;
                apply(m, p, tx * lambdaT, ty * lambdaT);
            }
        }
    }

    static void solvePosition(List<Manifold> manifolds, double slop, double correction,
                              double maxCorrection) {
        for (Manifold m : manifolds) {
            Body a = m.a;
            Body b = m.b;
            double totalInv = a.invMass() + b.invMass();
            if (totalInv <= 0) {
                continue;
            }
            Vec2 n = m.normal;
            for (Manifold.ContactPoint p : m.points) {
                double violation = -p.separation - slop;
                if (violation <= 0) {
                    continue;
                }
                double push = Math.min(violation * correction, maxCorrection);
                double ax = -n.x * push * a.invMass() / totalInv;
                double ay = -n.y * push * a.invMass() / totalInv;
                double bx = n.x * push * b.invMass() / totalInv;
                double by = n.y * push * b.invMass() / totalInv;
                a.translate(ax, ay);
                b.translate(bx, by);
                p.separation += push;
            }
        }
    }

    private static double relativeNormalVelocity(Body a, Body b, Manifold.ContactPoint p, Vec2 n) {
        double vx = b.vx() - b.angularVelocity() * p.rBy - (a.vx() - a.angularVelocity() * p.rAy);
        double vy = b.vy() + b.angularVelocity() * p.rBx - (a.vy() + a.angularVelocity() * p.rAx);
        return vx * n.x + vy * n.y;
    }

    /** Applies an impulse pair where +P acts on B and -P acts on A. */
    private static void apply(Manifold m, Manifold.ContactPoint p, double px, double py) {
        Body a = m.a;
        Body b = m.b;
        a.adjustVelocity(-px * a.invMass(), -py * a.invMass(),
                -a.invInertia() * (p.rAx * py - p.rAy * px));
        b.adjustVelocity(px * b.invMass(), py * b.invMass(),
                b.invInertia() * (p.rBx * py - p.rBy * px));
    }

    private static double clamp(double value, double min, double max) {
        return value < min ? min : Math.min(value, max);
    }
}
