JAVEvolution 1.0.0 — портативная сборка
========================================
Автор: ProjectBox — https://github.com/ProjectBox-dev

Запуск: JAVEvolution.exe
Требования: Windows 10/11 (64-bit). Java устанавливать не нужно.
Все данные хранятся в папке "Save" рядом с exe.

Быстрый старт
  1. «Конструктор существ» — соберите тело из фигур и связей.
  2. «Лаборатория эволюции» — выберите чертёж и цель, нажмите «Начать обучение».
  3. Следите за поколениями и графиком; прогресс сохраняется автоматически.
  4. Лучшие геномы попадают в «Зал славы»: там их можно изучить,
     открыть в конструкторе или продолжить обучение в лаборатории.

Экраны и управление
  Конструктор существ
    1–8 — инструменты (выбор, ящик, круг, треугольник, кость, мышца,
    шарнир, ластик). Тяните по холсту, чтобы создать деталь; выберите
    инструмент связи и щёлкните две детали.
    Space или F — тест физики, R — перезапуск теста / сброс камеры,
    G — сетка, M — зеркало, Delete — удалить, стрелки — сдвиг,
    Ctrl+Z / Ctrl+Y — отмена и повтор, Ctrl+S — сохранить,
    Ctrl+D — дублировать. Esc — назад.

  Лаборатория эволюции
    Space — старт/пауза, R — сброс (второе нажатие подтверждает),
    «Существа и цели» — чертёж, цель и параметры обучения,
    «Особи» — карточки всей популяции, ×1 / ×4 / ×10 / ×20 — скорость.

  Физическая песочница
    Space — пауза/продолжить, R — сброс, 1 — ящик, 2 — шар,
    C — контакты, J — связи, B — AABB. Перетаскивание — панорама,
    колесо — масштаб.

  Зал славы
    Фильтр по цели, выбор чемпиона, «В конструктор», «В лабораторию»,
    «Удалить» (второе нажатие подтверждает).

  Общее
    Esc — назад в меню (сначала закрывает открытые панели).
    RU / EN — переключатель языка в главном меню и настройках.

Папка Save
  settings.json   язык, масштаб, акцент, размер окна, шрифты
  blueprints/     чертежи существ (JSON)
  champions/      лучшие геномы (JSON)
  progress/       сохранённый прогресс обучения (JSON)

  Если папка программы недоступна для записи, данные сохраняются в
  %LOCALAPPDATA%\JAVEvolution\Save (приложение сообщит об этом).

Шрифты
  Положите .ttf/.otf/.ttc в папку "fonts" рядом с exe и перезапустите
  приложение. В настройках можно переключиться на системный шрифт.

Сторонние компоненты
  Classic Console Neue (MIT) и среда Java — см. THIRD_PARTY_NOTICES.txt.

Лицензия
  Код приложения — MIT, © 2026 ProjectBox. Полный текст — в LICENSE.

Удаление
  Установка и реестр не используются. Удалите папку программы;
  папку Save удалите отдельно, если данные больше не нужны.

----------------------------------------------------------------------
JAVEvolution 1.0.0 — portable build
----------------------------------------------------------------------
Author: ProjectBox — https://github.com/ProjectBox-dev

Run JAVEvolution.exe. Windows 10/11 x64; Java is not required.
All user data stays in the "Save" folder next to the exe.

Quick start: build a creature, pick it in the evolution lab, train it,
then inspect the best genomes in the hall of fame and continue training.

Controls
  Builder: 1-8 tools, drag to create, click two parts to link;
  Space/F test, R restart, G grid, M mirror, Delete remove,
  arrows nudge, Ctrl+Z/Y undo/redo, Ctrl+S save, Ctrl+D duplicate.
  Lab: Space start/pause, R reset (press twice), speed x1/x4/x10/x20.
  Sandbox: Space pause, R reset, 1 box, 2 ball, C contacts, J joints,
  B AABBs; drag to pan, wheel to zoom.
  Esc returns to the menu (closing open panels first).

Save: settings.json, blueprints/, champions/, progress/.
If the program folder is read-only, data goes to
%LOCALAPPDATA%\JAVEvolution\Save.

Fonts: drop .ttf/.otf/.ttc into "fonts" next to the exe and restart.
Third-party notices: see THIRD_PARTY_NOTICES.txt.
License: application code is MIT, (c) 2026 ProjectBox. Full text in LICENSE.
No installation or registry changes. Delete the folder to uninstall.
