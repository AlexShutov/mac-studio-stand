# ARCHITECTURE.md — слоистая архитектура Color Picker

Каркас извлечён из референса `RGiskard7/jylos` (MIT, JavaFX, слои `ui → service → data.dao`,
порты `data.dao.interfaces`, guard-тесты зависимостей, ручная сборка зависимостей) и адаптирован
под наше приложение: **Java 17 + Swing/Java2D + FlatLaf; сборка — Maven Wrapper (`build.sh`/`build.bat`
→ `./mvnw`/`mvnw.cmd`) + `pom.xml` + `maven-shade-plugin`; самописный `SelfTest` без JUnit**.
Исследование и план P0–P5:
`..\_architecture_ref\ОТЧЕТ.md`. Доменные правила приложения — в [`README.md`](README.md).

## 1. Слои и направление зависимостей

```
                 ┌──────────────────────────────────────────────┐
                 │  app (composition root, CLI, entry point)    │  знает всё
                 └───────────────┬──────────────┬───────────────┘
                                 │              │
              ┌──────────────────▼───┐   ┌──────▼──────────────────┐
              │  presentation         │   │  data                   │
              │  controller, view,    │   │  repositories, sources, │
              │  view-model, theme    │   │  mappers, JSON/storage  │
              └──────────┬────────────┘   └──────┬──────────────────┘
                         │                       │ implements ports
                         │      depends on       │ depends on
                         ▼                       ▼
              ┌────────────────────────────────────────────────────┐
              │  domain                                            │
              │  model (values/aggregates), service (use cases),   │
              │  port (interfaces), exception                      │
              └────────────────────────────────────────────────────┘
```

| Слой | Может импортировать | Не должен импортировать |
|------|---------------------|--------------------------|
| `domain.*` | только JDK (коллекции, время, математика) | Swing/AWT/FlatLaf, `java.nio.file`, `java.io`, `data.*`, `presentation.*` |
| `data.*` | `domain.*`, JDK I/O, внутренние классы `data.*` | `presentation.*`, Swing/AWT/FlatLaf |
| `presentation.*` | `domain.*`, классы `presentation.*`, Swing/AWT/FlatLaf | `data.*` |
| Корневой `ColorPickerApp`, `app.*` | все слои (единственное место создания конкретных адаптеров) | — |
| `testing.*` | все слои (только тесты) | — |

Правило проверяется `testing.ArchitectureGuard`, сканирующим исходники `src`. Нарушение лечится
переносом зависимости за порт, а не ослаблением теста.

## 2. Структура пакетов

Корневой пакет — `ru.macstudio.colorpicker`. Точка входа остаётся в корне (чтобы не менять
`Main-Class` fat-jar). В корне только он.

```
src/ru/macstudio/colorpicker/
  ColorPickerApp.java                    # main + composition root: загрузка StandControlsMetricsSource → метрики панели конструкторами
  app/
    CliOptions.java                      # разбор аргументов (--out, --test/--selftest, --example, --help, --ui-controls)
    CliRunner.java                       # выполнение CLI-режимов без Swing; получает метрики панели конструктором
  domain/
    package-info.java
    model/
      AppColor.java                      # неизменяемый RGB-цвет (+ код/имя палитры), HEX, яркость
      PaletteColor.java                  # запись палитры: группа, код, название, RGB
      PaletteGroup.java                  # группа палитры: код и цвета
      Palette.java                       # неизменяемый каталог палитры (группы, all, findByRgb)
      MainColorRole.java                 # 5 основных ролей-цветов: BACKLIGHT/INFINITY/CLOSED_DOUBLE_INTEGRAL/LAPLACIAN/PARTIAL_DERIVATIVE (код/название/глиф)
      DefaultColorScheme.java            # фабричная схема: 5 ролей + цикл выбранных цветов; createState() для свежего запуска/иконок
      ColorState.java                    # агрегат: EnumMap 5 основных цветов по ролям + активная роль + selected + выделение (NONE/MAIN(role)/SMALL/NEW) + pending
      SwatchSelection.java               # role-aware взаимоисключающее выделение свотчей (MAIN(role)/SMALL/NEW/NONE)
      Assignment.java                    # нумерация 44 окон и циклическое назначение
      HighlightState.java                # неизменяемый снимок выделения: индекс пресета палитры (-1 нет) + отсортированные окна 1..44
      HsvColor.java                      # HSV-значение и чистая конвертация HSV <-> RGB
      HslColor.java                      # чистая HSL↔RGB и HSL↔HSV-математика hex-сетки (без Swing/IO)
      ThemeModel.java                    # неизменяемая тема: id, displayName, упорядоченная Map свойств
      ThemeCatalogModel.java             # темы из каталога + предупреждения загрузки (неизменяемо)
    service/
      PaletteService.java                # распознавание RGB/HEX с учётом палитры (через порт); defaultScheme()/defaultColor() из схемы по умолчанию
      AssignmentService.java             # расчёт назначения по состоянию (делегат Assignment)
      HighlightPolicy.java               # Strategy подсветки: HighlightState highlight(Context editedColor/state/palette/assignment), editsMainRole(role)
      PaletteHighlightPolicy.java        # рамка палитры: первый пресет с RGB редактируемого цвета, иначе -1
      AssignmentHighlightPolicy.java     # рамки плиток окон с тем же RGB; при правке роли ↓ — пусто
      HighlightService.java              # цепочка политик [PaletteHighlightPolicy, AssignmentHighlightPolicy], свёртка merge в HighlightState
      ColorSelectionService.java         # use-case'ы состояния: загрузка (loadOrDefault сразу выделяет активную основную роль ↓),
                                         # selectMain(role), setMainColor(role,...), правка MAIN(role)/SELECTED/PENDING,
                                         # добавление цвета активной роли, перемещение/удаление/очистка/сохранение + begin/clear/commit pending
    port/
      ColorStateRepository.java          # загрузка/сохранение состояния
      PaletteSource.java                 # источник данных палитры
      DefaultColorSchemeSource.java      # Optional<DefaultColorScheme> load() — источник фабричной схемы цветов
      ThemeSource.java                   # ThemeCatalogModel loadCatalog() — источник встроенных тем
      ThemeRepository.java               # Optional<String> loadThemeId(), void saveThemeId(String)
    exception/
      StorageException.java              # unchecked-ошибка хранилища
      ThemeException.java                # unchecked-ошибка темы (нет ключа/битый токен/файл)
  data/
    package-info.java
    json/
      Json.java                          # миниатюрный JSON-сериализатор/парсер
      ColorJsonMapper.java               # домен -> JSON и обратно: main_colors[5 ролей] + зеркало main_color=BACKLIGHT, миграция legacy main_color
      JsonColorStateRepository.java      # реализация ColorStateRepository (файл, UTF-8)
    defaults/
      JsonDefaultColorSchemeSource.java # classpath assets/default_scheme.json -> DefaultColorScheme (роли/цикл), битый/нет -> empty
    palette/
      BuiltInPaletteSource.java         # реализация PaletteSource: встроенные 24 цвета 4 тем
                                        # (Киберпанк 2077, Wildberries, Лазурные оттенки, Весенние свежие)
    storage/
      OutputPathResolver.java            # путь сохранения (COLOR_PICKER_OUT/--out/папка/файл/user.dir)
      PreferencesThemeRepository.java    # Preferences-узел macstudio/colorpicker/theme, ключ themeId
    theme/
      PropertiesThemeSource.java         # classpath assets/themes/catalog.txt + <id>.properties, валидация, пропуск с предупреждением
  presentation/
    package-info.java
    controller/
      ColorPickerController.java         # действия пользователя -> сервисы -> view-model/статус (без Swing)
      ColorPickerViewModel.java          # неизменяемый снимок состояния для отрисовки
      StatusMessage.java                 # текст статуса + уровень (INFO/OK/WARN)
      ColorInputParser.java              # разбор/зажим HEX, RGB, HSV полей
      RussianPlural.java                 # склонение «цвет/цвета/цветов»
      ThemeController.java               # приоритет старта, switchTheme, откаты LAF/Preferences, предупреждения (без консоли/static mutable)
      ColorPickerLayoutState.java        # чистая политика адаптивной раскладки и фолбэка (без Swing)
    view/
      ColorPickerView.java               # узкий интерфейс отрисовки (порт окна для контроллера)
      ColorPickerFrame.java              # тонкое окно: собирает панели, реализует ColorPickerView, EDT
      HeaderPanel.java                   # шапка с градиентом и логотипом
      BrandMark.java                     # логотип-знак
      ColorPickerCard.java               # карточка «Цвет»: WEST HexagonalColorPicker, CENTER компактный ColorPickerPanel, EAST поля HEX/RGB/HSV/превью; оба пикера через контракт ColorPicker
      SelectedColorsCard.java            # карточка «Список выбранных цветов»: композит SelectedColorsPanel (5 ролей + 19 px + ColorSequence) + pending-split пустой слот
      PaletteCard.java                   # узкая полоса палитры проекта (3 колонки, скролл), реализует ColorPicker
      PaletteStrip.java                  # Scrollable-полоса фиксированной сетки палитры
      AssignmentCard.java                # карточка назначения окон 1–44 (4×11 плиток)
      StatusBarPanel.java                # нижняя строка статуса и цикла
      AppIconFactory.java                # окно/шапка/иконка macOS Dock+ICNS — «вид модели сбоку» (MASTER_RESOURCE); Windows ICO — прозрачный 3D-мастер ∞/∯ (SYSTEM_MASTER_RESOURCE)
      BrandMark.java                     # кэш иконки шапки с перегенерацией в applyTheme
      CardWindowHost.java                # немодальный диалог карточки 792 px с обновлением темы и иконки
      ColorTablesPanel.java, FallbackButtonsPanel.java, HeaderPanel.java, DockedColumnsLayout.java
      # DockedColumnsLayout принимает IntFunction<Widths> (перегородка/экранный план) и раскладывает left|SplitDivider(14)|tables
    view/component/
      PaintUtils.java                    # rr(), paintSwatch(), truncateDraw(), paintSelectionOutline()
      CardPanel.java, AccentButton.java, RoundButton.java, MainSwatch.java, PaletteSwatch.java
      ColorSlot.java                     # единый слот MAIN(role) 64×44 с глифом роли / SECONDARY 64×44 / EMPTY 64×44: отрисовка + выбор; EMPTY idle/pending-split
      ColorGridContainer.java            # общий абстрактный wrap-grid контейнер ColorSlot (Composite + Template Method): слоты 64×44, шаги 8/10, wrap height, resize
      ColumnStrategy.java                # Strategy числа колонок (интерфейс)
      WidthColumnsStrategy.java          # колонки по доступной ширине (для ColorSequence)
      FixedColumnsStrategy.java          # фиксированные колонки (для MainColorsContainer: 2 wide / 1 vertical)
      ColorSequence.java                 # контейнер второстепенных ColorSlot на общем гриде, пустой слот всегда последний
      MainColorsContainer.java           # контейнер 5 основных ролей: wide 2 кол. × 3 ряда 136×152, vertical 1 кол. × 5 рядов 64×260, клик MAIN(role)
      ColorsOrientationStrategy.java     # Strategy выбора ориентации ролей (интерфейс)
      CapacityOrientationStrategy.java   # порог wide↔vertical по ёмкости wide-строки (без осцилляции)
      AdaptiveColorsLayout.java          # LayoutManager координатора: основные x=0, вторичные x=mainW+19, высота тела max(mainH, seqH)
      SelectedColorsPanel.java           # композит верхнего уровня: MainColorsContainer + зазор 19 px + ColorSequence, wrap height
      PillLabel.java, CornerLabel.java, WindowTile.java
      ColorPicker.java                   # публичный интерфейс вью-пикера: component/showColor/Listener/selectedColor/selectedHsv
      HexagonalColorPicker.java          # honeycomb-пикер 300×204: 61 цветная ячейка (HSL), hue 24, серый ряд 6, превью/ICE-маркеры
      ColorPickerPanel.java              # Photoshop-style пикер: минимум 230×166, растягивается по ширине,
                                         # высота постоянна 166 (SV 200×150 растёт по ширине, Hue 22×150), реализует ColorPicker
    theme/
      UiTheme.java                       # фасад UI-токенов из UIManager (MacStudio.*Color) с WB-fallback; apply/applyFallback,
                                         # FlatPropertiesLaf только UI-часть, iconResource, pre-validation цветов, awt(AppColor)
      SceneTheme.java                    # неизменяемые 17 троек 3D-токенов MacStudio.render.*, parse/defaults, defensive copy
      ThemeAware.java                    # интерфейс applyTheme() для кэшированных цветов/HTML/тултипов
      ThemeRefresh.java                  # рекурсивный один проход ThemeAware.applyTheme() по дереву (без static state)
  testing/
    SelfTest.java                        # агрегатор проверок (--test), вывод [OK]/[FAIL], код 0/1
    TestRecorder.java / TestSuite.java   # формат [OK]/[FAIL] и общие утверждения для наборов
    DomainSelfTest.java                  # палитра, цвета, циклы, состояние/выделение, HSV, сервисы
    DataSelfTest.java                    # JSON-маппер/формат, репозиторий, пути, ошибки
    PresentationSelfTest.java            # контроллер + фейковая view, парсеры полей, плюрализация, отрисовка/раскладка
    ArchitectureGuard.java               # запреты импортов/структуры по исходникам (0 нарушений)
  (корень) ColorPickerApp.java           # composition root; ничего кроме него в корне нет
```

Компоненты, ставшие неиспользуемыми после фиксов 1–6 (старые `GradientSlider`, `GroupHeader`,
`PaletteRow`, `SwatchBox`, `IndexBadge`, `SelectedRow`, `WrapLayout`), удалены, чтобы не тащить мусор.

## 3. Порты и адаптеры (dependency inversion)

