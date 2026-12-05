package javevolution.evolution;

import javevolution.creature.Blueprint;
import javevolution.io.Json;
import javevolution.neural.Genome;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * A population of genomes evolving towards a {@link Goal}. Every genome of the current
 * generation is evaluated at the same time in its own physics world, so the whole
 * population can be shown at once without creatures interfering with each other.
 *
 * <p>Evaluation stays incremental: the caller feeds a budget of fixed physics steps, so
 * the UI remains responsive and can draw every creature while the generation is running.</p>
 */
public final class EvolutionRun {
    public static final int MIN_POPULATION = 6;
    public static final int MAX_POPULATION = 60;
    public static final int MIN_HIDDEN = 0;
    public static final int MAX_HIDDEN = 24;
    public static final double MIN_TRIAL = 4;
    public static final double MAX_TRIAL = 20;
    public static final int FORMAT = 1;

    public interface Listener {
        /** Called after a generation has been evaluated and the next one is ready. */
        void onGeneration(EvolutionRun run, int generation, double best, double average, boolean newRecord);
    }

    private final String key;
    private final Blueprint blueprint;
    private final Goal goal;
    private final EvolutionSettings settings;
    private final int[] layers;
    private final Random rng;
    private final List<Genome> population = new ArrayList<>();
    private final List<Trial> trials = new ArrayList<>();
    private final List<Double> historyBest = new ArrayList<>();
    private final List<Double> historyAverage = new ArrayList<>();

    private long seed;
    private int generation;
    private int evaluated;
    private int leaderIndex;
    private Genome bestEver;
    private double bestEverFitness;
    private double lastBest;
    private double lastAverage;
    private boolean running;
    private int loadedGeneration = -1;
    private Listener listener;

    public EvolutionRun(String key, Blueprint blueprint, Goal goal, EvolutionSettings settings, long seed) {
        if (blueprint == null || goal == null || settings == null) {
            throw new IllegalArgumentException("blueprint, goal and settings are required");
        }
        this.key = key == null ? "creature" : key;
        this.blueprint = blueprint.copy();
        this.blueprint.sanitize();
        this.goal = goal;
        this.settings = settings.copy();
        this.settings.clamp();
        this.layers = topology(this.blueprint, this.settings.hidden);
        this.seed = seed;
        this.rng = new Random(seed);
        resetPopulation();
    }

