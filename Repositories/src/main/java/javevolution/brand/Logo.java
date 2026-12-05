package javevolution.brand;

import javevolution.ui.PaintUtil;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/** The JAVEvolution brand mark, drawn with Java2D so it stays crisp at every size. */
public final class Logo {
    public enum Style {
        CREATURE("A", "Существо из фигур", "Creature from shapes"),
        NEURAL("B", "Нейросеть", "Neural network"),
        MONOGRAM("C", "Монограмма J", "Monogram J");

        public final String letter;
        public final String ru;
        public final String en;

        Style(String letter, String ru, String en) {
            this.letter = letter;
            this.ru = ru;
            this.en = en;
        }
    }

    public static final Color ACCENT = new Color(0x3DDC97);
    public static final Color ACCENT_BRIGHT = new Color(0x74F5BD);
    private static final Color INK = new Color(0x0A0E14);
    private static final Color LIGHT = new Color(0xDCE7F6);

    private Logo() {
    }

    public static BufferedImage render(int px, Style style) {
        BufferedImage img = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            PaintUtil.setup(g);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            draw(g, 0, 0, px, style);
        } finally {
            g.dispose();
        }
        return img;
    }

    public static void draw(Graphics2D graphics, double x, double y, double size, Style style) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(x, y);
            double unit = size / 100.0;
            g.scale(unit, unit);

            drawBackground(g, size);
            switch (style) {
                case CREATURE -> drawCreature(g, size);
                case NEURAL -> drawNeural(g, size);
                case MONOGRAM -> drawMonogram(g, size);
            }
        } finally {
            g.dispose();
        }
    }

    private static float strokeWidth(double units, double size) {
        double unit = size / 100.0;
        double minUnits = 1.0 / unit;
        return (float) Math.max(units, minUnits * 0.85);
    }

    private static void drawBackground(Graphics2D g, double size) {
        RoundRectangle2D bg = new RoundRectangle2D.Double(2.5, 2.5, 95, 95, 23, 23);
        g.setPaint(new GradientPaint(0, 0, new Color(0x1D2738), 0, 100, new Color(0x090D13)));
        g.fill(bg);

        Graphics2D clip = (Graphics2D) g.create();
        clip.clip(bg);
        clip.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 34), 0, 62, new Color(255, 255, 255, 0)));
        clip.fill(clip.getClip());
        clip.dispose();

        g.setColor(new Color(255, 255, 255, 26));
        g.setStroke(new BasicStroke(strokeWidth(0.9, size)));
        g.draw(new RoundRectangle2D.Double(2.5, 2.5, 95, 95, 23, 23));
    }

    private static void drawCreature(Graphics2D g, double size) {
        // ground shadow
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new Ellipse2D.Double(31, 82, 38, 6));
        g.setColor(new Color(255, 255, 255, 30));
        g.setStroke(new BasicStroke(strokeWidth(1.1, size)));
        g.draw(new Line2D.Double(16, 88, 84, 88));

        // legs
        g.setColor(LIGHT);
        g.setStroke(new BasicStroke(strokeWidth(5.4, size), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(44, 62, 35, 85));
        g.draw(new Line2D.Double(56, 62, 65, 85));

        // knee joints
        for (double[] knee : new double[][]{{39.5, 73.5}, {60.5, 73.5}}) {
            g.setColor(INK);
            g.fill(new Ellipse2D.Double(knee[0] - 2.7, knee[1] - 2.7, 5.4, 5.4));
            g.setColor(ACCENT);
            g.setStroke(new BasicStroke(strokeWidth(1.5, size)));
            g.draw(new Ellipse2D.Double(knee[0] - 2.7, knee[1] - 2.7, 5.4, 5.4));
        }

        // arms (muscles)
        g.setColor(new Color(ACCENT.getRed(), ACCENT.getGreen(), ACCENT.getBlue(), 225));
        g.setStroke(new BasicStroke(strokeWidth(2.6, size), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(41, 45, 30, 56));
        g.draw(new Line2D.Double(59, 45, 70, 56));
        for (double[] hand : new double[][]{{30, 56}, {70, 56}}) {
            g.setColor(INK);
            g.fill(new Ellipse2D.Double(hand[0] - 2.5, hand[1] - 2.5, 5, 5));
            g.setColor(ACCENT_BRIGHT);
            g.fill(new Ellipse2D.Double(hand[0] - 1.7, hand[1] - 1.7, 3.4, 3.4));
        }

        // torso
        Path2D torso = new Path2D.Double();
        torso.moveTo(40, 35.5);
        torso.lineTo(60, 35.5);
        torso.lineTo(50, 65);
        torso.closePath();
        g.setPaint(new GradientPaint(40, 36, new Color(0x2C3B52), 60, 64, new Color(0x16202F)));
        g.fill(torso);
        g.setColor(ACCENT);
        g.setStroke(new BasicStroke(strokeWidth(2.3, size), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(torso);

        // head
        g.setPaint(new GradientPaint(43, 18, ACCENT_BRIGHT, 57, 34, ACCENT));
        g.fill(new Ellipse2D.Double(40, 16, 20, 20));
        g.setColor(new Color(0x07110C));
        g.fill(new Ellipse2D.Double(45.3, 23.4, 2.6, 2.6));
        g.fill(new Ellipse2D.Double(52.4, 23.4, 2.6, 2.6));
    }

    private static void drawNeural(Graphics2D g, double size) {
        double[][] layer1 = {{30, 33}, {30, 51}, {30, 69}};
        double[][] layer2 = {{51, 25}, {51, 43}, {51, 61}, {51, 79}};
        double[][] layer3 = {{72, 38}, {72, 62}};

        g.setStroke(new BasicStroke(strokeWidth(0.85, size)));
        g.setColor(new Color(ACCENT.getRed(), ACCENT.getGreen(), ACCENT.getBlue(), 70));
        for (double[] a : layer1) {
            for (double[] b : layer2) {
                g.draw(new Line2D.Double(a[0], a[1], b[0], b[1]));
            }
        }
        for (double[] a : layer2) {
            for (double[] b : layer3) {
                g.draw(new Line2D.Double(a[0], a[1], b[0], b[1]));
            }
        }

        PaintUtil.glow(g, 51, 43, 16, new Color(ACCENT.getRed(), ACCENT.getGreen(), ACCENT.getBlue(), 70));
        drawNode(g, size, 51, 43, 6.4, true);
        for (double[] n : layer1) {
            drawNode(g, size, n[0], n[1], 4.6, false);
        }
        for (double[] n : layer2) {
            if (n[1] != 43) {
                drawNode(g, size, n[0], n[1], 4.2, false);
            }
        }
        for (double[] n : layer3) {
            drawNode(g, size, n[0], n[1], 5.2, false);
        }
    }

    private static void drawNode(Graphics2D g, double size, double cx, double cy, double r, boolean hot) {
        g.setColor(INK);
        g.fill(new Ellipse2D.Double(cx - r - 1.2, cy - r - 1.2, (r + 1.2) * 2, (r + 1.2) * 2));
        if (hot) {
            g.setPaint(new GradientPaint((float) (cx - r), (float) (cy - r), ACCENT_BRIGHT,
                    (float) (cx + r), (float) (cy + r), ACCENT));
        } else {
            g.setColor(ACCENT);
        }
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setColor(new Color(7, 17, 12, 190));
        g.setStroke(new BasicStroke(strokeWidth(0.7, size)));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
    }

    private static void drawMonogram(Graphics2D g, double size) {
        PaintUtil.glow(g, 52, 52, 30, new Color(ACCENT.getRed(), ACCENT.getGreen(), ACCENT.getBlue(), 55));

        Path2D j = new Path2D.Double();
        j.moveTo(65, 24);
        j.lineTo(65, 55);
        j.curveTo(65, 70, 56, 78, 45, 77);
        j.curveTo(37.5, 76.4, 33, 70, 33, 60);

        g.setPaint(new GradientPaint(30, 20, ACCENT_BRIGHT, 70, 82, ACCENT));
        g.setStroke(new BasicStroke(strokeWidth(11.5, size), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(j);

        // joint nodes
        for (double[] n : new double[][]{{65, 26}, {33, 60}}) {
            g.setColor(INK);
            g.fill(new Ellipse2D.Double(n[0] - 5.2, n[1] - 5.2, 10.4, 10.4));
            g.setColor(LIGHT);
            g.fill(new Ellipse2D.Double(n[0] - 3.4, n[1] - 3.4, 6.8, 6.8));
            g.setColor(new Color(ACCENT.getRed(), ACCENT.getGreen(), ACCENT.getBlue(), 200));
            g.setStroke(new BasicStroke(strokeWidth(1.2, size)));
            g.draw(new Ellipse2D.Double(n[0] - 3.4, n[1] - 3.4, 6.8, 6.8));
        }
    }
}
