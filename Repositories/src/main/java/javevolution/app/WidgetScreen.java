package javevolution.app;

import javevolution.ui.Theme;
import javevolution.ui.Widget;

import java.awt.Cursor;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

/** Screen with a flat list of custom widgets and simple hover/press dispatch. */
public abstract class WidgetScreen extends Screen {
    protected final List<Widget> widgets = new ArrayList<>();
    /** Widgets painted above the scroll clip (headers, floating buttons). */
    protected final List<Widget> pinnedWidgets = new ArrayList<>();
    protected Widget hovered;
    protected Widget pressed;
    protected java.awt.Rectangle widgetClip;
    protected int vw = 1;
    protected int vh = 1;
    private int laidOutW = -1;
    private int laidOutH = -1;
    private double laidOutScale = -1;
    private boolean dirty = true;

    protected WidgetScreen(App app) {
        super(app);
    }

    @Override
    public void setViewport(int w, int h) {
        if (w != vw || h != vh) {
            vw = Math.max(1, w);
            vh = Math.max(1, h);
            dirty = true;
        }
    }

    protected void invalidateLayout() {
        dirty = true;
    }

    protected final void ensureLayout() {
        if (dirty || laidOutW != vw || laidOutH != vh || laidOutScale != Theme.scale) {
            laidOutW = vw;
            laidOutH = vh;
            laidOutScale = Theme.scale;
            widgets.clear();
            pinnedWidgets.clear();
            hovered = null;
            pressed = null;
            onLayout(vw, vh);
            dirty = false;
        }
    }

    /** Rebuild widgets for the given viewport. Called whenever size or UI scale changes. */
    protected abstract void onLayout(int w, int h);

    /** Paints the screen background and decorative content (before widgets). */
    protected void paintBackground(Graphics2D g, int w, int h) {
    }

    @Override
    public final void render(Graphics2D g, int w, int h) {
        setViewport(w, h);
        ensureLayout();
        paintBackground(g, w, h);
        Graphics2D wg = (Graphics2D) g.create();
        try {
            if (widgetClip != null) {
                wg.clip(widgetClip);
            }
            for (Widget widget : widgets) {
                if (widget.visible) {
                    widget.paint(wg);
                }
            }
        } finally {
            wg.dispose();
        }
        for (Widget widget : pinnedWidgets) {
            if (widget.visible) {
                widget.paint(g);
            }
        }
        paintOverlay(g, w, h);
    }

    /** Painted after all widgets; used for modal overlays and their own controls. */
    protected void paintOverlay(Graphics2D g, int w, int h) {
    }

    @Override
    public void update(double dt) {
        ensureLayout();
        for (Widget widget : widgets) {
            if (widget.visible) {
                widget.update(dt);
            }
        }
        for (Widget widget : pinnedWidgets) {
            if (widget.visible) {
                widget.update(dt);
            }
        }
    }

    protected Widget findWidget(double x, double y) {
        for (int i = pinnedWidgets.size() - 1; i >= 0; i--) {
            Widget widget = pinnedWidgets.get(i);
            if (widget.visible && widget.hit(x, y)) {
                return widget;
            }
        }
        if (widgetClip != null && !widgetClip.contains(x, y)) {
            return null;
        }
        for (int i = widgets.size() - 1; i >= 0; i--) {
            Widget widget = widgets.get(i);
            if (widget.hit(x, y)) {
                return widget;
            }
        }
        return null;
    }

    @Override
    public void onMouseMoved(double x, double y) {
        ensureLayout();
        Widget over = findWidget(x, y);
        if (over != hovered) {
            if (hovered != null) {
                hovered.hovered = false;
                hovered.onHoverChanged(false);
            }
            hovered = over;
            if (hovered != null) {
                hovered.hovered = true;
                hovered.onHoverChanged(true);
            }
        }
    }

    @Override
    public void onMousePressed(double x, double y) {
        ensureLayout();
        Widget target = findWidget(x, y);
        if (target != null) {
            pressed = target;
            target.pressed = true;
            target.onPress(x, y);
        }
    }

    @Override
    public void onMouseDragged(double x, double y) {
        if (pressed != null) {
            pressed.onDrag(x, y);
        }
    }

    @Override
    public void onMouseReleased(double x, double y) {
        if (pressed == null) {
            return;
        }
        Widget released = pressed;
        pressed = null;
        boolean inside = released.hit(x, y);
        released.pressed = false;
        released.onRelease();
        if (inside) {
            released.onClick();
        }
    }

    @Override
    public void onMouseWheel(double delta) {
    }

    @Override
    public Cursor cursorAt(double x, double y) {
        ensureLayout();
        Widget widget = findWidget(x, y);
        return widget == null ? Cursor.getDefaultCursor() : widget.cursor();
    }
}
