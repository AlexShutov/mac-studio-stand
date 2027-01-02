# TESTING.md — самопроверки без JUnit (SelfTest)

Тестового фреймворка (JUnit) нет, и Maven тесты не запускает: тесты — обычные Java-классы
в пакете `ru.macstudio.colorpicker.testing`, запускаемые через `--test` из собранного jar (код
возврата 0 — PASS, 1 — FAIL). Сборка идёт через Maven Wrapper + `maven-shade-plugin` (`build.sh`/
`build.bat` → `pom.xml`). Правила перенесены из референса `jylos` и адаптированы под самописный раннер.

## 1. Протокол «красный → зелёный»

- **Новое поведение.** Сначала напишите проверку, убедитесь, что она падает по
  правильной причине (нет реализации / правило не выполнено), затем реализуйте
  минимум для прохождения.
- **Существующее поведение (характеризация перед рефакторингом).** Проверка должна
  быть зелёной сразу (описывает текущее поведение). Затем временно сломайте
  правило в коде и убедитесь, что проверка краснеет с ожидаемым сообщением;
  восстановите код и убедитесь в зелёном. Без наблюдённого «красного» тест
  не доказывает защиту поведения.
- В отчёте о характеризации укажите, что именно ломали и какое сообщение получили.

## 2. Что проверять

- Проверяйте **наблюдаемый результат**: возвращённое значение, итоговое состояние
  агрегата, содержимое файла на диске после повторного чтения.
- Проверяйте границы с двух сторон: не только «меньше N», но и «не пусто/ровно
  столько»; продумывайте вырожденные случаи (0, пустой список, `null`, дубли).
- Для сохранения/загрузки: запись во временный каталог (`Files.createTempDirectory`),
  проверка round-trip и загрузки старого формата, отсутствие зависимости от реального
  файла приложения.
- Для ошибок: битый JSON/недоступный путь → ожидаемое исключение/статус, а не
  молчаливый пропуск.
- Чистые вычисления и преобразования: точные опорные значения на границах,
  обратимость с допуском, вырожденные случаи (нули, пустые значения, крайние диапазоны).

## 3. Виды проверок и наборы

| Набор | Что покрывает | Особенности |
|-------|---------------|-------------|
| `DomainSelfTest` | палитра/цвета/HEX/яркость, 5 ролей `MainColorRole` (порядок, коды, названия, глифы, `fromCode`), `ColorState` с 5 независимыми основными цветами по ролям (`EnumMap`, `getMainColors` неизменяем, конструктор карты/добор ролей, активная роль по умолчанию `BACKLIGHT`, запоминание последней выбранной роли в `SMALL`/`NEW`/`NONE`, резерв назначения 44 окон всегда `BACKLIGHT`), role-aware `SwatchSelection` (`MAIN(role)`), `ColorState` и pending (начальный цвет от последнего selected или цвета активной роли при пустом списке, правка только pending, коммит с разрешёнными дубликатами, сброс при всех действиях), `HslColor`, назначение 44 окон, HSV↔RGB, `PaletteService`, `AssignmentService`, сценарии `ColorSelectionService` с фейковым репозиторием (`selectMain(role)`, `setMainColor(role,...)`, `SlotEdit` targets `MAIN+mainRole`/`SELECTED`/`PENDING`, правка active-роли меняет только её, `addCurrent` добавляет цвет активной роли, pending при пустом списке от активной роли, pending-edit без записи, дубликаты при коммите), `SpaceMouseSample` (неизменяемость, зажим осей [−1,1], нечисловое→0, маска кнопок 2 бита) | без файлов, Swing и таймеров |
| `DataSelfTest` | JSON-формат и `ColorJsonMapper`: `main_colors` из 5 ролей в порядке с ролью/названием/глифом/цветом, зеркало `main_color` = `BACKLIGHT`, round-trip 5 разных ролей, legacy-миграция (только `main_color` → все 5 ролей; частичный `main_colors` добирается из legacy; неизвестная роль игнорируется; пустой файл → цвет по умолчанию), правка конкретной роли пишется в `main_colors` не меняя зеркало для не-`BACKLIGHT`, `palette: []`, legacy-палитра, битый JSON → `StorageException`, отсутствие файла → `Optional.empty()`, `OutputPathResolver`, немедленная запись; **парсер `stand.bin`** (фикстуры v1 и v2 round-trip, пустой блок освещения у v1, блок освещения v2 с маркерами позиций/касательных/нормалей/усилений/K, bad magic, bad version=3, испорченный тег LGT2, truncated, CRC mismatch), **ассет `stand.bin`** из classpath v2 (стенки id 1, металл id 50, 44 вставки окон, 4 вставки знаков вместо панелей, подложки углов 52..55, синтетические 60/62/63 без геометрии, освещение 44+96 позиций, группы знаков покрывают 96, 96 станций ленты с касательными-горизонталями и нормалями вниз, 48 положительных усилений RGB и 48 K≤2,5 (окна ≤1,47, мутный PETG знаков ≤1,64), разумный габарит), **репозиторий состояния дока** (`PreferencesDockStateRepository`/`DockStateRepository`: пусто, сохранение, round-trip; `screenId`; границы главного окна `WindowBounds`: пусто по умолчанию, round-trip, перезапись новыми значениями), **отчёты SpaceMouse** (`SpaceMouseReportParser`: современный ID1 13 байт и legacy ID1/ID2 по 7 байт, знаки как в OrcaSlicer (−X,+Y,+Z перенос; Rx,Ry,Rz вращение) и масштаб 350, зажим, кнопки ID3 длиной 2 и 13 с заполнением Windows, переходы кнопок 0→1 без повтора удержания, короткие и чужие отчёты, фильтр VID 256F/046D + usage page 1/usage 8) | временные каталоги |
| `PresentationSelfTest` | общий `ColorGridContainer` (оба контейнера наследуют его, слоты 64×44, общие шаги основных ролей 8/10, у `ColorSequence` свои шаги 4/6 через `hgap()`/`vgap()`, `WidthColumnsStrategy`/`FixedColumnsStrategy`, wrap-высота), `MainColorsContainer` (wide 2 кол. × 3 ряда 136×152 и позиции x=0/72 y=0/54/108; vertical 1 кол. × 5 рядов 64×260 и y=0..216; слоты `MAIN(role)` с глифом/тултипом, глиф реально отрисован и поддержан шрифтом, клики роли, `show` обновляет цвет и ICE только выбранной роли), координатор `SelectedColorsPanel` (`CapacityOrientationStrategy`: порог `colsWide` с шагом последовательности 68 px и формулой `(available+4)/68` (400→3, 700→8, 792→9), переключение wide↔vertical, отсутствие осцилляции при повторных раскладках, пустой список/много цветов/изменение ширины, зазор 19, vertical 260 не обрезается, высота тела max; 31 слот: 400→394, 800→194 при body 260), `SelectedColorsCard` (композит с 5 ролями и `ColorSequence`, зазор 19, адаптация при сужении 1210→820, wrap-высота растёт 214→322), контракт `ColorPicker`, отрисовка/клики `HexagonalColorPicker`, единый стейт через `ColorPickerCard` (hex WEST/rect CENTER/поля EAST, синхронизация обоих пикеров и полей без рекурсии, подзаголовок с ролью), `PaletteCard` (узкая база 236 px / 3 колонки; колонки следуют ширине: 10 при 792, 11 при 809; свотчи 64×44 как `ColorSlot.SMALL_W/H`; высота на полной ширине — компактные 3 ряда ~187–188 px при `TITLE_GAP=4`, узкая 8 рядов ~439; `PaletteStrip` без `Scrollable`, прокрутки нет), `ColorSlot` EMPTY pending-split, перенос `ColorSequence` с 30 цветами + пустым слотом (2000→29 колонок/2 ряда/94, 240→3 колонки/11 рядов/544), шапка `HeaderPanel` (fallback по ширине brand / фиксированная ширина 500 px через `IntSupplier`: заливка и акцентная линия до x=499, x=500 и правее прозрачны; `Integer.MAX_VALUE` красит всю ширину компонента до x=1199), `ColorPickerFrame.dockedContentHeight` (30+18+max(tables, header+stand): (925,78,452,30,18)→973, (500,78,452,30,18)→578, standPref=0→973, (50,78,0,30,18)→126), `ColorPickerController` через фейковую `ColorPickerView` (pending NEW, выделение NONE/MAIN(role)/SMALL, роли: клик MAIN(role) и правка меняют только эту роль, остальные 4 роли/список не мутируют, статус содержит название роли, пикеры/поля синхронны, JSON `main_colors` независим и зеркало `main_color` не трогается при не-BACKLIGHT правке, Add добавляет активную роль, pending при пустом списке от активной роли, `NONE` возвращается к последней выбранной роли, совместимый `onBigSwatchClicked`), HEX/RGB/HSV с зажимом и ошибками, статусы, `ColorInputParser`, `RussianPlural`; **тонмаппинг** (`StandTonemap`: обратимость inverse round-trip и монотонная эмиссионная карта), **камера** (`StandCamera`: сферическая fit distance ≈1168 мм не зависит от ракурса/широкого постера, узкий аспект дальше, глаз вне описанной сферы при минимальном зуме, центр габарита проецируется в центр кадра по позе), **поза орбиты** (`StandOrbitPose`: канонический вид, орбита 180° через полюс — противоположная сторона и перевёрнутый кадр `up·Y ≈ −1`, вид снизу, 360° возвращает позу, ортонормированность после orbitScreen/roll/yawWorld/panScreen/zoom, yawWorld вокруг мировой Y сохраняет `up·Y` после roll, зум 0,45…2,5, панорама ±80 мм, reset), **view-state визуализации** (`StandRenderViewState`: палитра 64 цветов, окна 2..45, знаки 46..49, цвет нижней подсветки 60 из роли `BACKLIGHT` и тот же цвет у резервного цикла при пустом списке, цели клика окон/знаков/резервного цикла/фона и свечение/щель/корпус/металл/подложки/лента/стол → MAIN BACKLIGHT, hit-test знаков (`nearbySignId`/`signPickRadius`: радиус 8..24, ближайший знак в радиусе включая дыры глифа/запас вокруг, приоритет окон и центрального знака, равные расстояния → меньший id, границы/null/маленький патч), `describe`), **маппинг кнопок** (`StandControlButton` → `StandCommand` во вращении и остановке, порог клика 400 мс / 4 px), **направление перетаскивания** (`dragOrbit`: вправо — отрицательный `dYaw`, применяемый как `orbitScreen`, передняя грань +X уходит вправо на экране; влево — положительный `dYaw`; вертикальное поднимает камеру без ограничения широты), **размер кадра** (`physicalSize` HiDPI ×1.5, `cappedSize` предел 5 Мп и минимум 16 px, `sampleCount` MSAA 4 до 5 Мп; 1080p×1.5 = 2880×1620 нативно с MSAA 4, 4000×2000 сжимается до 3162×1581 без MSAA), **SpaceMouse-маппер** (`SpaceMouseMapper`: мёртвая зона 0,08 с перенормировкой, линейная кривая без кубики, сглаживание 20 мс, dt≤0,05 с, устаревший отсчёт >150 мс→затухание; оси Orca: Rx→вертикальная орбита, Rz→горизонтальная орбита, Ry→крен камеры с минусом, X→панорама вправо, Y→зум-приближение, Z→панорама вверх; полный ввод 240°/с орбита/крен, 120 мм/с панорама, 1,2 лог-ед./с зум; все 6 осей дают ненулевой Manipulate, `StandRenderEngine.hasMotion`/`applyManipulate` — ненулевой ввод меняет позу, нулевой не меняет), **границы окна** (`ColorPickerFrame.contentBoundsOnScreen`: полный контент без урезания, центрирование по рабочей области с insets, прижатие к верху/лево; `restoreBoundsOnScreen`: сохранение позиции внутри экрана, расширение до контентного минимума, прижатие левее/правее/ниже/выше экрана и окна больше экрана, отсутствующий сохранённый экран → экран по умолчанию) | без создания `JFrame` |
| `ArchitectureGuard` | запреты импортов между слоями, один public top-level класс на файл, отсутствие wildcard-импортов, отсутствие статических сервисов/синглтонов, запрет `System.out`/`System.err` в domain/data/presentation (проверяется текстовое вхождение, включая комментарии) | читает исходники `src`, 0 нарушений |
| Smoke (вручную/проба) | роль-проба `RoleProbe` (временный `--out`): старт окна по полному контентному размеру без полос прокрутки (включая палитру), минимум = контентный размер, окно только растёт и при перетаскивании угла не уходит ниже минимума (эффективная ширина не меньше базовой); на 1728×1117 пристыкованное окно ~1634×1001 (контент 1634×973) помещается в рабочую область 1079, справа таблицы начинаются сверху (верх карточек ~10 px, пустой полосы нет), шапка — в левой колонке шириной 810 над визуализацией; компактное окно при отстыковке ~828×1079 (контент 828×~1051), шапка сверху на всю ширину окна над таблицами; 5 ролей на экране (глифы/подписи в тултипах и отрисовка), wide 2 колонки × 3 ряда 136×152, слоты 64×44 на x=0/72, y=0/54/108; клик по роли INFINITY и LAPLACIAN выделяет только её, оба пикера/поля HEX-RGB и `main_colors` меняют только эту роль, зеркало `main_color` = BACKLIGHT не трогается; 19 вторичных цветов → vertical 64×260, sequence ширина 1099 против 1027, окно автоматически подрастает (карточка 322), пикеры hex 300×204, rect 166/SV 150; очистка → wide 136×152 и возврат минимума к стартовой контентной высоте; сужение до контентного минимума с 9 вторичными (10 слотов) → vertical (main 64, sequence 709), расширение → wide; палитра в правой колонке во всю ширину (11×3, высота ~187–188 px, без скроллбара; узкая база 236 px — 3 колонки, 8 рядов), зазоры таблиц 4 px, пустой слот pending-split/коммит с немедленным сохранением, ICE-выделение, назначение окон 1–44 (4×11 плиток), `preview.png` через `PrintWindow` на примере (5 ролей + wide); границы главного окна и отдельного окна визуализации восстанавливаются после перезапуска (Preferences) | после сборки |

