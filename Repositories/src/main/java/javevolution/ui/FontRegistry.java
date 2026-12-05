package javevolution.ui;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.font.FontRenderContext;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Loads external fonts from the portable fonts folder and maps them to UI roles.
 * Falls back to a system font whenever files are missing or lack Cyrillic glyphs.
 */
public final class FontRegistry {
    private static final Map<String, Map<Integer, Font>> FAMILIES = new LinkedHashMap<>();
    private static final List<String> LOADED_FILES = new ArrayList<>();
    private static final List<Path> SCANNED_DIRS = new ArrayList<>();
    private static String uiFamily;
    private static String displayFamily;
    private static String systemFamily;
    private static Font systemBase;
    private static boolean usingSystem;
    private static String warning = "";

    private FontRegistry() {
    }

    public static void init(List<Path> dirs, String wantUi, String wantDisplay) {
        init(dirs, wantUi, wantDisplay, false);
    }

    public static void init(List<Path> dirs, String wantUi, String wantDisplay, boolean forceSystem) {
        FAMILIES.clear();
        LOADED_FILES.clear();
        SCANNED_DIRS.clear();
        warning = "";
        resolveSystemFont();

        for (Path dir : dirs) {
            if (dir == null) {
                continue;
            }
            SCANNED_DIRS.add(dir);
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (Stream<Path> stream = Files.list(dir)) {
                List<Path> files = stream
                        .filter(Files::isRegularFile)
                        .filter(p -> {
                            String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                            return n.endsWith(".ttf") || n.endsWith(".otf") || n.endsWith(".ttc");
                        })
                        .sorted()
                        .toList();
                for (Path file : files) {
                    load(file);
                }
            } catch (Exception e) {
                warning = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            }
        }

        if (forceSystem) {
            usingSystem = true;
            uiFamily = null;
            displayFamily = null;
            return;
        }
        usingSystem = false;
        chooseRoles(wantUi, wantDisplay);
    }

    public static boolean usingSystemFont() {
        return usingSystem;
    }

    private static void load(Path file) {
        try {
            Font f = Font.createFont(Font.TRUETYPE_FONT, file.toFile());
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(f);
            @SuppressWarnings("unused")
            FontRenderContext ignored = new FontRenderContext(null, true, true);
            String family = f.getFamily(Locale.ROOT);
            int weight = guessWeight(file.getFileName().toString(), f);
            FAMILIES.computeIfAbsent(family, k -> new LinkedHashMap<>()).putIfAbsent(weight, f);
            LOADED_FILES.add(file.getFileName().toString());
        } catch (Exception e) {
            warning = "Font not loaded: " + file.getFileName();
        }
    }

    private static int guessWeight(String filename, Font font) {
        String n = filename.toLowerCase(Locale.ROOT);
        if (n.contains("thin")) return 100;
        if (n.contains("extralight") || n.contains("extra-light")) return 200;
        if (n.contains("light")) return 300;
        if (n.contains("semibold") || n.contains("semi-bold") || n.contains("demibold") || n.contains("demi")) return 600;
        if (n.contains("extrabold") || n.contains("extra-bold")) return 800;
        if (n.contains("black") || n.contains("heavy")) return 900;
        if (n.contains("medium")) return 500;
        if (n.contains("bold")) return 700;
        int style = font.getStyle();
        if ((style & Font.BOLD) != 0) {
            return 700;
        }
        return 400;
    }

