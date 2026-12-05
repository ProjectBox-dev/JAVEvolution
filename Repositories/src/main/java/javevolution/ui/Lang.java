package javevolution.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Tiny built-in localization (RU / EN). Missing keys fall back to Russian, then to the key itself. */
public final class Lang {
    private static final Map<String, Map<String, String>> DICT = new LinkedHashMap<>();
    private static String code = "ru";

    private Lang() {
    }

    public static void set(String langCode) {
        if (DICT.containsKey(langCode)) {
            code = langCode;
        }
    }

    public static String code() {
        return code;
    }

    public static String t(String key) {
        Map<String, String> map = DICT.get(code);
        String s = map == null ? null : map.get(key);
        if (s == null) {
            s = DICT.get("ru").get(key);
        }
        return s == null ? key : s;
    }

    public static String t(String key, Object... args) {
        return String.format(Locale.ROOT, t(key), args);
    }

    public static String languageName(String langCode) {
        return "ru".equals(langCode) ? "Русский" : "English";
    }

    /** Localization parity check used by the self-test. */
    public static List<String> parityProblems() {
        List<String> problems = new ArrayList<>();
        Map<String, String> ru = DICT.get("ru");
        Map<String, String> en = DICT.get("en");
        for (String k : ru.keySet()) {
            if (!en.containsKey(k)) {
                problems.add("missing in en: " + k);
            }
        }
        for (String k : en.keySet()) {
            if (!ru.containsKey(k)) {
                problems.add("missing in ru: " + k);
            }
        }
        return problems;
    }

    private static Map<String, String> ru() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.name", "JAVEvolution");
        m.put("app.tagline", "Эволюция существ");
        m.put("app.tagline.caps", "ЭВОЛЮЦИЯ СУЩЕСТВ");
        m.put("app.description",
                "Соберите тело из фигур, задайте цель — и нейросети сами научат существо двигаться.");
        m.put("app.chip.physics", "ФИЗИКА");
        m.put("app.chip.neural", "НЕЙРОСЕТИ");
        m.put("app.chip.evolution", "ЭВОЛЮЦИЯ");
        m.put("app.version", "Версия %s");
        m.put("app.wip", "В РАЗРАБОТКЕ");

        m.put("menu.section", "ГЛАВНОЕ МЕНЮ");
        m.put("menu.editor.title", "Конструктор существ");
        m.put("menu.editor.desc", "Детали, кости и мышцы на сетке");
        m.put("menu.sandbox.title", "Физическая песочница");
        m.put("menu.sandbox.desc", "Тела, контакты, шарниры и мышцы");
        m.put("menu.lab.title", "Лаборатория эволюции");
        m.put("menu.lab.desc", "Цели, поколения и естественный отбор");
        m.put("menu.hall.title", "Зал славы");
        m.put("menu.hall.desc", "Лучшие существа и их геномы");
        m.put("menu.settings.title", "Настройки");
        m.put("menu.settings.desc", "Язык, масштаб, шрифты и данные");
        m.put("menu.exit.title", "Выход");
        m.put("menu.exit.desc", "Закрыть приложение");
        m.put("menu.hint", "Работает офлайн · все данные хранятся рядом с программой");
        m.put("menu.version", "JAVEvolution %s");
        m.put("menu.author", "ProjectBox · github.com/ProjectBox-dev");

        m.put("common.back", "Назад");
        m.put("common.backToMenu", "В главное меню");
        m.put("common.open", "Открыть");
        m.put("common.close", "Закрыть");
        m.put("common.cancel", "Отмена");

        m.put("titlebar.minimize", "Свернуть");
        m.put("titlebar.maximize", "Развернуть");
        m.put("titlebar.restore", "Восстановить");
        m.put("titlebar.close", "Закрыть");

        m.put("screen.menu", "Главное меню");
        m.put("screen.settings", "Настройки");
        m.put("screen.editor", "Конструктор существ");
        m.put("screen.sandbox", "Физическая песочница");
        m.put("screen.lab", "Лаборатория эволюции");
        m.put("screen.hall", "Зал славы");