Актуальное число проверок — **158** (24 `DomainSelfTest`, 17 `DataSelfTest`, 111 `PresentationSelfTest`,
6 `ArchitectureGuard`), итог `SELF-TEST RESULT: PASS (158/158 tests)`; см. раздел 19 о настоящем headless `--test`,
раздел 15 о порядке деградации при
ресайзе по ширине, раздел 10 о выделении,
крупном плане и Alt+Tab, разделы 11–12 об иконках/схеме, раздел 13 о вертикальном сжатии этапа B,
раздел 14 о декомпозиции окна этапов C/D (75 после T3; +1 проверка тем в
`DataSelfTest` и +5 в `PresentationSelfTest` блока B — см. раздел 7; +3 проверки T5:
`SpaceMouseSample` — неизменяемость, зажим осей в [−1,1], нечисловые→0, маска кнопок 2 бита;
`SpaceMouseReportParser` — фикстуры 13- и 7-байтовых отчётов, знаки и масштаб 350, зажим,
кнопки ID3 длиной 2 и 13 (Windows), переходы 0→1 и удержание, короткие/чужие отчёты, фильтр VID/usage;
`SpaceMouseMapper` — мёртвая зона с перенормировкой, линейная кривая OrcaSlicer, сглаживание 20 мс, dt≤0,05 с,
устаревший отсчёт >150 мс, все 6 осей, `hasMotion`/`applyManipulate` — ненулевой ввод меняет позу,
нулевой её не меняет).
Новые проверки визуализации: парсер `stand.bin` v1/v2 (фикстуры и блок освещения), ассет `stand.bin` (стенки id 1, металл id 50, 44 окна, 4 вставки знаков, подложки 52..55, освещение 44+96 и K≤2,5),
габарит), тонмаппинг, камера, поза орбиты 360°, view-state (палитра 64 цветов с цветом нижней подсветки 60, цели клика и hit-test знаков `nearbySignId`/`signPickRadius`), маппинг кнопок на команды и порог клика,
репозиторий состояния дока, направление перетаскивания (`dragOrbit`), размер кадра (`physicalSize`,
`cappedSize`, `sampleCount`). Layout окна без вкладок (визуализация — половина окна) проверяется
GUI-harness (не входит в self-test: `JFrame` требует экрана).
Новый тест `stand shader: ribbon lights inner bottom in cavity (through slit) and exterior slit/table` проверяет наличие обоих вкладов `ribbonLight` (внешний луч через щель и внутренняя нижняя полусфера для дна в полости) и порог металла y > −1,0 мм.

В набор входят также проверки этапа A (macOS-порт, п.28): `wheelZoom` (дробные щелчки
`getPreciseWheelRotation()` трекпада, natural scrolling не инвертируется), Backspace/Delete на
`ColorSlot` (`VK_BACK_SPACE` → remove, тултип дополнен), `contentBoundsOnScreen` (стартовые границы
по полному контентному размеру: рабочая область с insets, центрирование, прижатие при нехватке
места, размер не урезается), `restoreBoundsOnScreen` (сохранённая позиция внутри экрана, расширение
до контентного минимума, прижатие левее/правее/ниже/выше экрана, окно больше экрана, отсутствующий
экран → экран по умолчанию), `StandDockHost.visibleOnScreens`
(клампинг восстановленной позиции док-окна к подключённым экранам), `StandDockHost.centerOnScreen`
(центрирование отстыкованного окна на экране владельца), `StandRenderViewState.grabStopsRotation`
(первый драг во вращении останавливает авто-вращение), `WindowBoundsController.screenIndex` (выбор
запомненного экрана главного окна и откат на экран по умолчанию), `appDataPath`/app-режим в
`DataSelfTest` (`~/Library/Application Support/Mac Studio Color Picker/colors.json` при
`colorpicker.app=true`), `loadScreenId`/`saveScreenId` и `loadWindowBounds`/`saveWindowBounds`
(round-trip/перезапись `WindowBounds`) в `testDockStateRepository`, `dockedContentHeight`
(высота пристыкованного контента: шапка над левой колонкой, таблицы справа сверху).

Запуск `--test` из `.app` (наблюдённое расхождение с ожиданием плана «PASS 92/92 из colorPicker»):
`JAVA_TOOL_OPTIONS=-Djava.awt.headless=true "mac/dist/Mac Studio Color Picker.app/Contents/MacOS/Mac Studio Color Picker" --test`
— из папки `colorPicker/` даёт `SELF-TEST RESULT: FAIL (91/92)`, единственный FAIL
`output path normalization and colorPicker directory target -> default path under cwd`: в `.app`
задано `-Dcolorpicker.app=true`, поэтому `resolveDefault` → `~/Library/Application Support/Mac Studio
Color Picker/colors.json`, а не `<cwd>/colors.json`. Из другого cwd (`/tmp`) — `FAIL (90/92)`: тот же
FAIL плюс `architecture guard: root package contains only ColorPickerApp -> source root not found:
/.../src/ru/macstudio/colorpicker` (guard читает `src` относительно cwd). На jar вне `.app` `--test`
даёт `SELF-TEST RESULT: PASS (92/92 tests)`.

`SelfTest` — агрегатор: печатает `[OK]`/`[FAIL]` для каждой проверки и итог
`SELF-TEST RESULT: PASS (N/N tests)`.

## 4. Чего избегать

- Проверок, зависящих от реального `colors.json`, рабочей папки или системного
  времени без фиксации (для статусов проверяйте префикс/содержимое, не точное время).
- Тестов, проверяющих только факт вызова (mock-verify) вместо результата.
- Текстовых проверок исходников ради стиля/форматирования/имён приватных методов
  (кроме `ArchitectureGuard`).
- Ослабления существующих проверок ради прохождения сборки: меняйте ожидания
  только при осознанном изменении контракта и фиксируйте это в отчёте.

## 5. Запуск и изоляция

```powershell
cd "C:\Users\HOME_PC\Documents\мои чертежи\мак студио подставка-фильтр\colorPicker"
cmd /c build.bat
.\runtime\bin\java.exe "-Djava.awt.headless=true" -jar "color-picker.jar" --test
```

Ожидается: `SELF-TEST RESULT: PASS (N/N tests)` и код возврата 0. Тесты используют временные
файлы и не трогают проектный `colors.json`; GUI-смоуки запускаются с `--out` во временный путь.
Сборка `build.bat`/`build.sh` вызывает Maven Wrapper (`mvnw.cmd`/`./mvnw -q -DskipTests package`):
первый запуск скачивает Maven 3.9.16 и зависимости из Maven Central в `~/.m2`, далее работает
офлайн (`./mvnw -o -q -DskipTests package`). Тесты по-прежнему запускаются на готовом jar
(`--test`), отдельной Maven-фазы тестов нет.

## 6. Проверки блока A — адаптивное сжатие (28.12.2026)

Добавлены 10 проверок `PresentationSelfTest` (итог 102/102): чистая политика `ColorPickerLayoutState`
(таблица ширин 1634/1633/1412/1411/1230/1229/1172/1171/1110/1109/900/870/869 и compact 828/827/366 —
границы обновлены 30.12.2026, см. раздел 15; вьюшка не ниже 490:
`VIEW_MIN_WIDTH=490`, `VIEW_MIN_HEIGHT=466`, `DOCKED_MIN_WIDTH=870`, режимы FULL/NO_DETAILS/HEX_ONLY,
фолбэк, метрики кнопок 792/2=380×40/13, 792/3=250×26/9, 330/3=96×24/9, 330/2=149×24/9); высотный порог
`floorH<fullH`, детали только при `fallback && mode != FULL`, `SHOW_ASSIGNMENT=false`; замер высот
`ColorTablesPanel.measureHeights` без смены видимости и без `tablesPanel.getPreferredSize()` (скрытая палитра
измеряется на 330); режимы `ColorPickerCard` (FULL 792×272, NO_DETAILS 570×~269, HEX_ONLY 330×224, скрытие
полей/EAST/заголовка, клики в каждом режиме, round-trip FULL); плашка `FallbackButtonsPanel` + `TranslucentButton`
(состав 1/2/3, метрики политики, callbacks, active, полупрозрачные пиксели `0<alpha<255`, hover/pressed/disabled,
ellipsis, Space/Enter); `CardWindowHost` (карточка ровно 792 px, палитра 10×3 ~187, внешние поля 12, toggle/setOpen/
closeRequested идемпотентны с колбэком, dispose); `DockedColumnsLayout` + `StandRenderPanel.MIN_WIDTH=490`,
`MIN_HEIGHT=466` и preferred 480×420; адаптивные шапки HeaderPanel 207/348/366/810 и двухстрочный заголовок SelectedColorsCard на
330; синхронизация диалоговых карточек (`syncCardWindows` — цвет/HSV, палитра, 44 плитки назначения); границы
порогов ±1 (1634/1633, 1412/1411, 1230/1229, 1172/1171, 870/869, compact 827/828 — обновлено 30.12.2026),
порог полной высоты ±1 и рост
контента в фолбэке (selectedH 208→322). Ручные GUI-пункты блока A — в `tools/mac_check.md` (ждут пользователя).
Доработка 29.12.2026 (вьюшка 490×466 и фиксированный масштаб 3D) обновила эти ожидания и добавила проверку
`testStandFixedPixelScale` — см. раздел 8.

## 7. Проверки блока B — темы UI + 3D и багхунт (29.12.2026)

Добавлена 1 проверка `DataSelfTest` и 5 проверок `PresentationSelfTest` (итог на тот момент **108/108**: 22 Domain,
15 Data, 65 Presentation, 6 ArchitectureGuard; после доработки 29.12.2026 — 109/109, см. раздел 8):
- `DataSelfTest` — каталог тем (`wildberries`, `dark`), загрузка обеих тем, обязательные ключи и
  формат id/чисел (`@themeName/@baseTheme`, стандартные ключи FlatLaf, `MacStudio.*Color`,
  `MacStudio.render.*` — тройка конечных неотрицательных), битый/отсутствующий файл и плохой id →
  предупреждение и пропуск без падения, недоступный каталог → пустой каталог + предупреждение;
  `PreferencesThemeRepository` — round-trip выбранной темы на временном узле, пусто, ошибка узла.
- `PresentationSelfTest`: `UiTheme` — WB-fallback всех токенов, synthetic-тема через `FlatPropertiesLaf`
  с переменными/функциями (`darken/lighten/mix`), `UiTheme.apply` меняет токены/HTML/пиксели,
  отсутствие `MacStudio.*Color` → `ThemeException`, откат `UiTheme.apply(wb)` в `finally`;
  `SceneTheme` — `defaults()` равен WB, `dark` точно старые render-константы, отсутствие/NaN/
  отрицательное/не-тройка → `ThemeException`, защитные копии, uniforms шейдеров (14 scene + 3
  composite) и отсутствие старых цветовых литералов; `ThemeController` — приоритет CLI > Preferences >
  WB > первая валидная > fallback, неизвестный id/битый render/битый UI (пустой и невалидный
  `#ZZZZZZ`) сохраняют текущую тему/LAF/Preferences и возвращают предупреждение, успех сохраняет
  выбор, постер игнорирует Preferences, CLI `--theme id`/`--theme=id`/ошибки пустого и пропущенного
  id, stdout/stderr пусты; `ThemeRefresh` — рекурсивный обход (вложенные компоненты, `null`),
  пиксели `HeaderPanel/Panel/CardPanel/AccentButton/RoundButton/PillLabel/AssignmentCard/ColorSlot`
  после synthetic-темы, HTML шапки/тултипы `ColorSlot` с новым hex, `BrandMark` и одинаковая новая
  иконка WB/dark (та же «вид модели сбоку»), отсутствующий ресурс → новый векторный силуэт из токенов
  без падения; совместимость плашки WB
  (`FallbackButtonsPanel`/`TranslucentButton` — полупрозрачность и смена пикселей), фолбэк-карточек
  `ColorPickerCard` NO_DETAILS/HEX_ONLY и `PaletteCard`, `CardWindowHost.applyThemeAndRefresh`
  (пиксели, ширина 792, сохранение HEX и синхронизация дубликатов после смены темы).
- `ArchitectureGuard` усилен: запрет текста `System.out`/`System.err` без точки в domain/data/
  presentation (включая комментарии) с фикстурой-комментарием; проверка `ThemeController`/`UiTheme`
  на отсутствие static mutable и консоли проходит.
- Багхунт чек-листа B: `BUG-B-01` (невалидный цвет UI-токена логировался FlatLaf в stderr; фикс —
  pre-validation через `FlatLaf.parseDefaultsValue` до setup, коммит `0684ce6`), `BUG-B-02`
  (guard не ловил текст `System.out/err` в комментарии без точки; фикс `9865a36`). Оба дефекта
  закрыты по протоколу красный→зелёный; раздел `docs/BUGS.md` «Багхунтинг тем (29.12.2026)».
