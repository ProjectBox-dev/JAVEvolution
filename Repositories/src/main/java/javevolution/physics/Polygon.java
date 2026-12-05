package javevolution.physics;

/**
 * Convex polygon whose local origin is the centroid of its vertices.
 * Vertices are stored counter-clockwise with outward unit normals.
 */
public final class Polygon extends Shape {
    private final double[] vertices;
    private final double[] normals;
    private final double area;
    private final double radius;

    public Polygon(double... points) {
        if (points.length < 6 || points.length % 2 != 0) {
            throw new IllegalArgumentException("polygon needs at least three points");
        }
        int count = points.length / 2;
        double area2 = 0;
        double cx = 0;
        double cy = 0;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            double xi = points[i * 2];
            double yi = points[i * 2 + 1];
            double xj = points[j * 2];
            double yj = points[j * 2 + 1];
            double cross = xi * yj - xj * yi;
            area2 += cross;
            cx += (xi + xj) * cross;
            cy += (yi + yj) * cross;
        }
        if (Math.abs(area2) < 1e-9) {
            throw new IllegalArgumentException("degenerate polygon");
        }
        double rawArea = area2 * 0.5;
        cx /= 3 * area2;
        cy /= 3 * area2;

        double[] verts = new double[count * 2];
        for (int i = 0; i < count; i++) {
            verts[i * 2] = points[i * 2] - cx;
            verts[i * 2 + 1] = points[i * 2 + 1] - cy;
        }
        if (rawArea < 0) {
            // Make the winding counter-clockwise.
            double[] reversed = new double[count * 2];
            for (int i = 0; i < count; i++) {
                int src = count - 1 - i;
                reversed[i * 2] = verts[src * 2];
                reversed[i * 2 + 1] = verts[src * 2 + 1];
            }
            verts = reversed;
        }
        this.vertices = verts;
        this.area = Math.abs(rawArea);
        this.normals = new double[count * 2];
        double maxR = 0;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            double dx = verts[j * 2] - verts[i * 2];
            double dy = verts[j * 2 + 1] - verts[i * 2 + 1];
            double len = Math.hypot(dx, dy);
            if (len < 1e-9) {
                throw new IllegalArgumentException("duplicate polygon vertex");
            }
            normals[i * 2] = dy / len;
            normals[i * 2 + 1] = -dx / len;
            maxR = Math.max(maxR, Math.hypot(verts[i * 2], verts[i * 2 + 1]));
        }
        this.radius = maxR;
    }

    public static Polygon box(double width, double height) {
        double hw = width * 0.5;
        double hh = height * 0.5;
        return new Polygon(-hw, -hh, hw, -hh, hw, hh, -hw, hh);
    }

    /** Regular polygon with the given side count and circumradius. */
    public static Polygon regular(int sides, double circumradius) {
        if (sides < 3) {
            throw new IllegalArgumentException("sides must be >= 3");
        }
        double[] pts = new double[sides * 2];
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides + Math.PI / 2;
            pts[i * 2] = Math.cos(a) * circumradius;
            pts[i * 2 + 1] = Math.sin(a) * circumradius;
        }
        return new Polygon(pts);
    }

    /** Triangular wedge, useful for ramps. */
    public static Polygon ramp(double width, double height) {
        double hw = width * 0.5;
        return new Polygon(-hw, -height * 0.5, hw, -height * 0.5, -hw, height * 0.5);
    }

    public int count() {
        return vertices.length / 2;
    }

    public double vertexX(int i) {
        return vertices[i * 2];
    }

    public double vertexY(int i) {
        return vertices[i * 2 + 1];
    }

    public double normalX(int i) {
        return normals[i * 2];
    }

    public double normalY(int i) {
        return normals[i * 2 + 1];
    }

    /** Copy of the local vertices as x,y pairs. */
    public double[] vertices() {
        return vertices.clone();
    }

    @Override
    public double area() {
        return area;
    }

    @Override
    public double inertia(double mass) {
        int count = count();
        double sum = 0;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            double xi = vertices[i * 2];
            double yi = vertices[i * 2 + 1];
            double xj = vertices[j * 2];
            double yj = vertices[j * 2 + 1];
            double cross = xi * yj - xj * yi;
            sum += cross * (xi * xi + xj * xi + xj * xj + yi * yi + yj * yi + yj * yj);
        }
        double inertia = mass * sum / (12.0 * area);
        // Guard against degenerate floating point results.
        return inertia > 0 ? inertia : mass * 0.01;
    }

    @Override
    public Aabb computeAabb(Aabb out, double x, double y, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (int i = 0; i < count(); i++) {
            double vx = vertices[i * 2];
            double vy = vertices[i * 2 + 1];
            double wx = x + vx * cos - vy * sin;
            double wy = y + vx * sin + vy * cos;
            minX = Math.min(minX, wx);
            minY = Math.min(minY, wy);
            maxX = Math.max(maxX, wx);
            maxY = Math.max(maxY, wy);
        }
        return out.set(minX, minY, maxX, maxY);
    }

    @Override
    public boolean containsPoint(double x, double y, double angle, double px, double py) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double dx = px - x;
        double dy = py - y;
        double lx = dx * cos + dy * sin;
        double ly = -dx * sin + dy * cos;
        for (int i = 0; i < count(); i++) {
            double nx = normals[i * 2];
            double ny = normals[i * 2 + 1];
            double ex = vertices[i * 2];
            double ey = vertices[i * 2 + 1];
            if ((lx - ex) * nx + (ly - ey) * ny > 0) {
                return false;
            }
        }
        return true;
    }

    @Override
    public double radius() {
        return radius;
    }

    @Override
    public String toString() {
        return "Polygon(" + count() + " vertices, area " + String.format(java.util.Locale.ROOT, "%.3f", area) + ")";
    }
}
