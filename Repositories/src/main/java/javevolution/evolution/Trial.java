package javevolution.evolution;

import javevolution.creature.Blueprint;
import javevolution.creature.Connector;
import javevolution.creature.Creature;
import javevolution.creature.Part;
import javevolution.neural.Brain;
import javevolution.neural.Genome;
import javevolution.physics.Body;
import javevolution.physics.Muscle;
import javevolution.physics.Vec2;
import javevolution.physics.World;

import java.util.ArrayList;
import java.util.List;

/**
 * One evaluation of a genome: a private physics world, a creature and a brain.
 * The trial advances in fixed 1/120 s steps; the brain is queried every fourth
 * step (30 Hz) and drives the muscles through a soft low-pass filter.
 */
public final class Trial {
    public static final double FIXED_DT = 1.0 / 120.0;
    public static final int CONTROL_EVERY = 4;
    public static final int MAX_SENSOR_PARTS = 24;
    public static final int MAX_SENSOR_MUSCLES = 32;
    private static final int ROOT_SENSORS = 10;

    private final Blueprint blueprint;
    private final Goal goal;
    private final Genome genome;
    private final Brain brain;
    private final World world;
    private final Creature creature;
    private final Body root;
    private final List<Body> partBodies = new ArrayList<>();
    private final List<Muscle> muscles = new ArrayList<>();
    private final double[] inputs;
    private final double[] outputs;
    private final double duration;
    private final double startX;
    private final double startY;
    private final double initialHeight;

    private double time;
    private int steps;
    private double maxX;
    private double maxY;
    private double maxSpeed;
    private double uprightTime;
    private double fitness;
    private boolean finished;
    private boolean fell;
    private String endReason = "";

    public Trial(Blueprint blueprint, Goal goal, Genome genome, double duration) {
        if (blueprint == null || goal == null || genome == null) {
            throw new IllegalArgumentException("blueprint, goal and genome are required");
        }
        this.blueprint = blueprint.copy();
        this.blueprint.sanitize();
        this.goal = goal;
        this.genome = genome;
        this.duration = Math.max(1.0, duration);

        int inputsNeeded = inputCount(this.blueprint);
        int outputsNeeded = outputCount(this.blueprint);
        this.brain = new Brain(genome.layers, genome.weights, genome.biases);
        if (brain.inputCount() != inputsNeeded) {
            throw new IllegalArgumentException("network expects " + brain.inputCount()
                    + " inputs, sensors provide " + inputsNeeded);
        }
        if (brain.outputCount() != outputsNeeded) {
            throw new IllegalArgumentException("network expects " + brain.outputCount()
                    + " outputs, creature has " + outputsNeeded + " muscles");
        }
        this.inputs = new double[inputsNeeded];
        this.outputs = new double[outputsNeeded];

        this.world = new World();
        world.gravity = new Vec2(0, -9.81);
        world.velocityIterations = 10;
        world.positionIterations = 4;

        Body ground = world.addStaticBox(240, 0.5, 0, -0.25, 0);
        ground.tag = "ground";
        ground.friction = 1.0;
        ground.category = 1;
        ground.mask = -1;

        double[] bounds = this.blueprint.bounds();
        double originX = -(bounds[0] + bounds[2]) * 0.5;
        double originY = 0.04 - bounds[1];
        this.creature = Creature.spawn(world, this.blueprint, originX, originY, 0);

        Part rootPart = null;
        double bestArea = -1;
        for (Part part : this.blueprint.parts) {
            double area = part.kind == Part.Kind.CIRCLE
                    ? Math.PI * part.w * part.w * 0.25
                    : Math.abs(part.w * part.h);
            if (area > bestArea) {
                bestArea = area;
                rootPart = part;
            }
        }
        Body rootBody = rootPart == null ? null : creature.bodies().get(rootPart.id);
        if (rootBody == null && !creature.bodies().isEmpty()) {
            rootBody = creature.bodies().values().iterator().next();
        }
        if (rootBody == null) {
            throw new IllegalArgumentException("creature has no bodies");
        }
        this.root = rootBody;

        int sensorParts = sensorPartCount(this.blueprint);
        for (int i = 0; i < sensorParts; i++) {
            Body body = creature.bodies().get(this.blueprint.parts.get(i).id);
            if (body != null) {
                partBodies.add(body);
            }
        }
        int muscleLimit = Math.min(MAX_SENSOR_MUSCLES, outputCount(this.blueprint));
        for (int i = 0; i < muscleLimit && i < creature.muscles().size(); i++) {
            muscles.add(creature.muscles().get(i));
        }
        for (Body body : creature.bodies().values()) {
            body.category = 2;
            body.mask = 1;
            body.friction = Math.max(body.friction, 0.8);
            body.linearDamping = 0.03;
            body.angularDamping = 0.06;
        }

        this.startX = root.x();
        this.startY = root.y();
        this.initialHeight = Math.max(0.2, startY);
        this.maxX = startX;
        this.maxY = startY;
    }

    /** Advances the simulation by one fixed step. */
    public void step() {
        if (finished) {
            return;
        }
        if (steps % CONTROL_EVERY == 0) {
            control();
        }
        world.step(FIXED_DT);
        steps++;
        time += FIXED_DT;
        updateMetrics();
    }

