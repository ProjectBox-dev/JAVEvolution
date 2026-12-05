package javevolution.evolution;

import javevolution.io.Json;
import javevolution.util.Ease;

import java.util.LinkedHashMap;
import java.util.Map;

/** Tunable parameters of an evolution run. */
public final class EvolutionSettings {
    public int population = 20;
    public int hidden = 10;
    public double mutationRate = 0.08;
    public double mutationAmount = 0.28;
    public double trialSeconds = 10.0;

    public EvolutionSettings copy() {
        EvolutionSettings copy = new EvolutionSettings();
        copy.population = population;
        copy.hidden = hidden;
        copy.mutationRate = mutationRate;
        copy.mutationAmount = mutationAmount;
        copy.trialSeconds = trialSeconds;
        return copy;
    }

    public void clamp() {
        population = Ease.clamp(population, EvolutionRun.MIN_POPULATION, EvolutionRun.MAX_POPULATION);
        hidden = Ease.clamp(hidden, EvolutionRun.MIN_HIDDEN, EvolutionRun.MAX_HIDDEN);
        mutationRate = Ease.clamp(mutationRate, 0.01, 0.40);
        mutationAmount = Ease.clamp(mutationAmount, 0.02, 1.0);
        trialSeconds = Ease.clamp(trialSeconds, EvolutionRun.MIN_TRIAL, EvolutionRun.MAX_TRIAL);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("population", population);
        root.put("hidden", hidden);
        root.put("mutationRate", round(mutationRate));
        root.put("mutationAmount", round(mutationAmount));
        root.put("trialSeconds", round(trialSeconds));
        return root;
    }

    public static EvolutionSettings fromMap(Map<String, Object> root) {
        EvolutionSettings settings = new EvolutionSettings();
        if (root == null) {
            return settings;
        }
        settings.population = Json.i(root, "population", settings.population);
        settings.hidden = Json.i(root, "hidden", settings.hidden);
        settings.mutationRate = Json.num(root, "mutationRate", settings.mutationRate);
        settings.mutationAmount = Json.num(root, "mutationAmount", settings.mutationAmount);
        settings.trialSeconds = Json.num(root, "trialSeconds", settings.trialSeconds);
        settings.clamp();
        return settings;
    }

    private static double round(double value) {
        return Math.rint(value * 1_000_000.0) / 1_000_000.0;
    }
}