        m.put("settings.title", "Настройки");
        m.put("settings.subtitle", "Интерфейс, данные и шрифты");
        m.put("settings.interface", "Интерфейс");
        m.put("settings.lang", "Язык интерфейса");
        m.put("settings.scale", "Масштаб интерфейса");
        m.put("settings.accent", "Акцентный цвет");
        m.put("settings.storage", "Данные");
        m.put("settings.storage.path", "Папка сохранений");
        m.put("settings.storage.hint",
                "Здесь хранятся настройки, чертежи, геномы и прогресс обучения. Папку можно переносить вместе с программой.");
        m.put("settings.openFolder", "Открыть папку");
        m.put("settings.reset", "Сбросить настройки");
        m.put("settings.resetDone", "Настройки сброшены");
        m.put("settings.fonts", "Шрифты");
        m.put("settings.fonts.mode", "Шрифт интерфейса");
        m.put("settings.fonts.bundled", "Встроенный");
        m.put("settings.fonts.system", "Системный");
        m.put("settings.fonts.systemActive",
                "Включён системный шрифт. Встроенный шрифт и шрифты из папки fonts отключены.");
        m.put("toast.fontChanged", "Шрифт изменён");
        m.put("settings.fonts.loaded", "Загружено семейств: %s");
        m.put("settings.fonts.families", "Семейства");
        m.put("settings.fonts.none",
                "Внешние шрифты не найдены — используется системный. Добавьте .ttf или .otf в папку fonts рядом с программой.");
        m.put("settings.about", "О программе");
        m.put("settings.about.version", "Версия");
        m.put("settings.about.author", "Автор");
        m.put("settings.about.github", "GitHub");
        m.put("settings.about.java", "Java");
        m.put("settings.about.os", "Система");
        m.put("settings.about.memory", "Память");
        m.put("settings.about.license", "Лицензия");
        m.put("settings.fallback", "Папка программы недоступна для записи — данные сохраняются в %s");
        m.put("settings.portable", "Портативный режим: все данные рядом с программой");
        m.put("settings.langChanged", "Язык: Русский");

        m.put("accent.teal", "Бирюза");
        m.put("accent.cyan", "Небо");
        m.put("accent.lime", "Лайм");
        m.put("accent.amber", "Янтарь");
        m.put("accent.violet", "Сирень");

        m.put("sandbox.subtitle", "Детерминированный движок: твёрдые тела, контакты, шарниры и мышцы");
        m.put("sandbox.pause", "Пауза");
        m.put("sandbox.play", "Продолжить");
        m.put("sandbox.step", "Шаг");
        m.put("sandbox.reset", "Сброс");
        m.put("sandbox.spawnBox", "Ящик");
        m.put("sandbox.spawnBall", "Шар");
        m.put("sandbox.overlay.contacts", "Контакты");
        m.put("sandbox.overlay.joints", "Связи");
        m.put("sandbox.overlay.aabbs", "AABB");
        m.put("sandbox.sim", "СИМУЛЯЦИЯ");
        m.put("sandbox.running", "ИДЁТ");
        m.put("sandbox.paused", "ПАУЗА");
        m.put("sandbox.row.time", "Время");
        m.put("sandbox.row.bodies", "Тела");
        m.put("sandbox.row.contacts", "Контакты");
        m.put("sandbox.row.joints", "Связи");
        m.put("sandbox.row.steps", "Шаги");
        m.put("sandbox.row.fps", "FPS");
        m.put("sandbox.row.hash", "Хеш");
        m.put("sandbox.hint", "перетаскивание — панорама · колесо — масштаб");

