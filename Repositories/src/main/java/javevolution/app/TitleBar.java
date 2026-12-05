package javevolution.app;

import javevolution.brand.Logo;
import javevolution.ui.Icons;
import javevolution.ui.Lang;
import javevolution.ui.PaintUtil;
import javevolution.ui.Theme;
import javevolution.ui.WindowFrame;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;

/** Custom draggable title bar with window controls. */
public final class TitleBar extends JComponent {
    private final App app;
    private final JFrame window;
    private final WindowFrame chrome;
    private int hoverButton = -1;
    private Point dragScreenStart;
    private Point dragWindowStart;

    public TitleBar(App app, JFrame window, WindowFrame chrome) {
        this.app = app;
        this.window = window;
        this.chrome = chrome;
        setOpaque(true);
        setFocusable(false);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                int b = buttonAt(e.getX());
                if (b == 0) {
                    window.setState(java.awt.Frame.ICONIFIED);
                    return;
                }
                if (b == 1) {
                    chrome.toggleMaximize();
                    app.onWindowStateChanged();
                    repaint();
                    return;
                }
                if (b == 2) {
                    app.exit();
                    return;
                }
                if (e.getClickCount() == 2) {
                    chrome.toggleMaximize();
                    app.onWindowStateChanged();
                    repaint();
                    return;
                }
                if (!chrome.isMaximized()) {
                    dragScreenStart = e.getLocationOnScreen();
                    dragWindowStart = window.getLocation();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                dragScreenStart = null;
                dragWindowStart = null;
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int b = buttonAt(e.getX());
                if (b != hoverButton) {
                    hoverButton = b;
                    setCursor(b >= 0 ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                            : Cursor.getDefaultCursor());
                    repaint();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (dragScreenStart == null || dragWindowStart == null) {
                    return;
                }
                Point now = e.getLocationOnScreen();
                window.setLocation(dragWindowStart.x + now.x - dragScreenStart.x,
                        dragWindowStart.y + now.y - dragScreenStart.y);
            }
        });
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(120, Theme.s(46));
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    private int buttonAt(int x) {
        int bw = Theme.s(44);
        int right = getWidth();
        for (int i = 0; i < 3; i++) {
            int left = right - bw * (3 - i);
            if (x >= left && x < left + bw) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            PaintUtil.setup(g);
            int w = getWidth();
            int h = getHeight();
            g.setColor(new Color(0x0A0D13));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(255, 255, 255, 18));
            g.drawLine(0, h - 1, w, h - 1);

            double mark = Theme.s(20);
            double markY = (h - mark) / 2.0;
            Logo.draw(g, Theme.s(13), markY, mark, Logo.Style.CREATURE);
            Font nameFont = Theme.uiBold(12.5f);
            double nameX = Theme.s(13) + mark + Theme.s(9);
            PaintUtil.text(g, "JAVEvolution", nameX, h / 2.0 + Theme.s(4.2), nameFont, Theme.TEXT);
            double nameW = PaintUtil.textWidth(g, "JAVEvolution", nameFont);
            PaintUtil.text(g, "v" + App.VERSION,
                    nameX + nameW + Theme.s(14), h / 2.0 + Theme.s(4), Theme.ui(10f),
                    Theme.alpha(Theme.TEXT_FAINT, 0.9));

            String title = app.screens() == null ? "" : app.screens().title();
            PaintUtil.centerText(g, title, w / 2.0, h / 2.0, Theme.ui(11.5f), Theme.alpha(Theme.TEXT_DIM, 0.85));

            int bw = Theme.s(44);
            for (int i = 0; i < 3; i++) {
                int left = w - bw * (3 - i);
                boolean hover = hoverButton == i;
                if (hover) {
                    g.setColor(i == 2 ? Theme.alpha(Theme.DANGER, 0.75) : Theme.alpha(Color.WHITE, 0.06));
                    g.fillRect(left, 0, bw, h);
                }
                Color iconColor = i == 2 && hover ? Color.WHITE : Theme.TEXT_DIM;
                Icons.Id id;
                if (i == 0) {
                    id = Icons.Id.MINIMIZE;
                } else if (i == 1) {
                    id = chrome.isMaximized() ? Icons.Id.RESTORE : Icons.Id.MAXIMIZE;
                } else {
                    id = Icons.Id.CLOSE;
                }
                Icons.drawCentered(g, id, left + bw / 2.0, h / 2.0, Theme.s(15), iconColor, 1.7);
            }
        } finally {
            g.dispose();
        }
    }

    public void refreshMetrics() {
        setPreferredSize(new Dimension(120, Theme.s(46)));
        revalidate();
        repaint();
    }

    public void clickMaximizeForTest() {
        SwingUtilities.invokeLater(() -> {
            chrome.toggleMaximize();
            app.onWindowStateChanged();
            repaint();
        });
    }
}
