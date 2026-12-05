package javevolution.ui;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.GraphicsEnvironment;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Custom window chrome for an undecorated frame: 8 invisible resize handles
 * placed above the content. Dragging the title bar is handled by TitleBar.
 */
public final class WindowFrame extends JLayeredPane {
    private static final int HANDLE = 6;
    private static final int CORNER = 12;

    private final JFrame frame;
    private final JComponent content;
    private final Edge[] edges;
    private boolean maximized;
    private Rectangle restoreBounds;

    public WindowFrame(JFrame frame, JComponent content) {
        this.frame = frame;
        this.content = content;
        setOpaque(true);
        setBackground(Theme.BG);
        add(content, Integer.valueOf(0), -1);

        edges = new Edge[]{
                new Edge(1, Cursor.N_RESIZE_CURSOR),
                new Edge(4, Cursor.S_RESIZE_CURSOR),
                new Edge(2, Cursor.E_RESIZE_CURSOR),
                new Edge(8, Cursor.W_RESIZE_CURSOR),
                new Edge(1 | 2, Cursor.NE_RESIZE_CURSOR),
                new Edge(1 | 8, Cursor.NW_RESIZE_CURSOR),
                new Edge(4 | 2, Cursor.SE_RESIZE_CURSOR),
                new Edge(4 | 8, Cursor.SW_RESIZE_CURSOR)
        };
        for (Edge e : edges) {
            add(e, Integer.valueOf(200), -1);
        }
    }

    @Override
    public void doLayout() {
        content.setBounds(0, 0, getWidth(), getHeight());
        if (maximized) {
            return;
        }
        int w = getWidth();
        int h = getHeight();
        int t = HANDLE;
        int c = CORNER;
        edges[0].setBounds(c, 0, Math.max(0, w - 2 * c), t);
        edges[1].setBounds(c, h - t, Math.max(0, w - 2 * c), t);
        edges[2].setBounds(w - t, c, t, Math.max(0, h - 2 * c));
        edges[3].setBounds(0, c, t, Math.max(0, h - 2 * c));
        edges[4].setBounds(w - c, 0, c, c);
        edges[5].setBounds(0, 0, c, c);
        edges[6].setBounds(w - c, h - c, c, c);
        edges[7].setBounds(0, h - c, c, c);
    }

    public boolean isMaximized() {
        return maximized;
    }

    public Rectangle restoreBounds() {
        return restoreBounds == null ? new Rectangle(80, 60, 1440, 880) : new Rectangle(restoreBounds);
    }

    public Rectangle currentOrRestoreBounds() {
        return maximized ? restoreBounds() : frame.getBounds();
    }

    public void maximize() {
        if (maximized) {
            return;
        }
        restoreBounds = frame.getBounds();
        Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setBounds(usable);
        maximized = true;
        for (Edge e : edges) {
            e.setVisible(false);
        }
        revalidate();
        repaint();
    }

    public void restore() {
        if (!maximized) {
            return;
        }
        maximized = false;
        if (restoreBounds != null) {
            frame.setBounds(restoreBounds);
        }
        for (Edge e : edges) {
            e.setVisible(true);
        }
        revalidate();
        repaint();
    }

    public void toggleMaximize() {
        if (maximized) {
            restore();
        } else {
            maximize();
        }
    }

    private final class Edge extends JComponent {
        private final int mask;
        private Point pressScreen;
        private Rectangle startBounds;

        Edge(int mask, int cursorType) {
            this.mask = mask;
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(cursorType));
            MouseAdapter adapter = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e)) {
                        pressScreen = MouseInfo.getPointerInfo().getLocation();
                        startBounds = frame.getBounds();
                        if (maximized) {
                            toggleMaximize();
                            startBounds = frame.getBounds();
                            pressScreen = MouseInfo.getPointerInfo().getLocation();
                        }
                    }
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (pressScreen == null || startBounds == null) {
                        return;
                    }
                    Point now = MouseInfo.getPointerInfo().getLocation();
                    int dx = now.x - pressScreen.x;
                    int dy = now.y - pressScreen.y;
                    int minW = Math.max(Theme.s(900), 640);
                    int minH = Math.max(Theme.s(600), 480);
                    int nx = startBounds.x;
                    int ny = startBounds.y;
                    int nw = startBounds.width;
                    int nh = startBounds.height;
                    if ((mask & 8) != 0) {
                        nx = startBounds.x + dx;
                        nw = startBounds.width - dx;
                    }
                    if ((mask & 2) != 0) {
                        nw = startBounds.width + dx;
                    }
                    if ((mask & 1) != 0) {
                        ny = startBounds.y + dy;
                        nh = startBounds.height - dy;
                    }
                    if ((mask & 4) != 0) {
                        nh = startBounds.height + dy;
                    }
                    if (nw < minW) {
                        if ((mask & 8) != 0) {
                            nx = startBounds.x + startBounds.width - minW;
                        }
                        nw = minW;
                    }
                    if (nh < minH) {
                        if ((mask & 1) != 0) {
                            ny = startBounds.y + startBounds.height - minH;
                        }
                        nh = minH;
                    }
                    frame.setBounds(nx, ny, nw, nh);
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    pressScreen = null;
                    startBounds = null;
                }
            };
            addMouseListener(adapter);
            addMouseMotionListener(adapter);
        }
    }
}