### 3.1 `ColorStateRepository` (порт сохранения состояния)

```java
public interface ColorStateRepository {
    Optional<ColorState> load() throws StorageException;
    void save(ColorState state) throws StorageException;
    String locationDescription();   // путь для статуса/диалога, без java.nio.Path в домене
}
```

Адаптер `data.json.JsonColorStateRepository`:
- создаётся с готовым путём (`data.storage.OutputPathResolver` или аргумент CLI) и `PaletteService`
  для распознавания цветов палитры при чтении;
- читает/пишет UTF-8, создаёт родительские каталоги;
- домен ↔ JSON-документ преобразует `ColorJsonMapper` (схема/версия/поля — в data);
- отсутствие файла → `Optional.empty()`; битый JSON/ошибка I/O → `StorageException`;
- никаких Swing-типов и ссылок на presentation.

### 3.2 `PaletteSource` (порт источника палитры)

```java
public interface PaletteSource {
    List<PaletteColor> entries();
}
```

`PaletteColor(group, code, name, r, g, b)` — неизменяемый доменный факт. Адаптер
`data.palette.BuiltInPaletteSource` хранит 24 встроенных цвета четырёх тем (A — Киберпанк 2077,
B — Wildberries, C — Лазурные оттенки, D — Весенние свежие); `PaletteService` строит из порта
неизменяемый `Palette` и даёт операции `resolve(r,g,b)`, `findByRgb`, `fromHex`. Второй порт
`DefaultColorSchemeSource` (`data.defaults.JsonDefaultColorSchemeSource` читает
`/assets/default_scheme.json`) даёт фабричную схему ролей и цикла; `PaletteService` приводит её к
пресетам палитры и отдаёт `defaultScheme()`/`defaultColor()` (роль `BACKLIGHT` схемы; при отсутствии
ресурса — совместимый резерв A1/пустой цикл).

### 3.2a `StandControlsMetricsSource` (порт параметров GL-панели и панели визуализации)

```java
public interface StandControlsMetricsSource {
    StandControlsMetrics load();
}
```

Неизменяемая модель `domain.model.StandControlsMetrics` хранит все размерные/визуальные параметры GL-панели
кнопок и панели визуализации (геометрия раскладки, preferred/min панели, HUD, стиль шейдера, альфы и
`shadowArgb`) с валидацией диапазонов и `defaults()` — fallback, равным ресурсу. Адаптер
`data.asset.PropertiesStandControlsMetricsSource` читает classpath `assets/stand_controls.properties` в
UTF-8 через `Properties`, проверяет полноту обязательных ключей, парсинг целых/дробных чисел и ARGB и
бросает `domain.exception.StandControlsMetricsException` с понятным сообщением при отсутствии/битом файле.
Презентация получает метрики только конструкторами, не импортирует `data.*` и не печатает.

### 3.3 Контракт ошибок

- Ошибки домена/данных — unchecked (`StorageException extends RuntimeException`) с сообщением и причиной.
- «Чего-то нет» — не ошибка (`Optional.empty()`, пустой список).
- Запись либо выполняется, либо бросает исключение (никогда не «молча пропускается»).
- Presentation ловит исключение на границе действия (сохранение) и показывает статус; внутренние
  слои не знают о диалогах/статусной строке.

## 4. Use-case'ы и агрегат состояния

- **Агрегат** `domain.model.ColorState` хранит **пять основных цветов по ролям** `MainColorRole`
  (`EnumMap<MainColorRole, AppColor>`; `getMainColors()` — неизменяемая копия в порядке ролей,
  `getMainColor(role)`, `setMainColor(role, color)`), активную основную роль `activeMainRole`
  (по умолчанию `BACKLIGHT`), упорядоченный список цветов цикла, выделение (`SwatchSelection`:
  `NONE`/`MAIN(role)`/`SMALL`/`NEW`) и временный pending-цвет нового пустого слота (не сериализуется).
  Роли в фиксированном порядке: `BACKLIGHT` («Нижняя подсветка», `↓`), `INFINITY` («Бесконечность»,
  `∞`), `CLOSED_DOUBLE_INTEGRAL` («Замкнутый двойной интеграл», `∯`), `LAPLACIAN` («Лапласиан», `∇²`),
  `PARTIAL_DERIVATIVE` («Частная производная», `∂`). Совместимые `ColorState(AppColor)` (все роли
  одним цветом) и `getMainColor()`/`setMainColor(AppColor)` работают с активной ролью; конструктор
  карты добирает отсутствующие роли из `BACKLIGHT`/первого заданного цвета. Выбор `MAIN(role)`
  запоминает роль как активную; переход в `SMALL`/`NEW` и отмена в `NONE` возвращают правку к
  последней выбранной роли. Инварианты:
  дубли при обычном добавлении отклоняются, `setSelected(index, color)` — низкоуровневая замена с
  разрешёнными дублями, перемещение меняет порядок и ведёт выделение за элементом, удаление
  выделенного сбрасывает выделение (без авто-выделения соседа), очистка сбрасывает маленькое
  выделение и сохраняет выделение основной роли, правка роли не меняет ни список, ни остальные роли,
  ни выделение. Класс `SwatchSelection` по умолчанию — `NONE`; при загрузке `loadOrDefault()` после
  присвоения состояния во всех исходах (загружено/нет файла/ошибка) вызывает `selectMain(activeMainRole())`,
  поэтому на старте выделена активная основная роль (`MAIN(BACKLIGHT)`, слот ↓), активная роль — `BACKLIGHT`;
  файл при этом не пишется. При отсутствии/ошибке файла состояние строится из схемы по умолчанию
  (`DefaultColorScheme.createState()` — 5 ролей и цикл выбранных цветов, совпадающие с иконкой),
  с резервом одного цвета A1/пустого цикла, если ресурс схемы недоступен; загруженный файл и его
  legacy-миграция не меняются.
  `beginNewSlot()` выбирает `NEW` и берёт начальный pending-цвет от предыдущего элемента
  последовательности: последний выбранный цвет, а если список пуст — цвет активной основной роли
  (по умолчанию `BACKLIGHT`); правка pending меняет только его; `commitPending()` добавляет
  pending-цвет в конец списка с разрешёнными дубликатами и выделяет последний слот (`SMALL`);
  `clearPending()` сбрасывает `NEW` в `NONE`. Выделение `MAIN(role)`/`SMALL`/`NEW` взаимоисключающее;
  `selectMain(role)`, `selectSmall`, добавление/перемещение/удаление/очистка и замена списка сбрасывают
  pending; клик по палитре — обычный ColorPicker: меняет выбранный слот (включая pending-цвет), не
  сбрасывая выделение. Резервное назначение 44 окон при пустом списке использует цвет роли
  `BACKLIGHT` (`AssignmentService`), совместимо с прежним `main_color`.
- **Сервисы домена** (`domain.service.*`) содержат сценарии, которые раньше жили в окне:
  `PaletteService` (распознавание цветов палитры), `AssignmentService` (назначение по окнам; резерв —
  цвет роли `BACKLIGHT`), `ColorSelectionService` (`loadOrDefault`, `selectMain(role)`, `selectSmall`,
  `setMainColor(role, rawColor)`, `setMainColor(rawColor)` для активной роли, `editSelectedSlot`,
  `beginNewSlot`, `clearPendingSlot`, `commitPendingSlot`, `addCurrentToSelected` — цвет активной
  основной роли, `moveSelected`, `removeSelected`, `clearSelected`, `save`). `SlotEdit` различает цель
  правки `EditTarget.MAIN` с ролью `mainRole()`, `EditTarget.SELECTED` с индексом `slotIndex() >= 0`
  и `EditTarget.PENDING` (`slotIndex() = -2`, `mainRole = null`); правка pending идёт через тот же
  `editSelectedSlot` и не сохраняется до коммита. Возвращают данные/результаты (`AddResult`,
  `SlotEdit`, `LoadResult`), а не строки интерфейса.
- **Цвет и математика** — чистые value objects `AppColor` (HEX/яркость/контраст текста),
  `HsvColor` (HSV↔RGB из пикера) и `HslColor` (HSL↔RGB/HSL↔HSV для hex-сетки и маркеров).
  Никаких статических обращений к палитре из модели.
- **Форматирование текстов** (склонения, статусы) — в `presentation.controller`/`RussianPlural`,
  домен возвращает данные/коды, а не готовые фразы.

## 5. Presentation: контроллер, view-model, окно

```
Swing widget ──event──▶ ColorPickerFrame ──delegate──▶ ColorPickerController
                                                          │
                                                          ├─▶ domain.service.*  (правила/сценарии)
                                                          ├─▶ domain.port.ColorStateRepository (через сервис)
                                                          └─▶ ColorPickerViewModel (immutable snapshot)
                                                                  │
ColorPickerFrame ◀────────────── render(viewModel) ◀─────────────┘
```

- **`ColorPickerController`** не импортирует Swing/AWT (чистая презентационная логика,
  тестируется headless через фейковую `ColorPickerView`): принимает действия пользователя
  (`onPaletteSwatchClicked`/`onPaletteColorPicked`, `onMainSwatchClicked(role)`,
  совместимый `onBigSwatchClicked`, `onSelectedSwatchClicked`,
  `onEmptySlotSelected`, `onEmptySlotRightClicked`, `onEmptySlotCommitted`,
  `onPickerColorChanged`, `onHexSubmitted`, `onRgbSubmitted`, `onHsvSubmitted`,
  `onAddCurrentClicked`, `onMoveSwatch`, `onRemoveSwatch`, `onClearClicked`), вызывает доменные
  сервисы, формирует неизменяемый `ColorPickerViewModel` и `StatusMessage`. Немедленное
  сохранение выполняется синхронно в контроллере после каждого изменяющего действия
  (`persistNow`); правка pending-нового цвета файл не пишет, коммит pending сохраняет сразу;
  таймеров и отложенного автосохранения нет. Тексты статусов — здесь же; правка основного слота
  роли содержит её русское название (например `Бесконечность: Пользовательский #112233`).
- **`ColorPickerViewModel`** — неизменяемый снимок: упорядоченный список 5 основных цветов-ролей
  `mainColors` (`MainColorView(role, color, selected)` с `title()`/`glyph()`), `activeMainRole`,
  совместимый производный `mainColor()` (цвет активной роли), редактируемый цвет выбранного слота
  (`editedColor`), список цветов, признак `mainSelected`, индекс выделения `SMALL`
  (`selectedSmallIndex`), `newSlotSelected` и `pendingColor` (только для `NEW`), признак резервного
  режима, длина цикла, назначение по 44 окнам, пресеты палитры, описание пути сохранения,
  доступность кнопки очистки, `editingMain()` (правка меняет основной слот роли) и последний компонент
  `highlight` (`HighlightState`, null → `NONE`): индекс пресета палитры с тем же RGB и отсортированные
  окна 1..44 с тем же RGB. Снимок собирает `HighlightService.state(new Context(editedColor, state,
  paletteService.all(), entries))` при каждой пересборке VM; `PaletteCard.showHighlight` ставит рамку
  нужному свотчу, `AssignmentCard.update(vm)` — `WindowTile.setSelected` каждой плитке, диалоговые
  дубликаты получают то же состояние в `syncCardWindows`. Компоненты карточек выделение не хранят
  как источник истины (только флаги отрисовки), клик по окну 3D больше не шлёт id подписчику —
  `StandDockHost.deliverPick` делает только `select(controller, pick.target())`. Оба пикера и поля
  показывают `editedColor` и один и тот же `hsv`, а правка меняет только выбранный слот через
  `ColorSelectionService.editSelectedSlot`.
