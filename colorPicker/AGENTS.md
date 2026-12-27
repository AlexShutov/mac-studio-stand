# AGENTS.md — правила для агента-разработчика (Java 17 + Swing, слоистая архитектура)

Этот файл — домен-независимый контракт для автоматических агентов и людей.
Он описывает **как** менять код, а не **что** делает приложение. Доменные правила
и формат данных описаны в коде и [`README.md`](README.md).

## 0. Проект и рабочая папка

- Рабочая папка приложения: `colorPicker` (проект `C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\colorPicker`).
- Пакет: `ru.macstudio.colorpicker`, точка входа `ColorPickerApp` (остаётся в корне,
  `Main-Class` fat-jar не менять).
- Сборка: из папки `colorPicker` — `cmd /c build.bat` (или `build.sh`); тесты —
  `.\runtime\bin\java.exe "-Djava.awt.headless=true" -jar "color-picker.jar" --test`;
  GUI-смоук — `.\runtime\bin\java.exe -jar "color-picker.jar" --out "<временный путь>"`.
- Соседние папки `ref_jylos` (клон RGiskard7/jylos) и `_architecture_ref` — **только чтение**;
  работа идёт только внутри `colorPicker`. Реальный пользовательский `colors.json` тестами
  и смоуками не трогать (использовать `--out` во временный путь). `runtime/`, `color-picker.jar`,
  `colors.json` не коммитить.
- Каркас и обоснование архитектуры: [`ARCHITECTURE.md`](ARCHITECTURE.md),
  [`TESTING.md`](TESTING.md), [`BUILD.md`](BUILD.md), отчёт `..\_architecture_ref\ОТЧЕТ.md`,
  референс `..\ref_jylos` (MIT).
- Рендер визуализации: LibGDX 1.14.2 + LWJGL 3.3.3, классы в `presentation.render`; консоль в `presentation` запрещена.
- Визуализация: LibGDX 1.14.2 + LWJGL 3.3.3; ассет `assets/stand.bin` собирается `tools/build_stand_bin.py`; зависимости — `tools/fetch_libs.py`; спецификация — в папке планов `*-stand-vis-*`.
- Роли новых классов визуализации: `*Engine`, `*Renderer`, `*Program`, `*Shaders`, `*Mesh`, `*Listener`, `*Logger` — `presentation.render`; `*Camera`, `*Tonemap`, `*Command`, `*State`, `*Button`, `*ViewState` — `presentation.controller`. Геометрия подставки — `domain.model.StandGeometry` (+ исключение `domain.exception.StandGeometryException`), панели — `presentation.view.StandRenderPanel`/`StandPlaceholderPanel`, CLI-режимы — `app.StandPosterRunner`/`StandSpikeRunner`/`StandTestGeometry`.

## 1. Архитектура в одном абзаце

Приложение делится на три слоя и одну точку сборки:

- `domain` — модель, бизнес-правила, use-case'ы и **порты** (интерфейсы). Не знает
  о Swing, AWT, FlatLaf, файлах, JSON и конкретных хранилищах.
- `data` — адаптеры к внешнему миру: реализация портов (файлы/JSON/встроенные
  наборы данных), маппинг DTO ↔ домен. Не знает о presentation.
- `presentation` — Swing/Java2D: окна, панели, компоненты, контроллер,
  view-model (снимок состояния для отрисовки), тема. Не знает о `data.*`
  и не делает файловый ввод-вывод.
- Корневой класс запуска (`ColorPickerApp`) и пакет `app` — **composition root / CLI**:
  единственное место, где создаются конкретные `data`-реализации и вручную связываются
  с доменом и presentation (constructor injection, без DI-фреймворков и без синглтонов).

Подробности и схема зависимостей: [`ARCHITECTURE.md`](ARCHITECTURE.md).
Правила тестов: [`TESTING.md`](TESTING.md). Сборка: [`BUILD.md`](BUILD.md).

## 2. Направления зависимостей (проверяются guard-тестом)

Разрешено:

- `domain` → только JDK (`java.util`, `java.time`, `java.lang`, `java.math`…).
- `data` → `domain` (модели и порты) + JDK I/O/JSON-утилиты внутри `data`.
- `presentation` → `domain` + собственные классы `presentation`.
- Корневой `ColorPickerApp` и `app` (CLI/composition) → `domain`, `data`, `presentation`, `testing`.
- `testing` → любые слои (только тесты).

