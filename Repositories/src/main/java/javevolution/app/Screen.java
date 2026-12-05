package javevolution.app;

import java.awt.Cursor;
import java.awt.Graphics2D;

/** Base class for every full-window screen. */
public abstract class Screen {
    protected final App app;

    protected Screen(App app) {
        this.app = app;
    }

    public abstract String titleKey();

    public void onShow() {
    }

    public void onHide() {
    }

    public void setViewport(int w, int h) {
    }

    public void update(double dt) {
    }

    public abstract void render(Graphics2D g, int w, int h);

    public void onMouseMoved(double x, double y) {
    }

    public void onMousePressed(double x, double y) {
    }

    public void onMouseDragged(double x, double y) {
    }

    public void onMouseReleased(double x, double y) {
    }

    public void onMouseWheel(double delta) {
    }

    public void onKeyPressed(int keyCode, boolean ctrl, boolean shift) {
    }

    /** Printable character produced by the OS (used by inline text inputs). */
    public void onKeyTyped(char ch) {
    }

    /** Returns true when the screen consumed Escape and should stay open. */
    public boolean onEscape() {
        return false;
    }

    public Cursor cursorAt(double x, double y) {
        return Cursor.getDefaultCursor();
    }
}
