package javevolution.ui;

import javevolution.util.Ease;

import java.awt.Cursor;
import java.awt.Graphics2D;

/** Base class for the lightweight custom widgets. Coordinates are already UI-scaled pixels. */
public class Widget {
    public double x;
    public double y;
    public double w;
    public double h;
    public boolean enabled = true;
    public boolean visible = true;
    public boolean hovered;
    public boolean pressed;
    public String tooltip;
    protected double hoverT;
    protected double pressT;

    public boolean hit(double px, double py) {
        return visible && enabled && px >= x && px <= x + w && py >= y && py <= y + h;
    }

    public Cursor cursor() {
        return Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
    }

    public void update(double dt) {
        hoverT = Ease.approach(hoverT, hovered ? 1 : 0, 16, dt);
        pressT = Ease.approach(pressT, pressed ? 1 : 0, 24, dt);
    }

    public void paint(Graphics2D g) {
    }

    public void onPress(double px, double py) {
    }

    public void onDrag(double px, double py) {
    }

    public void onRelease() {
    }

    public void onClick() {
    }

    public void onHoverChanged(boolean inside) {
    }

    protected void setBounds(double x, double y, double w, double h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }
}
