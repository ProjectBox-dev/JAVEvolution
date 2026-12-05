package javevolution.creature;

import javevolution.physics.Aabb;
import javevolution.physics.Circle;
import javevolution.physics.Polygon;
import javevolution.physics.Shape;

import java.util.Locale;

/**
 * One solid piece of a creature blueprint. Coordinates are metres relative to the
 * blueprint origin, angles are radians. Connectors address parts by stable ids.
 */
public final class Part {
    public enum Kind {
        BOX, CIRCLE, TRIANGLE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Kind parse(String value) {
            if (value == null) {
                return BOX;
            }
            return switch (value.toLowerCase(Locale.ROOT)) {
                case "circle", "ball" -> CIRCLE;
                case "triangle", "tri" -> TRIANGLE;
                default -> BOX;
            };
        }
    }

    public int id;
    public Kind kind = Kind.BOX;
    public double x;
    public double y;
    public double angle;
    /** Width for boxes and triangles, diameter for circles. */
    public double w = 0.5;
    /** Height for boxes and triangles, ignored by circles. */
    public double h = 0.5;
    public double density = 1;
    public double friction = 0.6;
    public double restitution = 0.02;

    public Part() {
    }

    public Part(Kind kind, double x, double y, double w, double h, double angle) {
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.angle = angle;
    }

    public Shape createShape() {
        return switch (kind) {
            case CIRCLE -> new Circle(Math.max(0.02, w * 0.5));
            case TRIANGLE -> new Polygon(-w * 0.5, -h * 0.5, w * 0.5, -h * 0.5, 0, h * 0.5);
            default -> Polygon.box(Math.max(0.04, w), Math.max(0.04, h));
        };
    }

    public double boundingRadius() {
        return createShape().radius();
    }

    /** Local axis-aligned extents of the shape, as {left, right, bottom, top}. */
    public double[] localExtents() {
        Aabb box = createShape().computeAabb(new Aabb(), 0, 0, 0);
        return new double[]{-box.minX, box.maxX, -box.minY, box.maxY};
    }

    /**
     * Converts a normalised anchor ([-1..1] on both axes) to unrotated local
     * coordinates, snapped onto the shape outline. Anchors must touch the real
     * surface: circles and triangles do not fill their AABB corners.
     */
    public double[] anchorLocal(double ax, double ay) {
        double[] e = localExtents();
        double px = ax >= 0 ? ax * e[1] : ax * e[0];
        double py = ay >= 0 ? ay * e[3] : ay * e[2];
        return projectLocal(px, py);
    }

    /** Nearest point on the shape outline for unrotated local coordinates. */
    public double[] projectLocal(double lx, double ly) {
        if (kind == Kind.CIRCLE) {
            double r = Math.max(0.02, w * 0.5);
            double len = Math.hypot(lx, ly);
            if (len < 1e-9) {
                return new double[]{r, 0};
            }
            return new double[]{lx / len * r, ly / len * r};
        }
        Polygon polygon = (Polygon) createShape();
        int count = polygon.count();
        double bestDist = Double.POSITIVE_INFINITY;
        double bestX = 0;
        double bestY = 0;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            double ax = polygon.vertexX(i);
            double ay = polygon.vertexY(i);
            double ex = polygon.vertexX(j) - ax;
            double ey = polygon.vertexY(j) - ay;
            double lenSq = ex * ex + ey * ey;
            double t = lenSq < 1e-12 ? 0
                    : ((lx - ax) * ex + (ly - ay) * ey) / lenSq;
            t = t < 0 ? 0 : Math.min(t, 1);
            double px = ax + ex * t;
            double py = ay + ey * t;
            double dist = (lx - px) * (lx - px) + (ly - py) * (ly - py);
            if (dist < bestDist) {
                bestDist = dist;
                bestX = px;
                bestY = py;
            }
        }
        return new double[]{bestX, bestY};
    }

    /** Converts unrotated local coordinates to a normalised anchor inside [-1..1]. */
    public double[] normalizeLocal(double lx, double ly) {
        double[] e = localExtents();
        double ax = lx >= 0 ? lx / Math.max(1e-6, e[1]) : lx / Math.max(1e-6, e[0]);
        double ay = ly >= 0 ? ly / Math.max(1e-6, e[3]) : ly / Math.max(1e-6, e[2]);
        return new double[]{clamp(ax), clamp(ay)};
    }

    /**
     * Intersection of a ray from the shape centre with its outline, in unrotated local
     * space. Used to place bones and hinges on the surface between two parts.
     */
    public double[] boundaryLocal(double dirX, double dirY) {
        double len = Math.hypot(dirX, dirY);
        if (len < 1e-9) {
            dirX = 0;
            dirY = 1;
        } else {
            dirX /= len;
            dirY /= len;
        }
        if (kind == Kind.CIRCLE) {
            double r = Math.max(0.02, w * 0.5);
            return new double[]{dirX * r, dirY * r};
        }
        Polygon polygon = (Polygon) createShape();
        double[] v = polygon.vertices();
        int count = polygon.count();
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            double ax = v[i * 2];
            double ay = v[i * 2 + 1];
            double ex = v[j * 2] - ax;
            double ey = v[j * 2 + 1] - ay;
            double den = dirX * ey - dirY * ex;
            if (Math.abs(den) < 1e-9) {
                continue;
            }
            double t = (ax * ey - ay * ex) / den;
            double u = (ax * dirY - ay * dirX) / den;
            if (t >= -1e-9 && u >= -1e-9 && u <= 1 + 1e-9) {
                best = Math.min(best, Math.max(0, t));
            }
        }
        if (!Double.isFinite(best)) {
            return new double[]{dirX * boundingRadius(), dirY * boundingRadius()};
        }
        return new double[]{dirX * best, dirY * best};
    }

    public double worldX(double lx, double ly) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return x + lx * cos - ly * sin;
    }

    public double worldY(double lx, double ly) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return y + lx * sin + ly * cos;
    }

    public boolean contains(double worldX, double worldY) {
        return createShape().containsPoint(x, y, angle, worldX, worldY);
    }

    public Part copy() {
        Part p = new Part(kind, x, y, w, h, angle);
        p.id = id;
        p.density = density;
        p.friction = friction;
        p.restitution = restitution;
        return p;
    }

    private static double clamp(double v) {
        return v < -1 ? -1 : Math.min(v, 1);
    }
}
