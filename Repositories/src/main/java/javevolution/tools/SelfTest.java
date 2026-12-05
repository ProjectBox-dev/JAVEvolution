package javevolution.tools;

import javevolution.app.DataPaths;
import javevolution.app.Settings;
import javevolution.brand.Logo;
import javevolution.creature.Blueprint;
import javevolution.creature.BlueprintGeometry;
import javevolution.creature.BlueprintStore;
import javevolution.creature.Connector;
import javevolution.creature.Creature;
import javevolution.creature.Part;
import javevolution.creature.Presets;
import javevolution.evolution.Champion;
import javevolution.evolution.EvolutionRun;
import javevolution.evolution.EvolutionSettings;
import javevolution.evolution.EvolutionStore;
import javevolution.evolution.Goal;
import javevolution.evolution.Trial;
import javevolution.io.Json;
import javevolution.neural.Brain;
import javevolution.neural.Genome;
import javevolution.physics.Body;
import javevolution.physics.Circle;
import javevolution.physics.Collide;
import javevolution.physics.DistanceJoint;
import javevolution.physics.Manifold;
import javevolution.physics.Muscle;
import javevolution.physics.Polygon;
import javevolution.physics.RevoluteJoint;
import javevolution.physics.Vec2;
import javevolution.physics.World;
import javevolution.ui.FontRegistry;
import javevolution.ui.Lang;
import javevolution.util.Fs;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Headless sanity checks: run with --selftest. */
public final class SelfTest {
    private static int passed;
    private static int failed;
    private static final List<String> PROBLEMS = new ArrayList<>();

    private SelfTest() {
    }

    public static int run() {
        System.out.println("JAVEvolution self-test");
        System.out.println("----------------------");
        Path tmp = locateRoot().resolve("build").resolve("selftest");
        try {
            Files.createDirectories(tmp);
        } catch (Exception e) {
            System.out.println("[FAIL] cannot create " + tmp + ": " + e);
            return 1;
        }

        test("json round-trip", () -> jsonRoundTrip());
        test("json with BOM", SelfTest::jsonBom);
        test("settings save/load", () -> settingsRoundTrip(tmp));
        test("localization parity", SelfTest::localizationParity);
        test("atomic file write", () -> atomicWrite(tmp));
        test("logo rendering", SelfTest::logoRendering);
        test("ico container", SelfTest::icoContainer);
        test("font registry fallback", SelfTest::fontRegistry);
        test("program folder detection", () -> {
            Path dir = DataPaths.detectProgramDir();
            if (dir == null || dir.getFileName() == null) {
                throw new IllegalStateException("unable to detect program folder");
            }
            System.out.println("       program folder: " + dir);
        });
        test("physics free fall", SelfTest::physicsFreeFall);
        test("physics collision response", SelfTest::physicsCollision);
        test("physics box stack", SelfTest::physicsStack);
        test("physics bone joint", SelfTest::physicsJoint);
        test("physics hinge joint", SelfTest::physicsHinge);
        test("physics muscle contraction", SelfTest::physicsMuscle);
        test("physics determinism", SelfTest::physicsDeterminism);
        test("physics stability", SelfTest::physicsStability);
        test("blueprint json round-trip", SelfTest::blueprintJson);
        test("blueprint sanitize", SelfTest::blueprintSanitize);
        test("blueprint slugify", SelfTest::blueprintSlugify);
        test("blueprint store", () -> blueprintStore(tmp));
        test("blueprint presets", SelfTest::blueprintPresets);
        test("connector anchors", SelfTest::connectorAnchors);
        test("creature simulation", SelfTest::creatureSimulation);
        test("neural forward pass", SelfTest::neuralForward);
        test("genome json and mutation", SelfTest::genomeJson);
        test("genome crossover", SelfTest::genomeCrossover);
        test("trial determinism", SelfTest::trialDeterminism);
        test("trial goals", SelfTest::trialGoals);
        test("evolution generation", SelfTest::evolutionGeneration);
        test("evolution parallel", SelfTest::evolutionParallel);
        test("evolution learning", SelfTest::evolutionLearning);
        test("evolution store", () -> evolutionStore(tmp));
        test("champion seed", SelfTest::championSeed);
        test("champion library", () -> championLibrary(tmp));

        System.out.println("----------------------");
        System.out.println("Passed: " + passed + ", failed: " + failed);
        for (String problem : PROBLEMS) {
            System.out.println("  - " + problem);
        }
        return failed == 0 ? 0 : 1;
    }

    private interface Check {
        void run() throws Exception;
    }

