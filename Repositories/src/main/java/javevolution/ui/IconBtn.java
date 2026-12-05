package javevolution.ui;

import java.awt.Graphics2D;

/** Small square icon-only button (window controls, back arrows, tool buttons). */
public class IconBtn extends Widget {
    private final Icons.Id icon;
    private Runnable action;
    private boolean danger;

    public IconBtn(Icons.Id icon, Runnable action) {
        this.icon = icon;
        this.action = action;
    }

    public IconBtn danger() {
        this.danger = true;
        return this;
    }

    public IconBtn place(double x, double y, double size) {
        setBounds(x, y, size, size);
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
        double r = Theme.s(9);
        if (hoverT > 0.01) {
            g.setColor(danger ? Theme.alpha(Theme.DANGER, 0.16 * hoverT)
                    : Theme.alpha(Theme.SURFACE_HI, 0.9 * hoverT));
            g.fill(PaintUtil.roundRect(x, y, w, h, r));
        }
        double size = Math.min(w, h) * 0.46;
        Icons.drawCentered(g, icon, x + w / 2.0, y + h / 2.0, size, Theme.TEXT_DIM, 2.0);
    }
}
