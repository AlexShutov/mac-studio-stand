# ARCHITECTURE.md — слоистая архитектура Java Swing приложения

Каркас извлечён из референса `RGiskard7/jylos` (JavaFX, слои `ui → service → data.dao`,
порты `data.dao.interfaces`, guard-тесты зависимостей, ручная сборка зависимостей)
и адаптирован под наше приложение: **Java 17 + Swing/Java2D + FlatLaf, сборка `build.bat`,
самописный `SelfTest` без Maven/Gradle**. Доменных правил конкретного приложения здесь нет —
только структура, направления зависимостей и контракты слоёв.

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
| `domain.model` / `domain.service` / `domain.port` / `domain.exception` | только JDK (коллекции, время, математика) | Swing/AWT/FlatLaf, `java.nio.file`, `java.io`, `data.*`, `presentation.*` |
| `data.*` | `domain.*`, JDK I/O, внутренние классы `data.*` | `presentation.*`, Swing/AWT/FlatLaf |
| `presentation.*` | `domain.*`, классы `presentation.*`, Swing/AWT/FlatLaf | `data.*` |
| Корневой `*App` | все слои (единственное место создания конкретных адаптеров) | — |
| `testing.*` | все слои (только тесты) | — |

Правило проверяется guard-тестом, сканирующим исходники по импортам
(`templates/tests/ArchitectureGuard.java`). Нарушение лечится переносом зависимости
за порт, а не ослаблением теста.

## 2. Целевая структура пакетов

Корневой пакет приложения — `ru.macstudio.colorpicker`. Точка входа остаётся в корне
(чтобы не менять `Main-Class` в манифесте fat-jar).

```
src/ru/macstudio/colorpicker/
  ColorPickerApp.java                    # main + composition root (ручная сборка зависимостей)
  app/
    CliOptions.java                      # разбор аргументов (--out, --test, --example, --help)
    CliRunner.java                       # выполнение CLI-режимов без Swing
  domain/
    model/                               # неизменяемые значения и агрегаты состояния
      AppColor.java
      Palette.java, PaletteGroup.java
      ColorState.java                    # агрегат: текущий цвет + упорядоченный список цикла + активная позиция
      Assignment.java                    # нумерация и правила циклического назначения
      HsvColor.java                      # HSV-значение и чистая конвертация HSV <-> RGB
    service/                             # use-case'ы и политики (без Swing и файлов)
      PaletteService.java                # поиск/распознавание цветов палитры через порт
      AssignmentService.java             # расчёт назначения по агрегату состояния
      ColorSelectionService.java         # сценарии изменения состояния (выбрать/добавить/удалить/переместить/очистить/сохранить через порт)
    port/                                # интерфейсы-порты (dependency inversion)
      ColorStateRepository.java          # загрузка/сохранение состояния выбора
      PaletteSource.java                 # источник данных палитры (встроенный набор/файл)
    exception/
      StorageException.java              # unchecked-ошибка хранилища для порта
  data/
    json/
      Json.java                          # миниатюрный JSON-сериализатор/парсер
      ColorJsonMapper.java               # домен -> документ JSON и обратно (схема формата)
      JsonColorStateRepository.java      # реализация ColorStateRepository (файл, UTF-8, атомарная запись/чтение)
    palette/
      BuiltInPaletteSource.java          # реализация PaletteSource: встроенные данные палитры
    storage/
      OutputPathResolver.java            # выбор пути сохранения (аргумент/переменная среды/рабочая папка)
  presentation/
    controller/
      ColorPickerController.java         # действия пользователя -> сервисы домена -> обновление view-model
      ColorPickerViewModel.java          # неизменяемый снимок состояния для отрисовки
      StatusMessage.java                 # текст статуса + уровень (info/ok/warn)
    view/
      ColorPickerView.java               # узкий интерфейс отрисовки (порт для контроллера; реализует Frame)
      ColorPickerFrame.java              # тонкое окно: собирает панели, реализует ColorPickerView, горячие клавиши, закрытие
      HeaderPanel.java
      MainColorCard.java
      SelectedColorsCard.java
      PaletteCard.java
      AssignmentCard.java
      StatusBarPanel.java
    view/component/
      ColorPickerPanel.java              # SV-канвас + полоса Hue (только отрисовка/ввод, без бизнес-правил)
      CardPanel.java, AccentButton.java, RoundButton.java, GradientSlider.java, PillLabel.java
      CornerLabel.java, WindowTile.java, SwatchBox.java, IndexBadge.java, SelectedRow.java
      MainSwatch.java, BigSwatch.java, SelectedSwatch.java, PaletteRow.java, GroupHeader.java
      WrapLayout.java
      PaintUtils.java                    # rr(), paintSwatch(), truncateDraw()
    theme/
      UiTheme.java                       # FlatLaf Dark + палитра темы, шрифты, конвертация домен-цвета в Color
  testing/
    SelfTest.java                        # агрегатор проверок (--test), код возврата 0/1
    DomainSelfTest.java
    DataSelfTest.java
    PresentationSelfTest.java
    ArchitectureGuard.java               # проверка запретов импортов по исходникам
```

