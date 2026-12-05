package javevolution.physics;

/** Rigid body with a single convex shape. Units are metres and seconds. */
public final class Body {
    int id;
    private Shape shape;
    private double x;
    private double y;
    private double angle;
    private double vx;
    private double vy;
    private double angularVelocity;
    private double forceX;
    private double forceY;
    private double torque;

    private double density = 1;
    private double mass;
    private double invMass;
    private double inertia;
    private double invInertia;
    private boolean staticBody;

    public double friction = 0.45;
    public double restitution;
    public double linearDamping = 0.02;
    public double angularDamping = 0.05;
    public double gravityScale = 1;
    public boolean fixedRotation;
    public int category = 1;
    public int mask = -1;
    public boolean active = true;
    public Object userData;
    public String tag = "";

    public Body(Shape shape, double x, double y, double angle) {
        if (shape == null) {
            throw new IllegalArgumentException("shape is required");
        }
        this.shape = shape;
        this.x = x;
        this.y = y;
        this.angle = angle;
        refreshMass();
    }

    public static Body dynamic(Shape shape, double x, double y) {
        return new Body(shape, x, y, 0);
    }

    public static Body staticBox(double width, double height, double x, double y, double angle) {
        Body body = new Body(Polygon.box(width, height), x, y, angle);
        body.setStatic();
        return body;
    }

    public static Body staticCircle(double radius, double x, double y) {
        Body body = new Body(new Circle(radius), x, y, 0);
        body.setStatic();
        return body;
    }

    public int id() {
        return id;
    }

    public Shape shape() {
        return shape;
    }

    public void setShape(Shape shape) {
        this.shape = shape;
        refreshMass();
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double angle() {
        return angle;
    }

    public double vx() {
        return vx;
    }

    public double vy() {
        return vy;
    }

    public double angularVelocity() {
        return angularVelocity;
    }

    public double mass() {
        return mass;
    }

    public double invMass() {
        return invMass;
    }

    public double invInertia() {
        return invInertia;
    }

    public double inertia() {
        return inertia;
    }

    public double density() {
        return density;
    }

    public boolean isStatic() {
        return invMass == 0;
    }

    public boolean isDynamic() {
        return invMass > 0;
    }

    public void setTransform(double x, double y, double angle) {
        this.x = x;
        this.y = y;
        this.angle = angle;
    }

    public void setDensity(double value) {
        this.density = Math.max(0, value);
        refreshMass();
    }

    public void setStatic() {
        staticBody = true;
        invMass = 0;
        invInertia = 0;
        mass = 0;
        inertia = 0;
        vx = 0;
        vy = 0;
        angularVelocity = 0;
        forceX = 0;
        forceY = 0;
        torque = 0;
    }

    private void refreshMass() {
        if (staticBody) {
            invMass = 0;
            invInertia = 0;
            mass = 0;
            inertia = 0;
            return;
        }
        double m = shape.area() * density;
        if (m <= 0) {
            invMass = 0;
            invInertia = 0;
            mass = 0;
            inertia = 0;
            return;
        }
        mass = m;
        invMass = 1.0 / m;
        double i = shape.inertia(m);
        if (fixedRotation) {
            invInertia = 0;
            inertia = 0;
        } else {
            inertia = i;
            invInertia = i > 0 ? 1.0 / i : 0;
        }
    }

    public void setFixedRotation(boolean fixed) {
        fixedRotation = fixed;
        refreshMass();
    }

    public void setLinearVelocity(double vx, double vy) {
        this.vx = vx;
        this.vy = vy;
    }

    public void setLinearVelocity(Vec2 v) {
        setLinearVelocity(v.x, v.y);
    }

    public void setAngularVelocity(double w) {
        angularVelocity = w;
    }

    public void applyForce(Vec2 force) {
        forceX += force.x;
        forceY += force.y;
    }

    public void applyForce(Vec2 force, Vec2 worldPoint) {
        forceX += force.x;
        forceY += force.y;
        torque += (worldPoint.x - x) * force.y - (worldPoint.y - y) * force.x;
    }

    public void applyTorque(double value) {
        torque += value;
    }

    public void applyImpulse(Vec2 impulse) {
        vx += impulse.x * invMass;
        vy += impulse.y * invMass;
    }

    public void applyImpulse(Vec2 impulse, Vec2 worldPoint) {
        vx += impulse.x * invMass;
        vy += impulse.y * invMass;
        double rx = worldPoint.x - x;
        double ry = worldPoint.y - y;
        angularVelocity += invInertia * (rx * impulse.y - ry * impulse.x);
    }

    /** Velocity of the material point at the given world position. */
    public Vec2 pointVelocity(Vec2 point) {
        double rx = point.x - x;
        double ry = point.y - y;
        return new Vec2(vx - angularVelocity * ry, vy + angularVelocity * rx);
    }

    public Aabb aabb(Aabb out) {
        return shape.computeAabb(out, x, y, angle);
    }

    Vec2 position() {
        return new Vec2(x, y);
    }

    void integrateVelocity(double dt, Vec2 gravity) {
        if (invMass == 0) {
            return;
        }
        vx += dt * (gravity.x * gravityScale + forceX * invMass);
        vy += dt * (gravity.y * gravityScale + forceY * invMass);
        angularVelocity += dt * torque * invInertia;
        if (linearDamping > 0) {
            double d = 1.0 / (1.0 + dt * linearDamping);
            vx *= d;
            vy *= d;
        }
        if (angularDamping > 0) {
            angularVelocity *= 1.0 / (1.0 + dt * angularDamping);
        }
    }

    void integratePosition(double dt) {
        if (invMass == 0) {
            return;
        }
        x += dt * vx;
        y += dt * vy;
        angle += dt * angularVelocity;
    }

    void clearForces() {
        forceX = 0;
        forceY = 0;
        torque = 0;
    }

    void adjustVelocity(double dvx, double dvy, double dw) {
        vx += dvx;
        vy += dvy;
        angularVelocity += dw;
    }

    void adjustPosition(double dx, double dy, double dAngle) {
        x += dx;
        y += dy;
        angle += dAngle;
    }

    void translate(double dx, double dy) {
        x += dx;
        y += dy;
    }

    void rotate(double delta) {
        angle += delta;
    }

    @Override
    public String toString() {
        return "Body#" + id + (tag.isEmpty() ? "" : " " + tag) + " " + shape;
    }
}
