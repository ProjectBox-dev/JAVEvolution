package javevolution.screens;

import javevolution.app.App;
import javevolution.app.DataPaths;
import javevolution.app.Settings;
import javevolution.app.WidgetScreen;
import javevolution.ui.Backdrop;
import javevolution.ui.Btn;
import javevolution.ui.FontRegistry;
import javevolution.ui.Icons;
import javevolution.ui.IconBtn;
import javevolution.ui.Lang;
import javevolution.ui.PaintUtil;
import javevolution.ui.Segmented;
import javevolution.ui.Slider;
import javevolution.ui.Theme;
import javevolution.util.Ease;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

/** Settings screen: language, UI scale, accent, storage, fonts and about. */
public final class SettingsScreen extends WidgetScreen {
    private record Rect(double x, double y, double w, double h) {
        double bottom() {
            return y + h;
        }

        boolean contains(double px, double py) {
            return px >= x && px <= x + w && py >= y && py <= y + h;
        }
    }

    private final Backdrop backdrop = new Backdrop();
    private Rect interfaceCard;
    private Rect storageCard;
    private Rect fontsCard;
    private Rect aboutCard;
    private Rect githubLink;
    private boolean githubHover;
    private int pad;
    private int headerBottom;
    private double scroll;
    private double maxScroll;
    private Slider scaleSlider;

    public SettingsScreen(App app) {
        super(app);
    }

    @Override
    public String titleKey() {
        return "screen.settings";
    }

    @Override
    public void update(double dt) {
        backdrop.update(dt);
        super.update(dt);
    }

    private void computeCards(int w) {
        pad = Theme.s(48);
        double gap = Theme.s(16);
        double cardW = (w - pad * 2.0 - gap) / 2.0;
        double y0 = headerBottom - scroll;
        interfaceCard = new Rect(pad, y0, cardW, Theme.s(296));
        storageCard = new Rect(pad, interfaceCard.bottom() + gap, cardW, Theme.s(206));
        fontsCard = new Rect(pad + cardW + gap, y0, cardW, Theme.s(268));
        aboutCard = new Rect(pad + cardW + gap, fontsCard.bottom() + gap, cardW, Theme.s(296));
        githubLink = new Rect(aboutCard.x() + Theme.s(24), aboutCard.y() + Theme.s(111),
                aboutCard.w() - Theme.s(48), Theme.s(24));

        double contentBottom = Math.max(storageCard.bottom(), aboutCard.bottom());
        double total = contentBottom + scroll + pad;
        maxScroll = Math.max(0, total - vh);
        scroll = Ease.clamp(scroll, 0, maxScroll);
    }

    @Override
    protected void onLayout(int w, int h) {
        headerBottom = Theme.s(160);
        computeCards(w);
        widgetClip = new java.awt.Rectangle(0, headerBottom - Theme.s(6), w,
                Math.max(0, h - headerBottom + Theme.s(6)));
        rebuild(w);
    }

    private void rebuild(int w) {
        widgets.clear();

        IconBtn back = new IconBtn(Icons.Id.BACK, app::showMenu);
        back.place(pad, Theme.s(24), Theme.s(38));
        pinnedWidgets.add(back);

        double ix = interfaceCard.x() + Theme.s(24);
        double iw = interfaceCard.w() - Theme.s(48);

        Segmented language = new Segmented(
                List.of(new Segmented.Option("ru", "RU"), new Segmented.Option("en", "EN")),
                Lang.code(),
                code -> {
                    app.setLanguage(code);
                    app.toast(Lang.t("toast.lang"));
                });
        language.place(ix, interfaceCard.y() + Theme.s(78), iw * 0.55, Theme.s(34));
        widgets.add(language);

        double scale = app.settings().uiScale;
        scaleSlider = new Slider((scale - 0.8) / 0.55, v -> {
            double value = 0.8 + v * 0.55;
            app.previewUiScale(value);
        });
        scaleSlider.commit(() -> app.applyUiScale(app.settings().uiScale));
        scaleSlider.place(ix, interfaceCard.y() + Theme.s(158), iw, Theme.s(26));
        widgets.add(scaleSlider);

        List<Segmented.Option> accentOptions = new ArrayList<>();
        for (Theme.Accent accent : Theme.accents()) {
            accentOptions.add(new Segmented.Option(accent.id(), accent.nameKey(), accent.color()));
        }
        Segmented accent = new Segmented(accentOptions, Theme.accentId(), app::setAccent);
        accent.place(ix, interfaceCard.y() + Theme.s(224), iw, Theme.s(38));
        widgets.add(accent);

        double fx = fontsCard.x() + Theme.s(24);
        double fw = fontsCard.w() - Theme.s(48);
        Segmented fontMode = new Segmented(
                List.of(new Segmented.Option("bundled", "settings.fonts.bundled"),
                        new Segmented.Option("system", "settings.fonts.system")),
                app.settings().systemFont ? "system" : "bundled",
                mode -> {
                    app.setSystemFont("system".equals(mode));
                    app.toast(Lang.t("toast.fontChanged"));
                });
        fontMode.place(fx, fontsCard.y() + Theme.s(76), fw, Theme.s(36));
        widgets.add(fontMode);

        double sx = storageCard.x() + Theme.s(24);
        double sw = storageCard.w() - Theme.s(48);
        Btn open = new Btn("settings.openFolder", Btn.Style.SECONDARY, app::openSaveFolder)
                .icon(Icons.Id.FOLDER);
        open.place(sx, storageCard.bottom() - Theme.s(58), sw * 0.46, Theme.s(38));
        widgets.add(open);

        Btn reset = new Btn("settings.reset", Btn.Style.DANGER, () -> {
            app.applyDefaultSettings();
            app.toast(Lang.t("settings.resetDone"));
            app.showSettings();
        }).icon(Icons.Id.RESET);
        reset.place(sx + sw * 0.54, storageCard.bottom() - Theme.s(58), sw * 0.46, Theme.s(38));
        widgets.add(reset);
    }