        m.put("editor.subtitle", "Тело из деталей, жёсткие кости, шарниры и мышцы");
        m.put("editor.blueprint", "ЧЕРТЁЖ");
        m.put("editor.name.placeholder", "Название чертежа");
        m.put("editor.untitled", "Без названия");
        m.put("editor.save", "Сохранить");
        m.put("editor.new", "Новый");
        m.put("editor.test", "Тест");
        m.put("editor.stop", "Стоп");
        m.put("editor.tab.props", "Свойства");
        m.put("editor.tab.library", "Библиотека");
        m.put("editor.presets", "ПРЕСЕТЫ");
        m.put("editor.library", "БИБЛИОТЕКА");
        m.put("editor.properties", "СВОЙСТВА");
        m.put("editor.library.empty", "Сохранённых чертежей пока нет");
        m.put("editor.selection.empty", "Нажмите на деталь или связь, чтобы увидеть её свойства.");
        m.put("editor.stats", "%s деталей · %s связей");
        m.put("editor.summary.kind", "Тип");
        m.put("editor.summary.length", "Длина");
        m.put("editor.summary.parts", "Детали");
        m.put("editor.prop.width", "Ширина");
        m.put("editor.prop.height", "Высота");
        m.put("editor.prop.angle", "Угол");
        m.put("editor.prop.density", "Плотность");
        m.put("editor.prop.min", "Сжатие");
        m.put("editor.prop.max", "Растяжение");
        m.put("editor.prop.strength", "Сила");
        m.put("editor.prop.range", "Диапазон шарнира");
        m.put("editor.prop.limit", "Ограничить угол");
        m.put("editor.action.duplicate", "Дубль");
        m.put("editor.action.mirror", "Отразить");
        m.put("editor.action.delete", "Удалить");
        m.put("editor.tool.select", "Выбор");
        m.put("editor.tool.box", "Прямоугольник");
        m.put("editor.tool.circle", "Круг");
        m.put("editor.tool.triangle", "Треугольник");
        m.put("editor.tool.bone", "Кость");
        m.put("editor.tool.muscle", "Мышца");
        m.put("editor.tool.hinge", "Шарнир");
        m.put("editor.tool.erase", "Ластик");
        m.put("editor.chip.grid", "Сетка");
        m.put("editor.chip.snap", "Привязка");
        m.put("editor.chip.symmetry", "Симметрия");
        m.put("editor.hint", "1–8 — инструменты · колесо — масштаб · Ctrl+Z — отмена · F — тест");
        m.put("editor.hint.test", "Перетаскивание — панорама · мышцы сокращаются автоматически");
        m.put("editor.zoom", "МАСШТАБ");
        m.put("editor.test.title", "ТЕСТ ФИЗИКИ");
        m.put("editor.test.running", "ИДЁТ");
        m.put("editor.toast.saved", "Чертёж сохранён");
        m.put("editor.toast.saveFailed", "Не удалось сохранить чертёж");
        m.put("editor.toast.loaded", "Открыт: %s");
        m.put("editor.toast.loadFailed", "Не удалось открыть чертёж");
        m.put("editor.toast.deleted", "Чертёж удалён");
        m.put("editor.toast.new", "Новый чертёж");
        m.put("editor.toast.preset", "Пресет: %s");
        m.put("editor.toast.limit", "Достигнут лимит деталей");
        m.put("editor.toast.noParts", "Сначала добавьте хотя бы одну деталь");
        m.put("editor.preset.biped.name", "Двуног");
        m.put("editor.preset.biped.desc", "Таз, две ноги, руки и голова");
        m.put("editor.preset.worm.name", "Червь");
        m.put("editor.preset.worm.desc", "Шесть сегментов на шарнирах");
        m.put("editor.preset.hopper.name", "Прыгун");
        m.put("editor.preset.hopper.desc", "Мощная задняя лапа");
        m.put("editor.preset.spider.name", "Паук");
        m.put("editor.preset.spider.desc", "Шесть лап вокруг тела");

