package javevolution.physics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Deterministic 2D rigid body world with sequential impulse contacts and joints.
 * The simulation advances in fixed steps; call {@link #advance(double)} from a frame loop.
 */
public final class World {
    public Vec2 gravity = new Vec2(0, -9.81);
    public int velocityIterations = 8;
    public int positionIterations = 4;
    public double linearSlop = 0.004;
    public double baumgarte = 0.2;
    public double maxCorrection = 0.2;
    public double fixedTimestep = 1.0 / 120.0;
    public int maxStepsPerFrame = 8;
    public double positionCorrection = 0.6;

    private final List<Body> bodies = new ArrayList<>();
    private final List<Joint> joints = new ArrayList<>();
    private final List<Manifold> contacts = new ArrayList<>();
    private final Map<Long, double[]> impulseCache = new HashMap<>();
    private Aabb[] boxes = new Aabb[0];
    private int[] order = new int[0];
    private int nextId = 1;
    private double accumulator;
    private double time;
    private long stepCount;

    public Body add(Body body) {
        body.id = nextId++;
        bodies.add(body);
        return body;
    }

    public Body addCircle(double radius, double x, double y) {
        return add(new Body(new Circle(radius), x, y, 0));
    }

    public Body addBox(double width, double height, double x, double y, double angle) {
        return add(new Body(Polygon.box(width, height), x, y, angle));
    }

    public Body addBox(double width, double height, double x, double y) {
        return addBox(width, height, x, y, 0);
    }

    public Body addStaticBox(double width, double height, double x, double y, double angle) {
        return add(Body.staticBox(width, height, x, y, angle));
    }

    public <T extends Joint> T addJoint(T joint) {
        joints.add(joint);
        return joint;
    }

    public boolean remove(Body body) {
        if (body == null || !bodies.remove(body)) {
            return false;
        }
        joints.removeIf(j -> j.a == body || j.b == body);
        return true;
    }

    public void removeJoint(Joint joint) {
        joints.remove(joint);
    }

    public void clear() {
        bodies.clear();
        joints.clear();
        contacts.clear();
        impulseCache.clear();
        accumulator = 0;
        time = 0;
        stepCount = 0;
        nextId = 1;
    }

    public List<Body> bodies() {
        return Collections.unmodifiableList(bodies);
    }

    public List<Joint> joints() {
        return Collections.unmodifiableList(joints);
    }

    public List<Manifold> contacts() {
        return Collections.unmodifiableList(contacts);
    }

    public double time() {
        return time;
    }

    public long stepCount() {
        return stepCount;
    }

    /** Advances the world by real time using a fixed timestep. Returns the number of steps taken. */
    public int advance(double frameDt) {
        if (!(frameDt > 0)) {
            return 0;
        }
        accumulator += Math.min(frameDt, 0.25);
        int steps = 0;
        while (accumulator >= fixedTimestep && steps < maxStepsPerFrame) {
            step(fixedTimestep);
            accumulator -= fixedTimestep;
            steps++;
        }
        if (steps == maxStepsPerFrame && accumulator > fixedTimestep) {
            // Avoid a spiral of death after a long stall.
            accumulator = 0;
        }
        return steps;
    }

    public double accumulator() {
        return accumulator;
    }

    /** One fixed simulation step. */
    public void step(double dt) {
        if (!(dt > 0)) {
            return;
        }
        int count = bodies.size();
        for (int i = 0; i < count; i++) {
            Body body = bodies.get(i);
            if (body.active && body.invMass() > 0) {
                body.integrateVelocity(dt, gravity);
            }
        }

        gatherContacts();

        ContactSolver.prepare(contacts, dt, linearSlop, baumgarte, impulseCache);
        ContactSolver.warmStart(contacts);
        for (Joint joint : joints) {
            if (joint.enabled) {
                joint.prepare(dt);
            }
        }
        for (int iteration = 0; iteration < velocityIterations; iteration++) {
            ContactSolver.solveVelocity(contacts);
            for (Joint joint : joints) {
                if (joint.enabled) {
                    joint.solveVelocity();
                }
            }
        }

        for (int i = 0; i < count; i++) {
            Body body = bodies.get(i);
            if (body.active && body.invMass() > 0) {
                body.integratePosition(dt);
            }
        }

        for (int iteration = 0; iteration < positionIterations; iteration++) {
            ContactSolver.solvePosition(contacts, linearSlop, positionCorrection, maxCorrection);
            for (Joint joint : joints) {
                if (joint.enabled) {
                    joint.solvePosition();
                }
            }
        }

        Map<Long, double[]> nextCache = new HashMap<>(Math.max(8, contacts.size() * 2));
        for (Manifold m : contacts) {
            double[] data = new double[m.points.size() * 2];
            for (int i = 0; i < m.points.size(); i++) {
                Manifold.ContactPoint p = m.points.get(i);
                data[i * 2] = p.normalImpulse;
                data[i * 2 + 1] = p.tangentImpulse;
            }
            nextCache.put(m.key, data);
        }
        impulseCache.clear();
        impulseCache.putAll(nextCache);

        for (int i = 0; i < count; i++) {
            bodies.get(i).clearForces();
        }
        time += dt;
        stepCount++;
    }

    private void gatherContacts() {
        int count = bodies.size();
        if (boxes.length < count) {
            Aabb[] grown = new Aabb[count];
            System.arraycopy(boxes, 0, grown, 0, boxes.length);
            for (int i = boxes.length; i < count; i++) {
                grown[i] = new Aabb();
            }
            boxes = grown;
        }
        if (order.length < count) {
            order = new int[count];
        }
        for (int i = 0; i < count; i++) {
            bodies.get(i).aabb(boxes[i]);
            order[i] = i;
        }
        // Stable insertion sort by left edge, then body id for determinism.
        for (int i = 1; i < count; i++) {
            int value = order[i];
            double key = boxes[value].minX;
            int id = bodies.get(value).id;
            int j = i - 1;
            while (j >= 0) {
                int other = order[j];
                double otherKey = boxes[other].minX;
                if (otherKey < key || (otherKey == key && bodies.get(other).id < id)) {
                    break;
                }
                order[j + 1] = other;
                j--;
            }
            order[j + 1] = value;
        }

        contacts.clear();
        for (int ii = 0; ii < count; ii++) {
            int i = order[ii];
            Body a = bodies.get(i);
            if (!a.active) {
                continue;
            }
            Aabb boxA = boxes[i];
            for (int jj = ii + 1; jj < count; jj++) {
                int j = order[jj];
                Body b = bodies.get(j);
                if (!b.active) {
                    continue;
                }
                if (boxes[j].minX > boxA.maxX) {
                    break;
                }
                if (!boxA.overlaps(boxes[j])) {
                    continue;
                }
                if (!shouldCollide(a, b)) {
                    continue;
                }
                Manifold m = Collide.collide(a, b);
                if (m == null) {
                    continue;
                }
                m.key = key(a.id, b.id);
                contacts.add(m);
            }
        }
    }

    private boolean shouldCollide(Body a, Body b) {
        if (a.invMass() == 0 && b.invMass() == 0) {
            return false;
        }
        if ((a.mask & b.category) == 0 || (b.mask & a.category) == 0) {
            return false;
        }
        for (Joint joint : joints) {
            if (!joint.collideConnected && ((joint.a == a && joint.b == b) || (joint.a == b && joint.b == a))) {
                return false;
            }
        }
        return true;
    }

    private static long key(int idA, int idB) {
        int lo = Math.min(idA, idB);
        int hi = Math.max(idA, idB);
        return ((long) lo << 32) | (hi & 0xFFFFFFFFL);
    }

    /** Stable hash of all positions and angles, used by the determinism tests. */
    public long hash() {
        long h = 1125899906842597L;
        for (Body body : bodies) {
            h = mix(h, body.x());
            h = mix(h, body.y());
            h = mix(h, body.angle());
            h = mix(h, body.vx());
            h = mix(h, body.vy());
        }
        return h;
    }

    private static long mix(long hash, double value) {
        double rounded = Math.rint(value * 1_000_000.0) / 1_000_000.0;
        long bits = Double.doubleToLongBits(rounded);
        long h = hash * 1099511628211L;
        h ^= bits;
        h *= 1099511628211L;
        h ^= (bits >>> 32);
        return h;
    }
}
