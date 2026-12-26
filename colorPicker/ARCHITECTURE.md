# ARCHITECTURE.md — слоистая архитектура Color Picker

Каркас извлечён из референса `RGiskard7/jylos` (MIT, JavaFX, слои `ui → service → data.dao`,
порты `data.dao.interfaces`, guard-тесты зависимостей, ручная сборка зависимостей) и адаптирован
под наше приложение: **Java 17 + Swing/Java2D + FlatLaf, сборка `build.bat`/`build.sh`,
самописный `SelfTest` без Maven/Gradle**. Исследование и план P0–P5:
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
  ColorPickerApp.java                    # main + composition root (ручная сборка зависимостей)
  app/
    CliOptions.java                      # разбор аргументов (--out, --test/--selftest, --example, --help)
    CliRunner.java                       # выполнение CLI-режимов без Swing
  domain/
    package-info.java
    model/
      AppColor.java                      # неизменяемый RGB-цвет (+ код/имя палитры), HEX, яркость
      PaletteColor.java                  # запись палитры: группа, код, название, RGB
      PaletteGroup.java                  # группа палитры: код и цвета
      Palette.java                       # неизменяемый каталог палитры (группы, all, findByRgb)
      ColorState.java                    # агрегат: main + selected + выделение (NONE/MAIN/SMALL/NEW) + pending-цвет нового слота
      SwatchSelection.java               # правила взаимоисключающего выделения свотчей (включая NEW/pending)
      Assignment.java                    # нумерация 44 окон и циклическое назначение
      HsvColor.java                      # HSV-значение и чистая конвертация HSV <-> RGB
      HslColor.java                      # чистая HSL↔RGB и HSL↔HSV-математика hex-сетки (без Swing/IO)
    service/
      PaletteService.java                # распознавание RGB/HEX с учётом палитры (через порт)
      AssignmentService.java             # расчёт назначения по состоянию (делегат Assignment)
      ColorSelectionService.java         # use-case'ы состояния: загрузка/выбор/копирование/добавление/перемещение/удаление/очистка/сохранение + begin/clear/commit pending
    port/
      ColorStateRepository.java          # загрузка/сохранение состояния
      PaletteSource.java                 # источник данных палитры
    exception/
      StorageException.java              # unchecked-ошибка хранилища
  data/
    package-info.java
    json/
      Json.java                          # миниатюрный JSON-сериализатор/парсер
      ColorJsonMapper.java               # домен -> документ JSON и обратно (схема формата)
      JsonColorStateRepository.java      # реализация ColorStateRepository (файл, UTF-8)
    palette/
      BuiltInPaletteSource.java         # реализация PaletteSource: встроенные 24 цвета 4 тем
                                        # (Киберпанк 2077, Wildberries, Лазурные оттенки, Весенние свежие)
    storage/
      OutputPathResolver.java            # путь сохранения (COLOR_PICKER_OUT/--out/папка/файл/user.dir)
  presentation/
    package-info.java
    controller/
      ColorPickerController.java         # действия пользователя -> сервисы -> view-model/статус (без Swing)
      ColorPickerViewModel.java          # неизменяемый снимок состояния для отрисовки
      StatusMessage.java                 # текст статуса + уровень (INFO/OK/WARN)
      ColorInputParser.java              # разбор/зажим HEX, RGB, HSV полей
      RussianPlural.java                 # склонение «цвет/цвета/цветов»
    view/
      ColorPickerView.java               # узкий интерфейс отрисовки (порт окна для контроллера)
      ColorPickerFrame.java              # тонкое окно: собирает панели, реализует ColorPickerView, EDT
      HeaderPanel.java                   # шапка с градиентом и логотипом
      BrandMark.java                     # логотип-знак
      ColorPickerCard.java               # карточка «Цвет»: WEST HexagonalColorPicker, CENTER компактный ColorPickerPanel, EAST поля HEX/RGB/HSV/превью; оба пикера через контракт ColorPicker
      SelectedColorsCard.java            # карточка «Список выбранных цветов»: основной ColorSlot + ColorSequence + pending-split пустой слот
      PaletteCard.java                   # узкая полоса палитры проекта (3 колонки, скролл), реализует ColorPicker
      PaletteStrip.java                  # Scrollable-полоса фиксированной сетки палитры
      AssignmentCard.java                # карточка назначения окон 1–44 (4×11 плиток)
      StatusBarPanel.java                # нижняя строка статуса и цикла
    view/component/
      PaintUtils.java                    # rr(), paintSwatch(), truncateDraw(), paintSelectionOutline()
      CardPanel.java, AccentButton.java, RoundButton.java, MainSwatch.java, PaletteSwatch.java
      ColorSlot.java                     # единый слот MAIN/SECONDARY/EMPTY: отрисовка + выбор (ЛКМ/клавиши/ПКМ); EMPTY idle/pending-split, hit-test половин
      ColorSequence.java                 # контейнер второстепенных ColorSlot, пустой слот всегда последний; wrap-grid по строкам
      PillLabel.java, CornerLabel.java, WindowTile.java
      ColorPicker.java                   # публичный интерфейс вью-пикера: component/showColor/Listener/selectedColor/selectedHsv
      HexagonalColorPicker.java          # honeycomb-пикер 300×204: 61 цветная ячейка (HSL), hue 24, серый ряд 6, превью/ICE-маркеры
      ColorPickerPanel.java              # Photoshop-style пикер: минимум 230×166, растягивается по ширине,
                                         # высота постоянна 166 (SV 200×150 растёт по ширине, Hue 22×150), реализует ColorPicker
    theme/
      UiTheme.java                       # FlatLaf Dark + цвета/шрифты темы, awt(AppColor)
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
неизменяемый `Palette` и даёт операции `resolve(r,g,b)`, `findByRgb`, `fromHex`.

