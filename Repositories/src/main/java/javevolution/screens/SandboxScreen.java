package javevolution.screens;

import javevolution.app.App;
import javevolution.app.WidgetScreen;
import javevolution.physics.Aabb;
import javevolution.physics.Body;
import javevolution.physics.Circle;
import javevolution.physics.DistanceJoint;
import javevolution.physics.Joint;
import javevolution.physics.Manifold;
import javevolution.physics.Muscle;
import javevolution.physics.Polygon;
import javevolution.physics.RevoluteJoint;
import javevolution.physics.Shape;
import javevolution.physics.Vec2;
import javevolution.physics.World;
import javevolution.ui.Backdrop;
import javevolution.ui.Btn;
import javevolution.ui.IconBtn;
import javevolution.ui.Icons;
import javevolution.ui.Lang;
import javevolution.ui.PaintUtil;
import javevolution.ui.Theme;
import javevolution.ui.Widget;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.Locale;
import java.util.Random;
import java.util.function.BooleanSupplier;

/** Live physics playground: rigid bodies, contacts, joints and a powered muscle. */
public final class SandboxScreen extends WidgetScreen {
    private record Rect(double x, double y, double w, double h) {
        double right() {
            return x + w;
        }

        double bottom() {
            return y + h;
        }

        double cx() {
            return x + w / 2.0;
        }

        double cy() {
            return y + h / 2.0;
        }

        boolean contains(double px, double py) {
            return px >= x && px <= x + w && py >= y && py <= y + h;
        }
    }

    /** Small on/off pill used for the overlay toggles. */
    private static final class Chip extends Widget {
        private final String key;
        private final BooleanSupplier state;
        private final Runnable toggle;

        Chip(String key, BooleanSupplier state, Runnable toggle) {
            this.key = key;
            this.state = state;
            this.toggle = toggle;
        }

        Chip place(double x, double y, double w, double h) {
            setBounds(x, y, w, h);
            return this;
        }

        @Override
        public void onClick() {
            if (enabled) {
                toggle.run();
            }
        }

        @Override
        public void paint(Graphics2D g) {
            boolean on = state.getAsBoolean();
            double r = h / 2.0;
            PaintUtil.fillRound(g, x, y, w, h, r,
                    on ? Theme.alpha(Theme.accent(), 0.15 + 0.05 * hoverT)
                            : Theme.alpha(Theme.SURFACE_LO, 0.78 + 0.12 * hoverT));
            PaintUtil.strokeRound(g, x, y, w, h, r,
                    on ? Theme.alpha(Theme.accent(), 0.45) : Theme.LINE, 1);

            double cy = y + h / 2.0;
            double dot = Theme.s(7);
            double dx = x + Theme.s(14);
            if (on) {
                g.setColor(Theme.accent());
                g.fill(new Ellipse2D.Double(dx - dot / 2, cy - dot / 2, dot, dot));
            } else {
                g.setColor(Theme.alpha(Theme.TEXT_FAINT, 0.85));
                g.setStroke(new BasicStroke(Theme.sf(1)));
                g.draw(new Ellipse2D.Double(dx - dot / 2, cy - dot / 2, dot, dot));
            }
            Font font = Theme.uiMedium(10.5f);
            PaintUtil.text(g, Lang.t(key), dx + Theme.s(10), cy + Theme.s(3.6), font,
                    on ? Theme.TEXT : Theme.TEXT_DIM);
        }
    }

    private final Backdrop backdrop = new Backdrop();
    private final Random rng = new Random(20261125L);

    private World world;
    private Muscle muscle;
    private Rect view;
    private Rect stats;
    private int pad;

    private double camX;
    private double camY = 2.3;
    private double zoom = 1;
    private boolean paused;
    private boolean stepPending;
    private boolean contactsOn;
    private boolean jointsOn = true;
    private boolean aabbsOn;
    private double fps;
    private boolean dragging;
    private double dragX;
    private double dragY;

    public SandboxScreen(App app) {
        super(app);
        buildWorld();
    }

    @Override
    public String titleKey() {
        return "screen.sandbox";
    }