- **Контракт пикера `ColorPicker`** (`presentation.view.component.ColorPicker`): `component()`,
  `showColor(HsvColor)` (внешняя синхронизация без события), `setOnColorChanged(Listener)`
  (`Listener.colorChanged(AppColor, HsvColor)`), `selectedColor()`, `selectedHsv()`. Пикер не хранит
  независимого «истинного» состояния — только отображает переданный снимок и излучает действия
  пользователя. Все три пикера — `HexagonalColorPicker` (постоянный 300×204), адаптивный
  `ColorPickerPanel` (минимум 230×166, растягивается по ширине, высота постоянна 166; SV 200×150
  растёт по ширине, Hue 22×150) и `PaletteCard` — реализуют контракт. `ColorPickerCard` держит
  hex/rect как `ColorPicker`, подписывает на общий колбэк и передаёт обоим `vm.hsv()` в
  `showEditedColor`; `PaletteCard` подписана на `onPaletteColorPicked` и получает тот же `vm.hsv()`
  через `showColor` — клик палитры меняет текущий выбранный слот, не сбрасывая выделение и не
  мутируя пресеты.
  Адаптивность окна: горизонтально растягивается только `ColorPickerPanel` в CENTER (BoxLayout.X,
  max width не ограничен); hex 300×204 (min=pref=max), EAST-превью/поля 232, HEX-поле 116×40 и
  кнопка 196×40 постоянны. Окно стартует по полному preferred контенту **без `JScrollPane`**:
  правые таблицы (`ColorTablesPanel.MIN_WIDTH = 792`, `ColorTablesPanel` больше не `Scrollable`) кладутся
  в `centerPanel` напрямую. Контентные размеры (`ColorPickerFrame`, константы
  `COLUMN_SIDE_INSET_TOTAL=36`, `HALF_GAP=14`, `COLUMN_TOP_INSET=10`, `COLUMN_BOTTOM_INSET=8`):
  пристыковано `dockedContentWidth = 36 + 14 + 2·max(tablesPreferredWidth, standPref)` (1634 при
  `MIN_WIDTH=792`, ячейка 810), высота =
  `dockedContentHeight(tablesHeight, headerHeight, standPreferredHeight, statusHeight, 18)` =
  `statusHeight + 18 + max(tablesHeight, headerHeight + standPreferredHeight)` ≈ 30+18+max(925,
  78+420)=973 (окно с декорациями ~1001); компактно `compactContentWidth = 36 + tablesPreferredWidth`
  (828), высота = `headerHeight + 18 + tablesHeightForWidth(tablesWidth) + statusHeight` ≈ 1051
  (окно ~1079). В пристыкованном режиме `centerPanel` — `GridLayout(1,2,14,0)` без своего Border:
  левая `leftColumn` (NORTH `headerPanel` 78, CENTER `standPane` `EmptyBorder(10,18,8,0)` с
  `StandDockHost` → визуализация x=18, ширина 792, верх 88), правая `tablesPane`
  (`EmptyBorder(10,0,8,18)` → таблицы ширина 792, x=824, верх 10 px, пустой полосы над правой
  колонкой нет); в компактном `centerPanel` — BorderLayout: NORTH `headerPanel` на всю ширину,
  CENTER `tablesPane` `EmptyBorder(10,18,8,18)` (верх таблиц 78+10=88). Минимум окна = контентный
  размер + фактические декорации (`decorationWidth/Height`, фиксируются после `pack()`); окно
  может только увеличиваться, `enforceMinimumSizeFromLayout` пересчитывает требуемую высоту по
  текущей ширине контента (docked — через `dockedContentHeight`, compact — через header+18+tables+
  status): при переходе ролей в vertical (высота ролей 260, карточка списка 322) и добавлении
  цветов окно автоматически подрастает, полос прокрутки нет; меньше стартового контентного
  минимума не сжимается. Размер декораций больше не вычисляется как `height окна − height корня`
  на каждом шаге. Границы главного окна сохраняются в
  `java.util.prefs.Preferences` (`WindowBounds`, ключи `mainWindow*`): дебаунс 350 мс в
  `componentMoved/componentResized` и запись в `windowClosed`; при старте
  `contentBoundsOnScreen(...)`/`restoreBoundsOnScreen(...)` учитывают рабочую область, insets и
  масштаб экрана, прижимают окно в экран и не уменьшают ниже контентного минимума; неизвестный
  сохранённый экран (`screenId`) → экран по умолчанию/главный. Отдельное окно визуализации хранит
  `DockState` (docked + размер/позиция) в том же Preferences. По вертикали карточки не растягиваются
  (`weighty=0`, растёт glue), высоты контролов постоянны: hex в BoxLayout.Y-обёртке 300×204,
  прямоугольный пикер 230×166 (SV 200×150 растёт только по ширине), EAST-превью 84, поля 110.
  При программном сжатии ниже минимума `ComponentListener` возвращает размер к минимуму.
- **`ColorPickerView`** — узкий интерфейс (`render(viewModel)`, `showStatus(StatusMessage)`,
  `beep()`), реализуемый `ColorPickerFrame`. Контроллер не знает о `JFrame`/`JTextField`.
- **Окно** собирает панели-карточки (HeaderPanel, PaletteCard, ColorPickerCard, SelectedColorsCard,
  AssignmentCard, StatusBarPanel), подписывает виджеты на команды контроллера и только
  отрисовывает снимок. Никаких JSON/путей/правил состояния в окне и компонентах.
- **Компоненты** — один public-класс на файл в `presentation.view.component`; доменные типы
  только как входные данные для отрисовки. `ColorSlot` объединяет отрисовку и механизмы выбора
  одного слота (`MAIN(role)` 64×44 с глифом роли, `SECONDARY` 64×44, `EMPTY` 64×44; прежний
  большой слот 96×66 удалён): глифы ролей рисуются `UiTheme.glyphFont` (Segoe UI Symbol); пустой
  слот в покое — только обводка и полупрозрачный серый фон, в pending-состоянии (`NEW`) делится
  вертикально (левая половина `x < width/2` окрашена pending-цветом, правая `x >= width/2` серая,
  ICE-обводка 2.4 px), ЛКМ/Enter/Space выбирают/коммитят, правая половина/Esc отменяют.
  Общий грид-контейнер **`ColorGridContainer`** (Composite хранит вьюшки-слоты; Template Method —
  каркас wrap-grid 64×44 с шагами 8/10, высота по строкам, пересчёт при resize; Strategy колонок
  `ColumnStrategy`: `WidthColumnsStrategy` — колонки по доступной ширине,
  `FixedColumnsStrategy` — фиксированные колонки). На нём построены:
  `ColorSequence` — второстепенные слоты + пустой строго последним в последней ячейке
  (`MAIN_TO_LIST_GAP = 19 px`, pending-split раскладку не меняет) и `MainColorsContainer` —
  5 ролевых слотов: wide 2 колонки × 3 ряда (2+2+1, 136×152), vertical 1 колонка × 5 рядов (64×260),
  клик по слоту выбирает `MAIN(role)`, ICE-обводка только на выбранной роли. Координатор
  `SelectedColorsPanel` (композит верхнего уровня внутри `SelectedColorsCard`) с
  `AdaptiveColorsLayout implements LayoutManager` и стратегией ориентации `ColorsOrientationStrategy`
  (`CapacityOrientationStrategy`): слева основные роли `x=0,y=0`, справа через 19 px —
  последовательность; `availableWide = contentWidth − 136 − 19`, `colsWide = max(1,(availableWide+8)/72)`;
  при числе вторичных слотов `selected+1 > colsWide` роли переходят в vertical (отдают ширину списку),
  при `≤ colsWide` возвращаются в wide; если и vertical требует ≥2 строк — остаются vertical.
  Порог зависит только от ширины и числа слотов, поэтому осцилляции нет; высота тела —
  `max(mainH, seqH)`, карточка wrap_content (214 в wide → 322 в vertical), при vertical высота ролей
  260 не обрезается. `HexagonalColorPicker` — honeycomb-пикер (61 цветная ячейка HSL текущего
  оттенка, hue-полоса 24 гексагональных ячеек, серый ряд 6, превью, ICE-маркеры, клик/драг).
  `ColorPickerPanel` — компактный прямоугольный пикер (SV 200×150 + Hue 22×150).
  `SelectedColorsCard` только передаёт контроллеру действия и показывает снимок. `PaintUtils` —
  общие примитивы рисования (скруглённый прямоугольник, свотч, обводка выделения ICE, обрезка текста).
- **Паттерны GoF и SOLID**: Composite (`ColorSlot` — листья;
  `ColorGridContainer`/`ColorSequence`/`MainColorsContainer` — композиты; `SelectedColorsPanel` —
  композит верхнего уровня), Strategy (`ColumnStrategy`, `ColorsOrientationStrategy`, цель правки
  по состоянию выделения), Template Method (`ColorGridContainer`: каркас сетки и хуки наследников),
  State (`SwatchSelection`: `NONE`/`MAIN(role)`/`SMALL`/`NEW` определяет цель правки), Adapter
  (`ColorPicker` для `HexagonalColorPicker`/`ColorPickerPanel`/`PaletteCard`), Observer
  (`ColorPicker.Listener` → контроллер, `ColorPickerView.render/showStatus`). SRP: роли/состояние,
  сервис выбора, JSON-маппер, грид, стратегии, координатор и вьюхи разделены; OCP: новая стратегия
  колонок/ориентации без правки каркаса грида, новая роль добавляется в enum и попадает в слоты/JSON;
  LSP/ISP/DIP: маленькие порты и интерфейсы, presentation не импортирует `data.*`.
- **Тема** `UiTheme` — только presentation: фасад токенов из `UIManager` с WB-fallback,
  `FlatPropertiesLaf`/`FlatDarkLaf` fallback, шрифты, `awt(AppColor)`, `iconResource`; токены заданы
  в `assets/themes/*.properties` (дефолт `wildberries`, `dark` — прежняя схема 1:1).

## 6. Composition root и ручная сборка зависимостей

Никаких DI-фреймворков и синглтонов. `ColorPickerApp.main` делает всё явно:

```java
CliOptions options = CliOptions.parse(args);
ColorPickerApp  // app.CliRunner обрабатывает --help/--test/--example до Swing
Path target = OutputPathResolver.resolve(options.out());
PaletteService paletteService = new PaletteService(new BuiltInPaletteSource(),
        new JsonDefaultColorSchemeSource());
ColorStateRepository repository = new JsonColorStateRepository(target, paletteService);
ColorSelectionService selection = new ColorSelectionService(repository, paletteService);
ColorSelectionService.LoadResult load = selection.loadOrDefault();
AssignmentService assignmentService = new AssignmentService();
ColorPickerController controller = new ColorPickerController(
        selection, paletteService, assignmentService, load);
SwingUtilities.invokeLater(() -> {
    ColorPickerFrame frame = new ColorPickerFrame(controller);
    controller.attachView(frame);
    frame.setVisible(true);
});
```

- Конкретные классы `data.*` упоминаются только в `ColorPickerApp`, `app.CliRunner` (режим
  `--example`) и тестах. `ColorPickerApp` один раз загружает `PropertiesStandControlsMetricsSource().load()`
  (при ошибке — предупреждение в stderr и `StandControlsMetrics.defaults()`) и передаёт метрики конструкторами
  в `CliRunner`/`StandPosterRunner` и `ColorPickerFrame` → `StandDockHost` → панели/движок/рендерер.
- CLI-режимы (`--test`, `--example`, `--help`) обрабатываются в `app.CliRunner` до создания
  Swing-окна; `--example` использует те же доменные сервисы/репозиторий, а не отдельную логику.
- Режим `--test` — настоящий headless: `ColorPickerApp.main` разбирает `CliOptions` первым и при
  `options.test()` вызывает `SelfTest.enableHeadlessMode()` (`java.awt.headless=true`,
  `apple.awt.UIElement=true`) до любых apple-свойств/иконки/сервисов; в тестовом режиме пропускаются
  `apple.eawt.quitStrategy`, `apple.awt.application.name` и `prepareMacDockIcon`. Ту же защиту
  выставляют `SelfTest.run()` и ветка `--test` в `CliRunner.run()`; `CardWindowHost.ensureWindow()`
  в headless возвращает `null` при `windowInitialized=true` (в GUI окно создаётся лениво, BUG-MAC-UI-08).
- Назначение окон 1–44 видимо: карточка `AssignmentCard` строится и обновляется из view-model
  в компоновке окна (`SHOW_ASSIGNMENT=true` в `ColorPickerFrame`).
- Выбранный слот — это цель правки пикеров/полей: `NONE`/`MAIN(role)` → цвет активной основной
  роли (по умолчанию `BACKLIGHT`; правка меняет только эту роль); `SMALL` → только элемент
  `selectedColors[index]`; `NEW` → временный pending-цвет (не пишется в файл до коммита; при пустом
  списке начальный pending — цвет активной роли). Пустой последний `ColorSlot` в покое вызывает
  `onEmptySlotSelected` → `ColorSelectionService.beginNewSlot` (выбрать `NEW`, pending от последнего
  элемента или активной роли, без сохранения); левая половина/Enter/Space → `onEmptySlotCommitted`
  → `commitPendingSlot` (добавить в конец списка с разрешёнными дубликатами, выделить новый слот
  `SMALL`, сохранить немедленно); правая половина/Esc → `onEmptySlotRightClicked` →
  `clearPendingSlot` (`NONE`, цвет активной роли, без сохранения).

## 7. Визуализация подставки

Левая половина главного окна показывает 3D-рендер подставки (вкладок нет: справа от визуализации —
таблицы цветов в `ColorPickerFrame`): LibGDX 1.14.2 создаёт скрытое окно и GL-контекст, а цикл кадров
собственный (`StandRenderEngine` переопределяет `Lwjgl3Application.loop()` и крутит `GlListener.runLoop()`
с 60 fps через `LockSupport.parkNanos` без `glfwPollEvents`/`glfwSwapBuffers`, чтобы `glfw_async` на macOS
не блокировал рендер во время живого ресайза окна) + прямые вызовы OpenGL через
LWJGL 3.3.3; геометрия читается из ассета `assets/stand.bin` (формат MCS1 v1 и v2; в v2 перед CRC — блок
освещения StandLighting: 44 позиции LED окон, 4 группы из 96 LED знаков, 96 станций ленты с касательными и
нормалями, 48×RGB-усиления и 48 значений контраста K; id 1 — стенки, 50 — металл, 52..55 — подложки 3 мм,
60/62/63 — цвет нижней подсветки, лента и стол без геометрии) через порт
`domain.port.StandGeometrySource` / адаптер `data.asset.StandGeometryBinarySource` и модель
`domain.model.StandGeometry`.

Поток данных:

```
ColorPickerFrame.render(vm)
  → StandDockHost.update(vm)
  → StandRenderPanel.update(vm)
  → StandCommand.SetPalette(StandRenderViewState.palette(vm))
  → StandRenderEngine (поток GL: очередь команд → StandSceneRenderer)
  → кадр (ARGB) в панель StandRenderPanel
```

