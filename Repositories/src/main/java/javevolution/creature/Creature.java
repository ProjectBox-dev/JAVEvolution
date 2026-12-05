package javevolution.creature;

import javevolution.physics.Body;
import javevolution.physics.DistanceJoint;
import javevolution.physics.Joint;
import javevolution.physics.Muscle;
import javevolution.physics.RevoluteJoint;
import javevolution.physics.Vec2;
import javevolution.physics.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A blueprint instantiated in a physics world: one body per part and one joint per connector. */
public final class Creature {
    private final World world;
    private final Blueprint blueprint;
    private final Map<Integer, Body> bodies = new LinkedHashMap<>();
    private final Map<Integer, Joint> joints = new LinkedHashMap<>();
    private final List<Muscle> muscles = new ArrayList<>();
    private final List<Part> parts = new ArrayList<>();
    private final double originX;
    private final double originY;
    private final double originAngle;

    private Creature(World world, Blueprint blueprint, double x, double y, double angle) {
        this.world = world;
        this.blueprint = blueprint;
        this.originX = x;
        this.originY = y;
        this.originAngle = angle;
    }

    public static Creature spawn(World world, Blueprint blueprint, double x, double y, double angle) {
        if (world == null || blueprint == null) {
            throw new IllegalArgumentException("world and blueprint are required");
        }
        blueprint.sanitize();
        Creature creature = new Creature(world, blueprint, x, y, angle);
        creature.build();
        return creature;
    }

    private void build() {
        double cos = Math.cos(originAngle);
        double sin = Math.sin(originAngle);
        for (Part part : blueprint.parts) {
            double wx = originX + part.x * cos - part.y * sin;
            double wy = originY + part.x * sin + part.y * cos;
            Body body = new Body(part.createShape(), wx, wy, originAngle + part.angle);
            body.setDensity(part.density);
            body.friction = part.friction;
            body.restitution = part.restitution;
            body.linearDamping = 0.04;
            body.angularDamping = 0.08;
            body.tag = "creature";
            body.userData = part;
            world.add(body);
            bodies.put(part.id, body);
            parts.add(part);
        }

        for (Connector connector : blueprint.connectors) {
            Part partA = blueprint.part(connector.a);
            Part partB = blueprint.part(connector.b);
            Body bodyA = bodies.get(connector.a);
            Body bodyB = bodies.get(connector.b);
            if (partA == null || partB == null || bodyA == null || bodyB == null) {
                continue;
            }
            Vec2 anchorA = anchorWorld(partA, bodyA, connector.ax, connector.ay);
            Vec2 anchorB = anchorWorld(partB, bodyB, connector.bx, connector.by);
            Joint joint = switch (connector.kind) {
                case BONE -> new DistanceJoint(bodyA, bodyB,
                        localAnchor(bodyA, anchorA), localAnchor(bodyB, anchorB),
                        anchorA.distance(anchorB));
                case MUSCLE -> {
                    double rest = Math.max(0.01, anchorA.distance(anchorB));
                    Muscle muscle = new Muscle(bodyA, bodyB,
                            localAnchor(bodyA, anchorA), localAnchor(bodyB, anchorB),
                            rest * connector.minRatio, rest * connector.maxRatio, connector.strength);
                    muscle.setActivation(0.25);
                    muscles.add(muscle);
                    yield muscle;
                }
                case HINGE -> {
                    Vec2 pivot = new Vec2((anchorA.x + anchorB.x) * 0.5,
                            (anchorA.y + anchorB.y) * 0.5);
                    RevoluteJoint hinge = new RevoluteJoint(bodyA, bodyB, pivot);
                    if (connector.limit) {
                        double current = bodyB.angle() - bodyA.angle();
                        hinge.enableLimit = true;
                        hinge.lowerAngle = current - connector.limitRange;
                        hinge.upperAngle = current + connector.limitRange;
                    }
                    yield hinge;
                }
            };
            joint.enabled = true;
            world.addJoint(joint);
            joints.put(connector.id, joint);
        }
    }

    private static Vec2 anchorWorld(Part part, Body body, double ax, double ay) {
        double[] local = part.anchorLocal(ax, ay);
        double cos = Math.cos(body.angle());
        double sin = Math.sin(body.angle());
        return new Vec2(body.x() + local[0] * cos - local[1] * sin,
                body.y() + local[0] * sin + local[1] * cos);
    }

    private static Vec2 localAnchor(Body body, Vec2 world) {
        double dx = world.x - body.x();
        double dy = world.y - body.y();
        double cos = Math.cos(-body.angle());
        double sin = Math.sin(-body.angle());
        return new Vec2(dx * cos - dy * sin, dx * sin + dy * cos);
    }

    public World world() {
        return world;
    }

    public Blueprint blueprint() {
        return blueprint;
    }

    public Map<Integer, Body> bodies() {
        return Collections.unmodifiableMap(bodies);
    }

    public Map<Integer, Joint> joints() {
        return Collections.unmodifiableMap(joints);
    }

    public List<Muscle> muscles() {
        return Collections.unmodifiableList(muscles);
    }

    public List<Part> parts() {
        return Collections.unmodifiableList(parts);
    }

    public double originX() {
        return originX;
    }

    public double originY() {
        return originY;
    }

    public double originAngle() {
        return originAngle;
    }

    public void setAllMuscles(double activation) {
        for (Muscle muscle : muscles) {
            muscle.setActivation(activation);
        }
    }

    public void setMuscle(int index, double activation) {
        if (index >= 0 && index < muscles.size()) {
            muscles.get(index).setActivation(activation);
        }
    }

    public void destroy() {
        for (Joint joint : new ArrayList<>(joints.values())) {
            world.removeJoint(joint);
        }
        for (Body body : new ArrayList<>(bodies.values())) {
            world.remove(body);
        }
        joints.clear();
        muscles.clear();
        bodies.clear();
        parts.clear();
    }
}
