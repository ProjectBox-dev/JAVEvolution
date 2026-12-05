package javevolution.screens;

import javevolution.app.App;
import javevolution.app.WidgetScreen;
import javevolution.creature.Blueprint;
import javevolution.creature.BlueprintStore;
import javevolution.creature.Connector;
import javevolution.creature.Part;
import javevolution.creature.Presets;
import javevolution.evolution.EvolutionRun;
import javevolution.evolution.EvolutionSettings;
import javevolution.evolution.EvolutionStore;
import javevolution.evolution.Goal;
import javevolution.evolution.Trial;
import javevolution.neural.Brain;
import javevolution.neural.Genome;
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

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Evolution lab: neural networks, selection, live trials and progress charts. */
public final class LabScreen extends WidgetScreen {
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

    private record Choice(String key, String name, Supplier<Blueprint> factory) {
    }

    /** Row with a label and an animated on/off switch. */
    private final class Switch extends Widget {
        private final String key;
        private final BooleanSupplier state;
        private final java.util.function.Consumer<Boolean> onChange;

        Switch(String key, BooleanSupplier state, java.util.function.Consumer<Boolean> onChange) {
            this.key = key;
            this.state = state;
            this.onChange = onChange;
        }

        Switch place(double x, double y, double w, double h) {
            setBounds(x, y, w, h);
            return this;
        }

        @Override
        public void onClick() {
            if (enabled) {
                onChange.accept(!state.getAsBoolean());
            }
        }

        @Override
        public void paint(Graphics2D g) {
            boolean on = state.getAsBoolean();
            double cy = y + h / 2.0;
            PaintUtil.fillRound(g, x, y, w, h, Theme.s(9),
                    Theme.alpha(Theme.SURFACE_LO, 0.55 + 0.35 * hoverT));
            PaintUtil.text(g, Lang.t(key), x + Theme.s(12), cy + Theme.s(3.6),
                    Theme.uiMedium(10.5f), on ? Theme.TEXT : Theme.TEXT_DIM);

            double trackW = Theme.s(38);
            double trackH = Theme.s(21);
            double tx = x + w - Theme.s(12) - trackW;
            PaintUtil.fillRound(g, tx, cy - trackH / 2, trackW, trackH, trackH / 2,
                    on ? Theme.alpha(Theme.accent(), 0.75) : Theme.SURFACE_HI);
            if (!on) {
                PaintUtil.strokeRound(g, tx, cy - trackH / 2, trackW, trackH, trackH / 2, Theme.LINE, 1);
            }
            double knob = trackH - Theme.s(6);
            double kx = on ? tx + trackW - Theme.s(3) - knob : tx + Theme.s(3);
            g.setColor(on ? Theme.TEXT : Theme.alpha(Theme.TEXT_DIM, 0.85));
            g.fill(new Ellipse2D.Double(kx, cy - knob / 2, knob, knob));
        }
    }

    /** Clickable card for one individual of the current generation. */
    private final class IndividualCell extends Widget {
        private final int index;

        IndividualCell(int index) {
            this.index = index;
        }

        IndividualCell place(double x, double y, double w, double h) {
            setBounds(x, y, w, h);
            return this;
        }

        @Override
        public void onClick() {
            if (enabled) {
                selectIndividual(index);
            }
        }

        @Override
        public void paint(Graphics2D g) {
            Trial trial = run == null ? null : run.trialAt(index);
            boolean leader = trial != null && run != null && index == run.leaderIndex();
            boolean focused = autoFocus ? leader : selected == index;
            double r = Theme.s(9);
            PaintUtil.fillRound(g, x, y, w, h, r, focused
                    ? Theme.alpha(Theme.accent(), 0.14)
                    : Theme.alpha(Theme.SURFACE_LO, 0.7 + 0.2 * hoverT));
            PaintUtil.strokeRound(g, x, y, w, h, r,
                    focused ? Theme.alpha(Theme.accent(), 0.55) : Theme.LINE, 1);

            Font number = Theme.mono(13f);
            PaintUtil.text(g, String.format(Locale.ROOT, "%02d", index + 1),
                    x + Theme.s(10), y + Theme.s(18),
                    number, leader ? Theme.accent() : Theme.TEXT);
            String value = trial == null ? "—" : fmt(trial.fitness());
            PaintUtil.textRight(g, value, x + w - Theme.s(10), y + Theme.s(18),
                    Theme.mono(11f), Theme.TEXT);

            String rank = trial == null ? "—"
                    : leader ? Lang.t("lab.individuals.leader")
                    : Lang.t("lab.individuals.rank", run.rankOf(index));
            PaintUtil.text(g, PaintUtil.ellipsize(g, rank, Theme.ui(8.5f), w - Theme.s(20)),
                    x + Theme.s(10), y + h - Theme.s(13), Theme.ui(8.5f), Theme.TEXT_FAINT);

            double max = run == null || trial == null ? 0 : Math.max(1e-6, run.trial() == null
                    ? 0 : run.trial().fitness());
            double share = trial == null || max <= 0 ? 0 : Ease.clamp(trial.fitness() / max, 0, 1);
            double barY = y + h - Theme.s(7);
            double barW = w - Theme.s(20);
            PaintUtil.fillRound(g, x + Theme.s(10), barY, barW, Theme.s(3), Theme.s(1.5),
                    Theme.alpha(Theme.TEXT, 0.09));
            if (share > 0) {
                PaintUtil.fillRound(g, x + Theme.s(10), barY, Math.max(Theme.s(3), barW * share),
                        Theme.s(3), Theme.s(1.5), leader ? Theme.accentBright() : Theme.alpha(Theme.accent(), 0.65));
            }
        }
    }

    private static final double[] SPEEDS = {1, 4, 10, 20};
    private static final int CHART_GENERATIONS = 80;

    private final Backdrop backdrop = new Backdrop();
    private final BlueprintStore blueprints = new BlueprintStore();
    private final EvolutionStore store = new EvolutionStore();
    private final EvolutionSettings settings = new EvolutionSettings();
    private final List<Choice> choices = new ArrayList<>();

    private Blueprint current;
    private String choiceKey = "preset-biped";
    private final Blueprint openingBlueprint;
    private final String openingName;
    private final String openingChoiceKey;
    private final Genome openingGenome;
    private final double openingFitness;
    private boolean openingSeed;
    private int choiceIndex;
    private Goal goal = Goal.RUN;
    private EvolutionRun run;
    private int speedIndex = 1;

    private Segmented goalSegment;
    private Segmented speedSegment;
    private Slider populationSlider;
    private Slider hiddenSlider;
    private Slider mutationSlider;
    private Slider trialSlider;
    private Slider ghostSlider;

    private Rect view;
    private Rect chart;
    private Rect panel;
    private Rect network;
    private Rect modalCard;
    private Rect previewRect;
    private int pad;
    private int gap;
    private double panelRow = 42;
    private boolean pendingFit = true;
    private boolean compactPanel;

    private final List<Widget> modalWidgets = new ArrayList<>();
    private Widget modalHovered;
    private Widget modalPressed;
    private boolean settingsOpen;
    private boolean individualsOpen;
    private boolean autoFocus = true;
    private int selected;
    private int individualPage;

    private double camX;
    private double camY = 0.9;
    private double zoom = 1.6;
    private double targetX;
    private double targetY = 0.9;
    private double targetZoom = 1.6;
    private double fps;
    private double recordFlash;
    private String notice = "";
    private double noticeTime;
    private double idleTime;
    private double resetArm;
    private Trial lastTrial;
    private BufferedImage ghostLayer;

    public LabScreen(App app) {
        this(app, null, null, null, null, null, 0);
    }

    /** Opens the lab with a prepared body (used by the hall of fame). */
    public LabScreen(App app, Blueprint opening, Goal openingGoal, String openingName,
                     String openingKey) {
        this(app, opening, openingGoal, openingName, openingKey, null, 0);
    }

    /** Opens the lab with a champion body and brain, ready to continue training. */
    public LabScreen(App app, Blueprint opening, Goal openingGoal, String openingName,
                     String openingKey, Genome openingGenome, double openingFitness) {
        super(app);
        autoFocus = app.settings() == null || app.settings().labAutoFocus;
        this.openingBlueprint = opening == null ? null : opening.copy();
        this.openingName = opening == null ? null
                : openingName == null ? opening.name : openingName;
        this.openingChoiceKey = openingKey;
        this.openingGenome = openingGenome == null ? null : openingGenome.copy();
        this.openingFitness = openingFitness;
        this.openingSeed = this.openingGenome != null && this.openingGenome.valid();
        if (opening != null) {
            if (openingGoal != null) {
                this.goal = openingGoal;
            }
            if (openingGenome != null && openingGenome.valid()
                    && openingGenome.layers.length == 3) {
                settings.hidden = openingGenome.layers[1];
                settings.clamp();
            }
            this.choiceKey = openingKey == null || openingKey.isBlank()
                    ? "champion" : openingKey;
        }
        rebuildChoices();
    }

    @Override
    public String titleKey() {
        return "screen.lab";
    }

    @Override
    public void onShow() {
        rebuildChoices();
        if (app.settings() != null) {
            autoFocus = app.settings().labAutoFocus;
        }
        if (current == null) {
            selectChoice(0, false);
        } else {
            ensureRun();
        }
        pendingFit = true;
        invalidateLayout();
    }

    @Override
    public void onHide() {
        settingsOpen = false;
        individualsOpen = false;
        saveRun();
        if (run != null) {
            run.pause();
        }
    }

    @Override
    public boolean onEscape() {
        if (modalOpen()) {
            closeModal();
            return true;
        }
        saveRun();
        if (run != null) {
            run.pause();
        }
        return false;
    }

    // ------------------------------------------------------------------ data

    private void rebuildChoices() {
        String wanted = choiceKey;
        choices.clear();
        if (openingBlueprint != null) {
            choices.add(new Choice(openingChoiceKey == null || openingChoiceKey.isBlank()
                    ? "champion" : openingChoiceKey,
                    openingName == null ? openingBlueprint.name : openingName,
                    openingBlueprint::copy));
        }
        for (Presets.Preset preset : Presets.all()) {
            choices.add(new Choice("preset-" + preset.id(), Lang.t(preset.nameKey()), preset.factory()));
        }
        for (BlueprintStore.Entry entry : blueprints.list()) {
            choices.add(new Choice("saved-" + entry.slug(), entry.name(), () -> {
                try {
                    return blueprints.load(entry.file());
                } catch (Exception e) {
                    return null;
                }
            }));
        }
        if (choices.isEmpty()) {
            choiceIndex = 0;
            return;
        }
        choiceIndex = 0;
        for (int i = 0; i < choices.size(); i++) {
            if (choices.get(i).key().equals(wanted)) {
                choiceIndex = i;
                break;
            }
        }
        choiceKey = choices.get(choiceIndex).key();
        if (current == null) {
            current = choices.get(choiceIndex).factory().get();
        }
    }