Компоновка окна: root `BorderLayout` (CENTER `centerPanel`, SOUTH `statusBar`), шапка не в root
NORTH. В пристыкованном режиме `centerPanel` — `GridLayout(1, 2, 14, 0)` без своего Border: слева
`leftColumn` (NORTH `headerPanel` высотой 78 на всю ширину ячейки 810, CENTER `standPane` с
`EmptyBorder(10,18,8,0)` и `StandDockHost` — панель рендера x=18, ширина 792, верх 88), справа
`tablesPane` (`EmptyBorder(10,0,8,18)` с `ColorTablesPanel` — ширина 792, x=824, верх 10 px, без
пустой полосы над таблицами). `ColorTablesPanel` (`VerticalColumnLayout`, **без `JScrollPane`**) с
`ColorPickerCard`, `SelectedColorsCard`, под ним `PaletteCard` той же ширины (сетка свотчей
перестраивает число колонок под ширину: `PaletteCard.columnsFor`, на полной ширине 10–11 колонок ×
3 ряда), затем `AssignmentCard`; все карточки видны целиком в preferred-высоте окна. Минимум окна
определяется полным контентом (`dockedContentHeight`/`tablesHeightForWidth`, `MIN_WIDTH=792`) и
фактическими декорациями; окно можно только увеличивать, таблицы не прокручиваются. При отстыковке
`ColorPickerFrame.applyDockLayout(false)` убирает левую колонку (`leftColumn` не в дереве,
заглушки и надписи нет), ставит шапку в NORTH `centerPanel` на всю ширину окна над таблицами
(`tablesPane` с полями 10,18,8,18) и сжимает окно до компактного контентного размера
(`compactContentWidth` 828, высота ~1051); при пристыковке возвращает прежние размер и позицию
(`dockedWindowBounds`/`dockedDefaultBounds`). `headerFillWidth()` в пристыкованном режиме —
`Integer.MAX_VALUE` (HeaderPanel зажимает к ширине leftColumn 810 и красит всю её ширину), в
компактном — −1/fallback по ширине бренда; шапка переносится между `leftColumn` и `centerPanel`
NORTH с удалением из старого родителя (`buildDockedTree`/`buildCompactTree`). При старте
сохранённые `WindowBounds` проверяются `restoreBoundsOnScreen`, при отсутствии/неизвестном
экране — `contentBoundsOnScreen`/default экран. Расположение карточек и контентные размеры заданы
в `ColorPickerFrame`.
Размер кадра: панель запрашивает у движка буфер в физических пикселях экрана
(`StandRenderViewState.physicalSize(width, height, scaleX, scaleY)` по
`GraphicsConfiguration.getDefaultTransform()`, HiDPI 150% → ×1.5), движок ограничивает его статическим
пределом `StandRenderViewState.PIXEL_LIMIT = 5_000_000` (`cappedSize`) и включает MSAA 4, пока запрошенный
размер не больше предела (`sampleCount`); панель рисует кадр 1:1 nearest-neighbor к физическим пикселям.

- `ColorPickerController` формирует неизменяемый `ColorPickerViewModel`; `ColorPickerFrame.render` передаёт его
  в `StandDockHost` → `StandRenderPanel.update`; палитра 64 цветов ARGB по id частей (2..45 окна, 46..49 знаки,
  60 нижняя подсветка из роли `BACKLIGHT`; при пустом списке окна и низ используют цвет `BACKLIGHT` через
  `Assignment`) считается `StandRenderViewState.palette(vm)`. Обновление цвета приходит в кадр не позднее
  следующего кадра.
- Материалы и освещение в `StandShaders.SCENE_FS` (один проход, `uEmissive[64]` несёт линейный цвет палитры,
  умноженный на усиления RGB из `StandLighting`; всего ≈217 vec4 uniform + текстура контура ленты 96×1 RGBA32F): id 1 — тёмный матовый графит с
  тенью и прямым светом ленты только на нижней грани/внутренней коже (наружная кожа без света ленты); id 50 —
  прежний металл и свет ленты на верхней плоскости основания/столбиках без утечки на крышку, включая часть
  внутреннего дна (y≈0), видимую через щель: внутри полости под лентой (nd < ~5 мм) — нижняя полусфера от тех же
  96 точечных станций без апертуры щели, снаружи (nd ≥ ~5 мм) — прежний луч через щель в конусе cos² (металл
  у дна учитывает y > −1,0 мм); id 2..45 —
  композит «подложка + мутное стекло» с полем своего LED окна (ядро T2.7: a=0,3, σ=25 мм, z=4 мм), id 46..49 —
  сумма своих 22–29 LED с нормалью плоскости знака (z=2,1 мм), плюс дымка цвета свечения, рассеяние и Fresnel при
  скользящем угле (белой константы нет — только RGB-LED); id 52..55 — диффузор суммы 11 LED своего угла; id 60 — цвет ленты и света внутренних
  поверхностей; 62 и 63 — синтетические лента и стол, рисуются `StandOverlayMesh` после основного меша с
  depth test, в тени не участвуют, а в ID-проходе участвуют для кликов (лента id 62, стол id 63 при
  `tableVisible`). `StandCamera`/поза дают eye; стол скрывается, если eye ниже
  плоскости стола y=−7,2. Bloom в `PREFILTER_FS`/`COMPOSITE_FS` — по яркости HDR с коленом smoothstep(1,0;
  1,8), слабый (0,015), альфа сцены — покрытие (модель/стекло 1, край стола 0..1, фон 0), без вычитания из
  вырезов; `setBloomEnabled(false)`/`--no-bloom` отключает bloom для отладочных проверок.
  Калибровка усилений: множитель `INSERT_CALIBRATION=0,96` в `StandSceneRenderer.updateEmissive` (медиана
  внутренних пикселей равна цвету слота; критерий T3.6 — RGB ±6/255, для градиентов мутного стекла при
  насыщенном ярком слоте ошибка тона ≤6° и яркость ±25%).
- Команды движку (`Stop`, `Resume`, `SetDirection`, `Step`, `Orbit`, `Manipulate`, `ResetView`, `Resize`,
  `SetActive`, `SetPalette`, `Pick`, `Snapshot`, `SetTheme`, `SetUiControlsLayout`, `SetUiPointer`,
  `SetUiDocked`, `SetUiStyle`) потокобезопасно кладутся в очередь `StandRenderEngine.send` и
  исполняются в потоке GL (`ApplicationListener.render`), где `StandSceneRenderer` рисует кадр; готовый кадр
  возвращается в Swing-панель через `SwingUtilities.invokeLater`.
- Панель кнопок 3D — плавающий Liquid Glass на GL-движке: `StandControlsLayoutState` — экземплярное
  состояние с внедрёнными `StandControlsMetrics` (ресурс `assets/stand_controls.properties`), считает чистую
  раскладку H/V с гистерезисом по высоте (по умолчанию кнопки 33 px, gap 8, padding 5, капсула 166×43,
  shadowMargin 6, edge 6, порог H→V при зазоре <−6/высоте ≤537, возврат V→H при ≥−3/высоте ≥575,
  форс V при ширине <178; 800×760 по политике — H; все размеры/пороги меняются ресурсом без кода), hit-test
  кнопок и тексты тултипов/имён; `Layout` хранит `buttonRadius` и `shadowMargin`, статических размерных
  констант нет (только `BUTTON_COUNT`, именованные индексы `BUTTON_TOGGLE/LEFT/RIGHT/DOCK`, `NO_BUTTON`);
  `StandUiControlsState` — неизменяемый снимок (раскладка, hover/pressed/focus, docked, rotating,
  clockwise, 5 ARGB-токенов). `StandSceneRenderer.render(pose, palette, ui)` пишет композит в
  `targets.postFbo`, затем `StandUiControlsRenderer` (шейдер `UI_CONTROLS_FS`: все числовые коэффициенты — именованные
  `const float/int`, тень/blur 13 тапов/линза-хроматика/стекло/кнопки circle SDF с иконками, стиль приходит
  новыми uniforms `uCapsuleRadius/uLensWidth/uLensShift/uChromaShift/uEdgeFactor/uBorderWidth/uBorderStrength/
  uIconStroke/uActiveRingInset/uFocusRingOffset`, диаметр иконок — из радиуса `uButtons[i].z`; ранний выход
  вне `uOuter` сырым фоном 1:1, BGR `.bgr` на входе/выходе) рисует финальный кадр в `targets.finalFbo` в том же
  `readFrame`;
  `StandTargets` держит `postTex/postFbo` (RGBA8, GL_NEAREST). Перед UI-проходом — `glFinish()`
  (барьер видимости Apple GL). `StandControlsBar` — не Swing-компонент, владелец ввода/фокуса/
  тултипов/курсора/доступности (мышь до логики drag/pick, клавиши ←/→/↑/↓/Enter/Space без ловушки Tab,
  `AccessibleStandView` с 4 кнопками, тултипы через `getToolTipText`/`ToolTipManager`), команды шлёт
  через `StandRenderPanel.send` (слушатели извещаются и при `engine==null`); кнопки
  «Остановить/Продолжить», «Влево», «Вправо», «Отстыковать/Пристыковать» превращаются в команды
  чистой логикой `StandRenderViewState.commandFor(button, StandRotationState)`: во время вращения
  «Влево/Вправо» задают направление (`SetDirection`), в остановке — шаг 5° (`Step`); `clockwise=true`
  в движке — положительный yaw (модель вращается вправо, передняя грань +X уходит вправо), `false` —
  влево, поэтому кнопки совпадают с движением и активной стрелкой; `DOCK`
  обрабатывает `StandDockHost` (`SetUiDocked`). HUD «кадр N мс» рисуется в `paintComponent` панели
  слева снизу `(10, getHeight()−10)` без Timer (`StandRenderEngine.frameTimeMs` volatile).
- Клик по вырезу: панель шлёт `StandCommand.Pick(x, y)` → в потоке GL `StandSceneRenderer.pick` читает регион
  буфера идентификаторов радиусом `StandRenderViewState.signPickRadius(w, h)` (8..24 px, ~min(w,h)/50) и выбирает
  `StandRenderViewState.nearbySignId`: окна 2..45 и центральный знак 46..49 имеют приоритет, иначе ближайший знак
  46..49 в радиусе (заполняет внутренние дыры глифа и даёт небольшой запас вокруг; при равном расстоянии — меньший id);
  ID-проход включает оверлей ленты/стола (id 62/63). `StandRenderPanel` передаёт наружу
  `StandRenderViewState.Pick(id, clickTarget(id, vm))` для любого id (включая фон 0 и корпус 1) →
  `StandDockHost.deliverPick` сначала делает выбор цвета: `ColorPickerController.onMainSwatchClicked(role)` для
  знаков 46..49, свечения/щели/корпуса/металла/подложек/ленты/стола (id 1/50/52..55/60/62/63 → `MAIN(BACKLIGHT)`)
  и окон резервного цикла, или `ColorPickerController.onSelectedSwatchClicked(colorIndex)` (окна цикла) — цвет
  становится выбранным слотом для правки; подписчика `onPickId`/`setOnPickId` больше нет — `StandDockHost.deliverPick`
  делает только `select(controller, pick.target())` (`clickTarget` для фона — без изменений выбора и подсветки).
  Рамки палитры и назначения пересчитываются из нового `ColorPickerViewModel.highlight` (`HighlightService`):
  окно 2..45 при непустом списке → `SMALL(слот цвета окна)`, знак → `MAIN(role)`, корпус/стол/щель/лента/
  подложки или окно при пустом списке → `MAIN(BACKLIGHT)`; при правке ↓ плитки не подсвечиваются, при
  других ролях/слотах — все окна с RGB редактируемого цвета. Фон (id 0) —
  `NONE`: выбор цвета и подсветка не меняются; клик по свечению/щели/корпусу/металлу/подложкам/ленте/столу
  выбирает `MAIN(BACKLIGHT)`. Клик при вращении останавливает вращение.
- Состояния вращения: `AUTO` (авто-вращение 9°/с, `StandRotationState.rotating=true`, направление `clockwise`)
  и `STOPPED` (остановка, `rotating=false`: кадр рисуется только по флагу `dirty` — шаг кнопкой, правка цвета,
  клик, resize, возврат активности). Поток GL всегда идёт с частотой `foregroundFPS` в собственном цикле
  (`GlListener.runLoop`, без `glfwPollEvents`/`glfwWaitEvents`/`glfwSwapBuffers`, флаг `dirty` вместо
  `setContinuousRendering(false)`), поэтому сворачивание окна, возврат фокуса и живое перетаскивание угла
  окна на macOS не могут заморозить или закрыть движок; готовый кадр и `SetUiControlsLayout` обновляются
  в каждом кадре живого ресайза. Состояние публикуется слушателям панели и отображается
  подписью кнопки переключателя. При свёрнутом окне `StandCommand.SetActive(false)` останавливает кадры;
  после разворачивания кадры и вращение возобновляются.
- Поза камеры — неизменяемый `StandOrbitPose` (ортонормированный базис `right`/`up`/`back`, цель с панорамой
  до ±80 мм и логарифмический зум-множитель дистанции 0,45…2,5); ограничения по широте нет, вращение возможно
  через полюс, вид снизу и переворот. `orbitScreen` вращает вокруг осей экрана, `roll` — вокруг взгляда,
  `yawWorld` — авто-вращение вокруг мировой оси Y, `reset` возвращает канонический вид (yaw 0°, pitch 15°,
  roll 0, зум 1, панорама 0). `StandCamera.fitDistance` считается по описанной сфере габарита и не зависит от
  ракурса (модель не «дышит») и остаётся для постеров; GUI-вьюшка использует крупный план
  `StandCamera.fillDistance(min,max,fovDeg,aspect)` — вписывает 8 углов габарита, кольцо свечения r=200 мм
  на `TABLE_Y` (96 точек) и дугу полутени-стола r=280 мм ±36° вокруг +X (13 точек) с полем 4% по бокам и
  сверху и 8% снизу под полосой кнопок (`GLOW_MARGIN_MM=55`, `SHADOW_FRACTION=0.5`, `SHADOW_ARC_DEG=36`,
  `SHADOW_ARC_STEPS=12`, `GLOW_RING_SAMPLES=96`, `VIEW_FILL_MARGIN=0.04`, `VIEW_FILL_MARGIN_BOTTOM=0.08`);
  диск r=360 мм по краям уже не помещается. `eye`/`viewProj` берут «вверх» из позы. `StandRotationState` остаётся
  приблизительной сводкой (`rotating`, `clockwise`, yaw, pitch) для кнопок и статуса.
