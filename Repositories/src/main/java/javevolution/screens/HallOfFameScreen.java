package javevolution.screens;

import javevolution.app.App;
import javevolution.app.WidgetScreen;
import javevolution.creature.Blueprint;
import javevolution.creature.Connector;
import javevolution.creature.Part;
import javevolution.evolution.Champion;
import javevolution.evolution.EvolutionStore;
import javevolution.evolution.Goal;
import javevolution.neural.Genome;
import javevolution.physics.Circle;
import javevolution.physics.Polygon;
import javevolution.physics.Shape;
import javevolution.ui.Backdrop;
import javevolution.ui.Btn;
import javevolution.ui.IconBtn;
import javevolution.ui.Icons;
import javevolution.ui.Lang;
import javevolution.ui.PaintUtil;
import javevolution.ui.Segmented;
import javevolution.ui.Theme;
import javevolution.ui.Widget;
import javevolution.util.Ease;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Hall of fame: champions saved by the evolution lab, with genome previews and history. */
public final class HallOfFameScreen extends WidgetScreen {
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

    /** Clickable champion entry in the left-hand list. */
    private final class ChampionRow extends Widget {
        private final int slot;

        ChampionRow(int slot) {
            this.slot = slot;
        }

        ChampionRow place(double x, double y, double w, double h) {
            setBounds(x, y, w, h);
            return this;
        }

        @Override
        public void onClick() {
            List<Champion> list = filtered();
            int index = listOffset + slot;
            if (index >= 0 && index < list.size()) {
                select(list.get(index));
            }
        }

        @Override
        public void paint(Graphics2D g) {
            List<Champion> list = filtered();
            int index = listOffset + slot;
            if (index < 0 || index >= list.size()) {
                return;
            }
            Champion champion = list.get(index);
            boolean active = isSelected(champion);
            double r = Theme.s(12);
            PaintUtil.fillRound(g, x, y, w, h, r, active
                    ? Theme.alpha(Theme.accent(), 0.12 + 0.04 * hoverT)
                    : Theme.mix(Theme.SURFACE_LO, Theme.SURFACE_HI, 0.20 + 0.25 * hoverT));
            PaintUtil.strokeRound(g, x, y, w, h, r,
                    active ? Theme.alpha(Theme.accent(), 0.55) : Theme.LINE, 1);

            if (active) {
                PaintUtil.fillRound(g, x + 1, y + Theme.s(12), Theme.s(3), h - Theme.s(24),
                        Theme.s(1.5), Theme.accent());
            }

            double bx = x + Theme.s(12);
            double by = y + Theme.s(10);
            double badge = Theme.s(32);
            PaintUtil.fillRound(g, bx, by, badge, badge, Theme.s(9),
                    active ? Theme.alpha(Theme.accent(), 0.22) : Theme.alpha(Theme.TEXT, 0.06));
            PaintUtil.centerText(g, String.format(Locale.ROOT, "%02d", index + 1),
                    bx + badge / 2, by + badge / 2, Theme.mono(11.5f),
                    active ? Theme.accent() : Theme.TEXT_DIM);

            Font nameFont = Theme.uiMedium(12.5f);
            double textX = bx + badge + Theme.s(11);
            double valueW = PaintUtil.textWidth(g, champion.fitnessText(), Theme.mono(15f));
            double nameW = Math.max(Theme.s(40), x + w - Theme.s(14) - valueW - Theme.s(12) - textX);
            PaintUtil.text(g, PaintUtil.ellipsize(g, champion.name(), nameFont, nameW),
                    textX, y + Theme.s(24), nameFont, Theme.TEXT);

            String meta = Lang.t(champion.goal().labelKey()) + " · "
                    + Lang.t("hall.generationShort", champion.generation());
            PaintUtil.text(g, PaintUtil.ellipsize(g, meta, Theme.ui(8.8f),
                            w - Theme.s(28) - valueW - Theme.s(12)),
                    textX, y + Theme.s(43), Theme.ui(8.8f), Theme.TEXT_FAINT);

            PaintUtil.textRight(g, champion.fitnessText(), x + w - Theme.s(14),
                    y + Theme.s(30), Theme.mono(15f), active ? Theme.accent() : Theme.TEXT_DIM);
        }
    }

    private static final String FILTER_ALL = "all";

    private final Backdrop backdrop = new Backdrop();
    private final EvolutionStore store = new EvolutionStore();
    private final List<Champion> champions = new ArrayList<>();

    private String filter = FILTER_ALL;
    private Champion selected;
    private int listOffset;
    private int visibleRows = 1;
    private double time;
    private double deleteArm;
    private double pointerX;
    private double pointerY;
    private int pad;
    private int gap;
    private boolean empty;

    private Rect emptyCard;
    private Rect leftCard;
    private Rect rightCard;
    private Rect listRect;
    private Rect previewRect;
    private Rect statsRect;
    private Rect brainRect;
    private Rect historyRect;

    private Segmented filterSegment;
    private Btn exportBtn;
    private Btn labBtn;
    private Btn deleteBtn;

    public HallOfFameScreen(App app) {
        super(app);
        reload();
    }

    @Override
    public String titleKey() {
        return "screen.hall";
    }

    @Override
    public void onShow() {
        reload();
    }

