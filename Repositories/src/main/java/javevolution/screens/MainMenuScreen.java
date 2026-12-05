package javevolution.screens;

import javevolution.app.App;
import javevolution.app.WidgetScreen;
import javevolution.ui.Backdrop;
import javevolution.ui.Icons;
import javevolution.ui.Lang;
import javevolution.ui.MenuButton;
import javevolution.ui.PaintUtil;
import javevolution.ui.Segmented;
import javevolution.ui.Theme;

import java.awt.Graphics2D;
import java.awt.Font;
import java.awt.geom.Ellipse2D;
import java.util.List;

/** Main menu with branding and navigation tiles. */
public final class MainMenuScreen extends WidgetScreen {
    private final Backdrop backdrop = new Backdrop();

    private int pad;
    private int menuX;
    private int menuY;
    private int menuW;
    private double itemH;
    private double itemGap;
    private boolean stacked;
    private boolean compactBrand;
    private int brandX;
    private int brandTop;
    private int brandW;

    public MainMenuScreen(App app) {
        super(app);
    }

    @Override
    public String titleKey() {
        return "screen.menu";
    }

    @Override
    public void update(double dt) {
        backdrop.update(dt);
        super.update(dt);
    }

    private void computeLayout(int w, int h) {
        pad = Theme.s(56);
        itemH = Theme.s(68);
        itemGap = Theme.s(10);
        stacked = w < Theme.s(1080);
        compactBrand = stacked && h < Theme.s(760);
        if (stacked) {
            double available = h - pad * 2.0 - Theme.s(compactBrand ? 200 : 300) - itemGap * 5;
            itemH = Math.max(Theme.s(52), Math.min(itemH, available / 6));
        }
        double total = itemH * 6 + itemGap * 5;
        if (stacked) {
            menuW = Math.min(w - pad * 2, Theme.s(560));
            menuX = (w - menuW) / 2;
            menuY = (int) (h - pad - total);
            brandX = pad;
            brandTop = pad + Theme.s(6);
            brandW = w - pad * 2;
        } else {
            menuW = Math.min(Theme.s(430), (int) (w * 0.36));
            menuX = w - pad - menuW;
            menuY = (int) ((h - total) / 2 + Theme.s(8));
            brandX = pad;
            brandTop = (int) (h * 0.5 - Theme.s(172));
            brandW = menuX - pad - Theme.s(48);
        }
    }

    @Override
    protected void onLayout(int w, int h) {
        computeLayout(w, h);
        Icons.Id[] icons = {Icons.Id.EDIT, Icons.Id.PLAY, Icons.Id.DOT_GRID, Icons.Id.TROPHY,
                Icons.Id.GEAR, Icons.Id.CLOSE};
        String[] titles = {"menu.editor.title", "menu.lab.title", "menu.sandbox.title",
                "menu.hall.title", "menu.settings.title", "menu.exit.title"};
        String[] descs = {"menu.editor.desc", "menu.lab.desc", "menu.sandbox.desc",
                "menu.hall.desc", "menu.settings.desc", "menu.exit.desc"};
        Runnable[] actions = {app::showEditor, app::showLab, app::showSandbox, app::showHall,
                app::showSettings, app::exit};

        for (int i = 0; i < 6; i++) {
            boolean primary = i == 0;
            MenuButton button = new MenuButton(icons[i], titles[i], descs[i], primary, actions[i]);
            button.place(menuX, menuY + i * (itemH + itemGap), menuW, itemH);
            widgets.add(button);
        }

        Segmented language = new Segmented(
                List.of(new Segmented.Option("ru", "RU"), new Segmented.Option("en", "EN")),
                Lang.code(),
                code -> {
                    app.setLanguage(code);
                    app.toast(Lang.t("toast.lang"));
                });
        language.place(w - pad - Theme.s(116), h - pad + Theme.s(6), Theme.s(116), Theme.s(34));
        widgets.add(language);
    }

