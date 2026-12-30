# colorPicker: выделение палитры/назначения, крупный план 3D, краш при Alt+Tab (план v2 после ревью)

## 0. Правки по ревью

| # | Исходный план | Правка | Основание |
|---|---|---|---|
| 1 | Смоук «клик по пресету → рамка свотча + подсветка всех плиток этого цвета» | при активной роли ↓ плитки не подсвечиваются (решение пользователя); плитки проверять после выбора SMALL/другой роли | внутреннее противоречие плана |
| 2 | Поле кадра 4% со всех сторон | снизу `VIEW_FILL_MARGIN_BOTTOM=0.08`: `StandControlsBar` (32 px, alpha 210) лежит поверх кадра — 7% высоты при 466 px, «половина тени» ушла бы под полосу | техника |
| 3 | — | `onHsvSubmitted` — no-op, если все три поля равны показанным: `focusLost` при Alt+Tab/клике вне поля коммитит округлённые HSV, RGB уходит на ±1 (B2 #CB11AB → #CC10AD), рамка палитры исчезла бы без правки цвета | техника, 1 строка |
| 4 | `GLOW_MARGIN≈50–60`, `SHADOW_FRACTION≈0.5`, дуга ±30–40° «на глаз» | фиксированные константы и ожидаемые дистанции (§6) | техника |
| 5 | `setOnPickId`/`windowNumber` «оставить или удалить» | удалить `StandDockHost.setOnPickId`/`onPickId`; `StandRenderViewState.windowNumber` оставить (чистая функция, тест) | мёртвый код |
| 6 | Alt+Tab: диагностика общими словами | матрица 2×2, критерии доказательства, решение при устойчивом краше (§3) | техника |
| 7 | «Обновить тесты» | точный список; счётчик 113 → 115 (пересчитать по факту) | — |

## 1. Принятые решения пользователя (сохранены)

- «Нижний цвет» = роль `MainColorRole.BACKLIGHT` «Нижняя подсветка» ↓: правится по умолчанию при старте (выделение `MAIN(BACKLIGHT)`).
- Палитра проекта: рамка у пресета с RGB = текущему редактируемому цвету; изменённый цвет вне палитры — рамки нет.
- «Назначение цветов окнам 1–44»: рамки на **всех** плитках с RGB = редактируемому цвету; при правке ↓ (в т.ч. резерв пустого списка) — снимаются.
- Признак выделения — часть неизменяемого снимка `ColorPickerViewModel`; основная карточка и дубликаты в отдельных окнах получают его вместе; сохраняется при ресайзе/скрытии/toggle/открытии кнопкой.
- 3D: крупный план — модель + свечение снизу + ≈половина стола/«тени» ниже модели; бока тени могут обрезаться.

## 2. Факты кода (проверено)

- `ColorSelectionService.loadOrDefault()` оставляет `SwatchSelection.NONE`; `MainColorView.selected = st.isMainSelected(role)` → на старте рамки ↓ нет. Выделение в JSON не пишется (`ColorJsonMapper`), `StandPosterRunner` идёт тем же `loadOrDefault()` (на цвета постера не влияет).
- `PaletteSwatch` 64×44 (`PaintUtils.paintSwatch`, hover) не имеет `selected`/рамки; `PaletteCard.showColor(hsv)` лишь ищет совпадение в `selectedColor`.
- `AssignmentCard` держит локальные `selectedWindow`/`selectWindow`/`selectedWindow()` (+`scrollRectToVisible`); `WindowTile.setSelected` уже рисует ICE 2 px + белый кант 1 px; `update(vm)` выделение не применяет; `applyTheme()` → `update(lastVm)`.
- `ColorPickerFrame`: `standDockHost.setOnPickId(id → assignmentCard/dialogAssignmentCard.selectWindow(windowNumber(id)))`; `syncCardWindows(color, palette, assignment, vm)` и `render(vm)` обновляют HEX/HSV, `showColor(hsv)`, `update(vm)` — без выделения. `DISPOSE_ON_CLOSE`, `windowClosed → onClosed.run → System.exit(0)` — единственный выход из GUI.
- `StandDockHost.deliverPick` = `select(controller, clickTarget)` + `onPickId`: окна 2..45 → SMALL (резерв → MAIN(↓)), знаки → MAIN(роль), корпус/металл/подложки/щель/лента/стол → MAIN(↓), фон 0 → без изменений.
- `ColorPickerCard`: `focusLost` всех полей (HEX/RGB/HSV) вызывает commit; `onHsvSubmitted` всегда пересчитывает RGB из целочисленных процентов (`hsvToRgb`), HEX/RGB — только при изменении.
- `StandRenderEngine`: GUI-движок `fixedViewScale=true` → `setViewFillEnabled(true)` → `fillDistance`; постеры — `fitDistance`. ID-проход использует тот же `viewProj` (клон + flipY). Скрытое GLFW-окно 16×16 в потоке `stand-render`.
- `StandCamera.fillDistance`: 8 углов габарита + 96 точек диска r=360 (y=−7,2), каноническая поза (yaw 0°, pitch 15°), бисекция 48, поле 4%; зависит только от аспекта (кэш), `distance = max(base·zoom, R·1,05)`.
- `WindowsResizeGuard`: `GetWindowLongPtrW/SetWindowLongPtrW(GWLP_WNDPROC)` JNA-колбэком на все сообщения, `CallWindowProcW(previous,…)` в конец, `WM_GETMINMAXINFO → ptMinTrackSize = ceil(logical·dpi/96)`, восстановление в `WM_NCDESTROY`, идемпотентный `detach()`; подписка в `windowOpened` главного окна и окна визуализации; HWND ищется по PID + класс `SunAwtFrame/SunAwtDialog` + заголовок.
- Ассет: габарит (−145,−7,−145)…(145,147,145) = фикстура тестов; сфера габарита R=219,0.

## 3. Alt+Tab (P0): диагностика → фикс

**Оценка по коду.** Сигнатуры JNA корректны для x64 (`long` LRESULT, `Pointer` WPARAM/LPARAM, `StdCallCallback`), цепочка `CallWindowProcW` и восстановление в `WM_NCDESTROY` корректны, сильная ссылка на колбэк есть (`callback`), `detach()` не обращается к разрушенному окну — грубой логической ошибки нет. Но: (а) колбэк выполняется для *всех* сообщений HWND, а Alt+Tab — единственное после ресайза событие, когда Windows шлёт плотной серией `WM_ACTIVATEAPP/WM_NCACTIVATE/WM_ACTIVATE/WM_KILLFOCUS` (+`WM_GETMINMAXINFO` при активации/DWM) с вложенными `SendMessage` AWT↔EDT; (б) в app-image без консоли нативный сбой в `jnidispatch`/`awt.dll` выглядит как «исчезновение»; (в) после BUG-T8-01 Alt+Tab проверялся и работал — регрессия совпадает с `ce42b13/037ee14/58b0049`. Остальные кандидаты по коду безобидны: `GlListener.render` ловит `Throwable` и зовёт `Gdx.app.exit()` (останавливает движок, не процесс), `System.exit(0)` — только через `windowClosed`, таймеры `StandControlsBar`/SpaceMouse на активацию не реагируют. Вывод: главный подозреваемый — нативный путь колбэка guard; конкретный сбой статически не доказывается → сначала диагностика.

**3.1 Диагностика (матрица 2×2, до правки).** Переключатели: `-Dcolorpicker.resizeGuard=false` (временный no-op `attach`) и отсутствие ассета (временно переименовать `assets`, как в T4). Запуск из консоли: `runtime\bin\java.exe "-XX:ErrorFile=%TEMP%\kilo\alttab\hs_err_pid%p.log" -Xcheck:jni -Dcolorpicker.resizeGuard=<true|false> -jar color-picker.jar --out %TEMP%\kilo\alttab\colors.json` (stdout/stderr в файлы; после ≥10 Alt+Tab туда-обратно — код выхода процесса). Дополнительно `Get-WinEvent -FilterHashtable @{LogName='Application';ProviderName='Application Error'} -MaxEvents 10` (модуль сбоя: `jnidispatch`/`awt`/`lwjgl`/`ntdll`). Временный журнал через `java.util.logging` (удалить до коммита; `System.out/err` в presentation запрещён и в комментариях): в колбэке — коды `WM_ACTIVATEAPP 0x1C / WM_NCACTIVATE 0x86 / WM_ACTIVATE 6 / WM_SETFOCUS 7 / WM_KILLFOCUS 8 / WM_GETMINMAXINFO 0x24 / WM_NCDESTROY 0x82` и любой `Throwable`; в `ColorPickerFrame` — вход в `windowClosing/windowClosed`.
Критерии: код 0 + строка `windowClosed` → Java-путь закрытия (guard не виноват, искать источник `windowClosing`); `hs_err_pid` или код ≠ 0 (0xC0000005, 0xC0000409) → нативный сбой, поток/модуль из лога; краш исчезает при `resizeGuard=false` → виноват guard → 3.2; исчезает без ассета (guard включён) → GLFW/LibGDX-путь (`StandRenderEngine`), guard оставить как есть; остаётся при обоих выключенных → Swing/AWT-путь, протокол в `docs/BUGS.md` без фикса вслепую.

**3.2 Фикс guard (при подтверждении вины).**
- Заменить `SetWindowLongPtrW/CallWindowProcW` на `comctl32` `SetWindowSubclass/DefSubclassProc/RemoveWindowSubclass` (JNA `StdCallLibrary`, `W32APIOptions.DEFAULT_OPTIONS`; колбэк `long callback(Pointer hwnd, int msg, Pointer wParam, Pointer lParam, long id, Pointer refData)`; `uIdSubclass` — константа, `dwRefData` null; имена резолвятся благодаря манифесту Common-Controls v6 у java.exe/jpackage-лаунчера, при `UnsatisfiedLinkError` — ординалы 410/413/412 через `Function.getFunction("comctl32", ordinal, Function.ALT_CONVENTION)`).
- Порядок как в MFC: сначала `DefSubclassProc` (внутри `try/catch Throwable`, при исключении 0), затем только для `WM_GETMINMAXINFO` — `onGetMinMaxInfo` в `try/catch Throwable`; `WM_NCDESTROY` → `RemoveWindowSubclass`, `attached=false`, вернуть результат штатной цепочки; `detach()` → `RemoveWindowSubclass` строго один раз. Поля `hwnd/callback/attached` — `volatile`; весь `attach()` в `try/catch Throwable` (сбой JNA → guard выключен, минимум остаётся на Swing `setMinimumSize` + holder).
- Переключатель остаётся: `private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty("colorpicker.resizeGuard", "true"))` (static final — guard-тест не запрещает).
- Не трогать: `windowClosed/onClosed`, `physicalMinimum/applyMinimumTrackSize` (тесты), логический `setMinimumSize`, holder contentPane.
- Решение при устойчивом краше: если после фикса краш воспроизводится с включённым guard — дефолт `resizeGuard=false` (P0 «не крашится» важнее HiDPI-минимума P1 BUG-V-04), запись в `docs/BUGS.md`; возврат HiDPI-минимума — отдельная задача.

**3.3 Проверка.** ≥20 Alt+Tab туда-обратно: главное окно; отстыкованное окно визуализации; открытые окна «Цвет»/«Палитра»/«Назначение»; свернуть/развернуть; ресайз до упора после возврата (минимум держится, окно 884×788 при таблицах 330); процесс жив, `--out`-файл без неожиданной записи (focusLost с неизменёнными полями не сохраняет — §4.2).

## 4. Стартовое выделение ↓ и защита от ложной правки

1. `ColorSelectionService.loadOrDefault()`: во всех трёх исходах (загружено / нет файла / ошибка) после присвоения `state` — `state.selectMain(state.activeMainRole())` (на старте `BACKLIGHT`); файл не писать; javadoc «после загрузки выделена активная основная роль (по умолчанию BACKLIGHT)». `SwatchSelection` не менять (класс по-прежнему `NONE` по умолчанию; javadoc дополнить). Инварианты: `editingMain()` и цель правки не меняются (NONE и MAIN правят активную роль), `clearPending` на старте нечего сбрасывать, `onClear`/`onRemove` → NONE → правка возвращается к ↓.
2. `ColorPickerController.onHsvSubmitted`: после `readClamped` если `h == Math.round(hsv.hue()) && s == Math.round(hsv.saturation()*100f) && v == Math.round(hsv.value()*100f)` → вернуть без `editSelectedSlot`/render/сохранения (правка хотя бы одного поля работает как раньше).
3. Тесты: `DomainSelfTest.testServices` (стр. 810/820 → `MAIN` + `isMainSelected(BACKLIGHT)`); `PresentationSelfTest.testControllerInitial` (4124/4129/4155 → выделен только ↓, `mainSelected()`=true; имя «…BACKLIGHT MAIN selected at start»).

## 5. Выделение палитры и назначения

**5.1 Домен (новые классы).**

| Класс | Слой | API |
|---|---|---|
| `HighlightState` (record) | domain.model | `HighlightState(int paletteIndex, List<Integer> highlightedWindows)`; `NONE`, `ofPalette(int)`, `ofWindows(Collection<Integer>)`, `merge(HighlightState)` (индекс — первый ≥ 0, окна — отсортированное объединение), `isPaletteHighlighted()`, `isWindowHighlighted(int)`; валидация `paletteIndex ≥ −1`, окна 1..44, иначе `IllegalArgumentException`; список `List.copyOf` |
| `HighlightPolicy` (interface) | domain.service | `HighlightState highlight(Context ctx)`; вложенный `record Context(AppColor editedColor, ColorState state, List<AppColor> palette, List<Assignment.Entry> assignment)` + `boolean editsMainRole(MainColorRole role)` = `!state.isNewSelected() && state.smallSelectedIndex() < 0 && state.activeMainRole() == role` |
| `PaletteHighlightPolicy` | domain.service | первый `i` с `palette[i].sameRgb(editedColor)`, иначе −1 (пустая палитра → −1, дубликаты → первый) |
| `AssignmentHighlightPolicy` | domain.service | `editsMainRole(BACKLIGHT)` → пусто; иначе все `entry.window()` с `entry.color().sameRgb(editedColor)` |
| `HighlightService` | domain.service | `HighlightService()` = `[PaletteHighlightPolicy, AssignmentHighlightPolicy]`; `HighlightService(List<HighlightPolicy>)`; `HighlightState state(Context)` — свёртка `merge` по порядку списка |

Только `java.util` + домен; static-полей нет (guard запрещает `static … Service`). GoF: Immutable Snapshot (`HighlightState` в VM), Strategy + цепочка политик (OCP/DIP — новая правило = новая политика без правки контроллера/вьюх), Observer (один `render()` → все карточки).

**5.2 Контроллер/VM.** `ColorPickerViewModel` — последний компонент `HighlightState highlight` (compact-ctor: null → `NONE`). `ColorPickerController` — новый ctor `(selection, paletteService, assignmentService, loadResult, HighlightService)`; 4-аргументный делегирует с `new HighlightService()` (тесты, `StandPosterRunner`, `ColorPickerApp` не меняются); `buildViewModel()` добавляет `highlightService.state(new Context(selection.editTargetColor(), st, paletteService.all(), entries))`. Пересборка VM на каждом действии уже есть → выделение меняется/снимается при любой правке, выборе слота, изменении списка.

**5.3 Правила (сводка).**

| Состояние | editedColor | Палитра (рамка) | Назначение (рамки плиток) |
|---|---|---|---|
| Старт, `MAIN(↓)`, `NONE` при активной ↓ | цвет ↓ | первый пресет с тем же RGB, иначе −1 | нет |
| `MAIN(∞ ∯ ∇² ∂)`, `NONE` при активной другой роли | цвет роли | то же | все окна, чей цвет совпадает по RGB (дубликаты — все) |
| `SMALL(i)` | цвет списка i | то же | все окна этого цвета |
| `NEW` (pending) | pending-цвет | то же | окна с цветом == pending |
| Пустой список (резерв), правится ↓ | цвет ↓ | пресет ↓ | нет (правило ↓ приоритетно) |
| Пустой список, правится другая роль | цвет роли | пресет роли | все 44, если цвета совпали по RGB |
| Клик по фону 3D (id 0) | без изменений | без изменений | без изменений |
| Клик по окну 3D (список непуст) → `SMALL(i)`; знак → `MAIN(роль)`; корпус/стол/щель/лента/подложки или окно при пустом списке → `MAIN(↓)` | по цели | пересчёт | пересчёт (для ↓ — пусто) |

Совпадение — только по RGB (`sameRgb`), не по `equals`-метке; HSV-поля больше не сдвигают RGB (§4.2).

**5.4 Вьюхи.**
- `PaletteSwatch`: `setSelected(boolean)`/`isSelected()`; в `paintComponent` после `paintSwatch` при selected — ICE 2 px `rr(1.5,1.5,w−3,h−3,8)` + белый alpha 200 1 px `rr(4,4,w−8,h−8,6)` (стиль `WindowTile`), hover совместим; размер 64×44 не менять; цвета из токенов (`UiTheme.ice()`).
- `PaletteCard`: поле `highlightedPresetIndex=-1`; `showHighlight(int idx)` (idx вне 0..n−1 → −1; ставит `selected` нужному свотчу, снимает с остальных, `repaint()` при изменении); `highlightedPresetIndex()`.
- `AssignmentCard`: удалить `selectedWindow`, `selectWindow`, `selectedWindow()`; в `update(vm)` — `tile.setSelected(vm.highlight().isWindowHighlighted(i+1))` (`setSelected` идемпотентен).
- `ColorPickerFrame`: удалить блок `standDockHost.setOnPickId(...)` (стр. 234–244); в `render(vm)` — `paletteCard.showHighlight(vm.highlight().paletteIndex())`; в `syncCardWindows(...)` — `dialogPalette.showHighlight(vm.highlight().paletteIndex())` (`dialogAssignment.update(vm)` уже применит). `StandDockHost`: удалить `setOnPickId`/`onPickId`, `deliverPick` = `select(controller, pick.target())`; комментарий `clickTarget` («фон не меняет выбор и подсветку»).
- Сохранение: выделение живёт в VM и флагах компонентов (`PaletteSwatch.selected`, `WindowTile.selected`), карточки не пересоздаются; `CardWindowHost` прячет окно без dispose, а `syncCardWindows` выполняется на каждом `render()` независимо от видимости → после toggle/скрытия/ресайза/открытия кнопкой и в других окнах состояние актуально.

## 6. Крупный план 3D: модель + свечение снизу + половина стола

**6.1 Геометрия (проверено).** Каноническая поза yaw 0°, pitch 15°: `back=(cos15°,sin15°,0)`, `right=(0,0,−1)`, `up=(−sin15°,cos15°,0)`; камера со стороны +X. «Вниз экрана» = к камере: `y_cam=(p−c)·up=−sin15°·p.x+cos15°·(p.y−c.y)`, минимум у точек стола с максимальным `x`. `x_cam`/`y_cam` от дистанции не зависят, только глубина; дальний край стола (−X) на экране ниже верха модели (NDC 0,05 против 0,41), т.е. виден за моделью, а не над ней.

**6.2 `StandCamera`.**
- Константы: `GLOW_MARGIN_MM=55f`, `SHADOW_FRACTION=0.5f`, `SHADOW_ARC_DEG=36f`, `SHADOW_ARC_STEPS=12`, `GLOW_RING_SAMPLES=96`, `VIEW_FILL_MARGIN=0.04f` (X и верх), `VIEW_FILL_MARGIN_BOTTOM=0.08f`.
- `glowRadius(min,max) = max(|min.x|,|max.x|,|min.z|,|max.z|) + GLOW_MARGIN_MM` → 200 мм; `shadowRadius = glow + (TABLE_RADIUS − glow)·SHADOW_FRACTION` → 280 мм. Кольцо-проекция щели 150–220 мм: при узких кадрах внешний край (200–220) обрезается по бокам — допустимо (решение пользователя).
- `public static float[][] fillSamples(min,max)`: 8 углов габарита; кольцо `glowRadius` на `TABLE_Y` (96 точек вокруг начала координат — центр стола); дуга `shadowRadius` на `TABLE_Y`, углы −36°…+36° вокруг +X (горизонтальная проекция `back` канонической позы), 13 точек шаг 6°.
- `fillFits`: `|x/w| ≤ 1−2·0.04`, `y/w ≤ 1−2·0.04`, `y/w ≥ −(1−2·0.08)`; бисекция 48 и кэш по аспекту без изменений. `fillDistance` — единственная точка изменения; `viewProj`/ID-проход (`pick`, `signPickRadius`) те же.

**6.3 Ожидания (фикстура = ассет).** Нижняя граница (полу-тьма θ=0) от аспекта не зависит → d = 968,5; бока (кольцо R=200) связывают только узкие кадры.

| Кадр | d (±1) | связывает | модель по углам ±145 | сфера габарита | полу-тьма θ=0 | кольцо max\|x\| |
|---|---|---|---|---|---|---|
| 490×466 | 968,5 | низ | ≈305 px (62%) | 393 px | y=429 (0,92·466) | ±193 px (NDC 0,79) |
| 792×847 | 968,5 | низ | ≈554 px (70%) | 715 px | y=779 | ±350 px (0,884) |
| 1200×466 | 968,5 | низ | ≈305 px | 393 px | y=429 | ±193 px |
| 980×932, 1584×1694 | 968,5 | низ | ×2 | 786 / 1430 px | 858 | ×2 |
| 490×900 | 1589 | бока | ≈337 px (69%) | 463 px | выше 0,92·900 | ±226 px (0,92 — граница) |

При 490×466: верх модели y≈138 (NDC 0,408), низ модели y≈357, кольцо свечения y≈383, полоса кнопок 434–466 — полу-тьма видна над полосой. Диск r=360: боковые точки (±90°) → |x_ndc|≈1,49 (вне кадра), ближний край → y_ndc≈−1,09 (вне). Было: d=1411,5, модель 201 px → модель в 1,5–1,7 раза крупнее.

**6.4 Влияние.** Поворот (`yawWorld`), наклон, панорама дистанцию не меняют (как раньше; габарит симметричен ±145 — «дыхания» нет); зум — множитель 0,45…2,5 и пол `R·1,05` как раньше; аспект — единственный вход (HiDPI×2 — тот же аспект → ×2 пиксели; `cappedSize` >5 Мп слегка меняет аспект → пересчёт по кэшу). ID-клики — тот же `viewProj`. Постеры (`fixedViewScale=false` → `fitDistance`) и `Color check: 48/48 OK` не меняются.

## 7. Тесты, документы, проверки, git

**Тесты (SelfTest, счётчик = число `test(...)`): 113 → 115 — 23 Domain, 15 Data, 71 Presentation, 6 Guard.**
- Domain: `testServices` — старт `MAIN(BACKLIGHT)`; новый `testHighlightPolicies` («highlight: HighlightState value object, palette/assignment policies, service merge»): валидация (−2, окно 0/45 → IAE), `NONE`, `merge`; палитра — пресет → индекс, пользовательский → −1, пустая → −1, дубликат → первый; назначение — список [A1,B2,B2]: `SMALL(1)` → окна 2,5,…,44 (15), `SMALL(0)` → 1,4,…,43, `MAIN(↓)`/`NONE`+↓ → пусто, `MAIN(∞)` с цветом B2 → те же 15, `NEW` pending B2 → те же 15, резерв + роль с цветом ↓ → все 44; `HighlightService()` = палитра ⊕ назначение.
- Presentation: `testControllerInitial` (переименовать) — `mainSelected()`=true, выделен только ↓, `highlight()`: fresh → индекс 0 (A1) и окна пусты, existing → индекс 6 (B1); `testAssignmentWindowSelection` → «assignment highlight follows edited color…»: резерв + клик id 5 → `MAIN(↓)`, после `card.update(vm)` плиток нет; список [A1,B2] + клик id 3 → `SMALL(1)`, рамки на окнах цвета B2 и только они; клик id 46 (`MAIN(∞)`) → рамки по цвету ∞; клик ↓ → рамки сняты; клик по фону id 0 → `highlight()` без изменений, сохранений нет; удалить проверки `selectWindow(17)`/скролла/`reported`, оставив отрисовку плитки (ICE/кант); `testPaletteCardColorPicker` без изменений; новый `testPaletteHighlight` («palette card highlight: swatch selected paint ICE + inner light, showHighlight index, custom → none»): `showHighlight(5)` → свотч 5 `isSelected()`, остальные false, размер 64×44, ICE-пиксели > 10 и светлый кант > 3 против обычного, `showHighlight(-1)` снимает; `testDialogCardSync` — после `syncCardWindows` с VM, где highlight = (индекс, окна), диалоговые свотч/плитки выделены, `CardWindowHost.setOpen(false/true)` и повторный sync сохраняют выделение; `testControllerFields` — `onHsvSubmitted("310","92","80")` при показанных значениях B2 не меняет `editedColor()` (код `B2`), `hsv()` и `repo.saves`; `testStandAdaptiveFillScale` → «stand: close-up fill keeps model corners, glow ring and half-shadow arc inside frame, disk no longer fits, isotropic»: `fillDistance(490/466) < fitDistance(490/466)`, d из §6.3, все `fillSamples` внутри полей (низ 8%), точки диска ±90° вне `[marginX; w−marginX]`, полу-тьма θ=0 на y=0,92·h±1 (низ) / выше (490×900), кольцо max|x| = 0,92·w/2±1 при 490×900, изотропия <1e-3, центр в центре, HiDPI×2 удвоение, 792×847 сфера > 1,3× минимальной и ≥260 px, zoom 0,5 удваивает, постерная `fitDistance` неизменна; `testWindowMinimumSize` — имя «…subclass-based», математика `physicalMinimum/applyMinimumTrackSize` та же; хелпер `standVm` — добавить `HighlightState.NONE`.

**Документы.** `AGENTS.md`: §5 (стартовое выделение ↓, `HighlightState`/политики, правило подсветки палитры/назначения), §6 (115 и описания), §9 (стр. 377–378: клик по 3D → правило, удалить `setOnPickId`/`selectWindow`), §13 (стр. 764 масштаб → крупный план; guard → subclass), новый §14 «Доработка 29.12.2026: выделение, крупный план, Alt+Tab». `README.md`: стр. 179/187, 444–467 (старт ↓), 489, 795 («по умолчанию NONE» → сервис выделяет ↓), 1167/1232 (счётчик), вьюшка крупным планом. `ARCHITECTURE.md`: §2 дерево (новые классы), §4 (стартовое выделение), §5 (VM + `HighlightState`), §7 (стр. 498–501: `Pick` → только `select`; камера), §10 (стр. 656). `TESTING.md` (счётчик, имена/содержание тестов), `BUILD.md` (стр. 104/163/166/256/286 — счётчик), `tools/mac_check.md` (ручные: старт ↓, рамки, крупный план). `docs/BUGS.md`: `BUG-H-01` Alt+Tab P0 (протокол 3.1, фикс, доказательство), `BUG-H-02` старт ↓ и выделение (feat), `BUG-H-03` крупный план (замеры §6.3), `BUG-H-04` HSV focusLost ±1.

**Проверка.** `cmd /c build.bat` → Built; `runtime\bin\java.exe "-Djava.awt.headless=true" -jar color-picker.jar --test` → `SELF-TEST RESULT: PASS (115/115 tests)` (пересчитать по факту), ArchitectureGuard 6/6; постеры WB/dark → `Color check: 48/48 OK`, `White clip check: OK`; GUI-смоук `--out %TEMP%\kilo\smoke\colors.json`: старт — рамка ↓, рамка пресета ↓ в палитре, плитки без рамок; клик слота списка → рамки на всех окнах этого цвета и на пресете (если цвет из палитры); клик ↓ → рамки плиток сняты, рамка пресета ↓ осталась; правка пикера/HEX/RGB/HSV → обе рамки пересчитаны (цвет вне палитры — рамки палитры нет); клик по окну 3D при непустом списке → рамки всех окон этого цвета, по фону — без изменений; сжатие окна, toggle/открытие «Палитра»/«Назначение» кнопкой — выделение в окнах то же; вьюшка — модель крупно, свечение снизу, полстола до полосы кнопок; Alt+Tab ≥20 раз — процесс жив.

**Git.** Ветка от `main` `agent/2026-12-29-highlight-closeup-alttab`; коммиты `--no-gpg-sign`: `fix(windows): subclass-based WM_GETMINMAXINFO guard`, `feat: startup BACKLIGHT selection, HighlightState/policies, palette and assignment frames`, `feat(stand): close-up camera framing`, `test: …`, `docs: …`; `git push origin <ветка>`, merge `--no-ff` в `main`.