Запрещено:

- `domain` импортирует `javax.swing.*`, `java.awt.*`, `com.formdev.*`,
  `java.nio.file.*`, `java.io.*`, `data.*`, `presentation.*`.
- `data` импортирует `presentation.*`, `javax.swing.*`, `java.awt.*`, `com.formdev.*`.
- `presentation` импортирует `data.*` (конкретные репозитории создаются только в корне/app).
- Слой `domain` или `data` вызывает `System.out`/`System.err` для бизнес-логики
  (допустимо только в CLI/точке входа и в `testing`).
- `presentation` не вызывает `System.out`/`System.err` даже в комментариях (guard проверяет
  текстовое вхождение); GL-вызовы и LibGDX — в `presentation.render`.
- Пакетная сборка wildcard-импортов (`import ...*;`) запрещена; один public top-level
  класс на файл, имя файла = имени класса.

Если правило нарушено — исправляй архитектуру (перенеси зависимость за порт),
а не ослабляй guard-тест (`testing.ArchitectureGuard`).

## 3. Именование ролей (единый словарь)

| Роль | Где лежит | Что означает |
|------|-----------|--------------|
| `*App`, `*Launcher` | корень | точка входа и ручная сборка зависимостей |
| `Cli*` | `app` | разбор аргументов и CLI-режимы (`--test`, `--example`, `--help`) |
| `*Model`, `*Value`, `*State`, `*Entry`, `*Color`, `*Role` | `domain.model` | неизменяемые значения и агрегаты состояния (`MainColorRole` — 5 основных ролей-цветов) |
| `*Service`, `*Policy`, `*UseCase` | `domain.service` | бизнес-правила и сценарии использования |
| `*Repository`, `*Source`, `*Port` | `domain.port` | интерфейс-порт, реализуемый в `data` |
| `*Repository`, `*Source`, `*Mapper`, `Json` | `data.*` | адаптер к файлам/JSON/встроенным данным |
| `*Controller` | `presentation.controller` | обработка действий пользователя, вызов сервисов, обновление view-model; не содержит Swing-виджетов и не строит UI |
| `*ViewModel`, `*ViewState`, `StatusMessage`, `ColorInputParser`, `RussianPlural` | `presentation.controller` | презентационная логика без Swing (тестируется headless) |
| `*Engine`, `*Renderer`, `*Program`, `*Shaders`, `*Mesh`, `*Fbo` (`StandTargets` — `*Targets`), `*Listener`, `*Logger` | `presentation.render` | рендер LibGDX/LWJGL: движок, сцена, шейдеры, меш, цели кадра, колбэки и лог движка |
| `*Camera`, `*Tonemap`, `*Command`, `*State`, `*Button`, `*ViewState` | `presentation.controller` | логика визуализации без Swing/GL: камера, тонмаппинг, команды движка, состояние вращения, кнопки и view-state |
| `*Host`, `*Window` | `presentation.view` | хосты и отдельные окна Swing (пристыковка/отстыковка визуализации) |
| `*View`, `*Frame`, `*Panel`, `*Card`, `*Bar`, `*Factory` | `presentation.view` | Swing-окно/панель/карточка/диалог |
| кнопки, свотчи, плитки, layout-панели, `*Container`, `*Strategy`, `*Layout` | `presentation.view.component` | переиспользуемые визуальные элементы и политики раскладки (один public-класс на файл): `ColorGridContainer`, `ColorSequence`, `MainColorsContainer`, `SelectedColorsPanel`, `AdaptiveColorsLayout`, `ColumnStrategy`/`WidthColumnsStrategy`/`FixedColumnsStrategy`, `ColorsOrientationStrategy`/`CapacityOrientationStrategy` |
| `*Theme`, `PaintUtils` | `presentation.theme` / `presentation.view.component` | тема, шрифты, отрисовка; адаптация домен-цвета к типам Swing |
| `*Test` / `SelfTest` / `ArchitectureGuard` | `testing` | самопроверки без GUI |

Правила имён:

- Один публичный top-level класс на файл; имя файла = имени класса.
- Утилитарные классы без состояния — `final` с приватным конструктором.
- Не плодите суффиксы без роли (`*Helper`, `*Utils`, `*Manager`) — выбирайте
  конкретную роль из таблицы выше.
- Исключения домена/данных — unchecked (`RuntimeException`), с осмысленным
  сообщением и причиной (`cause`), если она есть.