    private static void test(String name, Check check) {
        try {
            check.run();
            passed++;
            System.out.println("[PASS] " + name);
        } catch (Throwable t) {
            failed++;
            String message = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            PROBLEMS.add(name + ": " + message);
            System.out.println("[FAIL] " + name + ": " + message);
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private static void jsonRoundTrip() {
        String source = "{\"a\":1,\"b\":[true,null,\"x\\n\"],\"c\":{\"d\":2.5}}";
        Map<String, Object> root = Json.obj(Json.parse(source));
        assertTrue(Json.i(root, "a", -1) == 1, "number a");
        List<Object> b = Json.arr(root.get("b"));
        assertTrue(b.size() == 3, "array size");
        assertTrue("x\n".equals(b.get(2)), "escaped string");
        Map<String, Object> c = Json.obj(root.get("c"));
        assertTrue(Math.abs(Json.num(c, "d", 0) - 2.5) < 1e-9, "nested number");
        String written = Json.write(root);
        Map<String, Object> again = Json.obj(Json.parse(written));
        assertTrue(Json.i(again, "a", -1) == 1, "round-trip number");
    }

    private static void jsonBom() {
        Map<String, Object> root = Json.obj(Json.parse("\uFEFF{\"language\":\"en\"}"));
        assertTrue("en".equals(Json.str(root, "language", "ru")), "BOM skipped");
    }

    private static void settingsRoundTrip(Path tmp) throws Exception {
        Path file = tmp.resolve("settings.json");
        Settings s = new Settings();
        s.lang = "en";
        s.uiScale = 1.15;
        s.accent = "violet";
        s.windowW = 1234;
        s.windowH = 777;
        s.maximized = true;
        s.labGhostOpacity = 0.31;
        s.labAutoFocus = false;
        s.save(file);
        Settings loaded = Settings.load(file);
        assertTrue("en".equals(loaded.lang), "language");
        assertTrue(Math.abs(loaded.uiScale - 1.15) < 1e-6, "scale");
        assertTrue("violet".equals(loaded.accent), "accent");
        assertTrue(loaded.windowW == 1234 && loaded.windowH == 777, "window size");
        assertTrue(loaded.maximized, "maximized");
        assertTrue(Math.abs(loaded.labGhostOpacity - 0.31) < 1e-6, "lab opacity");
        assertTrue(!loaded.labAutoFocus, "lab focus mode");
    }

    private static void localizationParity() {
        List<String> problems = Lang.parityProblems();
        assertTrue(problems.isEmpty(), String.join("; ", problems));
        assertTrue(!Lang.t("app.name").isBlank(), "app name key");
        Lang.set("en");
        assertTrue(Lang.t("menu.exit.title").equals("Quit"), "english lookup");
        Lang.set("ru");
        assertTrue(Lang.t("menu.exit.title").equals("Выход"), "russian lookup");
    }

    private static void atomicWrite(Path tmp) throws Exception {
        Path file = tmp.resolve("atomic.txt");
        Fs.writeAtomic(file, "hello");
        assertTrue("hello".equals(Fs.readOrNull(file)), "content");
        Fs.writeAtomic(file, "world");
        assertTrue("world".equals(Fs.readOrNull(file)), "overwrite");
        Files.deleteIfExists(file);
    }

    private static void logoRendering() throws Exception {
        BufferedImage img = Logo.render(256, Logo.Style.CREATURE);
        assertTrue(img.getWidth() == 256 && img.getHeight() == 256, "image size");
        boolean painted = false;
        for (int y = 0; y < 256 && !painted; y += 4) {
            for (int x = 0; x < 256; x += 4) {
                if ((img.getRGB(x, y) >>> 24) > 10) {
                    painted = true;
                    break;
                }
            }
        }
        assertTrue(painted, "pixels painted");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        assertTrue(out.size() > 1000, "png payload");
    }

    private static void icoContainer() throws Exception {
        Map<Integer, BufferedImage> images = new LinkedHashMap<>();
        images.put(16, Logo.render(16, Logo.Style.CREATURE));
        images.put(256, Logo.render(256, Logo.Style.CREATURE));
        byte[] ico = IcoWriter.build(images);
        assertTrue(ico.length > 500, "ico size");
        int count = (ico[4] & 0xFF) | ((ico[5] & 0xFF) << 8);
        assertTrue(count == 2, "icon count");
        int type = (ico[2] & 0xFF) | ((ico[3] & 0xFF) << 8);
        assertTrue(type == 1, "icon type");
    }

    private static void fontRegistry() {
        FontRegistry.init(List.of(Paths.get("nonexistent-fonts")), "", "");
        assertTrue(FontRegistry.uiFamilyName() != null, "ui family");
        assertTrue(FontRegistry.ui(14) != null, "ui font");
    }

    private static void physicsFreeFall() {
        World world = new World();
        world.gravity = new Vec2(0, -9.81);
        Body ball = world.addCircle(0.2, 0, 0);
        ball.linearDamping = 0;
        ball.angularDamping = 0;
        ball.restitution = 0;
        for (int i = 0; i < 240; i++) {
            world.step(1.0 / 240.0);
        }
        assertTrue(Math.abs(ball.x()) < 1e-9, "no horizontal drift");
        assertTrue(Math.abs(ball.y() + 4.905) < 0.05, "fall distance, got " + ball.y());
    }

    private static void physicsCollision() {
        World world = new World();
        world.addStaticBox(12, 0.5, 0, -0.25, 0);
        Body ball = world.addCircle(0.3, 0, 1.5);
        ball.restitution = 0.2;
        for (int i = 0; i < 480; i++) {
            world.step(1.0 / 120.0);
        }
        assertTrue(ball.y() > 0.24 && ball.y() < 0.36, "ball rests on ground, y=" + ball.y());
        assertTrue(Math.abs(ball.vy()) < 0.2, "ball settled, vy=" + ball.vy());
        assertTrue(!world.contacts().isEmpty(), "contact exists");

        // Box-box manifold should have two contact points and a normal pointing from A to B.
        Body a = new Body(Polygon.box(1, 1), 0, 0, 0);
        Body b = new Body(Polygon.box(1, 1), 0.5, 0.2, 0);
        Manifold m = Collide.collide(a, b);
        assertTrue(m != null, "boxes overlap");
        assertTrue(m.points.size() == 2, "box manifold points=" + m.points.size());
        double dx = b.x() - a.x();
        double dy = b.y() - a.y();
        assertTrue(m.normal.x * dx + m.normal.y * dy > 0, "normal points A -> B");

        Body circleBody = new Body(new Circle(0.46), 0.4, 0, 0);
        Manifold cm = Collide.collide(circleBody, a);
        assertTrue(cm != null, "circle/box overlap");
        assertTrue(cm.points.size() == 1, "circle manifold");
        assertTrue(cm.normal.x < 0, "normal pushes an inner circle outwards");
        Manifold outer = Collide.collide(new Body(new Circle(0.25), 0.65, 0, 0), a);
        assertTrue(outer != null, "outer circle overlaps box");
        assertTrue(outer.normal.x < 0, "outer circle normal points to the box");

        World deep = new World();
        deep.gravity = new Vec2(0, 0);
        deep.addStaticBox(1, 1, 0, 0, 0);
        Body stuck = deep.addCircle(0.2, 0.3, 0);
        for (int i = 0; i < 8; i++) {
            deep.step(1.0 / 120.0);
        }
        assertTrue(stuck.x() > 0.5, "deep overlap is resolved outwards: " + stuck.x());
    }

    private static void physicsStack() {
        World world = new World();
        world.addStaticBox(10, 0.5, 0, -0.25, 0);
        Body[] boxes = new Body[5];
        for (int i = 0; i < boxes.length; i++) {
            boxes[i] = world.addBox(0.4, 0.4, 0, 0.2 + i * 0.401, 0);
            boxes[i].friction = 0.6;
        }
        for (int i = 0; i < 600; i++) {
            world.step(1.0 / 120.0);
        }
        for (int i = 0; i < boxes.length; i++) {
            Body body = boxes[i];
            assertTrue(Math.abs(body.x()) < 0.06, "stack x drift at " + i + ": " + body.x());
            assertTrue(Math.abs(body.y() - (0.2 + i * 0.4)) < 0.06,
                    "stack height at " + i + ": " + body.y());
            assertTrue(Double.isFinite(body.angle()), "finite angle");
        }
    }

    private static void physicsJoint() {
        World world = new World();
        Body anchor = world.addCircle(0.05, 0, 3);
        anchor.setStatic();
        Body bob = world.addBox(0.3, 0.3, 0.4, 2);
        DistanceJoint bone = world.addJoint(new DistanceJoint(anchor, bob));
        assertTrue(Math.abs(bone.restLength - Math.hypot(0.4, 1.0)) < 1e-9, "rest length");
        for (int i = 0; i < 360; i++) {
            world.step(1.0 / 120.0);
        }
        assertTrue(Math.abs(bone.currentLength() - bone.restLength) < 0.02,
                "bone length preserved: " + bone.currentLength());
        assertTrue(Double.isFinite(bob.x()) && Double.isFinite(bob.y()), "finite bob");
    }

    private static void physicsHinge() {
        World world = new World();
        Body post = world.addStaticBox(0.2, 2.0, 0, 1.0, 0);
        Body plank = world.addBox(3.0, 0.2, 0, 2.0, 0);
        RevoluteJoint hinge = world.addJoint(new RevoluteJoint(post, plank, new Vec2(0, 2)));
        plank.applyImpulse(new Vec2(0, -2.5), new Vec2(1.4, 2.0));
        for (int i = 0; i < 240; i++) {
            world.step(1.0 / 120.0);
        }
        double ax = hinge.anchorA().x;
        double ay = hinge.anchorA().y;
        double bx = hinge.anchorB().x;
        double by = hinge.anchorB().y;
        assertTrue(Math.hypot(ax - bx, ay - by) < 0.03,
                "hinge anchors stay together: " + Math.hypot(ax - bx, ay - by));
        assertTrue(Math.abs(plank.angle()) > 0.08, "plank rotated: " + plank.angle());
        assertTrue(Double.isFinite(plank.angle()), "finite angle");
    }

    private static void physicsMuscle() {
        World world = new World();
        Body anchor = world.addCircle(0.05, 0, 3);
        anchor.setStatic();
        Body bob = world.addBox(0.2, 0.2, 0, 2);
        Muscle muscle = world.addJoint(new Muscle(anchor, bob, Vec2.ZERO, Vec2.ZERO,
                0.3, 1.2, 900));
        muscle.setActivation(1);
        double before = muscle.currentLength();
        for (int i = 0; i < 240; i++) {
            world.step(1.0 / 120.0);
        }
        assertTrue(muscle.currentLength() < before - 0.5,
                "muscle contracted: " + before + " -> " + muscle.currentLength());
        assertTrue(muscle.currentLength() > 0.25, "muscle does not collapse");
    }

    private static void physicsDeterminism() {
        World first = demoWorld();
        World second = demoWorld();
        for (int i = 0; i < 600; i++) {
            first.step(1.0 / 120.0);
            second.step(1.0 / 120.0);
        }
        assertTrue(first.hash() == second.hash(), "identical hashes");
        assertTrue(first.contacts().size() == second.contacts().size(), "identical contact count");
        for (int i = 0; i < first.bodies().size(); i++) {
            Body a = first.bodies().get(i);
            Body b = second.bodies().get(i);
            assertTrue(a.x() == b.x() && a.y() == b.y() && a.angle() == b.angle(),
                    "bitwise identical body " + i);
        }
    }

    private static World demoWorld() {
        World world = new World();
        world.addStaticBox(14, 0.5, 0, -0.25, 0);
        for (int i = 0; i < 4; i++) {
            Body body = world.addBox(0.4, 0.4, 0.2 * i, 0.25 + i * 0.45, 0.08 * i);
            body.friction = 0.55;
        }
        for (int i = 0; i < 3; i++) {
            world.addCircle(0.22, 1.6 + i * 0.5, 2.4 + i * 0.3);
        }
        Body anchor = world.addCircle(0.05, -2.2, 4.2);
        anchor.setStatic();
        Body link1 = world.addBox(0.16, 0.9, -2.2, 3.6, 0.2);
        Body link2 = world.addBox(0.14, 0.8, -2.0, 2.8, -0.3);
        world.addJoint(new DistanceJoint(anchor, link1, Vec2.ZERO, Vec2.ZERO, -1));
        world.addJoint(new DistanceJoint(link1, link2, Vec2.ZERO, Vec2.ZERO, -1));
        return world;
    }

    private static void physicsStability() {
        World world = new World();
        world.addStaticBox(20, 0.5, 0, -0.25, 0);
        world.addStaticBox(0.4, 4, -5, 2, 0);
        for (int i = 0; i < 24; i++) {
            double x = (i % 6) * 0.55 - 2.0;
            double y = 2.0 + (i / 6) * 0.8;
            Body body = i % 3 == 0
                    ? world.addCircle(0.18, x, y)
                    : world.addBox(0.3, 0.3, x, y, i * 0.07);
            body.restitution = 0.1;
        }
        for (int i = 0; i < 720; i++) {
            world.step(1.0 / 120.0);
        }
        for (Body body : world.bodies()) {
            assertTrue(Double.isFinite(body.x()) && Double.isFinite(body.y()), "finite position");
            assertTrue(Math.abs(body.x()) < 30 && Math.abs(body.y()) < 30, "inside bounds");
            double speed = Math.hypot(body.vx(), body.vy());
            assertTrue(speed < 25, "bounded speed: " + speed);
        }
        assertTrue(world.contacts().size() > 3, "resting contacts");
        assertTrue(world.hash() != 0, "hash computed");
    }

    private static void blueprintJson() {
        Blueprint source = Presets.biped();
        source.name = "Тест";
        Blueprint copy = Blueprint.fromJson(source.toJson());
        assertTrue(copy.name.equals(source.name), "name: " + copy.name);
        assertTrue(copy.parts.size() == source.parts.size(), "part count");
        assertTrue(copy.connectors.size() == source.connectors.size(), "connector count");
        for (int i = 0; i < source.parts.size(); i++) {
            Part a = source.parts.get(i);
            Part b = copy.parts.get(i);
            assertTrue(a.id == b.id && a.kind == b.kind, "part identity " + i);
            assertTrue(Math.abs(a.x - b.x) < 1e-3 && Math.abs(a.y - b.y) < 1e-3,
                    "part position " + i);
            assertTrue(Math.abs(a.angle - b.angle) < 1e-3, "part angle " + i);
        }
        Connector muscle = null;
        for (Connector connector : source.connectors) {
            if (connector.kind == Connector.Kind.MUSCLE) {
                muscle = connector;
                break;
            }
        }
        assertTrue(muscle != null, "preset has a muscle");
        Connector restored = copy.connector(muscle.id);
        assertTrue(restored != null, "connector restored");
        assertTrue(restored.kind == Connector.Kind.MUSCLE, "connector kind");
        assertTrue(Math.abs(restored.ax - muscle.ax) < 1e-3, "connector anchor");
        assertTrue(Math.abs(restored.strength - muscle.strength) < 1e-3, "connector strength");
    }

    private static void blueprintSanitize() {
        Blueprint blueprint = new Blueprint();
        blueprint.name = "   ";
        Part first = blueprint.addPart(new Part(Part.Kind.BOX, 0, 0, 0.4, 0.4, 0));
        Part second = blueprint.addPart(new Part(Part.Kind.CIRCLE, 1, 0, 0.3, 0.3, 0));
        assertTrue(blueprint.addConnector(new Connector(Connector.Kind.BONE,
                first.id, second.id)) != null, "connector added");
        blueprint.connectors.add(new Connector(Connector.Kind.BONE, 91, 92));

        second.id = first.id;
        first.w = -5;
        blueprint.sanitize();

        assertTrue(blueprint.parts.size() == 2, "parts kept");
        assertTrue(blueprint.parts.get(0).id != blueprint.parts.get(1).id, "ids unique");
        assertTrue(blueprint.parts.get(0).w >= 0.05, "width clamped");
        assertTrue(blueprint.connectors.size() == 1, "orphan connector removed");
        assertTrue(!blueprint.name.isBlank(), "name filled");
    }

    private static void blueprintSlugify() {
        assertTrue("pauk".equals(BlueprintStore.slugify("Паук")),
                "cyrillic slug: " + BlueprintStore.slugify("Паук"));
        assertTrue("store-test".equals(BlueprintStore.slugify("  Store Test ")),
                "ascii slug: " + BlueprintStore.slugify("  Store Test "));
        assertTrue(!BlueprintStore.slugify("").isBlank(), "empty slug fallback");
    }

    private static void blueprintStore(Path tmp) throws Exception {
        Path dir = tmp.resolve("blueprints-" + System.nanoTime());
        BlueprintStore store = new BlueprintStore(dir);
        Blueprint source = Presets.worm();
        source.name = "Store Test";
        source.id = "";
        Path file = store.save(source);
        assertTrue(Files.isRegularFile(file), "file written");
        assertTrue(file.getFileName().toString().equals("store-test.json"),
                "file name: " + file.getFileName());

        List<BlueprintStore.Entry> entries = store.list();
        assertTrue(entries.size() == 1, "library size");
        assertTrue(entries.get(0).parts() == source.parts.size(), "entry parts");

        Blueprint loaded = store.load(file);
        assertTrue(loaded.parts.size() == source.parts.size(), "loaded parts");
        assertTrue(loaded.connectors.size() == source.connectors.size(), "loaded connectors");
        assertTrue(store.delete(entries.get(0)), "file deleted");
        assertTrue(store.list().isEmpty(), "library empty");
    }

    private static void blueprintPresets() {
        for (Presets.Preset preset : Presets.all()) {
            Blueprint blueprint = preset.factory().get();
            assertTrue(blueprint.parts.size() >= 3, preset.id() + ": too few parts");
            assertTrue(!blueprint.connectors.isEmpty(), preset.id() + ": no connectors");
            for (Connector connector : blueprint.connectors) {
                assertTrue(blueprint.part(connector.a) != null
                        && blueprint.part(connector.b) != null, preset.id() + ": dangling connector");
            }

            World world = new World();
            world.addStaticBox(20, 0.5, 0, -0.25, 0);
            double[] bounds = blueprint.bounds();
            double ox = -(bounds[0] + bounds[2]) * 0.5;
            double oy = 0.1 - bounds[1];
            Creature creature = Creature.spawn(world, blueprint, ox, oy, 0);
            assertTrue(creature.bodies().size() == blueprint.parts.size(),
                    preset.id() + ": body per part");
            assertTrue(creature.joints().size() == blueprint.connectors.size(),
                    preset.id() + ": joint per connector");
            for (int i = 0; i < 240; i++) {
                world.step(1.0 / 120.0);
            }
            for (Body body : world.bodies()) {
                assertTrue(Double.isFinite(body.x()) && Double.isFinite(body.y()),
                        preset.id() + ": finite body");
                assertTrue(Math.abs(body.x()) < 40 && Math.abs(body.y()) < 40,
                        preset.id() + ": body escaped");
            }
            creature.destroy();
            assertTrue(world.bodies().size() == 1, preset.id() + ": creature cleaned up");
        }
    }

    private static void connectorAnchors() {
        Blueprint blueprint = new Blueprint();
        Part triangle = blueprint.addPart(new Part(Part.Kind.TRIANGLE, -0.4, 1.0, 0.6, 0.6, 0.28));
        Part circle = blueprint.addPart(new Part(Part.Kind.CIRCLE, 0.6, 1.15, 0.6, 0.6, 0));
        Part triangle2 = blueprint.addPart(new Part(Part.Kind.TRIANGLE, 1.6, 1.0, 0.7, 0.5, -0.35));
        Part box = blueprint.addPart(new Part(Part.Kind.BOX, 0.6, 2.0, 0.6, 0.4, 0.4));

        for (Connector.Kind kind : Connector.Kind.values()) {
            connectAnchorCheck(blueprint, kind, triangle, circle);
            connectAnchorCheck(blueprint, kind, circle, triangle2);
            connectAnchorCheck(blueprint, kind, box, triangle2);
            connectAnchorCheck(blueprint, kind, triangle2, triangle);
        }

        for (Presets.Preset preset : Presets.all()) {
            Blueprint presetBlueprint = preset.factory().get();
            for (Connector connector : presetBlueprint.connectors) {
                assertOnSurface(presetBlueprint.part(connector.a), connector.ax, connector.ay,
                        preset.id() + ": anchor A");
                assertOnSurface(presetBlueprint.part(connector.b), connector.bx, connector.by,
                        preset.id() + ": anchor B");
            }
        }

        // Legacy blueprints (AABB corner anchors) must heal on sanitize.
        Connector legacy = BlueprintGeometry.connect(blueprint, Connector.Kind.MUSCLE, circle, box);
        legacy.ax = 1;
        legacy.ay = 1;
        legacy.bx = -1;
        legacy.by = -1;
        blueprint.sanitize();
        assertOnSurface(circle, legacy.ax, legacy.ay, "legacy anchor A");
        assertOnSurface(box, legacy.bx, legacy.by, "legacy anchor B");

        // Resizing a part keeps anchors on the outline after sanitize.
        circle.w = 0.9;
        circle.h = 0.9;
        blueprint.sanitize();
        assertOnSurface(circle, legacy.ax, legacy.ay, "resized anchor A");

        // Corrupt non-finite anchors are healed instead of breaking rendering.
        legacy.ax = Double.NaN;
        legacy.ay = Double.NaN;
        blueprint.sanitize();
        assertOnSurface(circle, legacy.ax, legacy.ay, "non-finite anchor A");
    }

    private static void connectAnchorCheck(Blueprint blueprint, Connector.Kind kind, Part a, Part b) {
        Connector connector = BlueprintGeometry.connect(blueprint, kind, a, b);
        assertTrue(connector != null, kind.id() + ": connector created");
        assertOnSurface(a, connector.ax, connector.ay, kind.id() + ": anchor A");
        assertOnSurface(b, connector.bx, connector.by, kind.id() + ": anchor B");
        assertTrue(Math.abs(connector.ax) <= 1 + 1e-9 && Math.abs(connector.ay) <= 1 + 1e-9,
                kind.id() + ": anchor A normalised");
        blueprint.removeConnector(connector.id);
    }

    private static void assertOnSurface(Part part, double ax, double ay, String label) {
        double[] local = part.anchorLocal(ax, ay);
        double distance;
        if (part.kind == Part.Kind.CIRCLE) {
            double radius = Math.max(0.02, part.w * 0.5);
            distance = Math.abs(Math.hypot(local[0], local[1]) - radius);
        } else {
            distance = edgeDistance((Polygon) part.createShape(), local[0], local[1]);
        }
        assertTrue(distance < 1e-6, label + ": off surface by " + distance
                + " (norm " + ax + "," + ay + ")");
    }

    private static double edgeDistance(Polygon polygon, double x, double y) {
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < polygon.count(); i++) {
            int j = (i + 1) % polygon.count();
            double ax = polygon.vertexX(i);
            double ay = polygon.vertexY(i);
            double ex = polygon.vertexX(j) - ax;
            double ey = polygon.vertexY(j) - ay;
            double lenSq = ex * ex + ey * ey;
            double t = lenSq < 1e-12 ? 0 : ((x - ax) * ex + (y - ay) * ey) / lenSq;
            t = t < 0 ? 0 : Math.min(t, 1);
            best = Math.min(best, Math.hypot(x - (ax + ex * t), y - (ay + ey * t)));
        }
        return best;
    }

    private static void creatureSimulation() {
        Blueprint blueprint = Presets.biped();
        World world = new World();
        world.addStaticBox(24, 0.5, 0, -0.25, 0);
        double[] bounds = blueprint.bounds();
        Creature creature = Creature.spawn(world, blueprint,
                -(bounds[0] + bounds[2]) * 0.5, 0.12 - bounds[1], 0);
        assertTrue(!creature.muscles().isEmpty(), "muscles spawned");
        assertTrue(!creature.joints().isEmpty(), "joints spawned");
        for (int i = 0; i < 900; i++) {
            creature.setAllMuscles(0.5 - 0.5 * Math.cos(world.time() * 2.2));
            world.step(1.0 / 120.0);
        }
        for (Body body : world.bodies()) {
            assertTrue(Double.isFinite(body.x()) && Double.isFinite(body.y())
                    && Double.isFinite(body.angle()), "finite body state");
            assertTrue(Math.abs(body.x()) < 40 && Math.abs(body.y()) < 40, "body inside bounds");
            assertTrue(Math.hypot(body.vx(), body.vy()) < 40, "bounded speed");
        }
        for (Muscle muscle : creature.muscles()) {
            assertTrue(Double.isFinite(muscle.currentLength()), "finite muscle length");
            assertTrue(muscle.currentLength() > 0.0, "positive muscle length");
        }
        assertTrue(!world.contacts().isEmpty(), "creature touches the ground");
        assertTrue(world.hash() != 0, "hash computed");
    }

    private static void neuralForward() {
        Brain brain = new Brain(new int[]{2, 2, 1},
                new double[]{1, 0, 0, 1, 1, -1}, new double[]{0, 0, 0});
        double[] out = brain.forward(new double[]{1, 2});
        double expected = Math.tanh(Math.tanh(1) - Math.tanh(2));
        assertTrue(Math.abs(out[0] - expected) < 1e-12,
                "forward value: " + out[0] + " expected " + expected);
        assertTrue(brain.activation(1, 0) > 0.7, "hidden activation");
        assertTrue(brain.activation(0, 1) == 2, "input stored");

        Brain biased = new Brain(new int[]{1, 1}, new double[]{2}, new double[]{0.5});
        double[] result = biased.forward(new double[]{0.5});
        assertTrue(Math.abs(result[0] - Math.tanh(1.5)) < 1e-12, "bias applied");
        assertTrue(biased.outputCount() == 1 && biased.inputCount() == 1, "topology accessors");

        boolean rejected = false;
        try {
            new Brain(new int[]{2, 3}, new double[]{1}, new double[]{0, 0, 0});
        } catch (IllegalArgumentException e) {
            rejected = true;
        }
        assertTrue(rejected, "weight count validated");
    }

    private static void genomeJson() {
        Random rng = new Random(7);
        Genome genome = Genome.random(new int[]{4, 3, 2}, rng);
        assertTrue(genome.valid(), "random genome valid");
        Genome copy = Genome.fromJson(genome.toJson());
        assertTrue(copy.compatible(genome.layers), "layers restored");
        for (int i = 0; i < genome.weights.length; i++) {
            assertTrue(Math.abs(copy.weights[i] - genome.weights[i]) < 1e-5, "weight " + i);
        }
        for (int i = 0; i < genome.biases.length; i++) {
            assertTrue(Math.abs(copy.biases[i] - genome.biases[i]) < 1e-5, "bias " + i);
        }

        double[] before = copy.weights.clone();
        copy.mutate(1.0, 0.5, rng);
        boolean changed = false;
        for (int i = 0; i < before.length; i++) {
            if (Math.abs(before[i] - copy.weights[i]) > 1e-12) {
                changed = true;
                break;
            }
        }
        assertTrue(changed, "mutation changed weights");
        for (double weight : copy.weights) {
            assertTrue(Double.isFinite(weight) && Math.abs(weight) <= 4, "mutation bounded");
        }

        boolean rejected = false;
        try {
            Genome.fromJson("{\"layers\":[4,3,2],\"weights\":[],\"biases\":[]}");
        } catch (IllegalArgumentException e) {
            rejected = true;
        }
        assertTrue(rejected, "broken genome rejected");
    }

    private static void genomeCrossover() {
        Random rng = new Random(21);
        Genome a = Genome.random(new int[]{3, 2, 1}, rng);
        Genome b = Genome.random(new int[]{3, 2, 1}, rng);
        Genome child = Genome.crossover(a, b, rng);
        assertTrue(child != null && child.valid(), "child valid");
        assertTrue(child.compatible(a.layers), "child topology");
        for (int i = 0; i < child.weights.length; i++) {
            assertTrue(child.weights[i] == a.weights[i] || child.weights[i] == b.weights[i],
                    "weight inherited " + i);
        }
        Genome foreign = Genome.random(new int[]{3, 4, 1}, rng);
        Genome fallback = Genome.crossover(a, foreign, rng);
        assertTrue(fallback.compatible(a.layers), "incompatible parent falls back");
    }

    private static void trialDeterminism() {
        Blueprint blueprint = Presets.hopper();
        Genome genome = Genome.random(EvolutionRun.topology(blueprint, 6), new Random(11));
        Trial first = new Trial(blueprint, Goal.RUN, genome, 4);
        Trial second = new Trial(blueprint, Goal.RUN, genome, 4);
        assertTrue(first.muscles().size() == second.muscles().size(), "same muscle count");
        assertTrue(first.muscles().size() > 0, "muscles wired to the brain");
        for (int i = 0; i < 480; i++) {
            first.step();
            second.step();
        }
        assertTrue(first.root().x() == second.root().x(), "identical root x");
        assertTrue(first.root().y() == second.root().y(), "identical root y");
        assertTrue(first.root().angle() == second.root().angle(), "identical angle");
        assertTrue(first.fitness() == second.fitness(), "identical fitness");
        assertTrue(Double.isFinite(first.fitness()), "finite fitness");
        first.dispose();
        second.dispose();
    }

    private static void trialGoals() {
        Blueprint blueprint = Presets.worm();
        int[] layers = EvolutionRun.topology(blueprint, 5);
        assertTrue(layers[0] == Trial.inputCount(blueprint), "input topology");
        assertTrue(layers[layers.length - 1] == Trial.outputCount(blueprint), "output topology");
        for (Goal goal : Goal.values()) {
            Genome genome = Genome.random(layers, new Random(goal.ordinal() + 3));
            Trial trial = new Trial(blueprint, goal, genome, 4);
            while (!trial.finished()) {
                trial.step();
            }
            assertTrue(Double.isFinite(trial.fitness()) && trial.fitness() >= 0,
                    goal.id() + ": fitness " + trial.fitness());
            assertTrue(trial.time() >= 4 - 1e-9 || trial.fell(), goal.id() + ": trial ended");
            assertTrue(trial.progress() > 0.99 || trial.fell(), goal.id() + ": progress");
            trial.dispose();
        }
    }

    private static void evolutionGeneration() {
        EvolutionSettings settings = new EvolutionSettings();
        settings.population = 6;
        settings.hidden = 4;
        settings.trialSeconds = 4;
        EvolutionRun run = new EvolutionRun("selftest", Presets.worm(), Goal.RUN, settings, 42);
        assertTrue(run.layers().length == 3, "one hidden layer");
        run.start();
        int guard = 0;
        while (run.generation() < 1 && guard++ < 400) {
            run.advance(20000);
        }
        assertTrue(run.generation() >= 1, "generation advanced");
        assertTrue(run.historyBest().size() >= 1, "history recorded");
        assertTrue(run.populationSize() == 6, "population kept");
        assertTrue(run.bestEver() != null, "champion selected");
        assertTrue(run.bestEverFitness() >= 0, "champion fitness");
        assertTrue(run.lastBest() <= run.bestEverFitness() + 1e-9, "record is the maximum");
        run.pause();
        assertTrue(!run.running(), "paused");
    }

    private static void evolutionParallel() {
        EvolutionSettings settings = new EvolutionSettings();
        settings.population = 8;
        settings.hidden = 4;
        settings.trialSeconds = 4;
        EvolutionRun run = new EvolutionRun("parallel", Presets.worm(), Goal.RUN, settings, 77);
        run.start();
        assertTrue(run.advance(1) == 1, "one generation step simulated");
        assertTrue(run.trials().size() == 8, "every genome has a trial: " + run.trials().size());
        assertTrue(run.trialAt(0) != run.trialAt(1), "trials are independent");
        assertTrue(run.trialAt(0).world() != run.trialAt(1).world(), "separate physics worlds");
        int leader = run.leaderIndex();
        assertTrue(leader >= 0 && leader < 8, "leader index in range");
        assertTrue(run.rankOf(leader) == 1, "leader ranks first");
        assertTrue(run.progress() > 0 && run.progress() < 1, "progress advances: " + run.progress());
        double before = run.progress();
        run.advance(60);
        assertTrue(run.progress() > before, "all trials advance together");
        int guard = 0;
        while (run.generation() < 1 && guard++ < 200) {
            run.advance(600);
        }
        assertTrue(run.generation() == 1, "generation completed");
        assertTrue(run.trials().isEmpty() || run.trials().size() == 8, "next generation reused");
        assertTrue(run.historyBest().size() == 1, "one finished generation recorded");
        run.pause();
    }

    private static void evolutionLearning() {
        EvolutionSettings settings = new EvolutionSettings();
        settings.population = 12;
        settings.hidden = 6;
        settings.trialSeconds = 4;
        EvolutionRun run = new EvolutionRun("learning", Presets.worm(), Goal.RUN, settings, 2024);
        run.start();
        int guard = 0;
        while (run.generation() < 8 && guard++ < 2000) {
            run.advance(40000);
        }
        assertTrue(run.generation() >= 8, "eight generations evaluated");
        double first = run.historyBest().get(0);
        double last = run.historyBest().get(run.historyBest().size() - 1);
        System.out.printf("       worm: gen0 best %.2f -> gen%d best %.2f, record %.2f%n",
                first, run.generation() - 1, last, run.bestEverFitness());
        assertTrue(run.bestEverFitness() > first, "learning improves the best: "
                + first + " -> " + run.bestEverFitness());
        run.pause();
    }

    private static void championSeed() {
        Blueprint worm = Presets.worm();
        EvolutionSettings settings = new EvolutionSettings();
        settings.population = 6;
        settings.hidden = 10;
        settings.trialSeconds = 4;
        EvolutionRun run = new EvolutionRun("Seed Test", worm, Goal.RUN, settings, 77);
        int[] topology = EvolutionRun.topology(worm, settings.hidden);
        Genome champion = Genome.random(topology, new Random(9));
        assertTrue(run.seedChampion(champion, 4.5), "champion seeded");
        assertTrue(Math.abs(run.bestEverFitness() - 4.5) < 1e-9, "seed fitness kept");
        assertTrue(run.bestEver() != null, "seed becomes best ever");
        assertTrue(run.genomeAt(0).compatible(topology), "seed sits in the population");
        assertTrue(run.genomeAt(0).generation == 0, "seed generation reset");
        assertTrue(!run.seedChampion(Genome.random(new int[]{3, 3}, new Random(2)), 1),
                "incompatible genome rejected");
    }

    private static void evolutionStore(Path tmp) throws Exception {
        Path progressDir = tmp.resolve("progress-" + System.nanoTime());
        Path championsDir = tmp.resolve("champions-" + System.nanoTime());
        EvolutionStore store = new EvolutionStore(progressDir, championsDir);
        EvolutionSettings settings = new EvolutionSettings();
        settings.population = 6;
        settings.hidden = 4;
        settings.trialSeconds = 4;
        EvolutionRun run = new EvolutionRun("Store Test", Presets.worm(), Goal.RUN, settings, 99);
        run.start();
        int guard = 0;
        while (run.generation() < 1 && guard++ < 400) {
            run.advance(20000);
        }
        assertTrue(store.saveProgress(run), "progress written");
        assertTrue(store.hasProgress("Store Test", Goal.RUN), "progress exists");

        EvolutionRun loaded = store.loadProgress("Store Test", Presets.worm(), Goal.RUN, settings);
        assertTrue(loaded != null, "progress loaded");
        assertTrue(loaded.generation() == run.generation(),
                "generation restored: " + loaded.generation() + " vs " + run.generation());
        assertTrue(loaded.populationSize() == run.populationSize(), "population restored");
        assertTrue(loaded.bestEver() != null, "champion restored");

        assertTrue(store.saveChampion(run), "champion written");
        Path championFile = store.championFile("Store Test", Goal.RUN);
        assertTrue(Files.isRegularFile(championFile), "champion file exists");
        Map<String, Object> root = Json.obj(Json.parse(Fs.readOrNull(championFile)));
        assertTrue(root.get("genome") != null, "champion genome stored");
        assertTrue(root.get("blueprint") != null, "champion blueprint stored");
        assertTrue(Json.num(root, "fitness", -1) >= 0, "champion fitness stored");

        assertTrue(store.deleteProgress("Store Test", Goal.RUN), "progress deleted");
        assertTrue(!store.hasProgress("Store Test", Goal.RUN), "progress gone");
        assertTrue(store.loadProgress("Store Test", Presets.worm(), Goal.RUN, settings) == null,
                "missing progress returns null");
    }

    private static void championLibrary(Path tmp) throws Exception {
        Path progressDir = tmp.resolve("champ-progress-" + System.nanoTime());
        Path championsDir = tmp.resolve("champ-library-" + System.nanoTime());
        EvolutionStore store = new EvolutionStore(progressDir, championsDir);

        Blueprint worm = Presets.worm();
        Genome first = Genome.random(new int[]{6, 4, 3}, new Random(11));
        writeChampion(championsDir.resolve("alpha-run.json"), "alpha", worm, first,
                Goal.RUN, 1.5, 4, 1_000, false);
        writeProgressHistory(progressDir.resolve("alpha-run.json"), List.of(0.3, 0.6, 0.9, 1.2));
        Genome second = Genome.random(new int[]{8, 5, 2}, new Random(12));
        writeChampion(championsDir.resolve("beta-jump.json"), "beta", Presets.biped(), second,
                Goal.JUMP, 3.25, 9, 2_000, true);
        Files.writeString(championsDir.resolve("broken.json"), "{ not json");

        List<Champion> list = store.listChampions();
        assertTrue(list.size() == 2, "broken champion skipped, readable kept: " + list.size());
        assertTrue(list.get(0).name().equals("beta"), "best fitness first");
        assertTrue(Math.abs(list.get(0).fitness() - 3.25) < 1e-9, "fitness loaded");
        assertTrue(list.get(0).goal() == Goal.JUMP, "goal loaded");
        assertTrue(list.get(0).generation() == 9, "generation loaded");
        assertTrue(list.get(0).parts() == Presets.biped().parts.size(), "blueprint loaded");
        assertTrue(list.get(0).muscles() >= 1, "muscles counted");
        assertTrue(list.get(0).neurons() == 15, "neurons counted");
        assertTrue(list.get(0).historyBest().size() == 3, "history loaded");
        assertTrue(list.get(1).historyBest().size() == 4,
                "history borrowed from progress: " + list.get(1).historyBest().size());
        assertTrue(list.get(0).dateText().length() >= 10, "date formatted");
        assertTrue(store.deleteChampion(list.get(0)), "champion deleted");
        assertTrue(store.listChampions().size() == 1, "one champion left");
    }

    private static void writeChampion(Path file, String name, Blueprint blueprint, Genome genome,
                                      Goal goal, double fitness, int generation, long saved,
                                      boolean includeHistory) throws Exception {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", EvolutionStore.CHAMPION_FORMAT);
        root.put("key", name);
        root.put("name", name);
        root.put("goal", goal.id());
        root.put("fitness", fitness);
        root.put("generation", generation);
        root.put("saved", saved);
        root.put("parts", blueprint.parts.size());
        root.put("muscles", Trial.muscleCount(blueprint));
        root.put("duration", 10);
        root.put("blueprint", blueprint.toMap());
        root.put("genome", genome.toMap());
        if (includeHistory) {
            root.put("historyBest", List.of(0.5, 1.0, fitness));
            root.put("historyAverage", List.of(0.2, 0.6, fitness * 0.7));
        }
        Files.writeString(file, Json.writeCompact(root));
    }

    private static void writeProgressHistory(Path file, List<Double> best) throws Exception {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("historyBest", new ArrayList<>(best));
        root.put("historyAverage", new ArrayList<>(best));
        Files.writeString(file, Json.writeCompact(root));
    }

    private static Path locateRoot() {
        try {
            Path location = Paths.get(SelfTest.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                    .toAbsolutePath();
            Path dir = Files.isDirectory(location) ? location : location.getParent();
            for (Path p = dir; p != null; p = p.getParent()) {
                Path n = p.getFileName();
                if (n != null && n.toString().equals("Repositories")) {
                    return p;
                }
            }
        } catch (Exception ignored) {
        }
        return Paths.get("").toAbsolutePath();
    }
}