    @Override
    public void update(double dt) {
        backdrop.update(dt);
        if (dt > 0) {
            double instant = 1.0 / dt;
            fps = fps <= 0 ? instant : fps + (instant - fps) * 0.06;
        }
        if (world != null) {
            if (muscle != null) {
                muscle.setActivation(0.5 - 0.5 * Math.cos(world.time() * 1.7));
            }
            if (paused) {
                if (stepPending) {
                    world.step(world.fixedTimestep);
                    stepPending = false;
                }
            } else {
                world.advance(dt);
            }
        }
        super.update(dt);
    }

    // ------------------------------------------------------------------ scene

    private void buildWorld() {
        world = new World();
        world.gravity = new Vec2(0, -9.81);
        world.velocityIterations = 10;
        world.positionIterations = 4;

        Body ground = world.addStaticBox(18, 0.6, 0, -0.3, 0);
        ground.tag = "ground";
        ground.friction = 0.85;

        Body wall = world.addStaticBox(0.5, 6.0, -7.0, 3.0, 0);
        wall.tag = "wall";
        wall.friction = 0.6;

        Body platform = world.addStaticBox(1.6, 0.5, 5.9, 0.25, 0);
        platform.tag = "ground";
        platform.friction = 0.75;

        // Stack of crates.
        for (int i = 0; i < 5; i++) {
            Body crate = world.addBox(0.46, 0.46, -4.8, 0.23 + i * 0.465, 0);
            crate.tag = "crate";
            crate.friction = 0.7;
            crate.restitution = 0.03;
        }

        // Three balls ready to roll.
        ball(0.27, 0.5, 4.6);
        ball(0.22, -0.35, 5.4);
        ball(0.3, 1.35, 6.1);

        // Hanging two-link arm driven by a muscle.
        Body anchor = world.addCircle(0.09, -2.6, 5.0);
        anchor.setStatic();
        anchor.tag = "anchor";
        Body upper = world.addBox(0.18, 1.1, -2.6, 4.45, 0);
        upper.tag = "link";
        upper.friction = 0.5;
        Body lower = world.addBox(0.16, 1.0, -2.6, 3.4, 0);
        lower.tag = "link";
        lower.friction = 0.5;
        world.addJoint(new RevoluteJoint(anchor, upper, new Vec2(-2.6, 5.0)));
        world.addJoint(new RevoluteJoint(upper, lower, new Vec2(-2.6, 3.9)));
        muscle = world.addJoint(new Muscle(upper, lower, new Vec2(0.10, 0.42),
                new Vec2(0.09, -0.3), 0.6, 1.85, 55));

        // Seesaw with two crates dropping on one end.
        Body fulcrum = world.addStaticBox(0.22, 1.15, 2.9, 0.575, 0);
        fulcrum.tag = "ground";
        Body plank = world.addBox(3.4, 0.16, 2.9, 1.15, 0);
        plank.tag = "plank";
        plank.friction = 0.7;
        RevoluteJoint axle = world.addJoint(new RevoluteJoint(fulcrum, plank, new Vec2(2.9, 1.15)));
        axle.enableLimit = true;
        axle.lowerAngle = -0.34;
        axle.upperAngle = 0.34;

        Body dropA = world.addBox(0.4, 0.4, 1.45, 3.6, 0.08);
        dropA.tag = "crate";
        dropA.friction = 0.6;
        Body dropB = world.addBox(0.36, 0.36, 1.78, 4.5, -0.1);
        dropB.tag = "crate";
        dropB.friction = 0.6;
    }

    private void ball(double radius, double x, double y) {
        Body body = world.addCircle(radius, x, y);
        body.tag = "ball";
        body.friction = 0.5;
        body.restitution = 0.32;
    }

    private void resetScene() {
        buildWorld();
        paused = false;
        stepPending = false;
        camX = 0;
        camY = 2.3;
        zoom = 1;
        fps = 0;
    }

    private void togglePause() {
        paused = !paused;
        if (!paused) {
            stepPending = false;
        }
    }

