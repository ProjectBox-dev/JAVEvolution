package javevolution.creature;

import javevolution.io.Json;
import javevolution.physics.Aabb;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Editable creature plan: a list of rigid parts and the bones, hinges and muscles
 * between them. Blueprints are persisted as small JSON files in Save/blueprints.
 */
public final class Blueprint {
    public static final int FORMAT = 1;
    public static final int MAX_PARTS = 200;
    public static final int MAX_CONNECTORS = 400;

    public String name = "Creature";
    public String id = "";
    public long createdAt = System.currentTimeMillis();
    public long updatedAt = createdAt;
    public final List<Part> parts = new ArrayList<>();
    public final List<Connector> connectors = new ArrayList<>();

    public static Blueprint blank(String name) {
        Blueprint blueprint = new Blueprint();
        blueprint.name = name;
        return blueprint;
    }

    public Part part(int id) {
        for (Part part : parts) {
            if (part.id == id) {
                return part;
            }
        }
        return null;
    }

    public Connector connector(int id) {
        for (Connector connector : connectors) {
            if (connector.id == id) {
                return connector;
            }
        }
        return null;
    }

    public int nextPartId() {
        int max = 0;
        for (Part part : parts) {
            max = Math.max(max, part.id);
        }
        return max + 1;
    }

    public int nextConnectorId() {
        int max = 0;
        for (Connector connector : connectors) {
            max = Math.max(max, connector.id);
        }
        return max + 1;
    }

    public Part addPart(Part part) {
        if (part == null) {
            return null;
        }
        if (parts.size() >= MAX_PARTS) {
            return null;
        }
        part.id = nextPartId();
        parts.add(part);
        return part;
    }

    public Connector addConnector(Connector connector) {
        if (connector == null || parts.size() < 2 || connectors.size() >= MAX_CONNECTORS) {
            return null;
        }
        if (connector.a == connector.b || part(connector.a) == null || part(connector.b) == null) {
            return null;
        }
        connector.id = nextConnectorId();
        connector.clampValues();
        connectors.add(connector);
        return connector;
    }

    public boolean removePart(int id) {
        boolean removed = parts.removeIf(p -> p.id == id);
        if (removed) {
            connectors.removeIf(c -> c.a == id || c.b == id);
        }
        return removed;
    }

    public boolean removeConnector(int id) {
        return connectors.removeIf(c -> c.id == id);
    }

    public Part duplicatePart(int id, double dx, double dy) {
        Part source = part(id);
        if (source == null || parts.size() >= MAX_PARTS) {
            return null;
        }
        Part copy = source.copy();
        copy.id = 0;
        copy.x += dx;
        copy.y += dy;
        return addPart(copy);
    }

    public Part mirrorPart(int id) {
        Part source = part(id);
        if (source == null || parts.size() >= MAX_PARTS) {
            return null;
        }
        Part copy = source.copy();
        copy.id = 0;
        copy.x = -copy.x;
        copy.angle = -copy.angle;
        return addPart(copy);
    }

    public int unlinkedPartCount() {
        Set<Integer> linked = new HashSet<>();
        for (Connector connector : connectors) {
            linked.add(connector.a);
            linked.add(connector.b);
        }
        int count = 0;
        for (Part part : parts) {
            if (!linked.contains(part.id)) {
                count++;
            }
        }
        return count;
    }

    public boolean hasParts() {
        return !parts.isEmpty();
    }

    /** {minX, minY, maxX, maxY} including shape extents, or zeroes for an empty plan. */
    public double[] bounds() {
        if (parts.isEmpty()) {
            return new double[]{0, 0, 0, 0};
        }
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        Aabb box = new Aabb();
        for (Part part : parts) {
            part.createShape().computeAabb(box, part.x, part.y, part.angle);
            minX = Math.min(minX, box.minX);
            minY = Math.min(minY, box.minY);
            maxX = Math.max(maxX, box.maxX);
            maxY = Math.max(maxY, box.maxY);
        }
        return new double[]{minX, minY, maxX, maxY};
    }

