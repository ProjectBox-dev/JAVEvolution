package javevolution.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Drawing helpers shared by every custom-painted widget and screen. */
public final class PaintUtil {
    private PaintUtil() {
    }

    public static void setup(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    public static RoundRectangle2D roundRect(double x, double y, double w, double h, double r) {
        double radius = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        return new RoundRectangle2D.Double(x, y, w, h, radius * 2, radius * 2);
    }

    public static void fillRound(Graphics2D g, double x, double y, double w, double h, double r, Color color) {
        g.setColor(color);
        g.fill(roundRect(x, y, w, h, r));
    }

    public static void strokeRound(Graphics2D g, double x, double y, double w, double h, double r,
                                   Color color, double lineWidth) {
        g.setColor(color);
        g.setStroke(new BasicStroke((float) Math.max(0.6, lineWidth)));
        g.draw(roundRect(x, y, w, h, r));
    }

    public static void fillRoundGradient(Graphics2D g, double x, double y, double w, double h, double r,
                                         Color top, Color bottom) {
        Shape shape = roundRect(x, y, w, h, r);
        g.setPaint(new GradientPaint((float) x, (float) y, top, (float) x, (float) (y + h), bottom));
        g.fill(shape);
    }

    public static void shadow(Graphics2D g, double x, double y, double w, double h, double r, double strength) {
        int layers = 7;
        for (int i = layers; i >= 1; i--) {
            double spread = i * 2.4;
            double alpha = strength * 5.0 / i;
            fillRound(g, x - spread * 0.45, y - spread * 0.25 + 3,
                    w + spread * 0.9, h + spread * 0.9, r + spread,
                    new Color(0, 0, 0, (int) Math.min(42, alpha)));
        }
    }

    public static void card(Graphics2D g, double x, double y, double w, double h, double r) {
        shadow(g, x, y, w, h, r, 1.0);
        fillRoundGradient(g, x, y, w, h, r, Theme.SURFACE, Theme.mix(Theme.SURFACE, Theme.BG, 0.35));
        strokeRound(g, x, y, w, h, r, Theme.LINE, 1);
        g.setColor(new Color(255, 255, 255, 9));
        g.setStroke(new BasicStroke(1f));
        g.draw(new Line2D.Double(x + r, y + 0.5, x + w - r, y + 0.5));
    }

    public static void pill(Graphics2D g, double x, double y, double w, double h, Color bg) {
        fillRound(g, x, y, w, Math.max(h, w), h / 2, bg);
    }

    public static void text(Graphics2D g, String text, double x, double baseline, Font font, Color color) {
        if (text == null) {
            return;
        }
        g.setFont(font);
        g.setColor(color);
        g.drawString(text, (float) x, (float) baseline);
    }

    public static void textCenter(Graphics2D g, String text, double centerX, double baseline, Font font, Color color) {        if (text == null) {
            return;
        }
        g.setFont(font);
        g.setColor(color);
        FontMetrics fm = g.getFontMetrics();
        float x = (float) (centerX - fm.stringWidth(text) / 2.0);
        g.drawString(text, x, (float) baseline);
    }

    public static void textRight(Graphics2D g, String text, double rightX, double baseline, Font font, Color color) {
        if (text == null) {
            return;
        }
        g.setFont(font);
        g.setColor(color);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, (float) (rightX - fm.stringWidth(text)), (float) baseline);
    }

    public static double textWidth(Graphics2D g, String text, Font font) {        g.setFont(font);
        return g.getFontMetrics().stringWidth(text == null ? "" : text);
    }

    public static void centerText(Graphics2D g, String text, double cx, double cy, Font font, Color color) {
        if (text == null) {
            return;
        }
        g.setFont(font);
        g.setColor(color);
        FontMetrics fm = g.getFontMetrics();
        double baseline = cy + (fm.getAscent() - fm.getDescent()) / 2.0;
        g.drawString(text, (float) (cx - fm.stringWidth(text) / 2.0), (float) baseline);
    }

    public static double lineHeight(Graphics2D g, Font font) {
        g.setFont(font);
        return g.getFontMetrics().getHeight();
    }

    public static double ascent(Graphics2D g, Font font) {
        g.setFont(font);
        return g.getFontMetrics().getAscent();
    }

    /** Draws text with extra letter spacing; returns the total advance. */
    public static double tracked(Graphics2D g, String text, double x, double baseline,
                                 Font font, Color color, double tracking) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        g.setFont(font);
        g.setColor(color);
        FontMetrics fm = g.getFontMetrics();
        double cx = x;
        for (int i = 0; i < text.length(); i++) {
            String ch = text.substring(i, i + 1);
            g.drawString(ch, (float) cx, (float) baseline);
            cx += fm.stringWidth(ch) + tracking;
        }
        return cx - x - tracking;
    }

    public static String ellipsize(Graphics2D g, String text, Font font, double maxWidth) {
        if (text == null) {
            return "";
        }
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(text) <= maxWidth) {
            return text;
        }
        String dots = "…";
        int lo = 0;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (fm.stringWidth(text.substring(0, mid)) + fm.stringWidth(dots) <= maxWidth) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return text.substring(0, lo).trim() + dots;
    }

    public static List<String> wrap(Graphics2D g, String text, Font font, double maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return lines;
        }
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        for (String paragraph : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (fm.stringWidth(candidate) <= maxWidth || line.isEmpty()) {
                    line.setLength(0);
                    line.append(candidate);
                } else {
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                }
            }
            if (!line.isEmpty()) {
                lines.add(line.toString());
            }
        }
        return lines;
    }

    /** Draws wrapped text; returns the y coordinate of the last baseline plus half line height. */
    public static double drawWrapped(Graphics2D g, String text, double x, double firstBaseline,
                                     double maxWidth, Font font, Color color, double lineHeight, int maxLines) {
        List<String> lines = wrap(g, text, font, maxWidth);
        g.setFont(font);
        g.setColor(color);
        int count = Math.min(lines.size(), maxLines);
        for (int i = 0; i < count; i++) {
            String line = lines.get(i);
            if (i == count - 1 && lines.size() > maxLines) {
                line = ellipsize(g, line + "…", font, maxWidth);
            }
            g.drawString(line, (float) x, (float) (firstBaseline + i * lineHeight));
        }
        return firstBaseline + Math.max(0, count - 1) * lineHeight;
    }

    public static void glow(Graphics2D g, double cx, double cy, double radius, Color color) {
        if (radius <= 0 || color.getAlpha() <= 0) {
            return;
        }
        float[] fractions = {0f, 1f};
        Color center = new Color(color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha());
        Color edge = new Color(color.getRed(), color.getGreen(), color.getBlue(), 0);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) radius,
                fractions, new Color[]{center, edge}));
        g.fill(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2));
    }

    public static void check(Graphics2D g, double x, double y, double size, Color color) {
        Path2D p = new Path2D.Double();
        p.moveTo(x + size * 0.2, y + size * 0.55);
        p.lineTo(x + size * 0.42, y + size * 0.78);
        p.lineTo(x + size * 0.82, y + size * 0.28);
        g.setColor(color);
        g.setStroke(new BasicStroke((float) Math.max(1.2, size * 0.13), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(p);
    }

    public static void divider(Graphics2D g, double x1, double y1, double x2, double y2, Color color) {
        g.setColor(color);
        g.setStroke(new BasicStroke(1f));
        g.draw(new Line2D.Double(x1, y1, x2, y2));
    }

    public static Color withAlpha(Color c, double alpha) {
        return Theme.alpha(c, alpha);
    }
}
