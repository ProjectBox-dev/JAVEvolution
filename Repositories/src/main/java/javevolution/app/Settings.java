package javevolution.app;

import javevolution.io.Json;
import javevolution.util.Fs;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** User settings persisted to Save/settings.json. */
public final class Settings {
    public static final int FORMAT = 1;

    public static final String DEFAULT_ACCENT = "teal";

    public String lang = "ru";
    public double uiScale = 1.0;
    public String accent = DEFAULT_ACCENT;
    public int windowW = 1440;
    public int windowH = 880;
    public boolean maximized = false;
    public String fontUi = "";
    public String fontDisplay = "";
    public boolean systemFont = false;
    public boolean sound = true;
    public double volume = 0.7;
    /** Alpha of non-focused creatures in the lab (0.03..1). */
    public double labGhostOpacity = 0.18;
    /** Follow the current leader instead of a manually chosen individual. */
    public boolean labAutoFocus = true;

    public static Settings defaults() {
        return new Settings();
    }

    public static Settings load(Path file) {
        Settings s = new Settings();
        String text = Fs.readOrNull(file);
        if (text == null) {
            return s;
        }
        try {
            Map<String, Object> root = Json.obj(Json.parse(text));
            s.lang = Json.str(root, "language", s.lang);
            if (!s.lang.equals("ru") && !s.lang.equals("en")) {
                s.lang = "ru";
            }
            s.uiScale = Json.num(root, "uiScale", s.uiScale);
            if (s.uiScale < 0.75 || s.uiScale > 1.5) {
                s.uiScale = 1.0;
            }
            s.accent = Json.str(root, "accent", s.accent);
            s.sound = Json.bool(root, "sound", s.sound);
            s.volume = Json.num(root, "volume", s.volume);

            Map<String, Object> win = Json.obj(root.get("window"));
            s.windowW = Json.i(win, "w", s.windowW);
            s.windowH = Json.i(win, "h", s.windowH);
            s.maximized = Json.bool(win, "maximized", s.maximized);

            Map<String, Object> fonts = Json.obj(root.get("fonts"));
            s.fontUi = Json.str(fonts, "ui", s.fontUi);
            s.fontDisplay = Json.str(fonts, "display", s.fontDisplay);
            s.systemFont = Json.bool(fonts, "useSystem", s.systemFont);

            Map<String, Object> lab = Json.obj(root.get("lab"));
            s.labGhostOpacity = Json.num(lab, "ghostOpacity", s.labGhostOpacity);
            s.labAutoFocus = Json.bool(lab, "autoFocus", s.labAutoFocus);
        } catch (Exception ignored) {
            // Corrupted settings must never break startup.
        }
        s.labGhostOpacity = Math.max(0.03, Math.min(1.0, s.labGhostOpacity));
        return s;
    }

    public void save(Path file) {
        try {
            Fs.writeAtomic(file, Json.write(toMap()));
        } catch (Exception ignored) {
        }
    }

    public Map<String, Object> toMap() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("formatVersion", FORMAT);
        root.put("application", "JAVEvolution");
        root.put("language", lang);
        root.put("uiScale", uiScale);
        root.put("accent", accent);
        root.put("sound", sound);
        root.put("volume", volume);

        Map<String, Object> win = new LinkedHashMap<>();
        win.put("w", windowW);
        win.put("h", windowH);
        win.put("maximized", maximized);
        root.put("window", win);

        Map<String, Object> fonts = new LinkedHashMap<>();
        fonts.put("ui", fontUi);
        fonts.put("display", fontDisplay);
        fonts.put("useSystem", systemFont);
        root.put("fonts", fonts);

        Map<String, Object> lab = new LinkedHashMap<>();
        lab.put("ghostOpacity", labGhostOpacity);
        lab.put("autoFocus", labAutoFocus);
        root.put("lab", lab);
        return root;
    }
}