    @Override
    protected void paintBackground(Graphics2D g, int w, int h) {
        backdrop.paint(g, w, h);
        paintBrand(g, w, h);
        paintMenuCaption(g, h);
        paintFooter(g, h);
    }

    private void paintBrand(Graphics2D g, int w, int h) {
        double textScale = stacked ? 0.8 : 1.0;
        Font fJav = Theme.displayBold((float) (64 * textScale));
        Font fEvo = Theme.display((float) (64 * textScale));
        double wJav = PaintUtil.textWidth(g, "JAV", fJav);
        double wEvo = PaintUtil.textWidth(g, "Evolution", fEvo);
        double groupW = wJav + wEvo;
        double startX = stacked ? (w - groupW) / 2.0 : brandX;
        double baseline = brandTop + Theme.s(stacked ? 46 : 60);

        PaintUtil.glow(g, startX + groupW / 2.0, baseline - Theme.s(18), groupW * 0.5,
                Theme.alpha(Theme.accent(), 0.10));

        PaintUtil.text(g, "JAV", startX, baseline, fJav, Theme.TEXT);
        PaintUtil.text(g, "Evolution", startX + wJav, baseline, fEvo, Theme.accent());

        Font caps = Theme.uiMedium(11f);
        double capsY = baseline + Theme.s(24);
        java.awt.Color capsColor = Theme.mix(Theme.TEXT_DIM, Theme.TEXT, 0.28);
        double capsW = PaintUtil.tracked(g, Lang.t("app.tagline.caps"), 0, 0, caps, capsColor, Theme.s(3.4));
        PaintUtil.tracked(g, Lang.t("app.tagline.caps"), startX, capsY, caps, capsColor, Theme.s(3.4));

        g.setColor(Theme.alpha(Theme.accent(), 0.55));
        g.fill(PaintUtil.roundRect(startX, capsY + Theme.s(12), Math.min(capsW, Theme.s(56)), Theme.s(2),
                Theme.s(1)));

        Font descFont = Theme.ui((float) (13.5 * (stacked ? 0.95 : 1.0)));
        if (compactBrand) {
            return;
        }
        double descY = brandTop + Theme.s(stacked ? 166 : 134);
        double descWidth = stacked ? Math.min(brandW, Theme.s(520)) : brandW;
        double descX = stacked ? (w - descWidth) / 2.0 : brandX;
        PaintUtil.drawWrapped(g, Lang.t("app.description"), descX, descY, descWidth,
                descFont, Theme.TEXT_DIM, Theme.s(22), 3);
    }

    private void paintMenuCaption(Graphics2D g, int h) {
        if (stacked) {
            return;
        }
        Font font = Theme.uiMedium(10f);
        PaintUtil.tracked(g, Lang.t("menu.section"), menuX, menuY - Theme.s(20), font,
                Theme.TEXT_FAINT, Theme.s(2.6));
        g.setColor(Theme.alpha(Theme.accent(), 0.5));
        double w = PaintUtil.textWidth(g, Lang.t("menu.section"), font);
        g.fill(new Ellipse2D.Double(menuX + w + Theme.s(12), menuY - Theme.s(30), Theme.s(5), Theme.s(5)));
    }

    private void paintFooter(Graphics2D g, int h) {
        Font small = Theme.ui(10.5f);
        String version = Lang.t("menu.version", App.VERSION);
        PaintUtil.text(g, version, pad, h - Theme.s(22), small, Theme.TEXT_FAINT);
        double versionW = PaintUtil.textWidth(g, version, small);
        PaintUtil.text(g, " · " + Lang.t("menu.author"), pad + versionW, h - Theme.s(22),
                small, Theme.alpha(Theme.TEXT_FAINT, 0.85));
        if (!stacked) {
            PaintUtil.text(g, Lang.t("menu.hint"), pad, h - Theme.s(44), Theme.ui(11.5f),
                    Theme.alpha(Theme.TEXT_DIM, 0.75));
        }
    }
}