    private void reload() {
        String previous = selected == null ? null : selected.file().toString();
        champions.clear();
        champions.addAll(store.listChampions());
        selected = null;
        for (Champion champion : filtered()) {
            if (previous != null && previous.equals(champion.file().toString())) {
                selected = champion;
                break;
            }
        }
        if (selected == null) {
            List<Champion> list = filtered();
            selected = list.isEmpty() ? null : list.get(0);
        }
        listOffset = 0;
        deleteArm = 0;
        invalidateLayout();
    }

    private List<Champion> filtered() {
        if (FILTER_ALL.equals(filter)) {
            return champions;
        }
        List<Champion> list = new ArrayList<>();
        for (Champion champion : champions) {
            if (champion.goal().id().equals(filter)) {
                list.add(champion);
            }
        }
        return list;
    }

    private boolean isSelected(Champion champion) {
        return champion != null && selected != null && champion.file().equals(selected.file());
    }

    private void select(Champion champion) {
        if (champion == null || isSelected(champion)) {
            return;
        }
        selected = champion;
        deleteArm = 0;
    }

    private void applyFilter(String value) {
        if (value == null || value.equals(filter)) {
            return;
        }
        filter = value;
        listOffset = 0;
        selected = null;
        List<Champion> list = filtered();
        if (!list.isEmpty()) {
            selected = list.get(0);
        }
        deleteArm = 0;
        invalidateLayout();
    }

    private void exportSelected() {
        if (selected == null) {
            return;
        }
        Blueprint copy = selected.blueprint().copy();
        copy.id = "";
        copy.name = selected.name() + " · " + Lang.t(selected.goal().labelKey());
        copy.createdAt = System.currentTimeMillis();
        copy.updatedAt = copy.createdAt;
        app.screens().go(new EditorScreen(app, copy));
        app.toast(Lang.t("hall.exported"));
    }

    private void openLab() {
        if (selected == null) {
            app.showLab();
            return;
        }
        app.screens().go(new LabScreen(app, selected.blueprint(), selected.goal(),
                selected.name(), "hall-" + selected.key() + "-" + selected.goal().id(),
                selected.genome(), selected.fitness()));
    }

