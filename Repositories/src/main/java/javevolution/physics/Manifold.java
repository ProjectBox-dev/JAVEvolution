package javevolution.physics;

import java.util.ArrayList;
import java.util.List;

/** Contact between two bodies. The normal always points from body A towards body B. */
public final class Manifold {
    public final Body a;
    public final Body b;
    public final Vec2 normal;
    public final List<ContactPoint> points = new ArrayList<>(2);
    public long key;
    public double friction;
    public double restitution;
    /** Body positions when the manifold was generated (used by the position solver). */
    public double ax0;
    public double ay0;
    public double bx0;
    public double by0;

    public Manifold(Body a, Body b, Vec2 normal) {
        this.a = a;
        this.b = b;
        this.normal = normal;
    }

    public ContactPoint addPoint(double x, double y, double separation) {
        ContactPoint point = new ContactPoint();
        point.x = x;
        point.y = y;
        point.separation = separation;
        points.add(point);
        return point;
    }

    /** Total accumulated normal impulse, useful for sensors and gameplay code. */
    public double normalImpulse() {
        double sum = 0;
        for (ContactPoint point : points) {
            sum += point.normalImpulse;
        }
        return sum;
    }

    /** Solver scratch data for one contact point. */
    public static final class ContactPoint {
        public double x;
        public double y;
        public double separation;
        public double normalImpulse;
        public double tangentImpulse;
        double rAx;
        double rAy;
        double rBx;
        double rBy;
        double massNormal;
        double massTangent;
        double bias;
        double velocityBias;
    }
}
