package javevolution.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/** Vector stroke icons drawn in a 24x24 coordinate space. */
public final class Icons {
    public enum Id {
        PLAY, EDIT, TROPHY, GEAR, GLOBE, FOLDER, BACK, CLOSE,
        MINIMIZE, MAXIMIZE, RESTORE, CHEVRON_RIGHT, CHEVRON_LEFT, CHEVRON_DOWN,
        SPARK, CHART, RESET, INFO, DNA, PLUS, DOT_GRID, MUSCLE,
        SELECT, BOX, CIRCLE, TRIANGLE, BONE, HINGE, ERASE, SAVE, UNDO, REDO,
        STOP, PAUSE, MIRROR
    }

    private Icons() {
    }

    public static void draw(Graphics2D g, Id id, double x, double y, double size, Color color, double weight) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            double sc = size / 24.0;
            g2.translate(x, y);
            g2.scale(sc, sc);
            g2.setColor(color);
            g2.setStroke(new BasicStroke((float) weight, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Double();
            switch (id) {
                case PLAY -> {
                    p.moveTo(7.5, 4.8);
                    p.lineTo(19, 12);
                    p.lineTo(7.5, 19.2);
                    p.closePath();
                    g2.fill(p);
                }
                case EDIT -> {
                    p.moveTo(4, 20);
                    p.lineTo(5.2, 14.8);
                    p.lineTo(15.4, 4.6);
                    p.lineTo(19.4, 8.6);
                    p.lineTo(9.2, 18.8);
                    p.closePath();
                    g2.draw(p);
                    g2.draw(new Line2D.Double(13.4, 6.6, 17.4, 10.6));
                }
                case TROPHY -> {
                    p.moveTo(7.5, 4.2);
                    p.lineTo(16.5, 4.2);
                    p.lineTo(16.5, 8.2);
                    p.curveTo(16.5, 11.3, 14.5, 13.2, 12, 13.2);
                    p.curveTo(9.5, 13.2, 7.5, 11.3, 7.5, 8.2);
                    p.closePath();
                    g2.draw(p);

                    Path2D left = new Path2D.Double();
                    left.moveTo(7.6, 6.2);
                    left.curveTo(4.6, 6.0, 3.6, 8.0, 4.6, 9.9);
                    left.curveTo(5.3, 11.3, 6.6, 11.9, 7.9, 11.6);
                    g2.draw(left);

                    Path2D right = new Path2D.Double();
                    right.moveTo(16.4, 6.2);
                    right.curveTo(19.4, 6.0, 20.4, 8.0, 19.4, 9.9);
                    right.curveTo(18.7, 11.3, 17.4, 11.9, 16.1, 11.6);
                    g2.draw(right);

                    g2.draw(new Line2D.Double(12, 13.2, 12, 18.2));
                    g2.draw(new Line2D.Double(9.6, 18.2, 14.4, 18.2));
                    g2.draw(new Line2D.Double(8.2, 20, 15.8, 20));
                }
                case GEAR -> {
                    Path2D cog = new Path2D.Double(Path2D.WIND_EVEN_ODD);
                    double ccx = 12, ccy = 12;
                    double rOut = 9.5, rBody = 7.1, rHole = 3.1;
                    int teeth = 8;
                    double step = Math.PI * 2 / teeth;
                    for (int i = 0; i < teeth; i++) {
                        double a = i * step;
                        double tip = step * 0.19;
                        double base = step * 0.36;
                        double[] aa = {a - base, a - tip, a + tip, a + base};
                        double[] rr = {rBody, rOut, rOut, rBody};
                        for (int k = 0; k < 4; k++) {
                            double px = ccx + Math.cos(aa[k]) * rr[k];
                            double py = ccy + Math.sin(aa[k]) * rr[k];
                            if (i == 0 && k == 0) {
                                cog.moveTo(px, py);
                            } else {
                                cog.lineTo(px, py);
                            }
                        }
                    }
                    cog.closePath();
                    cog.moveTo(ccx + rHole, ccy);
                    for (int i = 1; i <= 48; i++) {
                        double a = -Math.PI * 2 * i / 48;
                        cog.lineTo(ccx + Math.cos(a) * rHole, ccy + Math.sin(a) * rHole);
                    }
                    cog.closePath();
                    g2.fill(cog);
                }
                case GLOBE -> {
                    g2.draw(new Ellipse2D.Double(4, 4, 16, 16));
                    g2.draw(new Ellipse2D.Double(8.2, 4, 7.6, 16));
                    g2.draw(new Ellipse2D.Double(4, 9, 16, 6));
                }
                case FOLDER -> {
                    p.moveTo(3.2, 7);
                    p.lineTo(9.2, 7);
                    p.lineTo(11.2, 9.4);
                    p.lineTo(20.8, 9.4);
                    p.lineTo(20.8, 19);
                    p.lineTo(3.2, 19);
                    p.closePath();
                    g2.draw(p);
                }
                case BACK -> {
                    g2.draw(new Line2D.Double(20, 12, 5, 12));
                    p.moveTo(11, 6);
                    p.lineTo(5, 12);
                    p.lineTo(11, 18);
                    g2.draw(p);
                }
                case CLOSE -> {
                    g2.draw(new Line2D.Double(6.5, 6.5, 17.5, 17.5));
                    g2.draw(new Line2D.Double(17.5, 6.5, 6.5, 17.5));
                }
                case MINIMIZE -> g2.draw(new Line2D.Double(6, 12.5, 18, 12.5));
                case MAXIMIZE -> g2.draw(new Rectangle2D.Double(5.5, 5.5, 13, 13));
                case RESTORE -> {
                    g2.draw(new Rectangle2D.Double(8, 8, 11, 11));
                    p.moveTo(5.5, 15.5);
                    p.lineTo(5.5, 5.5);
                    p.lineTo(15.5, 5.5);
                    g2.draw(p);
                }
                case CHEVRON_RIGHT -> {
                    p.moveTo(9, 5);
                    p.lineTo(16, 12);
                    p.lineTo(9, 19);
                    g2.draw(p);
                }
                case CHEVRON_LEFT -> {
                    p.moveTo(15, 5);
                    p.lineTo(8, 12);
                    p.lineTo(15, 19);
                    g2.draw(p);
                }
                case CHEVRON_DOWN -> {
                    p.moveTo(5, 9);
                    p.lineTo(12, 16);
                    p.lineTo(19, 9);
                    g2.draw(p);
                }
                case SPARK -> {
                    p.moveTo(12, 2.4);
                    p.quadTo(13.6, 10.4, 21.6, 12);
                    p.quadTo(13.6, 13.6, 12, 21.6);
                    p.quadTo(10.4, 13.6, 2.4, 12);
                    p.quadTo(10.4, 10.4, 12, 2.4);
                    p.closePath();
                    g2.fill(p);
                }
                case CHART -> {
                    g2.draw(new Line2D.Double(4, 3.5, 4, 20));
                    g2.draw(new Line2D.Double(4, 20, 20.5, 20));
                    p.moveTo(6.5, 16);
                    p.lineTo(10.5, 10.5);
                    p.lineTo(13.5, 13.5);
                    p.lineTo(19.5, 6);
                    g2.draw(p);
                }
                case RESET -> {
                    g2.draw(new Arc2D.Double(4, 4, 16, 16, 40, 290, Arc2D.OPEN));
                    p.moveTo(18.4, 3.2);
                    p.lineTo(20, 8.6);
                    p.lineTo(14.8, 9.8);
                    g2.draw(p);
                }
                case INFO -> {
                    g2.draw(new Ellipse2D.Double(4, 4, 16, 16));
                    g2.fill(new Ellipse2D.Double(11.1, 7, 1.8, 1.8));
                    g2.draw(new Line2D.Double(12, 11, 12, 17));
                }
                case DNA -> {
                    p.moveTo(7, 3);
                    p.curveTo(7, 9, 17, 15, 17, 21);
                    g2.draw(p);
                    p = new Path2D.Double();
                    p.moveTo(17, 3);
                    p.curveTo(17, 9, 7, 15, 7, 21);
                    g2.draw(p);
                    g2.draw(new Line2D.Double(8.6, 7.4, 15.4, 7.4));
                    g2.draw(new Line2D.Double(10, 12, 14, 12));
                    g2.draw(new Line2D.Double(8.6, 16.6, 15.4, 16.6));
                }
                case PLUS -> {
                    g2.draw(new Line2D.Double(12, 5, 12, 19));
                    g2.draw(new Line2D.Double(5, 12, 19, 12));
                }
                case DOT_GRID -> {
                    for (int ix = 0; ix < 4; ix++) {
                        for (int iy = 0; iy < 4; iy++) {
                            g2.fill(new Ellipse2D.Double(3.5 + ix * 5.6, 3.5 + iy * 5.6, 1.8, 1.8));
                        }
                    }
                }
                case MUSCLE -> {
                    p.moveTo(4.5, 18.5);
                    p.curveTo(8.5, 8.5, 15.5, 15.5, 19.5, 5.5);
                    g2.draw(p);
                    g2.fill(new Ellipse2D.Double(3, 17, 3.2, 3.2));
                    g2.fill(new Ellipse2D.Double(17.8, 4.2, 3.2, 3.2));
                }
                case SELECT -> {
                    p.moveTo(5.4, 3.8);
                    p.lineTo(18.4, 11.2);
                    p.lineTo(12.8, 12.4);
                    p.lineTo(16.4, 19.2);
                    p.lineTo(13.4, 20.8);
                    p.lineTo(9.8, 13.9);
                    p.lineTo(5.4, 17.6);
                    p.closePath();
                    g2.draw(p);
                }
                case BOX -> g2.draw(new Rectangle2D.Double(4.4, 5.4, 15.2, 13.2));
                case CIRCLE -> g2.draw(new Ellipse2D.Double(4.2, 4.2, 15.6, 15.6));
                case TRIANGLE -> {
                    p.moveTo(12, 4.4);
                    p.lineTo(20.2, 19.2);
                    p.lineTo(3.8, 19.2);
                    p.closePath();
                    g2.draw(p);
                }
                case BONE -> {
                    g2.draw(new Line2D.Double(7.4, 16.6, 16.6, 7.4));
                    g2.draw(new Ellipse2D.Double(4.8, 16.2, 5.2, 5.2));
                    g2.draw(new Ellipse2D.Double(14.0, 2.6, 5.2, 5.2));
                }
                case HINGE -> {
                    g2.draw(new Line2D.Double(3.6, 18.4, 12, 12));
                    g2.draw(new Line2D.Double(20.4, 18.4, 12, 12));
                    g2.fill(new Ellipse2D.Double(9.4, 9.4, 5.2, 5.2));
                }
                case ERASE -> {
                    p.moveTo(4.2, 15.2);
                    p.lineTo(12.4, 4.8);
                    p.lineTo(19.8, 10.6);
                    p.lineTo(13.4, 18.8);
                    p.lineTo(8.0, 18.8);
                    p.closePath();
                    g2.draw(p);
                    g2.draw(new Line2D.Double(8.4, 15.4, 15.2, 9.4));
                }
                case SAVE -> {
                    p.moveTo(4.2, 4.4);
                    p.lineTo(16.4, 4.4);
                    p.lineTo(20, 8);
                    p.lineTo(20, 19.6);
                    p.lineTo(4.2, 19.6);
                    p.closePath();
                    g2.draw(p);
                    g2.draw(new Rectangle2D.Double(8, 4.4, 7.4, 5.4));
                    g2.draw(new Rectangle2D.Double(7.2, 13.6, 9.6, 6));
                }
                case UNDO -> {
                    g2.draw(new Arc2D.Double(4.5, 5.5, 15, 13.5, 40, 250, Arc2D.OPEN));
                    p.moveTo(4.6, 4.2);
                    p.lineTo(4.2, 10);
                    p.lineTo(9.8, 9.2);
                    g2.draw(p);
                }
                case REDO -> {
                    g2.draw(new Arc2D.Double(4.5, 5.5, 15, 13.5, 290, -250, Arc2D.OPEN));
                    p.moveTo(19.4, 4.2);
                    p.lineTo(19.8, 10);
                    p.lineTo(14.2, 9.2);
                    g2.draw(p);
                }
                case STOP -> g2.fill(new Rectangle2D.Double(6.5, 6.5, 11, 11));
                case PAUSE -> {
                    g2.fill(new Rectangle2D.Double(7, 5.5, 3.4, 13));
                    g2.fill(new Rectangle2D.Double(13.6, 5.5, 3.4, 13));
                }
                case MIRROR -> {
                    g2.draw(new Line2D.Double(12, 3.4, 12, 20.6));
                    Path2D left = new Path2D.Double();
                    left.moveTo(9.4, 6.6);
                    left.lineTo(9.4, 17.4);
                    left.lineTo(3.4, 12);
                    left.closePath();
                    g2.draw(left);
                    Path2D right = new Path2D.Double();
                    right.moveTo(14.6, 6.6);
                    right.lineTo(14.6, 17.4);
                    right.lineTo(20.6, 12);
                    right.closePath();
                    g2.draw(right);
                }
            }
        } finally {
            g2.dispose();
        }
    }

    public static void drawCentered(Graphics2D g, Id id, double cx, double cy, double size, Color color,
                                    double weight) {
        draw(g, id, cx - size / 2, cy - size / 2, size, color, weight);
    }

    public static Shape star(double cx, double cy, double outer, double inner, int points) {
        GeneralPath p = new GeneralPath();
        for (int i = 0; i < points * 2; i++) {
            double r = (i % 2 == 0) ? outer : inner;
            double a = -Math.PI / 2 + Math.PI * i / points;
            double px = cx + Math.cos(a) * r;
            double py = cy + Math.sin(a) * r;
            if (i == 0) {
                p.moveTo(px, py);
            } else {
                p.lineTo(px, py);
            }
        }
        p.closePath();
        return p;
    }
}