- Перетаскивание мышью: `StandRenderViewState.dragOrbit(dx, dy)` даёт `Orbit(−dx·0.5, dy·0.3)`, движок
  применяет его как `orbitScreen(dYawDeg, dPitchDeg)`: при движении вправо модель следует за курсором
  (передняя грань +X уходит вправо на экране), вертикаль поднимает/опускает камеру без ограничения широты.
  В остановке `Shift`+перетаскивание шлёт `Manipulate` с панорамой, колесо — логарифмический зум; двойной клик
  шлёт `ResetView` (полный сброс позы, зума и панорамы). `Manipulate(orbitRight, orbitUp, roll, panRight,
  panUp, zoomLog)` при ненулевом вводе применяет все оси к позе и останавливает авто-вращение (его использует
  SpaceMouse в T5). `StandSceneRenderer.render` принимает позу: тень и студийный свет считаются от её базиса.
- SpaceMouse (T5): порт `domain.port.SpaceMouseSource` (`start/stop`, `available`, `latest`, `deviceName`,
  `lastError`, `consumeDriverWheelEvent`) и неизменяемый `domain.model.SpaceMouseSample` (наносекунды,
  6 осей в [−1,1], маска 2 кнопок). Адаптер `data.input.HidSpaceMouseSource` через hid4java 0.8.0/JNA 5.14.0
  ищет устройство по VID 256F/046D, usage page 1 и usage 8 (`MI_00&Col02`, фильтр обязателен — у ресивера
  7 коллекций), открывает неэксклюзивно, демон-поток читает с таймаутом 10 мс и публикует последний отсчёт;
  при исчезновении закрывает и пересканирует через 2 с; ошибки хранит в `lastError` без модальных окон.
  Поведение сверено с Creality Print (`CrealityPrint_Slicer.dll` содержит те же строки `Mouse3DController`,
  что и открытый OrcaSlicer) и исходниками OrcaSlicer `Mouse3DController.cpp`/`Camera.cpp`; KOMPAS-3D v24
  использует драйвер 3Dconnexion через `TDxInput` COM (строки `3Dconnexion` в `kApplication.dll`), то есть
  высокоуровневые оси драйвера. Чистый `data.input.SpaceMouseReportParser` разбирает ID1 13 байт (масштаб
  350, знаки как в OrcaSlicer `handle_packet_translation/rotation`: перенос −X, +Y, +Z; вращение Rx, Ry, Rz
  без инверсий), legacy ID1/ID2 по 7 байт и ID3 (кнопки байт 1 биты 0/1; Windows отдаёт 13 байт с
  заполнением), отбрасывает чужие/короткие отчёты, даёт переходы кнопок 0→1. Чистый
  `presentation.controller.SpaceMouseMapper`: мёртвая зона 0,08 с перенормировкой и **линейная**
  характеристика (без кубического сжатия), сглаживание 20 мс, dt≤0,05 с, отсчёты старше 150 мс — ноль;
  отображение осей OrcaSlicer: X (−rawX)→панорама вправо цели, Y→зум (плюс приближает, лог-зум
  отрицательный), Z→панорама вверх экрана; Rx (pitch)→вертикальная орбита (`orbitScreen dUp=+pitch`),
  Rz (yaw)→горизонтальная орбита (`dRight=+yaw`), Ry (roll)→крен камеры (`roll=−roll`); полный ввод
  ≈240°/с орбита и крен, 120 мм/с панорама, 1,2 лог-ед./с зум. Драйвер 3DxWare при повороте вокруг X
  сам шлёт `WM_MOUSEWHEEL`; адаптер считает такие отчёты в `driverWheelCredits` (и свежий Rx в `latest`),
  `consumeDriverWheelEvent()` поглощает ложные колесные события, `StandRenderPanel` спрашивает фильтр
  первым делом в `mouseWheelMoved` — зум до вращения исчезает (как `process_mouse_wheel()` в Orca).
  Схема и источник света сверены с рисунком пользователя `photo_2026-12-28_03-05-45.jpg` (разрез
  проанализирован отдельным субагентом: лента на круговом креплении со скосом 45° светит вниз-наружу в
  щель, пятно по ширине щели).
  `StandDockHost` получает источник через конструктор из `ColorPickerApp` (HID не стартует в CLI и
  `--test`), таймер EDT 16 мс читает последний отсчёт только при фокусе окна визуализации, шлёт
  `Manipulate` при ненулевом вводе (движок останавливает авто-вращение и применяет позу), кнопка 1 —
  Stop/Resume, кнопка 2 — ResetView; `dispose` останавливает таймер и источник; при наличии устройства
  подсказка панели дополняется «SpaceMouse: 6 осей». `app.SpaceMouseProbeRunner` (`--spacemouse-probe
  [секунды]`) перечисляет HID-интерфейсы, дескриптор (384 байта у ресивера) и печатает сырые/нормализованные
  оси и кнопки. Зависимости `org.hid4java:hid4java:0.8.0` и `net.java.dev.jna:jna:5.14.0`
  объявлены в `pom.xml` (раньше — `fetch_libs.py`/`libs.lock` и списки скриптов; удалены при
  миграции на Maven); лицензии hid4java MIT и hidapi BSD-3-Clause в `lib/`.
- Ядро LED знаков отдельное от окон (мутный PETG): окна/подложки — a=0,3, σ=25 мм, z=4 мм (K≤2,5);
  знаки — a=0,35, σ=6 мм, z=2,1 мм (шаг LED ~13 мм, K≤2,5), медианная нормализация сохраняет цвет слота.
  Чтобы на знаках не было тёмных провалов между LED, но оставались видны мягкие светлые точки, шейдер
  считает поле по широкому ядру и отдельно узкую сумму `narrowSum` (то же ядро z=2,1 мм без широкой части):
  `glow = field*цвет + цвет*0.15*smoothstep(0,15;0,70,narrowSum)` (мягкие точки того же цвета слота у LED,
  не белые; медиана остаётся цветом слота). Шейдер `ledKernel(led, z, p, ng, a, sigma)`;
  окна и подложки используют окно-константы, знаки — знак-константы.
- Стол/лента по схеме пользователя (`photo_2026-12-28_03-05-45.jpg`): светодиодная лента на круговом
  креплении со скосом 45° внутри корпуса на r≈135, y=13 (глубина 1 см от наружной кожи, высота 2 см от
  нижнего торца основания y=−7) светит вниз-наружу под 45° в щель y=0..10. Свет считается непрерывно по
  всем 96 станциям контура из текстуры `uRibbonTex` (96×1 RGBA32F: точка контура и наружная нормаль,
  нормаль интерполируется вдоль сегмента; `StandSceneRenderer.uploadRibbonTexture`), конус по косинусу в
  квадрате от `normalize(normal+down)`, смещение луча в щели — по нормали к контуру (не по радиусу от оси):
  на y=10 внутри внутренней кожи порог `nd*fTop ≈ 5,75 мм`, на y=0 снаружи губки основания
  `nd*fBot ≈ 9,25 мм` (плавные smoothstep ±0,5 мм), луч только для p.y≤10; затухание обратно-квадратное
  `350/(d²+350)`, `RIBBON_POWER=15`, `RIBBON_DIFFUSE=0,35`, `TABLE_RING=1,5`, край стола 300→360 мм. На
  столе — ровное непрерывное кольцо-проекция щели по периметру (без вееров, кругов и полос на углах),
  стенки/крышка светом не заливаются; стол скрывается при eye ниже плоскости. Uniform-бюджет: 64+44+96+7
  ≈ 211 vec4 + текстура контура (без массива станций).
- Постер `--stand-poster` принимает `--yaw`, `--pitch`, `--roll`, `--zoom` и шлёт `Snapshot(pose)`;
  для крупных планов дистанция задаётся явно зумом.
- Пристыковка: `StandDockHost` держит панель прямым ребёнком в левой половине главного окна
  (`BorderLayout`, без `OverlayLayout`/промежуточной `view`) либо переносит её в отдельное окно
  `JDialog` «Mac Studio · Визуализация»; состояние (`DockState`: docked, позиция, размер окна) сохраняется и
  читается через порт `domain.port.DockStateRepository` адаптером `data.storage.PreferencesDockStateRepository`
  (Preferences). Закрытие отдельного окна возвращает панель в левую половину окна (главное окно при этом
  восстанавливает прежние размер и позицию). Отдельной заглушки отстыковки нет (`StandPlaceholderPanel`
  удалён), при недоступном ассете или GL сообщение рисует сам `StandRenderPanel`.
- Изменение размера: `StandRenderEngine.frame` применяет только последнюю из подряд идущих `Resize`-команд
  за кадр (живое перетаскивание границы окна не пересоздаёт GL-таргеты на каждый пиксель); `resize` ставит
  `dirty=true`, поэтому в остановке кадр перерисовывается под новый размер (без зависания/серой панели).
- Слои: `presentation.render` — `StandRenderEngine`, `StandSceneRenderer`, `StandProgram`, `StandShaders`,
  `StandGpuMesh`, `StandOverlayMesh`, `StandTargets`, `StandEngineListener`, `StandEngineLogger`,
  `StandUiControlsRenderer`; `presentation.controller` —
  `StandCamera`, `StandOrbitPose`, `StandTonemap`, `StandCommand`, `StandRotationState`, `StandControlButton`,
  `StandRenderViewState`, `StandControlsLayoutState`, `StandUiControlsState`, `SpaceMouseMapper`;
  `domain.model`/`domain.port`/`domain.exception` — `SpaceMouseSample`/`SpaceMouseSource`,
  `StandControlsMetrics`/`StandControlsMetricsSource`/`StandControlsMetricsException`;
  `data.asset` — `PropertiesStandControlsMetricsSource` (classpath `assets/stand_controls.properties`, UTF-8,
  проверка ключей/чисел/ARGB);
  `data.input` — `SpaceMouseReportParser`/`HidSpaceMouseSource`; `app` — `SpaceMouseProbeRunner`;
  `presentation.view` — `StandRenderPanel`, `StandControlsBar` (не-Component владелец ввода GL-панели),
  `StandDockHost`, `ColorTablesPanel` (`StandTabsCard` удалён вместе с вкладками);
  `presentation.view.component` — `VerticalColumnLayout`;
  состав зависимостей и загрузка ассета/метрик — в composition root `ColorPickerApp`
  (`StandGeometryBinarySource`, `PropertiesStandControlsMetricsSource`, `PreferencesDockStateRepository`). `presentation` не импортирует `data.*`
  и не печатает в консоль.

## 8. Сборка и тесты (Maven Wrapper + maven-shade-plugin, SelfTest без JUnit)

- `build.bat`/`build.sh` — тонкие обёртки над Maven Wrapper (`./mvnw -q -DskipTests package` /
  `mvnw.cmd`); `pom.xml` компилирует `src/**/*.java` с `--release 17 -encoding UTF-8`, ресурсами
  кладёт `assets/` и лицензии `lib/LICENSE-*`/`NOTICE-*` (`META-INF/`), а `maven-shade-plugin` 3.6.2
  собирает fat-jar `color-picker.jar` с `Main-Class: ru.macstudio.colorpicker.ColorPickerApp`,
  `Multi-Release: true`, `META-INF/versions/**` FlatLaf и нативами Windows/macOS arm64.
  Зависимости (17 координат Maven Central) закреплены в `pom.xml`; первый запуск наполняет `~/.m2`,
  далее сборка офлайн (`./mvnw -o ...`). Новые пакеты подхватываются автоматически.
- Самописный `SelfTest` — единственный тестовый раннер (без JUnit): слоистые наборы
  `DomainSelfTest`, `DataSelfTest`, `PresentationSelfTest`, `ArchitectureGuard` и агрегатор
  `SelfTest`, запуск `--test` с кодом возврата 0/1.
- Guard-тест архитектуры читает исходники и проверяет запреты импортов/структуры; это
  единственный допустимый тест «по тексту исходников».
- Подробно — в [`TESTING.md`](TESTING.md) и [`BUILD.md`](BUILD.md).

## 9. Антипаттерны (запрещено)

- Домен, импортирующий Swing/AWT/FlatLaf/файлы/JSON.
- Presentation, импортирующий `data.*` или читающий файлы/JSON напрямую.
- Статические сервисы/репозитории, синглтоны, глобальные `EventBus.getInstance()`.
- God-классы: окно, знающее формат файла; «компоненты», знающие бизнес-правила;
  контроллер, строящий Swing-иерархию; сборник `UiComponents` с десятками вложенных классов.
- Возврат `null`/`false` как «молчаливой» ошибки записи.
- Тесты, зависящие от реального пользовательского файла/рабочей папки.
- Новые зависимости и смена сборки без проверки `build.sh`/`build.bat` (Maven), `--test` и запуска GUI.

## 10. Адаптивная раскладка, плашка фолбэка и окна карточек (28.12.2026)

- `presentation.controller.ColorPickerLayoutState` — чистая политика без Swing: ширины ячеек/таблиц
  (`widths(docked, contentW)`, пороги 1634/1172/870 и compact 366, вьюшка не ниже 490×466:
  `VIEW_MIN_WIDTH=490`, `VIEW_MIN_HEIGHT=466`, `DOCKED_MIN_WIDTH=870`; при `1172≤W<1634` правая колонка
  поглощает сжатие первой — левая ячейка/вьюшка 810/792 неподвижны, правая 810→348/таблицы 792→330; ниже
  1172 правая на минимуме 348/330, левая сжимается 810→508/вьюшка 792→490; см. раздел 14 и BUG-R-01),
  режимы карточки «Цвет»
  (`FULL ≥ 792`, `NO_DETAILS 570..791`, `HEX_ONLY < 570`), `solve(Input)` → `Result` с видимостью карточек,
  фолбэком (`tablesWidth < 792 || availableH < fullH`), кнопками плашки и метриками
  (`buttonW=floor((tablesWidth−24−8·(n−1))/n)`, высота 24..40, шрифт 9..13, `pagerH=16+H`), высотами
  `fullH/visibleH/floorH` и границами `requiredContentH/requiredFullContentH/minContentH` (docked
  `status+18+max(visible, header+466)`, compact `header+18+visible+status`; при 30/78 минимум контента
  592). `detailsOpen` только при
  `fallback && mode != FULL`; выход из фолбэка возвращает FULL без осцилляции.