### 3.3 Контракт ошибок

- Ошибки домена/данных — unchecked (`StorageException extends RuntimeException`) с сообщением и причиной.
- «Чего-то нет» — не ошибка (`Optional.empty()`, пустой список).
- Запись либо выполняется, либо бросает исключение (никогда не «молча пропускается»).
- Presentation ловит исключение на границе действия (сохранение) и показывает статус; внутренние
  слои не знают о диалогах/статусной строке.

## 4. Use-case'ы и агрегат состояния

- **Агрегат** `domain.model.ColorState` хранит текущий цвет (`mainColor`), упорядоченный список
  цветов цикла, выделение (`SwatchSelection`: `NONE`/`MAIN`/`SMALL`/`NEW`) и временный
  pending-цвет нового пустого слота (не сериализуется). Инварианты:
  дубли при обычном добавлении отклоняются, `setSelected(index, color)` — низкоуровневая замена с
  разрешёнными дублями, перемещение меняет порядок и ведёт выделение за элементом, удаление
  выделенного сбрасывает выделение (без авто-выделения соседа), очистка сбрасывает маленькое
  выделение и сохраняет основное, правка `mainColor` не меняет ни список, ни выделение.
  По умолчанию и при загрузке выделение — `NONE`. `beginNewSlot()` выбирает `NEW` и берёт начальный
  pending-цвет от предыдущего элемента последовательности (последний выбранный цвет, иначе основной);
  правка pending меняет только его; `commitPending()` добавляет pending-цвет в конец списка с
  разрешёнными дубликатами и выделяет последний слот (`SMALL`); `clearPending()` сбрасывает `NEW`
  в `NONE`. Выделение `MAIN`/`SMALL`/`NEW` взаимоисключающее; `selectMain`, `selectSmall`,
  добавление/перемещение/удаление/очистка и замена списка сбрасывают pending; клик по палитре —
