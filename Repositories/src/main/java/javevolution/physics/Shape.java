package javevolution.physics;

/** Collision shape of a rigid body. Shapes are defined in body local space. */
public abstract class Shape {
    /** Area in square units. */
    public abstract double area();

    /** Moment of inertia about the shape centroid for the given mass. */
    public abstract double inertia(double mass);

    /** Writes the world space bounding box into {@code out}. */
    public abstract Aabb computeAabb(Aabb out, double x, double y, double angle);

    /** Tests a world space point. */
    public abstract boolean containsPoint(double x, double y, double angle, double px, double py);

    /** Bounding radius from the body origin (used for culling). */
    public abstract double radius();
}
