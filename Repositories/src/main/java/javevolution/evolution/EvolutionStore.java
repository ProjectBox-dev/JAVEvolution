package javevolution.evolution;

import javevolution.app.DataPaths;
import javevolution.creature.Blueprint;
import javevolution.io.Json;
import javevolution.neural.Genome;
import javevolution.util.Fs;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persists training progress and champions in the portable Save folder:
 * Save/progress/&lt;creature&gt;-&lt;goal&gt;.json and Save/champions/&lt;creature&gt;-&lt;goal&gt;.json.
 */
public final class EvolutionStore {
    public static final int CHAMPION_FORMAT = 1;

    private final Path progressDir;
    private final Path championsDir;

    public EvolutionStore() {
        this(DataPaths.progressDir(), DataPaths.championsDir());
    }

    public EvolutionStore(Path progressDir, Path championsDir) {
        this.progressDir = progressDir;
        this.championsDir = championsDir;
        Fs.ensureDir(progressDir);
        Fs.ensureDir(championsDir);
    }

    public Path progressFile(String key, Goal goal) {
        return progressDir.resolve(fileName(key, goal));
    }

    public Path championFile(String key, Goal goal) {
        return championsDir.resolve(fileName(key, goal));
    }

    public boolean hasProgress(String key, Goal goal) {
        return Files.isRegularFile(progressFile(key, goal));
    }

    public boolean saveProgress(EvolutionRun run) {
        if (run == null) {
            return false;
        }
        try {
            Fs.writeAtomic(progressFile(run.key(), run.goal()), Json.writeCompact(run.toMap()));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public EvolutionRun loadProgress(String key, Blueprint blueprint, Goal goal,
                                     EvolutionSettings fallback) {
        String text = Fs.readOrNull(progressFile(key, goal));
        if (text == null) {
            return null;
        }
        try {
            Map<String, Object> root = Json.obj(Json.parse(text));
            EvolutionSettings stored = EvolutionSettings.fromMap(Json.obj(root.get("settings")));
            EvolutionSettings settings = stored == null ? fallback.copy() : stored;
            long seed = (long) Json.num(root, "seed", System.nanoTime());
            EvolutionRun run = new EvolutionRun(key, blueprint, goal, settings, seed);
            return run.restore(root) ? run : null;
        } catch (Exception e) {
            return null;
        }
    }

    public boolean deleteProgress(String key, Goal goal) {
        try {
            return Files.deleteIfExists(progressFile(key, goal));
        } catch (Exception e) {
            return false;
        }
    }

    /** Writes (or overwrites) the best genome for this creature and goal. */
    public boolean saveChampion(EvolutionRun run) {
        if (run == null || run.bestEver() == null) {
            return false;
        }
        try {
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("format", CHAMPION_FORMAT);
            root.put("key", run.key());
            root.put("name", run.blueprint().name);
            root.put("goal", run.goal().id());
            root.put("fitness", Math.rint(run.bestEverFitness() * 1_000_000.0) / 1_000_000.0);
            root.put("generation", run.generation());
            root.put("saved", System.currentTimeMillis());
            root.put("parts", run.blueprint().parts.size());
            root.put("muscles", Trial.muscleCount(run.blueprint()));
            root.put("layers", layers(run.layers()));
            root.put("duration", run.settings().trialSeconds);
            root.put("blueprint", run.blueprint().toMap());
            Genome champion = run.bestEver();
            root.put("genome", champion.toMap());
            root.put("historyBest", doubles(run.historyBest()));
            root.put("historyAverage", doubles(run.historyAverage()));
            Fs.writeAtomic(championFile(run.key(), run.goal()), Json.writeCompact(root));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** All readable champions, best fitness first. */
    public List<Champion> listChampions() {
        List<Champion> champions = new ArrayList<>();
        if (!Files.isDirectory(championsDir)) {
            return champions;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(championsDir, "*.json")) {
            for (Path file : stream) {
                Champion champion = Champion.load(file);
                if (champion != null) {
                    champions.add(withProgressHistory(champion));
                }
            }
        } catch (IOException ignored) {
        }
        champions.sort(Comparator.comparingDouble(Champion::fitness).reversed()
                .thenComparing(Comparator.comparingLong(Champion::saved).reversed()));
        return champions;
    }

    /** Older champion files have no history; borrow it from the matching progress file. */
    private Champion withProgressHistory(Champion champion) {
        if (!champion.historyBest().isEmpty() || !champion.historyAverage().isEmpty()) {
            return champion;
        }
        String text = Fs.readOrNull(progressFile(champion.key(), champion.goal()));
        if (text == null) {
            return champion;
        }
        try {
            Map<String, Object> root = Json.obj(Json.parse(text));
            List<Double> best = numbers(Json.arr(root.get("historyBest")));
            List<Double> average = numbers(Json.arr(root.get("historyAverage")));
            int generation = champion.generation();
            if (generation > 0) {
                best = trim(best, generation);
                average = trim(average, generation);
            }
            return champion.withHistory(best, average);
        } catch (Exception ignored) {
            return champion;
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

    private static List<Double> trim(List<Double> values, int max) {
        if (values.size() <= max) {
            return values;
        }
        return new ArrayList<>(values.subList(0, Math.max(0, max)));
    }

    public boolean deleteChampion(Champion champion) {
        try {
            return champion != null && Files.deleteIfExists(champion.file());
        } catch (IOException e) {
            return false;
        }
    }

    private static List<Object> doubles(List<Double> values) {
        List<Object> list = new ArrayList<>(values.size());
        for (double value : values) {
            list.add(Math.rint(value * 1_000_000.0) / 1_000_000.0);
        }
        return list;
    }

    private static java.util.List<Object> layers(int[] layers) {
        java.util.List<Object> list = new java.util.ArrayList<>(layers.length);
        for (int size : layers) {
            list.add(size);
        }
        return list;
    }

    private static String fileName(String key, Goal goal) {
        String safe = key == null ? "creature" : key.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9_-]+", "-")
                .replaceAll("-{2,}", "-")
                .replaceAll("^-|-$", "");
        if (safe.isBlank()) {
            safe = "creature";
        }
        return safe + "-" + goal.id() + ".json";
    }
}
