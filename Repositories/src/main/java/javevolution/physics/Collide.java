package javevolution.physics;

/** Narrow phase collision detection producing contact manifolds. */
public final class Collide {
    private static final double EPS = 1e-9;

    private Collide() {
    }

    public static Manifold collide(Body a, Body b) {
        Shape sa = a.shape();
        Shape sb = b.shape();
        if (sa instanceof Circle ca && sb instanceof Circle cb) {
            return circleCircle(a, b, ca, cb);
        }
        if (sa instanceof Circle ca && sb instanceof Polygon pb) {
            return circlePolygon(a, b, ca, pb);
        }
        if (sa instanceof Polygon pa && sb instanceof Circle cb) {
            Manifold m = circlePolygon(b, a, cb, pa);
            return m == null ? null : flip(m, a, b);
        }
        return polygonPolygon(a, b, (Polygon) sa, (Polygon) sb);
    }

    private static Manifold flip(Manifold source, Body a, Body b) {
        Manifold m = new Manifold(a, b, source.normal.neg());
        m.friction = source.friction;
        m.restitution = source.restitution;
        for (Manifold.ContactPoint p : source.points) {
            m.addPoint(p.x, p.y, p.separation);
        }
        return m;
    }

    private static Manifold circleCircle(Body a, Body b, Circle ca, Circle cb) {
        double dx = b.x() - a.x();
        double dy = b.y() - a.y();
        double radius = ca.radius + cb.radius;
        double distSq = dx * dx + dy * dy;
        if (distSq > radius * radius) {
            return null;
        }
        double dist = Math.sqrt(distSq);
        Vec2 normal = dist > EPS ? new Vec2(dx / dist, dy / dist) : new Vec2(1, 0);
        Manifold m = new Manifold(a, b, normal);
        double px = a.x() + normal.x * (ca.radius - 0.5 * (radius - dist));
        double py = a.y() + normal.y * (ca.radius - 0.5 * (radius - dist));
        m.addPoint(px, py, dist - radius);
        return m;
    }

    private static Manifold circlePolygon(Body circleBody, Body polyBody, Circle circle, Polygon poly) {
        double cos = Math.cos(polyBody.angle());
        double sin = Math.sin(polyBody.angle());
        double dx = circleBody.x() - polyBody.x();
        double dy = circleBody.y() - polyBody.y();
        double lx = dx * cos + dy * sin;
        double ly = -dx * sin + dy * cos;

        int count = poly.count();
        boolean inside = true;
        double bestDistSq = Double.MAX_VALUE;
        double qx = 0;
        double qy = 0;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            double ex = poly.vertexX(i);
            double ey = poly.vertexY(i);
            double fx = poly.vertexX(j);
            double fy = poly.vertexY(j);
            if ((lx - ex) * poly.normalX(i) + (ly - ey) * poly.normalY(i) > 0) {
                inside = false;
            }
            double ex2 = fx - ex;
            double ey2 = fy - ey;
            double lenSq = ex2 * ex2 + ey2 * ey2;
            double t = lenSq > EPS ? ((lx - ex) * ex2 + (ly - ey) * ey2) / lenSq : 0;
            t = Math.max(0, Math.min(1, t));
            double px = ex + ex2 * t;
            double py = ey + ey2 * t;
            double ddx = lx - px;
            double ddy = ly - py;
            double d2 = ddx * ddx + ddy * ddy;
            if (d2 < bestDistSq) {
                bestDistSq = d2;
                qx = px;
                qy = py;
            }
        }

        double dist = Math.sqrt(bestDistSq);
        if (!inside && dist > circle.radius) {
            return null;
        }

        double nx = qx - lx;
        double ny = qy - ly;
        double len = Math.hypot(nx, ny);
        if (len > EPS) {
            nx /= len;
            ny /= len;
        } else {
            nx = poly.normalX(0);
            ny = poly.normalY(0);
        }

        double separation;
        if (inside) {
            separation = -(circle.radius + dist);
            // The contact normal must point from the circle into the polygon.
            // For a circle inside, the nearest-face direction points outwards,
            // so flip it to push the circle out of the polygon.
            nx = -nx;
            ny = -ny;
        } else {
            separation = dist - circle.radius;
        }
        if (separation > 0.005) {
            return null;
        }

        double worldNx = nx * cos - ny * sin;
        double worldNy = nx * sin + ny * cos;
        Manifold m = new Manifold(circleBody, polyBody, new Vec2(worldNx, worldNy));