    private void selectChoice(int delta, boolean resetRun) {
        if (choices.isEmpty()) {
            return;
        }
        if (resetRun) {
            saveRun();
        }
        int oldIndex = choiceIndex;
        String oldKey = choiceKey;
        Blueprint old = current;
        choiceIndex = Math.floorMod(choiceIndex + delta, choices.size());
        choiceKey = choices.get(choiceIndex).key();
        Blueprint loaded = choices.get(choiceIndex).factory().get();
        if (loaded == null) {
            choiceIndex = oldIndex;
            choiceKey = oldKey;
            current = old;
            app.toast(Lang.t("lab.toast.loadFailed"));
            return;
        }
        current = loaded;
        current.sanitize();
        run = null;
        selected = 0;
        individualPage = 0;
        recordFlash = 0;
        notice = "";
        ensureRun();
        pendingFit = true;
        invalidateLayout();
    }

    private boolean ensureRun() {
        if (run != null) {
            return true;
        }
        if (current == null) {
            return false;
        }
        if (current.parts.isEmpty()) {
            app.toast(Lang.t("lab.toast.noParts"));
            return false;
        }
        if (Trial.muscleCount(current) == 0) {
            app.toast(Lang.t("lab.toast.noMuscles"));
            return false;
        }
        EvolutionRun loaded = store.loadProgress(choiceKey, current, goal, settings);
        if (loaded != null) {
            run = loaded;
            copySettings(run.settings());
            notice = Lang.t("lab.progress.continued", run.generation());
            noticeTime = 6;
        } else {
            run = new EvolutionRun(choiceKey, current, goal, settings.copy(), System.nanoTime());
            if (openingSeed) {
                openingSeed = false;
                if (openingGenome != null && choiceKey.equals(openingChoiceKey)) {
                    run.seedChampion(openingGenome, openingFitness);
                }
            }
        }
        run.setListener(this::onGeneration);
        return true;
    }

    private void copySettings(EvolutionSettings source) {
        settings.population = source.population;
        settings.hidden = source.hidden;
        settings.mutationRate = source.mutationRate;
        settings.mutationAmount = source.mutationAmount;
        settings.trialSeconds = source.trialSeconds;
        settings.clamp();
    }

    private void saveRun() {
        if (run == null) {
            return;
        }
        if (run.generation() > 0) {
            store.saveProgress(run);
            if (run.bestEver() != null) {
                store.saveChampion(run);
            }
        }
    }

    private void onGeneration(EvolutionRun source, int generation, double best,
                              double average, boolean record) {
        if (record) {
            recordFlash = 2.6;
            store.saveChampion(source);
        }
        if (source.generation() % 3 == 0) {
            store.saveProgress(source);
        }
    }

    // ------------------------------------------------------------------ actions

    private void startPause() {
        if (!ensureRun()) {
            return;
        }
        resetArm = 0;
        if (run.running()) {
            run.pause();
            saveRun();
            notice = Lang.t("lab.progress.saved");
            noticeTime = 4;
        } else {
            run.start();
            notice = "";
        }
        invalidateLayout();
    }

    private void resetRun() {
        if (current == null || choices.isEmpty()) {
            return;
        }
        if (resetArm <= 0) {
            resetArm = 5.0;
            notice = Lang.t("lab.toast.resetConfirm");
            noticeTime = 4;
            return;
        }
        resetArm = 0;
        store.deleteProgress(choiceKey, goal);
        run = new EvolutionRun(choiceKey, current, goal, settings.copy(), System.nanoTime());
        run.setListener(this::onGeneration);
        run.start();
        recordFlash = 0;
        notice = Lang.t("lab.toast.reset");
        noticeTime = 4;
        pendingFit = true;
        invalidateLayout();
    }

    private void structuralChanged() {
        if (current == null) {
            return;
        }
        store.deleteProgress(choiceKey, goal);
        run = new EvolutionRun(choiceKey, current, goal, settings.copy(), System.nanoTime());
        run.setListener(this::onGeneration);
        run.pause();
        clampSelection();
        recordFlash = 0;
        notice = Lang.t("lab.toast.applied");
        noticeTime = 5;
        invalidateLayout();
    }

    private void setGoal(String id) {
        Goal next = Goal.parse(id);
        if (next == goal) {
            return;
        }
        saveRun();
        if (run != null) {
            run.pause();
        }
        goal = next;
        run = null;
        recordFlash = 0;
        ensureRun();
        clampSelection();
        pendingFit = true;
        invalidateLayout();
    }

    private void setSpeed(int index) {
        speedIndex = Ease.clamp(index, 0, SPEEDS.length - 1);
    }

    // ------------------------------------------------------------------ focus

    private boolean modalOpen() {
        return settingsOpen || individualsOpen;
    }

    private void openSettings() {
        settingsOpen = true;
        individualsOpen = false;
        modalHovered = null;
        modalPressed = null;
        invalidateLayout();
    }

    private void openIndividuals() {
        individualsOpen = true;
        settingsOpen = false;
        modalHovered = null;
        modalPressed = null;
        int count = populationCount();
        individualPage = Ease.clamp(focusIndex() / pageSize(), 0, Math.max(0, pageCount(count) - 1));
        invalidateLayout();
    }

    private void closeModal() {
        settingsOpen = false;
        individualsOpen = false;
        modalHovered = null;
        modalPressed = null;
        invalidateLayout();
    }

    private int populationCount() {
        if (run != null) {
            return run.populationSize();
        }
        return Math.max(EvolutionRun.MIN_POPULATION, settings.population);
    }

    private void clampSelection() {
        int count = Math.max(1, populationCount());
        selected = Math.max(0, Math.min(selected, count - 1));
        individualPage = Ease.clamp(individualPage, 0, Math.max(0, pageCount(count) - 1));
    }

    private int focusIndex() {
        if (run == null || run.populationSize() == 0) {
            return 0;
        }
        int index = autoFocus ? run.leaderIndex() : selected;
        return Math.max(0, Math.min(run.populationSize() - 1, index));
    }

    private Trial focusTrial() {
        return run == null ? null : run.trialAt(focusIndex());
    }

    private Genome focusGenome() {
        if (run == null) {
            return null;
        }
        Trial trial = focusTrial();
        if (trial != null) {
            return trial.genome();
        }
        return run.genomeAt(focusIndex());
    }

    private void setAutoFocus(boolean value) {
        if (!value && autoFocus && run != null) {
            selected = run.leaderIndex();
        }
        autoFocus = value;
        if (app.settings() != null) {
            app.settings().labAutoFocus = value;
            app.saveSettings();
        }
        invalidateLayout();
    }

    private void selectIndividual(int index) {
        selected = Math.max(0, Math.min(populationCount() - 1, index));
        autoFocus = false;
        if (app.settings() != null) {
            app.settings().labAutoFocus = false;
            app.saveSettings();
        }
        closeModal();
    }

    private void focusLeader() {
        autoFocus = true;
        selected = run == null ? 0 : run.leaderIndex();
        if (app.settings() != null) {
            app.settings().labAutoFocus = true;
            app.saveSettings();
        }
        closeModal();
    }

    private static int pageSize() {
        return 20;
    }

    private int pageCount(int count) {
        return Math.max(1, (count + pageSize() - 1) / pageSize());
    }

    private void setGhostOpacity(double alpha) {
        if (app.settings() != null) {
            app.settings().labGhostOpacity = Ease.clamp(alpha, 0.03, 1.0);
        }
    }