## 3. Порты и адаптеры (dependency inversion)

Порт объявляется в `domain.port` и описывает **потребность домена**, а не технологию.
Адаптер реализует порт в `data` и подставляется в composition root.

### 3.1 `ColorStateRepository` (порт сохранения состояния)

```java
package ru.macstudio.colorpicker.domain.port;

import java.util.Optional;
import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.ColorState;

public interface ColorStateRepository {
    /** Пустое значение — файла ещё нет; ошибка формата/чтения — StorageException. */
    Optional<ColorState> load() throws StorageException;

    /** Сохраняет состояние целиком (перезапись). Ошибка записи — StorageException. */
    void save(ColorState state) throws StorageException;

    /** Человекочитаемое описание места сохранения для статуса/диалога (без java.nio.Path в домене). */
    String locationDescription();
}
```

Адаптер `JsonColorStateRepository`:
- создаётся с готовым путём (путь выбирает `data.storage.OutputPathResolver` или CLI);
- сам читает/пишет UTF-8 файл и создаёт родительские каталоги;
- преобразование домен ↔ JSON-документ делает `ColorJsonMapper` (схема/версия/поля — в data);
- пустой/отсутствующий файл → `Optional.empty()`; битый JSON → `StorageException`
  (домен/UI решают, использовать ли значение по умолчанию);
- никаких Swing-типов и никаких ссылок на presentation.

### 3.2 `PaletteSource` (порт источника палитры)

```java
package ru.macstudio.colorpicker.domain.port;

import java.util.List;
import ru.macstudio.colorpicker.domain.model.PaletteColor;

public interface PaletteSource {
    List<PaletteColor> entries();   // порядок и группы задаёт адаптер данных
}
```

`PaletteColor` — простой неизменяемый доменный факт (код, название, RGB, группа).
Адаптер `BuiltInPaletteSource` хранит встроенный набор; при необходимости позже можно
добавить `JsonPaletteSource` без изменения домена. `PaletteService` строит из порта
неизменяемый `Palette` и даёт операции распознавания/поиска по RGB/HEX.

### 3.3 Контракт ошибок

- Ошибки данных и домена — unchecked (`StorageException extends RuntimeException`),
  с сообщением и причиной (`cause`), если она есть.
- Чтение «чего-то нет» — не ошибка: `Optional.empty()` / пустой список.
- Запись либо выполняется, либо бросает исключение (никогда не «молча пропускается»).
- Presentation ловит исключение на границе действия (сохранение) и показывает
  статус/диалог; внутренние слои не знают о диалогах.

## 4. Use-case'ы и агрегат состояния

- **Агрегат** (`domain.model.ColorState`) хранит текущий цвет, упорядоченный список
  цветов цикла и активную позицию; его методы поддерживают инварианты (уникальность
  при добавлении, замена по индексу с разрешёнными дублями, перемещение, очистка,
  правило активной позиции при загрузке/удалении).
- **Сервис/use-case** (`domain.service.*`) содержит сценарии, которые раньше жили
  в окне: «изменить текущий цвет (и активный свотч)», «добавить текущий в список»,
  «переместить», «удалить», «очистить», «снять выделение», «сохранить».
  Возвращает результат операции (например, `AddResult(added, duplicateIndex)` или
  обновлённый view-model), а не строки интерфейса.
- **Политики** (`AssignmentService`, `PaletteService`) — чистые функции без состояния
  файлов и UI; их легко тестировать headless.
- Конвертация цветов (HSV ↔ RGB, яркость, HEX) — чистая математика в `domain.model`
  (`AppColor`, `HsvColor`); UI-компоненты только вызывают её.
- Форматирование текстов интерфейса (склонения, статусы) — в presentation или в
  контроллере; домен возвращает данные/коды, а не готовые фразы.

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
  тестируется headless): принимает действия (`setColor`, `setHex`, `setRgb`, `setHsv`,
  `selectSwatch`, `addCurrent`, `moveSwatch`, `removeSwatch`, `clearList`,
  `deselect`, `save`, `onClose`), вызывает доменные сервисы, формирует
  `ColorPickerViewModel` и `StatusMessage`, планирует автосохранение через
  небольшой интерфейс планировщика/таймера (реализация — Swing `Timer` в окне или
  контроллере через абстракцию).