обычный ColorPicker: меняет выбранный слот (включая pending-цвет), не сбрасывая выделение.
- **Сервисы домена** (`domain.service.*`) содержат сценарии, которые раньше жили в окне:
  `PaletteService` (распознавание цветов палитры), `AssignmentService` (назначение по окнам),
  `ColorSelectionService` (`loadOrDefault`, `copyPalettePreset`, `selectMain`, `selectSmall`,
  `editSelectedSlot`, `beginNewSlot`, `clearPendingSlot`, `commitPendingSlot`, `addCurrentToSelected`,
  `moveSelected`, `removeSelected`, `clearSelected`, `save`). `SlotEdit` различает цель правки
  `MAIN`/`SELECTED`/`PENDING` (`slotIndex` −1/≥0/−2); правка pending идёт через тот же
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
  (`onPaletteSwatchClicked`, `onBigSwatchClicked`, `onSelectedSwatchClicked`,
  `onEmptySlotSelected`, `onEmptySlotRightClicked`, `onEmptySlotCommitted`,
  `onPickerColorChanged`, `onHexSubmitted`, `onRgbSubmitted`, `onHsvSubmitted`,
  `onAddCurrentClicked`, `onMoveSwatch`, `onRemoveSwatch`, `onClearClicked`), вызывает доменные
  сервисы, формирует неизменяемый `ColorPickerViewModel` и `StatusMessage`. Немедленное
  сохранение выполняется синхронно в контроллере после каждого изменяющего действия
  (`persistNow`); правка pending-нового цвета файл не пишет, коммит pending сохраняет сразу;
  таймеров и отложенного автосохранения нет. Тексты статусов — здесь же.
- **`ColorPickerViewModel`** — неизменяемый снимок: основной цвет (`mainColor`), редактируемый
  цвет выбранного слота (`editedColor`), список цветов, вид и индекс выделения (`NONE`/`MAIN`/
  `SMALL`/`NEW`), признак `newSlotSelected` и `pendingColor` (только для `NEW`), признак резервного
  режима, длина цикла, назначение по 44 окнам, пресеты палитры, описание пути сохранения,
  доступность кнопки очистки. Оба пикера и поля показывают `editedColor` и один и тот же `hsv`,
  а правка меняет только выбранный слот через `ColorSelectionService.editSelectedSlot`.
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
  кнопка 196×40 постоянны. Минимум окна: после `pack()` берутся реальные декорации
  (`getWidth()-root.getWidth()`, `getHeight()-root.getHeight()` → 14×38); минимальная ширина
  контента = максимум preferred-ширины `center`/`header` (1076); корень раскладывается на этой
  ширине (`root.validate()`) и берётся его preferred-высота (832); итог **1090×870**
  (`setMinimumSize` ставится ДО показа окна). Высота не берётся из `pack()` (до раскладки
  перенос строк завышает её), ширина не зависит от длины текста статуса. После показа и при
  изменениях минимум поддерживают `ComponentListener`/`render` (высота растёт при переносе
  списка цветов на большее число строк); меньше окно не сжимается (карточка «Цвет» минимум
  820×282). По вертикали карточки не растягиваются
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
  одного слота (`MAIN` 96×66, `SECONDARY` 64×44, `EMPTY` 64×44): пустой слот в покое — только
  обводка и полупрозрачный серый фон, в pending-состоянии (`NEW`) делится вертикально (левая
  половина `x < width/2` окрашена pending-цветом, правая `x >= width/2` серая, ICE-обводка
  2.4 px), ЛКМ/Enter/Space выбирают/коммитят, правая половина/Esc отменяют. `ColorSequence` —
  контейнер второстепенных вьюшек `ColorSlot` с wrap-grid по строкам и пустым слотом строго
  последним в последней ячейке; pending-split раскладку не меняет. `HexagonalColorPicker` —
  honeycomb-пикер (61 цветная ячейка HSL текущего оттенка, hue-полоса 24 гексагональных ячеек,
  серый ряд 6, превью, ICE-маркеры, клик/драг). `ColorPickerPanel` — компактный прямоугольный
  пикер (SV 200×150 + Hue 22×150). `SelectedColorsCard` только передаёт контроллеру действия и
  показывает снимок. `PaintUtils` — общие примитивы рисования (скруглённый прямоугольник, свотч,
  обводка выделения ICE, обрезка текста).
