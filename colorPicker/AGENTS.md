# AGENTS.md — правила для агента-разработчика (Java 17 + Swing, слоистая архитектура)

Этот файл — домен-независимый контракт для автоматических агентов и людей.
Он описывает **как** менять код, а не **что** делает приложение. Доменные правила
и формат данных описаны в коде и [`README.md`](README.md).

## 0. Проект и рабочая папка

- Рабочая папка приложения: `colorPicker` (проект `C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\colorPicker`).
- Пакет: `ru.macstudio.colorpicker`, точка входа `ColorPickerApp` (остаётся в корне,
  `Main-Class` fat-jar не менять).
- Сборка: из папки `colorPicker` — `./build.sh` (macOS/Linux) или `cmd /c build.bat` (Windows):
  тонкие обёртки над Maven Wrapper (`./mvnw -q -DskipTests package` / `mvnw.cmd`, `pom.xml`,
  `maven-shade-plugin`); тесты — `./run_colorPicker.sh --test` или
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
- Визуализация: LibGDX 1.14.2 + LWJGL 3.3.3; ассет `assets/stand.bin` собирается `tools/build_stand_bin.py`; зависимости — 17 координат Maven Central в `pom.xml` (vendored jar в `lib/` больше нет; лицензии — `lib/LICENSE-*`, `NOTICE-*`); спецификация — в папке планов `*-stand-vis-*`.
- Роли новых классов визуализации: `*Engine`, `*Renderer`, `*Program`, `*Shaders`, `*Mesh`, `*Listener`, `*Logger` — `presentation.render`; `*Camera`, `*Tonemap`, `*Command`, `*State`, `*Button`, `*ViewState` — `presentation.controller`. Геометрия подставки — `domain.model.StandGeometry` и блок освещения `domain.model.StandLighting` (+ исключение `domain.exception.StandGeometryException`), порт — `domain.port.StandGeometrySource`, парсер/источник — `data.asset.StandBinParser`/`StandGeometryBinarySource`, движок — `presentation.render.StandRenderEngine`/`StandSceneRenderer`/`StandShaders`/`StandTargets`/`StandProgram`/`StandGpuMesh`/`StandOverlayMesh`/`StandEngineListener`/`StandEngineLogger`/`StandUiControlsRenderer` (GL-проход Liquid Glass панели кнопок), панели и док — `presentation.view.StandRenderPanel`/`StandControlsBar`/`StandDockHost`/`ColorTablesPanel` (плюс `presentation.view.component.VerticalColumnLayout`; `StandPlaceholderPanel` удалён вместе с заглушкой отстыковки; `StandControlsBar` — осознанное исключение словаря: не-Component владелец ввода/фокуса/тултипов/доступности GL-панели), логика — `presentation.controller.StandCamera`/`StandOrbitPose`/`StandTonemap`/`StandCommand`/`StandRotationState`/`StandControlButton`/`StandRenderViewState`/`StandControlsLayoutState`/`StandUiControlsState`/`SpaceMouseMapper`, SpaceMouse — `domain.model.SpaceMouseSample`/`domain.port.SpaceMouseSource`/`data.input.SpaceMouseReportParser`/`HidSpaceMouseSource`/`app.SpaceMouseProbeRunner` (исключение словаря `SpaceMouseMapper` допустимо, см. T5), пристыковка — `domain.model.DockState`/`domain.port.DockStateRepository`/`data.storage.PreferencesDockStateRepository`, CLI — `app.StandPosterRunner`/`StandTestGeometry` (`StandSpikeRunner` удалён в T4.6). Запуск приложения — `run_colorPicker.bat`; в этой среде `git` не в PATH — полный путь `C:\Users\HOME_PC\Apps\git\cmd\git.exe`.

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
| `*Model`, `*Value`, `*State`, `*Entry`, `*Color`, `*Role`, `*Metrics` | `domain.model` | неизменяемые значения и агрегаты состояния (`MainColorRole` — 5 основных ролей-цветов; `StandControlsMetrics` — параметры GL-панели/HUD/стиля, `defaults()` — fallback, равный ресурсу `assets/stand_controls.properties`) |
| `*Service`, `*Policy`, `*UseCase` | `domain.service` | бизнес-правила и сценарии использования |
| `*Repository`, `*Source`, `*Port` | `domain.port` | интерфейс-порт, реализуемый в `data` |
| `StandControlsMetricsSource` | `domain.port` | порт загрузки параметров GL-панели (`load()`), реализуется в `data.asset` |
| `*Repository`, `*Source`, `*Mapper`, `Json` | `data.*` | адаптер к файлам/JSON/встроенным данным (`PropertiesStandControlsMetricsSource` читает classpath `assets/stand_controls.properties` в UTF-8 с проверкой ключей/чисел/ARGB) |
| `*Controller` | `presentation.controller` | обработка действий пользователя, вызов сервисов, обновление view-model; не содержит Swing-виджетов и не строит UI. Чистая политика границ окна `WindowBoundsController` (старт/восстановление/прижатие к экрану, план dock/compact, минимум окна, выбор экрана) — только математика, без Swing/таймеров |
| `*ViewModel`, `*ViewState`, `StatusMessage`, `ColorInputParser`, `RussianPlural` | `presentation.controller` | презентационная логика без Swing (тестируется headless) |
| `*Engine`, `*Renderer`, `*Program`, `*Shaders`, `*Mesh`, `*Fbo` (`StandTargets` — `*Targets`), `*Listener`, `*Logger` | `presentation.render` | рендер LibGDX/LWJGL: движок, сцена, шейдеры, меш, цели кадра, колбэки и лог движка |
| `*Camera`, `*Tonemap`, `*Command`, `*State`, `*Button`, `*ViewState` | `presentation.controller` | логика визуализации без Swing/GL: камера, тонмаппинг, команды движка, состояние вращения, кнопки и view-state |
| `*Host`, `*Window`, `WindowShell` | `presentation.view` | хосты Swing и контракт окна: отдельные окна (`CardWindowHost`, `StandDockHost`), `CardWindowsHost` (три окна карточек: создание/показ/переключение/закрытие недоступных/синхронизация/тема/иконки/dispose), `WindowBoundsHost` (старт экрана, debounce 350 мс, запись/восстановление границ, dock/compact-планы через `WindowBoundsController`), `ColorTablesHost` (правая колонка + карточки + плашка + `ColorTablesOrchestrator`), `WindowShell` (контракт размера/границ окна для хостов; реализуется `ColorPickerFrame`, позволяет headless-тесты без `JFrame`) |
| `*View`, `*Frame`, `*Panel`, `*Card`, `*Bar`, `*Factory` | `presentation.view` | Swing-окно/панель/карточка/диалог |
| кнопки, свотчи, плитки, layout-панели, `*Container`, `*Strategy`, `*Layout`, `Compressible`, `AdaptiveColumnPanel` | `presentation.view.component` | переиспользуемые визуальные элементы и политики раскладки (один public-класс на файл): `ColorGridContainer`, `ColorSequence`, `MainColorsContainer`, `SelectedColorsPanel`, `AdaptiveColorsLayout`, `ColumnStrategy`/`WidthColumnsStrategy`/`FixedColumnsStrategy`, `ColorsOrientationStrategy`/`CapacityOrientationStrategy`, протокол сжатия `Compressible` (оси HORIZONTAL/VERTICAL, запас/шаг/откат), оркестратор `AdaptiveColumnPanel` с собственным `AdaptiveColumnLayout`, общая стратегия замера `PreferredHeightStrategy`; внутри шапки и плашки фолбэка — MigLayout (зависимость в `pom.xml`) |
| `ColorTablesOrchestrator` | `presentation.view` | оркестратор правой колонки: синхронизирует горизонтальные ступени карточек через `Compressible`, меряет высоты протоколом, решает `ColorPickerLayoutState` и применяет видимость/режимы/метрики/details |
| `WindowLayoutOrchestrator` | `presentation.view` | оркестратор раскладки главного окна: владеет панелями дерева (центр, левая/компактная колонки, панель визуализации, таблицы, шапка), строит docked/compact-дерево через `AdaptiveColumnPanel`, применяет политику правой колонки и закрывает недоступные окна карточек, обновляет active кнопок плашки, запрашивает минимум у окна, ведёт флаг `detailsRequested` и рост контента; окно только пересылает оконные колбэки (`setVisible`, resize/move, dock change, render) |
| `*Theme`, `PaintUtils`, `ThemeAware`, `ThemeRefresh`, `SceneTheme`, `UiTheme` | `presentation.theme` / `presentation.view.component` | тема, токены/шрифты/3D-палитра, рантайм-обновление; `UiTheme` без mutable static, `ThemeRefresh` один рекурсивный проход `applyTheme()` |
| `ThemeModel`, `ThemeCatalogModel`, `ThemeSource`, `ThemeRepository`, `ThemeException` | `domain.model` / `domain.port` / `domain.exception` | тема и каталог тем (неизменяемо), порты загрузки/сохранения выбора, unchecked-ошибка темы |
| `StandControlsMetricsException` | `domain.exception` | unchecked-ошибка загрузки/валидации ресурса параметров GL-панели (отсутствие, неполный набор ключей, нечисловые/вне диапазона значения, битый ARGB) |
| `*ThemeSource`, `*ThemeRepository` | `data.theme` / `data.storage` | адаптеры тем: `PropertiesThemeSource` (classpath `assets/themes/*`, валидация/предупреждения) и `PreferencesThemeRepository` (`macstudio/colorpicker/theme/themeId`) |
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

**God-классы запрещены.** Класс-«бог» (смешивает несколько причин изменения: построение UI,
раскладку/адаптивность, действия пользователя, состояние, сервисы/хранилища; ориентир — окно
`*Frame` > 400 строк либо класс с десятками полей/методов разных ролей) — это дефект архитектуры,
а не техдолг. Как только встречаешь god-класс в задаче — **сразу рефакторишь его**: разбиваешь по
слоям (`domain` / `data` / `presentation` / `app`) и выделяешь ответственности по SRP/ISP/OCP/DIP
с уместными паттернами проектирования (Composite, Strategy, Template Method, State, Command,
Adapter, Observer, Facade, Mediator/оркестратор и т. п.): построение окна → отдельные view/панели;
раскладка и деградация → кастомная вьюгруппа/оркестратор; логика действий → контроллер/сервис;
общие визуальные примитивы → отдельные компоненты. Новое поведение не добавляй в god-класс —
сначала вынеси ответственность в отдельный класс по роли из таблицы имён (не плоди `*Helper`/
`*Utils`/`*Manager`). Рефакторинг — отдельный логический шаг с сохранением поведения и зелёными
тестами.

## 5. Внедрение зависимостей и состояние

- Только constructor injection. Поля `static` для сервисов/репозиториев и
  глобальные синглтоны запрещены (кроме чистой математики/констант).
- Compose root создаёт цепочку один раз:
  `OutputPathResolver → JsonColorStateRepository → PaletteService → ColorSelectionService → ColorPickerController → ColorPickerFrame`.
- **Никаких хардкодов геометрии/цветов — именованные константы и токены темы.** Магические числовые литералы
  в новой/изменённой логике запрещены (кроме структурных индексов 0/1 и API-констант GL — и их по возможности
  называть по смыслу). Настраиваемые размеры панели/кнопок/HUD и визуальный стиль GL-панели живут в
  `colorPicker/assets/stand_controls.properties` (UTF-8, комментарии по-русски), читаются адаптером
  `data.asset.PropertiesStandControlsMetricsSource` через порт `domain.port.StandControlsMetricsSource` в
  неизменяемую модель `domain.model.StandControlsMetrics` (валидация диапазонов; `defaults()` — fallback,
  совпадает с ресурсом; ошибка — `domain.exception.StandControlsMetricsException`). Ресурс загружается один
  раз в composition root `ColorPickerApp` и передаётся конструкторами в `CliRunner`/`StandPosterRunner`,
  `ColorPickerFrame` → `StandDockHost` → `StandRenderPanel`/`StandControlsBar`/`StandControlsLayoutState` и
  `StandRenderEngine` → `StandSceneRenderer` → `StandUiControlsRenderer`; при ошибке загрузки — предупреждение в
  app/CLI и fallback `StandControlsMetrics.defaults()` без падения GUI (presentation не печатает). Размеры и
  стиль панели меняются правкой ресурса без изменения кода; старые конструкторы без метрик делегируют `defaults()`.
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
  `SELECTED`+индекс/`PENDING`. При загрузке `loadOrDefault()` после присвоения состояния во всех исходах
  выделяет активную основную роль (`state.selectMain(state.activeMainRole())`), поэтому на старте
  выделен слот ↓ (`MAIN(BACKLIGHT)`), файл при этом не пишется; сам `SwatchSelection` по умолчанию `NONE`.
- Подсветка палитры/назначения — неизменяемый снимок `HighlightState(paletteIndex, highlightedWindows)`
  в `ColorPickerViewModel.highlight` (`NONE`, `ofPalette`, `ofWindows`, `merge`, `isPaletteHighlighted`,
  `isWindowHighlighted`; валидация индекса ≥−1 и окон 1..44). Правила — Strategy-политики домена:
  `PaletteHighlightPolicy` (первый пресет с тем же RGB, иначе −1; пустая палитра — −1, дубликаты — первый)
  и `AssignmentHighlightPolicy` (`editsMainRole(BACKLIGHT)` → пусто, иначе все окна с тем же RGB);
  `HighlightService` сворачивает цепочку в снимок при каждой пересборке VM. Вьюхи только применяют его:
  `PaletteCard.showHighlight(idx)` ставит рамку свотчу, `AssignmentCard.update(vm)` — флаги плиток,
  `ColorPickerFrame.render`/`CardWindowsHost.syncCardWindows` передаёт его в основную и диалоговые карточки
  (хосты карточек обновляются через `CardWindowsHost.sync`); `PaletteSwatch`
  рисует ICE 2 px + белый кант 1 px. Клик 3D по окну при непустом списке → `SMALL`, знак → `MAIN(role)`,
  корпус/стол/etc или окно при пустом списке → `MAIN(BACKLIGHT)`, фон → без изменений.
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
  EAST 84/110). Окно стартует по полному preferred контенту **без какого-либо `JScrollPane`**:
  правые таблицы (`ColorTablesPanel.MIN_WIDTH=792`, `VerticalColumnLayout` с зазорами 4 px)
  добавляются в `centerPanel` напрямую, палитра — `PaletteStrip` без `Scrollable` и без
  скроллбаров (в окне полос прокрутки нет); `PaletteCard.TITLE_GAP=4`, высота палитры на полной
  ширине ~187–188 px (узкая 8 рядов ~439). Контентные размеры (`COLUMN_SIDE_INSET_TOTAL=36`,
  `HALF_GAP=14`, `COLUMN_TOP_INSET=10`, `COLUMN_BOTTOM_INSET=8`): пристыковано
  `dockedContentWidth = 36 + 14 + 2·max(tablesPreferredWidth, standPref)` (1634 при 792/480),
  ячейка левой/правой колонки 810; левая колонка — `leftColumn` (NORTH шапка 78 px, CENTER
  `standPane` с `EmptyBorder(10,18,8,0)` → визуализация x=18, ширина 792, верх 88), правая —
  `tablesPane` с `EmptyBorder(10,0,8,18)` → таблицы ширина 792, x=824, верх 10 px (без пустой
  полосы над правой колонкой); `centerPanel` — `GridLayout(1,2,14,0)` без своего Border.
  Высота пристыкованного контента = `statusHeight() + 18 + max(tablesHeightForWidth(halfWidth),
  headerHeight() + standPreferredHeight())` (`WindowLayoutOrchestrator.dockedContentHeight(...)`) ≈
  30+18+max(925, 78+420) = 973, окно с декорациями ~1001 (помещается в рабочую область 1079).
  Компактно `compactContentWidth = 36 + tablesPreferredWidth` = 828 (таблицы 792, x=18), шапка
  сверху на всю ширину окна над таблицами (верх таблиц = 78+10=88), высота
  `headerHeight() + 18 + tablesHeightForWidth(tablesWidth) + statusHeight()` ≈ 1051, окно ~1079.
  На экране 1728×1117 (рабочая область 1079 при меню-баре 38) обе высоты помещаются без обрезки.
  Минимум окна = контентный размер + фактические декорации (фиксируются при создании после
  `pack()`, `decorationWidth/Height`), окно может только увеличиваться;
  `enforceMinimumSizeFromLayout` пересчитывает требуемую высоту по эффективной ширине контента не
  меньше базовой ширины режима (`effectiveContentWidth = max(baseContentWidth,
  rootPanel.getWidth())`, таблицы не «толстеют» при live-resize и минимум не прыгает): docked —
  `status + 18 + max(tablesHeight, headerHeight + standPreferredHeight)`, compact —
  `headerHeight + 18 + tablesHeight + status`; поэтому при росте контента (vertical-роли 260,
  добавление цветов в список) окно автоматически подрастает без полос прокрутки, а меньше
  стартового контентного минимума не сжимается. Прежняя формула декораций
  `height окна − height корня` во время динамического роста давала раздувание минимума —
  исправлено. Шапка (`HeaderPanel` с необязательным `IntSupplier fillWidth`) в пристыкованном
  режиме — NORTH `leftColumn` шириной 810, `headerFillWidth()` возвращает `Integer.MAX_VALUE`
  (HeaderPanel зажимает к своей ширине и рисует фон/свечения/линии на всю ширину компонента);
  в отстыкованном — `-1`/fallback по ширине бренда; при смене режима шапка переносится между
  `leftColumn` и `centerPanel` NORTH с удалением из старого родителя; перерисовывается при resize
  окна и смене режима стыковки.
- Персистентность окон: `domain.model.WindowBounds(x, y, width, height)` + default-методы
  `DockStateRepository.loadWindowBounds()`/`saveWindowBounds(...)`; в `PreferencesDockStateRepository`
  ключи `mainWindowPresent/mainWindowX/mainWindowY/mainWindowWidth/mainWindowHeight` в системном
  `java.util.prefs.Preferences` (macOS plist, Windows реестр; самодельных файлов нет).
  Границы ведёт `WindowBoundsHost` (debounce-таймер 350 мс при `componentMoved`/`componentResized`,
  запись в `windowClosed`, выбор стартового экрана по `screenId` и запись выбранного экрана,
  запоминание docked-границ при отстыковке), чистую политику — `WindowBoundsController`
  (`startupBounds`/`dockedBounds`/`compactBounds`/`contentBoundsOnScreen`/`restoreBoundsOnScreen`/
  `screenIndex`): восстановление не меньше контентного минимума с прижатием к экрану или старт по
  рабочей области `GraphicsConfiguration`/`Toolkit.getScreenInsets`. `GraphicsConfiguration.getBounds()`
  уже в логических координатах Swing, `getDefaultTransform()` лишь переводит их в физические пиксели —
  деление на масштаб запрещено (BUG-F-01, иначе экран 2560×1440 превращался в 1707×960 и сохранённое Y
  прижималось к 0).
  Отдельное окно визуализации хранит `DockState` (docked + x/y/w/h) в том же Preferences; экран
  главного окна — `screenId`.