- **`ColorPickerViewModel`** — неизменяемый снимок: текущий цвет, список цветов,
  активный индекс, признак резервного режима, длина цикла, назначение по окнам,
  текст/уровень статуса, путь сохранения. Окно только отрисовывает снимок.
- **`ColorPickerView`** — узкий интерфейс (`render`, `showStatus`, `showError`,
  `enableModifyControls`, …), реализуемый `ColorPickerFrame`; контроллер не знает
  о `JFrame`/`JTextField`.
- **Окно (`ColorPickerFrame`)** собирает панели-карточки, подписывает виджеты на
  команды контроллера, ставит горячие клавиши, обрабатывает закрытие окна
  (flush сохранения) и ничего не знает о JSON/путях/формате файла.
- **Компоненты** (`presentation.view.component`) — переиспользуемые визуальные
  элементы; один класс на файл; доменные типы используют только как входные данные
  для отрисовки. `UiTheme.awt(Color)` — единственное место конвертации домен-цвета
  в `java.awt.Color`.
- **Тема/шрифты** (`UiTheme`) — только presentation; FlatLaf подключается здесь.

## 6. Composition root и ручная сборка зависимостей

Никаких DI-фреймворков и синглтонов. Корневой `ColorPickerApp` делает всё явно:

```java
// 1. Конфигурация/путь
Path target = OutputPathResolver.resolve(cli.out());
// 2. Адаптеры данных
Palette palette = new BuiltInPaletteSource().load();          // через PaletteService/PaletteSource
ColorStateRepository repository = new JsonColorStateRepository(target);
// 3. Доменные сервисы
PaletteService paletteService = new PaletteService(paletteSource);
ColorSelectionService selection = new ColorSelectionService(repository, paletteService);
// 4. Presentation
ColorPickerController controller = new ColorPickerController(selection, initialLoadResult);
SwingUtilities.invokeLater(() -> new ColorPickerFrame(controller).setVisible(true));
```

- Конкретные классы `data.*` упоминаются только в `ColorPickerApp` (и в тестах).
- CLI-режимы (`--test`, `--example`, `--help`) обрабатываются в `app.CliRunner`
  до создания Swing-окна; `--example` использует те же доменные сервисы/репозиторий,
  а не отдельную копию логики.
- Планировщик автосохранения и таймеры — зависимость presentation, передаваемая
  явно (интерфейс + Swing-реализация), чтобы контроллер тестировался без EDT.

## 7. Сборка и тесты без Maven/Gradle

- `build.bat` компилирует `src/**/*.java` с `--release 17 -encoding UTF-8`
  и `-cp lib/flatlaf-3.8.jar`, упаковывает fat-jar. Новые пакеты подхватываются
  автоматически; `Main-Class` остаётся `ru.macstudio.colorpicker.ColorPickerApp`.
- Самописный `SelfTest` — единственный тестовый раннер (без JUnit). Он делится на
  слоистые наборы и запускается через `--test` с кодом возврата 0/1.
- Guard-тест архитектуры читает исходники и проверяет запреты импортов; это
  единственный допустимый тест «по тексту исходников».
- Подробно — в [`TESTING.md`](TESTING.md) и [`BUILD.md`](BUILD.md).

## 8. Как разбирать god-классы (рецепт)

1. Выпишите поля и методы класса и сгруппируйте по ответственностям:
   отрисовка/конструирование виджетов; обработка событий; правила состояния;
   ввод-вывод/формат; оформление (цвета/шрифты).
2. Правила состояния → методы агрегата/сервиса домена (без Swing).
3. Формат/файлы → адаптер данных за портом.
4. Обработка действий → контроллер (без Swing-виджетов) + неизменяемый view-model.
5. Конструирование виджетов → отдельные классы view/панели/компоненты.
6. Оформление → `UiTheme`/`PaintUtils`.
7. После каждого шага: сборка + `--test` + ручная проверка GUI; поведение и внешний
   вид не меняются (рефакторинг без изменения функциональности).

## 9. Антипаттерны (запрещено)

- Домен, импортирующий Swing/AWT/FlatLaf/файлы/JSON.
- Presentation, импортирующий `data.*` или читающий файлы/JSON напрямую.
- Статические сервисы/репозитории, синглтоны, глобальные `EventBus.getInstance()`.
- God-классы: окно, знающее формат файла; «компоненты», знающие бизнес-правила;
  контроллер, строящий Swing-иерархию.
- Возврат `null`/`false` как «молчаливой» ошибки записи.
- Тесты, зависящие от реального пользовательского файла/рабочей папки.
- Новые зависимости и смена сборки без проверки `build.bat`, `--test` и запуска GUI.