    private void spawnBox() {
        double size = 0.38 + rng.nextDouble() * 0.2;
        Body body = world.addBox(size, size, spawnX(), spawnY(), (rng.nextDouble() - 0.5) * 0.9);
        body.tag = "crate";
        body.friction = 0.6;
        body.restitution = 0.05;
    }

    private void spawnBall() {
        ball(0.18 + rng.nextDouble() * 0.14, spawnX(), spawnY());
    }

    private double spawnX() {
        return camX + (rng.nextDouble() - 0.5) * 2.4;
    }

    private double spawnY() {
        if (view == null) {
            return 5.0;
        }
        double top = camY + view.h() / (2.0 * pixelsPerMetre());
        return Math.max(2.2, top - 0.7);
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void onLayout(int w, int h) {
        pad = Theme.s(48);
        double top = Theme.s(104);
        view = new Rect(pad, top, Math.max(240, w - pad * 2.0), Math.max(180, h - top - pad));
        stats = new Rect(view.right() - Theme.s(16) - Theme.s(232), view.y() + Theme.s(16),
                Theme.s(232), Theme.s(178));

        IconBtn back = new IconBtn(Icons.Id.BACK, app::showMenu);
        back.place(pad, Theme.s(20), Theme.s(38));
        widgets.add(back);

        double bh = Theme.s(38);
        double gap = Theme.s(8);
        double bx = view.x() + Theme.s(16);
        double by = view.y() + Theme.s(16);

        Btn pause = new Btn(() -> Lang.t(paused ? "sandbox.play" : "sandbox.pause"),
                Btn.Style.PRIMARY, this::togglePause);
        pause.place(bx, by, Theme.s(112), bh);
        widgets.add(pause);
        bx += Theme.s(112) + gap;

        Btn step = new Btn("sandbox.step", Btn.Style.SECONDARY, () -> {
            paused = true;
            stepPending = true;
        });
        step.place(bx, by, Theme.s(78), bh);
        widgets.add(step);
        bx += Theme.s(78) + gap;

        Btn reset = new Btn("sandbox.reset", Btn.Style.SECONDARY, this::resetScene);
        reset.place(bx, by, Theme.s(92), bh);
        widgets.add(reset);
        bx += Theme.s(92) + gap;

        Btn box = new Btn("sandbox.spawnBox", Btn.Style.SECONDARY, this::spawnBox);
        box.place(bx, by, Theme.s(104), bh);
        widgets.add(box);
        bx += Theme.s(104) + gap;

        Btn ball = new Btn("sandbox.spawnBall", Btn.Style.SECONDARY, this::spawnBall);
        ball.place(bx, by, Theme.s(98), bh);
        widgets.add(ball);

        double chipH = Theme.s(30);
        double chipY = view.bottom() - Theme.s(16) - chipH;
        double cx = view.x() + Theme.s(16);
        double chipGap = Theme.s(8);

        Chip contacts = new Chip("sandbox.overlay.contacts", () -> contactsOn,
                () -> contactsOn = !contactsOn);
        contacts.place(cx, chipY, Theme.s(108), chipH);
        widgets.add(contacts);
        cx += Theme.s(108) + chipGap;

        Chip joints = new Chip("sandbox.overlay.joints", () -> jointsOn,
                () -> jointsOn = !jointsOn);
        joints.place(cx, chipY, Theme.s(98), chipH);
        widgets.add(joints);
        cx += Theme.s(98) + chipGap;

        Chip aabbs = new Chip("sandbox.overlay.aabbs", () -> aabbsOn,
                () -> aabbsOn = !aabbsOn);
        aabbs.place(cx, chipY, Theme.s(86), chipH);
        widgets.add(aabbs);
    }

    // ------------------------------------------------------------------ input

    @Override
    public void onMousePressed(double x, double y) {
        ensureLayout();
        if (view != null && view.contains(x, y) && (stats == null || !stats.contains(x, y))
                && findWidget(x, y) == null) {
            dragging = true;
            dragX = x;
            dragY = y;
            return;
        }
        super.onMousePressed(x, y);
    }

    @Override
    public void onMouseDragged(double x, double y) {
        if (!dragging) {
            super.onMouseDragged(x, y);
            return;
        }
        double ppm = pixelsPerMetre();
        camX -= (x - dragX) / ppm;
        camY += (y - dragY) / ppm;
        dragX = x;
        dragY = y;
        clampCamera();
    }

    @Override
    public void onMouseReleased(double x, double y) {
        if (dragging) {
            dragging = false;
            return;
        }
        super.onMouseReleased(x, y);
    }

    @Override
    public void onMouseWheel(double delta) {
        zoom = Math.max(0.5, Math.min(2.6, zoom * Math.exp(-delta * 0.12)));
    }

    @Override
    public void onKeyPressed(int keyCode, boolean ctrl, boolean shift) {
        switch (keyCode) {
            case java.awt.event.KeyEvent.VK_SPACE -> togglePause();
            case java.awt.event.KeyEvent.VK_R -> resetScene();
            case java.awt.event.KeyEvent.VK_1 -> spawnBox();
            case java.awt.event.KeyEvent.VK_2 -> spawnBall();
            case java.awt.event.KeyEvent.VK_C -> contactsOn = !contactsOn;
            case java.awt.event.KeyEvent.VK_J -> jointsOn = !jointsOn;
            case java.awt.event.KeyEvent.VK_B -> aabbsOn = !aabbsOn;
            default -> {
            }
        }
    }

    @Override
    public Cursor cursorAt(double x, double y) {
        if (dragging) {
            return Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR);
        }
        return super.cursorAt(x, y);
    }