    public Blueprint copy() {
        return fromMap(toMap());
    }

    public void sanitize() {
        name = name == null ? "Creature" : name.trim();
        if (name.isEmpty()) {
            name = "Creature";
        }
        if (name.length() > 64) {
            name = name.substring(0, 64).trim();
        }
        if (id == null) {
            id = "";
        }

        if (parts.size() > MAX_PARTS) {
            parts.subList(MAX_PARTS, parts.size()).clear();
        }
        Set<Integer> used = new HashSet<>();
        int maxId = 0;
        for (Part part : parts) {
            if (part == null) {
                continue;
            }
            part.kind = part.kind == null ? Part.Kind.BOX : part.kind;
            part.x = finite(part.x, 0);
            part.y = finite(part.y, 0);
            part.angle = finite(part.angle, 0);
            part.w = clamp(finite(part.w, 0.5), 0.05, 3.0);
            part.h = clamp(finite(part.h, 0.5), 0.05, 3.0);
            part.density = clamp(finite(part.density, 1), 0.2, 12);
            part.friction = clamp(finite(part.friction, 0.6), 0, 1.5);
            part.restitution = clamp(finite(part.restitution, 0.02), 0, 1);
            maxId = Math.max(maxId, part.id);
        }
        for (Part part : parts) {
            if (part.id <= 0 || !used.add(part.id)) {
                part.id = ++maxId;
                used.add(part.id);
            }
        }

        if (connectors.size() > MAX_CONNECTORS) {
            connectors.subList(MAX_CONNECTORS, connectors.size()).clear();
        }
        connectors.removeIf(c -> c == null || part(c.a) == null || part(c.b) == null || c.a == c.b);
        Set<Integer> usedConnectors = new HashSet<>();
        int maxConnectorId = 0;
        for (Connector connector : connectors) {
            connector.kind = connector.kind == null ? Connector.Kind.BONE : connector.kind;
            connector.ax = finite(connector.ax, 0.5);
            connector.ay = finite(connector.ay, 0.5);
            connector.bx = finite(connector.bx, -0.5);
            connector.by = finite(connector.by, 0.5);
            connector.clampValues();
            BlueprintGeometry.projectAnchors(connector, part(connector.a), part(connector.b));
            maxConnectorId = Math.max(maxConnectorId, connector.id);
        }
        for (Connector connector : connectors) {
            if (connector.id <= 0 || !usedConnectors.add(connector.id)) {
                connector.id = ++maxConnectorId;
                usedConnectors.add(connector.id);
            }
        }
    }

    // ------------------------------------------------------------------ json

    public Map<String, Object> toMap() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", FORMAT);
        root.put("name", name);
        root.put("id", id);
        root.put("created", createdAt);
        root.put("updated", updatedAt);

