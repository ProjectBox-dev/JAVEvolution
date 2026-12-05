# JAVEvolution — исходники

[English](README.md) | **Русский**

Финальная версия **1.0.0**. Автор: ProjectBox — <https://github.com/ProjectBox-dev>.
Требования: JDK 21 или новее с `jmods`
(проверено на JDK 27). Внешние библиотеки не используются, весь UI рисуется через Java2D.

## Быстрые команды

| Команда | Что делает |
|---|---|
| `build.cmd` | компилирует `src/main/java` → `build/classes` → `build/dist/JAVEvolution.jar` |
| `build.cmd -Clean` | полная пересборка |
| `run.cmd` | собирает и запускает приложение |
| `selftest.cmd` | 35 headless-проверок: JSON, настройки, локализация, ICO, шрифты, пути, физика, чертежи, нейросети, эволюция, чемпионы |
| `icons.cmd -Style a\|b\|c` | генерирует варианты иконки и `assets/icon/JAVEvolution.ico` |
| `package.cmd` | jlink + jpackage → `../Releases/JAVEvolution/` |

Отладочный запуск конкретного экрана (минуя меню):

```bat
run.cmd --screen settings
run.cmd --screen sandbox
run.cmd --screen editor
run.cmd --screen lab
run.cmd --screen hall
```

Тот же флаг работает и для собранного `.exe`:
`JAVEvolution.exe --screen editor`.

Запуск из `.ps1` напрямую может блокироваться политикой PowerShell — используйте `.cmd`-обёртки,
они вызывают PowerShell с `-ExecutionPolicy Bypass`.

## Пакеты

```
javevolution/
├─ Main.java                 точка входа, --selftest
├─ app/                      App, ScreenManager, ScreenHost, TitleBar,
│                            DataPaths, Settings, Screen, WidgetScreen
├─ ui/                       Theme, Lang, FontRegistry, PaintUtil, Icons,
│                            Widget, Btn, IconBtn, MenuButton, Slider,
│                            Segmented, Toast, Backdrop, WindowFrame
├─ brand/Logo.java           векторный логотип (3 варианта)
├─ physics/                  собственный 2D-движок: Vec2, Aabb, Circle, Polygon,
│                            Body, Collide, Manifold, ContactSolver, World,
│                            Joint, DistanceJoint, RevoluteJoint, Muscle
├─ screens/                  MainMenuScreen, SettingsScreen, SandboxScreen,
│                            EditorScreen, LabScreen, HallOfFameScreen
├─ creature/                 модель существа: Part, Connector, Blueprint,
│                            BlueprintGeometry, BlueprintStore, Presets, Creature
├─ neural/                   Brain (MLP с tanh) и Genome (веса, мутации,
│                            кроссовер, JSON)
├─ evolution/                Goal, EvolutionSettings, Trial (живое испытание),
│                            EvolutionRun (популяция, отбор, поколения),
│                            EvolutionStore (прогресс и чемпионы), Champion
├─ io/Json.java              собственный JSON-парсер/писатель
├─ util/                     Ease, Fs (атомарная запись)
└─ tools/                    IconTool, IcoWriter, SelfTest
```

## Соглашения

- **Никаких внешних зависимостей** — проект собирается одним `javac --release 21`.
- Вся графика рисуется вручную (`Graphics2D`) и масштабируется через `Theme.s()` / `Theme.sf()`.
- Все пользовательские строки — через `Lang.t("key")`; ключи добавляются сразу в RU и EN
  (паритет проверяет `selftest`).
- Пользовательские файлы — только внутри `Save/` (пути из `DataPaths`), запись — `Fs.writeAtomic`.
- Новый экран: наследовать `WidgetScreen`, собирать виджеты в `onLayout`, рисовать фон в
  `paintBackground`, не забывать `titleKey()`.
- Физика и эволюция детерминированы: фиксированный шаг, стабильный порядок обхода, сид на особь.

## Шрифты

`FontRegistry` сканирует папки в порядке приоритета: `fonts/` рядом с `.exe` → `assets/fonts/` →
ресурсы → системный шрифт. Начертания определяются по имени файла (`regular`, `medium`, `bold`, …).
Встроенный шрифт — Classic Console Neue (MIT, DeeJayy). Уведомления — в `THIRD_PARTY_NOTICES.txt`.

## Сборка релиза

`package.cmd` вызывает `build.cmd`, собирает обрезанный runtime (`java.base`, `java.desktop`,
`jdk.localedata`), кладёт приложение через `jpackage --type app-image` в `../Releases/JAVEvolution/`,
копирует шрифты, `LICENSE`, `README.txt` и `THIRD_PARTY_NOTICES.txt`. Установщик и реестр не используются.

## Публикация

- В git не коммитятся `build/`, `Save/`, `Releases/` и `_local/` — они перечислены в `.gitignore`.
- Готовую сборку прикладывайте к GitHub Releases как архив или `.exe`, а не коммитьте в репозиторий.
- Перед публикацией убедитесь, что в сборку не попала папка `Save` с пользовательскими данными.

## Лицензия

Код приложения распространяется по лицензии **MIT**, © 2026 ProjectBox.
Полный текст — в файле `LICENSE`. Шрифт Classic Console Neue — MIT (DeeJayy),
Java Runtime — GPLv2 с Classpath Exception; см. `THIRD_PARTY_NOTICES.txt`.
