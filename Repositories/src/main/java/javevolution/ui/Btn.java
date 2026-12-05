package javevolution.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.util.function.Supplier;

/** Standard filled / outlined button with optional leading icon. */
public class Btn extends Widget {
    public enum Style { PRIMARY, SECONDARY, GHOST, DANGER }

    private final Supplier<String> label;
    private final Style style;
    private Runnable action;
    private Icons.Id icon;

    public Btn(String key, Style style, Runnable action) {
        this(() -> Lang.t(key), style, action);
    }

    public Btn(Supplier<String> label, Style style, Runnable action) {
        this.label = label;
        this.style = style;
        this.action = action;
    }

    public Btn icon(Icons.Id id) {
        this.icon = id;
        return this;
    }

    public Btn action(Runnable action) {
        this.action = action;
        return this;
    }

    public Btn place(double x, double y, double w, double h) {
        setBounds(x, y, w, h);
        return this;
    }

    @Override
    public void onClick() {
        if (enabled && action != null) {
            action.run();
        }
    }

    @Override
    public void paint(Graphics2D g) {
        if (!visible) {
            return;
        }
        double r = Theme.s(10);
        double press = pressT * Theme.s(1.0);
        double x0 = x;
        double y0 = y + press;
        double w0 = w;
        double h0 = h;

        Font font = Theme.uiMedium((float) (h * 0.37));
        Color textColor;
        switch (style) {
            case PRIMARY -> {
                Color top = Theme.mix(Theme.accentBright(), Color.WHITE, 0.10 * hoverT);
                Color bottom = Theme.accent();
                PaintUtil.fillRoundGradient(g, x0, y0, w0, h0, r,
                        Theme.mix(top, Color.WHITE, 0.10 * hoverT), bottom);
                g.setColor(Theme.alpha(Color.WHITE, 0.18 + 0.15 * hoverT));
                g.setStroke(new BasicStroke(Theme.sf(1)));
                g.draw(PaintUtil.roundRect(x0 + 0.5, y0 + 0.5, w0 - 1, h0 - 1, r - 0.5));
                textColor = Theme.INK;
            }
            case SECONDARY -> {
                PaintUtil.fillRound(g, x0, y0, w0, h0, r,
                        Theme.mix(Theme.SURFACE_HI, Theme.SURFACE, 0.35 - 0.35 * hoverT));
                PaintUtil.strokeRound(g, x0, y0, w0, h0, r,
                        Theme.mix(Theme.LINE, Theme.alpha(Theme.accent(), 0.55), hoverT), 1);
                textColor = Theme.TEXT;
            }
            case DANGER -> {
                PaintUtil.fillRound(g, x0, y0, w0, h0, r, Theme.alpha(Theme.DANGER, 0.10 + 0.10 * hoverT));
                PaintUtil.strokeRound(g, x0, y0, w0, h0, r, Theme.alpha(Theme.DANGER, 0.32), 1);
                textColor = Theme.DANGER;
            }
            default -> {
                PaintUtil.fillRound(g, x0, y0, w0, h0, r, Theme.alpha(Theme.SURFACE_HI, 0.55 * hoverT));
                textColor = Theme.mix(Theme.TEXT_DIM, Theme.TEXT, hoverT);
            }
        }

        String text = label.get();
        double iconSize = Math.min(h * 0.45, Theme.s(20));
        double gap = icon == null ? 0 : Theme.s(9);
        double textW = PaintUtil.textWidth(g, text, font);
        double total = textW + (icon == null ? 0 : iconSize + gap);
        double startX = x0 + (w0 - total) / 2.0;
        double cy = y0 + h0 / 2.0;
        if (icon != null) {
            Icons.drawCentered(g, icon, startX + iconSize / 2.0, cy, iconSize, textColor, 2.0);
            startX += iconSize + gap;
        }
        PaintUtil.centerText(g, text, startX + textW / 2.0, cy, font, textColor);
    }
}
