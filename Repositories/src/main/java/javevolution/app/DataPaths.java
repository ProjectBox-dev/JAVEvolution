package javevolution.app;

import javevolution.util.Fs;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Resolves all runtime folders. The portable data folder ("Save") lives right next to
 * JAVEvolution.exe (or in the project root when running from source).
 */
public final class DataPaths {
    public static final String SAVE_FOLDER = "Save";

    private static Path programDir;
    private static Path saveDir;
    private static boolean fallback;
    private static String fallbackNote = "";
    private static final List<Path> fontDirs = new ArrayList<>();

    private DataPaths() {
    }

    public static void init() {
        programDir = detectProgramDir();
        Path candidate = programDir.resolve(SAVE_FOLDER);
        fallback = false;
        fallbackNote = "";
        if (!Fs.isWritableDir(candidate)) {
            fallback = true;
            Path base = localAppData();
            candidate = base.resolve("JAVEvolution").resolve(SAVE_FOLDER);
            Fs.ensureDir(candidate);
            fallbackNote = candidate.toString();
        }
        saveDir = candidate;
        for (String sub : new String[]{"blueprints", "champions", "progress"}) {
            Fs.ensureDir(saveDir.resolve(sub));
        }
        fontDirs.clear();
        fontDirs.add(programDir.resolve("fonts"));
        fontDirs.add(programDir.resolve("assets").resolve("fonts"));
        fontDirs.add(programDir.resolve("Repositories").resolve("assets").resolve("fonts"));
        fontDirs.add(saveDir.getParent().resolve("Repositories").resolve("assets").resolve("fonts"));
    }

    private static Path localAppData() {
        String la = System.getenv("LOCALAPPDATA");
        if (la != null && !la.isBlank()) {
            return Paths.get(la);
        }
        return Paths.get(System.getProperty("user.home"), ".local", "share");
    }

    /** Folder that contains the .exe (packaged) or the project root (development). */
    public static Path detectProgramDir() {
        String appPath = System.getProperty("jpackage.app-path");
        if (appPath != null && !appPath.isBlank()) {
            Path p = Paths.get(appPath).toAbsolutePath();
            if (p.getParent() != null) {
                return p.getParent();
            }
        }
        try {
            Path location = Paths.get(DataPaths.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                    .toAbsolutePath();
            Path dir = Files.isDirectory(location) ? location : location.getParent();
            if (dir == null) {
                return Paths.get(System.getProperty("user.dir")).toAbsolutePath();
            }
            // Packaged layout: <app>/app/JAVEvolution.jar
            Path name = dir.getFileName();
            if (name != null && name.toString().equals("app") && dir.getParent() != null) {
                return dir.getParent();
            }
            // Development: .../Repositories/build/classes or .../Repositories/build/app.jar
            for (Path p = dir; p != null; p = p.getParent()) {
                Path n = p.getFileName();
                if (n != null && n.toString().equals("Repositories") && p.getParent() != null) {
                    return p.getParent();
                }
            }
            if (name != null && name.toString().equals("build") && dir.getParent() != null) {
                return dir.getParent();
            }
            return dir;
        } catch (Exception e) {
            return Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        }
    }

    public static Path saveDir() {
        return saveDir;
    }

    /**
     * Short, non-personal label for the save folder. When saves live next to the program
     * (the normal portable case) only the folder name is shown, so local paths never
     * appear in the interface or in screenshots.
     */
    public static String displaySaveDir() {
        if (saveDir != null && programDir != null && programDir.equals(saveDir.getParent())) {
            return SAVE_FOLDER;
        }
        return saveDir == null ? SAVE_FOLDER : saveDir.toString();
    }

    public static Path settingsFile() {
        return saveDir.resolve("settings.json");
    }

    public static Path blueprintsDir() {
        return saveDir.resolve("blueprints");
    }

    public static Path championsDir() {
        return saveDir.resolve("champions");
    }

    public static Path progressDir() {
        return saveDir.resolve("progress");
    }

    public static List<Path> fontDirs() {
        return List.copyOf(fontDirs);
    }

    public static Path programDir() {
        return programDir;
    }

    public static boolean isFallback() {
        return fallback;
    }

    public static String fallbackNote() {
        return fallbackNote;
    }
}