        m.put("lab.subtitle", "Нейросети учатся двигаться — поколение за поколением");
        m.put("lab.header.meta", "%s · %s");
        m.put("lab.goal.run", "Бег");
        m.put("lab.goal.sprint", "Спринт");
        m.put("lab.goal.jump", "Прыжок");
        m.put("lab.goal.balance", "Баланс");
        m.put("lab.training", "ОБУЧЕНИЕ");
        m.put("lab.creature", "Существо");
        m.put("lab.goal", "Цель");
        m.put("lab.population", "Популяция");
        m.put("lab.hidden", "Нейроны скрытого слоя");
        m.put("lab.mutation", "Мутации");
        m.put("lab.trial", "Длительность испытания");
        m.put("lab.speed", "Скорость симуляции");
        m.put("lab.start", "Начать обучение");
        m.put("lab.pause", "Пауза");
        m.put("lab.reset", "Сброс");
        m.put("lab.status.ready", "готово");
        m.put("lab.status.running", "обучение");
        m.put("lab.status.paused", "пауза");
        m.put("lab.stat.generation", "ПОКОЛЕНИЕ");
        m.put("lab.stat.individual", "ОСОБЬ");
        m.put("lab.stat.best", "ЛУЧШИЙ");
        m.put("lab.stat.record", "РЕКОРД");
        m.put("lab.chart.title", "ПРОГРЕСС ОБУЧЕНИЯ");
        m.put("lab.chart.best", "лучший");
        m.put("lab.chart.avg", "средний");
        m.put("lab.chart.empty", "Запустите обучение, чтобы увидеть график");
        m.put("lab.chart.generations", "поколения");
        m.put("lab.view.generation", "поколение %d · особь %d / %d");
        m.put("lab.view.distance", "Пройдено");
        m.put("lab.view.time", "Время");
        m.put("lab.view.fitness", "Приспособленность");
        m.put("lab.view.start", "СТАРТ");
        m.put("lab.view.startHint", "Нажмите «Начать обучение» или пробел");
        m.put("lab.view.record", "НОВЫЙ РЕКОРД");
        m.put("lab.net.title", "МОЗГ");
        m.put("lab.net.inputs", "входы");
        m.put("lab.net.hidden", "скрытый");
        m.put("lab.net.outputs", "мышцы");
        m.put("lab.progress.auto", "Прогресс сохраняется автоматически в Save/progress");
        m.put("lab.progress.saved", "Прогресс сохранён");
        m.put("lab.progress.continued", "Обучение продолжено с поколения %d");
        m.put("lab.toast.reset", "Обучение сброшено");
        m.put("lab.toast.resetConfirm", "Нажмите «Сброс» ещё раз, чтобы начать заново");
        m.put("lab.toast.applied", "Параметры применены — новое обучение");
        m.put("lab.toast.noParts", "У существа нет деталей");
        m.put("lab.toast.noMuscles", "Добавьте хотя бы одну мышцу в конструкторе");
        m.put("lab.toast.loadFailed", "Не удалось загрузить чертёж");
        m.put("lab.unit.m", "м");
        m.put("lab.unit.s", "с");
        m.put("lab.settings.open", "Существа и цели");
        m.put("lab.settings.title", "Существа и цели");
        m.put("lab.settings.subtitle", "Чертёж, цель и параметры эволюции");
        m.put("lab.settings.summary", "%s · %s");
        m.put("lab.settings.details", "%d особей · %d нейронов · %d%% мутации · %d с");
        m.put("lab.settings.done", "Готово");
        m.put("lab.settings.creatureHint", "Стрелки листают чертежи");
        m.put("lab.individuals.button", "Особи · %d");
        m.put("lab.individuals.title", "Особи поколения");
        m.put("lab.individuals.subtitle", "Поколение %d · нажмите на особь, чтобы увидеть её мозг и результаты");
        m.put("lab.individuals.empty", "Начните обучение, чтобы увидеть особей");
        m.put("lab.individuals.best", "К лучшему");
        m.put("lab.individuals.close", "Закрыть");
        m.put("lab.individuals.page", "%d–%d из %d");
        m.put("lab.individuals.rank", "место %d");
        m.put("lab.individuals.leader", "лидер");
        m.put("lab.focus.auto", "Лучший всегда виден");
        m.put("lab.focus.manual", "Ручной выбор");
        m.put("lab.ghost", "Прозрачность остальных");
        m.put("lab.view.focus.best", "поколение %d · лучший %d / %d");
        m.put("lab.view.focus.manual", "поколение %d · особь %d / %d");
        m.put("lab.view.rank", "Место");
        m.put("lab.stat.focus", "ФОКУС");
        m.put("lab.rank.value", "%d / %d");

