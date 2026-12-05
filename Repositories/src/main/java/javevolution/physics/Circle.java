package javevolution.physics;

/** Circle shape centred on the body origin. */
public final class Circle extends Shape {
    public final double radius;

    public Circle(double radius) {
        if (!(radius > 0)) {
            throw new IllegalArgumentException("circle radius must be positive");
        }
        this.radius = radius;
    }

    @Override
    public double area() {
        return Math.PI * radius * radius;
    }

    @Override
    public double inertia(double mass) {
        return 0.5 * mass * radius * radius;
    }

    @Override
    public Aabb computeAabb(Aabb out, double x, double y, double angle) {
        return out.set(x - radius, y - radius, x + radius, y + radius);
    }

    @Override
    public boolean containsPoint(double x, double y, double angle, double px, double py) {
        double dx = px - x;
        double dy = py - y;
        return dx * dx + dy * dy <= radius * radius;
    }

    @Override
    public double radius() {
        return radius;
    }

    @Override
    public String toString() {
        return "Circle(" + radius + ")";
    }
}