- Замеры высот без побочных эффектов: `ColorTablesPanel.measureHeights(width)` измеряет все четыре карточки
  (скрытые тоже) через `preferredHeightForWidth`; `ColorTablesPanel.FULL_WIDTH=792`, `MIN_WIDTH=330`, preferred
  width остаётся max(792,…). `ColorPickerCard` (`setMode`, `Mode`) идемпотентно перестраивает раскладку
  без пересоздания полей/пикеров; `SelectedColorsCard`/`AssignmentCard` измеряются временным размером и
  раскладкой самой карточки; шапка `HeaderPanel` (<260 только BrandMark, <450 короткий MAC STUDIO, <720 без
  подзаголовка, высота 78); `SelectedColorsCard` при ширине <430 переносит заголовок и «Очистить список» в
  две строки.
- Фолбэк-плашка `FallbackButtonsPanel` (последняя в колонке таблиц) из `TranslucentButton` (полупрозрачная
  отрисовка через AlphaComposite по токенам UiTheme, состояния normal/hover/pressed/active/disabled,
  масштабируемые метрики, ellipsis, мышь/Space/Enter).
- Окна карточек `CardWindowHost`: по одному немодальному `JDialog` на карточку («Цвет», «Палитра проекта»,
  «Назначение цветов окон 1–44»), внешние поля 12 px, карточка ровно 792 px шириной и высотой по раскладке
  на 792 (`PaletteCard` 10 колонок × 3 ряда ~187 px, не 236); `DO_NOTHING_ON_CLOSE` скрывает окно без
  `dispose`, крестик/повторное нажатие/программное закрытие идут через `setOpen(boolean)` с колбэком
  активности; `dispose` вызывается при закрытии главного окна. `ColorPickerFrame.syncCardWindows`
  синхронизирует дубликаты (цвет/HSV, палитра → `onPaletteColorPicked`, назначение 44 плиток и
  `showHighlight(vm.highlight().paletteIndex())`/`update(vm)` для рамок палитры и назначения — выделение
  живёт в VM и приходит в карточки и их окна одинаково при ресайзе, скрытии и открытии кнопками;
  `selectWindow`/`selectedWindow` из `AssignmentCard` удалены).
- Главное окно: `DockedColumnsLayout` вместо GridLayout (ячейки из политики, preferred 1634, минимум 870),
  `StandRenderPanel.MIN_WIDTH=490`, `MIN_HEIGHT=466` (заменяют `MIN_SIDE=189`; минимум отдельного окна
  визуализации также 490×466), визуализация/таблицы/статус прежние; `ColorPickerFrame` применяет
  `updateResponsiveLayout(contentChanged)` (видимость, метрики, active кнопок, `minContentW/minContentH`,
  рост при `contentChanged`: предыдущий полный режим + ширина ≥792 → `requiredFullContentH`, иначе
  `requiredContentH`, без роста на старте/ресайзе; старт восстанавливает сохранённые сжатые границы с
  адаптивным минимумом по фактической ширине; dock↔undock сохраняет фактический размер docked в
  `dockedWindowBounds`; старый `enforceMinimumSizeFromLayout` удалён).
- **Крупный план 3D (29.12.2026).** `StandCamera.fillDistance` при вызове
  `StandSceneRenderer.setViewFillEnabled(true)` (движок GUI `StandRenderEngine(..., fixedViewScale=true)`
  из `StandRenderPanel`) вписывает по фактическому `aspect=w/h` 8 углов габарита, кольцо свечения
  r=200 мм на `TABLE_Y` (96 точек) и дугу полутени r=280 мм ±36° вокруг +X (13 точек) с полем 4% по
  бокам/сверху и 8% снизу под полосой кнопок; `distance=max(base·zoomFactor, sphere·1.05)`. Диск r=360 мм
  по краям обрезается (боковые точки ±90° вне кадра), перспектива изотропна, тот же `viewProj` идёт в
  ID-проход. Постерный движок создаётся с `fixedViewScale=false` и сохраняет прежнюю аспектную подгонку
  по описанной сфере (`fitDistance`; 1210×250: WB/dark 48/48 OK, White clip OK). Проверка
  `PresentationSelfTest.testStandAdaptiveFillScale` («stand: close-up fill keeps model corners, glow ring
  and half-shadow arc inside frame, disk no longer fits, isotropic») проверяет 490×466, 792×847, 490×900,
  1200×466, HiDPI×2 (980×932, 1584×1694), zoom 0,5, поля, замеры дистанций и неизменность постерной подгонки.

## 11. Темы UI + 3D (блок B, 29.12.2026)

Поток темы: `assets/themes/catalog.txt` + `<id>.properties` → `data.theme.PropertiesThemeSource`
(реализует `domain.port.ThemeSource`, отдаёт `ThemeCatalogModel` с предупреждениями) →
`ThemeController` (composition root передаёт `ThemeSource`/`ThemeRepository`) → `UiTheme`/`SceneTheme`
→ `ColorPickerFrame`/`StandSceneRenderer` (через `SetTheme`/uniforms). Слойность сохранена: домен —
`ThemeModel`/`ThemeCatalogModel`/порты/`ThemeException` без Swing/IO/FlatLaf; данные —
`PropertiesThemeSource` и `PreferencesThemeRepository` без presentation; presentation —
`ThemeController`, `UiTheme`, `SceneTheme`, `ThemeAware`/`ThemeRefresh` и компоненты без `data.*`.

- **Валидация и загрузка.** `PropertiesThemeSource` читает UTF-8 `Properties.load(Reader)`,
  проверяет id (`[a-z0-9_-]+`), отсутствие обязательных ключей (`@baseTheme`, стандартные ключи,
  `MacStudio.*Color`, `MacStudio.render.*`), формат render-тройки (3 конечных неотрицательных числа);
  битый/отсутствующий файл, дубликат или плохой ключ → предупреждение и пропуск темы без падения;
  недоступный каталог → пустой каталог + предупреждение. `@themeName` даёт displayName (fallback id).
- **`ThemeController`** — только EDT для применения UI; API `themes()`, `currentTheme()`,
  `currentSceneTheme()`, `warnings()`, `addListener`/`removeListener`, `switchTheme(id)`,
  `applyStartup(requestedId)`, `resolvePosterTheme(requestedId)`. Старт: валидный `--theme` →
  сохранённый Preferences → `wildberries` → первая валидная тема → встроенный fallback; сохраняет
  только успешный явный выбор; слушатели на старте не уведомляются. Неизвестный id/битая тема →
  `false`, текущая тема и Preferences целы, LAF откатывается (`restoreUi`), слушатели уведомляются
  для восстановления дерева. Ошибки `UiTheme.apply` после частичной установки LAF откатываются
  повторным применением прежней темы/fallback. Контроллер не пишет в stdout/stderr, предупреждения
  отдаёт вызывающему; `resolvePosterTheme` работает без Swing и Preferences (ошибки → warning + WB).
- **`UiTheme`** — без mutable static: геттеры `bgDeep()…onAccent()` читают
  `UIManager.getColor("MacStudio.<name>Color")` с неизменяемыми WB-константами; `hex()`,
  `iconResource()`, `font/mono/glyphFont/alpha/awt/mix/brighten/aa` сохранены. Перед `FlatLaf.setup`
  раскрывает переменные `@...` и проверяет цвета `MacStudio.*Color` и стандартных ключей через
  `FlatLaf.parseDefaultsValue(..., Color.class)` (ошибка → `ThemeException` без лога FlatLaf в stderr).
  В `FlatPropertiesLaf` передаются только `@baseTheme`, переменные, стандартные ключи и
  `MacStudio.*Color` (не `MacStudio.render.*` и не `MacStudio.iconResource`); после setup ставятся
  нецветные дуги/инсеты/шрифты, декорации окон и `MacStudio.iconResource`. После setup обязательные
  `MacStudio.*Color` проверяются через `UIManager.getColor`; `applyFallback()` = `FlatDarkLaf.setup`
  + WB-токены/стандартные ключи/геометрия без ассетов.
- **`SceneTheme` и 3D.** `SceneTheme.parse(ThemeModel)` читает ровно 17 троек
  `MacStudio.render.*` (`Locale.ROOT`, запятая, конечные неотрицательные); `defaults()` равен
  `wildberries.properties`; `dark` совпадает со старыми render-константами. `StandShaders.SCENE_FS`
  и `COMPOSITE_FS` используют uniforms (`uMetalBase…`, `uBgInner/uBgOuter/uBgGlow`), старых цветовых
  литералов нет; `StandSceneRenderer` хранит `SceneTheme`, `setTheme`, выставляет uniforms каждый
  кадр. `StandCommand.SetTheme(SceneTheme)` обрабатывается на GL-потоке: `renderer.setTheme`,
  `dirty=true` (перерисовка в остановке и после возврата из свёрнутого состояния). Начальная тема
  передаётся `StandRenderEngine`/`StandRenderPanel`/`StandDockHost` конструктором, чтобы первый кадр
  не был тёмным. `StandRenderPanel.applyTheme(SceneTheme)` шлёт `SetTheme` и `SetUiStyle.fromUiTheme()`
  (токены `UiTheme` → ARGB через `getRGB()`), `StandDockHost.applyTheme(SceneTheme)` делегирует;
  в `ThemeAware` эти классы не входят. `StandControlsBar` — не-Component, `ThemeRefresh` его не
  посещает; `SetUiStyle` ставит `dirty` → панель перекрашивается в остановке, стартовый стиль и
  layout/docked ставятся до первого кадра.
- **Рантайм-обновление UI.** `ThemeAware.applyTheme()` реализуют компоненты с кэшированными
  цветами/HTML/тултипами/явными `setForeground/setBorder` (`HeaderPanel`, `StatusBarPanel`,
  `CardPanel`, `ColorPickerCard`, `PaletteCard`, `SelectedColorsCard`, `AssignmentCard`, `ColorSlot`,
  `BrandMark`, `AccentButton`, `RoundButton`, `PillLabel`, `TranslucentButton`
  и др.); компоненты, читающие токены только в `paintComponent`, перерисовываются автоматически.
  `ThemeRefresh.apply(root)` делает один рекурсивный проход и вызывает `applyTheme()` у
  реализующих (без static state). `ColorPickerFrame.applyThemeAndRefresh()` после применения токенов
  вызывает `SwingUtilities.updateComponentTreeUI(this)` и обновляет все owned-окна
  (`CardWindowHost.applyThemeAndRefresh`, `StandDockHost.applyThemeAndRefresh(scene)`), сбрасывает
  фоны корневых панелей на `bgDeep`, пересоздаёт иконки окна/диалогов, делает
  `ThemeRefresh.apply(rootPanel)` и `updateResponsiveLayout(true)` (пересчёт раскладки как
  `contentChanged`), затем revalidate/repaint. Frame подписывается на `ThemeController` в конструкторе
  и отписывается в `windowClosed`. `HeaderPanel` обновляет HTML-цвет бренда/подписи, `ColorSlot` —
  тултипы с `textMuted`/`slotNeutral`, `AssignmentCard` хранит последний view-model и переустанавливает
  подписи/пилюлю, `CardWindowHost` обновляет контент/иконку и сохраняет синхронизацию дубликатов.
- **Иконки (две).** Иконка окна/диалогов/шапки — `AppIconFactory.createAppIcon(size)` читает
  `UiTheme.iconResource()` (`/assets/app_icon_wb.png` и `/assets/app_icon.png` — один и тот же растровый
  мастер «вид модели сбоку» для WB и dark), при отсутствии/ошибке PNG строит новый векторный силуэт
  подставки сбоку из текущих токенов (тёмная плитка, корпус, свечение cyan/pink, знак ∞);
  `createMasterIcon(size)` явно грузит `MASTER_RESOURCE` независимо от темы; `createWindowIcons()`
  даёт набор 64/256/1024 для `setIconImages` окон и диалогов. С 01.01.2027 иконка macOS (ICNS бандла
  и Dock) — тот же вид сбоку `MASTER_RESOURCE`: `mac/tools/RenderIcon.java` по умолчанию вызывает
  `createMasterIcon(size)`, `mac/make-icon.sh` проверяет свежесть `assets/app_icon_wb.png` в jar;
  `ColorPickerApp.prepareMacDockIcon()` до инициализации AWT извлекает временный PNG мастера и ставит
  свойство `apple.awt.application.icon`, а `run_colorPicker.sh` на macOS предпочитает свежий `.app`
  (совпадающий jar), иначе `java -jar` с `-Xdock:icon`. Windows-иконка (ICO) и app-image остаются на
  отдельном прозрачном 3D-мастере со стороны угла со знаками ∞ и ∯
  `SYSTEM_MASTER_RESOURCE = "/assets/app_icon_app.png"`: `createSystemIcon(size)` и
  `scaleMaster(master,size)` (общий `renderScaled`), им пользуется `tools/RenderIconIco.java`;
  мастер рендерится постером с `--transparent` (alpha 0 вне модели).
  Цвета схемы ролей/цикла едины для дефолтного состояния, постера без `--colors` и мастеров иконок
  (`assets/default_scheme.json`; смена схемы — навык `.kilo/skills/colorpicker-default-colors`).
  `BrandMark.applyTheme()` перегенерирует кэшированный `BufferedImage` (46×46, прозрачные углы
  плитки); `ColorPickerFrame` и хосты окон/диалогов обновляют иконки вместе с темой.