        double px = polyBody.x() + qx * cos - qy * sin;
        double py = polyBody.y() + qx * sin + qy * cos;
        m.addPoint(px, py, separation);
        return m;
    }

    private static Manifold polygonPolygon(Body a, Body b, Polygon pa, Polygon pb) {
        double[] wa = worldVertices(a, pa);
        double[] wb = worldVertices(b, pb);
        double[] na = worldNormals(a, pa);
        double[] nb = worldNormals(b, pb);
        int countA = pa.count();
        int countB = pb.count();

        double bestSepA = -Double.MAX_VALUE;
        int faceA = 0;
        for (int i = 0; i < countA; i++) {
            double nx = na[i * 2];
            double ny = na[i * 2 + 1];
            double px = wa[i * 2];
            double py = wa[i * 2 + 1];
            double minSep = Double.MAX_VALUE;
            for (int j = 0; j < countB; j++) {
                double s = (wb[j * 2] - px) * nx + (wb[j * 2 + 1] - py) * ny;
                if (s < minSep) {
                    minSep = s;
                }
            }
            if (minSep > bestSepA) {
                bestSepA = minSep;
                faceA = i;
            }
        }
        if (bestSepA > 0) {
            return null;
        }

        double bestSepB = -Double.MAX_VALUE;
        int faceB = 0;
        for (int i = 0; i < countB; i++) {
            double nx = nb[i * 2];
            double ny = nb[i * 2 + 1];
            double px = wb[i * 2];
            double py = wb[i * 2 + 1];
            double minSep = Double.MAX_VALUE;
            for (int j = 0; j < countA; j++) {
                double s = (wa[j * 2] - px) * nx + (wa[j * 2 + 1] - py) * ny;
                if (s < minSep) {
                    minSep = s;
                }
            }
            if (minSep > bestSepB) {
                bestSepB = minSep;
                faceB = i;
            }
        }
        if (bestSepB > 0) {
            return null;
        }

        boolean refA = bestSepA >= bestSepB - 0.0005;
        int refFace = refA ? faceA : faceB;
        int refCount = refA ? countA : countB;
        double[] refVerts = refA ? wa : wb;
        double[] refNormals = refA ? na : nb;
        double[] incVerts = refA ? wb : wa;
        int incCount = refA ? countB : countA;
        double[] incNormals = refA ? nb : na;

        double refNx = refNormals[refFace * 2];
        double refNy = refNormals[refFace * 2 + 1];
        int nextRef = (refFace + 1) % refCount;

        // Reference face endpoints.
        double v1x = refVerts[refFace * 2];
        double v1y = refVerts[refFace * 2 + 1];
        double v2x = refVerts[nextRef * 2];
        double v2y = refVerts[nextRef * 2 + 1];

        // Incident face: the one most anti-parallel to the reference normal.
        int incident = 0;
        double minDot = Double.MAX_VALUE;
        for (int i = 0; i < incCount; i++) {
            double dot = incNormals[i * 2] * refNx + incNormals[i * 2 + 1] * refNy;
            if (dot < minDot) {
                minDot = dot;
                incident = i;
            }
        }
        int incidentNext = (incident + 1) % incCount;
        Vec2[] clipped = {
                new Vec2(incVerts[incident * 2], incVerts[incident * 2 + 1]),
                new Vec2(incVerts[incidentNext * 2], incVerts[incidentNext * 2 + 1])
        };

        double tx = v2x - v1x;
        double ty = v2y - v1y;
        double tLen = Math.hypot(tx, ty);
        if (tLen < EPS) {
            return null;
        }
        tx /= tLen;
        ty /= tLen;

        Vec2[] scratch = new Vec2[2];
        int kept = clip(clipped, -tx, -ty, -(tx * v1x + ty * v1y), scratch);
        if (kept < 2) {
            return null;
        }
        clipped = scratch;
        scratch = new Vec2[2];
        kept = clip(clipped, tx, ty, tx * v2x + ty * v2y, scratch);
        if (kept < 2) {
            return null;
        }
        clipped = scratch;

        double nx = refA ? refNx : -refNx;
        double ny = refA ? refNy : -refNy;
        Manifold m = new Manifold(a, b, new Vec2(nx, ny));
        for (Vec2 p : clipped) {
            double separation = (p.x - v1x) * refNx + (p.y - v1y) * refNy;
            if (separation <= 0.002) {
                m.addPoint(p.x, p.y, separation);
            }
        }
        if (m.points.isEmpty()) {
            return null;
        }
        return m;
    }

    private static double[] worldVertices(Body body, Polygon poly) {
        double cos = Math.cos(body.angle());
        double sin = Math.sin(body.angle());
        int count = poly.count();
        double[] out = new double[count * 2];
        for (int i = 0; i < count; i++) {
            double vx = poly.vertexX(i);
            double vy = poly.vertexY(i);
            out[i * 2] = body.x() + vx * cos - vy * sin;
            out[i * 2 + 1] = body.y() + vx * sin + vy * cos;
        }
        return out;
    }

    private static double[] worldNormals(Body body, Polygon poly) {
        double cos = Math.cos(body.angle());
        double sin = Math.sin(body.angle());
        int count = poly.count();
        double[] out = new double[count * 2];
        for (int i = 0; i < count; i++) {
            double nx = poly.normalX(i);
            double ny = poly.normalY(i);
            out[i * 2] = nx * cos - ny * sin;
            out[i * 2 + 1] = nx * sin + ny * cos;
        }
        return out;
    }

    /**
     * Clips a segment against the half plane {@code nx*x + ny*y <= offset}.
     * Returns the number of kept points written into {@code out}.
     */
    private static int clip(Vec2[] segment, double nx, double ny, double offset, Vec2[] out) {
        int kept = 0;
        Vec2 a = segment[0];
        Vec2 b = segment[1];
        double da = nx * a.x + ny * a.y - offset;
        double db = nx * b.x + ny * b.y - offset;
        if (da <= 0) {
            out[kept++] = a;
        }
        if (db <= 0) {
            out[kept++] = b;
        }
        if (da * db < 0) {
            double t = da / (da - db);
            double ix = a.x + (b.x - a.x) * t;
            double iy = a.y + (b.y - a.y) * t;
            Vec2 point = new Vec2(ix, iy);
            if (kept < 2) {
                out[kept++] = point;
            }
        }
        return kept;
    }
}