- Комментарии и Javadoc — по делу, на русском (как в проекте); не пересказывайте
  очевидный код.

## 4. SOLID и границы ответственности

- **SRP.** Один класс — одна причина изменения. Если класс описывается словами
  «и … и …», разделяйте. Окно не должно знать формат файла; компонент не должен
  знать правила нумерации; репозиторий не должен форматировать текст статуса.
- **OCP/LSP.** Новые варианты поведения добавляйте через порт/стратегию/новый
  адаптер, а не через `switch` по типам в контроллере.
- **ISP.** Порты маленькие и тематические: сохранение состояния,
  источник справочных данных и т. п. — разные интерфейсы, а не один «бог-порт».
- **DIP.** Сервисы и контроллер зависят от интерфейсов/моделей домена;
  конкретные адаптеры и Swing-окно подставляет composition root.

God-классы (`*Frame` > 400 строк, `UiComponents`-сборники) разбирайте по
разделам: построение окна → отдельные view/панели; логика действий →
контроллер/сервис; общие визуальные примитивы → отдельные компоненты.

## 5. Внедрение зависимостей и состояние

- Только constructor injection. Поля `static` для сервисов/репозиториев и
  глобальные синглтоны запрещены (кроме чистой математики/констант).
- Compose root создаёт цепочку один раз:
  `OutputPathResolver → JsonColorStateRepository → PaletteService → ColorSelectionService → ColorPickerController → ColorPickerFrame`.
- Контроллер общается с окном через узкий интерфейс `ColorPickerView` (методы отрисовки),
  окно не вызывает сервисы домена напрямую и не мутирует домен.
- Состояние выбора живёт в домене (агрегат `ColorState` + `SwatchSelection`: `NONE`/`MAIN(role)`/
  `SMALL`/`NEW`), а не в полях виджетов. `ColorState` хранит **5 основных цветов-ролей** `MainColorRole`
  в фиксированном порядке (`BACKLIGHT` «Нижняя подсветка» `↓`, `INFINITY` «Бесконечность» `∞`,
  `CLOSED_DOUBLE_INTEGRAL` «Замкнутый двойной интеграл» `∯`, `LAPLACIAN` «Лапласиан» `∇²`,
  `PARTIAL_DERIVATIVE` «Частная производная» `∂`): `getMainColors()`/`getMainColor(role)`/
  `setMainColor(role, color)`; совместимые `ColorState(AppColor)` и `getMainColor()`/`setMainColor(AppColor)`
  работают с активной ролью (по умолчанию `BACKLIGHT`). Выбор `MAIN(role)` запоминает роль как активную;
  переход в `SMALL`/`NEW` и отмена в `NONE` возвращают правку к последней выбранной роли (по умолчанию
  `BACKLIGHT`). Единственный стейт редактируемого цвета — `editedColor`/`hsv` контроллера/домена; оба
  пикера только отображают переданный HSV и излучают события пользователя. Выбранный слот — цель правки:
  `NONE`/`MAIN(role)` правят цвет активной основной роли (только эту роль), `SMALL` — только элемент
  `selectedColors[index]`, `NEW` — временный pending-цвет нового пустого слота (не сериализуется до
  коммита; при пустом списке начальный pending берётся от цвета активной роли, при непустом — от
  последнего элемента списка). Кнопка «Добавить в список» добавляет цвет активной основной роли.
  Резервное назначение 44 окон при пустом списке — цвет роли `BACKLIGHT`. Виджеты лишь передают
  роли/индексы/события; сервис `editSelectedSlot` возвращает `SlotEdit` с целью `MAIN`+`mainRole`/
  `SELECTED`+индекс/`PENDING`.
- Контракт вью-пикера — публичный интерфейс `presentation.view.component.ColorPicker`
  (`component()`, `showColor(HsvColor)` без события, `setOnColorChanged(Listener)` с
  `Listener.colorChanged(AppColor, HsvColor)`, `selectedColor()`, `selectedHsv()`). Оба пикера —
  honeycomb `HexagonalColorPicker` (300×204: 61 цветная ячейка HSL текущего hue, hue-полоса 24
  гексагональных ячеек 3×8 шаг 15°, серый ряд 6, превью-шестиугольник, ICE-маркеры, клик/драг) и
  адаптивный прямоугольный `ColorPickerPanel` (минимум 230×166, растягивается по ширине, высота постоянна 166; SV 200×150 растёт по ширине, Hue 22×150) и `PaletteCard` — реализуют
  интерфейс. `ColorPickerCard` держит оба как `ColorPicker` (WEST hex, CENTER rect, EAST поля),
  подписывает на один колбэк контроллера и передаёт обоим один и тот же `vm.hsv()` в `showEditedColor`.
  HSL-математика hex-сетки — чистый доменный класс `domain.model.HslColor` (без Swing/IO).
  `PaletteCard` тоже реализует `ColorPicker` и подписана на `onPaletteColorPicked`; клик палитры
  меняет тот же текущий выбранный слот, что и пикеры, без сброса выделения.
