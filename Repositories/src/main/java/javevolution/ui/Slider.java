package javevolution.ui;

import javevolution.util.Ease;

import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.util.function.DoubleConsumer;

/** Horizontal value slider with a smooth accent knob. */
public class Slider extends Widget {
    private double value;
    private final DoubleConsumer onChange;
    private Runnable onCommit;
    private Runnable onBegin;
    private boolean dragging;

    public Slider(double value, DoubleConsumer onChange) {
        this.value = Ease.clamp(value, 0, 1);
        this.onChange = onChange;
    }

    public Slider commit(Runnable onCommit) {
        this.onCommit = onCommit;
        return this;
    }

    public Slider begin(Runnable onBegin) {
        this.onBegin = onBegin;
        return this;
    }

    public double value() {
        return value;
    }

    public void setValue(double v) {
        this.value = Ease.clamp(v, 0, 1);
    }

    public Slider place(double x, double y, double w, double h) {
        setBounds(x, y, w, h);
        return this;
    }

    @Override
    public void onPress(double px, double py) {
        dragging = true;
        if (onBegin != null) {
            onBegin.run();
        }
        apply(px);
    }

    @Override
    public void onDrag(double px, double py) {
        if (dragging) {
            apply(px);
        }
    }

    @Override
    public void onRelease() {
        if (dragging && onCommit != null) {
            onCommit.run();
        }
        dragging = false;
    }

    private void apply(double px) {
        double t = Ease.clamp((px - x) / Math.max(1, w), 0, 1);
        value = t;
        if (onChange != null) {
            onChange.accept(t);
        }
    }

    @Override
    public void paint(Graphics2D g) {
        double cy = y + h / 2.0;
        double trackH = Theme.s(6);
        double knobR = Theme.s(9) + hoverT * Theme.s(2);

        PaintUtil.fillRound(g, x, cy - trackH / 2, w, trackH, trackH / 2, Theme.SURFACE_HI);
        double fillW = Math.max(trackH, w * value);
        PaintUtil.fillRoundGradient(g, x, cy - trackH / 2, fillW, trackH, trackH / 2,
                Theme.accentBright(), Theme.accent());
        g.setColor(Theme.alpha(Theme.accent(), 0.18 + 0.22 * hoverT));
        g.fill(new Ellipse2D.Double(x + w * value - knobR - 4, cy - knobR - 4,
                (knobR + 4) * 2, (knobR + 4) * 2));

        double kx = x + w * value;
        g.setColor(new java.awt.Color(0, 0, 0, 60));
        g.fill(new Ellipse2D.Double(kx - knobR, cy - knobR + 1, knobR * 2, knobR * 2));
        g.setColor(Theme.TEXT);
        g.fill(new Ellipse2D.Double(kx - knobR, cy - knobR, knobR * 2, knobR * 2));
        g.setColor(Theme.accent());
        g.setStroke(new java.awt.BasicStroke(Theme.sf(2)));
        g.draw(new Ellipse2D.Double(kx - knobR + 1, cy - knobR + 1, (knobR - 1) * 2, (knobR - 1) * 2));
    }
}