    private void clampCamera() {
        camX = Math.max(-10, Math.min(10, camX));
        camY = Math.max(-2, Math.min(10, camY));
    }

    // ------------------------------------------------------------------ painting

    @Override
    protected void paintBackground(Graphics2D g, int w, int h) {
        backdrop.paint(g, w, h);
        paintHeader(g);
        if (view == null) {
            return;
        }

        double radius = Theme.s(16);
        PaintUtil.shadow(g, view.x(), view.y(), view.w(), view.h(), radius, 1.0);
        PaintUtil.fillRoundGradient(g, view.x(), view.y(), view.w(), view.h(), radius,
                Theme.alpha(Theme.BG_TOP, 0.95), Theme.alpha(Theme.BG_BOTTOM, 0.98));

        Graphics2D c = (Graphics2D) g.create();
        try {
            c.clip(PaintUtil.roundRect(view.x(), view.y(), view.w(), view.h(), radius));
            paintWorld(c);
        } finally {
            c.dispose();
        }
        PaintUtil.strokeRound(g, view.x(), view.y(), view.w(), view.h(), radius,
                Theme.alpha(Theme.TEXT, 0.08), 1);

        paintStats(g);
        paintHint(g);
    }

    private void paintHeader(Graphics2D g) {
        PaintUtil.text(g, Lang.t("screen.sandbox"), pad + Theme.s(52), Theme.s(52),
                Theme.displayBold(30), Theme.TEXT);
        PaintUtil.text(g, Lang.t("sandbox.subtitle"), pad + Theme.s(52), Theme.s(78),
                Theme.ui(12.5f), Theme.TEXT_DIM);
    }

    private double pixelsPerMetre() {
        if (view == null) {
            return 90;
        }
        double base = Math.min(view.w() / 14.0, view.h() / 7.4);
        return Math.max(8, base * zoom);
    }

    private double sx(double worldX, double ppm) {
        return view.cx() + (worldX - camX) * ppm;
    }

    private double sy(double worldY, double ppm) {
        return view.cy() - (worldY - camY) * ppm;
    }