    public static int[] topology(Blueprint blueprint, int hidden) {
        int inputs = Trial.inputCount(blueprint);
        int outputs = Trial.outputCount(blueprint);
        return hidden > 0 ? new int[]{inputs, hidden, outputs} : new int[]{inputs, outputs};
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** Fresh random population, generation zero. */
    public void resetPopulation() {
        population.clear();
        for (int i = 0; i < settings.population; i++) {
            population.add(Genome.random(layers, rng));
        }
        clearTrials();
        historyBest.clear();
        historyAverage.clear();
        generation = 0;
        evaluated = 0;
        bestEver = null;
        bestEverFitness = 0;
        lastBest = 0;
        lastAverage = 0;
        loadedGeneration = -1;
        running = false;
        leaderIndex = 0;
    }

    /** Puts a trained champion genome into the fresh population, so training continues from it. */
    public boolean seedChampion(Genome champion, double fitness) {
        if (champion == null || !champion.valid() || !champion.compatible(layers)
                || population.isEmpty()) {
            return false;
        }
        Genome seeded = champion.copy();
        seeded.fitness = Math.max(0, fitness);
        seeded.generation = 0;
        population.set(0, seeded);
        bestEver = seeded.copy();
        bestEverFitness = Math.max(0, fitness);
        lastBest = bestEverFitness;
        return true;
    }

    public void start() {
        if (population.isEmpty()) {
            resetPopulation();
        }
        running = true;
    }

    public void pause() {
        running = false;
    }

    public boolean running() {
        return running;
    }

    /**
     * Runs up to {@code steps} generation steps, finishing the generation when every
     * trial is done. One step advances every not-yet-finished creature by one fixed
     * physics step. Returns the number of generation steps actually simulated.
     */
    public int advance(int steps) {
        if (!running || steps <= 0) {
            return 0;
        }
        int budget = steps;
        int done = 0;
        while (budget > 0) {
            if (trials.isEmpty()) {
                beginGeneration();
                if (trials.isEmpty()) {
                    return done;
                }
            }
            boolean active = false;
            for (Trial trial : trials) {
                if (!trial.finished()) {
                    active = true;
                    trial.step();
                }
            }
            if (!active) {
                completeGeneration();
                continue;
            }
            budget--;
            done++;
        }
        return done;
    }

    private void beginGeneration() {
        clearTrials();
        for (Genome genome : population) {
            trials.add(new Trial(blueprint, goal, genome, settings.trialSeconds));
        }
        evaluated = 0;
        leaderIndex = 0;
    }

    private void completeGeneration() {
        for (int i = 0; i < trials.size(); i++) {
            Genome genome = population.get(Math.min(i, population.size() - 1));
            Trial trial = trials.get(i);
            genome.fitness = Math.max(0, trial.fitness());
            genome.generation = generation;
        }
        clearTrials();
        evaluated = 0;
        endGeneration();
    }

    private void clearTrials() {
        for (Trial trial : trials) {
            trial.dispose();
        }
        trials.clear();
        leaderIndex = 0;
    }

    private void endGeneration() {
        population.sort((a, b) -> Double.compare(b.fitness, a.fitness));
        double best = population.get(0).fitness;
        double sum = 0;
        for (Genome genome : population) {
            sum += Math.max(0, genome.fitness);
        }
        double average = sum / Math.max(1, population.size());
        historyBest.add(best);
        historyAverage.add(average);
        if (historyBest.size() > 500) {
            historyBest.remove(0);
            historyAverage.remove(0);
        }
        boolean record = bestEver == null || best > bestEverFitness + 1e-9;
        if (record) {
            bestEver = population.get(0).copy();
            bestEverFitness = best;
        }
        lastBest = best;
        lastAverage = average;
        int finishedGeneration = generation;
        breed();
        generation++;
        evaluated = 0;
        leaderIndex = 0;
        if (listener != null) {
            listener.onGeneration(this, finishedGeneration, best, average, record);
        }
    }

    private void breed() {
        List<Genome> next = new ArrayList<>(population.size());
        int elite = Math.max(1, (int) Math.round(population.size() * 0.08));
        for (int i = 0; i < elite && i < population.size(); i++) {
            next.add(population.get(i).copy());
        }
        while (next.size() < population.size()) {
            Genome a = tournament();
            Genome b = tournament();
            Genome child = Genome.crossover(a, b, rng);
            child.mutate(settings.mutationRate, settings.mutationAmount, rng);
            child.fitness = 0;
            child.generation = generation + 1;
            next.add(child);
        }
        population.clear();
        population.addAll(next);
    }

    private Genome tournament() {
        Genome best = population.get(rng.nextInt(population.size()));
        for (int i = 0; i < 2; i++) {
            Genome candidate = population.get(rng.nextInt(population.size()));
            if (candidate.fitness > best.fitness) {
                best = candidate;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ state

    public String key() {
        return key;
    }

    public Blueprint blueprint() {
        return blueprint;
    }

    public Goal goal() {
        return goal;
    }

    public EvolutionSettings settings() {
        return settings;
    }

    public int[] layers() {
        return layers.clone();
    }

    public int generation() {
        return generation;
    }

    /** Index of the current leader inside the population (0-based). */
    public int individual() {
        return leaderIndex();
    }

    public int populationSize() {
        return population.size();
    }

    public int evaluated() {
        int done = 0;
        for (Trial trial : trials) {
            if (trial.finished()) {
                done++;
            }
        }
        return done;
    }

    /** Share of the generation already simulated (0..1). */
    public double progress() {
        if (trials.isEmpty()) {
            return 0;
        }
        double value = 0;
        for (Trial trial : trials) {
            value += trial.progress();
        }
        return Math.max(0, Math.min(1, value / trials.size()));
    }

    /** The trial of the current leader, or {@code null} while the run is idle. */
    public Trial trial() {
        Trial trial = trialAt(leaderIndex());
        if (trial != null) {
            return trial;
        }
        return trials.isEmpty() ? null : trials.get(0);
    }

    public List<Trial> trials() {
        return Collections.unmodifiableList(trials);
    }

    public Trial trialAt(int index) {
        if (trials.isEmpty()) {
            return null;
        }
        int safe = Math.max(0, Math.min(trials.size() - 1, index));
        return trials.get(safe);
    }

    public Genome genomeAt(int index) {
        if (population.isEmpty()) {
            return null;
        }
        int safe = Math.max(0, Math.min(population.size() - 1, index));
        return population.get(safe);
    }

    /** Live 1-based rank of an individual by fitness, used by the inspector. */
    public int rankOf(int index) {
        Trial trial = trialAt(index);
        if (trial == null) {
            return Math.max(1, Math.min(index + 1, population.size()));
        }
        double fitness = trial.fitness();
        int rank = 1;
        for (Trial other : trials) {
            if (other != trial && other.fitness() > fitness + 1e-9) {
                rank++;
            }
        }
        return rank;
    }

    /** Live leader index (best fitness right now). */
    public int leaderIndex() {
        if (trials.isEmpty()) {
            return Math.max(0, Math.min(leaderIndex, Math.max(0, population.size() - 1)));
        }
        int best = 0;
        double bestFitness = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < trials.size(); i++) {
            double fitness = trials.get(i).fitness();
            if (fitness > bestFitness) {
                bestFitness = fitness;
                best = i;
            }
        }
        leaderIndex = best;
        return best;
    }

    public Genome currentGenome() {
        Trial trial = trial();
        if (trial != null) {
            return trial.genome();
        }
        return population.isEmpty() ? null : population.get(0);
    }

    public double currentFitness() {
        Trial trial = trial();
        if (trial != null) {
            return trial.fitness();
        }
        return lastBest;
    }

    public double lastBest() {
        return lastBest;
    }

    public double lastAverage() {
        return lastAverage;
    }

    public Genome bestEver() {
        return bestEver;
    }

    public double bestEverFitness() {
        return bestEverFitness;
    }

    public List<Double> historyBest() {
        return Collections.unmodifiableList(historyBest);
    }

    public List<Double> historyAverage() {
        return Collections.unmodifiableList(historyAverage);
    }

    public int loadedGeneration() {
        return loadedGeneration;
    }

    public long seed() {
        return seed;
    }

    // ------------------------------------------------------------------ persistence

    public Map<String, Object> toMap() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", FORMAT);
        root.put("key", key);
        root.put("goal", goal.id());
        root.put("seed", seed);
        root.put("generation", generation);
        root.put("settings", settings.toMap());
        List<Object> layerList = new ArrayList<>();
        for (int size : layers) {
            layerList.add(size);
        }
        root.put("layers", layerList);
        root.put("bestEverFitness", round(bestEverFitness));
        if (bestEver != null) {
            root.put("bestEver", bestEver.toMap());
        }
        List<Object> genomes = new ArrayList<>(population.size());
        for (Genome genome : population) {
            genomes.add(genome.toMap());
        }
        root.put("population", genomes);
        root.put("historyBest", doubles(historyBest));
        root.put("historyAverage", doubles(historyAverage));
        return root;
    }

    /** Restores a saved run into this instance. Returns false when the data is incompatible. */
    public boolean restore(Map<String, Object> root) {
        if (root == null) {
            return false;
        }
        EvolutionSettings stored = EvolutionSettings.fromMap(Json.obj(root.get("settings")));
        int[] storedLayers = ints(Json.arr(root.get("layers")));
        if (storedLayers.length != layers.length) {
            return false;
        }
        for (int i = 0; i < layers.length; i++) {
            if (storedLayers[i] != layers[i]) {
                return false;
            }
        }
        List<Object> genomeList = Json.arr(root.get("population"));
        if (genomeList.size() < MIN_POPULATION || genomeList.size() > MAX_POPULATION) {
            return false;
        }
        List<Genome> restored = new ArrayList<>(genomeList.size());
        for (Object value : genomeList) {
            try {
                Genome genome = Genome.fromMap(Json.obj(value));
                if (!genome.compatible(layers)) {
                    return false;
                }
                restored.add(genome);
            } catch (RuntimeException e) {
                return false;
            }
        }
        Genome restoredBest = null;
        Map<String, Object> bestMap = Json.obj(root.get("bestEver"));
        if (!bestMap.isEmpty()) {
            try {
                Genome candidate = Genome.fromMap(bestMap);
                if (candidate.compatible(layers)) {
                    restoredBest = candidate;
                }
            } catch (RuntimeException ignored) {
                // A broken champion must not discard the whole population.
            }
        }

        settings.population = restored.size();
        settings.hidden = layers.length > 2 ? layers[1] : 0;
        settings.mutationRate = stored.mutationRate;
        settings.mutationAmount = stored.mutationAmount;
        settings.trialSeconds = stored.trialSeconds;
        settings.clamp();

        clearTrials();
        population.clear();
        population.addAll(restored);
        historyBest.clear();
        historyAverage.clear();
        for (Object value : Json.arr(root.get("historyBest"))) {
            if (value instanceof Number n) {
                historyBest.add(n.doubleValue());
            }
        }
        for (Object value : Json.arr(root.get("historyAverage"))) {
            if (value instanceof Number n) {
                historyAverage.add(n.doubleValue());
            }
        }
        generation = Math.max(0, Json.i(root, "generation", 0));
        evaluated = 0;
        bestEver = restoredBest;
        bestEverFitness = Math.max(0, Json.num(root, "bestEverFitness", 0));
        lastBest = historyBest.isEmpty() ? bestEverFitness : historyBest.get(historyBest.size() - 1);
        lastAverage = historyAverage.isEmpty() ? 0 : historyAverage.get(historyAverage.size() - 1);
        seed = (long) Json.num(root, "seed", seed);
        loadedGeneration = generation;
        running = false;
        leaderIndex = 0;
        return true;
    }

    private static List<Object> doubles(List<Double> values) {
        List<Object> list = new ArrayList<>(values.size());
        for (double value : values) {
            list.add(round(value));
        }
        return list;
    }

    private static int[] ints(List<Object> values) {
        int[] result = new int[values.size()];
        for (int i = 0; i < result.length; i++) {
            Object value = values.get(i);
            result[i] = value instanceof Number n ? n.intValue() : 0;
        }
        return result;
    }

    private static double round(double value) {
        return Math.rint(value * 1_000_000.0) / 1_000_000.0;
    }
}
