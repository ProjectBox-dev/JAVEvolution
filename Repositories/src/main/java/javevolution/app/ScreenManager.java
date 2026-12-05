package javevolution.app;

import javevolution.ui.Lang;
import javevolution.ui.Theme;
import javevolution.util.Ease;

import java.awt.Graphics2D;
import java.awt.event.KeyEvent;

/** Owns the active screen and the fade transition between screens. */
public final class ScreenManager {
    private static final double OUT_TIME = 0.13;
    private static final double IN_TIME = 0.17;

    private final Runnable onChanged;
    private Screen current;
    private Screen pending;
    private boolean switching;
    private double t;

    public ScreenManager(Runnable onChanged) {
        this.onChanged = onChanged;
    }

    public Screen current() {
        return current;
    }

    public String title() {
        return current == null ? "" : Lang.t(current.titleKey());
    }

    public void go(Screen next) {
        if (next == null) {
            return;
        }
        if (current == null) {
            current = next;
            current.onShow();
            notifyChanged();
            return;
        }
        pending = next;
        t = 0;
        switching = true;
    }

    private void notifyChanged() {
        if (onChanged != null) {
            onChanged.run();
        }
    }

    public void update(double dt) {
        if (current != null) {
            current.update(dt);
        }
        if (!switching) {
            return;
        }
        t += dt;
        if (pending != null && t >= OUT_TIME) {
            current.onHide();
            current = pending;
            pending = null;
            current.onShow();
            notifyChanged();
        }
        if (t >= OUT_TIME + IN_TIME) {
            switching = false;
            t = 0;
        }
    }

    public void render(Graphics2D g, int w, int h) {
        if (current == null) {
            g.setColor(Theme.BG);
            g.fillRect(0, 0, w, h);
            return;
        }
        current.setViewport(w, h);
        current.render(g, w, h);
        if (switching) {
            double alpha;
            if (pending != null) {
                alpha = Ease.smooth(t / OUT_TIME);
            } else {
                alpha = 1 - Ease.smooth((t - OUT_TIME) / IN_TIME);
            }
            alpha = Ease.clamp(alpha, 0, 1);
            g.setColor(Theme.alpha(Theme.BG, alpha));
            g.fillRect(0, 0, w, h);
        }
    }

    public void setViewport(int w, int h) {
        if (current != null) {
            current.setViewport(w, h);
        }
    }

    public void mouseMoved(double x, double y) {
        if (current != null) {
            current.onMouseMoved(x, y);
        }
    }

    public void mousePressed(double x, double y) {
        if (current != null) {
            current.onMousePressed(x, y);
        }
    }

    public void mouseDragged(double x, double y) {
        if (current != null) {
            current.onMouseDragged(x, y);
        }
    }

    public void mouseReleased(double x, double y) {
        if (current != null) {
            current.onMouseReleased(x, y);
        }
    }

    public void mouseWheel(double delta) {
        if (current != null) {
            current.onMouseWheel(delta);
        }
    }

    public void keyPressed(int keyCode, boolean ctrl, boolean shift) {
        if (current != null) {
            current.onKeyPressed(keyCode, ctrl, shift);
        }
    }

    public void keyTyped(char ch) {
        if (current != null) {
            current.onKeyTyped(ch);
        }
    }

    public void key(int keyCode) {
        keyPressed(keyCode, false, false);
    }

    public boolean escape() {
        if (current != null && current.onEscape()) {
            return true;
        }
        if (current != null) {
            current.onKeyPressed(KeyEvent.VK_ESCAPE, false, false);
        }
        return false;
    }

    public java.awt.Cursor cursorAt(double x, double y) {
        return current == null ? java.awt.Cursor.getDefaultCursor() : current.cursorAt(x, y);
    }
}
