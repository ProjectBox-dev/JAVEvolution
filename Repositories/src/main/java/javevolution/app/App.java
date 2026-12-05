package javevolution.app;

import javevolution.brand.Logo;
import javevolution.screens.EditorScreen;
import javevolution.screens.HallOfFameScreen;
import javevolution.screens.LabScreen;
import javevolution.screens.MainMenuScreen;
import javevolution.screens.SandboxScreen;
import javevolution.screens.SettingsScreen;
import javevolution.ui.FontRegistry;
import javevolution.ui.Lang;
import javevolution.ui.Theme;
import javevolution.ui.Toast;
import javevolution.ui.WindowFrame;
import javevolution.util.Ease;
import javevolution.util.Fs;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/** Application shell: window, theme, settings, screens and the render loop. */
public final class App {
    public static final String NAME = "JAVEvolution";
    public static final String VERSION = "1.0.0";
    public static final String AUTHOR = "ProjectBox";
    public static final String PROJECT_URL = "https://github.com/ProjectBox-dev";

    private Settings settings;
    private JFrame frame;
    private WindowFrame chrome;
    private TitleBar titlebar;
    private ScreenHost host;
    private ScreenManager screens;
    private Toast toast;
    private Timer timer;
    private long lastTick;
    private boolean exiting;

    public void start() {
        start(null);
    }

    public void start(String initialScreen) {
        Theme.setAccent(Settings.DEFAULT_ACCENT);
        DataPaths.init();
        settings = Settings.load(DataPaths.settingsFile());
        if (!java.nio.file.Files.isRegularFile(DataPaths.settingsFile())) {
            settings.save(DataPaths.settingsFile());
        }
        Lang.set(settings.lang);
        Theme.setAccent(settings.accent);
        Theme.scale = Ease.clamp(settings.uiScale, 0.8, 1.35);
        FontRegistry.init(DataPaths.fontDirs(), settings.fontUi, settings.fontDisplay, settings.systemFont);

        toast = new Toast();
        screens = new ScreenManager(this::onScreenChanged);
        buildWindow();
        screens.go(new MainMenuScreen(this));
        if (initialScreen != null) {
            switch (initialScreen) {
                case "editor" -> screens.go(new EditorScreen(this));
                case "sandbox" -> screens.go(new SandboxScreen(this));
                case "lab" -> screens.go(new LabScreen(this));
                case "hall" -> screens.go(new HallOfFameScreen(this));
                case "settings" -> screens.go(new SettingsScreen(this));
                default -> {
                }
            }
        }
        frame.setVisible(true);
        if (settings.maximized) {
            chrome.maximize();
        }
        host.requestFocusInWindow();
        startLoop();

        Runtime.getRuntime().addShutdownHook(new Thread(this::persistWindow, "javevolution-save"));
    }

