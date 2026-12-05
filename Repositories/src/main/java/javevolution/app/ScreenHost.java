package javevolution.app;

import javevolution.ui.PaintUtil;

import javax.swing.JPanel;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;

/** Drawing surface and input bridge for the active screen. */
public final class ScreenHost extends JPanel {
    private final App app;

    public ScreenHost(App app) {
        this.app = app;
        setOpaque(true);
        setFocusable(true);
        setBackground(javevolution.ui.Theme.BG);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                app.screens().setViewport(getWidth(), getHeight());
            }
        });

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                app.screens().mousePressed(e.getX(), e.getY());
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                app.screens().mouseReleased(e.getX(), e.getY());
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                app.screens().mouseMoved(-10000, -10000);
                setCursor(java.awt.Cursor.getDefaultCursor());
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                app.screens().mouseMoved(e.getX(), e.getY());
                setCursor(app.screens().cursorAt(e.getX(), e.getY()));
                repaint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                app.screens().mouseDragged(e.getX(), e.getY());
                repaint();
            }
        });

        addMouseWheelListener(new MouseWheelListener() {
            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                app.screens().mouseWheel(e.getPreciseWheelRotation());
                repaint();
            }
        });

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    if (!app.screens().escape()) {
                        app.onEscape();
                    }
                    return;
                }
                app.screens().keyPressed(e.getKeyCode(), e.isControlDown(), e.isShiftDown());
            }

            @Override
            public void keyTyped(KeyEvent e) {
                char ch = e.getKeyChar();
                if (ch != KeyEvent.CHAR_UNDEFINED && !Character.isISOControl(ch)) {
                    app.screens().keyTyped(ch);
                }
            }
        });
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            PaintUtil.setup(g);
            app.screens().render(g, getWidth(), getHeight());
            app.toast().paint(g, getWidth(), getHeight());
        } finally {
            g.dispose();
        }
    }
}
