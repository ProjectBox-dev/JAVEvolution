# JAVEvolution — source code

**English** | [Русский](README.ru.md)

Final release **1.0.0**. Author: ProjectBox — <https://github.com/ProjectBox-dev>.
Requirements: JDK 21 or newer with `jmods` (tested on JDK 27). No external libraries are used;
the entire UI is drawn with Java2D.

## Quick commands

| Command | What it does |
|---|---|
| `build.cmd` | compiles `src/main/java` → `build/classes` → `build/dist/JAVEvolution.jar` |
| `build.cmd -Clean` | full rebuild |
| `run.cmd` | builds and runs the application |
| `selftest.cmd` | 35 headless checks: JSON, settings, localization, ICO, fonts, paths, physics, blueprints, neural networks, evolution, champions |
| `icons.cmd -Style a\|b\|c` | generates icon variants and `assets/icon/JAVEvolution.ico` |
| `package.cmd` | jlink + jpackage → `../Releases/JAVEvolution/` |

Launch a specific screen for debugging (bypassing the menu):

```bat
run.cmd --screen settings
run.cmd --screen sandbox
run.cmd --screen editor
run.cmd --screen lab
run.cmd --screen hall
```

The same flag works with the built `.exe`: `JAVEvolution.exe --screen editor`.

Running a `.ps1` file directly may be blocked by the PowerShell execution policy — use the `.cmd`
wrappers, which call PowerShell with `-ExecutionPolicy Bypass`.

## Packages

```
javevolution/
├─ Main.java                 entry point, --selftest
├─ app/                      App, ScreenManager, ScreenHost, TitleBar,
│                            DataPaths, Settings, Screen, WidgetScreen
├─ ui/                       Theme, Lang, FontRegistry, PaintUtil, Icons,
│                            Widget, Btn, IconBtn, MenuButton, Slider,
│                            Segmented, Toast, Backdrop, WindowFrame
├─ brand/Logo.java           vector logo (3 variants)
├─ physics/                  custom 2D engine: Vec2, Aabb, Circle, Polygon,
│                            Body, Collide, Manifold, ContactSolver, World,
│                            Joint, DistanceJoint, RevoluteJoint, Muscle
├─ screens/                  MainMenuScreen, SettingsScreen, SandboxScreen,
│                            EditorScreen, LabScreen, HallOfFameScreen
├─ creature/                 creature model: Part, Connector, Blueprint,
│                            BlueprintGeometry, BlueprintStore, Presets, Creature
├─ neural/                   Brain (MLP with tanh) and Genome (weights, mutations,
│                            crossover, JSON)
├─ evolution/                Goal, EvolutionSettings, Trial (live trial),
│                            EvolutionRun (population, selection, generations),
│                            EvolutionStore (progress and champions), Champion
├─ io/Json.java              custom JSON parser/writer
├─ util/                     Ease, Fs (atomic writes)
└─ tools/                    IconTool, IcoWriter, SelfTest
```

## Conventions

- **No external dependencies** — the project builds with a single `javac --release 21`.
- All graphics are custom-drawn (`Graphics2D`) and scaled through `Theme.s()` / `Theme.sf()`.
- All user-facing strings go through `Lang.t("key")`; keys are added to RU and EN at the same time
  (parity is checked by `selftest`).
- User files live only inside `Save/` (paths from `DataPaths`); writes use `Fs.writeAtomic`.
- New screen: extend `WidgetScreen`, build widgets in `onLayout`, paint the background in
  `paintBackground`, and do not forget `titleKey()`.
- Physics and evolution are deterministic: fixed step, stable iteration order, per-individual seed.

## Fonts

`FontRegistry` scans folders in priority order: `fonts/` next to the `.exe` → `assets/fonts/` →
resources → system font. Weights are detected from the file name (`regular`, `medium`, `bold`, …).
The bundled font is Classic Console Neue (MIT, DeeJayy). Notices are in `THIRD_PARTY_NOTICES.txt`.

## Release build

`package.cmd` calls `build.cmd`, creates a trimmed runtime (`java.base`, `java.desktop`,
`jdk.localedata`), places the application via `jpackage --type app-image` into
`../Releases/JAVEvolution/`, and copies the fonts, `LICENSE`, `README.txt` and
`THIRD_PARTY_NOTICES.txt`. No installer or registry is used.

## Publishing

- `build/`, `Save/`, `Releases/` and `_local/` are not committed to git — they are listed in
  `.gitignore`.
- Attach the finished build to GitHub Releases as an archive or `.exe` instead of committing it to
  the repository.
- Before publishing, make sure the `Save` folder with user data did not get into the build.

## License

The application code is released under the **MIT License**, © 2026 ProjectBox.
The full text is in the `LICENSE` file. Classic Console Neue is MIT (DeeJayy); the Java Runtime is
GPLv2 with Classpath Exception; see `THIRD_PARTY_NOTICES.txt`.
