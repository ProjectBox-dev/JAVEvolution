package javevolution.neural;

import javevolution.io.Json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Evolvable set of network parameters. A genome knows its layer topology so it can
 * be validated after loading and safely combined only with compatible genomes.
 */
public final class Genome {
    public int[] layers;
    public double[] weights;
    public double[] biases;
    public double fitness;
    public int generation;

    public Genome(int[] layers) {
        if (layers == null || layers.length < 2) {
            throw new IllegalArgumentException("a genome needs at least two layers");
        }
        this.layers = layers.clone();
        this.weights = new double[Brain.weightCount(this.layers)];
        this.biases = new double[Brain.biasCount(this.layers)];
    }

    public static Genome random(int[] layers, Random rng) {
        Genome genome = new Genome(layers);
        for (int l = 1; l < layers.length; l++) {
            int prev = layers[l - 1];
            int count = layers[l];
            double scale = Math.sqrt(2.0 / Math.max(1, prev));
            int base = offset(layers, l);
            for (int j = 0; j < count; j++) {
                for (int i = 0; i < prev; i++) {
                    genome.weights[base + j * prev + i] = clamp(rng.nextGaussian() * scale);
                }
            }
        }
        int biasBase = 0;
        for (int l = 1; l < layers.length; l++) {
            for (int j = 0; j < layers[l]; j++) {
                genome.biases[biasBase + j] = rng.nextGaussian() * 0.08;
            }
            biasBase += layers[l];
        }
        return genome;
    }

    public Genome copy() {
        Genome copy = new Genome(layers);
        System.arraycopy(weights, 0, copy.weights, 0, weights.length);
        System.arraycopy(biases, 0, copy.biases, 0, biases.length);
        copy.fitness = fitness;
        copy.generation = generation;
        return copy;
    }

    public boolean compatible(int[] other) {
        if (other == null || other.length != layers.length) {
            return false;
        }
        for (int i = 0; i < layers.length; i++) {
            if (layers[i] != other[i]) {
                return false;
            }
        }
        return true;
    }

    /** Mutates a random subset of the parameters in place. */
    public void mutate(double rate, double amount, Random rng) {
        double probability = Math.max(0, Math.min(1, rate));
        double strength = Math.max(0, amount);
        for (int i = 0; i < weights.length; i++) {
            if (rng.nextDouble() >= probability) {
                continue;
            }
            if (rng.nextDouble() < 0.06) {
                weights[i] = clamp(rng.nextGaussian() * 0.6);
            } else {
                weights[i] = clamp(weights[i] + rng.nextGaussian() * strength);
            }
        }
        double biasRate = probability * 0.5;
        for (int i = 0; i < biases.length; i++) {
            if (rng.nextDouble() < biasRate) {
                biases[i] = clamp(biases[i] + rng.nextGaussian() * strength * 0.5);
            }
        }
    }

    /** Uniform crossover: every gene is taken from one of the parents. */
    public static Genome crossover(Genome a, Genome b, Random rng) {
        if (a == null) {
            return b == null ? null : b.copy();
        }
        if (b == null || !a.compatible(b.layers)) {
            return a.copy();
        }
        Genome child = new Genome(a.layers);
        for (int i = 0; i < child.weights.length; i++) {
            child.weights[i] = rng.nextBoolean() ? a.weights[i] : b.weights[i];
        }
        for (int i = 0; i < child.biases.length; i++) {
            child.biases[i] = rng.nextBoolean() ? a.biases[i] : b.biases[i];
        }
        return child;
    }

    public boolean valid() {
        if (layers == null || layers.length < 2) {
            return false;
        }
        for (int size : layers) {
            if (size <= 0 || size > 512) {
                return false;
            }
        }
        return weights != null && weights.length == Brain.weightCount(layers)
                && biases != null && biases.length == Brain.biasCount(layers);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> root = new LinkedHashMap<>();
        List<Object> layerList = new ArrayList<>(layers.length);
        for (int size : layers) {
            layerList.add(size);
        }
        root.put("layers", layerList);
        List<Object> weightList = new ArrayList<>(weights.length);
        for (double value : weights) {
            weightList.add(round(value));
        }
        root.put("weights", weightList);
        List<Object> biasList = new ArrayList<>(biases.length);
        for (double value : biases) {
            biasList.add(round(value));
        }
        root.put("biases", biasList);
        root.put("fitness", round(fitness));
        root.put("generation", generation);
        return root;
    }

    public String toJson() {
        return Json.writeCompact(toMap());
    }

    public static Genome fromJson(String text) {
        return fromMap(Json.obj(Json.parse(text)));
    }

    public static Genome fromMap(Map<String, Object> root) {
        if (root == null) {
            throw new IllegalArgumentException("empty genome");
        }
        List<Object> layerList = Json.arr(root.get("layers"));
        if (layerList.size() < 2) {
            throw new IllegalArgumentException("genome layers missing");
        }
        int[] layers = new int[layerList.size()];
        for (int i = 0; i < layers.length; i++) {
            Object value = layerList.get(i);
            layers[i] = value instanceof Number n ? n.intValue() : 0;
        }
        Genome genome = new Genome(layers);
        List<Object> weightList = Json.arr(root.get("weights"));
        List<Object> biasList = Json.arr(root.get("biases"));
        if (weightList.size() != genome.weights.length || biasList.size() != genome.biases.length) {
            throw new IllegalArgumentException("genome parameter count mismatch");
        }
        for (int i = 0; i < genome.weights.length; i++) {
            genome.weights[i] = number(weightList.get(i));
        }
        for (int i = 0; i < genome.biases.length; i++) {
            genome.biases[i] = number(biasList.get(i));
        }
        genome.fitness = Json.num(root, "fitness", 0);
        genome.generation = Json.i(root, "generation", 0);
        if (!genome.valid()) {
            throw new IllegalArgumentException("invalid genome");
        }
        return genome;
    }

    private static int offset(int[] layers, int layer) {
        int offset = 0;
        for (int l = 1; l < layer; l++) {
            offset += layers[l - 1] * layers[l];
        }
        return offset;
    }

    private static double number(Object value) {
        return value instanceof Number n ? n.doubleValue() : 0;
    }

    private static double clamp(double value) {
        if (!Double.isFinite(value)) {
            return 0;
        }
        return Math.max(-4, Math.min(4, value));
    }

    private static double round(double value) {
        return Math.rint(value * 1_000_000.0) / 1_000_000.0;
    }
}
