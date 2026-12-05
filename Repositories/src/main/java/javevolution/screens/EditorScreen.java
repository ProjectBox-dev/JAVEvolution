package javevolution.screens;

import javevolution.app.App;
import javevolution.app.WidgetScreen;
import javevolution.creature.Blueprint;
import javevolution.creature.BlueprintGeometry;
import javevolution.creature.BlueprintStore;
import javevolution.creature.Connector;
import javevolution.creature.Creature;
import javevolution.creature.Part;
import javevolution.creature.Presets;
import javevolution.physics.Aabb;
import javevolution.physics.Body;
import javevolution.physics.Circle;
import javevolution.physics.DistanceJoint;
import javevolution.physics.Joint;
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
import javevolution.ui.Segmented;
import javevolution.ui.Slider;
import javevolution.ui.Theme;
import javevolution.ui.Widget;
import javevolution.util.Ease;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;

/** Visual creature builder: parts, bones, hinges and muscles with a physics test. */
public final class EditorScreen extends WidgetScreen {
    private static final double SNAP_STEP = 0.25;
    private static final int DRAG_NONE = 0;
    private static final int DRAG_PAN = 1;
    private static final int DRAG_MOVE = 2;
    private static final int DRAG_CREATE = 3;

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

    private enum Tool {
        SELECT, BOX, CIRCLE, TRIANGLE, BONE, MUSCLE, HINGE, ERASE;

        String key() {
            return "editor.tool." + name().toLowerCase(Locale.ROOT);
        }
    }

    // ------------------------------------------------------------------ widgets

    private final class ToolButton extends Widget {
        private final Tool target;

        ToolButton(Tool target) {
            this.target = target;
        }

        ToolButton place(double x, double y, double w, double h) {
            setBounds(x, y, w, h);
            return this;
        }

        @Override
        public void onClick() {
            selectTool(target);
        }

        @Override
        public void paint(Graphics2D g) {
            boolean active = tool == target;
            double r = Theme.s(9);
            if (active) {
                PaintUtil.fillRound(g, x, y, w, h, r, Theme.alpha(Theme.accent(), 0.18));
                PaintUtil.strokeRound(g, x, y, w, h, r, Theme.alpha(Theme.accent(), 0.55), 1);
            } else if (hoverT > 0.01) {
                PaintUtil.fillRound(g, x, y, w, h, r, Theme.alpha(Theme.SURFACE_HI, 0.9 * hoverT));
            }
            Color color = active ? Theme.accent() : Theme.TEXT_DIM;
            Icons.drawCentered(g, toolIcon(target), x + w / 2.0, y + h / 2.0 - Theme.s(1),
                    Math.min(w, h) * 0.52, color, 1.9);
            PaintUtil.text(g, Integer.toString(target.ordinal() + 1), x + Theme.s(4),
                    y + h - Theme.s(3), Theme.mono(7f),
                    Theme.alpha(active ? Theme.accent() : Theme.TEXT_FAINT, 0.75));
        }
    }

    /** Small on/off pill used for grid, snapping and symmetry. */
    private static final class Chip extends Widget {
        private final String key;
        private final java.util.function.BooleanSupplier state;
        private final Runnable toggle;