- Автоматические проверки запусков: `./build.sh` → `Built: .../color-picker.jar`;
  `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (113/113 tests)`, код 0; WB-постер
  (без флага) и `--theme dark` → `Color check: 48/48 OK`, `White clip check: OK`, код 0;
  эталоны старой схемы (хеши пикселей `old_baseline`) совпадают с текущим `dark`; 3D-harness:
  первый кадр не тёмный, `SetTheme` перерисовывает в остановке и после снятия `SetActive(false)`;
  GUI-harness: смена темы обновляет шапку, иконки frame/диалога, статус, сохраняет размер/режим
  раскладки и пишет выбор в Preferences. Ручные GUI-пункты иконок/визуального контраста — в
  `tools/mac_check.md` (ждут пользователя).

## 8. Проверки несжимаемой вьюшки 490×466 и фиксированного масштаба 3D (29.12.2026)

Замер пользователя: пристыкованное окно 1332×620, декорации top=28 → контент 1332×592; статус 30,
шапка 78, поля `standPane` 10/8/18 → вьюшка 490×466. Новый минимум закреплён в
`ColorPickerLayoutState` (`VIEW_MIN_WIDTH=490`, `VIEW_MIN_HEIGHT=466`, `DOCKED_MIN_WIDTH=870`) и
`StandRenderPanel` (`MIN_WIDTH=490`, `MIN_HEIGHT=466`; минимальный размер отдельного окна визуализации
тоже 490×466). Обновлены ожидания `testLayoutStateWidthsFallbackButtons`, `testLayoutStateHeightDetails`,
`testLayoutBoundariesAndGrowth`, `testDockedColumnsAndStandMin`, `testSceneThemeAndShaders`:
ширины (после исправления порядка деградации 30.12.2026, см. раздел 15): 1634→810/810 (tables792 FULL),
1633→810/809 (tables791 NO_DETAILS, view792, 3 кнопки), 1412/1411→tables570/569 (NO_DETAILS↔HEX_ONLY),
1230/1229→tables388/387 (ряд↔столбец кнопок), 1172→810/348 (tables330, view792), 1171→809/348 (tables330,
view791), 900→538/348 (tables330, view520), 870/869→508/348 (tables330, view490 clamp), compact 828/827/366
без изменений; исторические значения до фикса: 1332→508/810 (tables792, view490), 1200→508/678 (tables660,
view490), 1110/1109→tables570/569; высотный минимум docked
`30+18+max(floorH, 78+466)` = 592 (в том числе при крошечных карточках ниже 544), `minContentW=870`,
`SHOW_ASSIGNMENT=false` и рост контента сохранены.
Добавлена проверка `PresentationSelfTest.testStandFixedPixelScale` (красный этап: заглушка без множителя
`height/466` дала `FAIL ... projected sphere width ... at 792x847: 578.9` вместо ~318,5; зелёный —
PASS 109/109): `StandCamera.fixedScaleDistance(min,max,30,466,490,466)` равна прежней `fitDistance`
для аспекта 490/466; проекция сферы габарита на кадрах 490×466, 792×847, 490×900, 1200×466,
980×932 (HiDPI×2), 1584×1694 — одинаковая ширина и высота в пределах 0,5 px, изотропия (различие
осей <0,1%), модель помещается в кадр, центр габарита в центре кадра, zoom 0,5 удваивает масштаб,
постерная аспектная подгонка сохранена. Фактические проверки: `./build.sh` → `Built: .../color-picker.jar`;
`./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (113/113 tests)` (22 Domain, 15 Data,
66 Presentation, 6 ArchitectureGuard), код 0; WB и dark постеры — `White clip check: OK`,
`Color check: 48/48 OK`, код 0. Ручные GUI-пункты — в `tools/mac_check.md` (ждёт пользователя).

## 9. Миграция сборки на Maven + maven-shade-plugin (29.12.2026)

Код приложения и тесты не менялись; число проверок прежнее — **113/113** (22 Domain, 15 Data,
70 Presentation, 6 ArchitectureGuard); Windows-доработка 29.12.2026 добавила 3 презентационных теста: минимум окна (нативный MFC-подход `WindowsResizeGuard`: DPI-масштаб физического минимума и запись `WM_GETMINMAXINFO.ptMinTrackSize`, формула ширины 870, панель отдельного окна 490×466) — `testWindowMinimumSize`/`testMinimumWindowPolicy` (заменили timer-watchdog-тест `testMinimumWindowWatchdogPolicy`), многоразмерный Windows ICO из AppIconFactory (`testAppIconIcoAsset`), полоса кнопок вьюшки в 490 px (`testStandControlsBarFitsMinimumView`); обновлён `testStandAdaptiveFillScale` (диск r=360, поле 4%, изотропия, рост, HiDPI×2, постеры) и ожидания плашки 330/3 (столбец 306×32/10, pager128, порог 388/387); отдельный протокол в `docs/BUGS.md` раздел «Багхунтинг окна, кнопок, масштаба и иконки Windows (29.12.2026)»). Проверено фактически:

- `./build.sh` → `Built: .../color-picker.jar` (полная сборка с чистым `target/` — `real 5.775s`,
  повторно `real 6.253s`; тёплая — `real 3.444s`; до миграции — `real 3m22.217s`).
- `./mvnw -o -q -DskipTests package` → код 0 (офлайн после прогрева `~/.m2`); cold-загрузка
  `./mvnw -Dmaven.repo.local=/tmp/kilo/rt/m2fresh -q -DskipTests package` → код 0 (скачано 33 МБ).
- `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (113/113 tests)`, код 0.
- WB/dark постеры → `White clip check: OK (0 clipped pixels)`, `Color check: 48/48 OK`, код 0;
  все 8 `assets/*` и все нативы побайтово совпадают с эталоном старого jar; `assets/stand.bin`
  SHA256 `ff172384...` совпадает; лицензии `META-INF/LICENSE-*`, `NOTICE-FlatLaf.txt` и версии
  FlatLaf `META-INF/versions/9/com/formdev/flatlaf/...` на месте.
- Состав jar: 3091 файловая запись, 14 `.dll`, 10 `.dylib`, 222 класса приложения,
  `module-info.class` — 0; `unzip -tq color-picker.jar` без ошибок.
- `sh mac/build-app.sh` → код 0 (сборка через Maven Wrapper, `jpackage`, `codesign --verify`,
  проверки `plutil`/cfg пройдены).
- Ручные пункты, которые нельзя проверить на macOS: запуск `build.bat`/`mvnw.cmd` на Windows —
  НЕ ПРОВЕРЕНО (нужен Windows), записано в `tools/mac_check.md` и `docs/BUGS.md` (BUG-M-01..04).
  `tools/mac_check.md` п.6 обновлён на проверку `glfw_async` в `color-picker.jar`.

## 9. Windows-доработка 29.12.2026 (окно, кнопки, масштаб, иконка)