- **Проверки.** `PresentationSelfTest`: `UiTheme` fallback/синтетическая тема/FlatLaf-функции/валидация/
  пиксели/HTML; `SceneTheme` parse/WB/dark/невалидные токены и uniforms шейдеров; `ThemeController`
  приоритет/отказы/откат LAF/Preferences/постер/CLI `--theme`/пустые stdout-stderr; `ThemeRefresh`
  (рекурсия, пиксели, HTML, тултипы, кнопки, одинаковая иконка WB/dark, векторный fallback); совместимость
  плашки/фолбэк-карточек/`CardWindowHost` и синхронизации после смены темы. `DataSelfTest` — каталог,
  обе темы, обязательные ключи/формат чисел, битый/отсутствующий файл, Preferences round-trip.
  Итог на момент блока B: `SELF-TEST RESULT: PASS (108/108 tests)` (22 Domain, 15 Data, 65 Presentation,
  6 ArchitectureGuard); после доработки 29.12.2026 (раздел 12) — 109/109 (66 Presentation); после Windows-доработки 29.12.2026 (раздел 13) — `PASS (113/113 tests)` (70 Presentation); после доработки иконки «вид модели сбоку» 30.12.2026 — `PASS (117/117 tests)` (23 Domain, 15 Data, 73 Presentation, 6 ArchitectureGuard); после доработки двух иконок и фабричных цветов 30.12.2026 — `PASS (120/120 tests)` (24 Domain, 16 Data, 74 Presentation, 6 ArchitectureGuard): добавлены `testDefaultColorSchemeSource`, `testDefaultColorScheme`, `testFreshDefaultsMatchIconScheme`, расширены `testAppIconIcoAsset`/`testSideViewIconMasterAndGenerators` (два мастера, прозрачность/цвета 3D-мастера, ICO попиксельно из системного мастера).
  Постеры WB и dark: `Color check: 48/48 OK`, `White clip check: OK`; прозрачный системный кадр (yaw 35/pitch 18): `Color check: 23/23 OK`.
  После этапа B (раздел 12): `SELF-TEST RESULT: PASS (129/129 tests)` (24 Domain, 16 Data, 83 Presentation, 6 ArchitectureGuard).
  После этапов C/D (раздел 13): `SELF-TEST RESULT: PASS (134/134 tests)` (24 Domain, 16 Data, 88 Presentation, 6 ArchitectureGuard).
  После исправления порядка деградации при ресайзе по ширине (раздел 14, BUG-R-01): `SELF-TEST RESULT: PASS (137/137 tests)` (24 Domain, 16 Data, 91 Presentation, 6 ArchitectureGuard).

## 12. Вертикальное сжатие, `Compressible`, оркестратор и MigLayout (этап B, 30.12.2026)

- **`Compressible`** (`presentation.view.component`) — порт сжатия вьюхи: оси HORIZONTAL/VERTICAL,
  `freeReserve`, `nextStepRelease`, `applyNextStep`/`restoreStep`/`reset` с возвратом px,
  `isDegraded`/`degradedLevel`, `unstretchedExtent(axis,crossExtent)` (порог без деградации) и
  `preferredHeightForWidth` (0 — не участвует в замере колонки). Вьюха инкапсулирует только свои
  шаги и не знает соседей, контейнер и политику; сброс по умолчанию откатывает шаги циклом.
- **Порог масштабирования 3D по ширине** (`StandCamera`): `fillBaseDistance` — дистанция кадра при
  широком аспекте (нижнее поле, 903,76 мм); `fillUnscaledAspect` — порог аспекта ≈0,947 (бинарный
  поиск по существующему `fillDistance`); `unscaledHeightForWidth(width)` — высота начала масштаба
  = ceil(width/aspect) (490→518, 792→837, 1200→1268; не константа 466); `fillScale(width,height)`
  = min(1, height/порог); `fillViewDistance = base*max(1,h/порог)`. `StandSceneRenderer.fillView`
  применяет эту формулу (кэш порога по ширине и дистанции по паре width/height), поэтому при высоте
  ≥ порога пиксельный масштаб модели постоянен, ниже порога масштабируется пропорционально высоте;
  постеры без fill остаются на `fitDistance`. `StandRenderPanel` реализует `Compressible`:
  вертикальный запас = max(0, height − unscaledHeightForWidth(width)), затем один шаг
  масштабирования (ёмкость порог−466); минимум 490×466 сохранён.
- **`HeaderPanel`** на MigLayout (`hidemode 3`, wrap строк заголовка/подзаголовка, после смены
  видимости/ограничений — revalidate на EDT): вертикальные состояния FULL=78 → NO_SUBTITLE
  (подзаголовок скрыт, высота динамическая по бренду/заголовку и полям, сейчас 66) → COLLAPSED=0
  (бренд/заголовок/подзаголовок скрыты, paint возвращается сразу, фон/линии не рисуются); шаги
  возвращают px и симметрично откатываются. Горизонтальные ступени (720 подзаголовок, 450 короткий
  заголовок, 260 только знак) задаёт политика `headerHorizontalLevel`, а применяет оркестратор;
  `doLayout` не мутирует видимость/текст. `applyTheme` сохраняет вертикальное/горизонтальное состояние.
- **Оркестратор левой колонки** `AdaptiveColumnPanel` + собственный `AdaptiveColumnLayout`
  (LayoutManager): упорядоченные дети с приоритетами осей; фиксированные дети (шапка) отдают
  preferred height текущего состояния, растягиваемый ребёнок (`standPane`, делегат `StandRenderPanel`,
  поля 10/18/8/0) получает остаток. При сжатии сначала расходуется свободный запас вьюшки
  (шапка не тронута), затем в порядке приоритета шаги фиксированных детей (подзаголовок → шапка),
  затем шаг масштабирования вьюшки; при росте шаги восстанавливаются в обратном порядке, только
  если после отката вьюшка снова не ниже порога. Состояние детерминировано по высоте/ширине
  (нет осцилляции), горизонтальные политики синхронизируют ступени по ширине контейнера;
  `preferredLayoutSize`/`minimumLayoutSize` суммируют детей и поля. Компактный центр использует тот же
  оркестратор (шапка + stretch таблиц без вертикальной деградации).
- **Политика высот.** `ColorPickerLayoutState` получает эффективную высоту шапки (clamp 0..78):
  docked минимум при COLLAPSED — `status+18+max(floorH,466)`; малые карточки 514 вместо 592,
  реальные цвета floorH=701 → 749 доминирует; компактные формулы падают на высоту шапки.
  Пороги шапки и списка — константы политики (`HEADER_FULL_HEIGHT`, `HEADER_SUBTITLE_MIN_WIDTH=720`,
  `HEADER_FULL_TITLE_MIN_WIDTH=450`, `HEADER_TITLE_MIN_WIDTH=260`, `SELECTED_HEADER_TWO_ROWS_BELOW=430`).
- **Правая колонка.** `ColorPickerCard` (шаги режимов FULL→NO_DETAILS→HEX_ONLY по обеим осям),
  `SelectedColorsCard` (горизонтальный шаг узкого заголовка <430, вертикальный шаг скрытия заголовка),
  `PaletteCard` (уменьшение колонок/скрытие заголовка), `AssignmentCard`, `FallbackButtonsPanel`
  реализуют `Compressible`. Общая `PreferredHeightStrategy` заменила дублированный layoutTree в трёх
  карточках; `ColorTablesPanel.measureHeights` вызывает протокол `preferredHeightForWidth` без
  instanceof по типам. `ColorTablesOrchestrator` синхронизирует горизонтальные ступени карточек по
  ширине таблиц, меряет высоты, решает политику и применяет видимость карточек, детали и метрики
  плашки; оконные колбэки/минимум/размер ведёт `WindowLayoutOrchestrator` (этап C, раздел 13).
  `FallbackButtonsPanel` перестроена на MigLayout с динамическими
  ограничениями ряда/столбца (`wrap 1` для столбца, фиксированные высоты строк, revalidate на EDT).
  `DockedColumnsLayout` сохранён для ширин/ячейки/встроенного поведения.