    private void deleteSelected() {
        if (selected == null) {
            return;
        }
        if (deleteArm <= 0) {
            deleteArm = 4.0;
            app.toast(Lang.t("hall.delete.arm"));
            return;
        }
        Champion target = selected;
        deleteArm = 0;
        if (store.deleteChampion(target)) {
            app.toast(Lang.t("hall.delete.done"));
            selected = null;
            reload();
        } else {
            app.toast(Lang.t("hall.delete.failed"));
        }
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void update(double dt) {
        backdrop.update(dt);
        time += dt;
        if (deleteArm > 0) {
            deleteArm = Math.max(0, deleteArm - dt);
        }
        super.update(dt);
    }

    @Override
    public void onMouseMoved(double x, double y) {
        pointerX = x;
        pointerY = y;
        super.onMouseMoved(x, y);
    }

    @Override
    public void onMouseWheel(double delta) {
        if (empty || listRect == null || !listRect.contains(pointerX, pointerY)) {
            return;
        }
        List<Champion> list = filtered();
        int max = Math.max(0, list.size() - visibleRows);
        int next = Ease.clamp(listOffset + (delta > 0 ? 1 : -1), 0, max);
        if (next != listOffset) {
            listOffset = next;
            invalidateLayout();
        }
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void onLayout(int w, int h) {
        pad = Theme.s(48);
        gap = Theme.s(18);
        double top = Theme.s(126);
        double bottom = h - pad;

        IconBtn back = new IconBtn(Icons.Id.BACK, app::showMenu);
        back.place(pad, Theme.s(20), Theme.s(38));
        pinnedWidgets.add(back);

        empty = champions.isEmpty();
        if (empty) {
            layoutEmpty(w, top, bottom);
            return;
        }
        layoutContent(w, top, bottom);
    }

    private void layoutEmpty(int w, double top, double bottom) {
        double cw = Math.min(w - pad * 2.0, Theme.s(820));
        emptyCard = new Rect((w - cw) / 2.0, top, cw, Math.max(Theme.s(320), bottom - top));
        double bw = Math.min(Theme.s(320), emptyCard.w() - Theme.s(48));
        labBtn = new Btn("hall.empty.lab", Btn.Style.PRIMARY, app::showLab).icon(Icons.Id.PLAY);
        labBtn.place(emptyCard.cx() - bw / 2.0, emptyCard.y() + emptyCard.h() * 0.70,
                bw, Theme.s(46));
        widgets.add(labBtn);
    }

    private void layoutContent(int w, double top, double bottom) {
        double contentW = w - pad * 2.0;
        double leftW = Ease.clamp(contentW * 0.31, Theme.s(290), Theme.s(420));
        double rightW = contentW - leftW - gap;
        leftCard = new Rect(pad, top, leftW, bottom - top);
        rightCard = new Rect(pad + leftW + gap, top, rightW, bottom - top);

        List<Segmented.Option> options = new ArrayList<>();
        options.add(new Segmented.Option(FILTER_ALL, "hall.filter.all"));
        for (Goal goal : Goal.values()) {
            options.add(new Segmented.Option(goal.id(), goal.labelKey()));
        }
        filterSegment = new Segmented(options, filter, this::applyFilter);
        filterSegment.place(leftCard.x() + Theme.s(16), leftCard.y() + Theme.s(48),
                leftCard.w() - Theme.s(32), Theme.s(30));
        widgets.add(filterSegment);

        double listTop = leftCard.y() + Theme.s(92);
        double footer = Theme.s(38);
        double listH = Math.max(Theme.s(120), leftCard.h() - Theme.s(92) - footer);
        listRect = new Rect(leftCard.x() + Theme.s(12), listTop,
                leftCard.w() - Theme.s(24), listH);

        double rowGap = Theme.s(8);
        double minRow = Theme.s(70);
        int rows = Math.max(1, (int) Math.floor((listH + rowGap) / (minRow + rowGap)));
        double rowH = Math.min(Theme.s(86), (listH - (rows - 1) * rowGap) / rows);
        rowH = Math.max(Theme.s(58), rowH);
        visibleRows = rows;

        List<Champion> list = filtered();
        listOffset = Ease.clamp(listOffset, 0, Math.max(0, list.size() - rows));
        for (int slot = 0; slot < rows; slot++) {
            int index = listOffset + slot;
            if (index >= list.size()) {
                break;
            }
            ChampionRow row = new ChampionRow(slot);
            row.place(listRect.x(), listRect.y() + slot * (rowH + rowGap), listRect.w(), rowH);
            widgets.add(row);
        }

        double in = Theme.s(22);
        double headerH = Theme.s(82);
        double actionsH = Theme.s(40);
        double actionsY = rightCard.bottom() - Theme.s(20) - actionsH;
        double chartH = Ease.clamp(rightCard.h() * 0.19, Theme.s(78), Theme.s(124));
        double chartY = actionsY - Theme.s(16) - chartH;
        double bodyTop = rightCard.y() + headerH;
        double bodyH = Math.max(Theme.s(120), chartY - Theme.s(16) - bodyTop);
        double innerW = rightCard.w() - in * 2.0;
        double previewW = innerW * 0.56;
        double sideW = innerW - previewW - Theme.s(16);

        previewRect = new Rect(rightCard.x() + in, bodyTop, previewW, bodyH);
        double brainH = bodyH > Theme.s(320) ? Math.min(Theme.s(150), bodyH * 0.30) : 0;
        double statsH = bodyH - (brainH > 0 ? brainH + Theme.s(12) : 0);
        statsRect = new Rect(previewRect.right() + Theme.s(16), bodyTop, sideW, statsH);
        brainRect = brainH > 0
                ? new Rect(statsRect.right() - sideW, bodyTop + statsH + Theme.s(12), sideW, brainH)
                : null;

        historyRect = new Rect(rightCard.x() + in, chartY, innerW, chartH);

        boolean has = selected != null;
        double deleteW = Math.min(Theme.s(128), historyRect.w() * 0.22);
        double labW = Math.min(Theme.s(190), historyRect.w() * 0.24);
        double exportW = Math.min(Theme.s(260), historyRect.w() * 0.34);
        double total = deleteW + labW + exportW + Theme.s(12) * 2;
        if (total > historyRect.w()) {
            double shrink = (historyRect.w() - Theme.s(12) * 2) / (deleteW + labW + exportW);
            deleteW *= shrink;
            labW *= shrink;
            exportW *= shrink;
        }

        exportBtn = new Btn("hall.action.editor", Btn.Style.PRIMARY, this::exportSelected)
                .icon(Icons.Id.EDIT);
        exportBtn.place(historyRect.x(), actionsY, exportW, actionsH);
        exportBtn.visible = has;
        exportBtn.enabled = has;
        widgets.add(exportBtn);

        labBtn = new Btn("hall.action.lab", Btn.Style.SECONDARY, this::openLab)
                .icon(Icons.Id.PLAY);
        labBtn.place(historyRect.x() + exportW + Theme.s(12), actionsY, labW, actionsH);
        labBtn.visible = has;
        labBtn.enabled = has;
        widgets.add(labBtn);

        deleteBtn = new Btn(() -> deleteArm > 0
                ? Lang.t("hall.delete.confirm") : Lang.t("hall.delete"), Btn.Style.DANGER,
                this::deleteSelected);
        deleteBtn.place(historyRect.right() - deleteW, actionsY, deleteW, actionsH);
        deleteBtn.visible = has;
        deleteBtn.enabled = has;
        widgets.add(deleteBtn);
    }

    // ------------------------------------------------------------------ painting

    @Override
    protected void paintBackground(Graphics2D g, int w, int h) {
        backdrop.paint(g, w, h);

        PaintUtil.text(g, Lang.t("screen.hall"), pad + Theme.s(52), Theme.s(52),
                Theme.displayBold(30), Theme.TEXT);
        PaintUtil.text(g, Lang.t("hall.subtitle"), pad + Theme.s(52), Theme.s(78),
                Theme.ui(12.5f), Theme.TEXT_DIM);
        paintCountPill(g, w);

        if (empty) {
            paintEmpty(g);
        } else {
            paintListCard(g);
            paintDetailCard(g);
        }
    }

    private void paintCountPill(Graphics2D g, int w) {
        Font font = Theme.uiMedium(9.5f);
        String text = Lang.t("hall.total", champions.size());
        double tw = PaintUtil.textWidth(g, text, font);
        double pillW = tw + Theme.s(48);
        double pillH = Theme.s(28);
        double x = w - pad - pillW;
        double y = Theme.s(25);
        PaintUtil.fillRound(g, x, y, pillW, pillH, pillH / 2, Theme.alpha(Theme.accent(), 0.08));
        PaintUtil.strokeRound(g, x, y, pillW, pillH, pillH / 2,
                Theme.alpha(Theme.accent(), 0.26), 1);
        Icons.drawCentered(g, Icons.Id.TROPHY, x + Theme.s(17), y + pillH / 2,
                Theme.s(14), Theme.accent(), 1.8);
        PaintUtil.text(g, text, x + Theme.s(29), y + pillH / 2 + Theme.s(3.2), font, Theme.accent());
    }

    private void paintEmpty(Graphics2D g) {
        PaintUtil.card(g, emptyCard.x(), emptyCard.y(), emptyCard.w(), emptyCard.h(), Theme.s(20));
        double cx = emptyCard.cx();
        double glowY = emptyCard.y() + emptyCard.h() * 0.30;
        PaintUtil.glow(g, cx, glowY, Theme.s(150), Theme.alpha(Theme.accent(), 0.075));

        double ring = Theme.s(58);
        g.setColor(Theme.alpha(Theme.accent(), 0.10));
        g.fill(new Ellipse2D.Double(cx - ring, glowY - ring, ring * 2, ring * 2));
        g.setColor(Theme.alpha(Theme.accent(), 0.30));
        g.setStroke(new BasicStroke(Theme.sf(1.2f)));
        g.draw(new Ellipse2D.Double(cx - ring, glowY - ring, ring * 2, ring * 2));
        Icons.drawCentered(g, Icons.Id.TROPHY, cx, glowY, Theme.s(44), Theme.accent(), 2.0);

        // A few small stars around the trophy ring.
        for (double[] star : new double[][]{{0.30, 0.23}, {0.70, 0.26}, {0.63, 0.14}, {0.37, 0.16}}) {
            double sx = emptyCard.x() + emptyCard.w() * star[0];
            double sy = emptyCard.y() + emptyCard.h() * star[1];
            g.setColor(Theme.alpha(Theme.accent(), 0.35));
            g.fill(Icons.star(sx, sy, Theme.s(5), Theme.s(2), 4));
        }

        PaintUtil.textCenter(g, Lang.t("hall.empty.title"), cx,
                emptyCard.y() + emptyCard.h() * 0.47, Theme.displayBold(28), Theme.TEXT);

        Font body = Theme.ui(12.5f);
        List<String> lines = PaintUtil.wrap(g, Lang.t("hall.empty.text"),
                body, Math.min(Theme.s(520), emptyCard.w() - Theme.s(80)));
        double y = emptyCard.y() + emptyCard.h() * 0.535;
        for (String line : lines) {
            PaintUtil.textCenter(g, line, cx, y, body, Theme.TEXT_DIM);
            y += Theme.s(19);
        }

        PaintUtil.textCenter(g, Lang.t("hall.empty.path"), cx,
                emptyCard.y() + emptyCard.h() * 0.86, Theme.mono(9f), Theme.TEXT_FAINT);
    }

    private void paintListCard(Graphics2D g) {
        PaintUtil.card(g, leftCard.x(), leftCard.y(), leftCard.w(), leftCard.h(), Theme.s(18));
        Font caps = Theme.uiMedium(9.5f);
        PaintUtil.tracked(g, Lang.t("hall.champions"), leftCard.x() + Theme.s(16),
                leftCard.y() + Theme.s(28), caps, Theme.TEXT_FAINT, Theme.s(2.2));
        PaintUtil.textRight(g, String.valueOf(filtered().size()), leftCard.right() - Theme.s(16),
                leftCard.y() + Theme.s(28), Theme.mono(9.5f), Theme.TEXT_FAINT);

        List<Champion> list = filtered();
        if (list.isEmpty()) {
            PaintUtil.textCenter(g, Lang.t("hall.filter.empty"), listRect.cx(),
                    listRect.y() + Theme.s(58), Theme.ui(11.5f), Theme.TEXT_DIM);
            return;
        }

        int first = listOffset + 1;
        int last = Math.min(listOffset + visibleRows, list.size());
        PaintUtil.text(g, Lang.t("hall.range", first, last, list.size()),
                leftCard.x() + Theme.s(16), leftCard.bottom() - Theme.s(15),
                Theme.mono(9f), Theme.TEXT_FAINT);
        if (list.size() > visibleRows && leftCard.w() > Theme.s(360)) {
            PaintUtil.textRight(g, Lang.t("hall.scroll"), leftCard.right() - Theme.s(16),
                    leftCard.bottom() - Theme.s(15), Theme.ui(8.5f), Theme.TEXT_FAINT);
        }
    }

    private void paintDetailCard(Graphics2D g) {
        PaintUtil.card(g, rightCard.x(), rightCard.y(), rightCard.w(), rightCard.h(), Theme.s(18));
        g.setPaint(new GradientPaint((float) rightCard.x(), 0,
                Theme.alpha(Theme.accent(), 0.38), (float) (rightCard.x() + rightCard.w() * 0.5), 0,
                Theme.alpha(Theme.accent(), 0.0)));
        g.setStroke(new BasicStroke(Theme.sf(1.2f)));
        g.draw(new Line2D.Double(rightCard.x() + Theme.s(18), rightCard.y() + 0.5,
                rightCard.right() - Theme.s(18), rightCard.y() + 0.5));

        if (selected == null) {
            paintNoSelection(g);
            return;
        }

        Champion champion = selected;
        double in = Theme.s(22);
        double badge = Theme.s(44);
        double bx = rightCard.x() + in;
        double by = rightCard.y() + Theme.s(18);

        g.setColor(Theme.alpha(Theme.accent(), 0.10));
        g.fill(new Ellipse2D.Double(bx, by, badge, badge));
        g.setColor(Theme.alpha(Theme.accent(), 0.30));
        g.setStroke(new BasicStroke(Theme.sf(1.1f)));
        g.draw(new Ellipse2D.Double(bx, by, badge, badge));
        Icons.drawCentered(g, Icons.Id.TROPHY, bx + badge / 2, by + badge / 2,
                Theme.s(23), Theme.accent(), 1.7);

        Font nameFont = Theme.displayBold(23);
        Font fitFont = Theme.displayBold(30);
        double fitW = PaintUtil.textWidth(g, champion.fitnessText(), fitFont);
        double nameX = bx + badge + Theme.s(13);
        double nameW = Math.max(Theme.s(80), rightCard.right() - in - fitW - Theme.s(24) - nameX);
        PaintUtil.text(g, PaintUtil.ellipsize(g, champion.name(), nameFont, nameW),
                nameX, rightCard.y() + Theme.s(44), nameFont, Theme.TEXT);
        String meta = Lang.t(champion.goal().labelKey()) + " · " + champion.dateText();
        PaintUtil.text(g, PaintUtil.ellipsize(g, meta, Theme.ui(10f),
                        rightCard.right() - in - Theme.s(90) - nameX),
                nameX, rightCard.y() + Theme.s(64), Theme.ui(10f), Theme.TEXT_DIM);

        PaintUtil.textRight(g, champion.fitnessText(), rightCard.right() - in,
                rightCard.y() + Theme.s(46), fitFont, Theme.accent());
        PaintUtil.textRight(g, Lang.t("hall.fitness"), rightCard.right() - in,
                rightCard.y() + Theme.s(66), Theme.uiMedium(8.5f), Theme.TEXT_FAINT);

        paintPreview(g, champion);
        paintStats(g, champion);
        if (brainRect != null) {
            paintBrain(g, champion);
        }
        paintHistory(g, champion);
    }

    private void paintNoSelection(Graphics2D g) {
        double cx = rightCard.cx();
        double cy = rightCard.cy();
        g.setColor(Theme.alpha(Theme.TEXT, 0.05));
        g.fill(new Ellipse2D.Double(cx - Theme.s(34), cy - Theme.s(52),
                Theme.s(68), Theme.s(68)));
        Icons.drawCentered(g, Icons.Id.TROPHY, cx, cy - Theme.s(18),
                Theme.s(30), Theme.TEXT_FAINT, 1.7);
        PaintUtil.textCenter(g, Lang.t("hall.select.empty"), cx, cy + Theme.s(24),
                Theme.ui(12f), Theme.TEXT_DIM);
    }

    private void paintPreview(Graphics2D g, Champion champion) {
        PaintUtil.fillRound(g, previewRect.x(), previewRect.y(), previewRect.w(), previewRect.h(),
                Theme.s(14), Theme.alpha(Theme.SURFACE_LO, 0.95));
        PaintUtil.strokeRound(g, previewRect.x(), previewRect.y(), previewRect.w(), previewRect.h(),
                Theme.s(14), Theme.LINE, 1);

        Graphics2D c = (Graphics2D) g.create();
        try {
            c.clip(PaintUtil.roundRect(previewRect.x(), previewRect.y(), previewRect.w(),
                    previewRect.h(), Theme.s(14)));
            paintPreviewGrid(c);
            double pulse = 0.06 + 0.02 * Math.sin(time * 1.4);
            PaintUtil.glow(c, previewRect.cx(), previewRect.y() + previewRect.h() * 0.56,
                    previewRect.w() * 0.46, Theme.alpha(Theme.accent(), pulse));

            double groundY = previewRect.y() + previewRect.h() * 0.80;
            c.setColor(Theme.alpha(Theme.TEXT_FAINT, 0.28));
            c.setStroke(new BasicStroke(1f));
            c.draw(new Line2D.Double(previewRect.x() + Theme.s(20), groundY,
                    previewRect.right() - Theme.s(20), groundY));
            c.setColor(Theme.alpha(Theme.accent(), 0.20));
            c.draw(new Line2D.Double(previewRect.x() + Theme.s(20), groundY,
                    previewRect.x() + previewRect.w() * 0.44, groundY));

            paintBlueprintFit(c, champion.blueprint(), previewRect, groundY);

            Font caps = Theme.uiMedium(8.5f);
            PaintUtil.tracked(c, Lang.t("hall.preview"), previewRect.x() + Theme.s(14),
                    previewRect.y() + Theme.s(22), caps, Theme.TEXT_FAINT, Theme.s(2.0));
            PaintUtil.textRight(c, Lang.t("hall.preview.meta", champion.parts(), champion.muscles()),
                    previewRect.right() - Theme.s(14), previewRect.y() + Theme.s(22),
                    Theme.mono(8.5f), Theme.TEXT_FAINT);
        } finally {
            c.dispose();
        }
    }

    private void paintPreviewGrid(Graphics2D g) {
        double step = Theme.s(22);
        g.setColor(new Color(255, 255, 255, 7));
        g.setStroke(new BasicStroke(1f));
        for (double x = previewRect.x() + step; x < previewRect.right(); x += step) {
            g.draw(new Line2D.Double(x, previewRect.y(), x, previewRect.bottom()));
        }
        for (double y = previewRect.y() + step; y < previewRect.bottom(); y += step) {
            g.draw(new Line2D.Double(previewRect.x(), y, previewRect.right(), y));
        }
    }

    private void paintBlueprintFit(Graphics2D g, Blueprint blueprint, Rect area, double groundY) {
        double[] b = blueprint.bounds();
        double bw = Math.max(0.3, b[2] - b[0]);
        double bh = Math.max(0.3, b[3] - b[1]);
        double padX = Theme.s(30);
        double padTop = Theme.s(40);
        double availableW = Math.max(1, area.w - padX * 2);
        double availableH = Math.max(1, groundY - area.y - padTop);
        double scale = Math.min(availableW / bw, availableH / bh);
        double ox = area.cx() - (b[0] + b[2]) / 2.0 * scale;
        double oy = groundY + b[1] * scale;

        double shadowW = Math.min(area.w * 0.62, Math.max(Theme.s(70), bw * scale * 1.25));
        g.setPaint(new java.awt.RadialGradientPaint(
                new java.awt.geom.Point2D.Double(area.cx(), groundY), (float) (shadowW / 2),
                new float[]{0f, 1f},
                new Color[]{Theme.alpha(Color.BLACK, 0.42), Theme.alpha(Color.BLACK, 0.0)}));
        g.fill(new Ellipse2D.Double(area.cx() - shadowW / 2, groundY - Theme.s(8),
                shadowW, Theme.s(16)));

        for (Connector connector : blueprint.connectors) {
            Part a = blueprint.part(connector.a);
            Part p = blueprint.part(connector.b);
            if (a == null || p == null) {
                continue;
            }
            double[] la = a.anchorLocal(connector.ax, connector.ay);
            double[] lb = p.anchorLocal(connector.bx, connector.by);
            double ax = ox + a.worldX(la[0], la[1]) * scale;
            double ay = oy - a.worldY(la[0], la[1]) * scale;
            double cx = ox + p.worldX(lb[0], lb[1]) * scale;
            double cy = oy - p.worldY(lb[0], lb[1]) * scale;
            if (connector.kind == Connector.Kind.MUSCLE) {
                g.setColor(Theme.alpha(Theme.accent(), 0.68));
                g.setStroke(new BasicStroke(Theme.sf(2.2f), BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(ax, ay, cx, cy));
            } else if (connector.kind == Connector.Kind.HINGE) {
                double px = (ax + cx) * 0.5;
                double py = (ay + cy) * 0.5;
                double r = Theme.s(3.8);
                g.setColor(Theme.alpha(Theme.SURFACE_LO, 0.92));
                g.fill(new Ellipse2D.Double(px - r, py - r, r * 2, r * 2));
                g.setColor(Theme.alpha(Theme.accent(), 0.70));
                g.setStroke(new BasicStroke(Theme.sf(1.1f)));
                g.draw(new Ellipse2D.Double(px - r, py - r, r * 2, r * 2));
            } else {
                g.setColor(Theme.alpha(Theme.TEXT_DIM, 0.42));
                g.setStroke(new BasicStroke(Theme.sf(1.1f)));
                g.draw(new Line2D.Double(ax, ay, cx, cy));
            }
        }

        for (Part part : blueprint.parts) {
            Path2D path = shapePath(part.createShape(), part.x, part.y, part.angle,
                    scale, ox, oy);
            g.setColor(Theme.mix(Theme.SURFACE_HI, Theme.accent(), 0.22));
            g.fill(path);
            g.setColor(Theme.alpha(Theme.accent(), 0.62));
            g.setStroke(new BasicStroke(Theme.sf(1.2f), BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND));
            g.draw(path);
        }
    }

    private Path2D shapePath(Shape shape, double worldX, double worldY,
                             double angle, double ppm, double ox, double oy) {
        Path2D path = new Path2D.Double();
        if (shape instanceof Circle circle) {
            double cx = ox + worldX * ppm;
            double cy = oy - worldY * ppm;
            double radius = circle.radius * ppm;
            path.append(new Ellipse2D.Double(cx - radius, cy - radius,
                    radius * 2, radius * 2), false);
        } else if (shape instanceof Polygon polygon) {
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            for (int i = 0; i < polygon.count(); i++) {
                double vx = polygon.vertexX(i);
                double vy = polygon.vertexY(i);
                double wx = worldX + vx * cos - vy * sin;
                double wy = worldY + vx * sin + vy * cos;
                double px = ox + wx * ppm;
                double py = oy - wy * ppm;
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

    private void paintStats(Graphics2D g, Champion champion) {
        double gp = Theme.s(8);
        double cellW = (statsRect.w() - gp) / 2.0;
        double cellH = (statsRect.h() - gp * 2) / 3.0;
        String date = champion.dateText();
        if (date.length() > 10) {
            date = date.substring(0, 10);
        }
        String[][] rows = {
                {"hall.stat.generation", "#" + champion.generation()},
                {"hall.stat.parts", String.valueOf(champion.parts())},
                {"hall.stat.muscles", String.valueOf(champion.muscles())},
                {"hall.stat.neurons", String.valueOf(champion.neurons())},
                {"hall.stat.trial", String.format(Locale.ROOT, "%.0f %s",
                        champion.duration(), Lang.t("lab.unit.s"))},
                {"hall.stat.saved", date}
        };
        for (int i = 0; i < rows.length; i++) {
            double x = statsRect.x() + (i % 2) * (cellW + gp);
            double y = statsRect.y() + (i / 2) * (cellH + gp);
            paintStat(g, x, y, cellW, cellH, rows[i][0], rows[i][1], i == 0);
        }
    }

    private void paintStat(Graphics2D g, double x, double y, double w, double h,
                           String labelKey, String value, boolean highlight) {
        PaintUtil.fillRound(g, x, y, w, h, Theme.s(11), Theme.alpha(Theme.SURFACE_LO, 0.82));
        PaintUtil.strokeRound(g, x, y, w, h, Theme.s(11),
                highlight ? Theme.alpha(Theme.accent(), 0.26) : Theme.LINE, 1);
        PaintUtil.tracked(g, Lang.t(labelKey), x + Theme.s(10), y + Theme.s(16),
                Theme.uiMedium(7.6f), Theme.TEXT_FAINT, Theme.s(1.2));
        PaintUtil.text(g, PaintUtil.ellipsize(g, value, Theme.mono(12f), w - Theme.s(20)),
                x + Theme.s(10), y + h - Theme.s(10), Theme.mono(12f),
                highlight ? Theme.accent() : Theme.TEXT);
    }

    private void paintBrain(Graphics2D g, Champion champion) {
        PaintUtil.fillRound(g, brainRect.x(), brainRect.y(), brainRect.w(), brainRect.h(),
                Theme.s(13), Theme.alpha(Theme.SURFACE_LO, 0.82));
        PaintUtil.strokeRound(g, brainRect.x(), brainRect.y(), brainRect.w(), brainRect.h(),
                Theme.s(13), Theme.LINE, 1);
        PaintUtil.tracked(g, Lang.t("hall.brain"), brainRect.x() + Theme.s(12),
                brainRect.y() + Theme.s(18), Theme.uiMedium(8f), Theme.TEXT_FAINT, Theme.s(1.8));
        PaintUtil.textRight(g, champion.shapeText(), brainRect.right() - Theme.s(12),
                brainRect.y() + Theme.s(18), Theme.mono(8.5f), Theme.TEXT_FAINT);

        Genome genome = champion.genome();
        int[] layers = genome.layers;
        if (layers.length < 2) {
            return;
        }
        double left = brainRect.x() + Theme.s(28);
        double right = brainRect.right() - Theme.s(28);
        double top = brainRect.y() + Theme.s(46);
        double bottom = brainRect.bottom() - Theme.s(12);
        if (bottom <= top) {
            return;
        }
        int count = layers.length;
        double colGap = count > 1 ? (right - left) / (count - 1) : 0;

        int[][] nodes = new int[count][];
        double[][] ys = new double[count][];
        for (int layer = 0; layer < count; layer++) {
            int size = Math.max(1, layers[layer]);
            int show = Math.min(size, 6);
            nodes[layer] = new int[show];
            ys[layer] = new double[show];
            for (int i = 0; i < show; i++) {
                int index = show == 1 ? 0 : (int) Math.round(i * (size - 1.0) / (show - 1.0));
                nodes[layer][i] = index;
                ys[layer][i] = show == 1 ? (top + bottom) / 2.0
                        : top + (bottom - top) * i / (show - 1.0);
            }
        }

        for (int layer = 1; layer < count; layer++) {
            int prevSize = Math.max(1, layers[layer - 1]);
            int offset = 0;
            for (int l = 1; l < layer; l++) {
                offset += layers[l - 1] * layers[l];
            }
            for (int i = 0; i < nodes[layer - 1].length; i++) {
                for (int j = 0; j < nodes[layer].length; j++) {
                    int weightIndex = offset + nodes[layer][j] * prevSize + nodes[layer - 1][i];
                    double weight = weightIndex >= 0 && weightIndex < genome.weights.length
                            ? genome.weights[weightIndex] : 0;
                    double strength = Math.min(1, Math.abs(weight) / 1.5);
                    if (strength < 0.04) {
                        continue;
                    }
                    Color edge = weight >= 0 ? Theme.accent() : Theme.DANGER;
                    g.setColor(Theme.alpha(edge, 0.04 + 0.20 * strength));
                    g.setStroke(new BasicStroke(Theme.sf(0.6f + 0.5f * strength)));
                    g.draw(new Line2D.Double(left + colGap * (layer - 1), ys[layer - 1][i],
                            left + colGap * layer, ys[layer][j]));
                }
            }
        }

        for (int layer = 0; layer < count; layer++) {
            double x = left + colGap * layer;
            PaintUtil.textCenter(g, String.valueOf(layers[layer]), x, brainRect.y() + Theme.s(33),
                    Theme.mono(8f), Theme.TEXT_FAINT);
            for (double y : ys[layer]) {
                g.setColor(Theme.alpha(Theme.BG, 0.95));
                g.fill(new Ellipse2D.Double(x - Theme.s(3.8), y - Theme.s(3.8),
                        Theme.s(7.6), Theme.s(7.6)));
                g.setColor(Theme.alpha(Theme.accent(), 0.90));
                g.fill(new Ellipse2D.Double(x - Theme.s(2.6), y - Theme.s(2.6),
                        Theme.s(5.2), Theme.s(5.2)));
            }
        }
    }

    private void paintHistory(Graphics2D g, Champion champion) {
        PaintUtil.fillRound(g, historyRect.x(), historyRect.y(), historyRect.w(), historyRect.h(),
                Theme.s(13), Theme.alpha(Theme.SURFACE_LO, 0.82));
        PaintUtil.strokeRound(g, historyRect.x(), historyRect.y(), historyRect.w(), historyRect.h(),
                Theme.s(13), Theme.LINE, 1);
        PaintUtil.tracked(g, Lang.t("hall.history"), historyRect.x() + Theme.s(13),
                historyRect.y() + Theme.s(18), Theme.uiMedium(8f), Theme.TEXT_FAINT, Theme.s(1.8));

        Font legend = Theme.ui(8.5f);
        double lx = historyRect.right() - Theme.s(13);
        double ly = historyRect.y() + Theme.s(18);
        double avgW = PaintUtil.textWidth(g, Lang.t("hall.history.avg"), legend);
        PaintUtil.text(g, Lang.t("hall.history.avg"), lx - avgW, ly, legend, Theme.TEXT_FAINT);
        lx -= avgW + Theme.s(17);
        g.setColor(Theme.alpha(Theme.TEXT_DIM, 0.55));
        g.setStroke(new BasicStroke(Theme.sf(1f), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[]{Theme.sf(3), Theme.sf(3)}, 0f));
        g.draw(new Line2D.Double(lx, ly - Theme.s(3), lx + Theme.s(12), ly - Theme.s(3)));
        lx -= Theme.s(17);
        double bestW = PaintUtil.textWidth(g, Lang.t("hall.history.best"), legend);
        PaintUtil.text(g, Lang.t("hall.history.best"), lx - bestW, ly, legend, Theme.TEXT_DIM);
        g.setColor(Theme.alpha(Theme.accent(), 0.85));
        g.setStroke(new BasicStroke(Theme.sf(1.8f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(lx - Theme.s(14), ly - Theme.s(3), lx - Theme.s(2), ly - Theme.s(3)));

        List<Double> best = champion.historyBest();
        List<Double> average = champion.historyAverage();
        double chartX = historyRect.x() + Theme.s(14);
        double chartY = historyRect.y() + Theme.s(32);
        double chartW = historyRect.w() - Theme.s(28);
        double chartH = historyRect.h() - Theme.s(48);
        if (chartW <= 0 || chartH <= 0) {
            return;
        }
        double baseY = chartY + chartH;
        if (best.isEmpty() && average.isEmpty()) {
            PaintUtil.textCenter(g, Lang.t("hall.history.empty"), chartX + chartW / 2,
                    chartY + chartH / 2, Theme.ui(10.5f), Theme.TEXT_FAINT);
            return;
        }

        double max = 1e-6;
        for (double value : best) {
            max = Math.max(max, value);
        }
        for (double value : average) {
            max = Math.max(max, value);
        }

        g.setColor(Theme.alpha(Theme.TEXT, 0.06));
        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i <= 3; i++) {
            double y = chartY + chartH * i / 3.0;
            g.draw(new Line2D.Double(chartX, y, chartX + chartW, y));
        }

        int n = Math.max(best.size(), average.size());
        Path2D bestLine = pathFor(best, n, chartX, chartY, chartW, chartH, baseY, max);
        Path2D avgLine = pathFor(average, n, chartX, chartY, chartW, chartH, baseY, max);
        if (bestLine != null) {
            Path2D area = new Path2D.Double(bestLine);
            area.lineTo(chartX + chartW, baseY);
            area.lineTo(chartX, baseY);
            area.closePath();
            g.setPaint(new GradientPaint(0, (float) chartY,
                    Theme.alpha(Theme.accent(), 0.16), 0, (float) baseY,
                    Theme.alpha(Theme.accent(), 0.0)));
            g.fill(area);
            g.setColor(Theme.alpha(Theme.accent(), 0.90));
            g.setStroke(new BasicStroke(Theme.sf(1.8f), BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND));
            g.draw(bestLine);

            double lastX = n <= 1 ? chartX : chartX + chartW;
            double last = best.get(best.size() - 1);
            double lastY = baseY - chartH * (last / max);
            g.setColor(Theme.accentBright());
            g.fill(new Ellipse2D.Double(lastX - Theme.s(2.8), lastY - Theme.s(2.8),
                    Theme.s(5.6), Theme.s(5.6)));
        }
        if (avgLine != null) {
            g.setColor(Theme.alpha(Theme.TEXT_DIM, 0.60));
            g.setStroke(new BasicStroke(Theme.sf(1.2f), BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND, 10f, new float[]{Theme.sf(4), Theme.sf(4)}, 0f));
            g.draw(avgLine);
        }

        g.setColor(Theme.alpha(Theme.TEXT_FAINT, 0.85));
        g.setFont(Theme.mono(7.8f));
        g.drawString("1", (float) chartX, (float) (baseY + Theme.s(11)));
        PaintUtil.textRight(g, String.valueOf(Math.max(1, n)), chartX + chartW,
                baseY + Theme.s(11), Theme.mono(7.8f), Theme.alpha(Theme.TEXT_FAINT, 0.85));
        PaintUtil.textCenter(g, Lang.t("lab.chart.generations"), chartX + chartW / 2,
                baseY + Theme.s(11), Theme.ui(7.8f), Theme.alpha(Theme.TEXT_FAINT, 0.75));
    }

    private Path2D pathFor(List<Double> values, int total, double x, double y,
                           double w, double h, double baseY, double max) {
        if (values.isEmpty()) {
            return null;
        }
        Path2D path = new Path2D.Double();
        for (int i = 0; i < values.size(); i++) {
            double px = total <= 1 ? x + w / 2.0 : x + w * i / (total - 1.0);
            double py = baseY - h * Ease.clamp(values.get(i) / max, 0, 1);
            if (i == 0) {
                path.moveTo(px, py);
            } else {
                path.lineTo(px, py);
            }
        }
        return path;
    }
}