        Chip(String key, java.util.function.BooleanSupplier state, Runnable toggle) {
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
                            : Theme.alpha(Theme.SURFACE_LO, 0.80 + 0.12 * hoverT));
            PaintUtil.strokeRound(g, x, y, w, h, r,
                    on ? Theme.alpha(Theme.accent(), 0.45) : Theme.LINE, 1);
            double cy = y + h / 2.0;
            double dot = Theme.s(6);
            double dx = x + Theme.s(12);
            if (on) {
                g.setColor(Theme.accent());
                g.fill(new Ellipse2D.Double(dx - dot / 2, cy - dot / 2, dot, dot));
            } else {
                g.setColor(Theme.alpha(Theme.TEXT_FAINT, 0.85));
                g.setStroke(new BasicStroke(Theme.sf(1)));
                g.draw(new Ellipse2D.Double(dx - dot / 2, cy - dot / 2, dot, dot));
            }
            PaintUtil.text(g, Lang.t(key), dx + Theme.s(8), cy + Theme.s(3.4),
                    Theme.uiMedium(10f), on ? Theme.TEXT : Theme.TEXT_DIM);
        }
    }

    private final class NameField extends Widget {
        NameField place(double x, double y, double w, double h) {
            setBounds(x, y, w, h);
            return this;
        }

        @Override
        public void onPress(double px, double py) {
            nameEditing = true;
            nameSession = false;
        }

        @Override
        public void paint(Graphics2D g) {
            double r = Theme.s(9);
            PaintUtil.fillRound(g, x, y, w, h, r, Theme.SURFACE_LO);
            PaintUtil.strokeRound(g, x, y, w, h, r,
                    Theme.alpha(Theme.accent(), nameEditing ? 0.65 : 0.22), 1);
            Font font = Theme.ui(12.5f);
            String text = blueprint.name == null ? "" : blueprint.name;
            double baseline = y + h / 2.0 + Theme.s(4);
            double tx = x + Theme.s(12);
            if (text.isEmpty() && !nameEditing) {
                PaintUtil.text(g, Lang.t("editor.name.placeholder"), tx, baseline, font, Theme.TEXT_FAINT);
                return;
            }
            String shown = PaintUtil.ellipsize(g, text, font, w - Theme.s(24));
            PaintUtil.text(g, shown, tx, baseline, font, Theme.TEXT);
            if (nameEditing && ((int) (clock * 2.2)) % 2 == 0) {
                double cx = tx + PaintUtil.textWidth(g, shown, font) + Theme.s(2);
                g.setColor(Theme.accent());
                g.setStroke(new BasicStroke(Theme.sf(1.4f)));
                g.draw(new Line2D.Double(cx, y + h / 2.0 - Theme.s(8), cx, y + h / 2.0 + Theme.s(8)));
            }
        }
    }

    /** Slider with a caption row above the track. */
    private static final class FieldSlider extends Slider {
        private final String key;
        private final Supplier<String> valueText;

        FieldSlider(String key, double value, DoubleConsumer onChange, Supplier<String> valueText) {
            super(value, onChange);
            this.key = key;
            this.valueText = valueText;
        }

        @Override
        public void onPress(double px, double py) {
            if (py < y + Theme.s(16)) {
                return;
            }
            super.onPress(px, py);
        }

        @Override
        public void paint(Graphics2D g) {
            PaintUtil.text(g, Lang.t(key), x, y + Theme.s(11), Theme.ui(10.5f), Theme.TEXT_DIM);
            PaintUtil.textRight(g, valueText.get(), x + w, y + Theme.s(11),
                    Theme.mono(10.5f), Theme.TEXT);

            double cy = y + h - Theme.s(10);
            double trackH = Theme.s(5);
            PaintUtil.fillRound(g, x, cy - trackH / 2, w, trackH, trackH / 2, Theme.SURFACE_HI);
            double fillW = Math.max(trackH, w * value());
            PaintUtil.fillRoundGradient(g, x, cy - trackH / 2, fillW, trackH, trackH / 2,
                    Theme.accentBright(), Theme.accent());
            double knobR = Theme.s(7) + hoverT * Theme.s(1.4);
            g.setColor(Theme.alpha(Theme.accent(), 0.16 + 0.20 * hoverT));
            g.fill(new Ellipse2D.Double(x + w * value() - knobR - 3, cy - knobR - 3,
                    (knobR + 3) * 2, (knobR + 3) * 2));
            double kx = x + w * value();
            g.setColor(Theme.TEXT);
            g.fill(new Ellipse2D.Double(kx - knobR, cy - knobR, knobR * 2, knobR * 2));
            g.setColor(Theme.accent());
            g.setStroke(new BasicStroke(Theme.sf(1.8f)));
            g.draw(new Ellipse2D.Double(kx - knobR + 1, cy - knobR + 1,
                    (knobR - 1) * 2, (knobR - 1) * 2));
        }
    }

    // ------------------------------------------------------------------ state

    private final Backdrop backdrop = new Backdrop();
    private final BlueprintStore store;
    private Blueprint blueprint;
    private List<BlueprintStore.Entry> library = List.of();
    private Path currentFile;

    private final List<String> undo = new ArrayList<>();
    private final List<String> redo = new ArrayList<>();

    private Tool tool = Tool.SELECT;
    private String inspectorTab = "props";

    private Rect canvas;
    private Rect inspector;
    private Rect palette;
    private int pad;
    private double basePpm = 60;

    private double camX;
    private double camY = 1.05;
    private double zoom = 1.15;
    private boolean gridOn = true;
    private boolean snapOn = true;
    private boolean symmetryOn;
    private double clock;

    private int selectedPartId = -1;
    private int selectedConnectorId = -1;
    private int hoverPartId = -1;
    private int hoverConnectorId = -1;
    private int pendingPartId = -1;

    private boolean nameEditing;
    private boolean nameSession;
    private NameField nameField;

    private boolean drafting;
    private double draftX0;
    private double draftY0;
    private double draftX1;
    private double draftY1;

    private boolean canvasPressed;
    private int dragMode = DRAG_NONE;
    private double dragStartX;
    private double dragStartY;
    private double lastX;
    private double lastY;
    private double mouseX;
    private double mouseY;
    private Part dragPart;
    private double dragOriginX;
    private double dragOriginY;
    private int dragMirrorId = -1;
    private boolean dragUndo;

    private boolean testing;
    private World world;
    private Creature creature;
    private double editCamX;
    private double editCamY;
    private double editZoom;
    private double fps;
    private boolean cameraInitialized;

    public EditorScreen(App app) {
        this(app, null);
    }

    /** Opens the editor with an already prepared blueprint (for example an exported champion). */
    public EditorScreen(App app, Blueprint initial) {
        super(app);
        store = new BlueprintStore();
        blueprint = initial == null ? Presets.biped() : initial.copy();
        if (initial == null) {
            blueprint.id = "";
        }
        library = store.list();
    }

    @Override
    public String titleKey() {
        return "screen.editor";
    }

    @Override
    public void onShow() {
        library = store.list();
        invalidateLayout();
    }

    @Override
    public void onHide() {
        if (testing) {
            stopTest();
        }
    }

    // ------------------------------------------------------------------ update

    @Override
    public void update(double dt) {
        backdrop.update(dt);
        clock += dt;
        if (dt > 0) {
            double instant = 1.0 / dt;
            fps = fps <= 0 ? instant : fps + (instant - fps) * 0.06;
        }
        if (testing && world != null) {
            if (creature != null) {
                for (int i = 0; i < creature.muscles().size(); i++) {
                    creature.muscles().get(i).setActivation(
                            0.5 - 0.5 * Math.cos(world.time() * 2.1 + i * 0.85));
                }
            }
            world.advance(dt);
        }
        super.update(dt);
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void onLayout(int w, int h) {
        pad = Theme.s(32);
        int top = Theme.s(104);
        int bottom = h - Theme.s(32);
        int rightW = Math.min(Theme.s(316), Math.round(w * 0.30f));
        double gap = Theme.s(16);
        int contentH = Math.max(260, bottom - top);
        inspector = new Rect(w - pad - rightW, top, rightW, contentH);
        canvas = new Rect(pad, top, Math.max(300, w - pad * 2 - rightW - gap), contentH);
        basePpm = Math.max(24, Math.min(canvas.w() / 15.0, canvas.h() / 9.2));
        if (!cameraInitialized) {
            resetCamera();
            cameraInitialized = true;
        }

        IconBtn back = new IconBtn(Icons.Id.BACK, app::showMenu);
        back.place(pad, Theme.s(20), Theme.s(38));
        widgets.add(back);

        // Tool palette.
        double toolSize = Theme.s(40);
        double toolGap = Theme.s(6);
        double px = canvas.x() + Theme.s(10);
        double py = canvas.y() + Theme.s(10);
        palette = new Rect(canvas.x() + Theme.s(4), canvas.y() + Theme.s(4),
                toolSize + Theme.s(12), toolSize * 8 + toolGap * 7 + Theme.s(12));
        for (Tool t : Tool.values()) {
            ToolButton button = new ToolButton(t);
            button.place(px, py, toolSize, toolSize);
            button.visible = !testing;
            widgets.add(button);
            py += toolSize + toolGap;
        }

        // Canvas controls, top right.
        double controlSize = Theme.s(36);
        double controlGap = Theme.s(6);
        double ctrlY = canvas.y() + Theme.s(12);
        double ctrlX = canvas.right() - Theme.s(12) - controlSize;
        IconBtn redoBtn = new IconBtn(Icons.Id.REDO, this::redo);
        redoBtn.place(ctrlX, ctrlY, controlSize);
        widgets.add(redoBtn);
        ctrlX -= controlSize + controlGap;
        IconBtn undoBtn = new IconBtn(Icons.Id.UNDO, this::undo);
        undoBtn.place(ctrlX, ctrlY, controlSize);
        widgets.add(undoBtn);
        ctrlX -= controlSize + controlGap;
        IconBtn resetBtn = new IconBtn(Icons.Id.RESET, this::resetCamera);
        resetBtn.place(ctrlX, ctrlY, controlSize);
        widgets.add(resetBtn);

        // Canvas chips.
        double chipH = Theme.s(28);
        double chipY = canvas.bottom() - Theme.s(12) - chipH;
        double chipX = canvas.x() + Theme.s(12);

        Chip gridChip = new Chip("editor.chip.grid", () -> gridOn, () -> gridOn = !gridOn);
        gridChip.place(chipX, chipY, Theme.s(80), chipH);
        gridChip.visible = !testing;
        widgets.add(gridChip);
        chipX += Theme.s(88);

        Chip snapChip = new Chip("editor.chip.snap", () -> snapOn, () -> snapOn = !snapOn);
        snapChip.place(chipX, chipY, Theme.s(94), chipH);
        snapChip.visible = !testing;
        widgets.add(snapChip);
        chipX += Theme.s(102);

        Chip symChip = new Chip("editor.chip.symmetry", () -> symmetryOn, () -> symmetryOn = !symmetryOn);
        symChip.place(chipX, chipY, Theme.s(112), chipH);
        symChip.visible = !testing;
        widgets.add(symChip);

        buildInspector();
    }

    private void buildInspector() {
        double ix = insX();
        double iw = insW();
        double iy = insY();

        nameField = new NameField();
        nameField.place(ix, iy + Theme.s(20), iw - Theme.s(42), Theme.s(34));
        widgets.add(nameField);

        IconBtn save = new IconBtn(Icons.Id.SAVE, this::saveBlueprint);
        save.place(ix + iw - Theme.s(34), iy + Theme.s(20), Theme.s(34));
        save.tooltip = Lang.t("editor.save");
        widgets.add(save);

        double half = (iw - Theme.s(8)) / 2;
        Btn fresh = new Btn("editor.new", Btn.Style.SECONDARY, this::newBlueprint).icon(Icons.Id.PLUS);
        fresh.place(ix, iy + Theme.s(62), half, Theme.s(32));
        widgets.add(fresh);

        Btn test = new Btn(() -> Lang.t(testing ? "editor.stop" : "editor.test"),
                Btn.Style.PRIMARY, this::toggleTest).icon(testing ? Icons.Id.STOP : Icons.Id.PLAY);
        test.place(ix + half + Theme.s(8), iy + Theme.s(62), half, Theme.s(32));
        widgets.add(test);

        Segmented tabs = new Segmented(List.of(
                new Segmented.Option("props", "editor.tab.props"),
                new Segmented.Option("library", "editor.tab.library")),
                inspectorTab, value -> {
            inspectorTab = value;
            invalidateLayout();
        });
        tabs.place(ix, iy + Theme.s(104), iw, Theme.s(30));
        widgets.add(tabs);

        if ("library".equals(inspectorTab)) {
            buildLibrary(ix, iw);
        } else {
            buildProperties(ix, iw);
        }
    }

    private void buildLibrary(double ix, double iw) {
        double half = (iw - Theme.s(8)) / 2;
        List<Presets.Preset> presets = Presets.all();
        for (int i = 0; i < presets.size(); i++) {
            Presets.Preset preset = presets.get(i);
            Btn button = new Btn(preset.nameKey(), Btn.Style.SECONDARY, () -> loadPreset(preset));
            button.place(ix + (i % 2) * (half + Theme.s(8)),
                    contentTop() + Theme.s(20) + (i / 2) * Theme.s(36), half, Theme.s(30));
            widgets.add(button);
        }

        int shown = Math.min(4, library.size());
        for (int i = 0; i < shown; i++) {
            BlueprintStore.Entry entry = library.get(i);
            String label = entry.name() == null || entry.name().isBlank() ? entry.slug() : entry.name();
            if (label.length() > 18) {
                label = label.substring(0, 17) + "…";
            }
            String text = label;
            Btn open = new Btn(() -> text, Btn.Style.GHOST, () -> loadEntry(entry));
            open.place(ix, contentTop() + Theme.s(120) + i * Theme.s(36),
                    iw - Theme.s(34), Theme.s(30));
            widgets.add(open);

            IconBtn remove = new IconBtn(Icons.Id.ERASE, () -> deleteEntry(entry)).danger();
            remove.place(ix + iw - Theme.s(28), contentTop() + Theme.s(120) + i * Theme.s(36) + 1,
                    Theme.s(28));
            widgets.add(remove);
        }
    }

    private void buildProperties(double ix, double iw) {
        double actionY = inspector.bottom() - Theme.s(16) - Theme.s(32);
        Part part = selectedPart();
        Connector connector = selectedConnector();

        if (part != null) {
            double y = contentTop() + Theme.s(26);
            double step = Theme.s(46);
            final Part p = part;
            addSlider("editor.prop.width", (p.w - 0.1) / 1.9,
                    t -> p.w = 0.1 + t * 1.9,
                    () -> fmt(p.w, 2) + " m", ix, y, iw);
            y += step;
            addSlider("editor.prop.height", (p.h - 0.1) / 1.9,
                    t -> p.h = 0.1 + t * 1.9,
                    () -> fmt(p.h, 2) + " m", ix, y, iw);
            y += step;
            addSlider("editor.prop.angle", (p.angle + Math.PI) / (Math.PI * 2),
                    t -> p.angle = -Math.PI + t * Math.PI * 2,
                    () -> Math.round(Math.toDegrees(p.angle)) + "°", ix, y, iw);
            y += step;
            addSlider("editor.prop.density", (p.density - 0.2) / 7.8,
                    t -> p.density = 0.2 + t * 7.8,
                    () -> fmt(p.density, 1), ix, y, iw);

            double bw = (iw - Theme.s(12)) / 3;
            Btn duplicate = new Btn("editor.action.duplicate", Btn.Style.SECONDARY, this::duplicateSelection);
            duplicate.place(ix, actionY, bw, Theme.s(32));
            widgets.add(duplicate);
            Btn mirror = new Btn("editor.action.mirror", Btn.Style.SECONDARY, this::mirrorSelection);
            mirror.place(ix + bw + Theme.s(6), actionY, bw, Theme.s(32));
            widgets.add(mirror);
            Btn delete = new Btn("editor.action.delete", Btn.Style.DANGER, this::deleteSelection);
            delete.place(ix + (bw + Theme.s(6)) * 2, actionY, bw, Theme.s(32));
            widgets.add(delete);
        } else if (connector != null) {
            if (connector.kind == Connector.Kind.MUSCLE) {
                double y = contentTop() + Theme.s(96);
                double step = Theme.s(46);
                final Connector c = connector;
                addSlider("editor.prop.min", (c.minRatio - 0.25) / 0.70,
                        t -> c.minRatio = 0.25 + t * 0.70,
                        () -> Math.round(c.minRatio * 100) + "%", ix, y, iw);
                y += step;
                addSlider("editor.prop.max", (c.maxRatio - 0.30) / 1.30,
                        t -> c.maxRatio = 0.30 + t * 1.30,
                        () -> Math.round(c.maxRatio * 100) + "%", ix, y, iw);
                y += step;
                addSlider("editor.prop.strength", (c.strength - 4) / 156,
                        t -> c.strength = 4 + t * 156,
                        () -> Math.round(c.strength) + " N", ix, y, iw);
            } else if (connector.kind == Connector.Kind.HINGE) {
                final Connector c = connector;
                Chip limit = new Chip("editor.prop.limit", () -> c.limit, () -> {
                    pushUndo();
                    c.limit = !c.limit;
                });
                limit.place(ix, contentTop() + Theme.s(96), iw, Theme.s(28));
                widgets.add(limit);
                addSlider("editor.prop.range", (c.limitRange - 0.05) / 2.95,
                        t -> c.limitRange = 0.05 + t * 2.95,
                        () -> Math.round(Math.toDegrees(c.limitRange)) + "°",
                        ix, contentTop() + Theme.s(132), iw);
            }

            Btn delete = new Btn("editor.action.delete", Btn.Style.DANGER, this::deleteSelection);
            delete.place(ix, actionY, iw, Theme.s(32));
            widgets.add(delete);
        }
    }

    private void addSlider(String key, double normalized, DoubleConsumer onChange,
                           Supplier<String> text, double x, double y, double w) {
        FieldSlider slider = new FieldSlider(key, Ease.clamp(normalized, 0, 1), onChange, text);
        slider.place(x, y, w, Theme.s(44));
        slider.begin(this::pushUndo);
        slider.commit(this::invalidateLayout);
        widgets.add(slider);
    }

    private double insX() {
        return inspector.x() + Theme.s(16);
    }

    private double insW() {
        return inspector.w() - Theme.s(32);
    }

    private double insY() {
        return inspector.y() + Theme.s(16);
    }

    private double contentTop() {
        return insY() + Theme.s(146);
    }

    // ------------------------------------------------------------------ history

    private void pushUndo() {
        undo.add(blueprint.toJson());
        if (undo.size() > 80) {
            undo.remove(0);
        }
        redo.clear();
    }

    private void undo() {
        if (undo.isEmpty()) {
            return;
        }
        redo.add(blueprint.toJson());
        blueprint = Blueprint.fromJson(undo.remove(undo.size() - 1));
        afterHistory();
    }

    private void redo() {
        if (redo.isEmpty()) {
            return;
        }
        undo.add(blueprint.toJson());
        blueprint = Blueprint.fromJson(redo.remove(redo.size() - 1));
        afterHistory();
    }

    private void afterHistory() {
        if (blueprint.part(selectedPartId) == null) {
            selectedPartId = -1;
        }
        if (blueprint.connector(selectedConnectorId) == null) {
            selectedConnectorId = -1;
        }
        pendingPartId = -1;
        invalidateLayout();
    }

    // ------------------------------------------------------------------ selection

    private Part selectedPart() {
        return selectedPartId > 0 ? blueprint.part(selectedPartId) : null;
    }

    private Connector selectedConnector() {
        return selectedConnectorId > 0 ? blueprint.connector(selectedConnectorId) : null;
    }

    private void selectPart(Part part) {
        selectedPartId = part == null ? -1 : part.id;
        selectedConnectorId = -1;
        if (part != null) {
            inspectorTab = "props";
        }
        invalidateLayout();
    }

    private void selectConnector(Connector connector) {
        selectedConnectorId = connector == null ? -1 : connector.id;
        selectedPartId = -1;
        if (connector != null) {
            inspectorTab = "props";
        }
        invalidateLayout();
    }

    private void clearSelection() {
        selectedPartId = -1;
        selectedConnectorId = -1;
    }

    // ------------------------------------------------------------------ actions

    private void selectTool(Tool next) {
        tool = next;
        pendingPartId = -1;
        drafting = false;
    }

    private void newBlueprint() {
        pushUndo();
        blueprint = Blueprint.blank(Lang.t("editor.untitled"));
        currentFile = null;
        clearSelection();
        inspectorTab = "props";
        resetCamera();
        invalidateLayout();
        app.toast(Lang.t("editor.toast.new"));
    }

    private void loadPreset(Presets.Preset preset) {
        pushUndo();
        blueprint = preset.factory().get();
        blueprint.id = "";
        currentFile = null;
        clearSelection();
        inspectorTab = "props";
        resetCamera();
        invalidateLayout();
        app.toast(Lang.t("editor.toast.preset", Lang.t(preset.nameKey())));
    }

    private void loadEntry(BlueprintStore.Entry entry) {
        try {
            pushUndo();
            Blueprint loaded = store.load(entry.file());
            loaded.id = entry.slug();
            blueprint = loaded;
            currentFile = entry.file();
            clearSelection();
            inspectorTab = "props";
            resetCamera();
            invalidateLayout();
            app.toast(Lang.t("editor.toast.loaded", blueprint.name));
        } catch (Exception e) {
            app.toast(Lang.t("editor.toast.loadFailed"));
        }
    }

    private void saveBlueprint() {
        try {
            nameEditing = false;
            blueprint.sanitize();
            Path file = store.save(blueprint);
            currentFile = file;
            library = store.list();
            invalidateLayout();
            app.toast(Lang.t("editor.toast.saved"));
        } catch (Exception e) {
            app.toast(Lang.t("editor.toast.saveFailed"));
        }
    }

    private void deleteEntry(BlueprintStore.Entry entry) {
        if (!store.delete(entry)) {
            return;
        }
        if (currentFile != null && currentFile.equals(entry.file())) {
            currentFile = null;
            blueprint.id = "";
        }
        library = store.list();
        invalidateLayout();
        app.toast(Lang.t("editor.toast.deleted"));
    }

    private void duplicateSelection() {
        Part part = selectedPart();
        if (part == null) {
            return;
        }
        pushUndo();
        Part copy = blueprint.duplicatePart(part.id, 0.35, 0);
        if (copy == null) {
            app.toast(Lang.t("editor.toast.limit"));
            return;
        }
        selectPart(copy);
    }

    private void mirrorSelection() {
        Part part = selectedPart();
        if (part == null) {
            return;
        }
        pushUndo();
        Part copy = blueprint.mirrorPart(part.id);
        if (copy == null) {
            app.toast(Lang.t("editor.toast.limit"));
            return;
        }
        selectPart(copy);
    }

    private void deleteSelection() {
        if (selectedPartId > 0) {
            pushUndo();
            blueprint.removePart(selectedPartId);
            clearSelection();
            invalidateLayout();
        } else if (selectedConnectorId > 0) {
            pushUndo();
            blueprint.removeConnector(selectedConnectorId);
            clearSelection();
            invalidateLayout();
        }
    }

    private void nudge(double dx, double dy) {
        Part part = selectedPart();
        if (part == null) {
            return;
        }
        pushUndo();
        part.x += dx;
        part.y += dy;
    }

    private void toggleTest() {
        if (testing) {
            stopTest();
        } else {
            startTest();
        }
        invalidateLayout();
    }

    private void startTest() {
        if (blueprint.parts.isEmpty()) {
            app.toast(Lang.t("editor.toast.noParts"));
            return;
        }
        nameEditing = false;
        editCamX = camX;
        editCamY = camY;
        editZoom = zoom;

        world = new World();
        world.gravity = new Vec2(0, -9.81);
        world.velocityIterations = 10;
        world.positionIterations = 4;
        Body ground = world.addStaticBox(40, 0.5, 0, -0.25, 0);
        ground.tag = "ground";
        ground.friction = 0.9;

        double[] bounds = blueprint.bounds();
        double ox = -(bounds[0] + bounds[2]) * 0.5;
        double oy = 0.06 - bounds[1];
        creature = Creature.spawn(world, blueprint, ox, oy, 0);

        testing = true;
        pendingPartId = -1;
        drafting = false;
        fps = 0;
        camX = 0;
        camY = Math.max(0.9, (bounds[3] - bounds[1]) * 0.5 + 0.15);
        zoom = Ease.clamp((canvas.h() * 0.68) / Math.max(1.0, (bounds[3] - bounds[1]) * basePpm),
                0.8, 2.4);
    }

    private void stopTest() {
        if (!testing) {
            return;
        }
        if (creature != null) {
            creature.destroy();
        }
        creature = null;
        world = null;
        testing = false;
        camX = editCamX;
        camY = editCamY;
        zoom = editZoom;
        invalidateLayout();
    }

    private void resetCamera() {
        if (canvas == null) {
            return;
        }
        double[] b = blueprint.bounds();
        if (blueprint.parts.isEmpty()) {
            camX = 0;
            camY = 1.0;
            zoom = 1.1;
            return;
        }
        double height = Math.max(0.6, b[3] - b[1]);
        double width = Math.max(0.6, b[2] - b[0]);
        camX = (b[0] + b[2]) * 0.5;
        camY = Math.max((b[1] + b[3]) * 0.5, 0.85);
        double fitH = (canvas.h() * 0.68) / (height * basePpm);
        double fitW = (canvas.w() * 0.86) / (width * basePpm);
        zoom = Ease.clamp(Math.min(fitH, fitW), 0.6, 3.0);
    }

    // ------------------------------------------------------------------ geometry

    private double ppm() {
        return Math.max(6, basePpm * zoom);
    }

    private double sx(double worldX) {
        return canvas.cx() + (worldX - camX) * ppm();
    }

    private double sy(double worldY) {
        return canvas.cy() - (worldY - camY) * ppm();
    }

    private double worldX(double px) {
        return camX + (px - canvas.cx()) / ppm();
    }

    private double worldY(double py) {
        return camY - (py - canvas.cy()) / ppm();
    }

    private double snap(double value) {
        return snapOn ? Math.round(value / SNAP_STEP) * SNAP_STEP : value;
    }

    private Part partAt(double wx, double wy) {
        for (int i = blueprint.parts.size() - 1; i >= 0; i--) {
            Part part = blueprint.parts.get(i);
            if (part.contains(wx, wy)) {
                return part;
            }
        }
        return null;
    }

    private int connectorIdAt(double px, double py) {
        for (int i = blueprint.connectors.size() - 1; i >= 0; i--) {
            Connector connector = blueprint.connectors.get(i);
            Part a = blueprint.part(connector.a);
            Part b = blueprint.part(connector.b);
            if (a == null || b == null) {
                continue;
            }
            double[] aw = anchor(a, connector.ax, connector.ay);
            double[] bw = anchor(b, connector.bx, connector.by);
            double ax = sx(aw[0]);
            double ay = sy(aw[1]);
            double bx = sx(bw[0]);
            double by = sy(bw[1]);
            double distance;
            if (connector.kind == Connector.Kind.HINGE) {
                distance = Math.hypot(px - (ax + bx) / 2, py - (ay + by) / 2);
                if (distance < Theme.s(11)) {
                    return connector.id;
                }
            }
            distance = distanceToSegment(px, py, ax, ay, bx, by);
            if (distance < Theme.s(7)) {
                return connector.id;
            }
        }
        return -1;
    }

    private static double distanceToSegment(double px, double py,
                                            double ax, double ay, double bx, double by) {
        double dx = bx - ax;
        double dy = by - ay;
        double lengthSq = dx * dx + dy * dy;
        if (lengthSq < 1e-9) {
            return Math.hypot(px - ax, py - ay);
        }
        double t = Ease.clamp(((px - ax) * dx + (py - ay) * dy) / lengthSq, 0, 1);
        return Math.hypot(px - (ax + dx * t), py - (ay + dy * t));
    }

    private static double[] anchor(Part part, double ax, double ay) {
        double[] local = part.anchorLocal(ax, ay);
        return new double[]{part.worldX(local[0], local[1]), part.worldY(local[0], local[1])};
    }

    private int mirroredIdOf(Part part) {
        for (Part other : blueprint.parts) {
            if (other == part || other.kind != part.kind) {
                continue;
            }
            if (Math.abs(other.x + part.x) < 0.04
                    && Math.abs(other.y - part.y) < 0.04
                    && Math.abs(other.angle + part.angle) < 0.06) {
                return other.id;
            }
        }
        return -1;
    }

    private double connectorLength(Connector connector) {
        Part a = blueprint.part(connector.a);
        Part b = blueprint.part(connector.b);
        if (a == null || b == null) {
            return 0;
        }
        double[] aw = anchor(a, connector.ax, connector.ay);
        double[] bw = anchor(b, connector.bx, connector.by);
        return Math.hypot(aw[0] - bw[0], aw[1] - bw[1]);
    }

    private static Part.Kind kindForTool(Tool tool) {
        return switch (tool) {
            case CIRCLE -> Part.Kind.CIRCLE;
            case TRIANGLE -> Part.Kind.TRIANGLE;
            default -> Part.Kind.BOX;
        };
    }

    private static Icons.Id toolIcon(Tool tool) {
        return switch (tool) {
            case SELECT -> Icons.Id.SELECT;
            case BOX -> Icons.Id.BOX;
            case CIRCLE -> Icons.Id.CIRCLE;
            case TRIANGLE -> Icons.Id.TRIANGLE;
            case BONE -> Icons.Id.BONE;
            case MUSCLE -> Icons.Id.MUSCLE;
            case HINGE -> Icons.Id.HINGE;
            case ERASE -> Icons.Id.ERASE;
        };
    }

    private static String fmt(double value, int decimals) {
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }

    // ------------------------------------------------------------------ input

    @Override
    public void onMouseMoved(double x, double y) {
        ensureLayout();
        mouseX = x;        mouseY = y;
        super.onMouseMoved(x, y);
        if (testing || canvas == null || !canvas.contains(x, y) || findWidget(x, y) != null) {
            hoverPartId = -1;
            hoverConnectorId = -1;
            return;
        }
        Part part = partAt(worldX(x), worldY(y));
        hoverPartId = part == null ? -1 : part.id;
        hoverConnectorId = part == null ? connectorIdAt(x, y) : -1;
    }

    @Override
    public void onMousePressed(double x, double y) {
        ensureLayout();
        mouseX = x;
        mouseY = y;
        if (nameEditing && (nameField == null || !nameField.hit(x, y))) {
            nameEditing = false;
        }
        if (canvas != null && canvas.contains(x, y) && findWidget(x, y) == null) {
            canvasPressed = true;
            dragStartX = x;
            dragStartY = y;
            lastX = x;
            lastY = y;
            handleCanvasPress(x, y);
            return;
        }
        super.onMousePressed(x, y);
    }

    private void handleCanvasPress(double x, double y) {
        if (testing) {
            dragMode = DRAG_PAN;
            return;
        }
        double wx = worldX(x);
        double wy = worldY(y);
        Part hit = partAt(wx, wy);

        switch (tool) {
            case SELECT -> {
                if (hit != null) {
                    selectPart(hit);
                    dragMode = DRAG_MOVE;
                    dragPart = hit;
                    dragOriginX = hit.x;
                    dragOriginY = hit.y;
                    dragMirrorId = symmetryOn ? mirroredIdOf(hit) : -1;
                    dragUndo = false;
                } else {
                    int connectorId = connectorIdAt(x, y);
                    if (connectorId > 0) {
                        selectConnector(blueprint.connector(connectorId));
                    } else {
                        clearSelection();
                        invalidateLayout();
                    }
                    dragMode = DRAG_PAN;
                }
            }
            case BOX, CIRCLE, TRIANGLE -> {
                drafting = true;
                draftX0 = wx;
                draftY0 = wy;
                draftX1 = wx;
                draftY1 = wy;
                dragMode = DRAG_CREATE;
            }
            case BONE, MUSCLE, HINGE -> connectorClick(hit);
            case ERASE -> {
                if (hit != null) {
                    pushUndo();
                    blueprint.removePart(hit.id);
                    clearSelection();
                    invalidateLayout();
                } else {
                    int connectorId = connectorIdAt(x, y);
                    if (connectorId > 0) {
                        pushUndo();
                        blueprint.removeConnector(connectorId);
                        clearSelection();
                        invalidateLayout();
                    }
                }
            }
        }
    }

    private void connectorClick(Part clicked) {
        if (clicked == null) {
            pendingPartId = -1;
            return;
        }
        if (pendingPartId < 0) {
            pendingPartId = clicked.id;
            return;
        }
        if (pendingPartId == clicked.id) {
            pendingPartId = -1;
            return;
        }
        Part first = blueprint.part(pendingPartId);
        pendingPartId = -1;
        if (first == null) {
            return;
        }
        Connector.Kind kind = switch (tool) {
            case MUSCLE -> Connector.Kind.MUSCLE;
            case HINGE -> Connector.Kind.HINGE;
            default -> Connector.Kind.BONE;
        };
        pushUndo();
        Connector connector = BlueprintGeometry.connect(blueprint, kind, first, clicked);
        if (connector == null) {
            return;
        }
        mirrorConnector(connector);
        selectConnector(connector);
    }

    private void mirrorConnector(Connector connector) {
        if (!symmetryOn) {
            return;
        }
        Part a = blueprint.part(connector.a);
        Part b = blueprint.part(connector.b);
        if (a == null || b == null) {
            return;
        }
        Part mirrorA = blueprint.part(mirroredIdOf(a));
        Part mirrorB = blueprint.part(mirroredIdOf(b));
        if (mirrorA == null || mirrorB == null || mirrorA == a || mirrorB == b) {
            return;
        }
        for (Connector existing : blueprint.connectors) {
            if (existing.kind == connector.kind
                    && ((existing.a == mirrorA.id && existing.b == mirrorB.id)
                    || (existing.a == mirrorB.id && existing.b == mirrorA.id))) {
                return;
            }
        }
        Connector copy = connector.copy();
        copy.id = 0;
        copy.a = mirrorA.id;
        copy.b = mirrorB.id;
        copy.ax = -copy.ax;
        copy.bx = -copy.bx;
        blueprint.addConnector(copy);
    }

    @Override
    public void onMouseDragged(double x, double y) {
        if (!canvasPressed) {
            super.onMouseDragged(x, y);
            return;
        }
        mouseX = x;
        mouseY = y;
        if (dragMode == DRAG_PAN) {
            double ppm = ppm();
            camX -= (x - lastX) / ppm;
            camY += (y - lastY) / ppm;
            lastX = x;
            lastY = y;
        } else if (dragMode == DRAG_MOVE && dragPart != null) {
            if (Math.abs(x - dragStartX) < 2 && Math.abs(y - dragStartY) < 2) {
                return;
            }
            if (!dragUndo) {
                pushUndo();
                dragUndo = true;
            }
            double ppm = ppm();
            double nx = dragOriginX + (x - dragStartX) / ppm;
            double ny = dragOriginY - (y - dragStartY) / ppm;
            if (snapOn) {
                nx = snap(nx);
                ny = snap(ny);
            }
            dragPart.x = nx;
            dragPart.y = ny;
            Part mirror = dragMirrorId > 0 ? blueprint.part(dragMirrorId) : null;
            if (mirror != null) {
                mirror.x = -nx;
                mirror.y = ny;
                mirror.angle = -dragPart.angle;
            }
        } else if (dragMode == DRAG_CREATE) {
            draftX1 = worldX(x);
            draftY1 = worldY(y);
        }
    }

    @Override
    public void onMouseReleased(double x, double y) {
        if (!canvasPressed) {
            super.onMouseReleased(x, y);
            return;
        }
        canvasPressed = false;
        if (dragMode == DRAG_CREATE) {
            drafting = false;
            commitDraft();
        }
        dragMode = DRAG_NONE;
        dragPart = null;
        dragMirrorId = -1;
        dragUndo = false;
    }

    @Override
    public void onMouseWheel(double delta) {
        zoom = Ease.clamp(zoom * Math.exp(-delta * 0.11), 0.35, 3.2);
    }

    @Override
    public void onKeyTyped(char ch) {
        if (nameEditing && !Character.isISOControl(ch)) {
            if (!nameSession) {
                pushUndo();
                nameSession = true;
            }
            String name = blueprint.name == null ? "" : blueprint.name;
            if (name.length() < 40) {
                blueprint.name = name + ch;
            }
        }
    }

    @Override
    public boolean onEscape() {
        if (testing) {
            stopTest();
            return true;
        }
        if (nameEditing) {
            nameEditing = false;
            blueprint.sanitize();
            return true;
        }
        if (pendingPartId > 0) {
            pendingPartId = -1;
            return true;
        }
        return false;
    }

    @Override
    public void onKeyPressed(int keyCode, boolean ctrl, boolean shift) {
        if (nameEditing) {
            if (keyCode == KeyEvent.VK_ENTER) {
                nameEditing = false;
                blueprint.sanitize();
                invalidateLayout();
            } else if (keyCode == KeyEvent.VK_BACK_SPACE) {
                String name = blueprint.name == null ? "" : blueprint.name;
                if (!name.isEmpty()) {
                    if (!nameSession) {
                        pushUndo();
                        nameSession = true;
                    }
                    blueprint.name = name.substring(0, name.offsetByCodePoints(name.length(), -1));
                }
            } else if (keyCode == KeyEvent.VK_DELETE) {
                if (!nameSession) {
                    pushUndo();
                    nameSession = true;
                }
                blueprint.name = "";
            }
            return;
        }

        if (ctrl) {
            switch (keyCode) {
                case KeyEvent.VK_Z -> {
                    if (shift) {
                        redo();
                    } else {
                        undo();
                    }
                    return;
                }
                case KeyEvent.VK_Y -> {
                    redo();
                    return;
                }
                case KeyEvent.VK_S -> {
                    saveBlueprint();
                    return;
                }
                case KeyEvent.VK_D -> {
                    duplicateSelection();
                    return;
                }
                default -> {
                }
            }
        }

        if (keyCode >= KeyEvent.VK_1 && keyCode <= KeyEvent.VK_8) {
            Tool[] tools = Tool.values();
            selectTool(tools[keyCode - KeyEvent.VK_1]);
            return;
        }
        double step = shift ? 0.05 : SNAP_STEP;
        switch (keyCode) {
            case KeyEvent.VK_SPACE, KeyEvent.VK_F -> toggleTest();
            case KeyEvent.VK_R -> {
                if (testing) {
                    stopTest();
                    startTest();
                } else {
                    resetCamera();
                }
            }
            case KeyEvent.VK_G -> gridOn = !gridOn;
            case KeyEvent.VK_M -> mirrorSelection();
            case KeyEvent.VK_DELETE, KeyEvent.VK_BACK_SPACE -> deleteSelection();
            case KeyEvent.VK_LEFT -> nudge(-step, 0);
            case KeyEvent.VK_RIGHT -> nudge(step, 0);
            case KeyEvent.VK_UP -> nudge(0, step);
            case KeyEvent.VK_DOWN -> nudge(0, -step);
            default -> {
            }
        }
    }

    @Override
    public Cursor cursorAt(double x, double y) {
        ensureLayout();
        if (testing) {
            return Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
        }        if (canvas != null && canvas.contains(x, y) && findWidget(x, y) == null) {
            if (tool == Tool.SELECT) {
                Part part = partAt(worldX(x), worldY(y));
                return Cursor.getPredefinedCursor(part != null ? Cursor.MOVE_CURSOR : Cursor.HAND_CURSOR);
            }
            return Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR);
        }
        return super.cursorAt(x, y);
    }

    // ------------------------------------------------------------------ drafting

    private Part buildDraftPart() {
        double dx = draftX1 - draftX0;
        double dy = draftY1 - draftY0;
        boolean click = Math.hypot(dx, dy) * ppm() < 6;
        if (click) {
            return new Part(kindForTool(tool), snap(draftX0), snap(draftY0), 0.5, 0.5, 0);
        }
        double cx = snap((draftX0 + draftX1) * 0.5);
        double cy = snap((draftY0 + draftY1) * 0.5);
        double w = Math.abs(dx);
        double h = Math.abs(dy);
        if (tool == Tool.CIRCLE) {
            w = h = Math.max(0.12, Math.max(w, h));
        } else {
            w = Math.max(0.12, w);
            h = Math.max(0.12, h);
        }
        return new Part(kindForTool(tool), cx, cy, w, h, 0);
    }

    private void commitDraft() {
        if (blueprint.parts.size() >= Blueprint.MAX_PARTS) {
            app.toast(Lang.t("editor.toast.limit"));
            return;
        }
        Part part = buildDraftPart();
        pushUndo();
        Part added = blueprint.addPart(part);
        if (added == null) {
            app.toast(Lang.t("editor.toast.limit"));
            return;
        }
        if (symmetryOn && Math.abs(added.x) > 0.05) {
            Part mirror = added.copy();
            mirror.id = 0;
            mirror.x = -added.x;
            mirror.angle = -added.angle;
            blueprint.addPart(mirror);
        }
        selectPart(added);
    }

    // ------------------------------------------------------------------ painting

    @Override
    protected void paintBackground(Graphics2D g, int w, int h) {
        backdrop.paint(g, w, h);
        paintHeader(g);
        if (canvas == null || inspector == null) {
            return;
        }

        double radius = Theme.s(16);
        PaintUtil.shadow(g, canvas.x(), canvas.y(), canvas.w(), canvas.h(), radius, 1.0);
        PaintUtil.fillRoundGradient(g, canvas.x(), canvas.y(), canvas.w(), canvas.h(), radius,
                Theme.alpha(Theme.BG_TOP, 0.95), Theme.alpha(Theme.BG_BOTTOM, 0.98));
        Graphics2D c = (Graphics2D) g.create();
        try {
            c.clip(PaintUtil.roundRect(canvas.x(), canvas.y(), canvas.w(), canvas.h(), radius));
            paintCanvas(c);
        } finally {
            c.dispose();
        }
        PaintUtil.strokeRound(g, canvas.x(), canvas.y(), canvas.w(), canvas.h(), radius,
                Theme.alpha(Theme.TEXT, 0.08), 1);

        paintInspector(g);
    }

    private void paintHeader(Graphics2D g) {
        PaintUtil.text(g, Lang.t("screen.editor"), pad + Theme.s(52), Theme.s(52),
                Theme.displayBold(30), Theme.TEXT);
        PaintUtil.text(g, Lang.t("editor.subtitle"), pad + Theme.s(52), Theme.s(78),
                Theme.ui(12.5f), Theme.TEXT_DIM);
    }

    private void paintCanvas(Graphics2D g) {
        double ppm = ppm();
        PaintUtil.fillRoundGradient(g, canvas.x(), canvas.y(), canvas.w(), canvas.h(), 0,
                new Color(0x101722), new Color(0x080B11));
        PaintUtil.glow(g, canvas.x() + canvas.w() * 0.5, canvas.y() + canvas.h() * 0.18,
                canvas.w() * 0.55, Theme.alpha(Theme.accent(), 0.035));

        if (gridOn) {
            paintGrid(g, ppm);
        }

        if (testing) {
            paintTest(g);
        } else {
            paintBlueprint(g);
        }

        paintPaletteCard(g);
        paintToolPill(g);
        paintHints(g);
    }

    private void paintGrid(Graphics2D g, double ppm) {
        double halfW = canvas.w() / (2 * ppm);
        double halfH = canvas.h() / (2 * ppm);
        int minX = (int) Math.floor((camX - halfW) / 0.5) - 1;
        int maxX = (int) Math.ceil((camX + halfW) / 0.5) + 1;
        int minY = (int) Math.floor((camY - halfH) / 0.5) - 1;
        int maxY = (int) Math.ceil((camY + halfH) / 0.5) + 1;

        g.setStroke(new BasicStroke(1f));
        for (int i = minX; i <= maxX; i++) {
            double x = sx(i * 0.5);
            if (i == 0) {
                g.setColor(Theme.alpha(Theme.accent(), 0.10));
            } else if (i % 2 == 0) {
                g.setColor(new Color(255, 255, 255, 13));
            } else {
                g.setColor(new Color(255, 255, 255, 6));
            }
            g.draw(new Line2D.Double(x, canvas.y(), x, canvas.bottom()));
        }
        for (int i = minY; i <= maxY; i++) {
            double y = sy(i * 0.5);
            if (i == 0) {
                g.setColor(Theme.alpha(Theme.accent(), 0.10));
            } else if (i % 2 == 0) {
                g.setColor(new Color(255, 255, 255, 13));
            } else {
                g.setColor(new Color(255, 255, 255, 6));
            }
            g.draw(new Line2D.Double(canvas.x(), y, canvas.right(), y));
        }

        g.setColor(Theme.alpha(Theme.accent(), 0.18));
        g.setStroke(new BasicStroke(Theme.sf(1), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[]{Theme.sf(5), Theme.sf(5)}, 0f));
        g.draw(new Line2D.Double(canvas.x(), sy(0), canvas.right(), sy(0)));
    }

    private void paintBlueprint(Graphics2D g) {
        for (Part part : blueprint.parts) {
            paintPart(g, part, part.id == hoverPartId);
        }
        for (Connector connector : blueprint.connectors) {
            if (connector.id != selectedConnectorId && connector.id != hoverConnectorId) {
                paintConnector(g, connector, false, false);
            }
        }
        if (selectedConnectorId > 0) {
            Connector connector = blueprint.connector(selectedConnectorId);
            if (connector != null) {
                paintConnector(g, connector, true, false);
            }
        }
        if (hoverConnectorId > 0 && hoverConnectorId != selectedConnectorId) {
            Connector connector = blueprint.connector(hoverConnectorId);
            if (connector != null) {
                paintConnector(g, connector, false, true);
            }
        }
        Part selected = selectedPart();
        if (selected != null) {
            paintSelection(g, selected);
        }
        if (pendingPartId > 0) {
            Part pending = blueprint.part(pendingPartId);
            if (pending != null) {
                double px = sx(pending.x);
                double py = sy(pending.y);
                double radius = pending.boundingRadius() * ppm() + Theme.s(7);
                g.setColor(Theme.alpha(Theme.accent(), 0.75));
                g.setStroke(new BasicStroke(Theme.sf(1.6f), BasicStroke.CAP_BUTT,
                        BasicStroke.JOIN_MITER, 10f, new float[]{Theme.sf(4), Theme.sf(4)}, 0f));
                g.draw(new Ellipse2D.Double(px - radius, py - radius, radius * 2, radius * 2));
                g.draw(new Line2D.Double(px, py, mouseX, mouseY));
            }
        }
        if (drafting) {
            paintDraft(g);
        }
    }

    private void paintDraft(Graphics2D g) {
        Part preview = buildDraftPart();
        Path2D path = shapePath(preview.createShape(), preview.x, preview.y,
                preview.angle, ppm());
        g.setColor(Theme.alpha(Theme.accent(), 0.13));
        g.fill(path);
        g.setColor(Theme.alpha(Theme.accent(), 0.85));
        g.setStroke(new BasicStroke(Theme.sf(1.6f), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[]{Theme.sf(5), Theme.sf(4)}, 0f));
        g.draw(path);

        String label = tool == Tool.CIRCLE
                ? "Ø " + fmt(preview.w, 2) + " m"
                : fmt(preview.w, 2) + " × " + fmt(preview.h, 2) + " m";
        Font font = Theme.mono(10f);
        double tw = PaintUtil.textWidth(g, label, font);
        double bw = tw + Theme.s(16);
        double bh = Theme.s(22);
        double bx = Ease.clamp(mouseX + Theme.s(14), canvas.x() + Theme.s(6),
                canvas.right() - bw - Theme.s(6));
        double by = Ease.clamp(mouseY - Theme.s(32), canvas.y() + Theme.s(6),
                canvas.bottom() - bh - Theme.s(6));
        PaintUtil.fillRound(g, bx, by, bw, bh, bh / 2, Theme.alpha(Theme.SURFACE_LO, 0.92));
        PaintUtil.strokeRound(g, bx, by, bw, bh, bh / 2, Theme.alpha(Theme.accent(), 0.35), 1);
        PaintUtil.centerText(g, label, bx + bw / 2, by + bh / 2, font, Theme.TEXT);
    }

    private void paintPart(Graphics2D g, Part part, boolean hovered) {
        double ppm = ppm();
        Shape shape = part.createShape();
        Path2D path = shapePath(shape, part.x, part.y, part.angle, ppm);

        Color fill = Theme.mix(Theme.SURFACE_HI, Theme.accent(),
                hovered ? 0.22 : part.kind == Part.Kind.CIRCLE ? 0.18 : 0.11);
        Color line = Theme.alpha(Theme.accent(), hovered ? 0.8 : 0.5);
        g.setColor(fill);
        g.fill(path);
        g.setColor(line);
        g.setStroke(new BasicStroke(Theme.sf(1.5f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(path);

        Graphics2D sheen = (Graphics2D) g.create();
        try {
            sheen.clip(path);
            double top = sy(part.y) - part.boundingRadius() * ppm;
            double bottom = sy(part.y) + part.boundingRadius() * ppm;
            sheen.setPaint(new java.awt.GradientPaint(0, (float) top, Theme.alpha(Theme.accent(), 0.16),
                    0, (float) bottom, Theme.alpha(Theme.accent(), 0)));
            sheen.fill(path);
        } finally {
            sheen.dispose();
        }

        double cx = sx(part.x);
        double cy = sy(part.y);
        g.setColor(Theme.alpha(Theme.TEXT, 0.30));
        g.fill(new Ellipse2D.Double(cx - Theme.s(1.6), cy - Theme.s(1.6),
                Theme.s(3.2), Theme.s(3.2)));
    }

    private void paintSelection(Graphics2D g, Part part) {
        double ppm = ppm();
        double cx = sx(part.x);
        double cy = sy(part.y);
        double len = Math.min(Theme.s(26), part.boundingRadius() * ppm * 0.8);
        g.setColor(Theme.alpha(Theme.accent(), 0.8));
        g.setStroke(new BasicStroke(Theme.sf(1.4f)));
        g.draw(new Line2D.Double(cx, cy,
                cx + Math.cos(part.angle) * len, cy - Math.sin(part.angle) * len));

        Aabb box = new Aabb();
        part.createShape().computeAabb(box, part.x, part.y, part.angle);
        double rx = sx(box.minX);
        double ry = sy(box.maxY);
        double rw = (box.maxX - box.minX) * ppm;
        double rh = (box.maxY - box.minY) * ppm;
        g.setColor(Theme.alpha(Theme.accent(), 0.38));
        g.setStroke(new BasicStroke(Theme.sf(1f), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[]{Theme.sf(4), Theme.sf(4)}, 0f));
        g.draw(new Rectangle2D.Double(rx, ry, rw, rh));
        double handle = Theme.s(5);
        g.setColor(Theme.accent());
        for (double hx : new double[]{rx, rx + rw}) {
            for (double hy : new double[]{ry, ry + rh}) {
                g.fill(new Rectangle2D.Double(hx - handle / 2, hy - handle / 2, handle, handle));
            }
        }
    }

    private void paintConnector(Graphics2D g, Connector connector, boolean selected, boolean hovered) {
        Part a = blueprint.part(connector.a);
        Part b = blueprint.part(connector.b);
        if (a == null || b == null) {
            return;
        }
        double[] aw = anchor(a, connector.ax, connector.ay);
        double[] bw = anchor(b, connector.bx, connector.by);
        double ax = sx(aw[0]);
        double ay = sy(aw[1]);
        double bx = sx(bw[0]);
        double by = sy(bw[1]);
        double emphasis = selected ? 1.0 : hovered ? 0.7 : 0.0;

        if (connector.kind == Connector.Kind.MUSCLE) {
            Color base = selected ? Theme.accentBright() : Theme.mix(Theme.WARN, Theme.accent(), 0.2);
            Color color = Theme.mix(base, Theme.accent(), emphasis * 0.4);
            g.setColor(Theme.alpha(color, 0.22 + 0.25 * emphasis));
            g.setStroke(new BasicStroke(Theme.sf(7.0f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(ax, ay, bx, by));
            g.setColor(color);
            g.setStroke(new BasicStroke(Theme.sf(3.0f + (float) emphasis), BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(ax, ay, bx, by));

            double nx = by - ay;
            double ny = ax - bx;
            double length = Math.max(1e-6, Math.hypot(nx, ny));
            nx /= length;
            ny /= length;
            double tick = Theme.s(3.5);
            g.setStroke(new BasicStroke(Theme.sf(1.2f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(Theme.alpha(color, 0.7));
            for (double t : new double[]{0.28, 0.5, 0.72}) {
                double mx = ax + (bx - ax) * t;
                double my = ay + (by - ay) * t;
                g.draw(new Line2D.Double(mx - nx * tick, my - ny * tick,
                        mx + nx * tick, my + ny * tick));
            }
            double dot = Theme.s(2.6);
            g.setColor(Theme.mix(color, Color.WHITE, 0.25));
            g.fill(new Ellipse2D.Double(ax - dot, ay - dot, dot * 2, dot * 2));
            g.fill(new Ellipse2D.Double(bx - dot, by - dot, dot * 2, dot * 2));
        } else if (connector.kind == Connector.Kind.HINGE) {
            Color base = selected ? Theme.accentBright() : Theme.alpha(Theme.TEXT_DIM, 0.75);
            g.setColor(Theme.alpha(base, 0.35 + 0.35 * emphasis));
            g.setStroke(new BasicStroke(Theme.sf(1.2f)));
            g.draw(new Line2D.Double(ax, ay, bx, by));

            double px = (ax + bx) / 2;
            double py = (ay + by) / 2;
            double radius = Theme.s(6) + emphasis * Theme.s(1.5);
            g.setColor(Theme.alpha(Theme.SURFACE_LO, 0.95));
            g.fill(new Ellipse2D.Double(px - radius, py - radius, radius * 2, radius * 2));
            g.setColor(base);
            g.setStroke(new BasicStroke(Theme.sf(1.6f + (float) emphasis)));
            g.draw(new Ellipse2D.Double(px - radius, py - radius, radius * 2, radius * 2));
            g.fill(new Ellipse2D.Double(px - Theme.s(1.8), py - Theme.s(1.8),
                    Theme.s(3.6), Theme.s(3.6)));
        } else {
            Color base = selected ? Theme.accentBright() : Theme.alpha(Theme.TEXT_DIM, 0.8);
            g.setColor(base);
            g.setStroke(new BasicStroke(Theme.sf(1.5f + (float) (emphasis * 1.2)),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(ax, ay, bx, by));
            g.fill(new Ellipse2D.Double(ax - Theme.s(2.2), ay - Theme.s(2.2),
                    Theme.s(4.4), Theme.s(4.4)));
            g.fill(new Ellipse2D.Double(bx - Theme.s(2.2), by - Theme.s(2.2),
                    Theme.s(4.4), Theme.s(4.4)));
        }
    }

    private Path2D shapePath(Shape shape, double worldX, double worldY,
                             double angle, double ppm) {
        Path2D path = new Path2D.Double();
        if (shape instanceof Circle circle) {
            double cx = sx(worldX);
            double cy = sy(worldY);
            double radius = circle.radius * ppm;
            path.append(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2), false);
        } else if (shape instanceof Polygon polygon) {
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            for (int i = 0; i < polygon.count(); i++) {
                double vx = polygon.vertexX(i);
                double vy = polygon.vertexY(i);
                double wx = worldX + vx * cos - vy * sin;
                double wy = worldY + vx * sin + vy * cos;
                double px = sx(wx);
                double py = sy(wy);
                if (i == 0) {
                    path.moveTo(px, py);
                } else {
                    path.lineTo(px, py);
                }
            }
            path.closePath();
        }
        return path;
    }

    private void paintPaletteCard(Graphics2D g) {
        if (testing) {
            return;
        }
        PaintUtil.fillRound(g, palette.x(), palette.y(), palette.w(), palette.h(),
                Theme.s(12), Theme.alpha(Theme.SURFACE_LO, 0.86));
        PaintUtil.strokeRound(g, palette.x(), palette.y(), palette.w(), palette.h(),
                Theme.s(12), Theme.LINE, 1);
    }

    private void paintToolPill(Graphics2D g) {
        String text = Lang.t(testing ? "editor.hint.test" : tool.key());
        Font font = Theme.uiMedium(10.5f);
        if (testing) {
            font = Theme.ui(10f);
            text = Lang.t("editor.test.title");
        }
        double tw = PaintUtil.textWidth(g, text, font);
        double w = tw + Theme.s(30);
        double h = Theme.s(32);
        double x = testing ? canvas.x() + Theme.s(12) : palette.right() + Theme.s(8);
        double y = canvas.y() + Theme.s(12);
        PaintUtil.fillRound(g, x, y, w, h, h / 2, Theme.alpha(Theme.SURFACE_LO, 0.86));
        PaintUtil.strokeRound(g, x, y, w, h, h / 2,
                Theme.alpha(Theme.accent(), testing ? 0.5 : 0.28), 1);
        g.setColor(testing ? Theme.WARN : Theme.accent());
        g.fill(new Ellipse2D.Double(x + Theme.s(12), y + h / 2 - Theme.s(2.5),
                Theme.s(5), Theme.s(5)));
        PaintUtil.text(g, text, x + Theme.s(22), y + h / 2 + Theme.s(3.6), font, Theme.TEXT);
    }

    private void paintHints(Graphics2D g) {
        double hintY = canvas.bottom() - Theme.s(14);
        if (canvas.w() < Theme.s(900)) {
            hintY -= Theme.s(36);
        }
        PaintUtil.textRight(g, Lang.t(testing ? "editor.hint.test" : "editor.hint"),
                canvas.right() - Theme.s(14), hintY,
                Theme.ui(10.5f), Theme.alpha(Theme.TEXT_FAINT, 0.85));
        String zoomText = Lang.t("editor.zoom") + " " + Math.round(zoom * 100) + "%";
        PaintUtil.textRight(g, zoomText, canvas.right() - Theme.s(14),
                hintY - Theme.s(18), Theme.mono(9.5f),
                Theme.alpha(Theme.TEXT_FAINT, 0.7));
    }

    private void paintTest(Graphics2D g) {
        if (world == null) {
            return;
        }
        double ppm = ppm();
        for (Body body : world.bodies()) {
            boolean ground = "ground".equals(body.tag);
            Color fill = ground ? Theme.mix(Theme.SURFACE, Theme.BG, 0.15)
                    : Theme.mix(Theme.SURFACE_HI, Theme.accent(), 0.24);
            Color line = ground ? Theme.alpha(Theme.TEXT, 0.20)
                    : Theme.alpha(Theme.accent(), 0.75);
            Path2D path = shapePath(body.shape(), body.x(), body.y(), body.angle(), ppm);
            g.setColor(fill);
            g.fill(path);
            g.setColor(line);
            g.setStroke(new BasicStroke(Theme.sf(1.4f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(path);
            if (!ground) {
                double cx = sx(body.x());
                double cy = sy(body.y());
                g.setColor(Theme.alpha(Theme.TEXT, 0.28));
                g.fill(new Ellipse2D.Double(cx - Theme.s(1.4), cy - Theme.s(1.4),
                        Theme.s(2.8), Theme.s(2.8)));
            }
        }
        for (Joint joint : world.joints()) {
            if (!joint.enabled) {
                continue;
            }
            if (joint instanceof Muscle muscle) {
                Vec2 a = muscle.anchorA();
                Vec2 b = muscle.anchorB();
                double ax = sx(a.x);
                double ay = sy(a.y);
                double bx = sx(b.x);
                double by = sy(b.y);
                Color color = Theme.mix(Theme.alpha(Theme.TEXT_DIM, 0.9), Theme.accent(),
                        0.3 + 0.7 * muscle.activation());
                g.setColor(Theme.alpha(color, 0.30));
                g.setStroke(new BasicStroke(Theme.sf(6f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(ax, ay, bx, by));
                g.setColor(color);
                g.setStroke(new BasicStroke(Theme.sf(2.6f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(ax, ay, bx, by));
            } else if (joint instanceof DistanceJoint bone) {
                Vec2 a = bone.anchorA();
                Vec2 b = bone.anchorB();
                g.setColor(Theme.alpha(Theme.TEXT_DIM, 0.7));
                g.setStroke(new BasicStroke(Theme.sf(1.3f)));
                g.draw(new Line2D.Double(sx(a.x), sy(a.y), sx(b.x), sy(b.y)));
            } else if (joint instanceof RevoluteJoint pin) {
                Vec2 a = pin.anchorA();
                double px = sx(a.x);
                double py = sy(a.y);
                double radius = Theme.s(6);
                g.setColor(Theme.alpha(Theme.SURFACE_LO, 0.92));
                g.fill(new Ellipse2D.Double(px - radius, py - radius, radius * 2, radius * 2));
                g.setColor(Theme.alpha(Theme.accent(), 0.8));
                g.setStroke(new BasicStroke(Theme.sf(1.5f)));
                g.draw(new Ellipse2D.Double(px - radius, py - radius, radius * 2, radius * 2));
            }
        }
        paintTestStats(g);
    }

    private void paintTestStats(Graphics2D g) {
        double w = Theme.s(224);
        double h = Theme.s(166);
        double x = canvas.right() - Theme.s(12) - w;
        double y = canvas.y() + Theme.s(58);
        PaintUtil.fillRound(g, x, y, w, h, Theme.s(12), Theme.alpha(Theme.SURFACE_LO, 0.90));
        PaintUtil.strokeRound(g, x, y, w, h, Theme.s(12), Theme.LINE, 1);

        Font caps = Theme.uiMedium(9f);
        PaintUtil.tracked(g, Lang.t("editor.test.title"), x + Theme.s(14), y + Theme.s(22),
                caps, Theme.TEXT_FAINT, Theme.s(2.0));

        String status = Lang.t("editor.test.running");
        Font statusFont = Theme.uiMedium(9.5f);
        double sw = PaintUtil.textWidth(g, status, statusFont);
        double statusX = x + w - Theme.s(14) - sw;
        g.setColor(Theme.accent());
        g.fill(new Ellipse2D.Double(statusX - Theme.s(10), y + Theme.s(15.5),
                Theme.s(5), Theme.s(5)));
        PaintUtil.text(g, status, statusX, y + Theme.s(22), statusFont, Theme.accent());

        String[][] rows = {
                {Lang.t("sandbox.row.time"), String.format(Locale.ROOT, "%.2f s", world.time())},
                {Lang.t("sandbox.row.bodies"), Integer.toString(world.bodies().size())},
                {Lang.t("sandbox.row.contacts"), Integer.toString(world.contacts().size())},
                {Lang.t("sandbox.row.joints"), Integer.toString(world.joints().size())},
                {Lang.t("sandbox.row.fps"), Integer.toString((int) Math.round(fps))},
        };
        Font labelFont = Theme.ui(10.5f);
        Font valueFont = Theme.mono(10.5f);
        double rowY = y + Theme.s(48);
        for (String[] row : rows) {
            PaintUtil.text(g, row[0], x + Theme.s(14), rowY, labelFont, Theme.TEXT_FAINT);
            PaintUtil.textRight(g, row[1], x + w - Theme.s(14), rowY, valueFont, Theme.TEXT);
            rowY += Theme.s(20);
        }
    }

    private void paintInspector(Graphics2D g) {
        double x = inspector.x();
        double y = inspector.y();
        double w = inspector.w();
        double h = inspector.h();
        double radius = Theme.s(16);
        PaintUtil.shadow(g, x, y, w, h, radius, 1.0);
        PaintUtil.fillRoundGradient(g, x, y, w, h, radius,
                Theme.alpha(Theme.SURFACE, 0.98), Theme.alpha(Theme.SURFACE_LO, 0.98));
        PaintUtil.strokeRound(g, x, y, w, h, radius, Theme.LINE, 1);

        Font caps = Theme.uiMedium(9f);
        PaintUtil.tracked(g, Lang.t("editor.blueprint"), insX(), insY() + Theme.s(13),
                caps, Theme.TEXT_FAINT, Theme.s(2.2));

        PaintUtil.divider(g, insX(), insY() + Theme.s(98), insX() + insW(), insY() + Theme.s(98),
                Theme.alpha(Theme.TEXT, 0.07));

        if ("library".equals(inspectorTab)) {
            paintLibraryTab(g);
        } else {
            paintPropertiesTab(g);
        }
    }

    private void paintLibraryTab(Graphics2D g) {
        Font caps = Theme.uiMedium(9f);
        PaintUtil.tracked(g, Lang.t("editor.presets"), insX(), contentTop() + Theme.s(11),
                caps, Theme.TEXT_FAINT, Theme.s(2.2));
        PaintUtil.tracked(g, Lang.t("editor.library"), insX(), contentTop() + Theme.s(111),
                caps, Theme.TEXT_FAINT, Theme.s(2.2));

        if (library.isEmpty()) {
            PaintUtil.text(g, Lang.t("editor.library.empty"), insX(), contentTop() + Theme.s(134),
                    Theme.ui(10.5f), Theme.TEXT_FAINT);
        } else if (library.size() > 4) {
            PaintUtil.textRight(g, "+" + (library.size() - 4), insX() + insW(),
                    contentTop() + Theme.s(111), Theme.mono(9.5f), Theme.TEXT_FAINT);
        }
    }

    private void paintPropertiesTab(Graphics2D g) {
        Font caps = Theme.uiMedium(9f);
        PaintUtil.tracked(g, Lang.t("editor.properties"), insX(), contentTop() + Theme.s(11),
                caps, Theme.TEXT_FAINT, Theme.s(2.2));
        PaintUtil.textRight(g, Lang.t("editor.stats", blueprint.parts.size(),
                        blueprint.connectors.size()), insX() + insW(),
                contentTop() + Theme.s(11), Theme.mono(9.5f), Theme.TEXT_FAINT);

        Part part = selectedPart();
        Connector connector = selectedConnector();
        if (part == null && connector == null) {
            PaintUtil.drawWrapped(g, Lang.t("editor.selection.empty"), insX(),
                    contentTop() + Theme.s(42), insW(), Theme.ui(11f), Theme.TEXT_FAINT,
                    Theme.s(16), 4);
            return;
        }
        if (connector == null) {
            return;
        }

        Font labelFont = Theme.ui(10.5f);
        Font valueFont = Theme.mono(10.5f);
        double rowY = contentTop() + Theme.s(34);
        summaryRow(g, Lang.t("editor.summary.kind"),
                Lang.t("editor.tool." + connector.kind.id()), rowY, labelFont, valueFont);
        summaryRow(g, Lang.t("editor.summary.parts"),
                connector.a + " → " + connector.b, rowY + Theme.s(20), labelFont, valueFont);
        summaryRow(g, Lang.t("editor.summary.length"),
                fmt(connectorLength(connector), 2) + " m", rowY + Theme.s(40), labelFont, valueFont);
    }

    private void summaryRow(Graphics2D g, String label, String value, double baseline,
                            Font labelFont, Font valueFont) {
        PaintUtil.text(g, label, insX(), baseline, labelFont, Theme.TEXT_FAINT);
        PaintUtil.textRight(g, value, insX() + insW(), baseline, valueFont, Theme.TEXT);
    }
}