- `--test` → `SELF-TEST RESULT: PASS (113/113 tests)` (22 Domain, 15 Data, 70 Presentation, 6 ArchitectureGuard), код 0.
- Новые/обновлённые тесты: `testStandAdaptiveFillScale` (заменил `testStandFixedPixelScale`: вписывание углов модели и 96 точек диска r=360 мм в поле 4% на 490×466/792×847/490×900/1200×466/HiDPI×2, диск ≥90% ширины на минимуме, изотропия <1e-3, рост с кадром, удвоение HiDPI, zoom×0,5, неизменность постерной аспектной дистанции); `testWindowMinimumPolicy` (формула ширины 18+490+14+330+18=870, физический минимум окна 884×631 при 150% →1326×947 и дока 504×504→756×756, внешний минимум отдельного окна по декорациям 14×38→504×504 и по FlatLaf-insets 28→490×494) и `testWindowMinimumSize` (WindowsResizeGuard: physicalMinimum 100/125/150/200%/0 DPI, applyMinimumTrackSize пишет минимум в ptMinTrackSize и не уменьшает больший системный минимум, клампит оси независимо); `testAppIconIcoAsset` (7 кадров ICO 16/24/32/48/64/128/256, 32 bpp, 256 PNG, BMP DIB попиксельно совпадают с мастером «вид модели сбоку», прозрачный угол; с 30.12.2026 — раздел 11); `testStandControlsBarFitsMinimumView` (preferred ширина ≤490 в docked/undocked, все 4 кнопки внутри 490 с тултипами); обновлены ожидания `testLayoutState`/`testFallbackButtons` (330/3 столбец 306×32/10 pager128, высоты floorH701/minContentH750 в фикстуре 664, порог 388/387 и 264/263, порядок/клики/равные размеры) и добавлены проверки `testMinimumWindowSize` для формулы 870 и панели дока.
- Реальные проверки на Windows 150% (финальный нативный MFC-хук `WM_GETMINMAXINFO`, таймеры минимума удалены): старт из сохранённых Preferences 665×813 → окно 884×788/884×813 без обрезки; перетаскивание границ мышью/Robot останавливается ровно на нативном физическом минимуме без возвратов и скачков (полное окно 1648×1017 → левая граница до упора даёт 884×1017; нижняя — минимальную высоту контента 884×680 при таблицах 330 и колонке кнопок; вьюшка 490×466; одного `WM_GETMINMAXINFO` достаточно, система применяет лимит до ресайза, WM_SIZING/WM_WINDOWPOSCHANGING не нужны); `componentResized` с прежним логическим размером не запускает relayout; отдельное окно визуализации после отстыковки получает минимум 504×504 логических (панель 490×466); векторная модель с диском занимает доступную ширину (490×624 на минимуме, 792×847 на полном окне), постеры WB/dark `Color check: 48/48 OK`, `White clip check: OK`; `windows/build-app.bat` код 0, ICO и exe несут WB-иконку; скриншоты в `C:\Users\HOME_PC\AppData\Local\Temp\kilo\fixcheck\` (01_startup_screen.png, 03_startup_small_saved_screen.png, 04_after_drag_884x788_screen.png, 05_large_full_screen.png).

## 10. Доработка 29.12.2026: выделение, крупный план, Alt+Tab (115 тестов)

Ветка `agent/2026-12-29-highlight-closeup-alttab`; итог `SELF-TEST RESULT: PASS (115/115 tests)`
(23 Domain, 15 Data, 71 Presentation, 6 ArchitectureGuard; было 113 — добавлены `testHighlightPolicies`
в `DomainSelfTest` и `testPaletteHighlight` в `PresentationSelfTest`).
- **Домен.** `testServices` — старт `MAIN(BACKLIGHT)` после `loadOrDefault()`; новый `testHighlightPolicies`
  («highlight: HighlightState value object, palette/assignment policies, service merge»): валидация
  индекса −2 и окон 0/45 → `IllegalArgumentException`, `NONE`, `ofPalette`/`ofWindows`/`merge`;
  палитра — пресет → индекс, пользовательский → −1, пустая → −1, дубликат → первый; назначение —
  список [A1,B2,B2]: `SMALL(1)` → окна 2,5,…,44 (15), `SMALL(0)` → 1,4,…,43, `MAIN(↓)`/`NONE`+↓ → пусто,
  `MAIN(∞)` с цветом B2 → те же 15, `NEW` pending B2 → те же 15, резерв + роль с цветом ↓ → все 44;
  `HighlightService()` = палитра ⊕ назначение.
- **Presentation.** `testControllerInitial` («…BACKLIGHT MAIN selected at start») — `mainSelected()`=true,
  выделен только ↓, `highlight()`: fresh → индекс 0 (A1) и окна пусты, existing → индекс 6 (B1);
  `testAssignmentWindowSelection` («assignment highlight follows edited color…») — резерв + клик id 5 →
  `MAIN(↓)`, после `card.update(vm)` плиток нет; список [A1,B2] + клик id 3 → `SMALL(1)`, рамки на окнах
  цвета B2 и только они; клик id 46 (`MAIN(∞)`) → рамки по цвету ∞; клик ↓ → рамки сняты; клик по фону
  id 0 → `highlight()` без изменений, сохранений нет; проверки `selectWindow(17)` удалены, отрисовка
  плитки (ICE/кант) оставлена; `testPaletteHighlight` («palette card highlight: swatch selected paint ICE +
  inner light, showHighlight index, custom → none»): `showHighlight(5)` → свотч 5 `isSelected()`,
  остальные false, размер 64×44, ICE-пиксели > 10 и светлый кант > 3 против обычного, `showHighlight(-1)`
  снимает; `testDialogCardSync` — после `syncCardWindows` с VM, где highlight = (индекс, окна),
  диалоговые свотч/плитки выделены, `CardWindowHost.setOpen(false/true)` и повторный sync сохраняют
  выделение; `testControllerFields` — `onHsvSubmitted("310","92","80")` при показанных значениях B2 не
  меняет `editedColor()` (код `B2`), `hsv()` и `repo.saves` (no-op HSV); `testStandAdaptiveFillScale`
  («stand: close-up fill keeps model corners, glow ring and half-shadow arc inside frame, disk no longer
  fits, isotropic»): `fillDistance(490/466) < fitDistance(490/466)`, фактические дистанции 903,8/912,8/
  1482,7 (ожидания плана 968,5/1589 расходятся >±1 — см. BUG-H-03), все `fillSamples` внутри полей
  (низ 8%), точки диска ±90° вне `[marginX; w−marginX]`, полу-тьма θ=0 на 0,92·h±1 (низ) / выше
  (490×900), кольцо max|x| = 0,92·w/2±1 при 490×900, изотропия <1e-3, центр в центре, HiDPI×2 удвоение,
  792×847 сфера > 1,3× минимальной и ≥260 px, zoom 0,5 удваивает, постерная `fitDistance` неизменна;
  `testWindowMinimumSize` — имя «WindowsResizeGuard: subclass-based WM_GETMINMAXINFO ptMinTrackSize in
  HiDPI physical pixels», математика `physicalMinimum/applyMinimumTrackSize` та же; хелпер `standVm`
  передаёт `HighlightState.NONE`.
- **Проверки запуска:** `cmd /c build.bat` → Built; `runtime\jdk\bin\java.exe "-Djava.awt.headless=true"
  -jar color-picker.jar --test` → `SELF-TEST RESULT: PASS (115/115 tests)`, код 0; WB/dark постеры —
  `Color check: 48/48 OK`, `White clip check: OK`; ручной GUI-смоук — см. `docs/BUGS.md` (BUG-H-01..04)
  и `tools/mac_check.md`.

## 11. Иконка «вид модели сбоку» (30.12.2026)

Ветка `agent/2026-12-30-icon-sideview`; итог `SELF-TEST RESULT: PASS (117/117 tests)` (23 Domain,
15 Data, 73 Presentation, 6 ArchitectureGuard; было 115, добавлены два презентационных теста).
- **Мастер.** Кадр постера 1024×1024 (`--stand-poster ... --size 1024x1024 --yaw 0 --pitch 7 --zoom 0.55
  --theme wildberries`) — вид модели сбоку с ∞, окнами и свечением; `tools/RenderIconMaster.java`
  скругляет углы (0.22, суперсэмплинг 4×4, прозрачные углы) → `assets/app_icon_wb.png`; `assets/app_icon.png`
  — тот же рисунок байт-в-байт (одна иконка для обеих тем и шапки).
- **Генераторы.** `AppIconFactory.createMasterIcon(size)` явно читает `MASTER_RESOURCE`
  (`/assets/app_icon_wb.png`) независимо от `UiTheme.iconResource()`; `tools/RenderIconIco.java` и
  `mac/tools/RenderIcon.java` используют его — в headless больше не уходят в векторный fallback.
  `mac/make-icon.sh` даёт 10 PNG 16..1024 в iconset; `.icns` собирается только на macOS (`iconutil`).
- **Обновлённые тесты:** `testAppIconIcoAsset` (7 кадров ICO попиксельно равны `createMasterIcon(size)`,
  прозрачный угол, 256 PNG, WB/dark PNG байт-в-байт и оба рендерят мастер, старый розовый центр отсутствует,
  доля тёмной плитки/корпуса >35%); `testThemeRefreshRuntimeAndIcon` (иконка WB/dark одинакова и равна
  мастеру, `BrandMark` тот же после refresh, прозрачный угол, cyan-пиксели ∞/свечения, тёмная плитка,
  заголовок «MAC STUDIO · COLOR PICKER», synthetic-тема без ресурса даёт новый fallback из токенов);
  добавлены `testSideViewIconMasterAndGenerators` (мастер независим от темы, `createMasterIcon` в headless
  даёт растровый мастер, 3 размера `createWindowIcons` попиксельно равны мастеру для окон/диалогов,
  прозрачный угол/тёмная плитка/свечение/старый розовый центр) и `testHeaderBrandMarkSideViewThemes`
  (`BrandMark` 46×46 в WB и dark одинаков, прозрачные углы, cyan ∞/свечение, тёмная плитка, центр не старый
  розовый квадрат).
- **Багхунт:** `docs/BUGS.md` раздел «Багхунтинг иконки (30.12.2026)», BUG-I-01..05 (генераторы headless →
  старый векторный fallback; старый WB-квадрат/разные темы; устаревшие кадры ICO в jar дали красный тест
  `16 ожидалось 0, факт 244`; старый векторный fallback/старая подмена synthetic-темы; непрозрачные углы
  постера до скругления). Красные прогоны зафиксированы до фикса, зелёный — после пересборки jar/ICO.
- **Проверки запуска:** `cmd /c build.bat` → Built; `--test` → PASS 117/117; jar-ресурсы
  `assets/app_icon.png|_wb.png|.ico` совпадают с файлами по SHA256; `RenderIcon` на Windows выдал 10 PNG
  (16..1024); GUI-смоук WB и dark — новая иконка в заголовке окна и в шапке (`BrandMark`), скриншоты
  `C:\Users\HOME_PC\AppData\Local\Temp\kilo\iconA\smoke\{wb_window,dark_window}.png`; ручной шаг macOS
  остаётся: `sh mac/make-icon.sh` (`iconutil -c icns`) и проверка Dock/диалогов на Apple Silicon.

## 12. Две иконки и фабричные цвета из схемы (30.12.2026)

Ветка `agent/2026-12-30-two-icons-defaults`; итог `SELF-TEST RESULT: PASS (120/120 tests)` (24 Domain,
16 Data, 74 Presentation, 6 ArchitectureGuard), код 0.

- **Новые проверки:**
  - `DataSelfTest.testDefaultColorSchemeSource` — `assets/default_scheme.json` в jar разбирается в 5 ролей
    и цикл; сырые HEX совпадают с приведёнными к палитре значениями `PaletteService.defaultScheme()`;
    отсутствующий/чужой JSON-ресурс даёт `Optional.empty()`.
  - `DomainSelfTest.testDefaultColorScheme` — схема содержит все 5 ролей, `PaletteService.defaultColor()`
    равен роли `BACKLIGHT` схемы, `createState()` даёт роли/цикл/назначение 44 окон по циклу схемы; при
    отсутствии ресурса схемы сохраняется legacy-резерв (роль A1 на все роли, пустой цикл) и миграция JSON
    не меняется (старые тесты миграции зелёные).
  - `PresentationSelfTest.testFreshDefaultsMatchIconScheme` — свежий `loadOrDefault()` без файла не пишет
    `colors.json`, роли/цикл/окна совпадают со схемой, палитра рендера (`StandRenderViewState.palette`)
    совпадает с ролями и циклом, подсветка пресета соответствует роли `BACKLIGHT`; `--transparent`
    разбирается, постер по умолчанию непрозрачный.
  - `testAppIconIcoAsset` — два мастера существуют и различаются (`pixelDiff > 30`); системный
    `assets/app_icon_app.png` — ARGB 1024×1024, alpha=0 в углах и на кромках вне модели, центр 255,
    >250k непрозрачных и >250k прозрачных пикселей, видны цвета схемы ∞/∯/окон; 7 кадров ICO попиксельно
    равны `AppIconFactory.createSystemIcon(size)` и прозрачны; WB/dark PNG окна по-прежнему равны мастеру
    «вид модели сбоку».
  - `testSideViewIconMasterAndGenerators` — `createMasterIcon` (окно/шапка) остаётся видом сбоку,
    `createSystemIcon` — прозрачный 3D-вид, отличный от окна; `createWindowIcons` равны мастеру сбоку.
  - Тесты сознательно сверяют значения со схемой из ресурса (а не с зашитыми HEX), чтобы скилл
    `colorpicker-default-colors` работал для любой выбранной схемы.
- **Детерминированный инструмент/скрипт:** `tools/SetDefaultScheme.java` нормализует `colors.json` в
  `assets/default_scheme.json`; `tools/apply-scheme.ps1` (Windows) и `tools/apply-scheme.sh` (macOS/Linux)
  выполняют полный цикл (схема → сборка → оба мастера → ICO → проверка 10 PNG iconset → сборка → тесты).
  Повторный прогон на эталонной схеме дал те же SHA256: `default_scheme.json 568C5A1B…`,
  `app_icon_wb.png = app_icon.png CA707A66…`, `app_icon_app.png 136D8270…`, `app_icon.ico EE71F7BF…`.
- **Проверки запуска (Windows):** `cmd /c build.bat` → Built; `--test` → PASS 120/120; постеры WB/dark
  `Color check: 48/48 OK`, прозрачный системный кадр yaw35/pitch18 `Color check: 23/23 OK`; `RenderIcon`
  на Windows выдал 10 PNG, попиксельно равных `createSystemIcon`; GUI-смоук WB/dark и свежий temp `--out`
  — см. скриншоты `C:\Users\HOME_PC\AppData\Local\Temp\kilo\twoicons\smoke\*`; `windows\build-app.bat`
  пересобран, иконка exe извлечена и проверена визуально (новый прозрачный 3D-мастер ∞/∯).
- **Багхунт:** `docs/BUGS.md` раздел «Багхунтинг иконок и дефолтных цветов (30.12.2026)», BUG-I-06..10.
- **Ручные пункты macOS (ожидают Apple Silicon):** `sh mac/make-icon.sh` и `sh mac/build-app.sh` —
  скрипты проверяют свежесть jar относительно 3D-мастера, 10 PNG iconset, magic/размер `.icns`,
  `CFBundleIconFile` и совпадение иконки в `Resources` с `build/AppIcon.icns`; запуск только
  `open "mac/dist/Mac Studio Color Picker.app"` для системной иконки Dock/Finder; `run_colorPicker.sh`
  показывает стандартную иконку Java.

## 13. Вертикальное сжатие, Compressible, оркестратор и MigLayout (этап B, 30.12.2026)

Ветка `agent/2026-12-30-vertical-compression` от `main` 70568df; итог `SELF-TEST RESULT: PASS (129/129 tests)`
(24 Domain, 16 Data, 83 Presentation, 6 ArchitectureGuard), код 0; `cmd /c build.bat` → Built; в fat jar
40 классов `net/miginfocom/` (зависимость `miglayout-swing`/`miglayout-core` 11.4.2 в `pom.xml`, лицензии
не добавлялись). Багхунт и красные доказательства — `docs/BUGS.md`, раздел «Багхунтинг адаптивного сжатия
по вертикали (30.12.2026)», `BUG-VC-01..05`.

Новые проверки (9 в `PresentationSelfTest`):
- `compressible: vertical scale threshold by width (490/792/1200), constant pixel scale reserve, view panel protocol` —
  `StandCamera.fillBaseDistance≈903,76`, `fillUnscaledAspect≈0,947`, пороги 490→518, 792→837, 1200→1268
  (не константа 466), `fillScale` 1 в запасе и доля height/порог ниже порога; пиксельная ширина модели
  постоянна в запасе (высота порог, +100, +300, расхождение <0,1%) и падает пропорционально ниже порога;
  `StandRenderPanel`: запас = height−порог, ёмкость шага масштаба, apply/restore возвращают px, минимум
  490×466 сохранён;
- `compressible: interface defaults reset/restore/degradedLevel on fake view` — фейковая вьюха,
  `reset` откатывает шаги с суммой px, `unstretchedExtent` по умолчанию 0;
- `header: vertical FULL 78 -> NO_SUBTITLE dynamic -> COLLAPSED 0, no paint collapsed, restore no oscillation` —
  FULL 78, динамическая высота NO_SUBTITLE по контенту (66), скрыт только подзаголовок; COLLAPSED 0,
  бренд/заголовок/подзаголовок скрыты, paint пуст (alpha=0 на всех пикселях), откат и reset симметричны,
  `applyTheme` сохраняет COLLAPSED; шапка на ширине 810 раскладывает заголовок в одну строку без переноса
  и подзаголовок ниже заголовка (MigLayout + wrap строк);
- `adaptive column: fake views order view reserve -> header steps -> view scaling, boundaries ±1, restore, idempotent` —
  фейковые шапка 90→70→40 и растягиваемая вьюшка с порогом 200 и шагом масштаба: H=320 запас 30 без
  деградации, 290 порог, 289 шаг 1 (шапка 70, вьюшка 219), 270 уровень 1, 269 шаг 2, 240 порог,
  239 только после исчерпания шапки применяется масштаб вьюшки (199); рост 240→270→290 откатывает
  масштаб→шаг 2→шаг 1, повторные 289/290 и deep-shrink без осцилляции; preferred/min суммы, границы детей;
- `adaptive column: horizontal policy thresholds 720/450/260 applied by orchestrator, doLayout has no side effects` —
  реальная шапка в оркестраторе: 810/720 полная, 719 без подзаголовка полный заголовок, 450 полный,
  449 короткий MAC STUDIO, 260 видим, 259 только знак; возврат 810 и повтор без осцилляции;
  `doLayout` шапки не меняет видимость/ступень;
- `layout state: collapsed header (0) reduces docked minimum to status+18+max(floorH,466), real floorH 701 dominates` —
  малые карточки: FULL 592, NO_SUBTITLE 580, COLLAPSED 514 (`requiredContentH`/`requiredFullContentH` 514);
  реальные цвета floorH=701 → minContentH 749 независимо от состояния шапки; компактная высота падает на 78;
  константы/границы политики 720/719, 450/449, 260/259, 430;
- `adaptive column real: StandRenderPanel reserve first, header subtitle/collapse before model scaling, restore` —
  реальная шапка + реальная панель с геометрией (порог 837): запас 25/0 без шага, −1 px от порога скрывает
  подзаголовок (высота 66, вьюшка снова ≥ порога), −1 px от границы подзаголовка скрывает шапку целиком,
  модель остаётся unscaled до порога 837; только на 836 применяется шаг масштаба (fillScale<1); рост
  восстанавливает масштаб, затем подзаголовок, затем FULL на точных границах без осцилляции;
- `right cards Compressible: color modes, selected header rows/hide, palette columns/title, assignment, fallback row/column` —
  `ColorPickerCard` шаги HORIZONTAL FULL→NO_DETAILS (222 px)→HEX_ONLY (240 px) и обратно, вертикальные шаги
  режимов с положительным release; `SelectedColorsCard` узкий заголовок/скрытие заголовка; `PaletteCard`
  колонки (70 px) и скрытие заголовка; `AssignmentCard` шаги по обеим осям и reset; `FallbackButtonsPanel`
  ряд→столбец/скрытие плашки и MigLayout-порядок кнопок сверху вниз;
- `tables orchestrator: policy modes/visibility/fallback metrics/details applied outside Frame, round-trip` —
  ширина 1634 (FULL, все карточки видны, плашка скрыта) → 1500 (таблицы 658: NO_DETAILS при неподвижной
  вьюшке 792, палитра/назначение скрыты, плашка 3 кнопки, детали открывают скрытие «Цвет»/«Список») → 870 (таблицы 330: HEX_ONLY, узкий
  заголовок списка, столбец кнопок высотой 128) → повтор идемпотентен → возврат 1634 восстанавливает FULL,
  все карточки, скрытую плашку и нулевые метрики.

GUI-смоук Windows (реальный jar, временный `--out` `%TEMP%\kilo\stageb_gui2\`, окно
2474×1548 физ. = контент 1634×994 при ширине ячейки 810, вьюшка 792 с порогом 837, статус 31,
декорации 15×38; скриншоты `PrintWindow` и замеры строки акцентной линии/рамок модели):
- `01_full_1000.png` — полный: шапка FULL 78 (заголовок одной строкой + подзаголовок), все карточки FULL,
  модель в кадре, запас вьюшки 30 px;
- `02_reserve_980.png` — контент 980, запас 16 px, шапка FULL, модель того же пиксельного масштаба;
- `03_threshold_964.png` — контент 964, вьюшка ровно 837 (запас 0), шапка FULL, модель unscaled;
- `04_subtitle_hidden_960.png` — контент 960: подзаголовок исчез, шапка 66 (линия на строке 143 вместо 161),
  вьюшка выросла выше порога, модель unscaled;
- `05_header_collapsed_940.png` — контент 940: шапка целиком исчезла (акцентной линии нет, бренд/заголовок
  не видны), вьюшка 891, модель unscaled; справа — height-fallback плашка (палитра/назначение скрыты);
- `06_model_scaling_820.png` — контент 820 (<886): шапка collapsed, модель visibly меньше (масштаб ~752/837);
- `07_min_model_scaled_660.png` — контент 660: шапка collapsed, модель ещё меньше (масштаб ~611/837),
  правый столбец floorH-состояние;
- `08_expand_890_unscaled.png` — рост до 890: шапка остаётся collapsed, модель вернулась к unscaled масштабу;
- `09_expand_952_subtitle.png` — рост до 952 (граница NO_SUBTITLE): вернулся заголовок без подзаголовка
  (линия на строке 143), модель unscaled;
- `10_expand_964_full.png` — рост до 964 (граница FULL): вернулись подзаголовок и полная шапка (линия 161),
  модель unscaled; повторные переходы 964/960/940 без осцилляции;
- `11_narrow_870x900.png` — окно 870×900 (таблицы 330): шапка 508 без подзаголовка (порог 720), заголовок
  полный; карточка «Цвет» HEX_ONLY, узкий заголовок списка (<430), плашка фолбэка столбцом из 3 кнопок
  («Назначение цветов», «Палитра проекта», «Детали цвета»); модель в вьюшке 490 unscaled.
All screenshots inspected; заголовок на полной ширине не переносится (исправлено BUG-VC-04).

Ручные пункты macOS (статус: **ждёт пользователя**, Apple Silicon):
- [ ] `./build.sh` → Built; `./run_colorPicker.sh --test` → PASS 129/129.
- [ ] Запуск `./run_colorPicker.sh --out /tmp/kilo/stageb/colors.json` (временно, без реального файла),
  пристыкованное окно на полной ширине (ячейка 810/вьюшка 792): плавно уменьшать высоту окна и убедиться:
  сначала сжимается только 3D-вьюшка при неизменном пиксельном масштабе модели (свободный запас до
  порога 837); затем исчезает подзаголовок шапки и шапка становится ниже (66); затем исчезает вся шапка
  (фон/линия/бренд/заголовок, высота 0, вьюшка занимает верх); только после этого модель начинает
  уменьшаться; на минимуме окно не ниже контентного минимума, шапка не рисует фон.
- [ ] Обратное увеличение высоты: модель возвращается к прежнему масштабу, затем возвращается шапка без
  подзаголовка, затем подзаголовок и FULL; многократные переходы через границы без мигания/осцилляции.
- [ ] Сузить окно до 870×900: шапка без подзаголовка (720), заголовок полный (450 не достигнут), карточка
  «Цвет» HEX_ONLY, заголовок списка в две строки (<430), плашка фолбэка столбцом кнопок; на очень узкой
  ширине шапки проверить короткий заголовок (<450) и только знак (<260) на отдельной панели/в компактном
  режиме при необходимости; открыть «Палитра проекта»/«Детали цвета» — окна и возврат карточек работают.
- [ ] Смена темы WB↔dark при COLLAPSED/NO_SUBTITLE: шапка сохраняет состояние, после восстановления HTML
  заголовка использует цвет новой темы; шапка/плашка MigLayout без обрезания подписей на Retina.
- [ ] Отстыкованное окно (шапка над таблицами на всю ширину): горизонтальные пороги шапки работают,
  вертикальное сжатие таблиц/фолбэка не ломает столбец кнопок.

## 14. Декомпозиция окна, границы и окна карточек (этапы C/D, 30.12.2026)

Ветка `agent/2026-12-30-frame-decomposition` от `main` 90b973d; план
`.kilo/plans/1798583465452-colorpicker-adaptive-miglayout-icon.md`, этапы C и D. Итог:
`ColorPickerFrame` 868 → 255 строк (<400), новые роли `WindowLayoutOrchestrator`, `ColorTablesHost`,
`CardWindowsHost`, `WindowBoundsHost`, `WindowBoundsController`, `WindowShell` (один public-класс на
файл, конструкторная инъекция, без `*Helper/*Utils/*Manager`); `cmd /c build.bat` → Built;
`--test` → `SELF-TEST RESULT: PASS (134/134 tests)` (24 Domain, 16 Data, 88 Presentation,
6 ArchitectureGuard; после исправления порядка деградации по ширине 30.12.2026 — PASS 137/137,
91 Presentation, см. раздел 15), код 0. Багхунт — `docs/BUGS.md`, раздел «Багхунтинг декомпозиции окна
(30.12.2026)», `BUG-F-01` (HiDPI-границы экрана без двойного масштаба) и `BUG-F-02` (фикстура).

Новые проверки (5 в `PresentationSelfTest`, итого 88 presentation):
- `card windows host: three dialogs toggle/close policy/sync/dispose and disabled assignment variant` —
  `CardWindowsHost` создаёт три карточки-дубликата и три `CardWindowHost`; все закрыты на старте;
  toggle/setOpen идемпотентны, колбэки открытия срабатывают один раз; `closeRequested` закрывает через
  тот же путь; `closeUnavailable` закрывает только палитру/назначение/детали по доступности кнопок,
  оставляя разрешённые открытыми; `dispose` закрывает все без событий; `sync` обновляет HEX диалога
  «Цвет», цвет диалога палитры и тултип плитки назначения; вариант `allowAssignment=false` не создаёт
  окно назначения и безопасен для toggle/setOpen/sync/closeUnavailable/dispose.
- `WindowBoundsController: startup bounds restore saved/clamp and dock/compact plans with minimum` —
  старт docked без сохранённых (центр по рабочей области с insets `39,44,1650,1011`, минимум 886×938 и
  переданные контенты 1634×973), сохранённые с прижатием к правому краю `(128,100,1600,900)`, малые
  сохранённые расширяются до минимума высоты и прижимаются к `(0,0,900,838)`; compact без сохранённых
  `(442,38,844,1089)` и сохранённые `(828,379,900,738)`; планы `dockedBounds` с запомненными границами
  `(78,100,1650,1011)`, без цели — от текущей позиции `(78,50,1650,1011)`; `compactBounds`
  `(500,28,844,1089)`; минимумы и аргументы замера контента проверяются вместе с границами.
- `WindowBoundsHost: startup screen save, moved screen change, closed save, debounce 350 ms, dock remembered` —
  стартовый план сохраняет выбранный экран `Color LCD`, возвращает границы/минимум и меряет docked
  контент; повторный `persistScreenId` не пишет, смена конфигурации на `DELL` пишет один раз и повтор
  идемпотентен; `saveNow` сохраняет точные текущие границы; `scheduleSave(false)` не сохраняет;
  двойной `scheduleSave(true)` после debounce даёт одну запись последних границ (350 мс);
  `stopDebounce` отменяет отложенную запись; `planCompact(true)` запоминает docked-границы до сжатия,
  `planDocked` восстанавливает запомненный размер на позиции с прижатием к минимуму, а
  `planCompact(false)` не перезаписывает запомненное.
- `WindowBoundsHost: HiDPI screen bounds stay logical, no double transform scaling on restore/center` —
  конфигурация с логическим экраном 2560×1440 и масштабом 1.5: старт без сохранённых центрируется как
  `(455,6,1650,1011)`, сохранённые `(300,120,1400,1000)` восстанавливаются точно, выход за правый/нижний
  край прижимается к `(1160,440,1400,1000)`; регрессия BUG-F-01.
- `WindowLayoutOrchestrator: frame resize dispatches card modes/window close/fallback active/min/growth` —
  фейковый `WindowShell` + реальные `ColorTablesHost`/`CardWindowsHost`/`StandDockHost`: старт 1634×1400
  даёт FULL, все карточки видны, плашка скрыта, окна закрыты, запрос минимума шириной 870; на полной
  ширине открытые окна палитры/назначения закрываются политикой и кнопки гаснут; resize 1500 даёт
  NO_DETAILS, плашку, скрытие палитры/назначения, открытие палитры/назначения зажигает их кнопки, детали
  открываются и скрывают «Цвет»/«Список»; resize 870 даёт HEX_ONLY, вертикальную плашку и сохраняет
  детали при скрытых карточках, запрос минимума 870; возврат 1634 закрывает все окна/кнопки, скрывает
  плашку и возвращает видимость; `contentChanged` при 1634×700 растит окно до `requiredFullContentH`,
  обычный resize до 700 не вызывает `setBounds` и оставляет размер 700; одинаковый размер игнорируется.

Мигрированные проверки этапов A/B: те же ожидания поведения обращаются к новым владельцам —
`WindowBoundsController.contentBoundsOnScreen/restoreBoundsOnScreen/screenIndex`,
`WindowLayoutOrchestrator.dockedContentHeight`, `CardWindowsHost.syncCardWindows`; подписи проверок
обновлены с `ColorPickerFrame` на новые роли.

GUI-смоук Windows (реальный jar, временный `--out`, скриншоты
`C:\Users\HOME_PC\AppData\Local\Temp\kilo\stagec_gui\`, экран 3840×2160 физически / 2560×1440 логически,
масштаб 150%):
- docked старт `s1_00_startup.png` (шапка, 3D, четыре карточки); «Отстыковать» `s1_05_after_click.png` —
  главное окно сжалось до компактного ~842×1095, открылось окно визуализации `s1_05_dialog_1183550.png`,
  «Пристыковать» `s1_06_after_dock.png` вернуло `1629×1203` в `78,0` (запомненные docked-границы);
- компактные пороги `s2b_compact_700.png` (NO_DETAILS, плашка рядом) и `s2b_compact_430.png` (HEX_ONLY,
  шапка без подзаголовка, вертикальная плашка 3 кнопки), возврат docked `s2b_docked_back.png`;
- вертикальное сжатие/рост (контентные высоты 964/963/960/940/862/800/749/712 и обратно 886/952/964):
  `s1_v_*.png`/`vertical_sheet.png` — шапка полностью → исчезает заголовок/подзаголовок → шапка
  исчезает → модель масштабируется, обратный рост восстанавливает шапку и масштаб (порядок этапа B);
- горизонтальные пороги docked (исторические снимки до исправления порядка деградации 30.12.2026):
  `s1_h_1316.png` (1300 контент — тогда NO_DETAILS: у «Цвет» нет полей/деталей,
  плашка «Назначение цветов/Палитра проекта/Детали цвета» горизонтально), `s1_h_886_hex_only.png`
  (870 контент — HEX_ONLY, узкий заголовок списка, плашка столбцом), полный возврат `s1_sync_main_details_closed.png`;
- окна карточек из плашки: `s1_h_dialog_830x334_0.png` («Цвет»), `830x251_1` («Палитра проекта»),
  `830x311_2` («Назначение цветов окон 1–44»), главное после открытия деталей
  `s1_h_details_open_main.png` (скрыты «Цвет»/«Список», кнопки active); синхронизация/подсветка:
  клик свотча в диалоге палитры → `s1_sync_color_after_palette_click.png` (диалог цвета стал жёлтым),
  `s1_sync_main_details_closed.png` (main «Цвет»/список/3D жёлтые), клик слота ∞ в main →
  `s1_sync_palette_after_slot_click.png` (рамка подсветки в диалоге палитры перешла на ∞);
- темы: WB `s3b_alt_after.png` и dark `s4_dark_theme.png` — оба запуска открывают шапку/иконки/полный
  интерфейс, dark с прежними тёмными токенами; после смоука тема Preferences возвращена wildberries;
- размер/позиция: перемещение в `300,120,1400,1000` — немедленное чтение Preferences ещё старое,
  через 900 мс записаны `300,120,1400,1000`; закрытие `windowClosing` сохраняет те же границы и
  `screenId`; перезапуск исправленного jar восстановил ровно `300,120,1400,1000`; до исправления BUG-F-01
  тот же сценарий давал `300,0,1400,1000` (красный);
- Alt+Tab: `s3b_alt_before.png` → Alt+Tab в другое окно → Alt+Tab обратно →
  `s3b_alt_after.png`, процесс жив, модель рисуется (средняя яркость области модели 57,8 до/после);
- кнопки управления: `s3_controls_before.png` → «Остановить» (`s3_controls_stopped.png`, надпись стала
  «Продолжить») → «Вправо» (`s3_controls_right.png`, модель повернулась) → «Продолжить»
  (`s3_controls_resumed.png`); клики по кнопкам плашки/диалогам и карточкам выше.
Все скриншоты просмотрены; исключений в stdout/stderr нет; пользовательский `colors.json` не менялся.

Ручные пункты macOS (Apple Silicon, статус: **ждёт пользователя**; подробности — `tools/mac_check.md`,
раздел «Этап C/D (30.12.2026)»):
- [ ] `./build.sh` → Built; `./run_colorPicker.sh --test` → PASS 137/137 (24 Domain, 16 Data,
  91 Presentation, 6 ArchitectureGuard).
- [ ] `WindowBoundsController`/`WindowBoundsHost` на Retina (масштаб 2.0): старт без сохранённых
  центрируется по логическому экрану (не по уменьшенному вдвое), сохранённые границы восстанавливаются
  с прежним Y/позицией без прижатия к 0, resize/move сохраняются после debounce 350 мс и перезапуска,
  смена экрана сохраняет `screenId`, dock/undock возвращает запомненные docked-границы.
- [ ] `CardWindowsHost`: кнопки плашки открывают три независимых окна карточек (внешние 830/content 792),
  toggle/крестик скрывают без dispose, закрытие главного окна уничтожает все окна, окна синхронизированы
  с main в обе стороны (цвет/HSV, палитра, назначение, рамки подсветки), тема WB↔dark обновляет
  шапку/иконки/содержимое окон карточек, вариант `SHOW_ASSIGNMENT=false` не создаёт окно назначения.
- [ ] Вертикальное сжатие по-прежнему проверяется вручную на Apple Silicon: порядок запас вьюшки →
  подзаголовок → шапка целиком → масштаб модели и обратный рост без осцилляции; горизонтальные пороги
  FULL/NO_DETAILS/HEX_ONLY docked/compact; отстыковка/пристыковка и компактные окна.
- [ ] Alt+Tab/Cmd+Tab и кнопки управления вращением на Apple Silicon без регрессий; Compose в этап не
  входил.

## 15. Порядок деградации при ресайзе по ширине (30.12.2026)

Регрессия пользователя: при сужении окна сначала сжималась 3D-модель, а только затем панели справа
превращались в кнопки. Причина — старое ветвление `ColorPickerLayoutState.widths`: при `1332≤W<1634`
правая колонка держала 810 (таблицы 792 FULL), левая вьюшка сжималась `792→490`; при высоком кадре
пиксельный масштаб модели пропорционален ширине вьюшки (`threshold = unscaledHeightForWidth(viewWidth)`,
масштаб ∝ `threshold·fillScale`). Живой пробник до фикса (`%TEMP%\kilo\resizeorder\probe_before.txt`,
реальное окно, временный `--out`): 1634→view792/tables792/FULL/modelPx824; 1633→view791/modelPx823/tables792;
1620→view778/modelPx809/tables792/FULL; 1500→view658/modelPx685/tables792/FULL; 1332→view490/modelPx510/
tables792/FULL; 1300→tables760/NO_DETAILS/плашка только здесь. **Красный этап:** новые
`testResizeWidthOrderRegression` и `testResizeOrderEventFlowOrchestrator` падали до фикса (135/137 PASS —
`FAIL resize order: ...` на `W=1633 view stays full 792` и на событии 1620→NO_DETAILS), комбинированный
вертикальный тест проходил уже на старом коде (вертикальный порядок был верен).

Исправленная политика (`ColorPickerLayoutState`, константы `LEFT_FULL_CELL_WIDTH=810`,
`RIGHT_MIN_CELL_WIDTH=348`, `DOCKED_FULL_WIDTH=1634`, `DOCKED_RIGHT_ABSORB_MIN_WIDTH=1172`):
- `W≥1634`: обе колонки растут поровну, `(W−14)/2`;
- `1172≤W<1634`: левая ячейка 810 / вьюшка 792 неподвижны, правая ячейка `W−824` (810→348), таблицы
  `W−842` (792→330): FULL→NO_DETAILS на 1633 (таблицы 791), NO_DETAILS→HEX_ONLY на 1412/1411 (570/569),
  ряд→столбец кнопок на 1230/1229 (таблицы 388/387); порог модели и её пиксельный масштаб неизменны;
- `870≤W<1172`: правая ячейка 348 / таблицы 330 зафиксированы, левая ячейка `W−362` (810→508), вьюшка
  `W−380` (792→490); модель начинает масштабироваться только здесь (1171: view791/threshold823/modelPx823;
  1110: view730/threshold760; 870: view490/threshold510);
- `W<870`: клампится к минимуму 508/490 + 348/330; compact без вьюшки не менялся (минимум 366, таблицы≥330).

Вертикальный порядок подтверждён комбинированным тестом `testResizeVerticalOrderCombined` с реальными
высотами карточек и живым пробником (`probe_after.txt`): порог height-fallback правой колонки
`fullH+status+18−1` выше порога масштаба модели `threshold+status+18−1`, так как `fullH > threshold`
при полной ширине; при contentH975 плашка справа уже видна при шапке FULL и modelPx824; затем шапка
NO_SUBTITLE на 950, COLLAPSED на 900 (modelPx824), масштаб модели только с 870 (0.996; 820→0.936;
750→0.851; 650→0.729); свип вниз/вверх через границы без осцилляции.

Тесты (3 новых в `PresentationSelfTest`, всего **137/137**: 24 Domain, 16 Data, 91 Presentation,
6 ArchitectureGuard):
- `testResizeWidthOrderRegression` — границы 1634↔1633, 1412↔1411, 1230↔1229, 1172↔1171, 870↔869,
  прогрессия таблиц 792→330 при неизменной вьюшке 792 в диапазоне 1634..1172, ниже 1172 вьюшка
  792→490 при таблицах 330, метрики кнопок (ряд 116, столбец 363/306×32/10/pager128), компакт без
  изменений, неизменность порога/масштаба модели до 1172 и падение после; обновлены старые ожидания
  ширин (1633/1412/1411/1230/1229/1172/1171, 1500 вместо 1300 для NO_DETAILS).
- `testResizeVerticalOrderCombined` — реальные высоты карточек через `ColorTablesHost`/`ColorTablesPanel.
  measureHeights`, порог right height-fallback раньше масштаба модели, цепочка шапки
  FULL→NO_SUBTITLE→COLLAPSED→масштаб, инвариант «правая плашка уже в fallback, когда модель масштабируется»,
  свип вниз/вверх без осцилляции.
- `testResizeOrderEventFlowOrchestrator` — реальный `WindowLayoutOrchestrator`/`ColorTablesHost`/панели на
  фейковом окне: 1634→1620→1400→1172→1171→1200→1633→1634; на событии resize правая колонка деградирует
  синхронно (`ColorTablesHost.apply` до раскладки), вьюшка остаётся 792 до 1172, ниже 1172 сжимается;
  обратный рост восстанавливает вьюшку раньше правой колонки, затем FULL; три цикла без осцилляции.

GUI-смоук Windows после фикса (реальный `color-picker.jar`, временный `--out`, скриншоты
`%TEMP%\kilo\resizeorder\r_*.png`, протокол `smoke_log.txt`): горизонталь
1634/1633/1620/1500/1400/1230/1200/1172/1171/1110/870 — справа FULL→NO_DETAILS→HEX_ONLY и плашка
ряд→столбец деградируют первыми при вьюшке 792 и неизменном масштабе модели, ниже 1172 вьюшка сжимается
и модель масштабируется; вертикаль 1000/975/950/900/870 и обратный рост — плашка справа первой, затем
подзаголовок, шапка, масштаб, восстановление без осцилляции; окно палитры из плашки на 1400 открывается
(830×251) и остаётся синхронизированным; dock→undock→dock (компакт 842×1095, окно визуализации 504×504,
возврат 1648×1038); тема dark запускается; Preferences восстановлены к исходным, пользовательский
`colors.json` не менялся. Ручные пункты Apple Silicon — `tools/mac_check.md` раздел «Порядок деградации
при ресайзе по ширине (30.12.2026)»; багхунт — `docs/BUGS.md` раздел «Багхунтинг порядка деградации при
ресайзе (30.12.2026)», `BUG-R-01..02`.


## 16. Стартовый экранный режим, компактные отступы и перегородка (01.01.2027)

Ветка `agent/2027-01-01-mac-layout-divider-icon`; жалоба пользователя на Mac Retina 1512×982:
при каждом запуске слева большая 3D-визуализация, справа контролы схлопнуты (только HEX_ONLY «Цвет»,
список и плашка кнопок; палитра/назначение скрыты) из-за сохранённых ОС/устаревших границ ~1343×884 —
естественный пристыкованный контент 1634×973 не помещался в рабочую область 1512×944. Дополнительно
запрошены перегородка между секциями для ручного изменения ширины и иконка приложения macOS «вид сбоку»
как внутри приложения (на Windows ICO работает, в Dock macOS показывалась стандартная иконка Java).

Реализация:
- `ColorPickerLayoutState`: константы `VIEW_MIN_CELL_WIDTH=508`, `FULL_CONTROLS_MIN_WIDTH=1332`,
  `TABLES_COMPACT_GAP=2`; `splitWidths(contentW, leftCell)` (клэмп left 508..W−14−348, right получает
  остаток, таблицы/вьюшка из ячеек), `screenFitSplitLeftCell(contentW)=W−14−810`, чистый план
  `screenFit(docked, usableW, usableH, decoW, decoH, naturalW, naturalH, compactContentH)` (не активен
  для 1200×800/800×600/1366×768/узкого портрета; для 1512×982 логического экрана с usable 1512×944 и
  deco 0×28 → active 1512×862/910); перегрузка `solve(Input, Integer leftCell)`.
- Компактные отступы без скрытия контролов: `setCompactSpacing` у `ColorPickerCard` (border 6/4, vgap 4,
  FULL высота 258 вместо 272; `fullHeight()` учитывает режим), `SelectedColorsCard` (6/4, vgap 4 → 194),
  `PaletteCard` (вертикальные поля 4, title gap 2 → 173), `AssignmentCard` (6/4, vgap 2, скрыт strut
  заголовка, верхние поля групп 0, зазоры рядов 1 → 225), `ColorTablesPanel.setVerticalGap` через
  мутабельный `VerticalColumnLayout.gap`; `ColorTablesOrchestrator.setCompactSpacing` переключает все
  карточки и зазор; `tablesHeightForWidth(792)` 925→862, заголовки и кнопка «Очистить список» остаются
  видимыми (`testCompactSpacing`).
- Старт: `ColorPickerFrame` передаёт `boundsHost.startupUsableBounds()` в
  `WindowLayoutOrchestrator.prepareStartupLayout(usableArea)`; при active включаются компактные отступы,
  contentW=min(1634, usableW), contentH=компактная высота; `WindowBoundsController.startupBounds(...,
  screenFitPreferred=true)` игнорирует сжатые сохранённые границы (не вмещают полный контрол-план по
  ширине ≥1332 и высоте ≥compact height), принимает вмещающие с прижатием к рабочей области,
  ужимает слишком большие. `WindowBoundsHost.startupConfiguration()` возвращает конфигурацию окна,
  если её границы не совпадают ни с одним экраном среды (детерминизм headless-тестов на macOS).
- Перегородка: новый `SplitDivider` (14 px, курсор E_RESIZE, линия и ручка с 3 точками, тема UiTheme,
  MouseAdapter: press запоминает смещение захвата, drag вызывает `IntUnaryOperator`, release —
  `IntConsumer` коммита); `DockedColumnsLayout(IntFunction<Widths>)` раскладывает
  left|divider|tablesPane; `WindowLayoutOrchestrator.effectiveSplitLeftCell` (ручная позиция → экранный
  авто-сплит при W<1634 → null-авто), `widthsForLayout`, `moveDividerTo` (клэмп+relayout), сохранение
  в `DockStateRepository.loadDividerLeftCellWidth/saveDividerLeftCellWidth` (`PreferencesDockStateRepository`
  ключ `dividerLeftCellWidth`), загрузка в `prepareStartupLayout`; `ColorTablesHost.apply(..., leftCell)`
  и `ColorTablesOrchestrator.apply(..., leftCell)`.
- Иконка macOS: `AppIconFactory.MASTER_RESOURCE` (вид сбоку `app_icon_wb.png`) используется для
  `mac/tools/RenderIcon.java` по умолчанию (`createMasterIcon`), `mac/make-icon.sh` проверяет свежесть
  `assets/app_icon_wb.png` в jar; `ColorPickerApp.prepareMacDockIcon()` извлекает временный PNG мастера
  и ставит `apple.awt.application.icon` до AWT; `run_colorPicker.sh` на macOS запускает свежий
  `.app` (совпадает jar по `cmp`), иначе `java -Xdock:icon=... -jar`; `.app` собран через
  `sh mac/build-app.sh` (ICNS из вида сбоку, код 0, проверки CFBundleIconFile/cmp пройдены).

Фактические проверки (01.01.2027, Apple Silicon, macOS):
- `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (143/143 tests)`
  (24 Domain, 16 Data, 97 Presentation, 6 ArchitectureGuard); 6 новых тестов:
  `testScreenFitPlan` (1512×982 active, 1728×1117 inactive natural, 1728×982 wide-short active
  1634×862, 1200×800/800×600/1366×768/портрет inactive, undocked inactive),
  `testSplitWidthsAndSolve` (split 688/810 → таблицы 792 FULL/вьюшка 670, клампы 508/348, solve с
  leftCell не даёт fallback в отличие от авто-политики на 1512),
  `testCompactSpacing` (925→862, высоты карточек 258/194/173/225, заголовки палитры/назначения и кнопка
  очистки видны, возврат к 925), `testScreenFitStartupOrchestrator` (StubWindow 1512×982, сохранённые
  992×780 игнорируются, экранный план вписан в монитор, divider x=688, таблицы pane 810/panel 792,
  FULL, все 4 карточки видны, плашка скрыта), `testSplitDividerDragAndPersistence` (курсор/ширина 14,
  отрисовка пикселей линии/ручки, drag мышью 810→600, сохранение 600 один раз на release, relayout
  панелей 600/1020/1002 и FULL, клампы 508/1272 и HEX_ONLY/плашка на таблицах 330, reload сохранённой
  перегородки 600 после prepareStartupLayout), `testMacDockIconResource` (временный файл совпадает
  байт-в-байт с ресурсом `app_icon_wb.png`, `isMacOs`); расширен `testDockStateRepository` (round-trip
  ключа перегородки и очистка нулём).
- Живой запуск jar с `--out` во временный файл: лог старта показал `fit=true content=1512x910`,
  `plan=Rectangle[x=0,y=44,width=1512,height=938]`, окно реально 1512×938 в (0,44) (помещается в
  рабочую область 1512×944), больше не ужимается ОС до 1343×884/992×780.
- Собран `mac/dist/Mac Studio Color Picker.app` (`sh mac/build-app.sh` код 0, проверки бандла пройдены);
  запуск через `./run_colorPicker.sh --out ...` ушёл в бинарник бандла (процесс
  `.../Contents/MacOS/Mac Studio Color Picker`), окно 1512×938 в (0,44); `NSRunningApplication.icon`
  процесса = 1024 PNG «вид сбоку» с ∞ (совпадает с мастером внутри приложения), bundleId
  `ru.macstudio.colorpicker`.
- Ручные GUI-пункты (перетаскивание перегородки мышью, полный визуальный осмотр всех карточек на
  1512×982, иконка в реальном Dock/Finder, крошечные экраны) — `tools/mac_check.md`,
  раздел «Экранный старт, перегородка и иконка macOS (01.01.2027)» (статус: ждёт пользователя).

## Доработка 01.01.2027 (часть 2): персистентность окна и этапная деградация (145/145)

Ветка `agent/2027-01-01-layout-persistence-degradation` от `main`; фактические проверки:
- `./build.sh` → Built; `./run_colorPicker.sh --test` → стабильно `SELF-TEST RESULT: PASS (145/145 tests)`
  (4 прогона подряд): обновлены ожидания дефолтной перегородки 601/таблиц 879/вьюшки 583 и этапного
  height-fallback (палитра сворачивается первой, назначение остаётся видимым), вертикальные шаги
  `SelectedColorsCard` (зазор → масштаб грида → скрытие заголовка → откат), добавлены
  `testScreenFitStartupRestoresSavedBounds` (сохранённые 1360×832 в (54,61) восстанавливаются при
  активном screenFit, состояние NO_DETAILS/плашка 3 кнопки воспроизводится) и
  `testStagedHeightDegradationOrchestrator` (палитра одна кнопка → выбранные цвета поглощают дефицит →
  назначение последней), расширен `testWindowBoundsControllerStartupAndDockPlans` (screenFitPreferred
  восстанавливает сохранённые границы вместо замены экранным планом).
- Детерминированные формулы высот карточек (`AssignmentCard`, `ColorPickerCard`, `SelectedColorsCard`)
  устранили плавающий тест замера через `layoutTree` (BUG-MAC-UI-04).
- Живой запуск jar на Mac: сохранённые границы 1360×832 в (54,61) и перегородка 601 восстанавливаются
  после перезапуска (окно не разворачивается на весь экран); свежий профиль без сохранённых границ
  стартует экранным планом 1512×938 в (0,44) с перегородкой 601 (таблицы 879 FULL, вьюшка 583).
- Ручные GUI-пункты: изменение размера/положения окна и перезапуск; перетаскивание перегородки и
  перезапуск; вертикальное уменьшение окна (палитра одной кнопкой, затем сжатие грида выбранных
  цветов, затем вторая кнопка назначения) — `tools/mac_check.md`.

## Доработка 02.01.2027: горизонтальное сжатие карточки назначения (146/146)

Ветка `agent/2027-01-02-assignment-horizontal-scale` от `main`; уточнение пользователя: пустое поле
слева от плиток окон в `AssignmentCard` должно исчезать до уменьшения квадратиков цветов.
- Проверка `testAssignmentHorizontalElasticOrder`: карточка 879 px — колонка подписей углов 108 px,
  плитки полной ширины; 860 px — подпись сжалась до ~89 px (пустое поле уходит первым), ширина
  плиток не изменилась (±1 px); 792 px — подпись равна минимальной ширине текста (общий минимум
  по четырём углам), плитки уменьшились; возврат на 879 px восстанавливает поле и плитки.
- `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (146/146 tests)`.

## Доработка 02.01.2027: глубокое сжатие назначения и старт без вспышки окон (149/149)

Ветка `agent/2027-01-02-deep-compression-and-startup-flash` от `main`.
- `testAssignmentHorizontalDeepCompression`: 879 px — подписи видны, плитки 44 px, шаг 6; 800 px —
  подписи плиток скрыты; 600 px — плитки квадратные ~39×39, шаг ещё 6; 450 px — шаг <6 (сжатие
  промежутков после плиток), плитки меньше; 330 px — плитки ≤22×22 (около половины от 44), шаг 2,
  подписи углов компактные 20 px; возврат на 879 восстанавливает подписи/плитки/шаг.
- `testAssignmentVerticalDeepCompression`: уровни 3–6 скрывают надписи плиток и уменьшают высоту
  плиток/подписей 44→38→32→27→22, уровень 7 сжимает отступы, суммарно экономится >80 px; сброс
  восстанавливает 44 px и подписи.
- `testAssignmentWidthFallbackInlineCompression`: 1620 px (таблицы 778) — назначение видно сжатым,
  палитра свёрнута, плашка 2 кнопки; 1172 px (таблицы 330) — плитки ≤22 px, подписи скрыты,
  назначение всё ещё видно; полная ширина 879 восстанавливает подписи.
- `testCardWindowHost`: скрытый JDialog не создаётся до первого `setOpen(true)` (устранена вспышка
  отдельных окон при старте с нуля); `testStagedHeightDegradationOrchestrator` проверяет, что
  назначение сначала сжимает плитки (уровень ≥3), затем отступы (уровень 7) и только потом
  сворачивается в кнопку.
- `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (149/149 tests)`.

## Доработка 02.01.2027: подписи углов исчезают, правый отступ сжимается (149/149)

Ветка `agent/2027-01-02-assignment-label-collapse-margins` от `main`.
- `testAssignmentHorizontalElasticOrder`: 843 — подписи 72 (двухстрочные, видны), плитки полные;
  825 — пустое поле вокруг текста убрано, ширина колонки равна компактной однострочной подписи
  (~54), плитки полные 44 px; 800 — текст «УГОЛ» скрыт, колонка схлопывается, плитки по-прежнему
  полные и надписи плиток видны; 763 — колонка подписей 0, левый зазор 0, плитки полные; 700 —
  плитки начинают уменьшаться и теряют надписи; 879 — всё восстановлено.
- `testAssignmentHorizontalDeepCompression`: 580 — квадратные плитки без подписей углов, шаг 6;
  450/380 — плитки уменьшаются, затем шаг сетки сжимается 6→2; 330 — квадраты ~27×27 без надписей
  углов и плиток, правый отступ сетки меньше половины плитки (≤10 px).
- `testAssignmentWidthFallbackInlineCompression`: 778 — подписи углов скрыты/колонка сжата,
  плитки ещё полные; 330 — плитки ~27×27 и малый правый отступ; 879 — подписи и плитки восстановлены.
- `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (149/149 tests)`.

## Доработка 02.01.2027: мусорка вместо текстовой кнопки и плавный съезд кнопки очистки (150/150)

Ветка `agent/2027-01-02-selected-trash-button-slide` от `main`.
- `testSelectedClearButtonTrashAndSlide`: `TrashButton` 28×28, без текста, tooltip и accessible name
  содержат «Очистить список», фон полупрозрачный (alpha угла 40..239), штрихи иконки плотнее фона
  (alpha > alpha фона +20); на полной ширине кнопка справа в шапке; при вертикальных ступенях
  0→5 кнопка остаётся видимой (`isVisibleInTree`), на уровне 5 заголовок скрыт, кнопка ушла вниз
  (>15 px) в нижний правый угол тела (нижний зазор ≤6 px, правый край у края контента), клик
  очищает все выбранные цвета; `reset` возвращает заголовок и кнопку в шапку. Обновлены тесты
  `testSelectedColorsHeaderLayout` (поиск `TrashButton`, высота шапки по прямоугольникам) и
  `testCompactSpacing` (видимость `TrashButton`). `SelectedColorsCard` использует MigLayout-констрейнты
  с абсолютной позицией кнопки и Swing Timer-анимацию съезда вниз (180 мс, ease-out cubic).
- `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (150/150 tests)`.

## Уточнение 02.01.2027: плоская иерархия, мусорка справа сверху без съезда вниз (150/150)

Ветка `agent/2027-01-02-selected-button-pinned-corner` от `main`.
- `testSelectedClearButtonTrashPinnedTopRight`: заголовок, тело-грид и кнопка — прямые дети одной
  корневой MigLayout-панели (`trash.getParent() == title.getParent() == gridBody.getParent()`); кнопка
  28×28 без текста, tooltip/accessible name «Очистить список», фон полупрозрачный, иконка плотнее фона,
  клик очищает выбранные цвета; при вертикальных ступенях 0→5 кнопка остаётся видимой, на уровне 5
  заголовок скрыт, кнопка не уезжает вниз (`hiddenButtonY <= headerButtonY`, до верха карточки ≤4 px)
  и прижата вправо; reset восстанавливает шапку и кнопку.
- `testSelectedColorsHeaderLayout`: на узкой ширине 330 кнопка остаётся справа сверху в той же строке,
  заголовок целиком помещается, высота шапки равна широкой (второй строки больше нет). Анимация
  съезда вниз и константы `BUTTON_SLIDE_*`/`NARROW_TITLE_GAP` удалены.
- `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (150/150 tests)`.

## Уточнение 02.01.2027: равные малые отступы кнопки-мусорки (150/150)

Ветка `agent/2027-01-02-trash-button-corner-padding` от `main`.
- `BUTTON_CORNER_PADDING = SIDE_PADDING / 2` (7 px): кнопка очистки в правом верхнем углу корня имеет
  одинаковые отступы сверху и справа 7 px вместо прежних 2–6 сверху и 14 справа.
- `testSelectedClearButtonTrashPinnedTopRight`: проверяет `|topPadding - rightPadding| <= 1`,
  `rightPadding` в 5..8 px и `hiddenButtonY == headerButtonY` при скрытии заголовка.
- `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (150/150 tests)`.


## 17. Liquid Glass панель кнопок 3D на GL-движке (02.01.2027, 157/157)

Ветка `agent/2027-01-02-stand-liquid-glass-gl-implementation` от `main`; план
`.kilo/plans/2027-01-02-stand-floating-glass-controls.md` (шаги G1–G6, правки второго ревью);
подробности реализации — `colorPicker/AGENTS.md` §25.

- **Архитектура.** Панель и круглые кнопки рисуются тем же GL-кадром (`StandTargets.postTex/postFbo`
  RGBA8 GL_NEAREST, `StandShaders.UI_CONTROLS_FS` в `StandUiControlsRenderer`, композит пишет в
  `postFbo`, UI-проход — в `finalFbo`, один `readFrame`); вне `uOuter` фон копируется 1:1 сырым
  `texture(uPost, vUv)`. Swing-полоса удалена: `StandControlsBar` — не-Component владелец раскладки
  (гистерезис H/V), мыши (до логики drag/pick), клавиатуры/фокуса, тултипов, курсора и доступности;
  `StandDockHost` без `OverlayLayout`/`view`, панель — прямой ребёнок хоста/диалога. HUD «кадр N мс»
  показывается в `paintComponent` слева снизу `(10, getHeight()−10)` без Timer.
- **Политика раскладки** (`StandControlsLayoutState`): кнопки 44 px, radius 22, gap 10, padding 6,
  капсула 218×56, shadowMargin 8, edge 8, overlap allowance 8, hysteresis 4; H снизу по центру,
  V справа по центру при зазоре над моделью `0.08·H−8−56 < −8` (H≤699), возврат H при `≥ −4`
  (H≥750), форс V только при ширине <234; 800×840/800×760 по политике — H (V на 800×760 только
  форсом `layoutFor(VERTICAL,…)`/`--ui-controls V`); экранный старт 583×754 — H; минимум 490×466 — V.
- **Команды/состояние.** `SetUiControlsLayout`, `SetUiPointer`, `SetUiDocked`, `SetUiStyle`
  (`fromUiTheme()` — токены `UiTheme` в ARGB через `getRGB()`, shadow `0x73000000`),
  `StandUiControlsState` неизменяем; `Stop/Resume/SetDirection` ставят `dirty=true`, `SetUiPointer/Docked/Style`
  — только при смене; `StandProgram.setVec4Array` через `GL20.glUniform4fv`; `render(pose,palette,ui)`
  в `frame()` и `Snapshot`; `glFinish()` перед UI-проходом — барьер видимости Apple GL.
- **Тесты (новые/заменённый, итог 157/157 — 24 Domain, 17 Data, 110 Presentation, 6 Guard):**
  `testStandControlsLayoutState` (константы, H/V rect и центры, пороги/свипы без осцилляции, hit-test
  22 px, тултипы/имена, форс V при ширине <234); `testStandUiCommandsAndStyle` (записи `StandCommand`,
  токены `fromUiTheme`, неизменяемость состояния); `testStandUiShaderContract` (объявления и
  использование всех uniform, `sdRoundedBox`, `fwidth` до раннего выхода, ранний выход по `uOuter`,
  `.bgr` на входе/выходе, без `const vec3`, API рендера/таргетов, `dirty` в движке, `glFinish` перед
  UI-проходом, разбор `--ui-controls`); `testStandControlsInput` (press/release H/V → Stop/Resume/
  SetDirection/Step, dock → колбэк + SetUiDocked, press на кнопке не даёт Pick/Orbit, отпускание вне,
  пресс вне панели, `viewResized` только при смене + пересчёт hover по последнему курсору + сброс
  pressed, дедупликация hover → SetUiPointer, клавиши стрелки/Enter, 4 доступных ребёнка и
  `doAccessibleAction(0)`, тултипы, `applyTheme`/`send` при `engine==null`); `testStandControlsDockHostFlat`
  (панель — прямой ребёнок, нет `OverlayLayout`/`view`, preferred/min сохранены);
  заменён `testStandControlsBarFitsMinimumView`.
- **Проверки:** `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS
  (157/157 tests)`; `--stand-poster` WB и `--theme dark` → `Color check: 48/48 OK`,
  `White clip check: OK (0 clipped pixels)`. Пиксельная проверка G3 (`--ui-controls H` 800×840 и
  `--ui-controls V` 800×760 против постера без UI, вне `uOuter`, скрипт python3/PIL): max diff 0 в
  обоих случаях, внутри `uOuter` пиксели отличаются (≈14,3 тыс.); выполнена с `--no-bloom`
  последовательно, т.к. постеры с bloom на Apple GL не побитово воспроизводимы между процессами
  (даже база↔база: 243 px, ±6). PNG H/V визуально проверены (капсула с blur/кантом/тенью, круглые
  кнопки с SDF-иконками play/←/→/dock). Найден и исправлен дефект BUG-GL-01 (`glFinish` перед
  UI-проходом) — после фикса 6 прогонов подряд дают outside diff 0.
- **Ручные проверки macOS (пользователь):** раздел «Liquid Glass панель кнопок 3D» в
  `tools/mac_check.md`.

## 18. Ресурс параметров GL-панели, метрики и отсутствие магических чисел (02.01.2027, 157/157)

- **Ресурс и слои.** `assets/stand_controls.properties` (UTF-8, комментарии по-русски) хранит все
  настраиваемые параметры GL-панели кнопок 3D и панели визуализации: геометрию раскладки (`buttonDiameter=44`,
  `buttonGap=10`, `panelPadding=6`, `shadowMargin=8`, `edgeMargin=8`, `modelOverlapAllowance=8`,
  `hysteresisGap=4`), размеры панели (`panelPreferredWidth=480`, `panelPreferredHeight=420`,
  `panelMinWidth=490`, `panelMinHeight=466`), HUD (`hudMarginX=10`, `hudMarginBottom=10`, `hudMinFrameMs=0.1`),
  стиль (`blurRadius=14`, `shadowOffset=2`, `shadowBlur=6`, `capsuleRadius=28`, `lensWidth=12`, `lensShift=2.2`,
  `chromaShift=0.8`, `edgeFactor=0.55`, `borderWidth=1.1`, `borderStrength=0.65`, `iconStroke=0.08`,
  `activeRingInset=2.6`, `focusRingOffset=2.4`) и альфы/тень (`tintAlpha=150`, `borderAlpha=215`,
  `iconAlpha=240`, `shadowArgb=0x73000000`). Модель `domain.model.StandControlsMetrics` неизменяема,
  валидирует диапазоны, `defaults()` совпадает с ресурсом; порт `domain.port.StandControlsMetricsSource`;
  адаптер `data.asset.PropertiesStandControlsMetricsSource` проверяет полноту ключей, парсинг чисел и ARGB
  и бросает `StandControlsMetricsException` с понятным сообщением. `ColorPickerApp` загружает ресурс один раз
  (при ошибке — предупреждение в stderr и `defaults()`), метрики передаются конструкторами в
  `CliRunner`/`StandPosterRunner`, `ColorPickerFrame` → `StandDockHost` → `StandRenderPanel`/`StandControlsBar`/
  `StandControlsLayoutState`, `StandRenderEngine` → `StandSceneRenderer` → `StandUiControlsRenderer`.
- **Тесты.** `DataSelfTest.testStandControlsMetricsResource`: ресурс присутствует в classpath, парсится
  адаптером и равен `StandControlsMetrics.defaults()` (проверены все ожидаемые значения, включая 44/10/6/8/8/8/4,
  размеры панели, альфы и `shadowArgb`); отсутствующий ресурс, неполный набор ключей, нечисловое значение,
  значение вне диапазона модели и битый ARGB дают `StandControlsMetricsException`, fallback `defaults()` доступен.
  `PresentationSelfTest.testStandControlsCustomMetrics`: кастомные метрики (`60/12/8/10/10/10/6`, панель
  520×460/500×480, стиль/альфы) меняют капсулу 292×76, центры, hit-радиус 30, пороги/форс-V, preferred/min
  панели, ARGB `fromUiTheme(custom)`, команды стиля панели, layout bar/host; проверены конструкторы с метриками
  у движка/сцены/UI-рендерера/постер-раннера/CLI/окна/дока. `PresentationSelfTest.testStandControlsNoMagicNumbers`:
  скан новых классов (после удаления комментариев/строк и объявлений констант) не находит числовых литералов
  кроме 0/1, а формулы `UI_CONTROLS_FS` не содержат числовых литералов вне именованных `const float/int`.
- **Шейдер/рендер.** `StandUiControlsRenderer` передаёт стилевые параметры новыми uniforms (`uCapsuleRadius`,
  `uLensWidth`, `uLensShift`, `uChromaShift`, `uEdgeFactor`, `uBorderWidth`, `uBorderStrength`, `uIconStroke`,
  `uActiveRingInset`, `uFocusRingOffset`), `UI_CONTROLS_FS` использует именованные константы (веса 13 тапов blur,
  стекло, кнопки, иконки, hash, индексы цикла `INDEX_START/INDEX_STEP/BUTTON_COUNT`), `BUTTON_DIAMETER` заменён
  вычислением от радиуса кнопки `uButtons[i].z`; контракт `testStandUiShaderContract` обновлён и зелёный.
- **Проверки.** `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (157/157 tests)`
  (24 Domain, 17 Data, 110 Presentation, 6 ArchitectureGuard); `--stand-poster` WB и `--theme dark` →
  `Color check: 48/48 OK`, `White clip check: OK (0 clipped pixels)`; `--stand-poster ... --ui-controls H`
  (800×840) и `V` (800×760) с `--no-bloom` создают PNG, сравнение с базой без UI вне `uOuter` (python3/PIL):
  outside diff 0 (max diff 0), внутри панели пиксели отличаются.


## 19. Настоящий headless для `--test` без окон карточек (02.01.2027, 158/158)

- **Причина (BUG-MAC-UI-13).** Режим `--test` печатал «headless, no GUI», но не выставлял
  `java.awt.headless=true`; `PresentationSelfTest` создаёт настоящие `CardWindowsHost`/`CardWindowHost`
  с `owner=null` и вызывал `setOpen(true)`/`toggle...`, из-за чего `CardWindowHost.ensureWindow()` создавал
  немодальный `JDialog`, центрировал по экрану и делал `setVisible(true)` — на macOS поверх IDE и
  полноэкранного видео вспыхивали окна «Цвет», «Палитра проекта», «Назначение цветов окнам 1–44»
  (тайминги видео — `docs/BUGS.md`, BUG-MAC-UI-13).
- **Фикс.** `ColorPickerApp.main` разбирает `CliOptions` первым и в тестовом режиме вызывает
  `SelfTest.enableHeadlessMode()` (`java.awt.headless=true`, `apple.awt.UIElement=true`) до любых
  apple-свойств/иконки/сервисов и пропускает `prepareMacDockIcon`; `SelfTest.run()` и ветка `--test`
  в `CliRunner.run()` выставляют те же свойства до первого AWT/Swing-вызова. В остальных режимах поведение
  прежнее; `CardWindowHost.ensureWindow()` в headless возвращает `null` при `windowInitialized=true`.
- **Тесты.** Расширены `testCardWindowHost` и `testCardWindowsHostExtraction`: `GraphicsEnvironment.isHeadless()`
  истинно, после первого `setOpen(true)` `isWindowInitialized()` истинно, события open/close работают,
  `Window.getWindows().length==0` после каждого открытия/закрытия; добавлен `testHeadlessModeNoWindows` в конце
  `PresentationSelfTest` — ноль окон после всех предшествующих тестов и при одновременно открытых трёх окнах
  карточек, `Window.getWindows()` пуст после закрытия/dispose.
- **Проверки.** `./build.sh` → Built; `./run_colorPicker.sh --test` → `SELF-TEST RESULT: PASS (158/158 tests)`
  (24 Domain, 17 Data, 111 Presentation, 6 ArchitectureGuard), код 0; `--stand-poster` WB →
  `Color check: 48/48 OK`, `White clip check: OK`. Ручной пункт macOS — `tools/mac_check.md` раздел
  «Режим --test без всплывающих окон карточек».


## 20. Правки GL-панели кнопок и живого ресайза (02.01.2027)

- **Направление вращения (BUG-GL-02):** в `StandRenderEngine` знак `clockwise` приведён к смыслу UI:
  авто-вращение `yawWorld((clockwise ? AUTO_SPEED_DEG : -AUTO_SPEED_DEG) * dt)` и шаг
  `yawWorld(step.clockwise() ? STEP_DEG : -STEP_DEG)`; кнопка «Влево» шлёт `clockwise=false`
  (отрицательный yaw → передняя грань +X уходит влево), «Вправо» — `true` (вправо). В
  `testStandUiShaderContract` добавлены контрактные проверки обеих формул (совместно с
  `testStandDragDirection`: положительный yaw двигает +X вправо, и `testStandControlsInput`: кнопки
  шлют `SetDirection(false/true)`).
- **Живой ресайз на macOS (BUG-GL-03):** `StandRenderEngine.runLibgdx` создаёт анонимное приложение
  `Lwjgl3Application` с переопределённым `loop()` → `GlListener.runLoop()`: ручной `create()`, цикл
  60 fps (`LockSupport.parkNanos`, `deltaSeconds` из `nanoTime`), опрос команд в каждом кадре без
  `glfwPollEvents`/`glfwSwapBuffers`. `send()` больше не будит LibGDX через `Gdx.app.postRunnable`,
  `close()` ставит `closed` и join; очистка окна/рендерера остаётся штатной (`cleanupWindows` →
  `window.dispose`). Проверка контракта в `testStandUiShaderContract`: наличие `protected void loop()`,
  `glListener.runLoop()`, `LockSupport.parkNanos` и отсутствие `glfwPollEvents` в исходнике движка.
  Эмпирическая проверка на macOS (инструментированный прогон с отдельными Preferences/`--out`):
  во время перетаскивания угла окна 1,78 с пришло 30 `componentResized`, движок отрисовал 99 кадров
  всех 30 промежуточных размеров и heartbeat цикла шёл непрерывно; до фикса поток GL был заблокирован
  в `glfwPollEvents` 1,78 с и обработал очередь 99 команд только после остановки/отпускания.
- **Масштаб панели 0,75 (метрики):** значения `assets/stand_controls.properties` и
  `StandControlsMetrics.defaults()`: `buttonDiameter=33`, `buttonGap=8`, `panelPadding=5`,
  `shadowMargin=6`, `edgeMargin=6`, `modelOverlapAllowance=6`, `hysteresisGap=3` (капсула 166×43,
  порог H→V при высоте ≤537, V→H при ≥575, форс V при ширине <178); стиль `blurRadius=11`,
  `shadowBlur=5`, `capsuleRadius=21`, `lensWidth=9`, `lensShift=1.65`, `chromaShift=0.6`,
  `borderWidth=0.825`, `activeRingInset=1.95`, `focusRingOffset=1.8` (`shadowOffset=2`, альфы и
  `edgeFactor/borderStrength/iconStroke` — прежние доли). Обновлены ожидания
  `DataSelfTest.testStandControlsMetricsResource` и геометрия/пороги/hit-радиус в
  `PresentationSelfTest.testStandControlsLayoutState`.
- **Статусная строка (BUG-GL-04):** `StatusBarPanel.showCycle`/поля цикла удалены (справа внизу
  больше нет формулы `(N−1) mod M`); `ColorPickerFrame` не вызывает `showCycle`; подпись карточки
  назначения — «Цвета окон повторяются по кругу в порядке списка»; плашка цикла в карточке осталась.
  В тестах темы убраны вызовы `showCycle` и проверки второго компонента статусной строки.
- **Итог:** `./build.sh` → Built; `java -Djava.awt.headless=true -jar color-picker.jar --test` →
  `SELF-TEST RESULT: PASS (158/158 tests)`; `--stand-poster ... --ui-controls H --theme wildberries`
  → `Color check: 48/48 OK`; ветка `agent/2027-01-02-stand-controls-fixes`.