- Интерфейс адаптивный: при растягивании окна по ширине растёт только прямоугольный пикер; hex
  (300×204), EAST-превью/поля (232), HEX-поле (116×40) и кнопка (196×40) постоянны. По вертикали
  размеры постоянны (карточки не растягиваются; hex в BoxLayout.Y-обёртке 300×204, rect 166/SV 150,
  EAST 84/110). Минимум окна: фактические декорации фиксируются при создании после `pack()`
  (14×38, `decorationWidth/Height`), ширина контента = max(pref `center`/`header`) = 1076, высота
  preferred корня после `root.validate()` на этой ширине — 918 для wide-ролей → стартовое окно
  1480×956 и `setMinimumSize(1090×956)` ДО показа окна (для 5 ролей карточка списка выросла на 86 px:
  было тело 66 → стало 152). После показа `ComponentListener`/`render` пересчитывают минимум от
  текущего preferred-размера корня: в wide минимальная высота 956, при переходе ролей в vertical
  (высота ролей 260 → карточка 322) и переносах списка минимум растёт (до 1064 для 260), при очистке
  возвращается к 956; меньше минимума окно не сжимается. Прежняя формула декораций
  `height окна − height корня` во время динамического роста давала раздувание минимума — исправлено.
- Слоты выбранных цветов: отрисовка и механизмы выбора одного слота (цвет, глиф роли, ICE-обводка,
  hover, ЛКМ/клавиши/ПКМ, hit-test половин `x < width/2` и `x >= width/2`) — в одном классе `ColorSlot`
  (`MAIN(role)` 64×44 / `SECONDARY` 64×44 / `EMPTY` 64×44; прежний большой слот 96×66 удалён).
  Все три вида используют один общий грид-контейнер `ColorGridContainer` (Composite + Template
  Method: wrap-grid 64×44 с шагами 8/10, высота wrap_content при resize; Strategy колонок
  `ColumnStrategy`: `WidthColumnsStrategy` у `ColorSequence`, `FixedColumnsStrategy` у
  `MainColorsContainer`). `MainColorsContainer`: 5 ролевых слотов, wide — 2 колонки × 3 ряда
  (2+2+1, 136×152), vertical — 1 колонка × 5 рядов (64×260); клик по слоту — `MAIN(role)` и ICE
  только на этой роли. `SelectedColorsCard` держит композит верхнего уровня `SelectedColorsPanel`
  (слева основные роли, через зазор 19 px справа `ColorSequence`; высота тела max(mainH, seqH));
  `AdaptiveColorsLayout` + `ColorsOrientationStrategy`/`CapacityOrientationStrategy`: при
  `slots > colsWide = max(1,(contentWidth−136−19+8)/72)` роли переходят в vertical (отдают ширину
  списку), при `slots ≤ colsWide` возвращаются в wide; порог не зависит от текущей ориентации —
  осцилляции нет. Пустой `ColorSlot` всегда последний в `ColorSequence` (даже при пустом списке) и
  работает в два шага: в покое серый с обводкой, клик выбирает `NEW` (начальный pending-цвет —
  последний элемент списка, иначе цвет активной основной роли, по умолчанию `BACKLIGHT`; без
  добавления и записи файла); в pending слот разделён вертикально — левая половина окрашена
  pending-цветом и обновляется вживую, правая серая, ICE-обводка выделения; ЛКМ по левой половине/
  Enter/Space коммитит pending-цвет в конец списка (дубликаты разрешены) с выделением нового слота
  `SMALL` и немедленным сохранением; ЛКМ по правой половине/Esc отменяет (`NONE`). Pending сбрасывается
  при клике по основному слоту любой роли/другому слоту, кнопке «Добавить в список», перемещении,
  удалении и очистке; клик по палитре — обычный ColorPicker и меняет текущий выбранный слот (включая
  pending), не сбрасывая выделение. `ColorSequence` переносит слоты по строкам (высота по содержимому);
  pending-split раскладку не меняет. Паттерны GoF: Composite, Strategy, Template Method, State,
  Adapter (`ColorPicker`), Observer (listener-колбэки) — подробно в ARCHITECTURE/README.
