package javevolution.ui;

import javevolution.util.Ease;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.util.Random;

/** Animated menu background: gradient, faint grid, drifting nodes and connections. */
public final class Backdrop {
    private static final int COUNT = 36;

    private final double[] nx = new double[COUNT];
    private final double[] ny = new double[COUNT];
    private final double[] vx = new double[COUNT];
    private final double[] vy = new double[COUNT];
    private final double[] radius = new double[COUNT];
    private final double[] phase = new double[COUNT];
    private final Random random = new Random(20261123L);
    private double time;

    public Backdrop() {
        for (int i = 0; i < COUNT; i++) {
            nx[i] = random.nextDouble();
            ny[i] = random.nextDouble();
            vx[i] = (random.nextDouble() - 0.5) * 0.012;
            vy[i] = (random.nextDouble() - 0.5) * 0.010;
            radius[i] = 0.9 + random.nextDouble() * 1.9;
            phase[i] = random.nextDouble() * Math.PI * 2;
        }
    }

    public void update(double dt) {
        time += dt;
        for (int i = 0; i < COUNT; i++) {
            nx[i] += vx[i] * dt;
            ny[i] += vy[i] * dt;
            if (nx[i] < -0.05) nx[i] = 1.05;
            if (nx[i] > 1.05) nx[i] = -0.05;
            if (ny[i] < -0.05) ny[i] = 1.05;
            if (ny[i] > 1.05) ny[i] = -0.05;
        }
    }

    public void paint(Graphics2D g, int w, int h) {
        g.setPaint(new GradientPaint(0, 0, Theme.BG_TOP, 0, h, Theme.BG_BOTTOM));
        g.fillRect(0, 0, w, h);

        PaintUtil.glow(g, w * 0.20, h * 0.30, h * 0.52, Theme.alpha(Theme.accent(), 0.055));
        PaintUtil.glow(g, w * 0.90, h * 0.84, h * 0.34, Theme.alpha(Theme.accent(), 0.028));
        PaintUtil.glow(g, w * 0.55, h * 0.02, h * 0.30, new Color(255, 255, 255, 5));

        double spacing = Theme.s(58);
        g.setColor(new Color(255, 255, 255, 6));
        g.setStroke(new java.awt.BasicStroke(1f));
        for (double x = 0; x < w; x += spacing) {
            g.drawLine((int) x, 0, (int) x, h);
        }
        for (double y = 0; y < h; y += spacing) {
            g.drawLine(0, (int) y, w, (int) y);
        }

        double connect = Math.min(w, h) * 0.30;
        for (int i = 0; i < COUNT; i++) {
            for (int j = i + 1; j < COUNT; j++) {
                double dx = (nx[i] - nx[j]) * w;
                double dy = (ny[i] - ny[j]) * h;
                double d = Math.hypot(dx, dy);
                if (d < connect) {
                    double a = (1 - d / connect) * 0.09;
                    g.setColor(Theme.alpha(Theme.accent(), a));
                    g.setStroke(new java.awt.BasicStroke(1f));
                    g.drawLine((int) (nx[i] * w), (int) (ny[i] * h), (int) (nx[j] * w), (int) (ny[j] * h));
                }
            }
        }

        for (int i = 0; i < COUNT; i++) {
            double twinkle = 0.55 + 0.45 * Math.sin(time * 0.55 + phase[i]);
            double r = radius[i] * Theme.s(1.0) * 1.3;
            double px = nx[i] * w;
            double py = ny[i] * h;
            g.setColor(Theme.alpha(Theme.mix(Theme.accent(), Color.WHITE, 0.35), 0.18 + 0.24 * twinkle));
            g.fill(new Ellipse2D.Double(px - r, py - r, r * 2, r * 2));
        }

        g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h / 2.0),
                (float) Math.max(w, h) * 0.78f,
                new float[]{0.45f, 1f},
                new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 120)}));
        g.fillRect(0, 0, w, h);
    }

    public double time() {
        return time;
    }

    public static double easePulse(double t) {
        return Ease.pulse(t, 1.2);
    }
}