- **Зависимость и проверки.** `pom.xml`: `net.miginfocom:miglayout-swing:11.4.2` (+ `miglayout-core`
  транзитивно); fat jar содержит 40 классов `net/miginfocom/`; лицензии не добавлялись.
  `PresentationSelfTest` +9 проверок: порог масштаба 490/792/1200 и постоянство пиксельного масштаба
  в запасе, протокол на фейках, вертикальные состояния шапки и пустой paint COLLAPSED, оркестратор
  с фейковыми вьюхами (порядок, границы ±1, идемпотентность, откат без осцилляции), горизонтальные
  пороги 720/450/260 через оркестратор, политика с COLLAPSED (514/592/749), реальный порядок
  `HeaderPanel`+`StandRenderPanel`, протокол правых карточек и `ColorTablesOrchestrator`.
  Итог: Built; `--test` → PASS 129/129. GUI-смоук Windows со скриншотами в
  `%TEMP%\kilo\stageb_gui2\`; багхунт — `docs/BUGS.md`, `BUG-VC-01..05`; ручные пункты macOS —
  `tools/mac_check.md`. Остаток Stage C (декомпозиция окна на `CardWindowsHost`/
  `WindowBoundsController`) и Compose не входили в этап.

## 13. Декомпозиция главного окна, границы и окна карточек (этапы C/D, 30.12.2026)

- **Цель и результат.** God-class `ColorPickerFrame` (868 строк) разделён по ролям этапа C: окно стало
  255 строк и знает только жизненный цикл `JFrame`, корень/holder, порядок связывания хостов и
  оркестраторов, подписку на тему, оконные события и минимум окна (`WindowsResizeGuard` + декорации),
  `render`/`showStatus`/`beep`. Карточки, их режимы/видимость/метрики, окна карточек и политика границ
  вынесены из окна; frame не импортирует карточки/палитру/назначение/список и не держит их поля.
- **`WindowShell`** (`presentation.view`, Adapter/контракт окна): `getBounds/setBounds/getWidth/
  getHeight/getX/getY/getGraphicsConfiguration`; реализуется `ColorPickerFrame` (JFrame уже
  удовлетворяет контракту), позволяет тестировать хосты/оркестратор headless через фейковое окно без
  `JFrame`.
- **`WindowBoundsController`** (`presentation.controller`, чистая политика без Swing/таймеров):
  `contentBoundsOnScreen` (рабочая область + insets, центрирование по ширине, прижатие к верху),
  `restoreBoundsOnScreen` (не меньше минимума, прижатие к экрану), `screenIndex` (сохранённый экран
  или экран по умолчанию), `startupBounds` (docked/compact старт: сохранённые границы с замером
  контентного минимума по фактической ширине или полный контент по рабочей области),
  `dockedBounds` (запомненные/стартовые docked-границы или текущая позиция + полный docked-контент,
  минимум и прижатие), `compactBounds` (сжатие к компактному контенту на текущей позиции с прижатием),
  `BoundsPlan(bounds,minWindowWidth,minWindowHeight)` и функциональный `LayoutMinimum`. `SAVE_DELAY_MS=350`.
- **`WindowBoundsHost`** (`presentation.view`, тонкая координация и персистентность): выбирает стартовый
  экран по `Preferences` (`screenId`) или экран по умолчанию, записывает выбранный экран, вычисляет
  логические границы экрана (только `GraphicsConfiguration.getBounds()`, без деления на
  `getDefaultTransform()` — BUG-F-01), `Toolkit.getScreenInsets`, хранит стартовые docked-границы и
  запомненные docked-границы при отстыковке, даёт планы `planStartup/planDocked/planCompact`, ведёт
  `javax.swing.Timer` debounce 350 мс (`scheduleSave(allowed)`, `stopDebounce`, `saveNow`), сохраняет
  `WindowBounds` и `screenId` через `DockStateRepository` только при изменении экрана и при закрытии.
- **`ColorTablesHost`** (`presentation.view`, Facade/Composite правой колонки): строит
  `ColorTablesPanel` + `ColorPickerCard` + `SelectedColorsCard` + `PaletteCard` + `AssignmentCard`
  (`SHOW_ASSIGNMENT=true` здесь) + `FallbackButtonsPanel` + `ColorTablesOrchestrator`; отдаёт
  `render(vm)` (цвет/HSV, палитра, подсветка, список, назначение), `tablesHeightForWidth`,
  `preferredWidth`, `apply(...)` к оркестратору и `setButtonActive`.
- **`CardWindowsHost`** (`presentation.view`, роль `*Host`, владелец трёх диалоговых карточек): создаёт
  дубликаты карточек и три `CardWindowHost` («Цвет», «Палитра проекта», «Назначение цветов окон 1–44»,
  последний опционален), передаёт колбэки открытия наружу (`setOn*OpenChanged`), поддерживает
  `toggle*/set*Open/is*Open`, `closeRequested` через владеемый `CardWindowHost` (скрытие без dispose),
  закрытие недоступных окон `closeUnavailable(palette,assignment,details)`, синхронизацию дубликатов
  `sync(vm)`/`syncCardWindows(...)` (цвет/HSV, палитра/подсветка, назначение), `applyThemeAndRefresh`
  (дерево UI/иконки каждого окна и содержимое), `dispose` только при закрытии главного окна. Сам
  `CardWindowHost` (одно окно) и `StandDockHost` не менялись по роли.
- **`WindowLayoutOrchestrator`** (`presentation.view`, Mediator/оркестратор раскладки окна): владеет
  панелями дерева (`centerPanel`, `leftColumn`, `compactColumn`, `standPane`, `tablesPane`,
  `splitDivider`, `HeaderPanel`), строит docked/compact дерево через `AdaptiveColumnPanel` и
  `DockedColumnsLayout(this::widthsForLayout)` (три компонента: leftColumn | SplitDivider 14 px |
  tablesPane), готовит стартовые размеры (`prepareStartupLayout(Rectangle usableArea)`,
  `computeContentSizes`), хранит `dockedContentWidth/Height`, `compactContentWidth/Height`,
  `detailsRequested`, флаги `startupPhase/adjustingLayout/switchingLayout/screenFitActive`,
  `dividerLeftCellWidth` (−1 — авто), `lastLayout`, декорации. Стартовый экранный план
  (`ColorPickerLayoutState.screenFit`): при нехватке места для естественных 1634×973, но если рабочая
  область ≥1332 по ширине и ≥ компактной высоты контента (карточки с уплотнёнными отступами:
  `ColorTablesOrchestrator.setCompactSpacing(true)`, высоты 258/194/173/225, таблицы 862 вместо 925),
  включает компактные отступы и стартует contentW = min(1634, ширина экрана), contentH = компактная
  высота (1512×982 → 1512×910, окно 1512×938 в (0,44)); правые таблицы держат FULL 792, левая вьюшка
  сжимается до 670 (`effectiveSplitLeftCell`/`screenFitSplitLeftCell`). Ручная перегородка
  `SplitDivider` (14 px, E_RESIZE, линия и ручка-захват, тема UiTheme) вызывает
  `moveDividerTo(proposedLeftCell)` → `splitWidths` (клэмп ячейки 508..W−362), `updateResponsiveLayout`,
  сохраняет позицию при отпускании (`WindowBoundsHost.saveDividerLeftCellWidth` →
  `DockStateRepository.dividerLeftCellWidth`); `prepareStartupLayout` загружает её при старте.
  `ColorTablesHost.apply(..., splitLeft)` передаёт явную левую ячейку в `ColorPickerLayoutState.solve(in, leftCell)`.
  Обрабатывает оконные
  колбэки: `onFrameSizeChanged` (игнор одинакового размера, `updateResponsiveLayout(false)`, перерисовка
  шапки), `onContentRendered` (рост контента в рабочем режиме), `setVisible` через `updateResponsiveLayout(false)`,
  смена стыковки `onDockChanged` → `applyDockLayout` (дерево + `WindowBoundsHost.planDocked/planCompact`
  → минимум → `window.setBounds`), `updateResponsiveLayout(contentChanged)` (политика `ColorTablesHost.apply`,
  `CardWindowsHost.closeUnavailable`, active кнопок плашки по открытым окнам, минимум окна, рост при
  `contentChanged` и `!startupPhase`: `requiredFullContentH` для предыдущего полного режима и полной
  ширины, иначе `requiredContentH`, `rootPanel.setSize`, revalidate/repaint), обратные колбэки окон
  карточек `onDetailsWindowChanged`/`onCardWindowChanged`, сброс фонов `refreshThemeBackgrounds`.
- **Поток данных/событий.** Старт: `ColorPickerFrame` создаёт `WindowBoundsHost`, `StandDockHost`,
  `StatusBarPanel`, `CardWindowsHost`, `ColorTablesHost`, `WindowLayoutOrchestrator`;
  `prepareStartupLayout` → `WindowBoundsHost.planStartup` (экран/сохранённые границы/минимум) →
  `applyMinimumWindowSize`/`setBounds` → `finishStartup`. Отрисовка: `render(vm)` →
  `ColorTablesHost.render` → `StandDockHost.update` → `CardWindowsHost.sync` → статус →
  `WindowLayoutOrchestrator.onContentRendered`. Resize/move: `onFrameSizeChanged` +
  `boundsHost.scheduleSave(canScheduleBoundsSave())`; `persistScreenId`. Закрытие: снять слушатель темы,
  `persistScreenId`, `stopDebounce`, `resizeGuard.detach`, `saveNow`, `CardWindowsHost.dispose`,
  `StandDockHost.dispose`, `onClosed`. Тема: `updateComponentTreeUI(this)`,
  `layoutOrchestrator.refreshThemeBackgrounds`, `ThemeRefresh.apply(rootPanel)`,
  `cardWindowsHost.applyThemeAndRefresh`, `standDockHost.applyThemeAndRefresh(scene)`, иконки frame,
  `updateResponsiveLayout(true)`.
- **Паттерны/принципы.** Facade/Composite (`ColorTablesHost`, `CardWindowsHost`), Mediator/оркестратор
  (`WindowLayoutOrchestrator`), Adapter/порт окна (`WindowShell`), Strategy/чистая политика
  (`WindowBoundsController`), Observer (колбэки открытия окон карточек и темы), Dependency Injection
  через конструкторы, SRP по ролям без `*Helper/*Utils/*Manager`, один public-класс на файл; границы
  слоёв сохранены: контроллер без Swing-виджетов, presentation без data/IO-импортов.
- **BUG-F-01 и проверки.** `logicalScreenBounds` больше не делит логические `GraphicsConfiguration.
  getBounds()` на масштаб (на Windows 150% это давало экран 1707×960 вместо 2560×1440, из-за чего
  сохранённые `Y=120` прижимались к 0 и старт смещался влево). Новые headless-тесты: `CardWindowsHost`,
  `WindowBoundsController` старт/планы, `WindowBoundsHost` жизненный цикл/debounce/dock и HiDPI,
  `WindowLayoutOrchestrator` resize-диспетчеризация; итог PASS 134/134. GUI-смоук Windows: dock/undock/
  возврат, компакт 700/430, вертикальный порядок сжатия/роста, пороги 1316/886, три окна карточек,
  синхронизация/подсветка в обе стороны, WB/dark, bounds save/restore после рестарта, Alt+Tab,
  кнопки управления — скриншоты `%TEMP%\kilo\stagec_gui\`, протокол в `TESTING.md` раздел 14, багхунт
  в `docs/BUGS.md` раздел «Багхунтинг декомпозиции окна (30.12.2026)». Ручные пункты Apple Silicon —
  `tools/mac_check.md` раздел «Этап C/D (30.12.2026)». Compose не входил в этап; новых зависимостей и
  лицензий нет.

## 14. Порядок деградации при ресайзе по ширине (30.12.2026)

- **BUG-R-01.** Старое ветвление `ColorPickerLayoutState.widths` при `1332≤W<1634` держало правую колонку
  810 (таблицы 792 FULL) и сжимало левую вьюшку 792→490; при высоком кадре пиксельный масштаб модели
  пропорционален ширине вьюшки (`StandCamera.unscaledHeightForWidth`, `fillScale=min(1,h/threshold)`,
  масштаб ∝ `threshold·fillScale`), поэтому модель уменьшалась раньше деградации правых панелей в кнопки.
  Исправленная политика: `W≥1634` обе колонки растут поровну; `1172≤W<1634` левая ячейка 810/вьюшка 792
  неподвижны, правая ячейка `W−824` (810→348), таблицы `W−842` (792→330), режимы FULL→NO_DETAILS→HEX_ONLY и
  плашка ряд→столбец на 388/387 (окна 1230/1229); `870≤W<1172` правая 348/330 зафиксирована, левая
  `W−362` (810→508), вьюшка `W−380` (792→490) — масштаб модели меняется только здесь; ниже 870 минимум.
  Константы `LEFT_FULL_CELL_WIDTH=810`, `RIGHT_MIN_CELL_WIDTH=348`, `DOCKED_FULL_WIDTH=1634`,
  `DOCKED_RIGHT_ABSORB_MIN_WIDTH=1172`.
- **Вертикаль подтверждена (BUG-R-02 — гипотеза опровергнута).** Комбинированный тест и живой пробник
  показывают прежний правильный порядок: height-fallback правой колонки наступает раньше сворачивания
  шапки и масштаба модели (порог `fullH+status+18` выше порога масштаба `threshold+status+18`, так как
  `fullH > threshold` при полной ширине). Шапочная цепочка FULL→NO_SUBTITLE→COLLAPSED→масштаб сохранена.
- **Поток событий.** `WindowLayoutOrchestrator.updateResponsiveLayout` вызывает `ColorTablesHost.apply`
  (режимы/видимость/плашка правой колонки) до раскладки дерева; правая деградация применяется синхронно в
  resize-событии, левая вьюшка меняет ширину при раскладке только для `W<1172`. Обратный рост восстанавливает
  вьюшку до 792 при ещё деградированной правой колонке, затем FULL на 1634; без осцилляции.
- **Проверки.** `PresentationSelfTest` +3: `testResizeWidthOrderRegression`, `testResizeVerticalOrderCombined`,
  `testResizeOrderEventFlowOrchestrator`; обновлены старые ожидания ширин (1300/1332/1110/928 и т.п. — новые
  границы 1633/1412/1411/1230/1229/1172/1171). Итог `--test` → PASS 137/137. GUI-смоук Windows: реальный jar,
  временный `--out`, скриншоты `%TEMP%\kilo\resizeorder\r_*.png` (горизонталь 1634..870, вертикаль 1000..870,
  рост, окно палитры, dock/undock, dark); живой пробник — `probe_before.txt`/`probe_after.txt`. Багхунт —
  `docs/BUGS.md` раздел «Багхунтинг порядка деградации при ресайзе (30.12.2026)», `BUG-R-01..02`;
  ручные пункты macOS — `tools/mac_check.md`.

## 15. Ресурс параметров GL-панели и инъекция метрик (02.01.2027)

- **Модель/порт/адаптер.** `domain.model.StandControlsMetrics` — неизменяемый набор всех размерных и
  визуальных параметров GL-панели кнопок и панели визуализации (геометрия раскладки, preferred/min панели,
  HUD, стиль шейдера, альфы и `shadowArgb`) с валидацией диапазонов и `defaults()`, совпадающими с ресурсом;
  порт `domain.port.StandControlsMetricsSource` (`load()`); исключение
  `domain.exception.StandControlsMetricsException`; адаптер `data.asset.PropertiesStandControlsMetricsSource`
  читает classpath `/assets/stand_controls.properties` (UTF-8) и проверяет полноту обязательных ключей,
  целые/дробные числа и ARGB `0xAARRGGBB`.
- **Инъекция.** Composition root `ColorPickerApp` загружает метрики один раз (при ошибке — предупреждение в
  stderr и `StandControlsMetrics.defaults()` без падения GUI) и передаёт конструкторами: `CliRunner` →
  `StandPosterRunner`, `ColorPickerFrame` → `StandDockHost` → `StandRenderPanel`/`StandControlsBar` →
  `StandControlsLayoutState`, `StandRenderEngine` → `StandSceneRenderer` → `StandUiControlsRenderer`. Старые
  конструкторы без метрик делегируют `defaults()` для совместимости тестов. `StandControlsLayoutState` —
  экземплярное состояние (`orientation`/`layoutFor`/hit-test/пороги из метрик; `Layout` хранит радиус кнопки и
  `shadowMargin`), `StandRenderPanel` — размеры preferred/min и HUD из метрик, стиль —
  `StandCommand.SetUiStyle.fromUiTheme(metrics)`, `StandPosterRunner --ui-controls H|V` — раскладка/стиль из
  инжектированных метрик; `StandUiControlsRenderer` передаёт все стилевые параметры новыми uniforms в
  `UI_CONTROLS_FS` (все коэффициенты шейдера — именованные константы), диаметр иконок вычисляется из радиуса
  кнопки `uButtons[i].z`.
- **Правило.** Магические числовые литералы в новых/затронутых методах запрещены — именованные константы
  (структурные 0/1 — по возможности тоже именованные смысловые константы). Все настраиваемые размеры/стиль
  меняются правкой `assets/stand_controls.properties` без изменения кода.
- **Проверки.** `DataSelfTest.testStandControlsMetricsResource` (ресурс в classpath равен `defaults()`,
  валидация, ошибки отсутствующего/неполного/нечислового/вне диапазона/битого ARGB ресурса);
  `PresentationSelfTest.testStandControlsCustomMetrics` (кастомные метрики меняют капсулу/центры/hit-радиус/
  пороги/форс V, размеры панели, ARGB стиля, раскладку bar/host и доступны конструкторам engine/renderer/
  runner) и `testStandControlsNoMagicNumbers` (скан новых классов и формул `UI_CONTROLS_FS` без литералов).
  Итог: `./build.sh` → Built; `--test` → `SELF-TEST RESULT: PASS (157/157 tests)` (24 Domain, 17 Data,
  110 Presentation, 6 ArchitectureGuard); постеры WB/dark → `Color check: 48/48 OK`, `White clip check: OK`;
  `--ui-controls H|V` с `--no-bloom` — PNG создаются, вне `uOuter` max diff 0.


## 16. Настоящий headless для `--test` (02.01.2027)

- **Проблема (BUG-MAC-UI-13).** Тесты `--test` не выставляли `java.awt.headless=true`; `CardWindowHost`
  при первом открытии создавал немодальный `JDialog(owner=null, ...)`, центрировал и показывал его —
  на macOS поверх IDE/полноэкранного видео на доли секунды вспыхивали окна карточек.
- **Решение.** Ранний `SelfTest.enableHeadlessMode()` в `ColorPickerApp.main` (после чистого
  `CliOptions.parse` до свойств/иконки/сервисов), в `SelfTest.run()` и в ветке `--test` `CliRunner.run()`;
  в тестовом режиме пропуск apple-свойств окна и Dock-иконки; в остальных режимах поведение прежнее.
  `CardWindowHost.ensureWindow()` в headless возвращает `null`, но сохраняет `windowInitialized=true`.
- **Проверки.** `PresentationSelfTest.testCardWindowHost`/`testCardWindowsHostExtraction` проверяют
  `GraphicsEnvironment.isHeadless()==true`, инициализацию хоста и `Window.getWindows().length==0`;
  `testHeadlessModeNoWindows` — ноль окон после всех тестов и при открытии трёх окон карточек.
  Итог: `./build.sh` → Built; `--test` → `SELF-TEST RESULT: PASS (158/158 tests)` (24 Domain, 17 Data,
  111 Presentation, 6 ArchitectureGuard), код 0; постер WB — `Color check: 48/48 OK`.