    private double ghostOpacity() {
        return app.settings() == null ? 0.18 : Ease.clamp(app.settings().labGhostOpacity, 0.03, 1.0);
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void onLayout(int w, int h) {
        pad = Ease.clamp((int) Math.round(w * 0.032), Theme.s(20), Theme.s(44));
        gap = Theme.s(14);
        int headerH = Theme.s(88);
        double panelW = Ease.clamp(w * 0.265, Theme.s(286), Theme.s(356));
        double leftW = w - pad * 2.0 - panelW - gap;
        double remaining = h - headerH - pad;
        double mainH = Ease.clamp(remaining * 0.62, Theme.s(250), Theme.s(570));
        double chartH = Math.max(Theme.s(118), remaining - mainH - gap);
        if (mainH + chartH + gap > remaining) {
            mainH = Math.max(Theme.s(220), remaining - chartH - gap);
        }

        view = new Rect(pad, headerH, leftW, mainH);
        chart = new Rect(pad, headerH + mainH + gap, leftW, chartH);
        panel = new Rect(w - pad - panelW, headerH, panelW, remaining);
        network = panel.h() >= Theme.s(580)
                ? new Rect(panel.x() + Theme.s(14), panel.bottom() - Theme.s(244),
                panel.w() - Theme.s(28), Theme.s(230))
                : null;

        if (pendingFit) {
            fitCamera();
            pendingFit = false;
        }

        IconBtn back = new IconBtn(Icons.Id.BACK, app::showMenu);
        back.place(pad, Theme.s(16), Theme.s(38));
        pinnedWidgets.add(back);

        double px = panel.x() + Theme.s(20);
        double pw = panel.w() - Theme.s(40);
        double top = panel.y() + Theme.s(22);

        Btn openSettings = new Btn("lab.settings.open", Btn.Style.SECONDARY, this::openSettings)
                .icon(Icons.Id.DNA);
        openSettings.place(px, top + Theme.s(38), pw, Theme.s(46));
        widgets.add(openSettings);
        panelRow = Theme.s(44);

        double summaryY = top + Theme.s(38) + Theme.s(46) + Theme.s(22);
        double speedY = summaryY + Theme.s(46);
        double buttonsY = speedY + Theme.s(40);

        speedSegment = new Segmented(List.of(
                new Segmented.Option("0", "×1"),
                new Segmented.Option("1", "×4"),
                new Segmented.Option("2", "×10"),
                new Segmented.Option("3", "×20")),
                Integer.toString(speedIndex), value -> setSpeed(Integer.parseInt(value)));
        speedSegment.place(px, speedY, pw, Theme.s(30));
        widgets.add(speedSegment);

        Btn start = new Btn(() -> Lang.t(run != null && run.running() ? "lab.pause" : "lab.start"),
                Btn.Style.PRIMARY, this::startPause)
                .icon(run != null && run.running() ? Icons.Id.PAUSE : Icons.Id.PLAY);
        start.place(px, buttonsY, pw * 0.62, Theme.s(42));
        widgets.add(start);

        Btn reset = new Btn("lab.reset", Btn.Style.SECONDARY, this::resetRun)
                .icon(Icons.Id.RESET);
        reset.place(px + pw * 0.66, buttonsY, pw * 0.34, Theme.s(42));
        widgets.add(reset);

        double cardW = Theme.s(190);
        double cardH = Theme.s(104);
        double cardX = view.right() - Theme.s(14) - cardW;
        double cardY = view.y() + Theme.s(14);
        Btn individuals = new Btn(() -> Lang.t("lab.individuals.button", populationCount()),
                Btn.Style.SECONDARY, this::openIndividuals).icon(Icons.Id.SELECT);
        individuals.place(cardX, cardY + cardH + Theme.s(8), cardW, Theme.s(30));
        pinnedWidgets.add(individuals);

        modalWidgets.clear();
        modalCard = null;
        previewRect = null;
        modalHovered = null;
        if (settingsOpen) {
            layoutSettingsModal();
        } else if (individualsOpen) {
            layoutIndividualsModal();
        }

        widgetClip = null;
    }

    private void layoutSettingsModal() {
        double cardW = Math.min(vw - Theme.s(60), Theme.s(620));
        double cardH = Math.min(vh - Theme.s(16), Theme.s(560));
        modalCard = new Rect((vw - cardW) / 2.0, (vh - cardH) / 2.0, cardW, cardH);
        double mx = modalCard.x() + Theme.s(32);
        double mw = modalCard.w() - Theme.s(64);

        IconBtn close = new IconBtn(Icons.Id.CLOSE, this::closeModal);
        close.place(modalCard.right() - Theme.s(44), modalCard.y() + Theme.s(16), Theme.s(28));
        modalWidgets.add(close);

        previewRect = new Rect(mx, modalCard.y() + Theme.s(88), mw, Theme.s(150));
        if (choices.size() > 1) {
            IconBtn prev = new IconBtn(Icons.Id.CHEVRON_LEFT, () -> selectChoice(-1, true));
            prev.place(previewRect.x() + Theme.s(10), previewRect.cy() - Theme.s(18), Theme.s(36));
            modalWidgets.add(prev);
            IconBtn next = new IconBtn(Icons.Id.CHEVRON_RIGHT, () -> selectChoice(1, true));
            next.place(previewRect.right() - Theme.s(46), previewRect.cy() - Theme.s(18), Theme.s(36));
            modalWidgets.add(next);
        }

        double goalLabelY = previewRect.bottom() + Theme.s(40);
        goalSegment = new Segmented(List.of(
                new Segmented.Option(Goal.RUN.id(), "lab.goal.run"),
                new Segmented.Option(Goal.SPRINT.id(), "lab.goal.sprint"),
                new Segmented.Option(Goal.JUMP.id(), "lab.goal.jump"),
                new Segmented.Option(Goal.BALANCE.id(), "lab.goal.balance")),
                goal.id(), this::setGoal);
        goalSegment.place(mx, goalLabelY + Theme.s(8), mw, Theme.s(32));
        modalWidgets.add(goalSegment);

        double slidersTop = goalLabelY + Theme.s(60);
        populationSlider = new Slider(
                (settings.population - EvolutionRun.MIN_POPULATION)
                        / (double) (EvolutionRun.MAX_POPULATION - EvolutionRun.MIN_POPULATION),
                value -> settings.population = EvolutionRun.MIN_POPULATION
                        + (int) Math.round(value * (EvolutionRun.MAX_POPULATION - EvolutionRun.MIN_POPULATION)));
        populationSlider.commit(this::structuralChanged);
        populationSlider.place(mx, slidersTop + Theme.s(14), mw, Theme.s(18));
        modalWidgets.add(populationSlider);

        hiddenSlider = new Slider(
                (settings.hidden - EvolutionRun.MIN_HIDDEN)
                        / (double) (EvolutionRun.MAX_HIDDEN - EvolutionRun.MIN_HIDDEN),
                value -> settings.hidden = EvolutionRun.MIN_HIDDEN
                        + (int) Math.round(value * (EvolutionRun.MAX_HIDDEN - EvolutionRun.MIN_HIDDEN)));
        hiddenSlider.commit(this::structuralChanged);
        hiddenSlider.place(mx, slidersTop + Theme.s(58), mw, Theme.s(18));
        modalWidgets.add(hiddenSlider);

        mutationSlider = new Slider((settings.mutationRate - 0.01) / 0.39, value -> {
            settings.mutationRate = 0.01 + value * 0.39;
            if (run != null) {
                run.settings().mutationRate = settings.mutationRate;
            }
        });
        mutationSlider.place(mx, slidersTop + Theme.s(102), mw, Theme.s(18));
        modalWidgets.add(mutationSlider);

        trialSlider = new Slider((settings.trialSeconds - EvolutionRun.MIN_TRIAL)
                / (EvolutionRun.MAX_TRIAL - EvolutionRun.MIN_TRIAL), value -> {
            settings.trialSeconds = EvolutionRun.MIN_TRIAL
                    + value * (EvolutionRun.MAX_TRIAL - EvolutionRun.MIN_TRIAL);
            if (run != null) {
                run.settings().trialSeconds = settings.trialSeconds;
            }
        });
        trialSlider.commit(this::structuralChanged);
        trialSlider.place(mx, slidersTop + Theme.s(146), mw, Theme.s(18));
        modalWidgets.add(trialSlider);

        Btn done = new Btn("lab.settings.done", Btn.Style.PRIMARY, this::closeModal);
        done.place(modalCard.right() - Theme.s(32) - Theme.s(150),
                modalCard.bottom() - Theme.s(52), Theme.s(150), Theme.s(36));
        modalWidgets.add(done);
    }

    private void layoutIndividualsModal() {
        double cardW = Math.min(vw - Theme.s(60), Theme.s(720));
        double cardH = Math.min(vh - Theme.s(16), Theme.s(600));
        modalCard = new Rect((vw - cardW) / 2.0, (vh - cardH) / 2.0, cardW, cardH);
        double mx = modalCard.x() + Theme.s(28);
        double mw = modalCard.w() - Theme.s(56);

        IconBtn close = new IconBtn(Icons.Id.CLOSE, this::closeModal);
        close.place(modalCard.right() - Theme.s(44), modalCard.y() + Theme.s(16), Theme.s(28));
        modalWidgets.add(close);

        Switch toggle = new Switch("lab.focus.auto", () -> autoFocus, value -> setAutoFocus(value));
        toggle.place(mx, modalCard.y() + Theme.s(76), mw, Theme.s(28));
        modalWidgets.add(toggle);

        double ghostLabelY = modalCard.y() + Theme.s(124);
        ghostSlider = new Slider(1.0 - (ghostOpacity() - 0.03) / 0.97,
                value -> setGhostOpacity(1.0 - value * 0.97));
        ghostSlider.commit(() -> {
            if (app.settings() != null) {
                app.saveSettings();
            }
        });
        ghostSlider.place(mx, ghostLabelY + Theme.s(12), mw, Theme.s(18));
        modalWidgets.add(ghostSlider);

        int count = populationCount();
        individualPage = Ease.clamp(individualPage, 0, Math.max(0, pageCount(count) - 1));
        int start = individualPage * pageSize();
        int end = Math.min(count, start + pageSize());
        boolean hasTrials = run != null && !run.trials().isEmpty();
        double gridTop = modalCard.y() + Theme.s(176);
        double footerY = modalCard.bottom() - Theme.s(48);
        double gridH = Math.max(Theme.s(80), footerY - Theme.s(18) - gridTop);
        int cols = 4;
        int rows = 5;
        double gapX = Theme.s(8);
        double gapY = Theme.s(7);
        double cellW = (mw - gapX * (cols - 1)) / cols;
        double cellH = (gridH - gapY * (rows - 1)) / rows;
        if (hasTrials) {
            for (int i = start; i < end; i++) {
                int slot = i - start;
                int col = slot % cols;
                int row = slot / cols;
                IndividualCell cell = new IndividualCell(i);
                cell.place(mx + col * (cellW + gapX), gridTop + row * (cellH + gapY), cellW, cellH);
                modalWidgets.add(cell);
            }
        }

        if (hasTrials && individualPage > 0) {
            IconBtn prev = new IconBtn(Icons.Id.CHEVRON_LEFT, () -> {
                individualPage--;
                invalidateLayout();
            });
            prev.place(mx, footerY, Theme.s(32));
            modalWidgets.add(prev);
        }
        if (hasTrials && end < count) {
            IconBtn next = new IconBtn(Icons.Id.CHEVRON_RIGHT, () -> {
                individualPage++;
                invalidateLayout();
            });
            next.place(mx + Theme.s(38), footerY, Theme.s(32));
            modalWidgets.add(next);
        }

        if (hasTrials) {
            Btn best = new Btn("lab.individuals.best", Btn.Style.SECONDARY, this::focusLeader)
                    .icon(Icons.Id.SPARK);
            best.place(modalCard.right() - Theme.s(28) - Theme.s(136) - Theme.s(118),
                    footerY, Theme.s(136), Theme.s(34));
            modalWidgets.add(best);
        }

        Btn closeBtn = new Btn("lab.individuals.close", Btn.Style.PRIMARY, this::closeModal);
        closeBtn.place(modalCard.right() - Theme.s(28) - Theme.s(110),
                footerY, Theme.s(110), Theme.s(34));
        modalWidgets.add(closeBtn);
    }

    private void fitCamera() {
        if (view == null || current == null || current.parts.isEmpty()) {
            targetX = 0;
            targetY = 0.9;
            targetZoom = 1.6;
            camX = targetX;
            camY = targetY;
            zoom = targetZoom;
            return;
        }
        double[] b = current.bounds();
        double height = Math.max(0.5, b[3] - b[1]);
        double width = Math.max(0.5, b[2] - b[0]);
        targetX = (b[0] + b[2]) * 0.5;
        targetY = Math.max(0.85, (b[1] + b[3]) * 0.5);
        double basePpm = Math.max(20, Theme.s(54));
        double fitH = (view.h() * 0.46) / (height * basePpm);
        double fitW = (view.w() * 0.52) / (width * basePpm);
        targetZoom = Ease.clamp(Math.min(fitH, fitW), 0.55, 2.6);
        camX = targetX;
        camY = targetY;
        zoom = targetZoom;
    }

    // ------------------------------------------------------------------ loop

    @Override
    public void update(double dt) {
        backdrop.update(dt);
        if (dt > 0) {
            double instant = 1.0 / dt;
            fps = fps <= 0 ? instant : fps + (instant - fps) * 0.06;
        }
        idleTime += dt;
        if (run != null && run.running()) {
            int steps = (int) Math.round(120.0 * SPEEDS[speedIndex] * dt);
            run.advance(Ease.clamp(steps, 1, 2400));
        }
        updateCamera(dt);
        recordFlash = Math.max(0, recordFlash - dt);
        if (noticeTime > 0) {
            noticeTime = Math.max(0, noticeTime - dt);
        }
        if (resetArm > 0) {
            resetArm = Math.max(0, resetArm - dt);
        }
        super.update(dt);
        if (modalOpen()) {
            for (Widget widget : modalWidgets) {
                if (widget.visible) {
                    widget.update(dt);
                }
            }
        }
    }

    private void updateCamera(double dt) {
        if (view == null) {
            return;
        }
        Trial trial = focusTrial();
        if (trial != null) {
            Body root = trial.root();
            targetX = root.x();
            targetY = Ease.clamp(root.y() + 0.25, 0.75, 2.6);
            if (current != null) {
                double[] b = current.bounds();
                double height = Math.max(0.5, b[3] - b[1]);
                double width = Math.max(0.5, b[2] - b[0]);
                double basePpm = Math.max(20, Theme.s(54));
                double fitH = (view.h() * 0.46) / (height * basePpm);
                double fitW = (view.w() * 0.52) / (width * basePpm);
                targetZoom = Ease.clamp(Math.min(fitH, fitW), 0.55, 2.6);
            }
            if (trial != lastTrial
                    && (Math.abs(targetX - camX) > 3.0 || Math.abs(targetY - camY) > 2.0)) {
                camX = targetX;
                camY = targetY;
            }
        }
        lastTrial = trial;
        double rate = 1 - Math.exp(-6.0 * dt);
        camX += (targetX - camX) * rate;
        camY += (targetY - camY) * rate;
        zoom += (targetZoom - zoom) * (1 - Math.exp(-3.5 * dt));
    }

    // ------------------------------------------------------------------ paint

    @Override
    protected void paintBackground(Graphics2D g, int w, int h) {
        backdrop.paint(g, w, h);
        paintHeader(g, w, h);
        paintView(g);
        paintChart(g);
        paintPanel(g);
    }

    private void paintHeader(Graphics2D g, int w, int h) {
        PaintUtil.text(g, Lang.t("screen.lab"), pad + Theme.s(52), Theme.s(48),
                Theme.displayBold(30), Theme.TEXT);
        PaintUtil.text(g, Lang.t("lab.subtitle"), pad + Theme.s(52), Theme.s(74),
                Theme.ui(12.5f), Theme.TEXT_DIM);

        String meta = Lang.t("lab.header.meta", Lang.t(goal.labelKey()), "×" + (int) SPEEDS[speedIndex]);
        Font font = Theme.uiMedium(10f);
        double tw = PaintUtil.textWidth(g, meta, font);
        double pillW = tw + Theme.s(34);
        double pillH = Theme.s(28);
        double x = w - pad - pillW;
        double y = Theme.s(20);
        PaintUtil.fillRound(g, x, y, pillW, pillH, pillH / 2, Theme.alpha(Theme.SURFACE_HI, 0.55));
        PaintUtil.strokeRound(g, x, y, pillW, pillH, pillH / 2, Theme.LINE, 1);
        g.setColor(Theme.accent());
        g.fill(new Ellipse2D.Double(x + Theme.s(12), y + pillH / 2 - Theme.s(2.5),
                Theme.s(5), Theme.s(5)));
        PaintUtil.text(g, meta, x + Theme.s(23), y + pillH / 2 + Theme.s(3.4), font, Theme.TEXT_DIM);
    }

    // ------------------------------------------------------------------ viewport

    private double ppm() {
        return Math.max(6, Theme.s(54) * zoom);
    }

    private double sx(double worldX) {
        return view.cx() + (worldX - camX) * ppm();
    }

    private double sy(double worldY) {
        return view.cy() - (worldY - camY) * ppm();
    }

    private Path2D shapePath(Shape shape, double worldX, double worldY,
                             double angle, double ppm) {
        return shapePath(shape, worldX, worldY, angle, ppm,
                view.cx() - camX * ppm, view.cy() + camY * ppm);
    }

    private Path2D shapePath(Shape shape, double worldX, double worldY,
                             double angle, double ppm, double ox, double oy) {
        Path2D path = new Path2D.Double();
        if (shape instanceof Circle circle) {
            double cx = ox + worldX * ppm;
            double cy = oy - worldY * ppm;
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

    private void paintView(Graphics2D g) {
        if (view == null) {
            return;
        }
        PaintUtil.shadow(g, view.x(), view.y(), view.w(), view.h(), Theme.s(16), 1.0);
        PaintUtil.fillRoundGradient(g, view.x(), view.y(), view.w(), view.h(), Theme.s(16),
                Theme.alpha(Theme.SURFACE_LO, 0.98), Theme.alpha(Theme.BG, 0.98));
        PaintUtil.strokeRound(g, view.x(), view.y(), view.w(), view.h(), Theme.s(16), Theme.LINE, 1);

        Graphics2D c = (Graphics2D) g.create();
        try {
            c.clip(PaintUtil.roundRect(view.x(), view.y(), view.w(), view.h(), Theme.s(16)));
            paintGrid(c);
            paintGround(c);
            paintCreature(c);
            paintViewOverlay(c);
        } finally {
            c.dispose();
        }
    }

    private void paintGrid(Graphics2D g) {
        double ppm = ppm();
        double step = 1;
        while (step * ppm < Theme.s(26)) {
            step *= 2;
        }
        double halfW = view.w() / (2 * ppm);
        double halfH = view.h() / (2 * ppm);
        double left = camX - halfW - step;
        double right = camX + halfW + step;
        double bottom = camY - halfH - step;
        double top = camY + halfH + step;

        g.setStroke(new BasicStroke(1f));
        for (double x = Math.floor(left / step) * step; x <= right; x += step) {
            boolean major = Math.abs(Math.rint(x / step) % 5) < 1e-6;
            g.setColor(new Color(255, 255, 255, major ? 9 : 5));
            double px = sx(x);
            g.draw(new Line2D.Double(px, view.y(), px, view.bottom()));
        }
        for (double y = Math.floor(bottom / step) * step; y <= top; y += step) {
            boolean major = Math.abs(Math.rint(y / step) % 5) < 1e-6;
            g.setColor(new Color(255, 255, 255, major ? 9 : 5));
            double py = sy(y);
            g.draw(new Line2D.Double(view.x(), py, view.right(), py));
        }
    }

    private void paintGround(Graphics2D g) {
        double gy = sy(0);
        if (gy >= view.bottom()) {
            return;
        }
        g.setColor(Theme.alpha(Theme.mix(Theme.BG, Theme.SURFACE, 0.55), 0.9));
        g.fill(new java.awt.geom.Rectangle2D.Double(view.x(), gy, view.w(), view.bottom() - gy));

        g.setColor(Theme.alpha(Theme.accent(), 0.30));
        g.setStroke(new BasicStroke(Theme.sf(1.4f)));
        g.draw(new Line2D.Double(view.x(), gy, view.right(), gy));

        double ppm = ppm();
        g.setColor(Theme.alpha(Theme.TEXT_FAINT, 0.35));
        g.setStroke(new BasicStroke(1f));
        double spacing = Math.max(10, ppm);
        for (double x = view.x() + spacing; x < view.right(); x += spacing) {
            g.draw(new Line2D.Double(x, gy + 3, x - 6, gy + 11));
        }

        Font font = Theme.mono(8.5f);
        for (double m = Math.ceil((camX - view.w() / (2 * ppm)) / 5) * 5;
             m <= camX + view.w() / (2 * ppm); m += 5) {
            double px = sx(m);
            g.setColor(Theme.alpha(Theme.TEXT_FAINT, 0.55));
            g.setStroke(new BasicStroke(1f));
            g.draw(new Line2D.Double(px, gy, px, gy + Theme.s(6)));
            if (Math.abs(m % 10) < 1e-6) {
                PaintUtil.text(g, (int) m + " " + Lang.t("lab.unit.m"), px + Theme.s(3),
                        gy + Theme.s(17), font, Theme.alpha(Theme.TEXT_FAINT, 0.6));
            }
        }

        double start = sx(0);
        if (start > view.x() && start < view.right()) {
            g.setColor(Theme.alpha(Theme.accent(), 0.22));
            g.setStroke(new BasicStroke(Theme.sf(1.2f), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                    10f, new float[]{Theme.sf(4), Theme.sf(4)}, 0f));
            g.draw(new Line2D.Double(start, gy, start, gy - Theme.s(44)));
            PaintUtil.text(g, Lang.t("lab.view.start"), start + Theme.s(5), gy - Theme.s(34),
                    Theme.uiMedium(8.5f), Theme.alpha(Theme.accent(), 0.55));
        }
    }

    private void paintCreature(Graphics2D g) {
        if (run != null && !run.trials().isEmpty()) {
            Trial focus = focusTrial();
            List<Trial> ordered = new ArrayList<>(run.trials());
            ordered.sort(Comparator.comparingDouble(Trial::fitness));
            double ghost = ghostOpacity();
            if (ghost < 0.999) {
                paintGhosts(g, ordered, focus, ghost);
            } else {
                for (Trial trial : ordered) {
                    if (trial != focus) {
                        paintTrial(g, trial, 1.0, false);
                    }
                }
            }
            if (focus != null) {
                paintTrial(g, focus, 1.0, true);
            }
        } else if (current != null) {
            paintBlueprint(g, current);
        }
    }

    /**
     * Draws every non-focused creature into a transparent layer and fades the whole layer
     * once, so overlapping creatures never accumulate into an opaque mass.
     */
    private void paintGhosts(Graphics2D g, List<Trial> ordered, Trial focus, double ghost) {
        int lw = Math.max(1, (int) Math.ceil(view.w()));
        int lh = Math.max(1, (int) Math.ceil(view.h()));
        if (ghostLayer == null || ghostLayer.getWidth() != lw || ghostLayer.getHeight() != lh) {
            ghostLayer = new BufferedImage(lw, lh, BufferedImage.TYPE_INT_ARGB);
        }
        Graphics2D layer = ghostLayer.createGraphics();
        try {
            layer.setComposite(AlphaComposite.Clear);
            layer.fillRect(0, 0, lw, lh);
            layer.setComposite(AlphaComposite.SrcOver);
            layer.setRenderingHints(g.getRenderingHints());
            layer.translate(-view.x(), -view.y());
            for (Trial trial : ordered) {
                if (trial != focus) {
                    paintTrial(layer, trial, 1.0, false);
                }
            }
        } finally {
            layer.dispose();
        }
        Graphics2D faded = (Graphics2D) g.create();
        try {
            faded.setComposite(AlphaComposite.SrcOver.derive(
                    (float) Ease.clamp(ghost, 0.01, 1.0)));
            faded.drawImage(ghostLayer, (int) Math.round(view.x()), (int) Math.round(view.y()), null);
        } finally {
            faded.dispose();
        }
    }

    private void paintTrial(Graphics2D g, Trial trial, double alpha, boolean focused) {
        Graphics2D tg = (Graphics2D) g.create();
        try {
            if (alpha < 0.999) {
                tg.setComposite(AlphaComposite.SrcOver.derive((float) Ease.clamp(alpha, 0.01, 1.0)));
            }
            double scale = ppm();
            Body root = trial.root();
            for (Body body : trial.world().bodies()) {
                if ("ground".equals(body.tag)) {
                    continue;
                }
                Path2D path = shapePath(body.shape(), body.x(), body.y(), body.angle(), scale);
                Color fill = body == root
                        ? Theme.mix(Theme.SURFACE_HI, Theme.accent(), focused ? 0.34 : 0.22)
                        : Theme.mix(Theme.SURFACE_HI, Theme.accent(), focused ? 0.20 : 0.12);
                tg.setColor(focused ? fill : Theme.alpha(fill, 0.9));
                tg.fill(path);
                tg.setColor(focused && body == root
                        ? Theme.accentBright() : Theme.alpha(Theme.accent(), focused ? 0.65 : 0.9));
                tg.setStroke(new BasicStroke(Theme.sf(focused && body == root ? 1.8f : 1.1f),
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                tg.draw(path);
                if (focused) {
                    double cx = sx(body.x());
                    double cy = sy(body.y());
                    tg.setColor(Theme.alpha(Theme.TEXT, 0.22));
                    tg.fill(new Ellipse2D.Double(cx - Theme.s(1.3), cy - Theme.s(1.3),
                            Theme.s(2.6), Theme.s(2.6)));
                }
            }
            for (Joint joint : trial.world().joints()) {
                if (!joint.enabled || !focused) {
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
                            focused ? 0.25 + 0.75 * muscle.activation() : 0.22);
                    if (focused) {
                        tg.setColor(Theme.alpha(color, 0.22));
                        tg.setStroke(new BasicStroke(Theme.sf(6f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        tg.draw(new Line2D.Double(ax, ay, bx, by));
                    }
                    tg.setColor(color);
                    tg.setStroke(new BasicStroke(Theme.sf(focused ? 2.4f : 1.4f),
                            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    tg.draw(new Line2D.Double(ax, ay, bx, by));
                } else if (focused && joint instanceof DistanceJoint bone) {
                    Vec2 a = bone.anchorA();
                    Vec2 b = bone.anchorB();
                    tg.setColor(Theme.alpha(Theme.TEXT_DIM, 0.55));
                    tg.setStroke(new BasicStroke(Theme.sf(1.2f)));
                    tg.draw(new Line2D.Double(sx(a.x), sy(a.y), sx(b.x), sy(b.y)));
                } else if (focused && joint instanceof RevoluteJoint pin) {
                    Vec2 a = pin.anchorA();
                    double px = sx(a.x);
                    double py = sy(a.y);
                    double radius = Theme.s(4.5);
                    tg.setColor(Theme.alpha(Theme.SURFACE_LO, 0.9));
                    tg.fill(new Ellipse2D.Double(px - radius, py - radius, radius * 2, radius * 2));
                    tg.setColor(Theme.alpha(Theme.accent(), 0.7));
                    tg.setStroke(new BasicStroke(Theme.sf(1.2f)));
                    tg.draw(new Ellipse2D.Double(px - radius, py - radius, radius * 2, radius * 2));
                }
            }
            if (focused) {
                double rx = sx(root.x());
                double ry = sy(root.y());
                double pulse = 10 + 2 * Math.sin(idleTime * 3.0);
                tg.setColor(Theme.alpha(Theme.accent(), 0.26));
                tg.setStroke(new BasicStroke(Theme.sf(1.2f)));
                tg.draw(new Ellipse2D.Double(rx - Theme.s(pulse), ry - Theme.s(pulse),
                        Theme.s(pulse) * 2, Theme.s(pulse) * 2));
            }
        } finally {
            tg.dispose();
        }
    }

    private void paintBlueprint(Graphics2D g, Blueprint blueprint) {
        double scale = ppm();
        paintBlueprintMapped(g, blueprint, view.cx() - camX * scale, view.cy() + camY * scale, scale, 1.0);
    }

    private void paintBlueprintMapped(Graphics2D g, Blueprint blueprint, double ox, double oy,
                                      double scale, double alpha) {
        Graphics2D bg = (Graphics2D) g.create();
        try {
            if (alpha < 0.999) {
                bg.setComposite(AlphaComposite.SrcOver.derive((float) Ease.clamp(alpha, 0.01, 1.0)));
            }
            for (Connector connector : blueprint.connectors) {
                Part a = blueprint.part(connector.a);
                Part b = blueprint.part(connector.b);
                if (a == null || b == null) {
                    continue;
                }
                double[] la = a.anchorLocal(connector.ax, connector.ay);
                double[] lb = b.anchorLocal(connector.bx, connector.by);
                double ax = ox + a.worldX(la[0], la[1]) * scale;
                double ay = oy - a.worldY(la[0], la[1]) * scale;
                double bx = ox + b.worldX(lb[0], lb[1]) * scale;
                double by = oy - b.worldY(lb[0], lb[1]) * scale;
                if (connector.kind == Connector.Kind.MUSCLE) {
                    bg.setColor(Theme.alpha(Theme.accent(), 0.55));
                    bg.setStroke(new BasicStroke(Theme.sf(2.2f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    bg.draw(new Line2D.Double(ax, ay, bx, by));
                } else if (connector.kind == Connector.Kind.HINGE) {
                    double px = (ax + bx) * 0.5;
                    double py = (ay + by) * 0.5;
                    double r = Theme.s(4);
                    bg.setColor(Theme.alpha(Theme.SURFACE_LO, 0.9));
                    bg.fill(new Ellipse2D.Double(px - r, py - r, r * 2, r * 2));
                    bg.setColor(Theme.alpha(Theme.accent(), 0.6));
                    bg.setStroke(new BasicStroke(Theme.sf(1.2f)));
                    bg.draw(new Ellipse2D.Double(px - r, py - r, r * 2, r * 2));
                } else {
                    bg.setColor(Theme.alpha(Theme.TEXT_DIM, 0.45));
                    bg.setStroke(new BasicStroke(Theme.sf(1.2f)));
                    bg.draw(new Line2D.Double(ax, ay, bx, by));
                }
            }
            for (Part part : blueprint.parts) {
                Path2D path = shapePath(part.createShape(), part.x, part.y, part.angle, scale, ox, oy);
                bg.setColor(Theme.mix(Theme.SURFACE_HI, Theme.accent(), 0.18));
                bg.fill(path);
                bg.setColor(Theme.alpha(Theme.accent(), 0.55));
                bg.setStroke(new BasicStroke(Theme.sf(1.3f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                bg.draw(path);
            }
        } finally {
            bg.dispose();
        }
    }

    private void paintViewOverlay(Graphics2D g) {
        Trial trial = focusTrial();
        boolean ready = run == null || (trial == null && !run.running());
        String statusKey = run == null ? "lab.status.ready"
                : run.running() ? "lab.status.running"
                : (run.generation() == 0 && run.evaluated() == 0) ? "lab.status.ready"
                : "lab.status.paused";
        Color statusColor = run == null ? Theme.TEXT_FAINT
                : run.running() ? Theme.accent() : Theme.WARN;

        double ox = view.x() + Theme.s(14);
        double oy = view.y() + Theme.s(14);
        String goalText = Lang.t(goal.labelKey());
        Font pillFont = Theme.uiMedium(9.5f);
        double gw = PaintUtil.textWidth(g, goalText, pillFont) + Theme.s(26);
        PaintUtil.fillRound(g, ox, oy, gw, Theme.s(26), Theme.s(13), Theme.alpha(Theme.accent(), 0.12));
        PaintUtil.strokeRound(g, ox, oy, gw, Theme.s(26), Theme.s(13),
                Theme.alpha(Theme.accent(), 0.34), 1);
        PaintUtil.centerText(g, goalText, ox + gw / 2, oy + Theme.s(13), pillFont, Theme.accent());

        g.setColor(statusColor);
        g.fill(new Ellipse2D.Double(ox + Theme.s(2), oy + Theme.s(38), Theme.s(5), Theme.s(5)));
        PaintUtil.text(g, Lang.t(statusKey), ox + Theme.s(13), oy + Theme.s(43),
                Theme.uiMedium(9f), statusColor);

        if (run != null) {
            int index = focusIndex();
            String line = autoFocus
                    ? Lang.t("lab.view.focus.best", run.generation() + 1,
                    index + 1, run.populationSize())
                    : Lang.t("lab.view.focus.manual", run.generation() + 1,
                    index + 1, run.populationSize());
            PaintUtil.text(g, line, ox, oy + Theme.s(62), Theme.mono(9f),
                    Theme.alpha(Theme.TEXT_FAINT, 0.9));
        }

        double cardW = Theme.s(190);
        double cardH = Theme.s(104);
        double cardX = view.right() - Theme.s(14) - cardW;
        double cardY = view.y() + Theme.s(14);
        PaintUtil.fillRound(g, cardX, cardY, cardW, cardH, Theme.s(12),
                Theme.alpha(Theme.SURFACE_LO, 0.82));
        PaintUtil.strokeRound(g, cardX, cardY, cardW, cardH, Theme.s(12), Theme.LINE, 1);
        String rank = run == null || trial == null ? "—"
                : Lang.t("lab.rank.value", run.rankOf(focusIndex()), run.populationSize());
        String[][] rows = {
                {Lang.t("lab.view.distance"), trial == null ? "—"
                        : String.format(Locale.ROOT, "%.2f %s", trial.distance(), Lang.t("lab.unit.m"))},
                {Lang.t("lab.view.time"), trial == null ? "—"
                        : String.format(Locale.ROOT, "%.1f / %.0f %s", trial.time(),
                        trial.duration(), Lang.t("lab.unit.s"))},
                {Lang.t("lab.view.fitness"), trial == null ? "—"
                        : String.format(Locale.ROOT, "%.2f", trial.fitness())},
                {Lang.t("lab.view.rank"), rank}
        };
        double rowY = cardY + Theme.s(20);
        for (String[] row : rows) {
            PaintUtil.text(g, row[0], cardX + Theme.s(12), rowY, Theme.uiMedium(8.5f), Theme.TEXT_FAINT);
            PaintUtil.textRight(g, row[1], cardX + cardW - Theme.s(12), rowY, Theme.mono(10.5f), Theme.TEXT);
            rowY += Theme.s(21);
        }

        double bx = view.x() + Theme.s(16);
        double by = view.bottom() - Theme.s(20);
        double bw = view.w() - Theme.s(32);
        PaintUtil.fillRound(g, bx, by, bw, Theme.s(4), Theme.s(2), Theme.alpha(Theme.TEXT, 0.08));
        double progress = run == null ? 0 : run.progress();
        if (progress > 0) {
            PaintUtil.fillRoundGradient(g, bx, by, Math.max(Theme.s(4), bw * progress), Theme.s(4),
                    Theme.s(2), Theme.accentBright(), Theme.accent());
        }

        boolean showToast = compactPanel && noticeTime > 0 && !notice.isBlank();
        if (ready && !showToast) {
            String hint = Lang.t("lab.view.startHint");
            Font font = Theme.ui(12f);
            double tw = PaintUtil.textWidth(g, hint, font);
            double total = tw + Theme.s(24);
            double hx = view.cx() - total / 2;
            double hy = view.bottom() - Theme.s(58);
            double pillW = total + Theme.s(20);
            double pillH = Theme.s(26);
            double pillX = hx - Theme.s(10);
            double pillY = hy - Theme.s(16);
            PaintUtil.fillRound(g, pillX, pillY, pillW, pillH, pillH / 2,
                    Theme.alpha(Theme.SURFACE_LO, 0.88));
            PaintUtil.strokeRound(g, pillX, pillY, pillW, pillH, pillH / 2, Theme.LINE, 1);
            Icons.draw(g, Icons.Id.PLAY, hx, hy - Theme.s(7), Theme.s(14), Theme.accent(), 1.8);
            PaintUtil.text(g, hint, hx + Theme.s(22), hy, font, Theme.TEXT_DIM);
        }

        if (showToast) {
            Font font = Theme.uiMedium(11f);
            String text = PaintUtil.ellipsize(g, notice, font, view.w() - Theme.s(80));
            double tw = PaintUtil.textWidth(g, text, font);
            double pillW = tw + Theme.s(30);
            double pillH = Theme.s(30);
            double pillX = view.cx() - pillW / 2;
            double pillY = view.bottom() - Theme.s(74);
            PaintUtil.fillRound(g, pillX, pillY, pillW, pillH, pillH / 2,
                    Theme.alpha(Theme.SURFACE_LO, 0.96));
            PaintUtil.strokeRound(g, pillX, pillY, pillW, pillH, pillH / 2,
                    Theme.alpha(Theme.accent(), 0.35), 1);
            PaintUtil.centerText(g, text, view.cx(), pillY + pillH * 0.62, font, Theme.TEXT);
        }

        if (recordFlash > 0) {
            double alpha = Math.min(1, recordFlash / 1.2);
            String text = Lang.t("lab.view.record");
            Font font = Theme.uiBold(12f);
            double tw = PaintUtil.textWidth(g, text, font);
            double cx = view.cx();
            double cy = view.y() + Theme.s(46);
            PaintUtil.glow(g, cx, cy, Theme.s(110), Theme.alpha(Theme.accent(), 0.18 * alpha));
            PaintUtil.textCenter(g, text, cx, cy, font, Theme.alpha(Theme.accent(), alpha));
        }
    }

    // ------------------------------------------------------------------ chart

    private void paintChart(Graphics2D g) {
        if (chart == null) {
            return;
        }
        PaintUtil.card(g, chart.x(), chart.y(), chart.w(), chart.h(), Theme.s(14));
        Font caps = Theme.uiMedium(9f);
        PaintUtil.tracked(g, Lang.t("lab.chart.title"), chart.x() + Theme.s(16),
                chart.y() + Theme.s(22), caps, Theme.TEXT_FAINT, Theme.s(2.2));

        double legendX = chart.right() - Theme.s(150);
        g.setColor(Theme.accent());
        g.fill(new Ellipse2D.Double(legendX, chart.y() + Theme.s(15), Theme.s(5), Theme.s(5)));
        PaintUtil.text(g, Lang.t("lab.chart.best"), legendX + Theme.s(9), chart.y() + Theme.s(22),
                Theme.ui(9.5f), Theme.TEXT_DIM);
        g.setColor(Theme.TEXT_FAINT);
        g.fill(new Ellipse2D.Double(legendX + Theme.s(72), chart.y() + Theme.s(15),
                Theme.s(5), Theme.s(5)));
        PaintUtil.text(g, Lang.t("lab.chart.avg"), legendX + Theme.s(81), chart.y() + Theme.s(22),
                Theme.ui(9.5f), Theme.TEXT_FAINT);

        List<Double> best = run == null ? List.of() : run.historyBest();
        List<Double> average = run == null ? List.of() : run.historyAverage();
        double areaX = chart.x() + Theme.s(40);
        double areaY = chart.y() + Theme.s(34);
        double areaW = chart.w() - Theme.s(56);
        double areaH = chart.h() - Theme.s(58);
        if (areaH < 20) {
            areaH = Math.max(10, areaH);
        }

        if (best.isEmpty()) {
            PaintUtil.textCenter(g, Lang.t("lab.chart.empty"), chart.x() + chart.w() / 2,
                    chart.y() + chart.h() / 2, Theme.ui(11f), Theme.TEXT_FAINT);
            return;
        }

        int from = Math.max(0, best.size() - CHART_GENERATIONS);
        int count = best.size() - from;
        double max = 1;
        for (int i = from; i < best.size(); i++) {
            max = Math.max(max, best.get(i));
            max = Math.max(max, average.get(i));
        }
        max *= 1.12;

        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i <= 4; i++) {
            double y = areaY + areaH * i / 4.0;
            g.setColor(new Color(255, 255, 255, 7));
            g.draw(new Line2D.Double(areaX, y, areaX + areaW, y));
            double value = max * (4 - i) / 4.0;
            PaintUtil.textRight(g, String.format(Locale.ROOT, "%.1f", value), areaX - Theme.s(6),
                    y + Theme.s(3), Theme.mono(8f), Theme.alpha(Theme.TEXT_FAINT, 0.75));
        }

        Path2D bestPath = new Path2D.Double();
        Path2D area = new Path2D.Double();
        Path2D avgPath = new Path2D.Double();
        for (int i = 0; i < count; i++) {
            double x = count == 1 ? areaX + areaW / 2 : areaX + areaW * i / (count - 1.0);
            double by = areaY + areaH - areaH * best.get(from + i) / max;
            double ay = areaY + areaH - areaH * average.get(from + i) / max;
            if (i == 0) {
                bestPath.moveTo(x, by);
                area.moveTo(x, areaY + areaH);
                area.lineTo(x, by);
                avgPath.moveTo(x, ay);
            } else {
                bestPath.lineTo(x, by);
                area.lineTo(x, by);
                avgPath.lineTo(x, ay);
            }
        }
        area.lineTo(areaX + areaW, areaY + areaH);
        area.closePath();
        if (count > 1) {
            g.setPaint(new GradientPaint(0, (float) areaY, Theme.alpha(Theme.accent(), 0.22),
                    0, (float) (areaY + areaH), Theme.alpha(Theme.accent(), 0.0)));
            g.fill(area);
        }

        g.setColor(Theme.alpha(Theme.TEXT_FAINT, 0.8));
        g.setStroke(new BasicStroke(Theme.sf(1.2f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(avgPath);

        g.setColor(Theme.accent());
        g.setStroke(new BasicStroke(Theme.sf(2f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(bestPath);

        double lastX = count == 1 ? areaX + areaW / 2 : areaX + areaW;
        double lastY = areaY + areaH - areaH * best.get(best.size() - 1) / max;
        g.setColor(Theme.accentBright());
        g.fill(new Ellipse2D.Double(lastX - Theme.s(3), lastY - Theme.s(3),
                Theme.s(6), Theme.s(6)));

        PaintUtil.textRight(g, Lang.t("lab.chart.generations"), areaX + areaW, chart.bottom() - Theme.s(9),
                Theme.ui(8.5f), Theme.alpha(Theme.TEXT_FAINT, 0.7));
        PaintUtil.text(g, Integer.toString(from + 1), areaX, chart.bottom() - Theme.s(9),
                Theme.mono(8f), Theme.alpha(Theme.TEXT_FAINT, 0.7));
    }

    // ------------------------------------------------------------------ panel

    private void paintPanel(Graphics2D g) {
        if (panel == null) {
            return;
        }
        PaintUtil.shadow(g, panel.x(), panel.y(), panel.w(), panel.h(), Theme.s(16), 1.0);
        PaintUtil.fillRoundGradient(g, panel.x(), panel.y(), panel.w(), panel.h(), Theme.s(16),
                Theme.alpha(Theme.SURFACE, 0.98), Theme.alpha(Theme.SURFACE_LO, 0.98));
        PaintUtil.strokeRound(g, panel.x(), panel.y(), panel.w(), panel.h(), Theme.s(16), Theme.LINE, 1);

        double px = panel.x() + Theme.s(20);
        double pw = panel.w() - Theme.s(40);
        double top = panel.y() + Theme.s(22);

        Font caps = Theme.uiMedium(9f);
        PaintUtil.tracked(g, Lang.t("lab.training"), px, top + Theme.s(8), caps,
                Theme.TEXT_FAINT, Theme.s(2.2));

        String statusKey = run == null ? "lab.status.ready"
                : run.running() ? "lab.status.running"
                : (run.generation() == 0 && run.evaluated() == 0) ? "lab.status.ready"
                : "lab.status.paused";
        Color statusColor = run == null ? Theme.TEXT_FAINT
                : run.running() ? Theme.accent() : Theme.WARN;
        Font statusFont = Theme.uiMedium(8.5f);
        String status = Lang.t(statusKey);
        double sw = PaintUtil.textWidth(g, status, statusFont);
        double sx = panel.right() - Theme.s(20) - sw;
        g.setColor(statusColor);
        g.fill(new Ellipse2D.Double(sx - Theme.s(10), top + Theme.s(2.5), Theme.s(5), Theme.s(5)));
        PaintUtil.text(g, status, sx, top + Theme.s(8), statusFont, statusColor);

        String creatureName = choices.isEmpty() ? "—" : choices.get(choiceIndex).name();
        double summaryY = top + Theme.s(106);
        String summary = PaintUtil.ellipsize(g,
                Lang.t("lab.settings.summary", creatureName, Lang.t(goal.labelKey())),
                Theme.uiMedium(10f), pw);
        PaintUtil.text(g, summary, px, summaryY, Theme.uiMedium(10f), Theme.TEXT);
        String details = Lang.t("lab.settings.details", settings.population, settings.hidden,
                Math.round(settings.mutationRate * 100), Math.round(settings.trialSeconds));
        PaintUtil.text(g, PaintUtil.ellipsize(g, details, Theme.ui(8.5f), pw),
                px, summaryY + Theme.s(17), Theme.ui(8.5f), Theme.TEXT_FAINT);

        double speedY = summaryY + Theme.s(46);
        PaintUtil.text(g, Lang.t("lab.speed"), px, speedY - Theme.s(6),
                Theme.ui(10.5f), Theme.TEXT_DIM);

        double buttonsY = speedY + Theme.s(40);
        double statsTop = buttonsY + Theme.s(64);
        double noteY = network != null ? network.y() - Theme.s(10) : panel.bottom() - Theme.s(14);
        boolean compactStats = statsTop + Theme.s(52) > noteY - Theme.s(6);
        compactPanel = compactStats;

        if (run != null) {
            String[][] cells = {
                    {Lang.t("lab.stat.generation"), Integer.toString(run.generation() + 1)},
                    {Lang.t("lab.stat.best"), fmt(liveBest())},
                    {Lang.t("lab.stat.focus"), (focusIndex() + 1) + " / " + run.populationSize()},
                    {Lang.t("lab.stat.record"), fmt(run.bestEverFitness())}
            };
            if (compactStats) {
                Font labelFont = Theme.uiMedium(7f);
                Font valueFont = Theme.mono(11f);
                double cellW = pw / 4.0;
                for (int i = 0; i < cells.length; i++) {
                    double cx = px + i * cellW;
                    PaintUtil.tracked(g, cells[i][0], cx, statsTop, labelFont,
                            Theme.alpha(Theme.TEXT_FAINT, 0.85), Theme.s(1.1));
                    PaintUtil.text(g, cells[i][1], cx, statsTop + Theme.s(14), valueFont, Theme.TEXT);
                }
            } else {
                Font labelFont = Theme.uiMedium(8f);
                Font valueFont = Theme.mono(14f);
                for (int i = 0; i < cells.length; i++) {
                    double cx = px + (i % 2) * pw * 0.5;
                    double cy = statsTop + (i / 2) * Theme.s(36);
                    PaintUtil.tracked(g, cells[i][0], cx, cy, labelFont,
                            Theme.alpha(Theme.TEXT_FAINT, 0.85), Theme.s(1.4));
                    PaintUtil.text(g, cells[i][1], cx, cy + Theme.s(16), valueFont, Theme.TEXT);
                }
            }
        }

        if (!compactStats) {
            String note = noticeTime > 0 && !notice.isBlank() ? notice : Lang.t("lab.progress.auto");
            Font noteFont = Theme.ui(9.5f);
            PaintUtil.drawWrapped(g, note, px, noteY, pw, noteFont,
                    Theme.alpha(Theme.TEXT_FAINT, 0.9), Theme.s(13), 2);
        }

        if (network != null) {
            paintNetwork(g, network);
        }
    }

    private double liveBest() {
        if (run == null) {
            return 0;
        }
        if (run.trials().isEmpty()) {
            return run.lastBest();
        }
        double best = 0;
        for (Trial trial : run.trials()) {
            best = Math.max(best, trial.fitness());
        }
        return best;
    }

    // ------------------------------------------------------------------ modal

    @Override
    protected void paintOverlay(Graphics2D g, int w, int h) {
        if (!modalOpen() || modalCard == null) {
            return;
        }
        g.setColor(new Color(4, 8, 10, 168));
        g.fillRect(0, 0, w, h);

        PaintUtil.shadow(g, modalCard.x(), modalCard.y(), modalCard.w(), modalCard.h(), Theme.s(24), 1.2);
        PaintUtil.fillRoundGradient(g, modalCard.x(), modalCard.y(), modalCard.w(), modalCard.h(),
                Theme.s(18), Theme.alpha(Theme.SURFACE, 0.99), Theme.alpha(Theme.SURFACE_LO, 0.99));
        PaintUtil.strokeRound(g, modalCard.x(), modalCard.y(), modalCard.w(), modalCard.h(),
                Theme.s(18), Theme.LINE, 1);

        if (settingsOpen) {
            paintSettingsModal(g);
        } else if (individualsOpen) {
            paintIndividualsModal(g);
        }
        for (Widget widget : modalWidgets) {
            if (widget.visible) {
                widget.paint(g);
            }
        }
    }

    private void paintSettingsModal(Graphics2D g) {
        double mx = modalCard.x() + Theme.s(32);
        double mw = modalCard.w() - Theme.s(64);
        PaintUtil.text(g, Lang.t("lab.settings.title"), mx, modalCard.y() + Theme.s(34),
                Theme.displayBold(22f), Theme.TEXT);
        PaintUtil.text(g, Lang.t("lab.settings.subtitle"), mx, modalCard.y() + Theme.s(55),
                Theme.ui(10.5f), Theme.TEXT_DIM);

        if (previewRect == null) {
            return;
        }
        PaintUtil.text(g, Lang.t("lab.creature"), mx, previewRect.y() - Theme.s(10),
                Theme.ui(10.5f), Theme.TEXT_DIM);
        paintCreaturePreview(g);

        double hintY = previewRect.bottom() + Theme.s(17);
        PaintUtil.text(g, Lang.t("lab.settings.creatureHint"), mx, hintY,
                Theme.ui(9f), Theme.alpha(Theme.TEXT_FAINT, 0.9));

        double goalLabelY = previewRect.bottom() + Theme.s(40);
        PaintUtil.text(g, Lang.t("lab.goal"), mx, goalLabelY, Theme.ui(10.5f), Theme.TEXT_DIM);

        double slidersTop = goalLabelY + Theme.s(60);
        paintSliderLabel(g, mx, mw, slidersTop, Lang.t("lab.population"),
                Integer.toString(settings.population));
        paintSliderLabel(g, mx, mw, slidersTop + Theme.s(44), Lang.t("lab.hidden"),
                Integer.toString(settings.hidden));
        paintSliderLabel(g, mx, mw, slidersTop + Theme.s(88), Lang.t("lab.mutation"),
                Math.round(settings.mutationRate * 100) + "%");
        paintSliderLabel(g, mx, mw, slidersTop + Theme.s(132), Lang.t("lab.trial"),
                String.format(Locale.ROOT, "%.0f %s", settings.trialSeconds, Lang.t("lab.unit.s")));

        g.setColor(Theme.alpha(Theme.LINE, 0.8));
        g.setStroke(new BasicStroke(1f));
        g.draw(new Line2D.Double(mx, modalCard.bottom() - Theme.s(66),
                modalCard.right() - Theme.s(32), modalCard.bottom() - Theme.s(66)));
    }

    private void paintCreaturePreview(Graphics2D g) {
        PaintUtil.fillRound(g, previewRect.x(), previewRect.y(), previewRect.w(), previewRect.h(),
                Theme.s(12), Theme.alpha(Theme.BG, 0.55));
        PaintUtil.strokeRound(g, previewRect.x(), previewRect.y(), previewRect.w(), previewRect.h(),
                Theme.s(12), Theme.LINE, 1);

        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(255, 255, 255, 5));
        double step = Theme.s(22);
        for (double x = previewRect.x() + step; x < previewRect.right(); x += step) {
            g.draw(new Line2D.Double(x, previewRect.y() + 1, x, previewRect.bottom() - 1));
        }
        for (double y = previewRect.y() + step; y < previewRect.bottom(); y += step) {
            g.draw(new Line2D.Double(previewRect.x() + 1, y, previewRect.right() - 1, y));
        }

        if (current != null && !current.parts.isEmpty()) {
            double[] b = current.bounds();
            double bw = Math.max(0.25, b[2] - b[0]);
            double bh = Math.max(0.25, b[3] - b[1]);
            double areaW = previewRect.w() - Theme.s(112);
            double areaH = previewRect.h() - Theme.s(58);
            double scale = Math.min(areaW / bw, areaH / bh) * 0.92;
            double ox = previewRect.cx() - (b[0] + b[2]) * 0.5 * scale;
            double oy = previewRect.y() + Theme.s(16) + areaH * 0.5 + Theme.s(6)
                    + (b[1] + b[3]) * 0.5 * scale;
            paintBlueprintMapped(g, current, ox, oy, scale, 1.0);
        }

        double stripH = Theme.s(26);
        double stripY = previewRect.bottom() - stripH - Theme.s(7);
        PaintUtil.fillRound(g, previewRect.x() + Theme.s(8), stripY,
                previewRect.w() - Theme.s(16), stripH, Theme.s(8),
                Theme.alpha(Theme.SURFACE_LO, 0.92));
        String name = choices.isEmpty() ? "—" : choices.get(choiceIndex).name();
        PaintUtil.centerText(g, PaintUtil.ellipsize(g, name, Theme.uiMedium(11.5f),
                        previewRect.w() - Theme.s(120)),
                previewRect.cx(), stripY + stripH * 0.62, Theme.uiMedium(11.5f), Theme.TEXT);
        PaintUtil.textRight(g, (choiceIndex + 1) + " / " + Math.max(1, choices.size()),
                previewRect.right() - Theme.s(12), previewRect.y() + Theme.s(16),
                Theme.mono(8.5f), Theme.alpha(Theme.TEXT_FAINT, 0.9));
    }

    private void paintSliderLabel(Graphics2D g, double x, double w, double y,
                                  String label, String value) {
        PaintUtil.text(g, label, x, y + Theme.s(4), Theme.ui(10.5f), Theme.TEXT_DIM);
        PaintUtil.textRight(g, value, x + w, y + Theme.s(4), Theme.mono(11f), Theme.TEXT);
    }

    private void paintIndividualsModal(Graphics2D g) {
        double mx = modalCard.x() + Theme.s(28);
        PaintUtil.text(g, Lang.t("lab.individuals.title"), mx, modalCard.y() + Theme.s(34),
                Theme.displayBold(22f), Theme.TEXT);
        PaintUtil.text(g, Lang.t("lab.individuals.subtitle", run == null ? 1 : run.generation() + 1),
                mx, modalCard.y() + Theme.s(56), Theme.ui(10f), Theme.TEXT_DIM);

        double ghostLabelY = modalCard.y() + Theme.s(124);
        PaintUtil.text(g, Lang.t("lab.ghost"), mx, ghostLabelY, Theme.ui(10.5f), Theme.TEXT_DIM);
        PaintUtil.textRight(g, Math.round((1.0 - ghostOpacity()) * 100) + "%",
                modalCard.right() - Theme.s(28), ghostLabelY, Theme.mono(11f), Theme.TEXT);

        int count = populationCount();
        int start = individualPage * pageSize();
        int end = Math.min(count, start + pageSize());
        double footerY = modalCard.bottom() - Theme.s(48);
        if (run == null || run.trials().isEmpty()) {
            PaintUtil.textCenter(g, Lang.t("lab.individuals.empty"), modalCard.cx(),
                    modalCard.y() + Theme.s(320), Theme.ui(11f), Theme.TEXT_FAINT);
        } else {
            String page = Lang.t("lab.individuals.page", count == 0 ? 0 : start + 1, end, count);
            PaintUtil.text(g, page, mx + Theme.s(82), footerY + Theme.s(22),
                    Theme.mono(9f), Theme.alpha(Theme.TEXT_FAINT, 0.9));
        }
    }

    private void paintNetwork(Graphics2D g, Rect card) {
        PaintUtil.fillRound(g, card.x(), card.y(), card.w(), card.h(), Theme.s(12),
                Theme.alpha(Theme.SURFACE_LO, 0.85));
        PaintUtil.strokeRound(g, card.x(), card.y(), card.w(), card.h(), Theme.s(12), Theme.LINE, 1);

        Font caps = Theme.uiMedium(8.5f);
        PaintUtil.tracked(g, Lang.t("lab.net.title"), card.x() + Theme.s(12), card.y() + Theme.s(18),
                caps, Theme.TEXT_FAINT, Theme.s(2.0));

        Genome genome = focusGenome();
        Trial focus = focusTrial();
        Brain brain = focus == null ? null : focus.brain();
        if (genome == null) {
            PaintUtil.textCenter(g, "—", card.cx(), card.cy(), Theme.ui(12f), Theme.TEXT_FAINT);
            return;
        }
        int[] layers = genome.layers;
        StringBuilder shape = new StringBuilder();
        for (int i = 0; i < layers.length; i++) {
            if (i > 0) {
                shape.append(" → ");
            }
            shape.append(layers[i]);
        }
        PaintUtil.textRight(g, shape.toString(), card.right() - Theme.s(12), card.y() + Theme.s(18),
                Theme.mono(8.5f), Theme.alpha(Theme.TEXT_FAINT, 0.9));

        double top = card.y() + Theme.s(32);
        double bottom = card.bottom() - Theme.s(22);
        double height = bottom - top;
        int inputTotal = layers[0];
        int inputCount = Math.min(10, inputTotal);
        int hiddenTotal = layers.length > 2 ? layers[1] : 0;
        int hiddenCount = Math.min(12, hiddenTotal);
        int outputTotal = layers[layers.length - 1];
        int outputCount = Math.min(8, outputTotal);

        double inX = card.x() + Theme.s(20);
        double outX = card.right() - Theme.s(20);
        double midX = card.cx();
        double[] inY = spread(top, bottom, inputCount);
        double[] hiddenY = spread(top, bottom, hiddenCount);
        double[] outY = spread(top, bottom, outputCount);

        int lastHiddenLayer = layers.length - 2;
        int hiddenLayer = layers.length > 2 ? 1 : 0;
        for (int j = 0; j < hiddenCount; j++) {
            int actualJ = hiddenTotal == 0 ? 0 : (int) Math.round(j * (hiddenTotal - 1.0)
                    / Math.max(1, hiddenCount - 1));
            for (int i = 0; i < inputCount; i++) {
                int actualI = (int) Math.round(i * (inputTotal - 1.0) / Math.max(1, inputCount - 1));
                double w = genomeWeight(genome, 1, actualJ, actualI);
                drawEdge(g, inX, inY[i], midX, hiddenY[j], w);
            }
        }
        if (hiddenCount > 0) {
            int outLayer = layers.length - 1;
            for (int k = 0; k < outputCount; k++) {
                int actualK = (int) Math.round(k * (outputTotal - 1.0) / Math.max(1, outputCount - 1));
                for (int j = 0; j < hiddenCount; j++) {
                    int actualJ = (int) Math.round(j * (hiddenTotal - 1.0) / Math.max(1, hiddenCount - 1));
                    double w = genomeWeight(genome, outLayer, actualK, actualJ);
                    drawEdge(g, midX, hiddenY[j], outX, outY[k], w);
                }
            }
        } else {
            int outLayer = layers.length - 1;
            for (int k = 0; k < outputCount; k++) {
                int actualK = (int) Math.round(k * (outputTotal - 1.0) / Math.max(1, outputCount - 1));
                for (int i = 0; i < inputCount; i++) {
                    int actualI = (int) Math.round(i * (inputTotal - 1.0) / Math.max(1, inputCount - 1));
                    double w = genomeWeight(genome, outLayer, actualK, actualI);
                    drawEdge(g, inX, inY[i], outX, outY[k], w);
                }
            }
        }

        for (int i = 0; i < inputCount; i++) {
            int actualI = (int) Math.round(i * (inputTotal - 1.0) / Math.max(1, inputCount - 1));
            drawNode(g, inX, inY[i], brain == null ? 0 : brain.activation(0, actualI));
        }
        for (int j = 0; j < hiddenCount; j++) {
            int actualJ = (int) Math.round(j * (hiddenTotal - 1.0) / Math.max(1, hiddenCount - 1));
            drawNode(g, midX, hiddenY[j], brain == null ? 0 : brain.activation(1, actualJ));
        }
        for (int k = 0; k < outputCount; k++) {
            int actualK = (int) Math.round(k * (outputTotal - 1.0) / Math.max(1, outputCount - 1));
            drawNode(g, outX, outY[k], brain == null ? 0
                    : brain.activation(layers.length - 1, actualK));
        }

        Font label = Theme.uiMedium(7.5f);
        PaintUtil.textCenter(g, Lang.t("lab.net.inputs"), inX, card.bottom() - Theme.s(8),
                label, Theme.alpha(Theme.TEXT_FAINT, 0.8));
        if (hiddenCount > 0) {
            PaintUtil.textCenter(g, Lang.t("lab.net.hidden"), midX, card.bottom() - Theme.s(8),
                    label, Theme.alpha(Theme.TEXT_FAINT, 0.8));
        }
        PaintUtil.textCenter(g, Lang.t("lab.net.outputs"), outX, card.bottom() - Theme.s(8),
                label, Theme.alpha(Theme.TEXT_FAINT, 0.8));
    }

    private double[] spread(double top, double bottom, int count) {
        double[] result = new double[Math.max(1, count)];
        if (count <= 0) {
            result[0] = (top + bottom) / 2;
            return result;
        }
        if (count == 1) {
            result[0] = (top + bottom) / 2;
            return result;
        }
        double gap = Math.min(Theme.s(13), (bottom - top) / (count - 1));
        double total = gap * (count - 1);
        double start = (top + bottom) / 2 - total / 2;
        for (int i = 0; i < count; i++) {
            result[i] = start + gap * i;
        }
        return result;
    }

    private double genomeWeight(Genome genome, int layer, int neuron, int input) {
        if (genome.layers == null || layer < 1 || layer >= genome.layers.length) {
            return 0;
        }
        int prev = genome.layers[layer - 1];
        if (neuron < 0 || neuron >= genome.layers[layer] || input < 0 || input >= prev) {
            return 0;
        }
        int offset = 0;
        for (int l = 1; l < layer; l++) {
            offset += genome.layers[l - 1] * genome.layers[l];
        }
        int index = offset + neuron * prev + input;
        return index >= 0 && index < genome.weights.length ? genome.weights[index] : 0;
    }

    private void drawEdge(Graphics2D g, double x1, double y1, double x2, double y2, double weight) {
        double strength = Math.min(1, Math.abs(weight) / 1.6);
        if (strength < 0.03) {
            return;
        }
        Color color = weight >= 0 ? Theme.accent() : Theme.DANGER;
        g.setColor(Theme.alpha(color, 0.04 + 0.22 * strength));
        g.setStroke(new BasicStroke(Theme.sf(0.7f + strength)));
        g.draw(new Line2D.Double(x1, y1, x2, y2));
    }

    private void drawNode(Graphics2D g, double x, double y, double activation) {
        double value = Ease.clamp(activation, -1, 1);
        Color color = value >= 0 ? Theme.accent() : Theme.DANGER;
        double radius = Theme.s(3.4);
        g.setColor(Theme.mix(Theme.SURFACE_HI, color, 0.12 + 0.65 * Math.abs(value)));
        g.fill(new Ellipse2D.Double(x - radius, y - radius, radius * 2, radius * 2));
        g.setColor(Theme.alpha(color, 0.55));
        g.setStroke(new BasicStroke(Theme.sf(0.9f)));
        g.draw(new Ellipse2D.Double(x - radius, y - radius, radius * 2, radius * 2));
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    // ------------------------------------------------------------------ input

    private Widget findModalWidget(double x, double y) {
        for (int i = modalWidgets.size() - 1; i >= 0; i--) {
            Widget widget = modalWidgets.get(i);
            if (widget.visible && widget.hit(x, y)) {
                return widget;
            }
        }
        return null;
    }

    @Override
    public void onMouseMoved(double x, double y) {
        ensureLayout();
        if (modalOpen()) {
            Widget over = findModalWidget(x, y);
            if (over != modalHovered) {
                if (modalHovered != null) {
                    modalHovered.hovered = false;
                    modalHovered.onHoverChanged(false);
                }
                modalHovered = over;
                if (modalHovered != null) {
                    modalHovered.hovered = true;
                    modalHovered.onHoverChanged(true);
                }
            }
            return;
        }
        super.onMouseMoved(x, y);
    }

    @Override
    public void onMousePressed(double x, double y) {
        ensureLayout();
        if (modalOpen()) {
            if (modalCard != null && !modalCard.contains(x, y)) {
                closeModal();
                return;
            }
            Widget target = findModalWidget(x, y);
            if (target != null) {
                modalPressed = target;
                target.pressed = true;
                target.onPress(x, y);
            }
            return;
        }
        super.onMousePressed(x, y);
    }

    @Override
    public void onMouseDragged(double x, double y) {
        if (modalOpen()) {
            if (modalPressed != null) {
                modalPressed.onDrag(x, y);
            }
            return;
        }
        super.onMouseDragged(x, y);
    }

    @Override
    public void onMouseReleased(double x, double y) {
        if (modalOpen()) {
            if (modalPressed == null) {
                return;
            }
            Widget released = modalPressed;
            modalPressed = null;
            boolean inside = released.hit(x, y);
            released.pressed = false;
            released.onRelease();
            if (inside) {
                released.onClick();
            }
            return;
        }
        super.onMouseReleased(x, y);
    }

    @Override
    public void onMouseWheel(double delta) {
        if (individualsOpen && modalCard != null) {
            int count = populationCount();
            int pages = pageCount(count);
            int next = Ease.clamp(individualPage + (delta > 0 ? 1 : -1), 0, pages - 1);
            if (next != individualPage) {
                individualPage = next;
                invalidateLayout();
            }
            return;
        }
        if (settingsOpen) {
            return;
        }
        super.onMouseWheel(delta);
    }

    @Override
    public java.awt.Cursor cursorAt(double x, double y) {
        ensureLayout();
        if (modalOpen()) {
            Widget widget = findModalWidget(x, y);
            return widget == null ? java.awt.Cursor.getDefaultCursor() : widget.cursor();
        }
        return super.cursorAt(x, y);
    }

    @Override
    public void onKeyPressed(int keyCode, boolean ctrl, boolean shift) {
        if (modalOpen()) {
            return;
        }
        switch (keyCode) {
            case java.awt.event.KeyEvent.VK_SPACE -> startPause();
            case java.awt.event.KeyEvent.VK_R -> resetRun();
            default -> {
            }
        }
    }
}