        List<Object> partList = new ArrayList<>();
        for (Part part : parts) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", part.id);
            map.put("kind", part.kind.id());
            map.put("x", round(part.x));
            map.put("y", round(part.y));
            map.put("angle", round(part.angle));
            map.put("w", round(part.w));
            map.put("h", round(part.h));
            map.put("density", round(part.density));
            map.put("friction", round(part.friction));
            map.put("restitution", round(part.restitution));
            partList.add(map);
        }
        root.put("parts", partList);

        List<Object> connectorList = new ArrayList<>();
        for (Connector connector : connectors) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", connector.id);
            map.put("kind", connector.kind.id());
            map.put("a", connector.a);
            map.put("b", connector.b);
            map.put("ax", round(connector.ax));
            map.put("ay", round(connector.ay));
            map.put("bx", round(connector.bx));
            map.put("by", round(connector.by));
            if (connector.kind == Connector.Kind.MUSCLE) {
                map.put("min", round(connector.minRatio));
                map.put("max", round(connector.maxRatio));
                map.put("strength", round(connector.strength));
            }
            if (connector.kind == Connector.Kind.HINGE) {
                map.put("limit", connector.limit);
                map.put("range", round(connector.limitRange));
            }
            connectorList.add(map);
        }
        root.put("connectors", connectorList);
        return root;
    }

    public String toJson() {
        return Json.write(toMap());
    }

    public static Blueprint fromJson(String text) {
        return fromMap(Json.obj(Json.parse(text)));
    }

    public static Blueprint fromMap(Map<String, Object> root) {
        Blueprint blueprint = new Blueprint();
        blueprint.name = Json.str(root, "name", "Creature");
        blueprint.id = Json.str(root, "id", "");
        blueprint.createdAt = (long) Json.num(root, "created", System.currentTimeMillis());
        blueprint.updatedAt = (long) Json.num(root, "updated", blueprint.createdAt);

        int maxPart = 0;
        Set<Integer> partIds = new HashSet<>();
        for (Object value : Json.arr(root.get("parts"))) {
            Map<String, Object> map = Json.obj(value);
            Part part = new Part();
            part.kind = Part.Kind.parse(Json.str(map, "kind", "box"));
            part.x = Json.num(map, "x", 0);
            part.y = Json.num(map, "y", 0);
            part.angle = Json.num(map, "angle", 0);
            part.w = Json.num(map, "w", 0.5);
            part.h = Json.num(map, "h", 0.5);
            part.density = Json.num(map, "density", 1);
            part.friction = Json.num(map, "friction", 0.6);
            part.restitution = Json.num(map, "restitution", 0.02);
            int id = Json.i(map, "id", 0);
            if (id <= 0 || !partIds.add(id)) {
                id = maxPart + 1;
                partIds.add(id);
            }
            part.id = id;
            maxPart = Math.max(maxPart, id);
            blueprint.parts.add(part);
        }

        int maxConnector = 0;
        Set<Integer> connectorIds = new HashSet<>();
        for (Object value : Json.arr(root.get("connectors"))) {
            Map<String, Object> map = Json.obj(value);
            Connector connector = new Connector();
            connector.kind = Connector.Kind.parse(Json.str(map, "kind", "bone"));
            connector.a = Json.i(map, "a", 0);
            connector.b = Json.i(map, "b", 0);
            connector.ax = Json.num(map, "ax", 0.5);
            connector.ay = Json.num(map, "ay", 0.5);
            connector.bx = Json.num(map, "bx", -0.5);
            connector.by = Json.num(map, "by", 0.5);
            connector.minRatio = Json.num(map, "min", 0.55);
            connector.maxRatio = Json.num(map, "max", 1.15);
            connector.strength = Json.num(map, "strength", 32);
            connector.limit = Json.bool(map, "limit", false);
            connector.limitRange = Json.num(map, "range", 0.45);
            int id = Json.i(map, "id", 0);
            if (id <= 0 || !connectorIds.add(id)) {
                id = maxConnector + 1;
                connectorIds.add(id);
            }
            connector.id = id;
            maxConnector = Math.max(maxConnector, id);
            if (connector.a != connector.b
                    && blueprint.part(connector.a) != null
                    && blueprint.part(connector.b) != null) {
                blueprint.connectors.add(connector);
            }
        }

        blueprint.sanitize();
        return blueprint;
    }

    @Override
    public String toString() {
        return name + " (" + parts.size() + " parts, " + connectors.size() + " connectors)";
    }

    private static double finite(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    private static double clamp(double value, double min, double max) {
        return value < min ? min : Math.min(value, max);
    }

    private static double round(double value) {
        return Math.rint(value * 10000.0) / 10000.0;
    }

    public static String formatDate(long time) {
        return java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT)
                .format(java.time.Instant.ofEpochMilli(time)
                        .atZone(java.time.ZoneId.systemDefault()));
    }
}
