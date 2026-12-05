package javevolution.creature;

import javevolution.app.DataPaths;
import javevolution.util.Fs;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Reads and writes creature blueprints in the portable Save/blueprints folder. */
public final class BlueprintStore {
    public record Entry(Path file, String slug, String name, long updated,
                        int parts, int connectors) {
        public String dateText() {
            return Blueprint.formatDate(updated);
        }
    }

    private final Path dir;

    public BlueprintStore() {
        this(DataPaths.blueprintsDir());
    }

    public BlueprintStore(Path dir) {
        this.dir = dir;
        Fs.ensureDir(dir);
    }

    public Path dir() {
        return dir;
    }

    public List<Entry> list() {
        List<Entry> entries = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            return entries;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.json")) {
            for (Path file : stream) {
                try {
                    Blueprint blueprint = Blueprint.fromJson(Files.readString(file));
                    String slug = file.getFileName().toString();
                    if (slug.toLowerCase(Locale.ROOT).endsWith(".json")) {
                        slug = slug.substring(0, slug.length() - 5);
                    }
                    entries.add(new Entry(file, slug, blueprint.name, blueprint.updatedAt,
                            blueprint.parts.size(), blueprint.connectors.size()));
                } catch (Exception ignored) {
                    // Skip broken or foreign JSON files instead of breaking the library.
                }
            }
        } catch (IOException ignored) {
        }
        entries.sort(Comparator.comparingLong(Entry::updated).reversed()
                .thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER));
        return entries;
    }

    public Blueprint load(Path file) throws IOException {
        return Blueprint.fromJson(Files.readString(file));
    }

    /** Saves the blueprint and returns the file it was written to. */
    public Path save(Blueprint blueprint) throws IOException {
        if (blueprint == null) {
            throw new IOException("blueprint is null");
        }
        blueprint.sanitize();
        if (blueprint.id == null || blueprint.id.isBlank()) {
            blueprint.id = uniqueSlug(blueprint.name);
        }
        Path file = dir.resolve(blueprint.id + ".json");
        blueprint.updatedAt = System.currentTimeMillis();
        Fs.writeAtomic(file, blueprint.toJson());
        return file;
    }

    public boolean delete(Path file) {
        try {
            return file != null && Files.deleteIfExists(file);
        } catch (IOException e) {
            return false;
        }
    }

    public boolean delete(Entry entry) {
        return entry != null && delete(entry.file());
    }

    private String uniqueSlug(String name) {
        String base = slugify(name);
        String candidate = base;
        int suffix = 2;
        while (Files.exists(dir.resolve(candidate + ".json"))) {
            candidate = base + "-" + suffix++;
            if (suffix > 999) {
                candidate = base + "-" + System.currentTimeMillis();
                break;
            }
        }
        return candidate;
    }

    public static String slugify(String name) {
        String source = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder(source.length());
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9') {
                out.append(c);
                continue;
            }
            if (c == ' ' || c == '-' || c == '_' || c == '.') {
                out.append('-');
                continue;
            }
            String translit = translit(c);
            if (!translit.isEmpty()) {
                out.append(translit);
            }
        }
        String slug = out.toString().replaceAll("-{2,}", "-").replaceAll("^-|-$", "");
        if (slug.isBlank()) {
            slug = "creature";
        }
        return slug.length() > 42 ? slug.substring(0, 42).replaceAll("-$", "") : slug;
    }

    private static String translit(char c) {
        return switch (c) {
            case 'а' -> "a";
            case 'б' -> "b";
            case 'в' -> "v";
            case 'г' -> "g";
            case 'д' -> "d";
            case 'е', 'ё', 'э' -> "e";
            case 'ж' -> "zh";
            case 'з' -> "z";
            case 'и' -> "i";
            case 'й' -> "y";
            case 'к' -> "k";
            case 'л' -> "l";
            case 'м' -> "m";
            case 'н' -> "n";
            case 'о' -> "o";
            case 'п' -> "p";
            case 'р' -> "r";
            case 'с' -> "s";
            case 'т' -> "t";
            case 'у' -> "u";
            case 'ф' -> "f";
            case 'х' -> "h";
            case 'ц' -> "ts";
            case 'ч' -> "ch";
            case 'ш' -> "sh";
            case 'щ' -> "sch";
            case 'ы' -> "y";
            case 'ю' -> "yu";
            case 'я' -> "ya";
            default -> "";
        };
    }
}