- Слоты выбранных цветов: отрисовка и механизмы выбора одного слота (цвет, глиф роли, ICE-обводка,
  hover, ЛКМ/клавиши/ПКМ, hit-test половин `x < width/2` и `x >= width/2`) — в одном классе `ColorSlot`
  (`MAIN(role)` 64×44 / `SECONDARY` 64×44 / `EMPTY` 64×44; прежний большой слот 96×66 удалён).
  Все три вида используют один общий грид-контейнер `ColorGridContainer` (Composite + Template
  Method: wrap-grid 64×44 (шаги основных ролей 8/10, у `ColorSequence` свои 4/6), высота wrap_content при resize; Strategy колонок
  `ColumnStrategy`: `WidthColumnsStrategy` у `ColorSequence`, `FixedColumnsStrategy` у
  `MainColorsContainer`). `MainColorsContainer`: 5 ролевых слотов, wide — 2 колонки × 3 ряда
  (2+2+1, 136×152), vertical — 1 колонка × 5 рядов (64×260); клик по слоту — `MAIN(role)` и ICE
  только на этой роли. `SelectedColorsCard` держит композит верхнего уровня `SelectedColorsPanel`
  (слева основные роли, через зазор 19 px справа `ColorSequence`; высота тела max(mainH, seqH));
  `AdaptiveColorsLayout` + `ColorsOrientationStrategy`/`CapacityOrientationStrategy`: при
  `slots > colsWide = max(1,(contentWidth−136−19+4)/68)` роли переходят в vertical (отдают ширину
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
  `SELF-TEST RESULT: PASS (N/N tests)` (актуально 158 проверок: 24 доменных, 17 данных, 111 presentation, 6 ArchitectureGuard — включая проверки настоящего headless в `--test` (`testHeadlessModeNoWindows`, `Window.getWindows().length==0` в тестах окон карточек) и проверки GL-панели кнопок `testStandControlsLayoutState`, `testStandUiCommandsAndStyle`, `testStandUiShaderContract`, `testStandControlsInput`, `testStandControlsDockHostFlat`, новые `testStandControlsMetricsResource` (ресурс из classpath равен `StandControlsMetrics.defaults()`, валидация, ошибки отсутствующего/битого/нечислового/вне диапазона/битого ARGB), `testStandControlsCustomMetrics` (кастомные метрики меняют геометрию/пороги/размеры панели/ARGB стиля и доходят до конструкторов bar/host/engine/рендера/раннеров), `testStandControlsNoMagicNumbers` (новые классы и формулы `UI_CONTROLS_FS` без числовых литералов вне именованных констант), `HighlightState`/
  `HighlightPolicy`/`PaletteHighlightPolicy`/`AssignmentHighlightPolicy`/`HighlightService`
  (`testHighlightPolicies`: валидация, `merge`, палитра/назначение, цепочка сервиса) и старт `MAIN(BACKLIGHT)`
  в `testServices`, `SpaceMouseSample`
  (зажим осей, маска кнопок), 17 данных — включая темы (каталог, обе темы, валидация/битые файлы,
  Preferences round-trip) и парсер `stand.bin` на фикстурах v1/v2 и настоящий
  ассет v2 из jar (материалы 1/50/52..55, освещение 44+96, K≤Kmax, контур ленты), `SpaceMouseReportParser`
  (13- и 7-байтовые отчёты, знаки/масштаб 350, кнопки ID3 длиной 2/13, переходы 0→1, фильтр VID/usage)
  и `WindowBounds` в `testDockStateRepository` (пусто/round-trip/перезапись),
  110 presentation — включая темы (`UiTheme`/FlatLaf-функции/валидация, `SceneTheme` и uniforms шейдеров,
  `ThemeController` приоритет/отказы/пустые потоки, `ThemeRefresh` пиксели/HTML/тултипы/иконки, совместимость
  плашки/фолбэк-карточек/`CardWindowHost` и синхронизация), общий `ClickGesture` (press/release, порог 4 px) и клики с jitter трекпада, шапку (fallback по ширине бренда, фиксированная ширина через `IntSupplier` и `Integer.MAX_VALUE` на всю ширину), компактные шаги списка 4/6 и свотчи палитры 64×44, `contentBoundsOnScreen`/`restoreBoundsOnScreen` (контентный старт и восстановление границ с прижатием к экрану), `dockedContentHeight` (высота пристыкованного контента: шапка над левой колонкой, таблицы справа сверху), тонмаппинг, камеру, позу орбиты 360°,   `SpaceMouseMapper` (мёртвая зона,
  линейная кривая, сглаживание 20 мс, dt≤0,05, устаревание >150 мс, оси и знаки Orca, 6 осей,
  `hasMotion`/`applyManipulate`), view-state
  визуализации (палитра 64 цветов с цветом нижней подсветки 60, цели клика свечение/щель → MAIN BACKLIGHT,
  hit-test знаков `nearbySignId`/`signPickRadius`), маппинг кнопок, направление
  перетаскивания мышью, размер кадра HiDPI/предел 5 Мп/MSAA, подсветку плитки окна и
  репозиторий дока, центрирование окна визуализации на экране владельца, захват мышью во вращении,
  выбор запомненного экрана главного окна, крупный план 3D `StandCamera.fillDistance` (габарит + кольцо свечения r=200 мм + дуга полутени r=280 мм ±36°, поля 4%/8% снизу, диск r=360 мм уже не вписывается, изотропия, кадры 490×466/792×847/490×900/1200×466 и HiDPI×2, постеры сохраняют аспектную подгонку), выделение палитры/назначения из VM (`testControllerInitial` со стартом `MAIN(BACKLIGHT)`, `testAssignmentWindowSelection` — рамки по цвету редактируемого, `testPaletteHighlight` — ICE 2 px + кант свотча, `testDialogCardSync` — выделение в окнах карточек, `testControllerFields` — no-op HSV), нативная подписка `WindowsResizeGuard` subclass-based на `WM_GETMINMAXINFO` (`SetWindowSubclass`/`DefSubclassProc`/`RemoveWindowSubclass`, сначала штатный обработчик → `ptMinTrackSize = ceil(logical × DPI/96)`, kill-switch `-Dcolorpicker.resizeGuard=false`) и минимум панели отдельного окна 490×466 (внешнее окно по декорациям), столбец кнопок fallback при ширине кнопки <116 px (порог 388/387 таблиц для 3 кнопок), многоразмерный Windows ICO из AppIconFactory и jpackage app-image,
  6 ArchitectureGuard; актуально PASS 158/158 — добавлены проверки настоящего headless в `--test` (`testHeadlessModeNoWindows`, ноль окон `Window.getWindows()` в тестах `CardWindowHost`/`CardWindowsHost`) и проверки GL-панели кнопок (`testStandControlsLayoutState`, `testStandUiCommandsAndStyle`, `testStandUiShaderContract`, `testStandControlsInput`, `testStandControlsDockHostFlat`; заменён `testStandControlsBarFitsMinimumView`) и три проверки порядка деградации при ресайзе (`testResizeWidthOrderRegression`: правая колонка поглощает ширину до таблиц 330 при неподвижной вьюшке 792, левая/вьюшка сжимаются только ниже 1172, порог/масштаб модели неизменны до 1172 и падают ниже; `testResizeVerticalOrderCombined`: right height-fallback раньше сворачивания шапки и масштаба модели, свип вверх без осцилляции; `testResizeOrderEventFlowOrchestrator`: на resize правая колонка деградирует синхронно до раскладки, вьюшка не меняется до 1172, обратный рост без осцилляции), а также проверки вертикального сжатия/оркестратора/карточек этапа B и этапа C/D: `testCardWindowsHostExtraction` (три окна, toggle/closeRequested/closeUnavailable/sync/dispose/без назначения), `testWindowBoundsControllerStartupAndDockPlans` (старт saved/default, dock/compact-планы, минимум), `testWindowBoundsHostLifecycle` (экран, смена экрана, saveNow/debounce 350 мс/stopDebounce, запомненные dock-границы), `testWindowBoundsHostHiDpiScreenBounds` (логические границы без двойного масштаба) и `testWindowLayoutOrchestratorFrameDispatch` (FULL/NO_DETAILS/HEX_ONLY по resize, закрытие окон карточек/active кнопок, минимум, рост окна)). Новые проверки рендера — в `--stand-poster --report`: `Color check` (RGB ±6/255 по
  медиане внутренних пикселей 3×3; для градиентов мутного стекла при насыщенном ярком слоте —
  тон ≤6° и яркость ±25%), `White clip check` (нет белого клиппинга в окнах/знаках).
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

- Проект собирается Maven Wrapper из `pom.xml`: `build.sh` (macOS/Linux) и `build.bat` (Windows) —
  тонкие обёртки над `./mvnw -q -DskipTests package` / `mvnw.cmd -q -DskipTests package`
  (Apache Maven Wrapper в `.mvn/wrapper/maven-wrapper.properties` закрепляет Maven 3.9.16).
  Координаты `ru.macstudio:color-picker:1.0`, Java `--release 17`, UTF-8;
  17 зависимостей из Maven Central (FlatLaf 3.8, LibGDX 1.14.2 + gdx-jnigen-loader 2.5.2,
  LWJGL 3.3.3 с нативами Windows/macOS arm64, hid4java 0.8.0, JNA 5.14.0) с wildcard-исключением
  транзитивов; версии закреплены в `<properties>`. `maven-shade-plugin` 3.6.2 собирает fat-jar
  `${project.basedir}/color-picker.jar` с манифестом `Main-Class: ru.macstudio.colorpicker.ColorPickerApp`,
  `Multi-Release: true`, `ServicesResourceTransformer`, фильтрами подписей/`module-info.class`/чужих
  `META-INF`, сохраняя `META-INF/versions/**` FlatLaf; `assets/` → `assets/...`, свои `lib/LICENSE-*`/`NOTICE-*`
  → `META-INF/`. Ассет собирает `python tools\build_stand_bin.py` → `assets/stand.bin` и
  `assets/stand_meta.json`. Vendored jar в `lib/` и старые `fetch_libs.py`/`build_step.ps1`/`libs.lock`
  удалены. Первый запуск скачивает Maven и зависимости в `~/.m2`, далее сборка офлайн
  `./mvnw -o -q -DskipTests package`; сеть при сборке нужна только для первого прогрева кэша.
  Запуск готового jar — офлайн. Intel Mac не поддерживается.
- Новые пакеты внутри `src` подхватываются автоматически — менять скрипты/`pom.xml`
  под новую структуру пакетов не нужно. Manifest/Main-Class не менять без необходимости.
- Не добавляйте внешние зависимости без явной пользы; JSON-утилита и тесты
  уже свои. Если зависимость нужна — обоснуйте и проверьте сборку и запуск.
- После изменений обязательно: сборка → `--test` → проверка запуска GUI
  (без регрессий внешнего вида и действий).
- Перед завершением задачи сверяйтесь с [`ARCHITECTURE.md`](ARCHITECTURE.md)
  и чек-листом из раздела 8.

## 8. Чек-лист перед завершением задачи

1. Класс лежит в правильном слое и назван по роли из таблицы.
2. Нет запрещённых импортов (domain/data/presentation) — guard-тест зелёный; магические числовые литералы заменены именованными константами, размеры/стиль GL-панели и HUD — из `assets/stand_controls.properties` через `StandControlsMetrics`.
3. God-классов нет: новые не появляются, а встреченный в задаче god-класс отрефакторен сразу
   (разбит по слоям/ролям с SOLID и паттернами); нет дублей в корне и статических сервис-локаторов.
4. Ошибки обрабатываются на границе слоя, не молча.
5. Тесты добавлены/обновлены; для изменённого поведения есть «красный → зелёный».
6. `build.bat` (или аналог) проходит; `--test` возвращает PASS; GUI запускается.
7. Изменения не затрагивают чужие файлы/папки без необходимости.
8. Коммит (если разрешён задачей) — короткий, в стиле проекта
   (`refactor:`, `feat:`, `fix:`, `test:`, `docs:`), один смысловой шаг.
9. Git: один запуск агента — одна ветка от `main` (`agent/YYYY-MM-DD-<тема>`), а не отдельная ветка на
   каждую доработку/дефект; перед работой проверить чистое рабочее дерево, все правки и коммиты запуска
   вести в этой ветке, затем `git push origin <ветка>`, проверить результат и смержить `--no-ff` в `main`
   с `git push origin main` (подробнее — `../знания/методология.md`); каждый дефект — строка в журнале
   багов `docs/BUGS.md`. Коммиты подписывать не обязательно: в этой среде git настроен на SSH-подпись
   (`commit.gpgsign=true`, `gpg.format=ssh`), которая вне интерактивной сессии падает с
   `Couldn't sign message: invalid format?`; для коммита/завершения merge используй флаг
   `--no-gpg-sign` (например, `git commit --no-gpg-sign -m "…"` или `git commit --no-gpg-sign --no-edit`),
   не меняя `git config`.

## 9. Визуализация подставки — итоги T0–T7 (сессия 26–27.12.2026)

Спецификация выполнена полностью (T0–T7) и слита в `main`: ветки `feat/t0-libgdx-spike` …
`feat/t6-tests-docs` слиты через `--no-ff` и запушены; T7 — коммиты `fix:` прямо в `main`
(`dc76778` — `docked=true` после пристыковки, `BUG-T4-05`), последний коммит `fee65d8`.
Журнал багов — `docs/BUGS.md`: 28 записей T0–T7 (P0 — 4, P1 — 12, P2 — 4, P3 — 8), 28/28
закрыто/принято. Открыт только пункт `MAC-CHECK-T7` — прогон пользователем на Apple Silicon
по `tools/mac_check.md` (Mac в сессии недоступен); `MAC-CHECK-T0`/`MAC-CHECK-T5` перенесены в него.

Что появилось в приложении (актуальная компоновка после доработки 28.12.2026 — вкладок нет):
- Главное окно стартует по полному preferred контенту без полос прокрутки и разделено пополам
  `GridLayout(1, 2, 14, 0)` без своего Border: контентная ширина докеда = `2·max(792, preferred
  визуализации) + 14 + 36` (1634 px при `ColorTablesPanel.MIN_WIDTH=792`, ячейка 810); левая
  колонка `leftColumn` — NORTH шапка 78 px, CENTER `standPane` (`EmptyBorder(10,18,8,0)` →
  визуализация x=18, ширина 792, верх 88); правая `tablesPane` (`EmptyBorder(10,0,8,18)` →
  таблицы ширина 792, x=824, верх 10 px, пустой полосы над правой колонкой нет). Высота
  пристыкованного контента = `statusHeight() + 18 + max(tablesHeightForWidth(правая половина),
  headerHeight() + standPreferredHeight())` ≈ 30+18+max(925, 78+420) = 973, окно с декорациями
  ~1001 (на 1728×1117 помещается в рабочую область 1079); компактная раскладка — шапка сверху на
  всю ширину окна над таблицами, контент ≈1051, окно ~1079. Минимум = контентный размер +
  декорации, окно только увеличивается и автоматически подрастает при росте контента
  (добавление цветов, vertical-роли); при перетаскивании угла минимум считается по эффективной
  ширине не меньше базовой. Шапка в пристыкованном режиме — в левой колонке шириной 810 и
  закрашивает всю ширину компонента (`Integer.MAX_VALUE`), в отстыкованном — fallback по ширине
  бренда.
  **слева половина окна — 3D-визуализация** (`StandDockHost` + `StandRenderPanel` + полоса кнопок) —
  окно/цикл LibGDX 1.14.2, GL напрямую LWJGL 3.3.3: вращение 9°/с, кнопки
  «Остановить/Продолжить», «Влево», «Вправо», «Отстыковать/Пристыковать», подпись «кадр N мс»
  (обновляется раз в 500 мс; в остановке не меняется); **справа половина — колонка таблиц цветов**
  (`ColorTablesPanel` + `VerticalColumnLayout(4)`, без `JScrollPane`): `ColorPickerCard` (272 px),
  `SelectedColorsCard` (208 px wide, 322 при vertical), под ним `PaletteCard` **той же ширины**
  (сетка свотчей 64×44 перестраивает колонки: 10–11 колонок × 3 ряда на полной ширине,
  `PaletteCard.columnsFor`; `PaletteStrip` без `Scrollable`, скроллбаров внутри окна нет,
  `TITLE_GAP=4`, высота палитры на полной ширине ~187–188), затем `AssignmentCard` (полная ширина).
  `StandTabsCard` и `StandPlaceholderPanel` удалены.
- Состояния `AUTO`/`STOPPED` (`StandRotationState`), команды через `StandRenderEngine.send`;
  пристыковка через `DockStateRepository` (`PreferencesDockStateRepository`), отдельное окно
  «Mac Studio · Визуализация» (`StandDockHost`), закрытие окна возвращает панель в левую половину
  окна. При отстыковке заглушки/надписи в главном окне нет: `ColorPickerFrame.applyDockLayout(false)`
  убирает хост из половины, ставит таблицы на всю ширину и сжимает окно до компактного контента
  (`MIN_WIDTH + поля 36`); при пристыковке восстанавливает прежние размер и позицию
  (`dockedWindowBounds`/`dockedDefaultBounds`). Размер/позиция главного окна сохраняются в Preferences
  (`WindowBounds`, ключи `mainWindow*`), отдельного окна визуализации — в `DockState` там же; экран
  главного окна — `screenId`; при старте сохранённые границы валидируются по экрану
  (`restoreBoundsOnScreen`, неизвестный экран → default/главный, прижатие в экран). При свёрнутом
  окне кадры не рисуются, после разворачивания вращение и кадры возобновляются.
  Поток GL всегда continuous (`foregroundFPS` 60), кадр рисуется только при `rotating || dirty`
  (без `setContinuousRendering(false)`/`glfwWaitEvents` — сворачивание не может заморозить/закрыть
  движок, см. `BUG-T8-01`).
- Клик по 3D (`Pick` → `StandRenderViewState.clickTarget`): окна id 2..45 при непустом списке → слот
  `SMALL` (слот цвета окна), при пустом списке окно → `MAIN(BACKLIGHT)`; знаки id 46..49 → `MAIN(role)`;
  свечение нижней подсветки/щель/корпус/металл/подложки/лента/стол (id 1, 50, 52..55, 60, 62, 63) →
  `MAIN(BACKLIGHT)` (основной цвет справа); фон (id 0) и неизвестные id → `NONE` (фон не меняет выбор и
  подсветку); во вращении клик останавливает вращение. Рамки палитры и назначения пересчитывает
  `HighlightService` из редактируемого цвета в VM: рамка пресета палитры с тем же RGB и рамки на всех
  плитках окон с тем же RGB; при правке роли ↓ (и резерве пустого списка) плитки не подсвечиваются.
  `StandSceneRenderer.pick` читает регион буфера id радиусом
  `StandRenderViewState.signPickRadius(w, h)` (8..24 px, ~min(w,h)/50) и вызывает `nearbySignId`: окна 2..45
  и центральный знак 46..49 приоритетны, иначе ближайший знак 46..49 в радиусе (заполняет дыры глифа и даёт
  запас вокруг символа; при равном расстоянии — меньший id). Подписчиков `setOnPickId`/`onPickId` и
  `AssignmentCard.selectWindow` больше нет: `StandDockHost.deliverPick` делает только
  `select(controller, pick.target())`; подсветка плиток приходит из `ColorPickerViewModel.highlight`
  (`HighlightState`, `AssignmentCard.update(vm)`/`PaletteCard.showHighlight(idx)` в основном окне и
  диалоговых дубликатах). Таблица поведения — в плане `1798284094880-stand-vis-00-index.md`, раздел 2. Перетаскивание мышью в остановке:
  `StandRenderViewState.dragOrbit(dx, dy)` → `Orbit(−dx·0.5, dy·0.3)` применяется как `orbitScreen` позы
  `StandOrbitPose`: вправо тянет модель вправо (передняя грань +X уходит вправо на экране), влево — влево;
  ограничения широты нет — модель проходит полюс, вид снизу и переворот (`BUG-T8-02`). Двойной клик сбрасывает
  позу полностью к канонической (yaw 0°, pitch 15°, roll 0, зум 1, панорама 0); в остановке Shift+drag панорамирует
  (±80 мм), колесо меняет зум (0,45…2,5); авто-вращение идёт через `yawWorld` вокруг мировой оси Y.
  `StandCamera.fitDistance` считается по описанной сфере габарита (не зависит от ракурса) и остаётся для
  постеров; GUI-вьюшка показывает крупный план через `StandCamera.fillDistance` (габарит + кольцо свечения
  r=200 мм + дуга полутени-стола r=280 мм ±36° вокруг +X, поля 4% по бокам/сверху и 8% снизу под полосой
  кнопок, диск r=360 мм по краям обрезается; константы `GLOW_MARGIN_MM=55`, `SHADOW_FRACTION=0.5`,
  `SHADOW_ARC_DEG=36`, `SHADOW_ARC_STEPS=12`, `GLOW_RING_SAMPLES=96`, `VIEW_FILL_MARGIN=0.04`,
  `VIEW_FILL_MARGIN_BOTTOM=0.08`).
- Кинематографичный конвейер (T3): тень 2048², HDR-сцена (MSAA 4 до предела 5 Мп), слабый
  оптический bloom по яркости HDR (колено smoothstep 1,0..1,8, сила 0,015; без вычитания из вырезов
  и без цветного ореола на стенке), тонмаппинг, точная подстановка цвета вырезов. Материалы в
  `SCENE_FS`: id 1 — тёмный матовый графит (без света сквозь стенку; свет ленты только на нижней
  грани/внутренней коже), id 50 — прежний металл (крышка и основание не светятся!), id 2..45 — композит
  стекла над подложкой с полем своего LED окна (ядро T2.7: a=0,3, σ=25 мм, z=4 мм), id 46..49 — сумма
  22–29 своих LED с нормалью плоскости знака (z=2,1 мм), id 52..55 — диффузор 11 LED угла; вставки
  дают мягкие пятна (яркость внутри окна/знака меняется в 1,5–2,1 раза); все вырезы светятся ТОЛЬКО
  точками RGB-LED: точки у LED знаков — `uEmissive[id]*(SIGN_HOT*hot)` того же цвета слота (без белой
  константы), дымка стекла цвета `glow` (без белой добавки), Fresnel на скользящих углах; калибровка
  усилений `INSERT_CALIBRATION=0,96` даёт медиану цвета слота (`BUG-T3-10`).
  Нижняя подсветка (роль `↓`, id 60): лента внутри корпуса по периметру выше прорези забора воздуха —
  те же 96 точечных станций освещают и часть внутреннего дна (y≈0), видимую через щель: внутри полости под
  лентой (nd < ~5 мм от контура внутренней кожи) нижняя полусфера (`emitIn = max(-dir.y, 0)`, без апертуры
  щели), снаружи (nd ≥ ~5 мм) прежний луч через щель в конусе cos²; металл у дна (id 50) учитывает y > −1,0 мм;
  глубина 10 мм от наружной кожи (смещение 5 мм внутрь от внутренней кожи r=140, на flats r≈135),
  высота y=20 при прорези y=0..10; синтетические лента id 62 и стол id 63 (`StandOverlayMesh`, вне
  тени, но в ID-проходе для кликов): стол — тёмный матовый диск r=360 мм на y=−7,2 с мягким краем, цветным кольцом
  от ленты — модель по схеме пользователя `photo_2026-12-28_03-05-45.jpg` (`BUG-T3-07`, `BUG-T3-08`):
  светодиодная лента на круговом креплении со скосом 45° внутри на r≈135, y=13 (глубина 1 см от наружной
  кожи, высота 2 см от низа основания y=−7) светит вниз-наружу под 45° в щель; свет считается непрерывно
  по всем 96 станциям контура из текстуры RGBA32F 96×1 (`uRibbonTex`: точка контура и наружная нормаль,
  нормаль интерполируется вдоль сегмента), конус cos² от `normalize(normal+down)`; смещение луча в щели
  считаем ПО НОРМАЛИ к контуру (не по радиусу от оси): на y=10 внутри внутренней кожи — плавный порог
  `nd*fTop ≤ 5,75+0,5 мм`, на y=0 снаружи губки основания — `nd*fBot ≥ 9,25−0,5 мм`, луч только при
  p.y≤10; обратный квадрат `350/(d²+350)`; `TABLE_RING=1,5`, `RIBBON_POWER=15`, `RIBBON_DIFFUSE=0,35`,
  край стола 300→360 мм. На столе — ровное непрерывное кольцо-проекция щели по периметру (без вееров,
  кругов и полос на углах — `BUG-T3-11`), стенки/крышка светом не заливаются; стол скрывается при eye
  ниже плоскости; id 60 меняет стол/щёль/ленту, но не окна. Критерий цвета T3.6: RGB ±6/255 по медиане внутренних
  пикселей (блок 3×3 своего id); если градиенты стекла не дают ±6 — ошибка тона ≤6° и отклонение
  яркости ≤25% для насыщенного яркого слота (s≥0,25, v≥0,20), тёмные/малонасыщенные — строго RGB.
  Эталоны `docs/render_ref/`: `strip_yaw000/060/120.png`, `window_960x640.png`, `overview_pitch15.png`,
  `window_closeup.png`, `sign_closeup.png`, `slit_pitch-8.png`, `slit_pitch0.png`, `view_bottom.png`
  (стол скрыт). Проверка `--stand-poster ... --report ...` даёт `Color check: 48/48 OK` и
  `White clip check: OK` (код 0); `--no-bloom` — для проверки неизменности графита (диффузия вне 8 px
  от изменённого окна равна 0). Замер кадра 1214×1121 MSAA 4 — 2,53 мс. Без ассета панель показывает
  заглушку «Модель подставки не найдена (assets/stand.bin)», таблицы цветов работают.
- HiDPI и качество кадра (`BUG-T8-03`): панель запрашивает буфер в физических пикселях экрана
  (`StandRenderViewState.physicalSize(width, height, scaleX, scaleY)` по
  `GraphicsConfiguration.getDefaultTransform()`: 809×747 логических → 1214×1121 при 150%) и рисует его
  nearest-neighbor 1:1 к физическим пикселям (без растяжения ×1.5 и «шакалистости»).
  Предел пикселей статический: `StandRenderViewState.PIXEL_LIMIT = 5_000_000`; до 5 Мп — масштаб 1.0 и
  MSAA 4 (1080p×1.5 = 2880×1620 нативно с MSAA 4), больше — масштаб <1 без MSAA (`cappedSize`,
  `sampleCount`); от кадра к кадру правило не меняется (мерцания нет). При совпадении render-размера
  и сэмплов `resize` не пересоздаёт ресурсы, массивы кадра переиспользуются по ёмкости (`BUG-T5-01`).

Замеры T5/T7 (исторические, старая компоновка с вкладкой 1210×250, RTX 3080 Ti, 2560×1440/150%):
пристыкованная полоса ≈1210×250 — 60 fps, кадр 0.9–3.3 мс (avg ≈1.3–2.2); остановка — ≈1 % одного ядра,
0 кадров, «кадр» заморожен; отстыковано 1920×1080 — масштаб 0.81, MSAA 0, кадр ≈2–7 мс; RSS без
устойчивого роста. Новые замеры доработки 27.12.2026 — harness T8: панель 809×755 → буфер 1214×1133
(1,38 Мп), MSAA 4, «кадр» 2.1–2.4 мс в скриншоте окна; кадр гладкий, 6227 цветов, фон тёмный (90,2 %).
После компоновки T9: панель 809×747 → буфер 1214×1121 (1,36 Мп), MSAA 4, «кадр 2.4 мс».

Ассет и чистый zip:
- `python tools\build_stand_bin.py` → `assets/stand.bin` формата **MCS1 v2** (`parts=100 vertices=629900
  triangles=1081596 bytes=30627322`, SHA256 `1816D0E61F4ECC2F04E83887A89D38BB4E3D3F6C0A1724F58209200A8770B0FD`,
  детерминирован; v2 добавлен в T2, SHA обновлён 30.12.2026: добавлена часть `base_insert` (цилиндр-вставка в отверстие дна
  Ø170, id 50, та же матрица BASE, что у `base`) и 4 ножки основания `foot_1..4` (`основание-подставка\ножка\ножка.stl`, Ø30×5 мм, id 51 —
  светлый матовый пластик, в шейдере `id == 51` рисуются слегка белыми по токену темы `MacStudio.render.footAlbedo`,
  под местами крепления колон; наружная сторона опущена до y=−12, стол визуализации `StandOverlayMesh.TABLE_Y=−12.2` при прежнем
  `StandCamera.TABLE_Y=−7.2` для расчёта кадра), обновлены гладкие меши основания и оснований боковой поверхности из Thingiverse 25.12) +
  `assets/stand_meta.json` (меняется дата `created` и метаданные частей).
  Вход — STL проекта; вставки окон переводятся из печатных координат в координаты сборки (`BUG-T1-01`),
  индексы частей глобальные (`BUG-T1-02`). Материалы: id 1 — стенки/островки, 2..45 — вставки окон,
  46..49 — вставки знаков 5 мм (`вставка_*_без_подложки.stl`, вместо панелей PETG), 50 — металл корпуса,
  51 — ножки основания Ø30×5 мм (светлый матовый пластик, в шейдере рисуются слегка белыми),
  52..55 — подложки 3 мм углов (`build_led_all.build_backing_3mm`, watertight, толщина по нормали 3 мм),
  60/62/63 — цвет нижней подсветки, лента и стол без геометрии. Блок освещения: 44 LED окон (цепочка
  `led` 1..11 каждого угла, `bend3(w=-1)`), 96 LED знаков (стаканы эскизов, 2,1 мм внутрь от тыла),
  все 44+96 лучей наружу попали в наружные грани вставок; контур ленты — 96 равномерных станций из сечения
  стенок на z=−82,5, смещение внутрь 5 мм от внутренней кожи (глубина 10 мм от наружной кожи, на flats r≈135),
  высота y=20 над прорезью забора воздуха y=0..10 (исправлено в T3 по замечанию пользователя, `BUG-T2-12`),
  толщина 2 мм, зазоры: стенка 5,00, основание 8,91, проставки 8,91, столбики 17,63 мм; нормализация по
  наружной площади вставок детерминированной сеткой: окна/подложки a=0,3, σ=25 мм, z=4 мм (K≤2,5);
  знаки — мутный PETG: своё ядро a=0,35, σ=6 мм, z=2,1 мм, шаг LED ~13 мм, K_max=2,5 → фактический
  max K=1,64 (окна 1,47, знаки до 1,64; `BUG-T3-09`: без тёмных провалов между LED; мягкие точки у LED
  даёт узкая сумма поля `smoothstep(0,15;0,70)*0,15`, умноженная на `uEmissive[id]` цвета слота
  (`BUG-T3-10` — цветные, не белые); база анимации бегущих точек по знакам); окна считаются по интерполированным сглаженным нормалям, как в шейдере,
  знаки — по нормали плоскости (`BUG-T2-13`); усиления RGB и K в ассете и метаданных. Текущие STL окон
  плотнее прежних (`BUG-T2-10`); постер 1210×250 на 4 ракурсах даёт `Color check: 48/48 OK` и
  `White clip check: OK` (блок 3×3 и критерий тона T3.6 закрыли `BUG-T2-08`).
- `python tools\fetch_libs.py` → фактически `OK: 16 jars` (T5 добавила `hid4java-0.8.0.jar` и
  `jna-5.14.0.jar`); ожидание «13 jars» в плане T6 — устаревшее (`BUG-T6-01`). При миграции
  29.12.2026 `fetch_libs.py`/`libs.lock`/vendored jar удалены: зависимости берутся Maven Wrapper
  и `maven-shade-plugin` из `pom.xml` (17 координат Maven Central), см. §7 и `BUILD.md`.
- В jar: 14 `.dll`, 10 `.dylib`, лицензии в `META-INF/` (4 LICENSE + NOTICE FlatLaf; плюс
  `META-INF/jna-5.14.0/LICENSE` и `META-INF/flatlaf-3.8/LICENSE`), `module-info` нет, `assets/stand.bin` есть.
- SpaceMouse (T5): hid4java 0.8.0/JNA 5.14.0, порт `SpaceMouseSource` (`consumeDriverWheelEvent` тоже),
  адаптер `HidSpaceMouseSource` (VID 256F/046D, usage page 1/usage 8 → `MI_00&Col02`, дескриптор 384 байта,
  масштаб 350; знаки и оси взяты из открытого OrcaSlicer `Mouse3DController.cpp`/`Camera.cpp`, тот же код
  найден строками в `CrealityPrint_Slicer.dll`; KOMPAS-3D v24 использует `TDxInput` COM драйвера 3Dconnexion),
  `SpaceMouseReportParser` (перенос −X,+Y,+Z; вращение Rx,Ry,Rz), `SpaceMouseMapper` (мёртвая зона 0,08 с
  перенормировкой, **линейная** характеристика без кубики, сглаживание 20 мс, dt≤0,05, устаревание 150 мс;
  X→панорама вправо, Y→зум (плюс приближает), Z→панорама вверх экрана; Rx→вертикальная орбита,
  Rz→горизонтальная орбита, Ry→крен камеры с минусом; полный ввод ≈240°/с орбита/крен, 120 мм/с панорама,
  1,2 лог-ед./с зум; `BUG-T5-05` — ранее кубика давала 1–2°/с и медленно, оси были перепутаны).
  Драйвер 3DxWare при повороте вокруг X шлёт `WM_MOUSEWHEEL`, из-за чего был зум до вращения; адаптер копит
  `driverWheelCredits` и свежий Rx в `latest`, `consumeDriverWheelEvent()` поглощает такие колёса, панель
  спрашивает фильтр в `mouseWheelMoved` (`BUG-T5-04`, как `process_mouse_wheel()` в Orca). Таймер EDT 16 мс
  в `StandDockHost` только при фокусе окна визуализации, кнопка 1 Stop/Resume, кнопка 2 ResetView, подсказка
  «SpaceMouse: 6 осей» при найденном устройстве; `ColorPickerApp` создаёт источник только для GUI (в CLI и
  `--test` HID не стартует); `--spacemouse-probe [секунды]` перечисляет HID и печатает сырые/нормализованные
  оси; физические знаки проверяются пользователем пробой.
  Проверка содержимого jar — командой PowerShell через `System.IO.Compression.ZipFile` из плана T6.2.
- Запуск приложения: `run_colorPicker.bat` (или `.\runtime\bin\java.exe -jar "color-picker.jar"`).

Уроки и грабли сессии (не повторять):
- `presentation` не должен содержать текст `System.out`/`System.err` даже в комментариях (guard).
- Тест нумерации окон: id = 1 + N, поэтому `describe(12)` = «Угол 1 · окно 11», не «окно 12» (`BUG-T4-01`).
- ~~`StandControlsBar` в `OverlayLayout` добавлять ДО панели кадра и ставить `alignmentY=1.0f`,
  иначе полоса скрыта за непрозрачной панелью или смещена к середине (`BUG-T3-02`, `BUG-T3-03`).~~
  Устарело с 02.01.2027: Swing-полоса удалена, `StandControlsBar` стал не-Component владельцем ввода
  GL-панели, рисование делает `UI_CONTROLS_FS` внутри GL-кадра; `OverlayLayout`/`view` в хосте нет.
  Правило оставлено для истории прежней полосы.
- В `StandDockHost` один `CardLayout`: `setLayout(cards)` (`BUG-T4-03`); после `remove(view)` перед
  показом отдельного окна — `view.setVisible(true)` (`BUG-T4-04`); при пристыковке состояние
  `docked=true` сохранять после смены состояния (`BUG-T4-05`).
- В LWJGL 3.3.3 константа сравнения текстуры — `GL30.GL_COMPARE_REF_TO_TEXTURE`, не `GL14`
  (`BUG-T2-01`); у камеры горизонтальный запас `fitDistance 0.65f` (`BUG-T2-03`).
- В `StandSceneRenderer` отражения затемнены (`env * 0.16`), roughness-hash уменьшен (0.02)
  против зернистости и выжженного металла (`BUG-T2-04/05`).
- Визуальные проверки без просмотра PNG возможны программно: PIL/System.Drawing, `PrintWindow(...,2)`
  с DPI-awareness, пиксельная статистика; эталонные кадры сохранять в `docs/render_ref/`.

Доработка после приёмки 27.12.2026 (без git-коммитов, правки в рабочем дереве; self-test PASS 73/73;
harness T8 `/tmp/kilo/cp_t8` — 44/44 PASS):
- Сворачивание окна (`BUG-T8-01`, P0): не переводить LibGDX в non-continuous через
  `Gdx.graphics.setContinuousRendering(false)` — спящий `glfwWaitEvents` скрытого GLFW-окна не будится
  `postRunnable` и теряет кадры/может закрыться; держать поток GL всегда continuous (`foregroundFPS` 60),
  а кадр рисовать по условию `rotating || dirty` (флаг ставится в командах Step/Orbit/ResetView/SetActive(true)/
  SetPalette/Pick/Resize). Проверка: `ICONIFIED` → active=false, yaw заморожен, GL жив; `NORMAL` → кадры и
  вращение возобновляются.
- Направление перетаскивания (`BUG-T8-02`): в `StandRenderPanel.mouseDragged` использовать
  `StandRenderViewState.dragOrbit(dx, dy)` = `Orbit(−dx·0.5, dy·0.3)` (движок делает `yaw − dYaw`);
  dragg вправо → yaw растёт, модель следует за курсором. Не менять `SetDirection`/авто-вращение.
- HiDPI (`BUG-T8-03`): Java на Windows отдаёт `Toolkit.getScreenSize()` в физических пикселях, а
  размеры Swing-компонентов и `frame.getWidth()` — логические (150% → Graphics2D scale 1.5). Рендер-буфер
  делать в физических пикселях панели (`getGraphicsConfiguration().getDefaultTransform()` × логический размер)
  и выводить nearest-neighbor 1:1; иначе кадр растягивается ×1.5 и выглядит «шакалисто». Предел пикселей
  поднят до 5 Мп (MSAA 4 до 5 Мп; `StandRenderViewState.PIXEL_LIMIT`/`physicalSize`/`cappedSize`/`sampleCount`).
- Компоновка (`BUG-T8-04`): вкладок нет (`StandTabsCard` удалён); окно почти на весь экран (логический
  размер экрана = физический / масштаб, минус поля), `centerPanel` = `GridLayout(1, 2, 14, 0)`: слева
  `StandDockHost` (половина ширины, вся высота контента), справа таблицы цветов (`ColorPickerCard`,
  `SelectedColorsCard` + `PaletteCard` в одной строке, `AssignmentCard`); в `ColorPickerCard` EAST 212,
  зазоры 10, вертикальные бордеры 10/10/8 — минимальная ширина карточки 792, чтобы половина окна ≈809
  вмещала её без обрезки. Тесты размеров карточки и счётчик обновлены (71 → 73).

Доработка 2 после приёмки 27.12.2026 (историческая запись; заменена доработкой MAC-17 28.12.2026 —
`JScrollPane`/прокрутка таблиц и старые фиксированные минимумы больше не используются; self-test PASS 73/73; harness T8 44/44 + T9 FAIL=0):
- Палитра под списком той же ширины (`BUG-T9-01`): правая колонка — не GridBag, а прокручиваемая
  `ColorTablesPanel implements Scrollable` с `VerticalColumnLayout(8)`; порядок карточек: `ColorPickerCard`,
  `SelectedColorsCard`, `PaletteCard`, `AssignmentCard`. `PaletteCard` растягивается на всю ширину колонки;
  сетка свотчей перестраивает колонки в `doLayout()` по `PaletteCard.columnsFor(width)`:
  236→3, 792→10, 809→11 колонок (24 пресета → 3 ряда); высота карточки считается по числу рядов для текущей
  ширины (на полной ширине ~193 вместо 208 прежней узкой сетки), `getPreferredSize().width` остаётся 236 (тест/базовый ориентир).
  Вьюпорт: `ColorTablesPanel.getPreferredScrollableViewportSize()=(792, 600)`, трекинг ширины только если
  вьюпорт ≥792, иначе горизонтальная прокрутка; вертикальная прокрутка при нехватке высоты. Проверено:
  у списка и палитры ширина 797/797, палитра ниже списка (y 496 при нижней границе списка 488),
  11 колонок, высота ~193; на скриншоте реального окна палитра — сетка 11×3 под списком.
- Уменьшение окна: зависание/серая панель (`BUG-T9-02`, P1). Причины: (1) минимум окна пересчитывался
  в `enforceMinimumSizeFromLayout` из preferred-размера растянутого `GridBagLayout` (его columnWidths
  кэшируются равными фактической ширине → pref рос до 1598 и окно «сопротивлялось»/прыгало при сжатии);
  (2) живое перетаскивание границы шлёт поток `Resize`-команд — движок пересоздавал GL-таргеты на каждую.
  Исправлено: правый столбец в `JScrollPane`, стабильные минимумы (пристыковано 900×765, отстыковано
  860×765) считаются один раз и не зависят от растянутой раскладки; `VerticalColumnLayout` считает
  preferred высоту суммой preferred детей (без кэша растяжения); `StandRenderEngine.frame()` применяет
  только последнюю из подряд идущих `Resize` за кадр, `resize` ставит `dirty=true` (в остановке кадр
  перерисовывается под новый размер). Проверено harness T9: диалог от 960×640 до 80×50 (панель 118×12) —
  GL жив, кадр не серый, вращение идёт; в остановке resize 177→429 px даёт новый кадр; главное окно
  1683×912→1400×850→1100×800→900×765 — везде кадр и вращение; запрос меньше минимума прижимается к
  900×765 без цикла; 40 быстрых ресайзов — без зависания; реальный jar: сжатие до 1400×800 логических
  (2100×1200 физических) — процесс жив, два снимка различаются (вращение), восстановление 2524×1368.
- Отстыкованное окно без заглушки (`BUG-T9-03`): `StandDockHost` — простой `BorderLayout` без `CardLayout`
  и `StandPlaceholderPanel` (удалён); при отстыковке `view` переносится в `JDialog`, хост убирается из
  `centerPanel`, главное окно сжимается до компактной колонки таблиц 860×765, надписи нет; при клике
  «Пристыковать»/закрытии диалога `view` возвращается в хост, `ColorPickerFrame.applyDockLayout(true)`
  восстанавливает `dockedWindowBounds` (1683×912) и прежнюю позицию. Проверено harness T9: undock →
  frame 860×765, host снят, надписи нет, карточка «Цвет» 798 внутри окна; dock → 1683×912, панель снова
  в левой половине 809×747.
- Грабли: не использовать `GridBagLayout` для вычисления минимума окна, если он растягивается по ширине
  (кэширует фактические columnWidths); для прокручиваемого столбца `JScrollPane` берёт preferred-высоту
  из `Scrollable.getPreferredScrollableViewportSize()` — фиксированные 600 px делают минимум окна
  стабильным; `setMinimumSize` менять ДО `setSize` при смене режима окна (иначе нативный peer прижимает
  к старому минимуму).

Доработка 28.12.2026 (MAC-17; окно по контенту и персистентность границ; сборка/self-test/GUI не запускались по просьбе пользователя):
- Убран внешний `JScrollPane` таблиц: `ColorTablesPanel` больше не `Scrollable`, удалены
  `PREFERRED_VIEWPORT_HEIGHT`/`UNIT_INCREMENT` и scroll-методы, `tablesScroll` удалён, таблицы
  добавляются в `centerPanel` напрямую.
- `ColorPickerFrame`: `tablesHeightForWidth(width)`/`tablesPreferredWidth()`, контентные размеры
  (пристыковано `dockedContentWidth = centerLR(36) + HALF_GAP(14) + 2·max(tablesPref, standPref)` = 1634 при
  `MIN_WIDTH=792`; компактно `compactContentWidth = 36 + tablesPref` = 828; высоты = header + center
  insets + `tablesHeightForWidth(...)` + status), `startupPhase`, `dockedDefaultBounds`,
  `startupSavedBounds`; старт/восстановление через `contentBoundsOnScreen(...)`/
  `restoreBoundsOnScreen(...)`; `enforceMinimumSizeFromLayout` считает минимум от текущей ширины
  контента (только рост, подрастает при добавлении цветов/vertical-ролях); старые `MIN_DOCKED_WIDTH`/
  `SCROLLBAR_ALLOWANCE`/`dockedMinimumWidth`/`compactMinimumWidth`/`minimumWindowWidth/Height`/
  `dockedDefaultWidth/Height`/`startupBoundsMacOs`/`isMacOs` удалены.
- `domain.model.WindowBounds(x,y,width,height)` + default-методы `DockStateRepository.loadWindowBounds()/
  saveWindowBounds(...)` + ключи `mainWindowPresent/mainWindowX/mainWindowY/mainWindowWidth/
  mainWindowHeight` в `PreferencesDockStateRepository`; сохранение debounce 350 мс в
  `componentMoved/componentResized` и в `windowClosed`; `screenId` и `DockState` отдельного окна
  сохранены; детали — в `ARCHITECTURE.md` и `docs/BUGS.md` (MAC-17).
- Тесты: `PresentationSelfTest.testContentBoundsOnScreen` (полный контент, центрирование, insets,
  oversize; при `new Insets(0,0,60,80)` → `Rectangle(1888,6,2160,1200)`, 3000×1200 → `(1728,6,3000,1200)`)
  и `testRestoreBoundsOnScreen` (сохранение, минимум, прижатие, отсутствующий экран), старый
  `testStartupBoundsMacOs` удалён; `DataSelfTest.testDockStateRepository` — `WindowBounds`
  пусто/round-trip/перезапись. Итого 92 проверкиа: 22 Domain, 14 Data, 50 Presentation,
  6 ArchitectureGuard; ожидаемый запуск — `SELF-TEST RESULT: PASS (92/92 tests)` (не запускался в сессии).

Доработка 28.12.2026 (MAC-18/MAC-19; сборка/self-test/GUI не запускались по просьбе пользователя):
- Убран внутренний скролл палитры: `PaletteCard` добавляет `new PaletteStrip(grid)` в CENTER без
  `JScrollPane`, `PaletteStrip` больше не `Scrollable` (простой `JPanel(BorderLayout)`, сетка в
  WEST); константа `SCROLLBAR_WIDTH=12` оставлена как правый запас ширины/бывший скроллбар
  (`CARD_WIDTH=236`, `columnsFor` 236→3, 792→10, 809→11 не изменились). `PaletteCard.TITLE_GAP=4`,
  `ColorPickerFrame.TABLES_GAP=4`: высота палитры на полной ширине ~187–188 px (было ~191–192),
  узкая 8 рядов ~439; полная высота окна на экране 1728×1117 уменьшилась с 1095 до 1079 и
  помещается в рабочую область 1079 (меню-бар 38). `enforceMinimumSizeFromLayout` считает высоту
  таблиц по `effectiveContentWidth = max(baseContentWidth, rootPanel.getWidth())`, поэтому live-resize
  не даёт таблицам временно «толстеть» и минимум не прыгает; окно не уходит ниже контентного
  минимума и только подрастает.
- Шапка до правой границы левой панели визуализации: `HeaderPanel(IntSupplier fillWidth)` (конструктор
  без аргументов — fallback по ширине бренда), в `paintComponent` ширина заливки/свечений/линий
  ограничена `leftW` (ничего правее не рисуется); `ColorPickerFrame` передаёт
  `this::headerFillWidth` (левый отступ `centerPanel` + ширина левой ячейки GridLayout; в
  отстыкованном режиме — −1/fallback) и вызывает `headerPanel.repaint()` при `componentResized` и
  в `applyDockLayout`.
- Тесты: `PresentationSelfTest.testHeaderPanelLeftWidth` дополнен режимом supplier (500 px:
  alpha 499>0, 500==0 на фоне и акцентной линии, правый край прозрачен); проверки палитры
  (CARD_WIDTH 236, колонки, диапазон 170..220, narrow>360) остаются валидными. Итого 92 проверкиа
  (22 Domain, 14 Data, 50 Presentation, 6 Guard). Документы: `AGENTS.md`, `README.md`, `BUILD.md`,
  `TESTING.md`, `tools/mac_check.md`, `docs/BUGS.md` (MAC-18/MAC-19).

Доработка 28.12.2026 (MAC-22; шапка над левой колонкой и поднятая правая колонка; сборка/self-test/GUI не запускались по просьбе пользователя):
- `ColorPickerFrame`: root по-прежнему `BorderLayout` (CENTER `centerPanel`, SOUTH `statusBar`), но
  шапка больше не в root NORTH. В пристыкованном режиме `centerPanel` — `GridLayout(1,2,HALF_GAP,0)`
  без своего Border; `leftColumn` (BorderLayout) = NORTH `headerPanel` (высота 78, ширина на всю
  левую ячейку 810) + CENTER `standPane` (`EmptyBorder(10,18,8,0)`), внутри `standDockHost`
  (визуализация x=18, ширина 792, верх 88); `tablesPane` (`EmptyBorder(10,0,8,18)`) с
  `tablesPanel` (ширина 792, x=824, верх 10 px — правая колонка поднялась на 78 px, пустой полосы
  сверху нет). В компактном режиме `centerPanel` — BorderLayout: NORTH `headerPanel` на всю ширину
  окна, CENTER `tablesPane` с `EmptyBorder(10,18,8,18)` (таблицы 792, верх 88, контент 828×~1051).
  Новые поля `leftColumn`/`standPane`/`tablesPane`, методы `buildDockedTree()`/`buildCompactTree()`
  (вызываются из конструктора до `pack()` и из `applyDockLayout`), константы
  `COLUMN_SIDE_INSET_TOTAL=36`/`COLUMN_SIDE_INSET=18`/`COLUMN_TOP_INSET=10`/`COLUMN_BOTTOM_INSET=8`;
  чистый `public static int dockedContentHeight(tablesHeight, headerHeight, standPreferredHeight,
  statusHeight, verticalInset) = statusHeight + verticalInset + max(tablesHeight,
  headerHeight + standPreferredHeight)`; `computeContentSizes`/`enforceMinimumSizeFromLayout`
  используют его для пристыкованного режима (compact — `headerHeight + 18 + tablesHeight + status`);
  `headerFillWidth()` в пристыкованном режиме возвращает `Integer.MAX_VALUE` (HeaderPanel зажимает
  к ширине компонента 810), в отстыкованном — −1/fallback по бренду; шапка удаляется из старого
  родителя при смене режима. Стартовые bounds/минимум/restore логика сохранены.
- Фактические числа по формулам кода: `dockedContentWidth=36+14+2·max(792,480)=1634` (ячейка 810,
  визуализация/таблицы 792), `dockedContentHeight=30+18+max(925, 78+420)=973` (окно с декорациями
  ~1001; `StandDockHost.getPreferredSize().height` по коду ~420: панель 420 в OverlayLayout, полоса
  кнопок ниже), `compactContentWidth=36+792=828`, `compactContentHeight=78+18+925+30=1051`
  (окно ~1079). В тесте-хелпере используется фикстура standPref=452 (78+452=530).
- Тесты: зарегистрирован `PresentationSelfTest` «ColorPickerFrame: docked content height puts
  header above left pane only, right tables start at top» (`dockedContentHeight(925,78,452,30,18)=973`,
  `(500,78,452,30,18)=578`, `(925,78,0,30,18)=973`, `(50,78,0,30,18)=126`); в
  `testHeaderPanelLeftWidth` добавлена проверка `Integer.MAX_VALUE` (заливка и линия до x=1199).
  Итого 92 проверкиа: 22 Domain, 14 Data, 50 Presentation, 6 ArchitectureGuard; ожидаемый запуск —
  `SELF-TEST RESULT: PASS (92/92 tests)` (не запускался в сессии). Документы: `AGENTS.md`,
  `README.md`, `ARCHITECTURE.md`, `BUILD.md`, `TESTING.md`, `tools/mac_check.md`, `docs/BUGS.md`
  (MAC-22).

Доработка 28.12.2026 (блок A — адаптивное сжатие; ветка `agent/2026-12-28-responsive-themes`; минимум вьюшки и пороги ширины заменены доработкой 29.12.2026 — раздел 12):
- Чистая политика `presentation.controller.ColorPickerLayoutState` (без Swing): `widths(docked, contentW)` — docked 1634→ячейки 810/810, 1200→tables 792/view 358, 1031→tables 792/view 189, 1030→tables 791, 900→661, 809/808→570/569, 569→330 (левая ячейка 207, view 189); compact 828→792, 827→791, 366→330; минимум ширины окна 569 docked / 366 compact. Пороги режимов карточки «Цвет»: FULL ≥792, NO_DETAILS 570..791, HEX_ONLY <570. Фолбэк = `tablesWidth < 792 || availableH < fullH`; кнопки плашки `n = палитра + назначение(если SHOW_ASSIGNMENT) + детали(если mode != FULL)`, метрики `buttonW=floor((tablesWidth−24−8·(n−1))/n)`, высота 24..40 и шрифт 9..13 от базы 380×40/13, `pagerH=16+buttonH`; `fullH` (карточки+зазоры 4), `visibleH` (фолбэк: цвет+список+плашка+8; детали: плашка), `floorH` (деградированное состояние; для FULL — цвет+список+плашка без деталей+8), `requiredContentH/requiredFullContentH/minContentH` (docked `status+18+max(..., header+189)`, compact `header+18+...+status`). Детали открываются только при `fallback && mode != FULL`.
- Замер высот без побочных эффектов: `ColorTablesPanel.measureHeights(width)` по всем карточкам (скрытые тоже), `FULL_WIDTH=792`, `MIN_WIDTH=330`, preferred width max(792,…), минимум 330; `preferredHeightForWidth` у карточек (`SelectedColorsCard`/`AssignmentCard` — временный размер и layout самой карточки; `PaletteCard` — формула колонок; `ColorPickerCard` — по режиму).
- `ColorPickerCard.setMode(Mode)` идемпотентно меняет layout/видимость без пересоздания полей/пикеров: FULL 792×272 (hex 300 + rect + EAST 212), NO_DETAILS 570×~269 (заголовок/подзаголовок, hex, rect; controls и EAST скрыты), HEX_ONLY 330×224 (только hex по центру в GridBag-обёртке); `Preferred/MinimumSize` зависят от режима.
- Плашка `FallbackButtonsPanel` (в колонке последней) на полупрозрачных `TranslucentButton` (AlphaComposite по токенам, состояния normal/hover/pressed/active/disabled, масштабируемые метрики, ellipsis по FontMetrics, клик/мышь+Space/Enter, active сильнее normal).
- Окна карточек: `CardWindowHost` — одно немодальное `JDialog` на карточку (`Цвет`, `Палитра проекта`, `Назначение цветов окон 1–44`), внешние поля 12 px, карточка ровно 792 px и высота по раскладке на 792 (палитра 10×3 ряда ~187 px), `DO_NOTHING_ON_CLOSE`→hide без dispose, один путь `setOpen/toggle/closeRequested` с колбэком активности, `dispose` только при закрытии главного окна; дубликаты синхронизируются в `ColorPickerFrame.syncCardWindows` (цвет/HSV, палитра→`onPaletteColorPicked`, назначение 44 плиток, клик 3D подсвечивает плитку в основной и диалоговой карточках).
- Главное окно: `DockedColumnsLayout` (ячейки из политики, preferred 1634, минимум 569), `StandRenderPanel.MIN_SIDE=189` (5 см), шапка адаптивна (<260 только BrandMark, <450 короткий `MAC STUDIO`, <720 без подзаголовка, высота 78), `SelectedColorsCard` при ширине <430 переводит заголовок и «Очистить список» в две строки. `ColorPickerFrame.updateResponsiveLayout(contentChanged)` применяет видимость карточек/плашки/окон, метрики, active кнопок, минимум `minContentW/minContentH` и рост при `contentChanged` (предыдущий полный режим + ширина ≥792 → `requiredFullContentH`, иначе `requiredContentH`), без роста на старте/ресайзе; старт восстанавливает сохранённые сжатые границы с адаптивным минимумом по фактической ширине; dock↔undock сохраняет фактический размер docked в `dockedWindowBounds`. Старый `enforceMinimumSizeFromLayout`/`syncRootToWindowWidth` удалены.
- Тесты: `PresentationSelfTest` +10 проверок (политика ширин/фолбэка/метрик, высоты/детали, замеры, режимы карточки, плашка, хосты, docked layout/min side, адаптивные шапки, синхронизация диалогов, границы ±1 и рост); итог `SELF-TEST RESULT: PASS (102/102 tests)` (22 Domain, 14 Data, 60 Presentation, 6 Guard). Документы и ручные GUI-пункты: `README.md`, `ARCHITECTURE.md`, `TESTING.md`, `tools/mac_check.md`, `docs/BUGS.md` (BUG-A-01 — принято, раздел багхунтинга A).

## 10. Темы UI + 3D (блок B, 29.12.2026)

- **Дефолт — `wildberries`** (`assets/themes/wildberries.properties`), встроенная `dark` —
  прежняя схема 1:1 (`assets/themes/dark.properties`); каталог `assets/themes/catalog.txt`
  (`wildberries`, `dark`). Все цвета UI/3D — только из токенов темы (`MacStudio.<name>Color`
  и `MacStudio.render.<name>`); хардкоды палитры в presentation запрещены, алгоритмические
  белые/чёрные alpha-тени/блики и радужная HSV-математика допустимы. Fallback-константы
  `UiTheme` равны WB (headless/до `apply`).
- **Роли темы.** Домен: `ThemeModel` (id/displayName/упорядоченная Map), `ThemeCatalogModel`
  (темы + предупреждения), порты `ThemeSource.loadCatalog()` и `ThemeRepository` (load/save id),
  `ThemeException`. Данные: `PropertiesThemeSource` (UTF-8 `.properties`, проверка `@baseTheme`,
  стандартных ключей, `MacStudio.*Color`, render-троек; битый/отсутствующий файл и плохой id →
  предупреждение и пропуск, каталог недоступен → пустой + предупреждение) и
  `PreferencesThemeRepository` (узел `macstudio/colorpicker/theme`, ключ `themeId`). Presentation:
  `ThemeController` (только EDT для UI; `themes/currentTheme/currentSceneTheme/warnings`,
  `addListener/removeListener`, `switchTheme`, `applyStartup`, `resolvePosterTheme`; без консоли и
  static mutable), `UiTheme` (геттеры токенов из `UIManager` с WB-fallback, `hex/iconResource`,
  `apply`/`applyFallback`, без mutable static), `SceneTheme` (17 троек float, `parse/defaults`,
  defensive copy), `ThemeAware.applyTheme()` и `ThemeRefresh.apply(root)` (один рекурсивный проход,
  без static state).
- **Правила применения.** `UiTheme.apply`: pre-validation цветов (раскрытие `@переменных` и
  `FlatLaf.parseDefaultsValue` до setup — ошибки не пишут лог FlatLaf в stderr), затем
  `FlatPropertiesLaf` получает только UI-часть (`@baseTheme`, переменные, стандартные ключи и
  `MacStudio.*Color`, **не** `MacStudio.render.*` и **не** `MacStudio.iconResource`), после setup —
  нецветные дуги/инсеты/шрифты, декорации окон и `MacStudio.iconResource`; проверка обязательных
  цветов через `UIManager.getColor`. `applyFallback()` = `FlatDarkLaf` + WB-токены/геометрия.
  Старт GUI: валидный `--theme` → Preferences → `wildberries` → первая валидная → fallback; при
  ошибке текущая тема/Preferences сохраняются, LAF откатывается, предупреждение возвращается
  вызывающему (контроллер не печатает; печатают только app/CLI). Успешный явный выбор сохраняется.
  Постеры игнорируют Preferences (`--theme` или WB). CLI: `--theme id`, `--theme=id`; пустой или
  пропущенный id — ошибка CLI.
- **Рантайм-обновление.** Компоненты с кэшем/HTML/тултипами/явными `setForeground/setBorder`
  реализуют `ThemeAware` и переустанавливают токены (`HeaderPanel`, `StatusBarPanel`, `CardPanel`,
  `ColorPickerCard`, `PaletteCard`, `SelectedColorsCard`, `AssignmentCard`, `ColorSlot`,
  `BrandMark`, `AccentButton`, `RoundButton`, `PillLabel`, `TranslucentButton`);
  читающие токены только в `paintComponent` перерисовываются автоматически. `AccentButton`,
  `RoundButton`, `PillLabel` не хранят готовых `Color` (поставщики/токены, чтение в paint/applyTheme).
  `ColorPickerFrame.applyThemeAndRefresh()` обновляет дерево (`updateComponentTreeUI(this)` и все
  owned-окна), сбрасывает фоны корневых панелей на `bgDeep`, обновляет `ThemeRefresh`, иконки
  frame/диалогов, вызывает `standDockHost.applyThemeAndRefresh(scene)` и `updateResponsiveLayout(true)`
  (пересчёт раскладки как `contentChanged`), подписан на `ThemeController` и отписывается в
  `windowClosed`. `CardWindowHost` обновляет содержимое/иконку и сохраняет синхронизацию дубликатов.
- **Иконки (две, 30.12.2026).** Окно/диалоги/шапка — растровый мастер «вид модели сбоку»
  (`assets/app_icon_wb.png` = `assets/app_icon.png`, один и тот же для WB и dark через `UiTheme.iconResource()`);
  системная/упаковочная иконка (Windows ICO, macOS ICNS, app-image) — отдельный прозрачный 3D-мастер
  со стороны угла ∞/∯ `/assets/app_icon_app.png` (`AppIconFactory.createSystemIcon/scaleMaster`);
  векторный fallback из токенов при отсутствии PNG; `BrandMark` перегенерирует кэш в `applyTheme`,
  окна/диалоги обновляют `setIconImages`. Фабричная схема цветов — `assets/default_scheme.json`
  (совпадает с иконками), подробности — раздел 15 и README/ARCHITECTURE.
- **3D.** `SceneTheme.parse` валидирует тройки (`Locale.ROOT`, конечные неотрицательные);
  `StandShaders` использует uniforms (`uMetalBase…`, `uBgInner/uBgOuter/uBgGlow`), старых цветовых
  литералов нет; `StandSceneRenderer` выставляет uniforms каждый кадр; `SetTheme` на GL-потоке
  обновляет renderer и ставит `dirty=true` (перерисовка в остановке и после возврата из свёрнутого
  окна); начальная тема передаётся движку/панели/хосту конструктором (первый кадр не тёмный).
  `StandRenderPanel`/`StandDockHost` не входят в `ThemeAware` — только явный
  `applyTheme(SceneTheme)`/`applyThemeAndRefresh(scene)`. `StandRenderPanel.applyTheme(SceneTheme)`
  дополнительно шлёт `StandCommand.SetUiStyle.fromUiTheme()` (токены `UiTheme` → ARGB через `getRGB()`)
  для GL-панели кнопок; `StandControlsBar` больше не Component и не реализует `ThemeAware`.
- **Проверки и документы.** Итог на момент блока B — `SELF-TEST RESULT: PASS (108/108 tests)` (22 Domain, 15 Data,
  65 Presentation, 6 ArchitectureGuard); после доработки 29.12.2026 (раздел 12) — PASS (109/109 tests), после Windows-доработки 29.12.2026 (раздел 13) — PASS (113/113 tests)
  (22 Domain, 15 Data, 70 Presentation, 6 ArchitectureGuard), WB/dark постеры `Color check: 48/48 OK`,
  `White clip check: OK`; эталоны старой схемы совпадают по хешам. Дефекты багхунта:
  `BUG-B-01` (невалидный цвет UI-токена логировался FlatLaf в stderr — pre-validation до setup,
  коммит `0684ce6`), `BUG-B-02` (guard ловил `System.out.` только с точкой — проверка текста
  `System.out/err` без точки в комментариях, коммит `9865a36`). Подробности формата и инструкция
  «Как добавить тему» — в `README.md` раздел 11, архитектура — `ARCHITECTURE.md` раздел 11,
  проверки и ручные пункты — `TESTING.md` раздел 7 и `tools/mac_check.md` (раздел «Проверка тем»,
  статус ручных пунктов «ждёт пользователя»), журнал — `docs/BUGS.md`.

## 12. Несжимаемая вьюшка 490×466 и фиксированный масштаб 3D (29.12.2026; историческая запись — масштаб заменён адаптивным `fillDistance` и порогом `fillViewDistance`, см. раздел 15)

- **Замер пользователя.** Пристыкованное окно на теме wildberries было 1332×620 (позиция 236,239);
  декорации FlatLaf на этой машине top=28, left/bottom/right=0 → контент 1332×592; статус 30,
  шапка 78, поля `standPane` top=10/bottom=8/left=18 → вьюшка `StandRenderPanel` была **490×466**
  (логические px). Этот размер принят как минимальный несжимаемый объём вьюшки.
- **Константы политики `ColorPickerLayoutState`:** `VIEW_MIN_WIDTH=490`, `VIEW_MIN_HEIGHT=466`,
  `DOCKED_MIN_WIDTH=870` (= `CELL_INSET+VIEW_MIN_WIDTH+HALF_GAP+TABLES_MIN_WIDTH+CELL_INSET` =
  508+14+348); `VIEW_MIN=189` и `StandRenderPanel.MIN_SIDE` удалены (отклонение от плана A,
  `BUG-V-01..03`). `StandRenderPanel.MIN_WIDTH=490`, `MIN_HEIGHT=466`, `setMinimumSize(490,466)`;
  минимальный размер отдельного окна визуализации также 490×466; preferred панели 480×420 не изменён.
- **Ширины `widths(docked, W)` (порядок заменён 30.12.2026, см. раздел 17):** при `W≥1634` обе колонки
  растут `(W−14)/2` (порог роста прежний); при `1172≤W<1634` правая колонка поглощает сжатие первой:
  левая ячейка 810 (вьюшка 792) неподвижна, правая `W−14−810` (810→348), таблицы `W−842` (792→330);
  при `870≤W<1172` правая зафиксирована на минимуме 348 (таблицы 330), левая `W−14−348` (810→508),
  вьюшка `W−380` (792→490); ниже 870 прижимается к минимуму (левая 508, правая 348, таблицы 330,
  вьюшка 490). Пороги режимов карточки «Цвет» по ширине таблиц прежние: FULL ≥792 (окно ≥1634),
  NO_DETAILS 570..791 (окна 1412..1633), HEX_ONLY <570 (окна ≤1411); плашка ряд→столбец при таблицах
  388/387 (окна 1230/1229). Compact без вьюшки не менялся: минимум 366, таблицы ≥330.
- **Высоты (docked):** `requiredContentH`/`requiredFullContentH`/`minContentH` =
  `statusH + 18 + max(..., headerH + 466)`; при измеренных 30/78 минимум контента 592 (окно 620 с
  верхней рамкой 28), полный старт по preferred контенту прежний 1634×973 (окно ~1001).
  При росте карточек (`floorH`) минимум берёт `max(floorH, 544)`, `floorH≤544` не поднимает окно.
- **Фиксированный пиксельный масштаб 3D.** `StandCamera.fixedScaleDistance(min,max,fovDeg,height,
  refWidth=490,refHeight=466) = fitDistance(min,max,fovDeg, 490/466) * (height/466)`.
  `StandSceneRenderer.setViewScaleReference(490,466)` (включает `StandRenderEngine` при
  `fixedViewScale=true` из `StandRenderPanel`) в `render`: фактический `aspect=w/h` остаётся в
  проекции, но `baseDistance` считается от опорного кадра; `distance=max(baseDistance*zoomFactor,
  sphere*1.05)`. Пиксельный размер модели постоянен и изотропен (отрицательный диаметр сферы
  габарита ≈318,5 px при любом кадре ≥490×466; больший кадр показывает больше пространства вокруг),
  при кадре 490×466 и zoom=1 поведение 1:1 с прежним baseline. ID-проход использует тот же
  `viewProj`, клики (`bufferX/bufferY` логический→физический буфер) попадают в ту же точку.
  Постеры (`--stand-poster`, 1210×250 и др.) создают движок с `fixedViewScale=false` и сохраняют
  прежнюю аспектную подгонку: WB и dark — `Color check: 48/48 OK`, `White clip check: OK`.
- **Проверки.** `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS
  (109/109 tests)` (22 Domain, 15 Data, 66 Presentation, 6 Guard): политика ширин/высот и границы
  ±1 (870/869, 1332/1331, 1634/1633, 1110/1109, 592), минимум панели 490×466, фиксированный
  масштаб/изотропия на 490×466, 792×847, 490×900, 1200×466, HiDPI×2, zoom 0,5.
  Ручные GUI-пункты (сжатие до минимума, клики по отверстиям, отсутствие сжатия модели при
  ресайзе, отстыкованное окно) — в `tools/mac_check.md`, статус «ждёт пользователя».

## 13. Windows-доработка 29.12.2026: минимум окна, столбец кнопок, адаптивный масштаб, иконка

- **Минимум окна.** Ширина контента `CELL_INSET+VIEW_MIN_WIDTH+HALF_GAP+TABLES_MIN_WIDTH+CELL_INSET = 18+490+14+330+18 = 870` (+ декорации 14 = окно 884); высота — по минимальному контенту colorPicker с колонкой кнопок (`floorH/visibleH/requiredContentH/requiredFullContentH/minContentH`); на реальном `colors.json` (4 цвета, таблицы 330) floorH=701, minContentH=750, окно **884×788**. `ColorPickerFrame`: таймеры минимума удалены; минимум удерживает нативная MFC-подписка `WindowsResizeGuard` на `WM_GETMINMAXINFO` через JNA subclass-based: `comctl32` `SetWindowSubclass`/`DefSubclassProc`/`RemoveWindowSubclass` (имена с fallback на ординалы 410/413/412 при `UnsatisfiedLinkError`), порядок как в MFC — сначала `DefSubclassProc`, затем только для `WM_GETMINMAXINFO` — `ptMinTrackSize = ceil(logical × DPI/96)` (`GetDpiForWindow`), не уменьшая системный минимум; `WM_NCDESTROY` → `RemoveWindowSubclass` и `attached=false`; `detach()` вызывает `RemoveWindowSubclass` строго один раз; весь `attach()` в `try/catch Throwable` (сбой JNA → guard выключен, минимум остаётся на Swing `setMinimumSize` + holder); kill-switch `-Dcolorpicker.resizeGuard=false` читается в `private static final boolean ENABLED`. Объект один на окно, логический `setMinimumSize` остаётся для Swing-клампа; holder-обёртка contentPane держит `rootPanel` не меньше контентного минимума (вьюшка не ниже 490×466 даже транзиентно); декорации считаются по holder/contentPane (14×38), а не по rootPanel; `componentResized` с неизменившимся логическим размером игнорируется (`lastFrameWidth/lastFrameHeight`). `StandDockHost`: та же подписка на окно визуализации, внешний минимум по фактическому зазору окна/contentPane → панель ровно 490×466 (окно 504×504 логических), логический минимум обновляется в `windowOpened`. Подробности и замеры — `docs/BUGS.md` (BUG-V-04, BUG-V-09, BUG-H-01).
- **Кнопки fallback.** `ColorPickerLayoutState.BUTTON_READABLE_MIN_WIDTH=116` px (самая длинная подпись «Назначение цветов» в шрифте 11 px 108 px + поля 8 px); при ширине кнопки ряда <116 — вертикальный столбец на всю внутреннюю ширину таблиц (с этапа B раскладка `FallbackButtonsPanel` — MigLayout с динамическими ограничениями ряда/столбца и revalidate вместо `GridLayout(n,1)`): 330/3 → 306×32, шрифт 10, `pagerHeight=16+3·32+2·8=128`, порог таблиц 388/387 (3 кнопки) и 264/263 (2 кнопки); ряд при полной ширине (792/3 → 250×26/9). `FallbackButtonsPanel` перестраивает ориентацию в `applyMetrics/rebuild`, `getPreferredSize/getMinimumSize` учитывают столбец, `isVertical()`. Высота окна и минимум учитывают столбец автоматически. Жалоба относилась к плашке fallback; `StandControlsBar` измерена — preferred 461≤490 px в обоих состояниях, кнопки и тултипы помещаются при вьюшке 490×466, адаптация полосы не требовалась.
- **Крупный план модели.** `StandCamera.fillDistance(min,max,fovDeg,aspect)` вписывает по фактическому аспекту 8 углов габарита, кольцо свечения r=200 мм на `TABLE_Y` (96 точек) и дугу полутени-стола r=280 мм ±36° вокруг +X (13 точек) с полем `VIEW_FILL_MARGIN=0.04` по бокам/сверху и `VIEW_FILL_MARGIN_BOTTOM=0.08` снизу под полосой кнопок; диск r=360 мм (`TABLE_RADIUS`, `TABLE_Y=-7.2`, общие со `StandOverlayMesh`) по бокам уже не помещается; перспектива изотропна по X/Y, `viewProj` для ID-кликов тот же; `StandSceneRenderer.setViewFillEnabled(true)` (GUI), постеры остаются на `fitDistance`. Замеры (`fillDistance`): 490×466 903,8; 792×847 912,8; 1200×466 903,8 (низ); 980×932/1584×1694 ×2; 490×900 1482,7 (бока кольца). Ожидания плана 968,5/1589 расходятся с фактическими >±1 при собственных пиксельных замерах плана (полу-тьма θ=0 на 0,92·h) — зафиксировано в BUG-H-03.
- **Иконка Windows.** `tools/RenderIconIco.java` пишет `assets/app_icon.ico` из того же `AppIconFactory.createAppIcon(s)` (7 кадров 16,24,32,48,64,128 BMP DIB 32 bpp + 256 PNG; 256 попиксельно равен macOS `RenderIcon` icon_128x128@2x.png maxdiff=0). `windows/build-app.bat` собирает `jpackage --type app-image --icon assets\app_icon.ico` без консоли (модули java.base/java.desktop/java.prefs/java.logging/jdk.unsupported); `windows/build-dist.bat` копирует ICO и вызывает его; `run_colorPicker.bat --test` не изменён. Детали — BUG-V-07.
- **Пустое серое окно FlatLaf.** `UiTheme` инициализировал семейства шрифтов через `GraphicsEnvironment` до `FlatLaf.setup()` на Windows HiDPI → окно оставалось серым #3C3F41 при исправном `printAll`; семейства вынесены в ленивый `UiTheme.Families` и определяются после setup. Детали — BUG-V-08.
- **Проверки.** `cmd /c build.bat` → Built; `runtime\jdk\bin\java.exe "-Djava.awt.headless=true" -jar color-picker.jar --test` → `SELF-TEST RESULT: PASS (113/113 tests)` (22 Domain, 15 Data, 70 Presentation, 6 ArchitectureGuard); WB/dark постеры `Color check: 48/48 OK`, `White clip check: OK`; GUI-скриншоты и замеры в `C:\Users\HOME_PC\AppData\Local\Temp\kilo\fixcheck\` (01 старт 884×813, 03 старт из сохранённых 665×813→884×788, 04 после перетаскивания 884×788 со столбцом кнопок, 05 большое окно 1634×973 с рядом кнопок). Порядок деградации по ширине (правая колонка первой, вьюшка/модель позже) и актуальный счётчик 137/137 — раздел 17.

## 14. Доработка 29.12.2026: выделение, крупный план, Alt+Tab

- **Alt+Tab (BUG-H-01).** Матрица 2×2 (guard on/off × ассет есть/нет, 20 нажатий Alt+Tab скриптом
  `%TEMP%\kilo\alttab\run_alttab.ps1`) краш не воспроизвела (вариант D): процесс жив во всех ячейках,
  закрытие WM_CLOSE идёт Java-путём, код 0, `hs_err_pid*` нет, в Application Error новых записей нет.
  Добавлен kill-switch `-Dcolorpicker.resizeGuard=false` (`ENABLED` static final) и диагностический
  JUL-лог (удалён до коммита). Фикс `WindowsResizeGuard` — subclass-based `SetWindowSubclass`/
  `DefSubclassProc`/`RemoveWindowSubclass` (порядок MFC, только `WM_GETMINMAXINFO` и `WM_NCDESTROY`,
  volatile поля, `attach()` в try/catch Throwable); повторная проверка GUI 20 Alt+Tab — процесс жив,
  `--out` не изменился.
- **Старт ↓ и выделение (BUG-H-02).** `loadOrDefault()` выделяет активную основную роль
  (`MAIN(BACKLIGHT)` на старте), `SwatchSelection` по умолчанию остаётся `NONE`; `onHsvSubmitted` —
  no-op при совпадении округлённых HSV с показанными (BUG-H-04). Домен: `HighlightState`,
  `HighlightPolicy` (+`Context`, `editsMainRole`), `PaletteHighlightPolicy`, `AssignmentHighlightPolicy`,
  `HighlightService`; VM: компонент `highlight`; контроллер: новый ctor с сервисом и хелпер `standVm`
  с `HighlightState.NONE`. Вьюхи: `PaletteSwatch.setSelected`/рамка ICE 2 px + белый кант, `PaletteCard.showHighlight`,
  `AssignmentCard.update(vm)` без `selectWindow`/`selectedWindow`, `ColorPickerFrame.render/syncCardWindows`;
  `StandDockHost` без `setOnPickId`/`onPickId`. Правило: рамка палитры — первый пресет с тем же RGB;
  плитки — все окна с тем же RGB, кроме правки роли ↓ (тогда пусто); фон 3D не меняет выбор и подсветку.
  Тесты: `testHighlightPolicies`, `testServices`, `testControllerInitial`, `testPaletteHighlight`,
  `testAssignmentWindowSelection`, `testDialogCardSync`, `testControllerFields`; на тот момент 115 тестов (после этапа A — 120, после этапа B — 129).
- **Крупный план 3D (BUG-H-03).** `StandCamera`: константы `GLOW_MARGIN_MM=55`, `SHADOW_FRACTION=0.5`,
  `SHADOW_ARC_DEG=36`, `SHADOW_ARC_STEPS=12`, `GLOW_RING_SAMPLES=96`, `VIEW_FILL_MARGIN=0.04`,
  `VIEW_FILL_MARGIN_BOTTOM=0.08`; `glowRadius`=200, `shadowRadius`=280, `fillSamples` = 8 углов + 96 кольцо +
  13 дуга; `fillFits` с нижним полем 8%. Фактические дистанции: 490×466 — 903,8 (низ), 792×847 — 912,8
  (бока дуги), 1200×466 — 903,8 (низ), 980×932/1584×1694 ×2, 490×900 — 1482,7 (бока кольца; max|x|=0,92·w/2);
  ожидания плана 968,5/1589 расходятся >±1, при этом собственные пиксельные ожидания плана (верх модели 138,
  низ 357, кольцо 383, полу-тьма θ=0 y=429=0,92·466) совпадают с фактической реализацией. Диск r=360 мм по
  краям обрезается, полу-тьма θ=0 на 0,92·h для кадров с низом; постеры не изменились (WB/dark 48/48 OK,
  White clip OK).
- **GUI-смоук (скриншоты `%TEMP%\kilo\fixcheck\h_*.png`).** Старт: рамка ↓ в списке, рамка пресета ↓ в
  палитре, плитки без рамок, вьюшка крупная (модель, свечение снизу, полстола над полосой кнопок). Клик ∞ →
  рамки всех 44 плиток; клик ↓ → рамки плиток сняты, рамка пресета осталась; палитра → цвет ↓ и рамка пресета;
  «Добавить в список» и клик слота списка → рамки всех окон цвета и пресета; сжатие до 1326×1182 физ.
  (884×788 лог.) — выделение сохранено, открыты окна «Палитра проекта» и «Назначение цветов окон 1–44» —
  рамки в них те же; клик ↓ → в диалоге рамки сняты, рамка палитры осталась; клик по окну 3D при непустом
  списке → рамки всех окон цвета; клик по фону → выделение без изменений; HEX `#123456` → рамка палитры
  исчезла (цвет вне палитры); 20 Alt+Tab → процесс жив и отвечает, `--out` не изменился; закрытие WM_CLOSE —
  выход без зависаний. Порядок деградации при ресайзе по ширине исправлен 30.12.2026 — раздел 17 (правая
  колонка деградирует первой, вьюшка/модель позже).

## 15. Этап B: адаптивное сжатие по вертикали, Compressible, MigLayout (30.12.2026)

- **Протокол `Compressible`** (`presentation.view.component`): оси HORIZONTAL/VERTICAL; вьюха знает только свои шаги — `freeReserve`, `nextStepRelease`, `applyNextStep`/`restoreStep`/`reset` с возвратом px, `degradedLevel`, порог `unstretchedExtent`, замер `preferredHeightForWidth`. Соседей/политику/контейнер вьюхи не знают.
- **Порог масштаба 3D по ширине** (`StandCamera`): `fillBaseDistance`, `fillUnscaledAspect` (≈0.947), `unscaledHeightForWidth(width)` (490→518, 792→837, 1200→1268; не константа 466), `fillScale(width,height)=min(1,h/u)` (кэш по ширине в панели/рендере), `fillViewDistance = base*max(1,h/u)`; `StandSceneRenderer.fillView` использует его, поэтому при высоте ≥ порога пиксельный масштаб модели постоянен, ниже порога масштабируется. `StandRenderPanel` реализует `Compressible`: вертикальный запас = `height − unscaledHeightForWidth(width)` (≥0), затем шаг масштабирования; минимум 490×466 сохранён.
- **Шапка** (`HeaderPanel`, MigLayout): вертикальные состояния FULL=78 → NO_SUBTITLE (подзаголовок скрыт, высота динамическая по бренду/заголовку, сейчас 66) → COLLAPSED=0 (бренд/заголовок/подзаголовок/фон/линии не рисуются, paint при height 0 пуст). Горизонтальные ступени 720/450/260 и порог списка 430 вынесены в `ColorPickerLayoutState` (`headerHorizontalLevel`, константы `HEADER_*`, `SELECTED_HEADER_TWO_ROWS_BELOW`) и применяются оркестратором; `doLayout` шапки без побочных мутаций.
- **Оркестратор слева** `AdaptiveColumnPanel` + `AdaptiveColumnLayout`: упорядоченные дети с приоритетами осей; docked левая колонка = шапка (fixed приоритет 0) + `standPane` (stretch приоритет 1, delegate `StandRenderPanel`), поля 10/18/8/0. Строгий порядок при сжатии высоты: свободный запас вьюшки → подзаголовок шапки (−12) → вся шапка (→0) → масштабирование модели; рост восстанавливает в обратном порядке; состояние детерминировано по высоте (без осцилляции). Фактические пороги при ширине ячейки 810 (вьюшка 792, порог 837, статус 31): FULL контент ≥964, NO_SUBTITLE ≥952, COLLAPSED ≥886, ниже 886 модель масштабируется; при 490-вьюшке порог 518.
- **Политика** `ColorPickerLayoutState` учитывает эффективную высоту шапки (clamp 0..78): при COLLAPSED docked минимум = `status+18+max(floorH,466)` (малые карточки 514 вместо 592; реальные цвета floorH=701 → 749 доминирует); компактная высота падает на 78.
- **Правая колонка**: `ColorPickerCard` (FULL→NO_DETAILS→HEX_ONLY шаги по обеим осям), `SelectedColorsCard` (узкий двухстрочный заголовок <430, скрытие заголовка), `PaletteCard` (колонки/скрытие заголовка), `AssignmentCard`, `FallbackButtonsPanel` реализуют `Compressible`; общая стратегия `PreferredHeightStrategy` заменила дублированный `layoutTree`/`preferredHeightForWidth` в трёх карточках, `ColorTablesPanel.measureHeights` идёт по протоколу без instanceof по типам. `ColorTablesOrchestrator` применяет режимы/видимость/детали/метрики и решает политику; `ColorPickerFrame.updateResponsiveLayout` оставляет только оконные колбэки/минимум/размер. `FallbackButtonsPanel` внутри на MigLayout (динамические ограничения ряда/столбца, revalidate). `DockedColumnsLayout` сохранён для ширин/ячейки.
- **Зависимость:** `net.miginfocom:miglayout-swing:11.4.2` (+core) в `pom.xml`, в fat jar 40 классов `net/miginfocom/`; лицензий не добавлено.
- **Проверки этапа B (30.12.2026):** `cmd /c build.bat` → Built; `--test` → `SELF-TEST RESULT: PASS (129/129 tests)` (24 Domain, 16 Data, 83 Presentation, 6 ArchitectureGuard); GUI-смоук Windows со скриншотами в `%TEMP%\kilo\stageb_gui2\` (01 полный 994, 02 запас 980, 03 порог 964, 04 без подзаголовка 960, 05 шапка исчезла 940, 06 масштаб 820, 07 глубокий масштаб 660, 08 восстановление масштаба 890, 09 возврат подзаголовка 952, 10 полный 964, 11 узкое окно 870×900 — HEX_ONLY/узкий заголовок/столбец кнопок); багхунт — `docs/BUGS.md` раздел «Багхунтинг адаптивного сжатия по вертикали (30.12.2026)», `BUG-VC-01..05`. Ручные пункты macOS — `tools/mac_check.md` (раздел «Сжатие по вертикали»).

## 16. Этапы C/D: декомпозиция окна, границы, окна карточек, финальные проверки (30.12.2026)

- **God-class устранён:** `ColorPickerFrame` 868 → 255 строк (целевой порог <400), остался тонким окном: жизненный цикл `JFrame`, корень/holder, порядок связывания хостов/оркестраторов, подписка на тему, оконные события (opened/closed/iconified/deiconified), resize/move-колбэки, минимум окна (`WindowsResizeGuard` + декор), `render`/`showStatus`/`beep`. Карточки, видимость/режимы/метрики, границы и окна карточек он не знает.
- **Новые роли (без `*Helper/*Utils/*Manager`, один public-класс/файл, конструкторная инъекция):**
  `WindowLayoutOrchestrator` (дерево docked/compact, адаптивность, закрытие недоступных окон, active кнопок, минимум/рост окна, `detailsRequested`, `refreshThemeBackgrounds`, `dockedContentHeight`), `ColorTablesHost` (правая колонка: карточки + плашка + `ColorTablesOrchestrator`, `render`, замеры, `setButtonActive`), `CardWindowsHost` (три окна карточек: создание карточек-дубликатов и `CardWindowHost`, toggle/show/closeUnavailable/sync/applyThemeAndRefresh/dispose, колбэки открытия, вариант без назначения), `WindowBoundsHost` (выбор стартового экрана, запись экрана, старт-план, debounce 350 мс, saveNow/stopDebounce, docked-границы, планы dock/compact), `WindowBoundsController` (чистая политика границ без Swing/таймеров), `WindowShell` (контракт окна, реализуется `ColorPickerFrame`). `CardWindowHost` и `StandDockHost` сохранены как отдельные окна.
- **Потоки:** `ColorPickerFrame` → `render(vm)`: `ColorTablesHost.render` → `StandDockHost.update` → `CardWindowsHost.sync` → статус → `WindowLayoutOrchestrator.onContentRendered`; resize/move: `WindowLayoutOrchestrator.onFrameSizeChanged`/`boundsHost.scheduleSave(canScheduleBoundsSave())`; dock change: `WindowLayoutOrchestrator.onDockChanged` → `WindowBoundsHost.planDocked/planCompact` → `window.setBounds`; открытие/закрытие окон карточек: `CardWindowsHost` → колбэк → `WindowLayoutOrchestrator.onDetailsWindowChanged/onCardWindowChanged`.
- **Дефект BUG-F-01 (HiDPI):** `logicalScreenBounds` делил логические `GraphicsConfiguration.getBounds()` на масштаб `defaultTransform`, получая 1707×960 вместо 2560×1440 на Windows 150%; сохранённые границы `(300,120,1400,1000)` при рестарте прижимались к `(300,0,…)`, центрирование старта смещалось влево. Исправлено (только логические `getBounds()`), покрыто headless-тестом и GUI-рестартом (восстановлено ровно `300,120,1400,1000`); запись — `docs/BUGS.md`, раздел «Багхунтинг декомпозиции окна (30.12.2026)».
- **Проверки этапа C/D:** `cmd /c build.bat` → Built; `--test` → `SELF-TEST RESULT: PASS (134/134 tests)` (24 Domain, 16 Data, 88 Presentation, 6 ArchitectureGuard; актуально после исправления порядка деградации по ширине 30.12.2026 — PASS 137/137: 91 Presentation, см. раздел 17); новые headless-тесты — см. раздел 6; GUI-смоук Windows (временный `--out`, скриншоты `%TEMP%\kilo\stagec_gui\`): docked/compact/undock/dock обратно, вертикальный порядок сжатия и рост, пороги FULL/NO_DETAILS/HEX_ONLY docked и compact (600/430), окна трёх карточек из плашки и синхронизация/подсветка в обе стороны, темы WB/dark (шапка/иконки), resize+move сохраняются и восстанавливаются после рестарта (включая debounce и screenId), Alt+Tab туда-обратно, кнопки управления вращением. Ручная часть macOS (Apple Silicon) — в `tools/mac_check.md`, раздел «Этап C/D (30.12.2026)»: `WindowBoundsController`/`WindowBoundsHost` HiDPI-границы, `CardWindowsHost` окна карточек/темы/иконки, вертикальное сжатие; Compose не входил.

## 17. Порядок деградации при ресайзе по ширине (30.12.2026)

- **Жалоба пользователя и причина (BUG-R-01).** При сжатии окна сначала сжималась 3D-модель, и только потом
  панели справа превращались в кнопки/деградировали. Причина в `ColorPickerLayoutState.widths(docked, W)`:
  при `1332≤W<1634` правая колонка держала полную ячейку 810 (таблицы 792 FULL), а левая вьюшка сжималась
  `792→490`; поскольку при высоком кадре пиксельный масштаб модели пропорционален ширине вьюшки
  (`threshold = unscaledHeightForWidth(viewWidth)`, `fillScale=min(1,h/threshold)`, масштаб ∝ threshold·scale),
  модель уменьшалась уже на первых пикселях сужения окна, тогда как правая колонка деградировала лишь при
  `W<1332` (таблицы <792). Замер живого окна до фикса (`%TEMP%\kilo\resizeorder\probe_before.txt`):
  1634→view792/tables792/FULL/modelPx824; 1620→view778/tables792/FULL/modelPx809; 1500→view658/tables792/
  FULL/modelPx685; 1332→view490/tables792/FULL/modelPx510 (модель уже на 38% меньше, справа всё ещё FULL);
  1300→tables760/NO_DETAILS/плашка только здесь. Красные тесты: `testResizeWidthOrderRegression` и
  `testResizeOrderEventFlowOrchestrator` (135/137 PASS до фикса).
- **Фикс ширины.** `ColorPickerLayoutState`: константы `LEFT_FULL_CELL_WIDTH=810`, `RIGHT_MIN_CELL_WIDTH=348`,
  `DOCKED_FULL_WIDTH=1634`, `DOCKED_RIGHT_ABSORB_MIN_WIDTH=1172`; `widths`: `W≥1634` — обе колонки растут
  поровну; `1172≤W<1634` — левая 810/вьюшка 792 неподвижны, правая `W−824` (810→348), таблицы `W−842`
  (792→330, режимы FULL→NO_DETAILS на 1633→1412→HEX_ONLY на 1411, кнопки ряд→столбец на 388/387 = окна
  1230/1229); `870≤W<1172` — правая 348/таблицы 330, левая `W−362` (810→508), вьюшка `W−380` (792→490),
  модель масштабируется только здесь; ниже 870 — минимум (левая 508/вьюшка 490, правая 348/таблицы 330).
  Compact не менялся. Замер после фикса (`probe_after.txt`): 1634..1172 — view792, threshold824, modelPx824.0
  неизменны при tables792→330 и деградации справа; 1171 — view791, threshold823, modelPx823 только теперь;
  1110 — view730/threshold760; 870 — view490/threshold510; вертикальный порядок подтверждён тем же пробником:
  right height-fallback на contentH 975 при шапке FULL и modelPx824, затем NO_SUBTITLE на 950, COLLAPSED на
  900 (modelPx824), масштаб модели только с 870 (0.996; 858→0.982; 820→0.936).
- **События и тесты.** `WindowLayoutOrchestrator.updateResponsiveLayout` вызывает `ColorTablesHost.apply`
  (правая колонка: режимы/видимость/плашка) до раскладки дерева, поэтому правая деградация применяется
  синхронно в событии resize, а вьюшка меняет ширину только на раскладке при `W<1172` (без кадра с неверным
  порядком). Три новых теста: `testResizeWidthOrderRegression` (границы 1634↔1633, 1412↔1411, 1230↔1229,
  1172↔1171, 870↔869, прогрессия таблиц 792→330, неизменность порога/масштаба модели до 1172),
  `testResizeVerticalOrderCombined` (порог height-fallback правой колонки раньше масштаба модели; цепочка
  шапки FULL→NO_SUBTITLE→COLLAPSED→масштаб; свип вниз и вверх без осцилляции),
  `testResizeOrderEventFlowOrchestrator` (реальный оркестратор/панели: 1634→1620→1400→1172→1171→рост,
  правая деградация до раскладки, вьюшка 792 до 1172, восстановление без осцилляции). Итог: Built;
  `--test` → `SELF-TEST RESULT: PASS (137/137 tests)` (24 Domain, 16 Data, 91 Presentation, 6 ArchitectureGuard).
  GUI-смоук Windows (реальный jar, временный `--out`, скриншоты `%TEMP%\kilo\resizeorder\r_*.png`):
  горизонталь 1634/1633/1620/1500/1400/1230/1200/1172/1171/1110/870 — справа режимы FULL→NO_DETAILS→HEX_ONLY
  и плашка/столбец деградируют первыми при неподвижной вьюшке 792 и неизменном масштабе модели, ниже 1172
  вьюшка сжимается 792→490 и модель масштабируется; вертикаль 1000/975/950/900/870 — плашка справа первой,
  затем подзаголовок, шапка, масштаб; рост восстанавливает обратно; dock↔undock, окно палитры (830×251),
  тема dark и compact без регрессий; Preferences восстановлены. Багхунт — `docs/BUGS.md`, раздел
  «Багхунтинг порядка деградации при ресайзе (30.12.2026)», `BUG-R-01..02`; ручные пункты macOS —
  `tools/mac_check.md`, раздел «Порядок деградации при ресайзе по ширине (30.12.2026)».


**Доработка 01.01.2027 (ветка `agent/2027-01-01-mac-layout-divider-icon`): экранный старт на Mac Retina 1512×982, перегородка, иконка macOS вида сбоку.**
- Причина жалобы: естественный docked-контент 1634×973 (окно 1634×1001) не влезал в рабочую область Mac 1512×944; ОС ужимала окно до ~1343×884/992×780, правая колонка деградировала до HEX_ONLY и плашки (палитра/назначение скрыты), вьюшка оставалась 792. `ColorPickerCard.getPreferredSize` для FULL возвращал жёсткие 272, поэтому компактные отступы не уменьшали высоту.
- Экранный план `ColorPickerLayoutState.screenFit` в `WindowLayoutOrchestrator.prepareStartupLayout(Rectangle usableArea)` (вызывается из `ColorPickerFrame` с `boundsHost.startupUsableBounds()`): активен, если естественный контент не влезает, но `usableW ≥ FULL_CONTROLS_MIN_WIDTH=1332` и `usableH−deco ≥ компактной высоте контента`; компактные отступы карточек (`setCompactSpacing`: высоты 258/194/173/225, таблицы 862 вместо 925) без скрытия заголовков/кнопки очистки; старт 1512×910 (окно 1512×938 в (0,44)); правая колонка держит полные таблицы 792 FULL, левая вьюшка сжимается до 670; сохранённые сжатые границы игнорируются при `screenFitPreferred`. 1200×800/800×600/1366×768/портрет — legacy-деградация. `WindowBoundsHost.startupConfiguration()` больше не подменяет StubWindow физическим экраном (тесты детерминированы на macOS).
- Перегородка `SplitDivider` (14 px, курсор E_RESIZE, линия+ручка, тема): drag вызывает `WindowLayoutOrchestrator.moveDividerTo` → `splitWidths` (клэмп left 508..W−14−348), перестраивает `ColorTablesHost.apply(..., splitLeft)` и `DockedColumnsLayout` (3 компонента); позиция сохраняется в Preferences `dividerLeftCellWidth` (`DockStateRepository.load/saveDividerLeftCellWidth`) и грузится в `prepareStartupLayout`. В экранном режиме без ручной позиции действует авто-сплит 688/810.
- Иконка macOS: ICNS/Dock теперь из мастера вида сбоку `assets/app_icon_wb.png` (`mac/tools/RenderIcon.java` → `createMasterIcon`, `mac/make-icon.sh` проверяет `app_icon_wb.png` в jar), `ColorPickerApp.prepareMacDockIcon()` кладёт временный PNG в `apple.awt.application.icon`, `run_colorPicker.sh` на macOS предпочитает свежий `.app` (совпадает jar через `cmp`), иначе `java -Xdock:icon=... -jar`. Windows ICO/app-image остаются на 3D-мастере угла `app_icon_app.png`. Проверено: `sh mac/build-app.sh` код 0, `NSRunningApplication.icon` процесса `.app` = мастер вида сбоку с ∞.
- Тесты: 6 новых в `PresentationSelfTest` (`testScreenFitPlan`, `testSplitWidthsAndSolve`, `testCompactSpacing`, `testScreenFitStartupOrchestrator`, `testSplitDividerDragAndPersistence`, `testMacDockIconResource`) + расширен `testDockStateRepository`; итог `SELF-TEST RESULT: PASS (143/143 tests)` (24 Domain, 16 Data, 97 Presentation, 6 ArchitectureGuard). Документы: `README.md`, `ARCHITECTURE.md`, `TESTING.md` раздел 16, `BUILD.md`, `tools/mac_check.md`, `docs/BUGS.md` «Багхунтинг macOS UI (01.01.2027)» (`BUG-MAC-UI-01..02`). Ручные GUI-пункты (перетаскивание перегородки мышью, иконка в реальном Dock, визуальный осмотр карточек) — в `tools/mac_check.md`; пользовательский `colors.json` не трогали (временный `--out`).

## 18. Доработка 01.01.2027 (часть 2): персистентность окна, этапная деградация и грид выбранных цветов

Ветка `agent/2027-01-01-layout-persistence-degradation` от `main`; жалобы пользователя: окно на Mac
каждый раз открывается на весь экран вместо сохранённых размеров; при уменьшении окна справа сразу
схлопываются обе карточки (палитра и назначение) в кнопки; нужна поэтапная деградация с приоритетом
палитры и дальнейшая деградация вьюшки текущих цветов (сначала зазор от заголовка до грида до ~2 мм,
затем пропорциональное сжатие плиток и шагов грида), плюс задел под горизонтальное поглощение ширины
этой вьюшкой.
- **Стартовый экран и перегородка по умолчанию.** `ColorPickerLayoutState.DEFAULT_DIVIDER_LEFT_CELL_WIDTH=601`
  и `screenFitSplitLeftCell(w)` → 601 в допустимых границах: на экране 1512 старт 1512×938 в (0,44),
  левая ячейка 601 (вьюшка 583), правая 897 (таблицы 879 FULL); все четыре карточки видны в компактных
  отступах. Совпадает с эталонным скриншотом пользователя (полные контролы справа, крупная 3D слева).
- **Восстановление сохранённых границ.** `WindowBoundsController.startupBounds(..., screenFitPreferred)`:
  при наличии сохранённых границ окно на том же компьютере ВСЕГДА восстанавливает их (с прижатием к
  экрану и минимумом по фактической ширине/высоте); экранный план применяется только при первом запуске
  без сохранённых границ. Сохраняются `mainWindow*` и `dividerLeftCellWidth` в Preferences; состояние
  деградации детерминировано выводится из сохранённых границ, перегородки и компактного режима экрана
  (на том же Mac воспроизводится точно). Проверено тестом и живым перезапуском.
- **Этапная вертикальная деградация справа** (`ColorPickerLayoutState.solve` + `ColorTablesOrchestrator.apply`):
  1) при нехватке высоты палитра сворачивается ПЕРВОЙ — скрывается карточка, в плашке остаётся только
  кнопка «Палитра проекта» (`buttons(tablesWidth, palette, assignment, details)` + флаги `showPaletteButton/
  showAssignmentButton` в `FallbackButtonsPanel`), назначение остаётся видимым; 2) затем `SelectedColorsCard`
  сжимается шагами VERTICAL: сначала уменьшаются вертикальные отступы/зазор «заголовок → грид» до минимума
  (~2 мм визуально: `MIN_HEADER_GAP=2`, `MIN_VERTICAL_PADDING=2`), затем масштаб грида 0.9→0.8→0.7
  (плитки и шаги пропорционально меньше через `ColorGridContainer.setGridScale`, `ColorSequence.hgap/vgap`,
  `MainColorsContainer.wideWidth/wideHeight`, `SelectedColorsPanel.setGridScale/contentHeightForScale`,
  `CapacityOrientationStrategy.choose(width,count,scale)`, масштабируемая отрисовка `ColorSlot`), в конце
  (уровень 5) скрывается заголовок; 3) только после исчерпания шагов выбранных цветов сворачивается
  назначение и появляется вторая кнопка. Оркестратор детерминированно сбрасывает/применяет шаги по
  фактическому дефициту высоты (`heightShortage` в `Result`) и сохраняет назначение видимым, пока грид
  может поглотить дефицит. По ширине (<792) поведение прежнее: обе карточки сворачиваются сразу, режим
  «Цвет» поглощает ширину FULL→NO_DETAILS→HEX_ONLY (пользователь подтвердил «пока что это верно»).
- **Задел под горизонтальное поглощение выбранными цветами (план доработок).** В `SelectedColorsCard`
  добавлены пустые методы `horizontalAbsorptionStepRelease/applyHorizontalAbsorptionStep/
  restoreHorizontalAbsorptionStep/isHorizontalAbsorptionApplied`, уже встроенные в протокол `Compressible`
  (после шага узкого заголовка <430): будущая доработка заполнит их сжатием грида/зазоров по горизонтали
  аналогично шагам режима карточки «Цвет», оркестратор и `selectedHorizontalLevel(tablesWidth)` уже
  вызывают протокол. Сейчас методы возвращают 0/false (тест проверяет пустой шаг).
- **Детерминированные замеры высот.** `AssignmentCard`, `ColorPickerCard`, `SelectedColorsCard` считают
  `preferredHeightForWidth` чистыми формулами отступов/видимых блоков без `layoutTree` (устранён
  плавающий тест из-за гонки `PreferredHeightStrategy` с EDT при повторных revalidate; `BUG-MAC-UI-04`).
- **Тесты и проверки.** `./build.sh` → Built; `./run_colorPicker.sh --test` → стабильно
  `SELF-TEST RESULT: PASS (145/145 tests)` (4 прогона подряд): обновлены ожидания дефолтной перегородки
  601/таблиц 879/вьюшки 583, этапного height-fallback (палитра→грид→назначение), вертикальных шагов
  `SelectedColorsCard` (зазор → масштаб плиток 64×44→меньше → заголовок → откат 64×44), добавлены
  `testScreenFitStartupRestoresSavedBounds` (сохранённые 1360×832 в (54,61) восстанавливаются при
  активном screenFit, состояние NO_DETAILS/плашка 3 кнопки воспроизводится), `testStagedHeightDegradationOrchestrator`
  (палитра одна кнопка → выбранные цвета поглощают дефицит → назначение последней), проверки
  `screenFitPreferred` в `testWindowBoundsControllerStartupAndDockPlans`. Документы: `TESTING.md`,
  `docs/BUGS.md` (`BUG-MAC-UI-03..05`). Пользовательские `colors.json` и Preferences не удалялись.

## 19. Доработка 02.01.2027: горизонтальное сжатие карточки назначения (уточнение пользователя)

Ветка `agent/2027-01-02-assignment-horizontal-scale` от `main`; пользователь уточнил, что вьюшка
с текущими цветами углов — это `AssignmentCard` («Назначение цветов окнам 1–44»), а не только
`SelectedColorsCard`: при сужении карточки сначала должно исчезать пустое поле слева от плиток
между подписью «УГОЛ N / окна …» и сеткой цветов, и лишь затем уменьшаться квадратики плиток.
- `CornerLabel` получил `PREFERRED_WIDTH=108`, `minimumContentWidth()` по метрикам текущих шрифтов
  темы (текст начинается с x=12, правый запас 3 px; на macOS Helvetica Neue минимум 66–72 px) и
  упругий `setElasticWidth(width)`. `ColorPickerLayoutState.ASSIGNMENT_HORIZONTAL_FULL_WIDTH=879`
  — опорная ширина карточки на стартовом экране 1512 с перегородкой 601.
- `AssignmentCard.doLayout()` перед `super.doLayout()` считает дефицит ширины относительно 879:
  пока ширина карточки падает 879→843, на ту же величину сжимается колонка подписей (108→72,
  общий минимум по всем углам), а плитки окон сохраняют ширину; после исчерпания поля плитки
  уменьшаются через GridLayout, шаги сетки масштабируются пропорционально (6→4 px минимум).
  При росте карточки поле и плитки восстанавливаются в обратном порядке.
- Тест `testAssignmentHorizontalElasticOrder`: на 879 подпись 108 px и плитки полные; на 860
  подпись ~89 px, ширина плиток ±1 от полной; на 792 подпись равна общему минимуму текста,
  плитки меньше; на 879 всё восстанавливается. Итог: `./build.sh` → Built,
  `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (146/146 tests)`.
  Документы: `TESTING.md`, `docs/BUGS.md` (`BUG-MAC-UI-06`).

## 20. Доработка 02.01.2027: глубокое сжатие назначения и вспышка окон при старте

Ветка `agent/2027-01-02-deep-compression-and-startup-flash` от `main`; по видео и жалобе пользователя.
- **Глубокое сжатие `AssignmentCard` (уточнение к BUG-MAC-UI-06).** Жалоба: плитки «прыгают» при
  сужении и схема пропадает слишком рано; нужно ужимать сами квадратики примерно вдвое, убирая с них
  мелкие нечитаемые надписи, затем сжимать промежутки. Реализовано:
  - горизонтальная фаза: 879→843 сжимается пустое поле подписей 108→72 (плитки неизменны); ниже
    скрываются надписи плиток (`WindowTile.setTextVisible(false)`), квадратики уменьшаются
    пропорционально до 44→20 px (`rowHeight` ≈ ширине плитки, форма близка к квадрату), после
    достижения плиткой ~30 px шаги сетки сжимаются 6→2 px (шаг сжатия начинается на 498 px и
    достигает 2 px к 330 px); подписи углов при высоте ряда <34 px переходят в компактную
    однострочную отрисовку «УГОЛ N» (высота до 20 px). `WindowTile` масштабирует радиус скругления.
  - вертикальная фаза протокола `Compressible`: уровни 3–6 скрывают надписи плиток при старте сжатия
    и уменьшают высоту плиток/строк 44→38→32→27→22 px (=вдвое), уровень 7 сжимает вертикальные
    отступы/промежутки (compact: поле сверху 6→4, снизу 4→2, зазор углов 1→0, vgap 2→0).
    `ColorTablesOrchestrator` после исчерпания шагов выбранных цветов применяет шаги назначения и
    только потом сворачивает его в кнопку; при росте всё откатывается. Ряд углов использует
    собственный стековый `LayoutManager` вместо кэширующего `BoxLayout` (устранены залипания высот).
  - `ColorPickerLayoutState.assignmentHorizontalLevel(tablesWidth)=2` при tables<792, при ширине
    <792 карточка назначения остаётся видимой внутри `widthFallback` (палитра уже кнопка, плашка
    показывает «Палитра проекта» + «Детали цвета», кнопка назначения появляется только после
    исчерпания вертикальных шагов/при нехватке высоты). На минимальной ширине таблиц 330 плитки
    сжимаются до 20×20 px и остаются заметными.
- **Вспышка отдельных окон при установке/старте с нуля (`BUG-MAC-UI-08`).** Причина: `CardWindowsHost`
    создаёт три `CardWindowHost` в конструкторе главного окна, и каждый вызывал `new JDialog(...).pack()`
    до показа главного окна — на macOS нативные окна «Палитра проекта», «Цвет»/назначение успевали
    промелькнуть на долю секунды. **Фикс:** ленивое создание JDialog в `CardWindowHost.ensureWindow()`
    только при первом открытии (`setOpen(true)`), в старте создаётся только содержимое карточки;
    `dispose()` обнуляет окно. Тест проверяет `isWindowInitialized()==false` до первого открытия.
- **Тесты/итог:** `testAssignmentHorizontalDeepCompression`, `testAssignmentVerticalDeepCompression`,
  `testAssignmentWidthFallbackInlineCompression`, обновлены `testStagedHeightDegradationOrchestrator`
  и проверки ширины/кнопок; `./build.sh` → Built; `./run_colorPicker.sh --test` →
  `SELF-TEST RESULT: PASS (149/149 tests)`. Документы: `TESTING.md`, `docs/BUGS.md`
  (`BUG-MAC-UI-07`, `BUG-MAC-UI-08`).

## 21. Доработка 02.01.2027: порядок исчезновения подписей углов и правый отступ

Ветка `agent/2027-01-02-assignment-label-collapse-margins` от `main`; пользователь на скриншоте
увидел, что при сжатии плиток слева остаются надписи «угол 1..4» с пустым полем, а справа от
сетки остаётся отступ почти в половину плитки.
- **Порядок поглощения ширины (`AssignmentCard.elasticMetrics`)** после прежнего шага 879→843
  (колонка подписей 108→72, плитки неизменны):
  1) 843→825 — сжимается пустое поле вокруг компактной однострочной подписи «УГОЛ N»
  (ширина колонки 72→54 по метрикам текста темы, `CornerLabel.minimumCompactContentWidth()`),
  плитки ещё не уменьшаются, надписи плиток ещё видны;
  2) 825→771 — надписи углов исчезают (`labelTextHidden=true`, рисуется только акцентная полоска
  до полного схлопывания), колонка подписей 54→0, плитки сохраняют полный размер (61 px), а не
  растут и не прыгают;
  3) 771→763 — зазор между подписями и сеткой 8→0;
  4) ниже 763 начинается собственно сжатие плиток: скрываются надписи плиток, плитки становятся
  квадратами шириной/высотой ~61→27 px; отступы по краям карточки масштабируются пропорционально
  плитке (`SIDE_PADDING 14→3`, коэффициент 0.20 ширины плитки), поэтому справа больше нет поля
  почти в половину плитки; шаги сетки 6→2 сжимаются после достижения плиткой ~30 px (около ширины
  402→330). `CornerLabel.setDegradedSize(width,height,hideText)` допускает ширину до нуля и
  рисует компактную однострочную подпись по метрикам ширины/высоты; `AssignmentCard` обновляет
  `BorderLayout.hgap` строки, ширину/высоту подписей и внутренние боковые поля в `doLayout`.
  При росте карточки всё восстанавливается в обратном порядке (плитки 61 px, подписи 108 px).
- **Тесты:** обновлены `testAssignmentHorizontalElasticOrder` (843/825/800/763/700: подписи
  сначала сжимаются, затем исчезают и колонка схлопывается до 0 при неизменных плитках, плитки
  уменьшаются только после 763), `testAssignmentHorizontalDeepCompression` (580 — квадраты 45×44
  без подписей углов, 450/380 — плитки и промежутки сжимаются, 330 — квадраты ~27×27 без надписей
  углов/плиток, правый отступ < половины плитки и ≤10 px) и
  `testAssignmentWidthFallbackInlineCompression` (778 — подписи углов скрыты, плитки ещё полные;
  330 — плитки ~27×27, правый отступ сжат; 879 — всё восстановлено). Итог: `./build.sh` → Built;
  `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (149/149 tests)`. Документы: `TESTING.md`,
  `docs/BUGS.md` (`BUG-MAC-UI-09`).

## 22. Доработка 02.01.2027: иконка-мусорка и плавный съезд кнопки очистки по MigLayout

Ветка `agent/2027-01-02-selected-trash-button-slide` от `main` (правки начаты в ветке после замечания
пользователя о правилах AGENTS: ветка от main, никаких хардкодов геометрии/цветов — именованные
константы и токены темы).
- **Кнопка очистки — иконка-мусорка.** Вместо текстовой `RoundButton("Очистить список", 140×28)`
  добавлен компонент `presentation.view.component.TrashButton`: квадрат 28×28 (`TrashButton.SIZE`),
  полупрозрачный фон из токенов `UiTheme` (`surfaceRaised/surfaceHover/purpleDark` с alpha-константами
  `BG_ALPHA_*`, рамка `borderLight/coral` `BORDER_ALPHA_*`, иконка корзины линиями/`Path2D` с
  константами геометрии `*_RATIO`, `*_HALF_RATIO`, `*_STROKE`), без текста, tooltip и accessible
  name `TrashButton.ACTION_NAME` («Очистить список — удалить все выбранные цвета»); клик вызывает
  `controller.onClearClicked()`. При узкой ширине (<430) кнопка встаёт второй строкой под заголовком
  слева (как раньше), при полной ширине — справа в строке заголовка.
- **Constraint-based раскладка и плавный съезд вниз (`SelectedColorsCard`, MigLayout).** Отдельный
  контейнер-шапка с `BorderLayout` удалён; содержимое карточки — один `MigLayout` с динамическими
  `insets`/столбцами/строками (`migConstraints`, `rebuildContentLayout`): заголовок и тело — ячейки
  сетки (`hidemode 3`, при скрытии заголовка его строка схлопывается в 0), кнопка очистки добавлена
  как абсолютно позиционированный оверлей `pos` и при скрытии заголовка на уровне 5 остаётся
  видимой: едет из строки шапки вниз в свободную правую область тела, к нижнему правому углу
  (`container.x2-SIDE_PADDING-buttonW`, `container.y2-bottomPadding-buttonH`), не занимая отдельной
  строки и не увеличивая высоту карточки (политика высот 194/… и `heightAtLevel` сохранены).
  Переход анимируется `javax.swing.Timer` (`BUTTON_SLIDE_FRAME_MS=16`, `BUTTON_SLIDE_MS=180`,
  ease-out cubic степень `BUTTON_SLIDE_EASE_POWER=3`) обновлением `MigLayout.setComponentConstraints`;
  при невидимом компоненте (headless/тесты) позиция ставится сразу. В `applyNarrowHeader` также
  перестраиваются констрейнты и при горизонтальном сужении кнопка переезжает на вторую строку.
  Отступы заданы через MigLayout `insets` (`top right bottom left`), поэтому `container.x2/y2`
  работают без двойного учёта рамки.
- **Тест `testSelectedClearButtonTrashAndSlide`:** проверяет размер 28×28, отсутствие текста,
  tooltip/accessible name, полупрозрачность фона и более плотную иконку (alpha пикселей), что при
  каждом вертикальном шаге 0→5 кнопка остаётся видимой, на уровне 5 заголовок скрыт, кнопка
  сместилась вниз (>15 px) к нижнему правому углу с зазором ≤6 px, клик очищает выбранные цвета,
  после reset заголовок и кнопка возвращаются в шапку. Обновлены проверки заголовка выбранных
  цветов и компактной карточки под `TrashButton`. Итог: `./build.sh` → Built;
  `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (150/150 tests)`. Документы: `TESTING.md`,
  `docs/BUGS.md` (`BUG-MAC-UI-10`). Уточнение раздела 23 отменяет съезд вниз и анимацию Timer.

## 23. Доработка 02.01.2027: плоская иерархия выбранных цветов, мусорка пристыкована справа сверху

Ветка `agent/2027-01-02-selected-button-pinned-corner` от `main` (пользователь указал, что съезд кнопки
вниз/к середине и анимация — баг: кнопка должна быть отдельным элементом в плоской иерархии
констрейнт-раскладки, пристыкована справа и сверху и не двигаться при сжатии).
- `SelectedColorsCard`: корневая панель `inner` — единый `MigLayout`, её прямые дети: заголовок `title`,
  тело-грид `body` (`SelectedColorsPanel`) и кнопка `clearButton` (`TrashButton`) — без отдельного
  контейнера-шапки и без вложенности кнопки в тело/строку заголовка. Колонки видимой шапки
  `[grow]10[кнопка!]`, строки `[headerH!]gap[grow]`, тело `spanx 2, growx, growy`; при скрытии
  заголовка (уровень 5) строки `[grow]` с `hidemode 3, h 0:0:0`, тело занимает всё место.
- Кнопка очистки всегда пристыкована к правому верхнему углу корня абсолютной позицией MigLayout
  `pos (container.x2-SIDE_PADDING-buttonW) topPadding`, размеры `w 28!, h 28!`. Она не входит в поток
  строк, не влияет на высоту карточки и остаётся на месте (при переходе на минимальные отступы
  двигается вверх вместе с `topPadding` 10/6→2 и дальше не меняется); на узкой ширине (<430,
  `narrowHeader`) кнопка тоже остаётся справа сверху в той же строке с заголовком (иконка 28 px
  помещается рядом с заголовком 203 px в контенте 302 px), высота шапки одна ~28 px.
  `javax.swing.Timer`-анимация съезда вниз и позиция `container.y2-bottom-buttonH` удалены; константы
  `BUTTON_SLIDE_*`, `NARROW_TITLE_GAP`, поле `buttonY` удалены; `headerHeight()` = max(title,button).
- Тест `testSelectedClearButtonTrashPinnedTopRight`: проверяет плоскую иерархию `trash.getParent() ==
  title.getParent() == gridBody.getParent()`; размер/полупрозрачность/иконку/tooltip/accessible name и
  клик очистки; на полной ширине кнопка справа сверху; при каждом вертикальном шаге 0→5 кнопка видна,
  на уровне 5 заголовок скрыт, кнопка остаётся прямым ребёнком корня, не уезжает вниз
  (`hiddenButtonY <= headerButtonY`, зазор до верха ≤4 px), прижата вправо; reset возвращает заголовок
  и кнопку. Обновлён `testSelectedColorsHeaderLayout`: на узкой ширине 330 кнопка справа сверху в той же
  строке, заголовок целиком помещается, высота шапки равна широкой. Итог: `./build.sh` → Built;
  `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (150/150 tests)`. Документы: `TESTING.md`,
  `docs/BUGS.md` (`BUG-MAC-UI-11`).

## 24. Доработка 02.01.2027: равные малые отступы кнопки-мусорки справа и сверху

Ветка `agent/2027-01-02-trash-button-corner-padding` от `main`; пользователь указал, что справа
отступ у кнопки большой (14 px), а сверху почти нет, и попросил равные небольшие отступы примерно
вдвое меньше правого. В `SelectedColorsCard` введена константа `BUTTON_CORNER_PADDING = SIDE_PADDING / 2`
(7 px): `buttonConstraint()` ставит кнопку в `pos (container.x2-BUTTON_CORNER_PADDING-buttonW)
BUTTON_CORNER_PADDING`, то есть одинаковые 7 px сверху и справа независимо от вертикальной ступени и
compact-отступов карточки. Тест `testSelectedClearButtonTrashPinnedTopRight` проверяет равенство
top/right padding (±1 px), диапазон 5..8 px и неизменность `hiddenButtonY == headerButtonY`.
Итог: `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (150/150 tests)`.
Документы: `TESTING.md`, `docs/BUGS.md` (`BUG-MAC-UI-12`).

## 25. Задача 02.01.2027: плавающая Liquid Glass панель кнопок 3D на GL-движке (реализована)

Пользователь просил сначала план для ревью GLM, затем реализовать вариант B по шагам G1–G6.
Ветка `agent/2027-01-02-stand-liquid-glass-gl-implementation` от `main` (включая коммит правок плана
по второму ревью). План: `.kilo/plans/2027-01-02-stand-floating-glass-controls.md`; PDF
`colorPicker/docs/research_liquid_glass_media_player.pdf`.
- **Код G1–G3:** `StandControlsLayoutState` (чистая геометрия/гистерезис/hit-test/тексты;
  `orientation`, `layoutFor`, `tooltip`, `name`; константы кнопки 44, gap 10, padding 6,
  shadowMargin 8, edge 8, капсула 218×56, overlap 8, hysteresis 4; порог H→V при `gap < −8`
  (высота ≤699), V→H при `gap ≥ −4` (высота ≥750), форс V только при ширине <234; 800×760 по
  политике даёт **H**, V на 800×760 — только `layoutFor(VERTICAL,800,760)`/`--ui-controls V`);
  `StandCommand` (+`SetUiControlsLayout/Pointer/Docked/Style`, `fromUiTheme()` с `Color→ARGB` через
  `getRGB()`, `shadow=0x73000000`), `StandUiControlsState` (неизменяемый); ветки движка, `dirty=true`
  в `Stop/Resume/SetDirection/SetUi*` только при смене, `StandProgram.setVec4Array` (`GL20.glUniform4fv`);
  `StandTargets.postTex/postFbo` (RGBA8, GL_NEAREST, физический размер, удаление в `deleteSceneTargets`);
  `StandShaders.UI_CONTROLS_FS` (все uniform §4.4, тень/blur 13 тапов/линза-хроматика/стекло/кнопки
  SDF-иконки/фокус, `fwidth` до раннего выхода, BGR `.bgr` на входе/выходе, вне `uOuter` сырой фон 1:1);
  `StandUiControlsRenderer` (программа в конструкторе, VAO, GL-state); `StandSceneRenderer.render(pose,palette,ui)`
  (композит → postFbo, UI → finalFbo, `glFinish()` перед UI-проходом — барьер видимости на Apple GL);
  единый путь `frame()/Snapshot`; CLI `--ui-controls H|V` (постер до `Snapshot` шлёт
  `SetUiControlsLayout(layoutFor(форс,w,h))` и `SetUiStyle.fromUiTheme()`).
- **Код G4–G5:** `StandControlsBar` переписан как не-Component владелец ввода/focus/тултипов/курсора/
  доступности GL-панели (не Swing-компонент, без LayoutManager; мышь до существующей логики drag/pick, клавиши
  ←/→/↑/↓/Enter/Space через input/action map без ловушки Tab, FocusListener, курсор HAND/DEFAULT,
  AccessibleStandView на панели — 4 ребёнка PUSH_BUTTON с `AccessibleAction`; `send()` уведомляет
  слушателей даже при `engine==null`, `addCommandListener`, `update/applyTheme` идут через `send()`,
  `applyTheme` шлёт `SetTheme` + `SetUiStyle.fromUiTheme()`, `addNotify` ставит стартовые `SetUiStyle`,
  `requestResize` (Resize + `controls.viewResized` → `SetUiControlsLayout`), `SetUiDocked` в очередь
  до запуска GL-потока; `viewResized` пересчитывает hover по последней позиции курсора и сбрасывает
  pressed, шлёт layout только при смене размеров/ориентации; `setDocked` шлёт `SetUiDocked`; HUD
  «кадр %.1f мс»/«кадр — мс» слева снизу `(10,getHeight()−10)` без Timer; `getToolTipText` и
  `ToolTipManager`; `StandDockHost` без `OverlayLayout`/`view` — panel прямой ребёнок хоста/диалога,
  `controls` только при `engine!=null`; `ThemeRefresh` больше не посещает bar).
- **Второе ревью (а)–(з) подтверждено:** (а) 800×760 → H по порогам; (б) постер с `--ui-controls`
  получает layout/style до `Snapshot`; (в) HUD перенесён влево вниз, не перекрывает HINT (`y=16`
  справа сверху); (г) `fromUiTheme` использует `Color.getRGB()`; (д) headless `send()`/`applyTheme`
  шлют команды при `engine==null`; (е) hit-test логический (радиус 22) при раздельных масштабах
  имеет допуск порядка округления; (ё) hover пересчитывается по последнему курсору; (ж) стартовые
  команды ставятся до первого кадра (в очередь до `engine.start()` — строже плана, без мигания);
  (з) имя не-Component `StandControlsBar` сохранено осознанно, панель выросла с ~452 до ~540 строк —
  хуки тонкие, но критерий >400 учтён.
- **Дефект реализации:** на Apple GL редкие пиксели (±1–6) вне `uOuter` отличались из-за отсутствия
  барьера видимости при чтении `postTex` в UI-проходе; исправлено `GL11.glFinish()` перед
  `uiControls.render` (`docs/BUGS.md`, BUG-GL-01). Постеры с bloom на Apple GL не побитово
  воспроизводимы между процессами даже база↔база (243 px ±6), поэтому пиксельная проверка
  копирования вне `uOuter` выполнена с `--no-bloom`: H 800×840 и V 800×760 — outside diff 0,
  внутри `uOuter` пиксели отличаются; PNG H/V визуально проверены.
- **Проверки:** `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS
  (157/157 tests)` (24 Domain, 17 Data, 110 Presentation, 6 ArchitectureGuard); `--stand-poster` WB и
  dark → `Color check: 48/48 OK`, `White clip check: OK (0 clipped pixels)`. Документы: `TESTING.md`
  раздел 17, `README.md`, `ARCHITECTURE.md`, `tools/mac_check.md` (раздел «Liquid Glass панель»),
  `docs/BUGS.md`, корневые `AGENTS.md`/`ПАМЯТЬ_СЕССИИ.md`. Ручные проверки macOS (скриншоты/видео,
  плавность 60 fps/HUD/RSS/без мигания на порогах) — за пользователем.

- **Ресурс и инъекция (задача §26):** прежние размерные константы 44/10/6/8/8/8/4 и стиль шейдера
  вынесены в `assets/stand_controls.properties` (`StandControlsMetrics`/`PropertiesStandControlsMetricsSource`);
  `orientation`/`layoutFor`/hit-test/hit-радиус — экземплярные от метрик (`Layout` хранит радиус и
  `shadowMargin`), `UI_CONTROLS_FS` — именованные `const float/int` и новые uniforms стиля
  (`uCapsuleRadius`, `uLensWidth`, `uLensShift`, `uChromaShift`, `uEdgeFactor`, `uBorderWidth`,
  `uBorderStrength`, `uIconStroke`, `uActiveRingInset`, `uFocusRingOffset`), `SetUiStyle.fromUiTheme(metrics)`,
  все новые/затронутые литералы — именованные константы; актуальный итог тестов — PASS 157/157.

## 26. Задача 02.01.2027: ресурс параметров GL-панели и инъекция метрик вместо хардкода

Правило: **магические числовые литералы запрещены — именованные константы**; настраиваемые размеры панели,
кнопок, HUD и визуальный стиль GL-панели — в `colorPicker/assets/stand_controls.properties` (UTF-8, комментарии
по-русски), загружаются адаптером `data.asset.PropertiesStandControlsMetricsSource` через порт
`domain.port.StandControlsMetricsSource` в неизменяемую модель `domain.model.StandControlsMetrics` (валидация
положительных/неотрицательных значений и разумных пределов; `defaults()` — fallback, значения совпадают с
ресурсом; при ошибке — `domain.exception.StandControlsMetricsException`). Composition root `ColorPickerApp`
загружает ресурс один раз и передаёт метрики конструкторами в `CliRunner` → `StandPosterRunner` и
`ColorPickerFrame` → `StandDockHost` → `StandRenderPanel`/`StandControlsBar` → `StandControlsLayoutState`,
`StandRenderEngine` → `StandSceneRenderer` → `StandUiControlsRenderer`; при ошибке загрузки — предупреждение в
app/CLI и fallback `StandControlsMetrics.defaults()` без падения GUI (presentation не печатает). Старые
конструкторы без метрик делегируют `defaults()` для совместимости тестов.

Ключи ресурса (значения по умолчанию): геометрия раскладки `buttonDiameter=44`, `buttonGap=10`,
`panelPadding=6`, `shadowMargin=8`, `edgeMargin=8`, `modelOverlapAllowance=8`, `hysteresisGap=4`; размеры панели
визуализации `panelPreferredWidth=480`, `panelPreferredHeight=420`, `panelMinWidth=490`, `panelMinHeight=466`;
HUD `hudMarginX=10`, `hudMarginBottom=10`, `hudMinFrameMs=0.1`; стиль GL-панели `blurRadius=14`,
`shadowOffset=2`, `shadowBlur=6`, `capsuleRadius=28`, `lensWidth=12`, `lensShift=2.2`, `chromaShift=0.8`,
`edgeFactor=0.55`, `borderWidth=1.1`, `borderStrength=0.65`, `iconStroke=0.08`, `activeRingInset=2.6`,
`focusRingOffset=2.4`; альфы/цвет из токенов темы `tintAlpha=150`, `borderAlpha=215`, `iconAlpha=240`,
`shadowArgb=0x73000000`.

Изменения: `StandControlsLayoutState` — экземплярное состояние с метриками (`orientation`, `layoutFor`,
hit-test, пороги/гистерезис/форс-V из метрик; `Layout` хранит `buttonRadius` и `shadowMargin`; статические
размерные константы удалены, оставлены только `BUTTON_COUNT` и именованные индексы
`BUTTON_TOGGLE/BUTTON_LEFT/BUTTON_RIGHT/BUTTON_DOCK`, `NO_BUTTON = -1`); `StandRenderPanel` — конструкторы с
метриками, preferred/min размеры из метрик, HUD `(hudMarginX, hudMarginBottom, hudMinFrameMs)`, стиль
`SetUiStyle.fromUiTheme(metrics)`; `StandControlsBar` создаёт свой `StandControlsLayoutState(metrics)`;
`StandDockHost`/`ColorPickerFrame` получают метрики конструктором и передают дальше (`window.setMinimumSize` из
метрик панели); `StandRenderEngine`/`StandSceneRenderer`/`StandUiControlsRenderer` получают метрики
конструкторами; в `StandUiControlsRenderer` blurRadius/shadowOffset/shadowBlur и все визуальные константы
передаются новыми uniforms (`uCapsuleRadius`, `uLensWidth`, `uLensShift`, `uChromaShift`, `uEdgeFactor`,
`uBorderWidth`, `uBorderStrength`, `uIconStroke`, `uActiveRingInset`, `uFocusRingOffset`), из `UI_CONTROLS_FS`
убраны захардкоженные `const float` размеров, все числовые литералы шейдера вынесены в именованные
`const float/int`, `BUTTON_DIAMETER` заменён вычислением от радиуса кнопки `uButtons[i].z`, индексы цикла —
через `BUTTON_COUNT`/`INDEX_START`/`INDEX_STEP`; `SetUiStyle.fromUiTheme(metrics)` берёт альфы и `shadowArgb`
из метрик; `StandPosterRunner` при `--ui-controls H|V` использует инжектированные метрики для `layoutFor` и
`fromUiTheme(metrics)`, строки флага/значений — именованные константы `CliOptions.UI_CONTROLS_*`; остальные
литералы новых/затронутых методов (`NO_BUTTON`, `UNIFORM_TRUE/FALSE`, `MAX_DELTA_SECONDS`, `16×16` скрытого окна,
таймаут close 2000 мс, каналы/сдвиги ARGB, форматы/тексты/отступы HUD, размеры окна дока и т.п.) —
именованные константы.

Проверки: `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (157/157 tests)`
(24 Domain, 17 Data, 110 Presentation, 6 ArchitectureGuard); `DataSelfTest.testStandControlsMetricsResource`
(ресурс в classpath, равенство `defaults()`, валидация, отсутствующий/неполный/нечисловой/вне диапазона/битый
ARGB ресурс); `PresentationSelfTest.testStandControlsCustomMetrics` (кастомные 60/12/8/10/10/10/6 меняют капсулу
292×76, центры, hit-радиус 30, пороги/форс V, размеры панели 520×460/500×480, ARGB стиля, layout в bar/host и
конструкторы движка/рендера/раннеров); `testStandControlsNoMagicNumbers` (новые классы и формулы шейдера без
числовых литералов вне именованных констант); постеры WB/dark → `Color check: 48/48 OK`, `White clip check: OK`;
`--ui-controls H|V` с `--no-bloom` — PNG создаются, вне `uOuter` max diff 0 (H 800×840, V 800×760).
Ветка `agent/2027-01-02-controls-resources-constants`; изменения в отдельном субагенте без Mac Studio и
пользовательского `colors.json`.



## 27. Задача 02.01.2027: настоящий headless для `--test` без всплывающих окон карточек (BUG-MAC-UI-13)

Видео пользователя `/Users/alex/Desktop/Запись экрана 2027-01-02 в 06.24.57.mov` (77,8 с): во время прогонов
`./run_colorPicker.sh --test` поверх IDE и полноэкранного видео в Chrome на доли секунды вспыхивали настоящие
окна карточек с активацией и переключением полноэкранного приложения (тайминги и состав окон — `docs/BUGS.md`,
BUG-MAC-UI-13). Причина: режим `--test` заявлял «headless, no GUI», но не выставлял `java.awt.headless=true`,
а тесты открывали `CardWindowHost` JDialog с `owner=null` и `setVisible(true)`.

- **Фикс:** `ColorPickerApp.main` разбирает `CliOptions` первым и при `options.test()` вызывает
  `SelfTest.enableHeadlessMode()` (`java.awt.headless=true`, `apple.awt.UIElement=true`) до любых
  apple-свойств/иконки/сервисов; в тестовом режиме пропущены `apple.eawt.quitStrategy`,
  `apple.awt.application.name` и `prepareMacDockIcon`; `SelfTest.run()` и ветка `--test` в `CliRunner.run()`
  дополнительно выставляют те же свойства до первого AWT/Swing-вызова. В остальных режимах (`GUI`,
  `--stand-poster`, `--spacemouse-probe`, `--example`, `--help`) поведение не изменено; `CardWindowHost`
  в headless возвращает `null` из `ensureWindow()` при `windowInitialized=true` (ленивое создание окон в GUI
  и `BUG-MAC-UI-08` сохранены), в обычном режиме JDialog создаётся и показывается как раньше.
- **Тесты:** расширены `testCardWindowHost` и `testCardWindowsHostExtraction`
  (`GraphicsEnvironment.isHeadless()==true`, `isWindowInitialized()==true` после первого открытия, события
  open/close, `Window.getWindows().length==0` на всех открытиях/закрытиях), добавлен `testHeadlessModeNoWindows`
  в конце `PresentationSelfTest` (ноль окон после всех предшествующих тестов и при одновременно открытых трёх
  окнах карточек). Итог: `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS
  (158/158 tests)` (24 Domain, 17 Data, 111 Presentation, 6 ArchitectureGuard), код 0; `--stand-poster` WB →
  `Color check: 48/48 OK`, `White clip check: OK`.
- **Документы:** `TESTING.md` раздел 19, `docs/BUGS.md` (BUG-MAC-UI-13), `README.md` раздел 13,
  `ARCHITECTURE.md` раздел 16, `tools/mac_check.md` («Режим --test без всплывающих окон карточек»), корневые
  `AGENTS.md`/`ПАМЯТЬ_СЕССИИ.md`. Ветка `agent/2027-01-02-test-headless-no-card-windows`.


## 28. Доработка 02.01.2027: направление вращения, свой цикл GL-кадров при живом ресайзе, панель 0.75 и чистый статусбар

Ветка `agent/2027-01-02-stand-controls-fixes` от `main`; разбор видео пользователя
`/Users/alex/Desktop/Запись экрана 2027-01-02 в 08.18.10.mov` (25,6 с, 60 к/с; кадры извлечены ffmpeg).
Актуальные значения ресурса ниже заменяют исторические из §25–26 (44/10/6/8/8/8/4, 218×56).
- **BUG-GL-02 — стрелки вращения противоположны.** Движок трактовал `clockwise=true` как отрицательный
  `yawWorld`; при этом `StandOrbitPose`/`testStandDragDirection` задают положительный yaw = передняя
  грань +X вправо, а UI шлёт «Влево» `SetDirection(false)`, «Вправо» `SetDirection(true)`. Фикс в
  `StandRenderEngine`: авто-вращение `yawWorld((clockwise ? AUTO_SPEED_DEG : -AUTO_SPEED_DEG) * dt)`,
  шаг `yawWorld(step.clockwise() ? STEP_DEG : -STEP_DEG)` (`true` — вправо/положительный yaw, `false` —
  влево). Активная стрелка шейдера и направление совпадают; контрактные проверки формул добавлены в
  `testStandUiShaderContract`.
- **BUG-GL-03 — живой ресайз окна на macOS замораживал 3D-кадр и панель до отпускания угла.** Причина:
  штатный цикл `Lwjgl3Application` вызывает `glfwPollEvents()` в потоке GL, а `glfw_async` (нужна для
  GLFW вне главного потока) блокируется на время перетаскивания угла: `componentResized` приходит
  в Swing живьём (30 событий за 1,78 с), но команды `Resize`/`SetUiControlsLayout` копятся в очереди,
  старый кадр растягивается в новых границах панели, панель не переезжает/не меняет ориентацию до
  отпускания. Фикс: в `StandRenderEngine.runLibgdx` анонимное приложение `Lwjgl3Application` с
  переопределённым `protected void loop()` → `GlListener.runLoop()`: ручной `create()`, свой цикл 60 fps
  (`LockSupport.parkNanos`, `deltaSeconds` из `nanoTime`), опрос очереди в каждом кадре без
  `glfwPollEvents`/`glfwSwapBuffers` (скрытое окно LibGDX — только для GL-контекста; рендер в FBO).
  `send()` без `Gdx.app.postRunnable`; `close()` ставит `closed` и join; очистка окна/рендера штатная
  через `cleanupWindows` → `window.dispose`. Проверено инструментированным прогоном: за 1,78 с
  перетаскивания угла отрисовано 99 кадров всех 30 промежуточных размеров, heartbeat непрерывен; до
  фикса поток GL стоял в `glfwPollEvents` и обработал очередь только после остановки/отпускания.
- **Масштаб панели ~0.75 по обеим плоскостям.** `assets/stand_controls.properties` и
  `StandControlsMetrics.defaults()`: `buttonDiameter=33`, `buttonGap=8`, `panelPadding=5`,
  `shadowMargin=6`, `edgeMargin=6`, `modelOverlapAllowance=6`, `hysteresisGap=3` (капсула 166×43 вместо
  218×56: 0,76×0,77); порог H→V при высоте ≤537 (зазор < −6), V→H при ≥575 (зазор ≥ −3), форс V при
  ширине <178. Стиль шейдера: `blurRadius=11`, `shadowBlur=5`, `capsuleRadius=21`, `lensWidth=9`,
  `lensShift=1.65`, `chromaShift=0.6`, `borderWidth=0.825`, `activeRingInset=1.95`,
  `focusRingOffset=1.8` (`shadowOffset=2`, `edgeFactor/borderStrength/iconStroke` — прежние доли).
  Обновлены `DataSelfTest.testStandControlsMetricsResource`, геометрия/пороги/радиус hit-test в
  `PresentationSelfTest.testStandControlsLayoutState` и порог в `testStandControlsInput`.
- **BUG-GL-04 — диагностическая формула цикла внизу экрана.** Из `StatusBarPanel` удалены
  `showCycle`/`statusCycleLabel`/`RussianPlural` (справа внизу нет `окно N → цвет[(N−1) mod M]`),
  вызов убран из `ColorPickerFrame`; подпись карточки назначения заменена на «Цвета окон повторяются
  по кругу в порядке списка»; дружелюбная плашка «Цикл: N цветов · 44 окна» в карточке сохранена.
  В тестах темы убраны вызовы `showCycle` и проверка второго компонента статусной строки.
- **Проверки:** `./build.sh` → Built; `./run_colorPicker.sh --test` (или `java -Djava.awt.headless=true
  -jar color-picker.jar --test`) → `SELF-TEST RESULT: PASS (158/158 tests)` (число проверок не менялось,
  расширен `testStandUiShaderContract`); `--stand-poster ... --ui-controls H --theme wildberries` →
  `Color check: 48/48 OK`. Документы: `TESTING.md` §20, `docs/BUGS.md` (BUG-GL-02..04), `README.md`
  раздел 14 и §12, `ARCHITECTURE.md` §7, `tools/mac_check.md`, корневые `AGENTS.md`/`ПАМЯТЬ_СЕССИИ.md`.