    @Override
    public void onMouseWheel(double delta) {
        if (maxScroll <= 0) {
            return;
        }
        scroll = Ease.clamp(scroll + delta * Theme.s(64), 0, maxScroll);
        invalidateLayout();
        ensureLayout();
    }

    private boolean overGithubLink(double x, double y) {
        return githubLink != null && y >= headerBottom && githubLink.contains(x, y);
    }

    @Override
    public void onMouseMoved(double x, double y) {
        githubHover = overGithubLink(x, y);
        super.onMouseMoved(x, y);
    }

    @Override
    public void onMousePressed(double x, double y) {
        if (overGithubLink(x, y)) {
            app.openProjectPage();
            return;
        }
        super.onMousePressed(x, y);
    }

    @Override
    public Cursor cursorAt(double x, double y) {
        if (overGithubLink(x, y)) {
            return Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
        }
        return super.cursorAt(x, y);
    }

    @Override
    protected void paintBackground(Graphics2D g, int w, int h) {
        backdrop.paint(g, w, h);

        Graphics2D content = (Graphics2D) g.create();
        try {
            double clipTop = headerBottom - Theme.s(6);
            content.clip(new java.awt.Rectangle(0, (int) clipTop, w, (int) Math.max(0, h - clipTop)));
            paintCard(content, interfaceCard, "settings.interface");
            paintCard(content, storageCard, "settings.storage");
            paintCard(content, fontsCard, "settings.fonts");
            paintCard(content, aboutCard, "settings.about");

            paintInterface(content);
            paintStorage(content);
            paintFonts(content);
            paintAbout(content);
        } finally {
            content.dispose();
        }

        // Header stays above the scrollable content.
        PaintUtil.text(g, Lang.t("settings.title"), pad + Theme.s(52), Theme.s(56),
                Theme.displayBold(30), Theme.TEXT);
        PaintUtil.text(g, Lang.t("settings.subtitle"), pad + Theme.s(52), Theme.s(80),
                Theme.ui(12.5f), Theme.TEXT_DIM);

        paintScrollbar(g, w, h);
    }

    private void paintCard(Graphics2D g, Rect r, String titleKey) {
        PaintUtil.card(g, r.x(), r.y(), r.w(), r.h(), Theme.s(16));
        PaintUtil.text(g, Lang.t(titleKey), r.x() + Theme.s(24), r.y() + Theme.s(38),
                Theme.uiBold(14), Theme.TEXT);
        g.setColor(Theme.alpha(Theme.accent(), 0.75));
        g.fill(PaintUtil.roundRect(r.x() + Theme.s(24), r.y() + Theme.s(46), Theme.s(26), Theme.s(2),
                Theme.s(1)));
    }

    private void paintInterface(Graphics2D g) {
        double x = interfaceCard.x() + Theme.s(24);
        PaintUtil.text(g, Lang.t("settings.lang"), x, interfaceCard.y() + Theme.s(58),
                Theme.ui(12.5f), Theme.TEXT_DIM);

        double scale = 0.8 + (scaleSlider == null ? 0.2 : scaleSlider.value()) * 0.55;
        PaintUtil.text(g, Lang.t("settings.scale"), x, interfaceCard.y() + Theme.s(140),
                Theme.ui(12.5f), Theme.TEXT_DIM);
        PaintUtil.textRight(g, Math.round(scale * 100) + "%", x + interfaceCard.w() - Theme.s(48),
                interfaceCard.y() + Theme.s(140), Theme.uiMedium(12.5f), Theme.TEXT);

        PaintUtil.text(g, Lang.t("settings.accent"), x, interfaceCard.y() + Theme.s(210),
                Theme.ui(12.5f), Theme.TEXT_DIM);
    }

    private void paintStorage(Graphics2D g) {
        double x = storageCard.x() + Theme.s(24);
        double width = storageCard.w() - Theme.s(48);
        PaintUtil.text(g, Lang.t("settings.storage.path"), x, storageCard.y() + Theme.s(66),
                Theme.ui(12), Theme.TEXT_DIM);
        PaintUtil.drawWrapped(g, DataPaths.displaySaveDir(), x, storageCard.y() + Theme.s(86),
                width, Theme.ui(11.5f), Theme.TEXT, Theme.s(16), 2);

        String hint = DataPaths.isFallback()
                ? Lang.t("settings.fallback", DataPaths.fallbackNote())
                : Lang.t("settings.storage.hint");
        PaintUtil.drawWrapped(g, hint, x, storageCard.y() + Theme.s(126), width,
                Theme.ui(11.5f), Theme.TEXT_FAINT, Theme.s(15), 3);
    }

