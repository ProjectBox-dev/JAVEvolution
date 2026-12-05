package javevolution.ui;

import javevolution.util.Ease;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.util.List;
import java.util.function.Consumer;

/** Segmented selector (language, accent color, ...). */
public class Segmented extends Widget {
    public record Option(String value, String labelKey, Color swatch) {
        public Option(String value, String labelKey) {
            this(value, labelKey, null);
        }
    }

    private final List<Option> options;
    private String selected;
    private final Consumer<String> onChange;
    private double animIndex;
    private boolean initialized;

    public Segmented(List<Option> options, String selected, Consumer<String> onChange) {
        this.options = options;
        this.selected = selected;
        this.onChange = onChange;
        this.animIndex = Math.max(0, indexOf(selected));
    }

    public Segmented place(double x, double y, double w, double h) {
        setBounds(x, y, w, h);
        return this;
    }

    public String selected() {
        return selected;
    }

    public void select(String value, boolean notify) {
        if (value == null) {
            return;
        }
        selected = value;
        if (notify && onChange != null) {
            onChange.accept(value);
        }
    }

    private int indexOf(String value) {
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).value().equals(value)) {
                return i;
            }
        }
        return 0;
    }

    @Override
    public void update(double dt) {
        super.update(dt);
        int target = indexOf(selected);
        if (!initialized) {
            animIndex = target;
            initialized = true;
        }
        animIndex = Ease.approach(animIndex, target, 16, dt);
    }

    @Override
    public void onPress(double px, double py) {
        int index = (int) ((px - x) / Math.max(1, w / options.size()));
        index = Ease.clamp(index, 0, options.size() - 1);
        select(options.get(index).value(), true);
    }

    @Override
    public void paint(Graphics2D g) {
        double r = Theme.s(9);
        PaintUtil.fillRound(g, x, y, w, h, r, Theme.SURFACE_LO);
        PaintUtil.strokeRound(g, x, y, w, h, r, Theme.LINE, 1);

        double cell = w / options.size();
        double pillX = x + cell * animIndex + Theme.s(3);
        PaintUtil.fillRound(g, pillX, y + Theme.s(3), cell - Theme.s(6), h - Theme.s(6), r - Theme.s(2),
                Theme.alpha(Theme.accent(), 0.16));
        PaintUtil.strokeRound(g, pillX, y + Theme.s(3), cell - Theme.s(6), h - Theme.s(6), r - Theme.s(2),
                Theme.alpha(Theme.accent(), 0.38), 1);

        Font font = Theme.uiMedium((float) (h * 0.36));
        for (int i = 0; i < options.size(); i++) {
            Option opt = options.get(i);
            String text = Lang.t(opt.labelKey());
            double cx = x + cell * (i + 0.5);
            double cy = y + h / 2.0;
            boolean active = opt.value().equals(selected);
            Color color = active ? Theme.TEXT : Theme.TEXT_FAINT;
            if (opt.swatch() != null) {
                double sw = Theme.s(10);
                double textW = PaintUtil.textWidth(g, text, font);
                double total = sw + Theme.s(6) + textW;
                double startX = cx - total / 2;
                g.setColor(opt.swatch());
                g.fill(new Ellipse2D.Double(startX, cy - sw / 2, sw, sw));
                g.setColor(Theme.alpha(Color.BLACK, active ? 0.25 : 0.35));
                g.setStroke(new java.awt.BasicStroke(Theme.sf(1)));
                g.draw(new Ellipse2D.Double(startX, cy - sw / 2, sw, sw));
                PaintUtil.centerText(g, text, startX + sw + Theme.s(6) + textW / 2, cy, font, color);
            } else {
                PaintUtil.centerText(g, text, cx, cy, font, color);
            }
        }
    }
}