- **Тема** `UiTheme` — только presentation: FlatLaf Dark, цвета/шрифты, `awt(AppColor)`.

## 6. Composition root и ручная сборка зависимостей

Никаких DI-фреймворков и синглтонов. `ColorPickerApp.main` делает всё явно:

```java
CliOptions options = CliOptions.parse(args);
ColorPickerApp  // app.CliRunner обрабатывает --help/--test/--example до Swing
Path target = OutputPathResolver.resolve(options.out());
PaletteService paletteService = new PaletteService(new BuiltInPaletteSource());
ColorStateRepository repository = new JsonColorStateRepository(target, paletteService);
ColorSelectionService selection = new ColorSelectionService(repository, paletteService);
ColorSelectionService.LoadResult load = selection.loadOrDefault();
ColorPickerController controller = new ColorPickerController(selection, paletteService, load);
SwingUtilities.invokeLater(() -> {
    ColorPickerFrame frame = new ColorPickerFrame(controller);
    controller.attachView(frame);
    frame.setVisible(true);
});
```

- Конкретные классы `data.*` упоминаются только в `ColorPickerApp`, `app.CliRunner` (режим
  `--example`) и тестах.
- CLI-режимы (`--test`, `--example`, `--help`) обрабатываются в `app.CliRunner` до создания
  Swing-окна; `--example` использует те же доменные сервисы/репозиторий, а не отдельную логику.
- Назначение окон 1–44 видимо: карточка `AssignmentCard` строится и обновляется из view-model
  в компоновке окна (`SHOW_ASSIGNMENT=true` в `ColorPickerFrame`).
- Выбранный слот — это цель правки пикеров/полей: `NONE`/`MAIN` → основной цвет (`mainColor`);
  `SMALL` → только элемент `selectedColors[index]`; `NEW` → временный pending-цвет (не пишется в
  файл до коммита). Пустой последний `ColorSlot` в покое вызывает `onEmptySlotSelected` →
  `ColorSelectionService.beginNewSlot` (выбрать `NEW`, pending от предыдущего элемента или
  основного, без сохранения); левая половина/Enter/Space → `onEmptySlotCommitted` →
  `commitPendingSlot` (добавить в конец списка с разрешёнными дубликатами, выделить новый слот
  `SMALL`, сохранить немедленно); правая половина/Esc → `onEmptySlotRightClicked` →
  `clearPendingSlot` (`NONE`, основной цвет, без сохранения).

## 7. Сборка и тесты без Maven/Gradle

- `build.bat`/`build.sh` компилируют `src/**/*.java` с `--release 17 -encoding UTF-8`
  и `-cp lib/flatlaf-3.8.jar`, упаковывают fat-jar с `Main-Class: ru.macstudio.colorpicker.ColorPickerApp`.
  Новые пакеты подхватываются автоматически.
- Самописный `SelfTest` — единственный тестовый раннер (без JUnit): слоистые наборы
  `DomainSelfTest`, `DataSelfTest`, `PresentationSelfTest`, `ArchitectureGuard` и агрегатор
  `SelfTest`, запуск `--test` с кодом возврата 0/1.
- Guard-тест архитектуры читает исходники и проверяет запреты импортов/структуры; это
  единственный допустимый тест «по тексту исходников».
- Подробно — в [`TESTING.md`](TESTING.md) и [`BUILD.md`](BUILD.md).

## 8. Антипаттерны (запрещено)

- Домен, импортирующий Swing/AWT/FlatLaf/файлы/JSON.
- Presentation, импортирующий `data.*` или читающий файлы/JSON напрямую.
- Статические сервисы/репозитории, синглтоны, глобальные `EventBus.getInstance()`.
- God-классы: окно, знающее формат файла; «компоненты», знающие бизнес-правила;
  контроллер, строящий Swing-иерархию; сборник `UiComponents` с десятками вложенных классов.
- Возврат `null`/`false` как «молчаливой» ошибки записи.
- Тесты, зависящие от реального пользовательского файла/рабочей папки.
- Новые зависимости и смена сборки без проверки `build.bat`, `--test` и запуска GUI.