    private void paintFonts(Graphics2D g) {
        double x = fontsCard.x() + Theme.s(24);
        double width = fontsCard.w() - Theme.s(48);
        List<String> families = FontRegistry.loadedFamilies();

        PaintUtil.text(g, Lang.t("settings.fonts.mode"), x, fontsCard.y() + Theme.s(64),
                Theme.ui(12.5f), Theme.TEXT_DIM);

        if (FontRegistry.usingSystemFont()) {
            PaintUtil.drawWrapped(g, Lang.t("settings.fonts.systemActive"), x, fontsCard.y() + Theme.s(136),
                    width, Theme.ui(11.5f), Theme.TEXT_FAINT, Theme.s(15), 2);
        } else if (families.isEmpty()) {
            PaintUtil.drawWrapped(g, Lang.t("settings.fonts.none"), x, fontsCard.y() + Theme.s(136),
                    width, Theme.ui(11.5f), Theme.TEXT_FAINT, Theme.s(15), 4);
            return;
        } else {
            PaintUtil.text(g, Lang.t("settings.fonts.loaded", families.size()), x, fontsCard.y() + Theme.s(136),
                    Theme.ui(11.5f), Theme.TEXT_DIM);
            PaintUtil.drawWrapped(g, String.join(" · ", families), x, fontsCard.y() + Theme.s(160),
                    width, Theme.uiMedium(12.5f), Theme.TEXT, Theme.s(18), 1);
        }

        // Live sample in the font that is actually used right now.
        PaintUtil.text(g, "Aa Бб Вв 0123 — съешь ещё", x, fontsCard.y() + Theme.s(214),
                Theme.ui(18f), Theme.alpha(Theme.TEXT_DIM, 0.9));
    }

    private void paintAbout(Graphics2D g) {
        double x = aboutCard.x() + Theme.s(24);
        double width = aboutCard.w() - Theme.s(48);
        String[][] rows = {
                {Lang.t("settings.about.version"), App.VERSION},
                {Lang.t("settings.about.author"), App.AUTHOR},
                {Lang.t("settings.about.github"), "github.com/ProjectBox-dev"},
                {Lang.t("settings.about.java"), System.getProperty("java.version", "?")},
                {Lang.t("settings.about.os"), System.getProperty("os.name", "?") + " · "
                        + System.getProperty("os.arch", "?")},
                {Lang.t("settings.about.memory"),
                        (Runtime.getRuntime().maxMemory() / (1024 * 1024)) + " MB"},
                {Lang.t("settings.about.license"), "MIT"}
        };
        double y = aboutCard.y() + Theme.s(74);
        for (int i = 0; i < rows.length; i++) {
            boolean link = i == 2;
            PaintUtil.text(g, rows[i][0], x, y, Theme.ui(11.5f), Theme.TEXT_FAINT);
            PaintUtil.textRight(g, rows[i][1], x + width, y, Theme.uiMedium(12f),
                    link ? Theme.accent() : Theme.TEXT);
            if (link) {
                double tw = PaintUtil.textWidth(g, rows[i][1], Theme.uiMedium(12f));
                g.setColor(Theme.alpha(Theme.accent(), githubHover ? 0.9 : 0.35));
                g.fill(new java.awt.geom.Rectangle2D.Double(
                        x + width - tw, y + Theme.s(3), tw, Theme.s(1)));
            }
            y += Theme.s(26);
        }
        boolean portable = !DataPaths.isFallback();
        PaintUtil.drawWrapped(g, Lang.t(portable ? "settings.portable" : "settings.fallback",
                        DataPaths.fallbackNote()),
                x, aboutCard.bottom() - Theme.s(30), width, Theme.ui(10.5f),
                portable ? Theme.alpha(Theme.accent(), 0.9) : Theme.WARN, Theme.s(14), 2);
    }

    private void paintScrollbar(Graphics2D g, int w, int h) {
        if (maxScroll <= 0) {
            return;
        }
        double trackTop = headerBottom;
        double trackH = h - headerBottom - Theme.s(16);
        double thumbH = Math.max(Theme.s(40), trackH * trackH / (trackH + maxScroll));
        double t = maxScroll <= 0 ? 0 : scroll / maxScroll;
        double thumbY = trackTop + (trackH - thumbH) * t;
        g.setColor(Theme.alpha(Color.WHITE, 0.06));
        g.fill(PaintUtil.roundRect(w - Theme.s(10), trackTop, Theme.s(4), trackH, Theme.s(2)));
        g.setColor(Theme.alpha(Theme.accent(), 0.45));
        g.fill(PaintUtil.roundRect(w - Theme.s(10), thumbY, Theme.s(4), thumbH, Theme.s(2)));
    }
}
