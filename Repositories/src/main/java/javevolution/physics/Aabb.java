package javevolution.physics;

/** Mutable axis aligned bounding box used by the broadphase. */
public final class Aabb {
    public double minX;
    public double minY;
    public double maxX;
    public double maxY;

    public Aabb() {
        this(0, 0, 0, 0);
    }

    public Aabb(double minX, double minY, double maxX, double maxY) {
        this.minX = minX;
        this.minY = minY;
        this.maxX = maxX;
        this.maxY = maxY;
    }

    public Aabb set(double minX, double minY, double maxX, double maxY) {
        this.minX = minX;
        this.minY = minY;
        this.maxX = maxX;
        this.maxY = maxY;
        return this;
    }

    public Aabb set(Aabb o) {
        return set(o.minX, o.minY, o.maxX, o.maxY);
    }

    public double width() {
        return maxX - minX;
    }

    public double height() {
        return maxY - minY;
    }

    public boolean overlaps(Aabb o) {
        return maxX >= o.minX && o.maxX >= minX && maxY >= o.minY && o.maxY >= minY;
    }

    public boolean contains(double x, double y) {
        return x >= minX && x <= maxX && y >= minY && y <= maxY;
    }

    public Aabb include(double x, double y) {
        minX = Math.min(minX, x);
        minY = Math.min(minY, y);
        maxX = Math.max(maxX, x);
        maxY = Math.max(maxY, y);
        return this;
    }

    @Override
    public String toString() {
        return "[" + minX + ", " + minY + " .. " + maxX + ", " + maxY + "]";
    }
}