        m.put("hall.subtitle", "Чемпионы лаборатории — лучший геном для каждой цели");
        m.put("hall.total", "Всего: %d");
        m.put("hall.champions", "ЧЕМПИОНЫ");
        m.put("hall.filter.all", "Все");
        m.put("hall.filter.empty", "Для этой цели чемпионов пока нет");
        m.put("hall.select.empty", "Нет чемпионов для выбранной цели");
        m.put("hall.fitness", "ПРИСПОСОБЛЕННОСТЬ");
        m.put("hall.generationShort", "поколение %d");
        m.put("hall.preview", "ФОРМА ЧЕМПИОНА");
        m.put("hall.preview.meta", "%d деталей · %d мышц");
        m.put("hall.stat.generation", "ПОКОЛЕНИЕ");
        m.put("hall.stat.parts", "ДЕТАЛИ");
        m.put("hall.stat.muscles", "МЫШЦЫ");
        m.put("hall.stat.neurons", "НЕЙРОНЫ");
        m.put("hall.stat.trial", "ИСПЫТАНИЕ");
        m.put("hall.stat.saved", "СОХРАНЁН");
        m.put("hall.brain", "СТРУКТУРА МОЗГА");
        m.put("hall.history", "ИСТОРИЯ ОБУЧЕНИЯ");
        m.put("hall.history.best", "лучший");
        m.put("hall.history.avg", "средний");
        m.put("hall.history.empty", "История появится после обучения");
        m.put("hall.action.editor", "В конструктор");
        m.put("hall.action.lab", "В лабораторию");
        m.put("hall.delete", "Удалить");
        m.put("hall.delete.confirm", "Точно?");
        m.put("hall.delete.arm", "Нажмите «Удалить» ещё раз, чтобы подтвердить");
        m.put("hall.delete.done", "Чемпион удалён");
        m.put("hall.delete.failed", "Не удалось удалить чемпиона");
        m.put("hall.exported", "Чемпион открыт в конструкторе");
        m.put("hall.range", "%d–%d из %d");
        m.put("hall.scroll", "колесо — прокрутка");
        m.put("hall.empty.title", "Пока пусто");
        m.put("hall.empty.text",
                "Обучите существо в лаборатории эволюции — лучший геном для каждой цели появится здесь.");
        m.put("hall.empty.lab", "Открыть лабораторию");
        m.put("hall.empty.path", "Чемпионы сохраняются в Save/champions");