    private static void resolveSystemFont() {
        List<String> available = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames(Locale.ROOT));
        systemFamily = available.contains("Segoe UI") ? "Segoe UI" : Font.SANS_SERIF;
        systemBase = new Font(systemFamily, Font.PLAIN, 14);
    }

    private static void chooseRoles(String wantUi, String wantDisplay) {
        List<String> fams = new ArrayList<>(FAMILIES.keySet());
        String ui = null;
        String display = null;

        if (wantUi != null && !wantUi.isBlank() && FAMILIES.containsKey(wantUi)) {
            ui = wantUi;
        }
        if (wantDisplay != null && !wantDisplay.isBlank() && FAMILIES.containsKey(wantDisplay)) {
            display = wantDisplay;
        }
        if (display == null) {
            for (String fam : fams) {
                String low = fam.toLowerCase(Locale.ROOT);
                if (low.contains("display") || low.contains("heading") || low.contains("title")) {
                    display = fam;
                    break;
                }
            }
        }
        if (ui == null) {
            // The bundled interface font takes priority over filename heuristics.
            for (String fam : fams) {
                if (fam.toLowerCase(Locale.ROOT).contains("classic console")) {
                    ui = fam;
                    break;
                }
            }
        }
        if (display == null && ui != null) {
            display = ui;
        }
        if (display == null && !fams.isEmpty()) {
            display = fams.get(0);
        }
        if (ui == null) {
            for (String fam : fams) {
                String low = fam.toLowerCase(Locale.ROOT);
                if (!fam.equals(display) && (low.contains("text") || low.contains("body") || low.contains("ui")
                        || low.contains("sans") || low.contains("inter"))) {
                    ui = fam;
                    break;
                }
            }
        }
        if (ui == null) {
            ui = display;
        }
        uiFamily = ui;
        displayFamily = display;
    }

    private static Font nearest(Map<Integer, Font> faces, int weight) {
        if (faces == null || faces.isEmpty()) {
            return null;
        }
        if (faces.containsKey(weight)) {
            return faces.get(weight);
        }
        Font best = null;
        int bestDelta = Integer.MAX_VALUE;
        for (Map.Entry<Integer, Font> e : faces.entrySet()) {
            int delta = Math.abs(e.getKey() - weight);
            if (delta < bestDelta) {
                bestDelta = delta;
                best = e.getValue();
            }
        }
        return best;
    }

    private static boolean needsCyrillic() {
        return "ru".equals(Lang.code());
    }

    private static Font fallback(float size, int weight) {
        int style = weight >= 600 ? Font.BOLD : Font.PLAIN;
        return systemBase.deriveFont(style, Math.max(8f, size));
    }

    private static boolean hasBoldFace(String family) {
        Map<Integer, Font> faces = FAMILIES.get(family);
        if (faces == null) {
            return false;
        }
        for (int weight : faces.keySet()) {
            if (weight >= 600) {
                return true;
            }
        }
        return false;
    }

    private static Font pick(String family, int weight, float size) {
        if (family != null) {
            Font base = nearest(FAMILIES.get(family), weight);
            if (base != null) {
                if (!needsCyrillic() || base.canDisplay('Я')) {
                    float px = Math.max(8f, size);
                    if (weight >= 600 && !hasBoldFace(family)) {
                        return base.deriveFont(Font.BOLD, px);
                    }
                    return base.deriveFont(px);
                }
            }
        }
        return fallback(size, weight);
    }

    public static Font ui(float size) {
        return pick(uiFamily, 400, size);
    }

    public static Font uiMedium(float size) {
        return pick(uiFamily, 500, size);
    }

    public static Font uiBold(float size) {
        return pick(uiFamily, 700, size);
    }

    public static Font display(float size) {
        return pick(displayFamily, 600, size);
    }

    public static Font displayBold(float size) {
        return pick(displayFamily, 800, size);
    }

    public static Font mono(float size) {
        return new Font("Consolas", Font.PLAIN, Math.max(8, Math.round(size)));
    }

    public static List<String> loadedFamilies() {
        return List.copyOf(FAMILIES.keySet());
    }

    public static List<String> loadedFiles() {
        return List.copyOf(LOADED_FILES);
    }

    public static List<Path> scannedDirs() {
        return List.copyOf(SCANNED_DIRS);
    }

    public static String warning() {
        return warning;
    }

    public static String uiFamilyName() {
        return uiFamily == null ? systemFamily : uiFamily;
    }

    public static String displayFamilyName() {
        return displayFamily == null ? systemFamily : displayFamily;
    }
}