    private void paintWorld(Graphics2D g) {
        double ppm = pixelsPerMetre();

        PaintUtil.fillRoundGradient(g, view.x(), view.y(), view.w(), view.h(), 0,
                new Color(0x101722), new Color(0x080B11));
        PaintUtil.glow(g, view.x() + view.w() * 0.5, view.y() + view.h() * 0.18,
                view.w() * 0.55, Theme.alpha(Theme.accent(), 0.035));

        paintGrid(g, ppm);

        for (Body body : world.bodies()) {
            paintBody(g, body, ppm);
        }
        if (aabbsOn) {
            paintAabbs(g, ppm);
        }
        if (contactsOn) {
            paintContacts(g, ppm);
        }
        if (jointsOn) {
            paintJoints(g, ppm);
        }
    }

    private void paintGrid(Graphics2D g, double ppm) {
        double halfW = view.w() / (2 * ppm);
        double halfH = view.h() / (2 * ppm);
        int minX = (int) Math.floor(camX - halfW) - 1;
        int maxX = (int) Math.ceil(camX + halfW) + 1;
        int minY = (int) Math.floor(camY - halfH) - 1;
        int maxY = (int) Math.ceil(camY + halfH) + 1;

        g.setStroke(new BasicStroke(1f));
        for (int i = minX; i <= maxX; i++) {
            double x = sx(i, ppm);
            if (i == 0) {
                g.setColor(Theme.alpha(Theme.accent(), 0.07));
            } else if (i % 5 == 0) {
                g.setColor(new Color(255, 255, 255, 15));
            } else {
                g.setColor(new Color(255, 255, 255, 7));
            }
            g.draw(new Line2D.Double(x, view.y(), x, view.bottom()));
        }
        for (int i = minY; i <= maxY; i++) {
            double y = sy(i, ppm);
            if (i == 0) {
                g.setColor(Theme.alpha(Theme.accent(), 0.06));
            } else if (i % 5 == 0) {
                g.setColor(new Color(255, 255, 255, 15));
            } else {
                g.setColor(new Color(255, 255, 255, 7));
            }
            g.draw(new Line2D.Double(view.x(), y, view.right(), y));
        }
    }

