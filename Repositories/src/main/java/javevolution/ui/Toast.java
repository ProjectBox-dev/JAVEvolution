package javevolution.ui;

import javevolution.util.Ease;

import java.awt.Font;
import java.awt.Graphics2D;

/** Small transient notification at the bottom of the window. */
public final class Toast {
    private String text;
    private double t;
    private double visibleTime = 2.4;

    public void show(String text) {
        this.text = text;
        this.t = 0;
    }

    public void update(double dt) {
        if (text != null) {
            t += dt;
            if (t > visibleTime + 0.35) {
                text = null;
            }
        }
    }

    public void paint(Graphics2D g, int w, int h) {
        if (text == null) {
            return;
        }
        double in = Ease.smooth(t / 0.18);
        double out = Ease.smooth((visibleTime + 0.35 - t) / 0.35);
        double alpha = Math.min(in, out);
        if (alpha <= 0.01) {
            return;
        }
        Font font = Theme.uiMedium(13);
        double textW = PaintUtil.textWidth(g, text, font);
        double padX = Theme.s(20);
        double boxW = textW + padX * 2;
        double boxH = Theme.s(38);
        double x = (w - boxW) / 2.0;
        double y = h - Theme.s(56) - (1 - in) * Theme.s(8);
        g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, (float) alpha));
        PaintUtil.shadow(g, x, y, boxW, boxH, boxH / 2, 1.0);
        PaintUtil.fillRound(g, x, y, boxW, boxH, boxH / 2, Theme.SURFACE_HI);
        PaintUtil.strokeRound(g, x, y, boxW, boxH, boxH / 2, Theme.alpha(Theme.accent(), 0.35), 1);
        PaintUtil.centerText(g, text, w / 2.0, y + boxH / 2, font, Theme.TEXT);
        g.setComposite(java.awt.AlphaComposite.SrcOver);
    }
}
