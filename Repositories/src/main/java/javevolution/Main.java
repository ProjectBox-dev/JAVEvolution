package javevolution;

import javevolution.app.App;
import javevolution.tools.SelfTest;

import javax.swing.SwingUtilities;

/** Entry point. */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("--selftest")) {
            System.exit(SelfTest.run());
            return;
        }
        System.setProperty("apple.awt.application.name", "JAVEvolution");
        System.setProperty("sun.java2d.uiScale.enabled", "true");
        System.setProperty("awt.useSystemAAFontSettings", "on");
        String screen = initialScreen(args);
        SwingUtilities.invokeLater(() -> new App().start(screen));
    }

    /** Development helper: --screen menu|editor|sandbox|lab|hall|settings. */
    private static String initialScreen(String[] args) {
        for (int i = 0; i < args.length - 1; i++) {
            if (args[i].equalsIgnoreCase("--screen")) {
                return args[i + 1].toLowerCase(java.util.Locale.ROOT);
            }
        }
        return null;
    }
}
