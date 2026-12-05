package javevolution.evolution;

import javevolution.creature.Blueprint;
import javevolution.io.Json;
import javevolution.neural.Genome;
import javevolution.util.Fs;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A champion written by the evolution lab: the best genome for one creature and goal,
 * together with the blueprint it was trained on and the training history.
 */
public final class Champion {
    private final Path file;
    private final String key;
    private final String name;
    private final Goal goal;
    private final double fitness;
    private final int generation;
    private final long saved;
    private final double duration;
    private final Blueprint blueprint;
    private final Genome genome;
    private final List<Double> historyBest;
    private final List<Double> historyAverage;

    private Champion(Path file, String key, String name, Goal goal, double fitness, int generation,
                     long saved, double duration, Blueprint blueprint, Genome genome,
                     List<Double> historyBest, List<Double> historyAverage) {
        this.file = file;
        this.key = key;
        this.name = name;
        this.goal = goal;
        this.fitness = fitness;
        this.generation = generation;
        this.saved = saved;
        this.duration = duration;
        this.blueprint = blueprint;
        this.genome = genome;
        this.historyBest = Collections.unmodifiableList(historyBest);
        this.historyAverage = Collections.unmodifiableList(historyAverage);
    }

    /** Parses a champion file; returns {@code null} when the file is missing or broken. */
    public static Champion load(Path file) {
        String text = Fs.readOrNull(file);
        if (text == null) {
            return null;
        }
        try {
            Map<String, Object> root = Json.obj(Json.parse(text));
            Blueprint blueprint = Blueprint.fromMap(Json.obj(root.get("blueprint")));
            Genome genome = Genome.fromMap(Json.obj(root.get("genome")));
            String name = Json.str(root, "name", blueprint.name);
            if (name == null || name.isBlank()) {
                name = blueprint.name;
            }
            String key = Json.str(root, "key", "creature");
            Goal goal = Goal.parse(Json.str(root, "goal", Goal.RUN.id()));
            double fitness = Math.max(0, Json.num(root, "fitness", 0));
            int generation = Math.max(0, Json.i(root, "generation", 0));
            long saved = (long) Json.num(root, "saved", System.currentTimeMillis());
            double duration = Math.max(1, Json.num(root, "duration", 10));
            return new Champion(file, key, name, goal, fitness, generation, saved, duration,
                    blueprint, genome, numbers(Json.arr(root.get("historyBest"))),
                    numbers(Json.arr(root.get("historyAverage"))));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static List<Double> numbers(List<Object> source) {
        List<Double> out = new ArrayList<>(source.size());
        for (Object value : source) {
            if (value instanceof Number n && Double.isFinite(n.doubleValue())) {
                out.add(n.doubleValue());
            }
        }
        return out;
    }

    public Path file() {
        return file;
    }

    /** Copy of this champion with a training history, used for older champion files. */
    public Champion withHistory(List<Double> best, List<Double> average) {
        if ((best == null || best.isEmpty()) && (average == null || average.isEmpty())) {
            return this;
        }
        return new Champion(file, key, name, goal, fitness, generation, saved, duration,
                blueprint, genome,
                best == null ? Collections.emptyList() : new ArrayList<>(best),
                average == null ? Collections.emptyList() : new ArrayList<>(average));
    }

    public String key() {
        return key;
    }

    public String name() {
        return name;
    }

    public Goal goal() {
        return goal;
    }

    public double fitness() {
        return fitness;
    }

    public int generation() {
        return generation;
    }

    public long saved() {
        return saved;
    }

    public double duration() {
        return duration;
    }

    public Blueprint blueprint() {
        return blueprint;
    }

    public Genome genome() {
        return genome;
    }

    public List<Double> historyBest() {
        return historyBest;
    }

    public List<Double> historyAverage() {
        return historyAverage;
    }

    public int parts() {
        return blueprint.parts.size();
    }

    public int muscles() {
        return Trial.muscleCount(blueprint);
    }

    public int neurons() {
        int total = 0;
        for (int layer : genome.layers) {
            total += layer;
        }
        return total;
    }

    public String shapeText() {
        StringBuilder shape = new StringBuilder();
        for (int i = 0; i < genome.layers.length; i++) {
            if (i > 0) {
                shape.append(" · ");
            }
            shape.append(genome.layers[i]);
        }
        return shape.toString();
    }

    public String dateText() {
        return Blueprint.formatDate(saved);
    }

    public String fitnessText() {
        return String.format(Locale.ROOT, "%.2f", fitness);
    }
}