    private void control() {
        int p = 0;
        double rootX = root.x();
        double rootY = root.y();
        double rootVx = root.vx();
        double rootVy = root.vy();
        for (Body body : partBodies) {
            inputs[p++] = clamp((body.x() - rootX) / 2.0, -3, 3);
            inputs[p++] = clamp((body.y() - rootY) / 2.0, -3, 3);
            inputs[p++] = clamp((body.vx() - rootVx) / 4.0, -3, 3);
            inputs[p++] = clamp((body.vy() - rootVy) / 4.0, -3, 3);
            inputs[p++] = Math.sin(body.angle());
            inputs[p++] = Math.cos(body.angle());
        }
        inputs[p++] = clamp(rootVx / 4.0, -3, 3);
        inputs[p++] = clamp(rootVy / 4.0, -3, 3);
        inputs[p++] = clamp(root.angularVelocity() / 4.0, -3, 3);
        inputs[p++] = clamp(rootY / 2.0, -2, 3);
        inputs[p++] = Math.sin(root.angle());
        inputs[p++] = Math.cos(root.angle());
        double phase1 = world.time() * Math.PI * 2.0 * 1.2;
        double phase2 = world.time() * Math.PI * 2.0 * 2.4;
        inputs[p++] = Math.sin(phase1);
        inputs[p++] = Math.cos(phase1);
        inputs[p++] = Math.sin(phase2);
        inputs[p++] = Math.cos(phase2);
        for (Muscle muscle : muscles) {
            double span = Math.max(1e-6, muscle.maxLength - muscle.minLength);
            inputs[p++] = clamp((muscle.currentLength() - muscle.minLength) / span, 0, 1.5);
            inputs[p++] = muscle.activation();
        }

        double[] result = brain.forward(inputs);
        for (int i = 0; i < muscles.size(); i++) {
            double target = (result[i] + 1.0) * 0.5;
            Muscle muscle = muscles.get(i);
            muscle.setActivation(muscle.activation() + (target - muscle.activation()) * 0.45);
        }
    }

    private void updateMetrics() {
        double rx = root.x();
        double ry = root.y();
        if (!Double.isFinite(rx) || !Double.isFinite(ry) || !Double.isFinite(root.angle())) {
            fell = true;
            finish("invalid");
            return;
        }
        maxX = Math.max(maxX, rx);
        maxY = Math.max(maxY, ry);
        maxSpeed = Math.max(maxSpeed, root.vx());
        double tilt = Math.abs(Math.atan2(Math.sin(root.angle()), Math.cos(root.angle())));
        if (ry > initialHeight * 0.55 && tilt < 0.9) {
            uprightTime += FIXED_DT;
        }
        if (ry < -1.5 || Math.abs(rx) > 120 || Math.abs(ry) > 40) {
            fell = true;
            finish("out");
            return;
        }
        for (Body body : partBodies) {
            if (!Double.isFinite(body.x()) || !Double.isFinite(body.y()) || body.y() < -3) {
                fell = true;
                finish("out");
                return;
            }
        }
        if (time >= duration) {
            finish("time");
        }
    }

    private void finish(String reason) {
        if (finished) {
            return;
        }
        finished = true;
        endReason = reason;
        fitness = computeFitness();
    }

    private double computeFitness() {
        double distance = Math.max(0, root.x() - startX);
        double peak = Math.max(0, maxX - startX);
        return switch (goal) {
            case RUN -> distance + peak * 0.15;
            case SPRINT -> Math.min(25, Math.max(0, maxSpeed)) + distance * 0.25;
            case JUMP -> Math.max(0, maxY - startY) * 2.0 + distance * 0.15;
            case BALANCE -> uprightTime * 2.5 + distance * 0.05;
        };
    }

    /** Live fitness for the HUD; equals the final value once the trial is finished. */
    public double fitness() {
        return finished ? fitness : computeFitness();
    }

    public double distance() {
        return root.x() - startX;
    }

    public double heightGain() {
        return root.y() - startY;
    }

    public double maxSpeed() {
        return maxSpeed;
    }

    public double uprightTime() {
        return uprightTime;
    }

    public double time() {
        return time;
    }

    public double duration() {
        return duration;
    }

    public double progress() {
        return clamp(time / duration, 0, 1);
    }

    public boolean finished() {
        return finished;
    }

    public boolean fell() {
        return fell;
    }

    public String endReason() {
        return endReason;
    }

    public Genome genome() {
        return genome;
    }

    public Brain brain() {
        return brain;
    }

    public World world() {
        return world;
    }

    public Creature creature() {
        return creature;
    }

    public Body root() {
        return root;
    }

    public List<Muscle> muscles() {
        return muscles;
    }

    public void dispose() {
        if (creature != null) {
            creature.destroy();
        }
    }

    // ------------------------------------------------------------------ topology

    public static int sensorPartCount(Blueprint blueprint) {
        return Math.min(MAX_SENSOR_PARTS, blueprint == null ? 0 : blueprint.parts.size());
    }

    public static int muscleCount(Blueprint blueprint) {
        if (blueprint == null) {
            return 0;
        }
        int count = 0;
        for (Connector connector : blueprint.connectors) {
            if (connector.kind == Connector.Kind.MUSCLE) {
                count++;
            }
        }
        return count;
    }

    public static int inputCount(Blueprint blueprint) {
        int parts = sensorPartCount(blueprint);
        int muscles = Math.min(MAX_SENSOR_MUSCLES, muscleCount(blueprint));
        return parts * 6 + ROOT_SENSORS + muscles * 2;
    }

    public static int outputCount(Blueprint blueprint) {
        return Math.max(1, Math.min(MAX_SENSOR_MUSCLES, muscleCount(blueprint)));
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) {
            return 0;
        }
        return value < min ? min : Math.min(value, max);
    }
}