    private void buildWindow() {
        frame = new JFrame(NAME);
        frame.setUndecorated(true);
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.setBackground(Theme.BG);
        frame.setMinimumSize(new Dimension(Theme.s(1000), Theme.s(640)));

        List<Image> icons = new ArrayList<>();
        for (int size : new int[]{16, 20, 24, 32, 40, 48, 64, 128, 256}) {
            icons.add(Logo.render(size, Logo.Style.CREATURE));
        }
        frame.setIconImages(icons);

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(Theme.BG);
        content.setOpaque(true);

        chrome = new WindowFrame(frame, content);
        frame.setContentPane(chrome);

        titlebar = new TitleBar(this, frame, chrome);
        content.add(titlebar, BorderLayout.NORTH);
        host = new ScreenHost(this);
        content.add(host, BorderLayout.CENTER);

        Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int w = Ease.clamp(settings.windowW, 900, usable.width);
        int h = Ease.clamp(settings.windowH, 620, usable.height);
        int x = usable.x + (usable.width - w) / 2;
        int y = usable.y + (usable.height - h) / 2;
        frame.setBounds(x, y, w, h);

        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                exit();
            }
        });
    }

    private void startLoop() {
        lastTick = System.nanoTime();
        timer = new Timer(16, e -> tick());
        timer.setCoalesce(true);
        timer.start();
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = (now - lastTick) / 1_000_000_000.0;
        lastTick = now;
        dt = Ease.clamp(dt, 0.001, 0.05);
        screens.update(dt);
        toast.update(dt);
        if (host != null && frame != null && frame.isShowing()
                && frame.getState() != java.awt.Frame.ICONIFIED) {
            host.repaint();
        }
    }

    // ------------------------------------------------------------------ screens

    public void showMenu() {
        screens.go(new MainMenuScreen(this));
    }

    public void showEditor() {
        screens.go(new EditorScreen(this));
    }

    public void showSandbox() {
        screens.go(new SandboxScreen(this));
    }

    public void showLab() {
        screens.go(new LabScreen(this));
    }

    public void showHall() {
        screens.go(new HallOfFameScreen(this));
    }

    public void showSettings() {
        screens.go(new SettingsScreen(this));
    }

    public void onEscape() {
        if (screens.current() instanceof MainMenuScreen || screens.current() == null) {
            return;
        }
        showMenu();
    }

    private void onScreenChanged() {
        if (titlebar != null) {
            titlebar.repaint();
        }
        if (host != null) {
            host.repaint();
        }
    }

    public void onWindowStateChanged() {
        if (titlebar != null) {
            titlebar.repaint();
        }
    }

    // ------------------------------------------------------------------ settings

    public Settings settings() {
        return settings;
    }

    public ScreenManager screens() {
        return screens;
    }

    public Toast toast() {
        return toast;
    }

    public JFrame frame() {
        return frame;
    }

    public WindowFrame chrome() {
        return chrome;
    }

    public void toast(String text) {
        toast.show(text);
        if (host != null) {
            host.repaint();
        }
    }

    public void saveSettings() {
        if (settings != null) {
            settings.save(DataPaths.settingsFile());
        }
    }

    public void setLanguage(String code) {
        Lang.set(code);
        settings.lang = code;
        saveSettings();
        if (titlebar != null) {
            titlebar.repaint();
        }
        if (host != null) {
            host.revalidate();
            host.repaint();
        }
    }

    public void setAccent(String id) {
        Theme.setAccent(id);
        settings.accent = id;
        saveSettings();
        if (titlebar != null) {
            titlebar.repaint();
        }
        if (host != null) {
            host.repaint();
        }
    }

    public void applyUiScale(double value) {
        Theme.scale = Ease.clamp(value, 0.8, 1.35);
        settings.uiScale = Theme.scale;
        refreshChrome();
        if (host != null) {
            host.revalidate();
            host.repaint();
        }
        saveSettings();
    }

    /** Applies the scale without touching the settings file (used while dragging the slider). */
    public void previewUiScale(double value) {
        Theme.scale = Ease.clamp(value, 0.8, 1.35);
        settings.uiScale = Theme.scale;
        refreshChrome();
        if (host != null) {
            host.revalidate();
            host.repaint();
        }
    }

    private void refreshChrome() {
        if (titlebar != null) {
            titlebar.refreshMetrics();
        }
        if (frame != null) {
            frame.setMinimumSize(new Dimension(Theme.s(1000), Theme.s(640)));
            frame.validate();
        }
        if (frame != null && chrome != null) {
            chrome.revalidate();
            chrome.repaint();
        }
    }

    public void applyDefaultSettings() {
        settings.lang = "ru";
        settings.uiScale = 1.0;
        settings.accent = Settings.DEFAULT_ACCENT;
        settings.sound = true;
        settings.volume = 0.7;
        settings.fontUi = "";
        settings.fontDisplay = "";
        settings.systemFont = false;
        Lang.set(settings.lang);
        Theme.setAccent(settings.accent);
        Theme.scale = 1.0;
        FontRegistry.init(DataPaths.fontDirs(), settings.fontUi, settings.fontDisplay, false);
        refreshChrome();
        saveSettings();
        if (host != null) {
            host.repaint();
        }
    }

    /** Switches between the bundled interface font and the system font. */
    public void setSystemFont(boolean useSystem) {
        settings.systemFont = useSystem;
        FontRegistry.init(DataPaths.fontDirs(), settings.fontUi, settings.fontDisplay, useSystem);
        saveSettings();
        if (titlebar != null) {
            titlebar.repaint();
        }
        if (host != null) {
            host.revalidate();
            host.repaint();
        }
    }

    public void openSaveFolder() {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(DataPaths.saveDir().toFile());
            } else {
                toast(Lang.t("toast.openFailed"));
            }
        } catch (Exception e) {
            toast(Lang.t("toast.openFailed"));
        }
    }

    /** Opens the author's project page in the default browser. */
    public void openProjectPage() {
        try {
            if (Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(PROJECT_URL));
            } else {
                toast(Lang.t("toast.openFailed"));
            }
        } catch (Exception e) {
            toast(Lang.t("toast.openFailed"));
        }
    }

    // ------------------------------------------------------------------ lifecycle

    private void persistWindow() {
        try {
            if (settings != null && chrome != null && frame != null) {
                Rectangle bounds = chrome.currentOrRestoreBounds();
                settings.windowW = bounds.width;
                settings.windowH = bounds.height;
                settings.maximized = chrome.isMaximized();
                Fs.ensureDir(DataPaths.saveDir());
                settings.save(DataPaths.settingsFile());
            }
        } catch (Exception ignored) {
        }
    }

    public void exit() {
        if (exiting) {
            return;
        }
        exiting = true;
        if (timer != null) {
            timer.stop();
        }
        try {
            if (screens != null && screens.current() != null) {
                screens.current().onHide();
            }
        } catch (Exception ignored) {
        }
        persistWindow();
        if (frame != null) {
            frame.dispose();
        }
        System.exit(0);
    }
}