    private void paintBody(Graphics2D g, Body body, double ppm) {
        Shape shape = body.shape();
        boolean isStatic = body.isStatic();
        Color fill;
        Color line;
        switch (body.tag) {
            case "ground", "wall" -> {
                fill = Theme.mix(Theme.SURFACE, Theme.BG, 0.2);
                line = Theme.alpha(Theme.TEXT, 0.18);
            }
            case "anchor" -> {
                fill = Theme.accent();
                line = Theme.accentBright();
            }
            case "ball" -> {
                fill = Theme.mix(Theme.SURFACE_HI, Theme.accent(), 0.28);
                line = Theme.alpha(Theme.accent(), 0.8);
            }
            case "plank" -> {
                fill = Theme.mix(Theme.SURFACE_HI, Theme.accent(), 0.15);
                line = Theme.alpha(Theme.accent(), 0.5);
            }
            case "link" -> {
                fill = Theme.mix(Theme.SURFACE_HI, Theme.accent(), 0.10);
                line = Theme.alpha(Theme.accent(), 0.45);
            }
            default -> {
                fill = isStatic ? Theme.mix(Theme.SURFACE, Theme.BG, 0.2) : Theme.SURFACE_HI;
                line = isStatic ? Theme.alpha(Theme.TEXT, 0.18) : Theme.alpha(Theme.TEXT, 0.28);
            }
        }

        if (shape instanceof Circle circle) {
            double cx = sx(body.x(), ppm);
            double cy = sy(body.y(), ppm);
            double r = circle.radius * ppm;
            g.setColor(fill);
            g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
            g.setColor(line);
            g.setStroke(new BasicStroke(Theme.sf(1.2f)));
            g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
            if (body.isDynamic()) {
                g.setColor(Theme.alpha(Theme.TEXT, 0.25));
                g.setStroke(new BasicStroke(Theme.sf(1)));
                g.draw(new Line2D.Double(cx, cy, cx + Math.cos(body.angle()) * r * 0.65,
                        cy - Math.sin(body.angle()) * r * 0.65));
            }
        } else if (shape instanceof Polygon polygon) {
            double cos = Math.cos(body.angle());
            double sin = Math.sin(body.angle());
            Path2D path = new Path2D.Double();
            for (int i = 0; i < polygon.count(); i++) {
                double vx = polygon.vertexX(i);
                double vy = polygon.vertexY(i);
                double wx = body.x() + vx * cos - vy * sin;
                double wy = body.y() + vx * sin + vy * cos;
                double px = sx(wx, ppm);
                double py = sy(wy, ppm);
                if (i == 0) {
                    path.moveTo(px, py);
                } else {
                    path.lineTo(px, py);
                }
            }
            path.closePath();
            g.setColor(fill);
            g.fill(path);
            g.setColor(line);
            g.setStroke(new BasicStroke(Theme.sf(1.2f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(path);
        }
    }

    private void paintAabbs(Graphics2D g, double ppm) {
        Aabb box = new Aabb();
        g.setStroke(new BasicStroke(Theme.sf(1), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[]{Theme.sf(4), Theme.sf(4)}, 0f));
        for (Body body : world.bodies()) {
            body.aabb(box);
            double x = sx(box.minX, ppm);
            double y = sy(box.maxY, ppm);
            g.setColor(body.isStatic() ? Theme.alpha(Theme.TEXT, 0.10)
                    : Theme.alpha(Theme.accent(), 0.22));
            g.draw(new java.awt.geom.Rectangle2D.Double(x, y, box.width() * ppm, box.height() * ppm));
        }
    }

    private void paintContacts(Graphics2D g, double ppm) {
        for (Manifold manifold : world.contacts()) {
            for (Manifold.ContactPoint point : manifold.points) {
                double px = sx(point.x, ppm);
                double py = sy(point.y, ppm);
                double nx = manifold.normal.x;
                double ny = -manifold.normal.y;
                g.setColor(Theme.alpha(Theme.WARN, 0.6));
                g.setStroke(new BasicStroke(Theme.sf(1.2f)));
                g.draw(new Line2D.Double(px, py, px + nx * Theme.s(16), py + ny * Theme.s(16)));
                g.setColor(Theme.WARN);
                g.fill(new Ellipse2D.Double(px - Theme.s(2.6), py - Theme.s(2.6),
                        Theme.s(5.2), Theme.s(5.2)));
            }
        }
    }

    private void paintJoints(Graphics2D g, double ppm) {
        for (Joint joint : world.joints()) {
            if (!joint.enabled) {
                continue;
            }
            if (joint instanceof Muscle powered) {
                Vec2 a = powered.anchorA();
                Vec2 b = powered.anchorB();
                double ax = sx(a.x, ppm);
                double ay = sy(a.y, ppm);
                double bx = sx(b.x, ppm);
                double by = sy(b.y, ppm);
                Color color = Theme.mix(Theme.alpha(Theme.TEXT_DIM, 0.85), Theme.accent(),
                        0.35 + 0.65 * powered.activation());
                g.setColor(Theme.alpha(color, 0.35));
                g.setStroke(new BasicStroke(Theme.sf(5.5f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(ax, ay, bx, by));
                g.setColor(color);
                g.setStroke(new BasicStroke(Theme.sf(2.2f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(ax, ay, bx, by));

                double mx = (ax + bx) / 2.0;
                double my = (ay + by) / 2.0;
                g.setColor(Theme.alpha(color, 0.9));
                g.fill(new Ellipse2D.Double(mx - Theme.s(3), my - Theme.s(3),
                        Theme.s(6), Theme.s(6)));
            } else if (joint instanceof DistanceJoint bone) {
                Vec2 a = bone.anchorA();
                Vec2 b = bone.anchorB();
                g.setColor(Theme.alpha(Theme.TEXT_DIM, 0.7));
                g.setStroke(new BasicStroke(Theme.sf(1.4f)));
                g.draw(new Line2D.Double(sx(a.x, ppm), sy(a.y, ppm), sx(b.x, ppm), sy(b.y, ppm)));
                paintAnchorDot(g, sx(a.x, ppm), sy(a.y, ppm), Theme.TEXT_DIM);
                paintAnchorDot(g, sx(b.x, ppm), sy(b.y, ppm), Theme.TEXT_DIM);
            } else if (joint instanceof RevoluteJoint pin) {
                Vec2 a = pin.anchorA();
                double px = sx(a.x, ppm);
                double py = sy(a.y, ppm);
                double r = Theme.s(6);
                g.setColor(Theme.alpha(Theme.SURFACE_LO, 0.9));
                g.fill(new Ellipse2D.Double(px - r, py - r, r * 2, r * 2));
                g.setColor(Theme.alpha(Theme.accent(), 0.8));
                g.setStroke(new BasicStroke(Theme.sf(1.5f)));
                g.draw(new Ellipse2D.Double(px - r, py - r, r * 2, r * 2));
                g.fill(new Ellipse2D.Double(px - Theme.s(1.8), py - Theme.s(1.8),
                        Theme.s(3.6), Theme.s(3.6)));
            }
        }
    }

    private void paintAnchorDot(Graphics2D g, double x, double y, Color color) {
        g.setColor(Theme.alpha(color, 0.9));
        g.fill(new Ellipse2D.Double(x - Theme.s(2), y - Theme.s(2), Theme.s(4), Theme.s(4)));
    }

    private void paintStats(Graphics2D g) {
        double w = stats.w();
        double h = stats.h();
        double x = stats.x();
        double y = stats.y();
        PaintUtil.fillRound(g, x, y, w, h, Theme.s(12), Theme.alpha(Theme.SURFACE_LO, 0.88));
        PaintUtil.strokeRound(g, x, y, w, h, Theme.s(12), Theme.LINE, 1);

        Font caps = Theme.uiMedium(9f);
        PaintUtil.tracked(g, Lang.t("sandbox.sim"), x + Theme.s(14), y + Theme.s(23),
                caps, Theme.TEXT_FAINT, Theme.s(2.2));

        boolean running = !paused;
        String status = Lang.t(running ? "sandbox.running" : "sandbox.paused");
        Color statusColor = running ? Theme.accent() : Theme.WARN;
        Font statusFont = Theme.uiMedium(9.5f);
        double sw = PaintUtil.textWidth(g, status, statusFont);
        double textX = x + w - Theme.s(14) - sw;
        g.setColor(statusColor);
        g.fill(new Ellipse2D.Double(textX - Theme.s(10), y + Theme.s(16.5), Theme.s(5), Theme.s(5)));
        PaintUtil.text(g, status, textX, y + Theme.s(23), statusFont, statusColor);

        String hash = Long.toHexString(world.hash()).toUpperCase(Locale.ROOT);
        String[][] rows = {
                {Lang.t("sandbox.row.time"), String.format(Locale.ROOT, "%.2f s", world.time())},
                {Lang.t("sandbox.row.bodies"), Integer.toString(world.bodies().size())},
                {Lang.t("sandbox.row.contacts"), Integer.toString(world.contacts().size())},
                {Lang.t("sandbox.row.joints"), Integer.toString(world.joints().size())},
                {Lang.t("sandbox.row.steps"), Long.toString(world.stepCount())},
                {Lang.t("sandbox.row.fps"), Integer.toString((int) Math.round(fps))},
                {Lang.t("sandbox.row.hash"), hash.substring(Math.max(0, hash.length() - 8))},
        };
        Font labelFont = Theme.ui(10.5f);
        Font valueFont = Theme.mono(10.5f);
        double rowY = y + Theme.s(48);
        double step = Theme.s(18.2);
        for (String[] row : rows) {
            PaintUtil.text(g, row[0], x + Theme.s(14), rowY, labelFont, Theme.TEXT_FAINT);
            PaintUtil.textRight(g, row[1], x + w - Theme.s(14), rowY, valueFont, Theme.TEXT);
            rowY += step;
        }
    }

    private void paintHint(Graphics2D g) {
        PaintUtil.textRight(g, Lang.t("sandbox.hint"), view.right() - Theme.s(16),
                view.bottom() - Theme.s(27), Theme.ui(10.5f),
                Theme.alpha(Theme.TEXT_FAINT, 0.85));
    }
}
