package javevolution.creature;

import javevolution.ui.Lang;

import java.util.List;
import java.util.function.Supplier;

/** Built-in starter creatures shown in the editor's preset library. */
public final class Presets {
    public record Preset(String id, String nameKey, String descKey, Supplier<Blueprint> factory) {
    }

    private Presets() {
    }

    public static List<Preset> all() {
        return List.of(
                new Preset("biped", "editor.preset.biped.name", "editor.preset.biped.desc", Presets::biped),
                new Preset("worm", "editor.preset.worm.name", "editor.preset.worm.desc", Presets::worm),
                new Preset("hopper", "editor.preset.hopper.name", "editor.preset.hopper.desc", Presets::hopper),
                new Preset("spider", "editor.preset.spider.name", "editor.preset.spider.desc", Presets::spider));
    }

    public static Blueprint byId(String id) {
        for (Preset preset : all()) {
            if (preset.id().equals(id)) {
                return preset.factory().get();
            }
        }
        return null;
    }

    public static Blueprint biped() {
        Blueprint bp = Blueprint.blank(Lang.t("editor.preset.biped.name"));
        Part torso = box(bp, 0, 1.30, 0.60, 0.84, 0);
        Part head = circle(bp, 0, 1.99, 0.32);
        bone(bp, torso, head);

        for (double side : new double[]{-1, 1}) {
            Part armUpper = box(bp, side * 0.42, 1.38, 0.13, 0.42, side * 0.06);
            Part armLower = box(bp, side * 0.47, 0.98, 0.11, 0.38, side * 0.10);
            Part thigh = box(bp, side * 0.18, 0.64, 0.18, 0.46, 0);
            Part shin = box(bp, side * 0.21, 0.25, 0.15, 0.42, 0);
            Part foot = box(bp, side * 0.25, 0.055, 0.32, 0.10, 0);

            hinge(bp, torso, armUpper, true, 0.80);
            hinge(bp, armUpper, armLower, true, 1.00);
            hinge(bp, torso, thigh, true, 0.55);
            hinge(bp, thigh, shin, true, 0.85);
            hinge(bp, shin, foot, true, 0.25);

            muscle(bp, torso, thigh, side * 0.55, 0.80, side * 0.10, -0.90, 26);
            muscle(bp, thigh, shin, side * 0.20, 0.80, side * 0.10, -0.90, 20);
            muscle(bp, torso, armUpper, side * 0.55, 0.55, side * 0.10, -0.85, 16);
        }
        bp.sanitize();
        return bp;
    }

    public static Blueprint worm() {
        Blueprint bp = Blueprint.blank(Lang.t("editor.preset.worm.name"));
        Part[] segments = new Part[6];
        for (int i = 0; i < segments.length; i++) {
            segments[i] = box(bp, -1.05 + i * 0.42, 0.22, 0.40, 0.24, 0);
        }
        for (int i = 0; i < segments.length - 1; i++) {
            hinge(bp, segments[i], segments[i + 1], true, 0.55);
            muscle(bp, segments[i], segments[i + 1], 0, 0.90, 0, 0.90, 16);
        }
        bp.sanitize();
        return bp;
    }

    public static Blueprint hopper() {
        Blueprint bp = Blueprint.blank(Lang.t("editor.preset.hopper.name"));
        Part body = box(bp, 0, 0.95, 0.62, 0.44, 0);
        Part head = circle(bp, 0.42, 1.18, 0.26);
        bone(bp, body, head);

        Part thigh = box(bp, -0.18, 0.52, 0.16, 0.46, -0.50);
        Part shin = box(bp, -0.42, 0.12, 0.12, 0.44, 0.75);
        Part foot = box(bp, -0.58, 0.04, 0.30, 0.09, 0);
        hinge(bp, body, thigh, true, 0.90);
        hinge(bp, thigh, shin, true, 1.20);
        hinge(bp, shin, foot, true, 0.30);

        Part frontThigh = box(bp, 0.30, 0.50, 0.13, 0.38, 0.45);
        Part frontShin = box(bp, 0.45, 0.15, 0.10, 0.32, -0.15);
        Part frontFoot = box(bp, 0.54, 0.035, 0.24, 0.07, 0);
        hinge(bp, body, frontThigh, true, 0.90);
        hinge(bp, frontThigh, frontShin, true, 0.80);
        hinge(bp, frontShin, frontFoot, true, 0.25);

        muscle(bp, body, shin, -0.40, 0.80, 0.10, -0.90, 45);
        muscle(bp, thigh, shin, 0.10, 0.85, 0, -0.90, 16);
        muscle(bp, body, frontShin, 0.50, 0.70, 0, -0.90, 22);
        bp.sanitize();
        return bp;
    }

    public static Blueprint spider() {
        Blueprint bp = Blueprint.blank(Lang.t("editor.preset.spider.name"));
        Part body = circle(bp, 0, 1.05, 0.55);
        for (double side : new double[]{-1, 1}) {
            for (int k = 0; k < 3; k++) {
                double angle = -0.20 - k * 0.38;
                double dirX = side * Math.cos(angle);
                double dirY = Math.sin(angle);
                double upperAngle = Math.atan2(dirY, dirX) - Math.PI * 0.5;

                Part upper = box(bp, dirX * 0.40, 1.05 + dirY * 0.40,
                        0.10, 0.44, upperAngle);
                Part lower = box(bp, dirX * 0.82, 1.05 + dirY * 0.82 - 0.12,
                        0.08, 0.42, side * 0.12);

                hinge(bp, body, upper, true, 0.85);
                hinge(bp, upper, lower, true, 1.00);
                muscle(bp, body, lower, side * 0.70, 0.10, 0, 0.90, 16);
            }
        }
        bp.sanitize();
        return bp;
    }

    private static Part box(Blueprint bp, double x, double y, double w, double h, double angle) {
        return bp.addPart(new Part(Part.Kind.BOX, x, y, w, h, angle));
    }

    private static Part circle(Blueprint bp, double x, double y, double diameter) {
        return bp.addPart(new Part(Part.Kind.CIRCLE, x, y, diameter, diameter, 0));
    }

    private static Connector bone(Blueprint bp, Part a, Part b) {
        return BlueprintGeometry.connect(bp, Connector.Kind.BONE, a, b);
    }

    private static Connector hinge(Blueprint bp, Part a, Part b, boolean limit, double range) {
        Connector connector = BlueprintGeometry.connect(bp, Connector.Kind.HINGE, a, b);
        if (connector != null) {
            connector.limit = limit;
            connector.limitRange = range;
        }
        return connector;
    }

    private static Connector muscle(Blueprint bp, Part a, Part b,
                                    double ax, double ay, double bx, double by, double strength) {
        Connector connector = new Connector(Connector.Kind.MUSCLE, a.id, b.id);
        connector.ax = ax;
        connector.ay = ay;
        connector.bx = bx;
        connector.by = by;
        connector.strength = strength;
        return bp.addConnector(connector);
    }
}
