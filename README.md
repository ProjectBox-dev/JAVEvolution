# JAVEvolution 1.0.0

**English** | [Русский](README.ru.md)

A portable evolution game written in Java: build a creature from simple shapes, connect its parts
with muscles, and train a neural network to move. No installation, no third-party libraries, no
internet — everything is simulated and rendered locally.

**Author:** ProjectBox — <https://github.com/ProjectBox-dev>

> **Final release 1.0.0.**
> Windows 10/11 (64-bit). Java does not need to be installed — the runtime is bundled.

![Main menu](Screenshots/02-main-menu-en.png)

## Features

- **Creature editor** — a body made of circles, rectangles and triangles; rigid bones, hinges and
  muscles; grid, symmetry, undo/redo, a library of blueprints and presets.
- **Evolution lab** — a population of creatures trains simultaneously, each in its own world.
  Four goals: **run**, **sprint**, **jump**, **balance**. Tournament selection, elitism, mutations
  and crossover; speed ×1 / ×4 / ×10 / ×20; best and average fitness chart.
- **Physics sandbox** — a custom deterministic 2D engine: rigid bodies, SAT collisions, contacts,
  bones, hinges and muscles; pause, step mode, body spawning and overlays.
- **Hall of Fame** — the best genomes for each goal: body shape, brain structure, training history,
  stats, export to the editor, continued training and deletion.
- **Settings** — RU/EN, UI scale, accent color, bundled or system font.
- **Portability** — all data lives in the `Save` folder next to the `.exe`; no installer or registry.

## Quick start

