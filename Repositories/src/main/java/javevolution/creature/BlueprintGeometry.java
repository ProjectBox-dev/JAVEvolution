package javevolution.creature;

/** Geometry helpers for placing connector anchors on part surfaces. */
public final class BlueprintGeometry {
    private BlueprintGeometry() {
    }

    /** Creates a connector with sensible surface anchors between two parts. */
    public static Connector connect(Blueprint blueprint, Connector.Kind kind, Part a, Part b) {
        if (blueprint == null || a == null || b == null || a.id == b.id) {
            return null;
        }
        Connector connector = new Connector(kind, a.id, b.id);
        setDefaultAnchors(connector, a, b, kind == Connector.Kind.MUSCLE);
        return blueprint.addConnector(connector);
    }

    /**
     * Picks boundary points along the line between the two centres. Muscles are
     * shifted sideways so a contraction produces a visible bend instead of only
     * pulling the parts straight together. All offsets are computed in metres in
     * each part's local frame and snapped back to the real outline, so anchors on
     * circles and triangles always touch the shape.
     */
    public static void setDefaultAnchors(Connector connector, Part a, Part b, boolean bent) {
        double dx = b.x - a.x;
        double dy = b.y - a.y;
        double len = Math.hypot(dx, dy);
        if (len < 1e-9) {
            dx = 1;
            dy = 0;
            len = 1;
        }
        double ux = dx / len;
        double uy = dy / len;

        double[] localA = localBoundary(a, ux, uy);
        double[] localB = localBoundary(b, -ux, -uy);
        if (bent) {
            localA = bentLocal(a, localA, ux, uy);
            localB = bentLocal(b, localB, ux, uy);
        }
        setAnchor(connector, true, a, localA);
        setAnchor(connector, false, b, localB);
    }

    /** Snaps stored anchors onto the part outlines; heals blueprints from older versions. */
    public static void projectAnchors(Connector connector, Part a, Part b) {
        if (connector == null || a == null || b == null) {
            return;
        }
        double[] localA = a.anchorLocal(connector.ax, connector.ay);
        double[] localB = b.anchorLocal(connector.bx, connector.by);
        setAnchor(connector, true, a, localA);
        setAnchor(connector, false, b, localB);
    }

    private static double[] localBoundary(Part part, double dirX, double dirY) {
        double cos = Math.cos(part.angle);
        double sin = Math.sin(part.angle);
        return part.boundaryLocal(dirX * cos + dirY * sin, dirY * cos - dirX * sin);
    }

    private static double[] bentLocal(Part part, double[] point, double ux, double uy) {
        double cos = Math.cos(part.angle);
        double sin = Math.sin(part.angle);
        // World perpendicular (-uy, ux) rotated into the part's local frame.
        double px = -uy * cos + ux * sin;
        double py = uy * sin + ux * cos;
        double spread = spread(part);
        return part.projectLocal(point[0] + px * spread, point[1] + py * spread);
    }

    private static void setAnchor(Connector connector, boolean first, Part part, double[] local) {
        double[] normalised = part.normalizeLocal(local[0], local[1]);
        if (first) {
            connector.ax = normalised[0];
            connector.ay = normalised[1];
        } else {
            connector.bx = normalised[0];
            connector.by = normalised[1];
        }
    }

    private static double spread(Part part) {
        double[] e = part.localExtents();
        double width = e[0] + e[1];
        double height = e[2] + e[3];
        return Math.min(width, height) * 0.45;
    }
}