        m.put("toast.lang", "Язык: Русский");
        m.put("toast.saved", "Сохранено");
        m.put("toast.openFailed", "Не удалось открыть папку");
        return m;
    }

    private static Map<String, String> en() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("app.name", "JAVEvolution");
        m.put("app.tagline", "Creature evolution");
        m.put("app.tagline.caps", "CREATURE EVOLUTION");
        m.put("app.description",
                "Build a body from shapes, pick a goal — and neural networks will teach it to move.");
        m.put("app.chip.physics", "PHYSICS");
        m.put("app.chip.neural", "NEURAL NETS");
        m.put("app.chip.evolution", "EVOLUTION");
        m.put("app.version", "Version %s");
        m.put("app.wip", "IN DEVELOPMENT");

        m.put("menu.section", "MAIN MENU");
        m.put("menu.editor.title", "Creature Builder");
        m.put("menu.editor.desc", "Shapes, bones and muscles on a grid");
        m.put("menu.sandbox.title", "Physics Sandbox");
        m.put("menu.sandbox.desc", "Bodies, contacts, joints and muscles");
        m.put("menu.lab.title", "Evolution Lab");
        m.put("menu.lab.desc", "Goals, generations and natural selection");
        m.put("menu.hall.title", "Hall of Fame");
        m.put("menu.hall.desc", "Best creatures and their genomes");
        m.put("menu.settings.title", "Settings");
        m.put("menu.settings.desc", "Language, scale, fonts and data");
        m.put("menu.exit.title", "Quit");
        m.put("menu.exit.desc", "Close the application");
        m.put("menu.hint", "Works offline · all data stays next to the app");
        m.put("menu.version", "JAVEvolution %s");
        m.put("menu.author", "ProjectBox · github.com/ProjectBox-dev");

        m.put("common.back", "Back");
        m.put("common.backToMenu", "Back to main menu");
        m.put("common.open", "Open");
        m.put("common.close", "Close");
        m.put("common.cancel", "Cancel");

        m.put("titlebar.minimize", "Minimize");
        m.put("titlebar.maximize", "Maximize");
        m.put("titlebar.restore", "Restore");
        m.put("titlebar.close", "Close");

        m.put("screen.menu", "Main menu");
        m.put("screen.settings", "Settings");
        m.put("screen.editor", "Creature Builder");
        m.put("screen.sandbox", "Physics Sandbox");
        m.put("screen.lab", "Evolution Lab");
        m.put("screen.hall", "Hall of Fame");

        m.put("settings.title", "Settings");
        m.put("settings.subtitle", "Interface, data and fonts");
        m.put("settings.interface", "Interface");
        m.put("settings.lang", "Interface language");
        m.put("settings.scale", "Interface scale");
        m.put("settings.accent", "Accent color");
        m.put("settings.storage", "Data");
        m.put("settings.storage.path", "Save folder");
        m.put("settings.storage.hint",
                "Settings, blueprints, genomes and training progress live here. You can move this folder together with the app.");
        m.put("settings.openFolder", "Open folder");
        m.put("settings.reset", "Reset settings");
        m.put("settings.resetDone", "Settings reset");
        m.put("settings.fonts", "Fonts");
        m.put("settings.fonts.mode", "Interface font");
        m.put("settings.fonts.bundled", "Bundled");
        m.put("settings.fonts.system", "System");
        m.put("settings.fonts.systemActive",
                "System font is on. The bundled font and fonts from the fonts folder are disabled.");
        m.put("toast.fontChanged", "Font changed");
        m.put("settings.fonts.loaded", "Families loaded: %s");
        m.put("settings.fonts.families", "Families");
        m.put("settings.fonts.none",
                "No custom fonts found — the system font is used. Drop .ttf or .otf files into the fonts folder next to the app.");
        m.put("settings.about", "About");
        m.put("settings.about.version", "Version");
        m.put("settings.about.author", "Author");
        m.put("settings.about.github", "GitHub");
        m.put("settings.about.java", "Java");
        m.put("settings.about.os", "System");
        m.put("settings.about.memory", "Memory");
        m.put("settings.about.license", "License");
        m.put("settings.fallback", "The program folder is not writable — data is stored in %s");
        m.put("settings.portable", "Portable mode: all data stays next to the app");
        m.put("settings.langChanged", "Language: English");

        m.put("accent.teal", "Teal");
        m.put("accent.cyan", "Sky");
        m.put("accent.lime", "Lime");
        m.put("accent.amber", "Amber");
        m.put("accent.violet", "Violet");

        m.put("sandbox.subtitle", "Deterministic engine: rigid bodies, contacts, joints and muscles");
        m.put("sandbox.pause", "Pause");
        m.put("sandbox.play", "Resume");
        m.put("sandbox.step", "Step");
        m.put("sandbox.reset", "Reset");
        m.put("sandbox.spawnBox", "Box");
        m.put("sandbox.spawnBall", "Ball");
        m.put("sandbox.overlay.contacts", "Contacts");
        m.put("sandbox.overlay.joints", "Joints");
        m.put("sandbox.overlay.aabbs", "AABB");
        m.put("sandbox.sim", "SIMULATION");
        m.put("sandbox.running", "RUNNING");
        m.put("sandbox.paused", "PAUSED");
        m.put("sandbox.row.time", "Time");
        m.put("sandbox.row.bodies", "Bodies");
        m.put("sandbox.row.contacts", "Contacts");
        m.put("sandbox.row.joints", "Joints");
        m.put("sandbox.row.steps", "Steps");
        m.put("sandbox.row.fps", "FPS");
        m.put("sandbox.row.hash", "Hash");
        m.put("sandbox.hint", "drag to pan · wheel to zoom");

        m.put("editor.subtitle", "A body of shapes, rigid bones, hinges and muscles");
        m.put("editor.blueprint", "BLUEPRINT");
        m.put("editor.name.placeholder", "Blueprint name");
        m.put("editor.untitled", "Untitled");
        m.put("editor.save", "Save");
        m.put("editor.new", "New");
        m.put("editor.test", "Test");
        m.put("editor.stop", "Stop");
        m.put("editor.tab.props", "Properties");
        m.put("editor.tab.library", "Library");
        m.put("editor.presets", "PRESETS");
        m.put("editor.library", "LIBRARY");
        m.put("editor.properties", "PROPERTIES");
        m.put("editor.library.empty", "No saved blueprints yet");
        m.put("editor.selection.empty", "Click a part or a connection to see its properties.");
        m.put("editor.stats", "%s parts · %s connections");
        m.put("editor.summary.kind", "Type");
        m.put("editor.summary.length", "Length");
        m.put("editor.summary.parts", "Parts");
        m.put("editor.prop.width", "Width");
        m.put("editor.prop.height", "Height");
        m.put("editor.prop.angle", "Angle");
        m.put("editor.prop.density", "Density");
        m.put("editor.prop.min", "Contraction");
        m.put("editor.prop.max", "Extension");
        m.put("editor.prop.strength", "Strength");
        m.put("editor.prop.range", "Hinge range");
        m.put("editor.prop.limit", "Limit angle");
        m.put("editor.action.duplicate", "Duplicate");
        m.put("editor.action.mirror", "Mirror");
        m.put("editor.action.delete", "Delete");
        m.put("editor.tool.select", "Select");
        m.put("editor.tool.box", "Rectangle");
        m.put("editor.tool.circle", "Circle");
        m.put("editor.tool.triangle", "Triangle");
        m.put("editor.tool.bone", "Bone");
        m.put("editor.tool.muscle", "Muscle");
        m.put("editor.tool.hinge", "Hinge");
        m.put("editor.tool.erase", "Eraser");
        m.put("editor.chip.grid", "Grid");
        m.put("editor.chip.snap", "Snap");
        m.put("editor.chip.symmetry", "Symmetry");
        m.put("editor.hint", "1–8 — tools · wheel — zoom · Ctrl+Z — undo · F — test");
        m.put("editor.hint.test", "Drag to pan · muscles contract automatically");
        m.put("editor.zoom", "ZOOM");
        m.put("editor.test.title", "PHYSICS TEST");
        m.put("editor.test.running", "RUNNING");
        m.put("editor.toast.saved", "Blueprint saved");
        m.put("editor.toast.saveFailed", "Could not save the blueprint");
        m.put("editor.toast.loaded", "Opened: %s");
        m.put("editor.toast.loadFailed", "Could not open the blueprint");
        m.put("editor.toast.deleted", "Blueprint deleted");
        m.put("editor.toast.new", "New blueprint");
        m.put("editor.toast.preset", "Preset: %s");
        m.put("editor.toast.limit", "Part limit reached");
        m.put("editor.toast.noParts", "Add at least one part first");
        m.put("editor.preset.biped.name", "Biped");
        m.put("editor.preset.biped.desc", "Hips, two legs, arms and a head");
        m.put("editor.preset.worm.name", "Worm");
        m.put("editor.preset.worm.desc", "Six segments on hinges");
        m.put("editor.preset.hopper.name", "Hopper");
        m.put("editor.preset.hopper.desc", "A powerful rear leg");
        m.put("editor.preset.spider.name", "Spider");
        m.put("editor.preset.spider.desc", "Six legs around the body");

        m.put("lab.subtitle", "Neural networks learn to move — generation after generation");
        m.put("lab.header.meta", "%s · %s");
        m.put("lab.goal.run", "Run");
        m.put("lab.goal.sprint", "Sprint");
        m.put("lab.goal.jump", "Jump");
        m.put("lab.goal.balance", "Balance");
        m.put("lab.training", "TRAINING");
        m.put("lab.creature", "Creature");
        m.put("lab.goal", "Goal");
        m.put("lab.population", "Population");
        m.put("lab.hidden", "Hidden neurons");
        m.put("lab.mutation", "Mutation");
        m.put("lab.trial", "Trial duration");
        m.put("lab.speed", "Simulation speed");
        m.put("lab.start", "Start training");
        m.put("lab.pause", "Pause");
        m.put("lab.reset", "Reset");
        m.put("lab.status.ready", "ready");
        m.put("lab.status.running", "training");
        m.put("lab.status.paused", "paused");
        m.put("lab.stat.generation", "GENERATION");
        m.put("lab.stat.individual", "INDIVIDUAL");
        m.put("lab.stat.best", "BEST");
        m.put("lab.stat.record", "RECORD");
        m.put("lab.chart.title", "TRAINING PROGRESS");
        m.put("lab.chart.best", "best");
        m.put("lab.chart.avg", "average");
        m.put("lab.chart.empty", "Start training to see the chart");
        m.put("lab.chart.generations", "generations");
        m.put("lab.view.generation", "generation %d · individual %d / %d");
        m.put("lab.view.distance", "Distance");
        m.put("lab.view.time", "Time");
        m.put("lab.view.fitness", "Fitness");
        m.put("lab.view.start", "START");
        m.put("lab.view.startHint", "Press “Start training” or Space");
        m.put("lab.view.record", "NEW RECORD");
        m.put("lab.net.title", "BRAIN");
        m.put("lab.net.inputs", "inputs");
        m.put("lab.net.hidden", "hidden");
        m.put("lab.net.outputs", "muscles");
        m.put("lab.progress.auto", "Progress is saved automatically to Save/progress");
        m.put("lab.progress.saved", "Progress saved");
        m.put("lab.progress.continued", "Training resumed from generation %d");
        m.put("lab.toast.reset", "Training reset");
        m.put("lab.toast.resetConfirm", "Press “Reset” again to start over");
        m.put("lab.toast.applied", "Settings applied — new training");
        m.put("lab.toast.noParts", "The creature has no parts");
        m.put("lab.toast.noMuscles", "Add at least one muscle in the builder");
        m.put("lab.toast.loadFailed", "Could not load the blueprint");
        m.put("lab.unit.m", "m");
        m.put("lab.unit.s", "s");
        m.put("lab.settings.open", "Creatures & goals");
        m.put("lab.settings.title", "Creatures & goals");
        m.put("lab.settings.subtitle", "Blueprint, goal and evolution parameters");
        m.put("lab.settings.summary", "%s · %s");
        m.put("lab.settings.details", "%d individuals · %d neurons · %d%% mutation · %ds");
        m.put("lab.settings.done", "Done");
        m.put("lab.settings.creatureHint", "Use the arrows to browse blueprints");
        m.put("lab.individuals.button", "Individuals · %d");
        m.put("lab.individuals.title", "Generation individuals");
        m.put("lab.individuals.subtitle", "Generation %d · click an individual to inspect its brain and results");
        m.put("lab.individuals.empty", "Start training to see the individuals");
        m.put("lab.individuals.best", "Go to best");
        m.put("lab.individuals.close", "Close");
        m.put("lab.individuals.page", "%d–%d of %d");
        m.put("lab.individuals.rank", "rank %d");
        m.put("lab.individuals.leader", "leader");
        m.put("lab.focus.auto", "Always highlight the best");
        m.put("lab.focus.manual", "Manual selection");
        m.put("lab.ghost", "Opacity of the others");
        m.put("lab.view.focus.best", "generation %d · best %d / %d");
        m.put("lab.view.focus.manual", "generation %d · individual %d / %d");
        m.put("lab.view.rank", "Rank");
        m.put("lab.stat.focus", "FOCUS");
        m.put("lab.rank.value", "%d / %d");

        m.put("hall.subtitle", "Lab champions — the best genome for every goal");
        m.put("hall.total", "Total: %d");
        m.put("hall.champions", "CHAMPIONS");
        m.put("hall.filter.all", "All");
        m.put("hall.filter.empty", "No champions for this goal yet");
        m.put("hall.select.empty", "No champions for the selected goal");
        m.put("hall.fitness", "FITNESS");
        m.put("hall.generationShort", "generation %d");
        m.put("hall.preview", "CHAMPION SHAPE");
        m.put("hall.preview.meta", "%d parts · %d muscles");
        m.put("hall.stat.generation", "GENERATION");
        m.put("hall.stat.parts", "PARTS");
        m.put("hall.stat.muscles", "MUSCLES");
        m.put("hall.stat.neurons", "NEURONS");
        m.put("hall.stat.trial", "TRIAL");
        m.put("hall.stat.saved", "SAVED");
        m.put("hall.brain", "BRAIN STRUCTURE");
        m.put("hall.history", "TRAINING HISTORY");
        m.put("hall.history.best", "best");
        m.put("hall.history.avg", "average");
        m.put("hall.history.empty", "History will appear after training");
        m.put("hall.action.editor", "Open in builder");
        m.put("hall.action.lab", "To the lab");
        m.put("hall.delete", "Delete");
        m.put("hall.delete.confirm", "Sure?");
        m.put("hall.delete.arm", "Press “Delete” again to confirm");
        m.put("hall.delete.done", "Champion deleted");
        m.put("hall.delete.failed", "Could not delete the champion");
        m.put("hall.exported", "Champion opened in the builder");
        m.put("hall.range", "%d–%d of %d");
        m.put("hall.scroll", "wheel to scroll");
        m.put("hall.empty.title", "Nothing here yet");
        m.put("hall.empty.text",
                "Train a creature in the evolution lab — the best genome for each goal will appear here.");
        m.put("hall.empty.lab", "Open the lab");
        m.put("hall.empty.path", "Champions are stored in Save/champions");

        m.put("toast.lang", "Language: English");
        m.put("toast.saved", "Saved");
        m.put("toast.openFailed", "Could not open the folder");
        return m;
    }

    static {
        DICT.put("ru", ru());
        DICT.put("en", en());
    }
}
