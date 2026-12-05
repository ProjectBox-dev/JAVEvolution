package javevolution.ui;

import java.awt.Color;
import java.awt.Font;
import java.util.LinkedHashMap;
import java.util.Map;

/** Palette, typography and metrics for the whole custom-drawn interface. */
public final class Theme {
    public static final Color BG = new Color(0x0C0F15);
    public static final Color BG_TOP = new Color(0x11161F);
    public static final Color BG_BOTTOM = new Color(0x090B10);
    public static final Color SURFACE = new Color(0x151B26);
    public static final Color SURFACE_HI = new Color(0x1D2534);
    public static final Color SURFACE_LO = new Color(0x10141C);
    public static final Color LINE = new Color(255, 255, 255, 22);
    public static final Color LINE_STRONG = new Color(255, 255, 255, 40);
    public static final Color TEXT = new Color(0xE9EFF8);
    public static final Color TEXT_DIM = new Color(0x94A1B6);
    public static final Color TEXT_FAINT = new Color(0x5E6B80);
    public static final Color DANGER = new Color(0xFF6B6B);
    public static final Color WARN = new Color(0xF5A65B);
    public static final Color INK = new Color(0x07100A);

    private static final Map<String, Accent> ACCENTS = new LinkedHashMap<>();
    private static String accentId = "teal";
    public static double scale = 1.0;

    static {
        ACCENTS.put("teal", new Accent("teal", "accent.teal", new Color(0x3DDC97)));
        ACCENTS.put("cyan", new Accent("cyan", "accent.cyan", new Color(0x4CC9F0)));
        ACCENTS.put("lime", new Accent("lime", "accent.lime", new Color(0xB8E986)));
        ACCENTS.put("amber", new Accent("amber", "accent.amber", new Color(0xF5A65B)));
        ACCENTS.put("violet", new Accent("violet", "accent.violet", new Color(0xA78BFA)));
    }

    private Theme() {
    }

    public record Accent(String id, String nameKey, Color color) {
    }

    public static void setAccent(String id) {
        if (id != null && ACCENTS.containsKey(id)) {
            accentId = id;
        }
    }

    public static String accentId() {
        return accentId;
    }

    public static Accent accentOption() {
        return ACCENTS.getOrDefault(accentId, ACCENTS.get("teal"));
    }

    public static Iterable<Accent> accents() {
        return ACCENTS.values();
    }

    public static Color accent() {
        return accentOption().color();
    }

    public static Color accent(float alpha) {
        return alpha(accent(), alpha);
    }

    public static Color accentBright() {
        return mix(accent(), Color.WHITE, 0.3);
    }

    public static Color accentDark() {
        return mix(accent(), Color.BLACK, 0.45);
    }

    public static Color alpha(Color c, double alpha) {
        int a = (int) Math.round(Math.max(0, Math.min(1, alpha)) * 255);
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    public static Color mix(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t),
                (int) Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t));
    }

    public static int s(double value) {
        return (int) Math.round(value * scale);
    }

    public static float sf(double value) {
        return (float) (value * scale);
    }

    public static Font ui(float size) {
        return FontRegistry.ui(sf(size));
    }

    public static Font uiMedium(float size) {
        return FontRegistry.uiMedium(sf(size));
    }

    public static Font uiBold(float size) {
        return FontRegistry.uiBold(sf(size));
    }

    public static Font display(float size) {
        return FontRegistry.display(sf(size));
    }

    public static Font displayBold(float size) {
        return FontRegistry.displayBold(sf(size));
    }

    public static Font mono(float size) {
        return FontRegistry.mono(sf(size));
    }
}
