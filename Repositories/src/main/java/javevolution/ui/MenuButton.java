package javevolution.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;

/** Large navigation tile used on the main menu. */
public class MenuButton extends Widget {
    private final Icons.Id icon;
    private final String titleKey;
    private final String descKey;
    private final Runnable action;
    private final boolean primary;

    public MenuButton(Icons.Id icon, String titleKey, String descKey, boolean primary, Runnable action) {
        this.icon = icon;
        this.titleKey = titleKey;
        this.descKey = descKey;
        this.primary = primary;
        this.action = action;
    }

    public MenuButton place(double x, double y, double w, double h) {
        setBounds(x, y, w, h);
        return this;
    }

    @Override
    public void onClick() {
        if (action != null) {
            action.run();
        }
    }

    @Override
    public void paint(Graphics2D g) {
        double r = Theme.s(15);
        double shift = hoverT * Theme.s(5);
        double x0 = x + shift;
        double y0 = y;
        double w0 = w - shift;

        Color top = Theme.mix(Theme.SURFACE, Theme.SURFACE_HI, 0.35 + 0.65 * hoverT);
        PaintUtil.fillRoundGradient(g, x0, y0, w0, h, r, top,
                Theme.mix(top, Theme.BG, 0.28));
        PaintUtil.strokeRound(g, x0, y0, w0, h, r,
                primary ? Theme.mix(Theme.alpha(Theme.accent(), 0.45), Theme.accent(), hoverT)
                        : Theme.mix(Theme.LINE, Theme.alpha(Theme.accent(), 0.4), hoverT),
                primary ? 1.2 : 1.0);

        if (hoverT > 0.02) {
            g.setColor(Theme.alpha(Theme.accent(), 0.05 * hoverT));
            g.fill(PaintUtil.roundRect(x0, y0, w0, h, r));
        }

        double pad = Theme.s(18);
        double box = Math.min(h - pad * 2, Theme.s(46));
        double bx = x0 + pad;
        double by = y0 + (h - box) / 2.0;
        PaintUtil.fillRound(g, bx, by, box, box, Theme.s(12),
                Theme.alpha(Theme.accent(), 0.10 + 0.10 * hoverT));
        PaintUtil.strokeRound(g, bx, by, box, box, Theme.s(12), Theme.alpha(Theme.accent(), 0.18), 1);
        Icons.drawCentered(g, icon, bx + box / 2.0, by + box / 2.0, box * 0.46,
                Theme.mix(Theme.alpha(Theme.accent(), 0.85), Theme.accentBright(), hoverT), 2.0);

        double textX = bx + box + Theme.s(16);
        double titleSize = Math.min(17.5, h * 0.27);
        Font titleFont = Theme.uiMedium((float) titleSize);
        Font descFont = Theme.ui((float) (titleSize * 0.72));
        PaintUtil.text(g, Lang.t(titleKey), textX, y0 + h * 0.44, titleFont, Theme.TEXT);
        PaintUtil.text(g, Lang.t(descKey), textX, y0 + h * 0.66, descFont,
                Theme.mix(Theme.TEXT_FAINT, Theme.TEXT_DIM, hoverT));

        if (!primary) {
            Icons.draw(g, Icons.Id.CHEVRON_RIGHT, x0 + w0 - Theme.s(30), y0 + h / 2.0 - Theme.s(8),
                    Theme.s(16), Theme.alpha(Theme.TEXT_DIM, 0.25 + 0.75 * hoverT), 1.8);
        } else {
            g.setColor(Theme.alpha(Theme.accent(), 0.6 + 0.4 * hoverT));
            g.fill(PaintUtil.roundRect(x0 + w0 - Theme.s(4), y0 + Theme.s(16), Theme.s(3),
                    h - Theme.s(32), Theme.s(2)));
        }
    }
}