- Swing-виджеты и таймеры меняются только в EDT (`SwingUtilities.invokeLater`).
- Сохранение — немедленное, синхронное, через сервис/порт репозитория при каждом изменении
  состояния (без кнопки сохранения, таймеров и `dirty`); ошибки ловятся на границе
  presentation и показываются в статусе, не «глотаются» молча.
- Назначение цветов окнам 1–44 показывается карточкой `AssignmentCard` (`SHOW_ASSIGNMENT=true`),
  обновляется из view-model; модель/сервис назначения — в домене.

## 6. Тесты (самописный SelfTest, без JUnit)

- Запуск: `color-picker.jar --test` (или `run_colorPicker.bat --test`), ненулевой код возврата при провале.
- Наборы разделены по слоям: `DomainSelfTest`, `DataSelfTest`, `PresentationSelfTest`,
  `ArchitectureGuard`; агрегатор `SelfTest` печатает `[OK]/[FAIL]` и
  `SELF-TEST RESULT: PASS (N/N tests)` (актуально 64 проверки: 21 доменная, 10 данных,
  27 presentation/компонентов и контроллера, 6 ArchitectureGuard; PASS 64/64).
- Каждый новый/изменённый бизнес-правило или формат данных — покрыт проверкой (включая `HslColor`,
  контракт `ColorPicker`, клики обоих пикеров и единый стейт, pending-новый слот и его hit-test
  половин, перенос `ColorSequence` с 30 цветами + пустым слотом, 5 ролей `MainColorRole` и
  независимую правку ролей, JSON `main_colors` + legacy-миграцию, общий `ColorGridContainer`,
  wide/vertical `MainColorsContainer`, порог адаптации координатора без осцилляции).
- Проверяйте наблюдаемый результат (значение, файл на диске, итоговое состояние),
  а не факт вызова метода. Нижние границы тоже проверяйте (`size >= 1`, а не только `size < N`).
- Тесты изолированы: временные каталоги, не пишут в реальный `colors.json`.
- Guard-тест (`testing.ArchitectureGuard`) проверяет запреты импортов, один public-класс
  на файл, отсутствие wildcard-импортов и статических сервисов.
- Подробный протокол — в [`TESTING.md`](TESTING.md).

## 7. Сборка и запуск

- Проект собирается скриптом `build.bat` / `build.sh` (javac `--release 17`,
  UTF-8, FlatLaf в classpath, fat-jar с `Main-Class` в корневом пакете).
- Новые пакеты внутри `src` подхватываются автоматически — менять скрипт
  сборки не нужно. Manifest/Main-Class не менять без необходимости.
- Не добавляйте внешние зависимости без явной пользы; JSON-утилита и тесты
  уже свои. Если зависимость нужна — обоснуйте и проверьте сборку и запуск.
- После изменений обязательно: сборка → `--test` → проверка запуска GUI
  (без регрессий внешнего вида и действий).
- Перед завершением задачи сверяйтесь с [`ARCHITECTURE.md`](ARCHITECTURE.md)
  и чек-листом из раздела 8.

## 8. Чек-лист перед завершением задачи

1. Класс лежит в правильном слое и назван по роли из таблицы.
2. Нет запрещённых импортов (domain/data/presentation) — guard-тест зелёный.
3. Нет новых god-классов, дублей в корне и статических сервис-локаторов.
4. Ошибки обрабатываются на границе слоя, не молча.
5. Тесты добавлены/обновлены; для изменённого поведения есть «красный → зелёный».
6. `build.bat` (или аналог) проходит; `--test` возвращает PASS; GUI запускается.
7. Изменения не затрагивают чужие файлы/папки без необходимости.
8. Коммит (если разрешён задачей) — короткий, в стиле проекта
   (`refactor:`, `feat:`, `fix:`, `test:`, `docs:`), один смысловой шаг.
9. Git: работа в ветке задачи от `main` (`feat/t...`), коммит и `git push origin <ветка>` на каждый
   осмысленный шаг, после приёмки — merge `--no-ff` в `main`; каждый дефект — строка в журнале багов
   `docs/BUGS.md`.