1. Download the latest portable build from
   [GitHub Releases](https://github.com/ProjectBox-dev/JAVEvolution/releases) and unpack the archive.
2. Run `JAVEvolution.exe`.
3. Open the **Creature Editor** and build a body: pick a tool, drag a part on the canvas, then use
   the **Bone**, **Muscle** or **Hinge** tool to click two parts.
4. Go to the **Evolution Lab**, choose a blueprint and a goal, and press **Start Training**.
5. Watch the generations learn; progress is saved automatically.
6. The best creatures appear in the **Hall of Fame** — open them in the editor or continue training
   with an already trained brain.

On first launch a `Save` folder is created next to the `.exe`.

## Controls

### Creature editor

| Action | Keys |
|---|---|
| Tools | `1`–`8`: select, box, circle, triangle, bone, muscle, hinge, eraser |
| Create a part | drag on the canvas |
| Connect two parts | pick a connector tool and click two parts |
| Physics test | `Space` or `F` |
| Restart test / reset camera | `R` |
| Grid | `G` |
| Mirror the selection | `M` |
| Delete the selection | `Delete` / `Backspace` |
| Nudge | arrow keys (`Shift` — fine step) |
| Undo / redo | `Ctrl+Z` / `Ctrl+Y` or `Ctrl+Shift+Z` |
| Save | `Ctrl+S` |
| Duplicate | `Ctrl+D` |
| Back | `Esc` |

### Evolution lab

| Action | Keys / buttons |
|---|---|
| Start / pause | `Space` |
| Reset training | `R` or **Reset** (a second click confirms) |
| Blueprint, goal and parameters | **Creatures & Goals** |
| Population cards | **Individuals** |
| Speed | ×1 / ×4 / ×10 / ×20 |
| Back | `Esc` |

### Physics sandbox

| Action | Keys |
|---|---|
| Pause / resume | `Space` |
| Reset scene | `R` |
| Add box / ball | `1` / `2` |
| Contacts / joints / AABB | `C` / `J` / `B` |
| Pan | drag with the mouse |
| Zoom | mouse wheel |

### Hall of Fame

Filter by goal, select a champion, then **To Editor**, **To Lab** or **Delete** (a second click
confirms). Back — `Esc` or the left arrow.

### Main menu and settings

`RU` / `EN` switches the language. `Esc` on any screen returns to the menu, closing open panels
first.

## Data and portability

```
Save/
├─ settings.json   language, scale, accent, window size, fonts
├─ blueprints/     creature blueprints (JSON)
├─ champions/      best genomes (JSON)
└─ progress/       saved training progress (JSON)
```

- All files are plain JSON; writes are atomic (`.tmp` + rename).
- If the program folder is not writable, data goes to `%LOCALAPPDATA%\JAVEvolution\Save`; the app
  reports this in Settings.
- No installer or registry is used. To remove the program, simply delete its folder (and `Save` if
  you no longer need the data).

## Settings

- **Language** — Russian (default) or English, applied immediately.
- **UI scale** — 80–135 %.
- **Accent** — teal, sky, lime, amber, lilac.
- **Fonts** — bundled Classic Console Neue or a system font; custom `.ttf/.otf/.ttc` files go into
  `fonts/` next to the `.exe` and are picked up after a restart.
- **Window** — size and position are remembered; the minimum size is 1000×640.

## Building from source

You need JDK 21+ with `jmods` (tested on JDK 27). There are no external dependencies.

```bat
cd Repositories
build.cmd          :: compile → build\dist\JAVEvolution.jar
build.cmd -Clean   :: full rebuild
run.cmd            :: build and run
selftest.cmd       :: headless checks
package.cmd        :: jlink + jpackage → Releases\JAVEvolution
```

| Command | What it does |
|---|---|
| `build.cmd` | `src/main/java` → `build/classes` → `build/dist/JAVEvolution.jar` |
| `run.cmd` | build and run from source |
| `selftest.cmd` | 35 headless checks: JSON, settings, localization, ICO, fonts, paths, physics, blueprints, neural networks, evolution, champions |
| `icons.cmd -Style a\|b\|c` | regenerate icon variants and `JAVEvolution.ico` |
| `package.cmd` | trimmed runtime + portable `.exe` in `../Releases/JAVEvolution/` |

`package.cmd` builds a runtime from `java.base`, `java.desktop` and `jdk.localedata` only, so the
release folder is about 101 MB. No installation or administrator rights are required.

## Project structure

```
JAVEvolution/
├─ Repositories/                 source code and tools
│  ├─ src/main/java/javevolution/
│  │  ├─ app/                    App, ScreenManager, ScreenHost, TitleBar, DataPaths, Settings
│  │  ├─ ui/                     Theme, Lang, fonts, widgets, icons, window, toasts
│  │  ├─ brand/                  vector logo
│  │  ├─ physics/                Vec2, Body, Circle, Polygon, World, joints, muscles
│  │  ├─ creature/               Part, Connector, Blueprint, presets, Creature
│  │  ├─ neural/                 Brain (MLP), Genome
│  │  ├─ evolution/              Goal, Trial, EvolutionRun, EvolutionStore, Champion
│  │  ├─ screens/                menu, settings, sandbox, editor, lab, Hall of Fame
│  │  ├─ io/                     custom JSON
│  │  ├─ util/                   Ease, Fs
│  │  └─ tools/                  IconTool, IcoWriter, SelfTest
│  ├─ assets/fonts/              Classic Console Neue
│  ├─ assets/icon/               PNG + ICO
│  ├─ scripts/jdk.ps1            JDK discovery
│  ├─ build.cmd / run.cmd        build and run
│  ├─ selftest.cmd               checks
│  ├─ icons.cmd                  icon generation
│  ├─ package.cmd                portable build
│  ├─ README.release.txt         release README.txt source
│  ├─ LICENSE                    MIT for the application code
│  └─ THIRD_PARTY_NOTICES.txt    third-party licenses
├─ LICENSE                       MIT, © 2026 ProjectBox
├─ Releases/JAVEvolution/        ready-to-run program: exe + runtime + fonts + README
├─ Screenshots/                  interface screenshots
└─ Save/                         dev-run data (created automatically)
```

## How it works

- **Physics** — fixed step, meters and seconds, SAT collisions, impulse solver, bones, hinges and
  muscles. The simulation is deterministic: the same seed gives the same result.
- **Creature** — a blueprint of parts and connections; geometry and muscle anchors are recomputed
  from shape outlines, and old blueprints are healed on load.
- **Brain** — a multilayer perceptron with `tanh`: inputs are part position, velocity and angle,
  muscle state and two rhythm generators; one output per muscle.
- **Evolution** — population, tournament selection, elitism, mutations and uniform crossover; each
  trial runs in its own world, and genomes are stored as JSON.
- **UI** — Swing + Java2D, fully custom-drawn and scaled through `Theme.s()` / `Theme.sf()`; no
  external libraries.

## Tests

`selftest.cmd` runs 35 headless tests:

- JSON (including BOM), settings, atomic writes, RU/EN localization, ICO, fonts, program folder
  detection;
- physics: free fall, collisions, stacking, bones, hinges, muscles, determinism, stability;
- blueprints: JSON, sanitizer, slug, store, presets, connector anchors, creature simulation;
- neural networks and evolution: forward pass, mutations, crossover, trial determinism, goals,
  generations, parallelism, fitness growth, progress persistence;
- champions: library, sorting, history backfill, deletion and continued training with a trained
  brain.

## Screenshots

See the `Screenshots/` folder.

| File | Screen |
|---|---|
| `02-main-menu-en.png` | main menu (English) |
| `06-hall-en.png` | Hall of Fame (English) |
| `11-sandbox-overlays.png` | physics sandbox with overlays |
| `12-editor.png` | creature editor |

## Fonts and third-party components

- **Classic Console Neue** — MIT, by DeeJayy, <http://deejayy.hu/>; file
  `Classic-Console-Neue-Regular.ttf`.
- **Java Runtime** — trimmed OpenJDK, GPLv2 with Classpath Exception; legal texts are in
  `runtime/legal`.
- Full notices are in `Repositories/THIRD_PARTY_NOTICES.txt` and in the release.

## License

The application code is released under the **MIT License**, © 2026 ProjectBox.
The full text is in the `LICENSE` file.

Classic Console Neue is distributed under MIT (by DeeJayy); the Java Runtime is distributed under
GPLv2 with Classpath Exception.

## Troubleshooting

- **SmartScreen warns about an unknown publisher** — the `.exe` is not code-signed. Click
  **More info** → **Run anyway** if you trust the file.
- **The program does not start** — make sure the `runtime` and `app` folders are still next to the
  `.exe`; move the program only as a whole.
- **Nothing is saved** — check folder permissions; if the folder is read-only, data goes to
  `%LOCALAPPDATA%\JAVEvolution\Save`.
- **Cyrillic characters are missing** — the font has no Cyrillic glyphs; switch to
  **Settings → Fonts → System** or add your own font.
- **The UI is too small or too large** — use **Settings → Scale**.
- **The Hall of Fame is empty** — champions appear after training in the lab.

## Debug screen launch

```bat
run.cmd --screen editor
run.cmd --screen sandbox
run.cmd --screen lab
run.cmd --screen hall
run.cmd --screen settings
```

The same flag works with the built `.exe`: `JAVEvolution.exe --screen hall`.
