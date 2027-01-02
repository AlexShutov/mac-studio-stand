# План: плавающая Liquid Glass-панель кнопок 3D-вьюшки в GL-движке (вариант B) — после ревью

Статус: ревью выполнено 02.01.2027, код приложения не менялся (прототип проверен и откатан). Основной вариант — **B: панель и круглые кнопки рисует GL-движок LibGDX в кадре, без Swing-вьюшки/constraint-layout**; A (Swing/MigLayout-оверлей) — резерв, §8. Проект `colorPicker`: Java 17, Swing/FlatLaf 3.8, LibGDX 1.14.2/LWJGL 3.3.3, GLSL `#version 330 core`. Исследование: `colorPicker/docs/research_liquid_glass_media_player.pdf` (план-файл — источник истины, PDF не перегенерировать).

## 0. Правки по ревью (минимальные отклонения от прежнего §9.9)

| № | Было | Стало | Основание (одной фразой) |
|---|---|---|---|
| 1 | `StandControlsLayoutPolicy` | `StandControlsLayoutState` | По словарю ролей AGENTS §3 `*Policy` ∈ `domain.service`; чистая политика вьюшки — роль `*State` в `presentation.controller` (аналог `ColorPickerLayoutState`). |
| 2 | Ввод/focus/тултипы/доступность внутри `StandRenderPanel` | Отдельный **не-Component** `StandControlsBar` (`presentation.view`), панель — только тонкие хуки | `StandRenderPanel` уже 452 строки; наращивание ролями = god-класс (AGENTS §4). |
| 3 | `uVisible=0` копирует фон для постеров | Без `layout` UI-проход пропускается: композит → `finalFbo` напрямую (как сейчас); программа UI компилируется при создании рендерера | Постеры бит-в-бит прежние, проверка GLSL в `--stand-poster` сохраняется, нет лишнего прохода. |
| 4 | `uButtons[4]` без API | Добавлен `StandProgram.setVec4Array(String,float[])` → `GL20.glUniform4fv` | Пропущенная зависимость: в `StandProgram` нет сеттера для `vec4[]`. |
| 5 | Физические координаты считает шейдер из `layout` + `uScale` | Физические rect/центры считает Java (рендер) по формуле `bufferX/bufferY` (`x·frameW/viewW`); `uScale=min(frameW/viewW, frameH/viewH)` — только радиусы/толщины | Точное совпадение hit-test (Java) и рисунка при дробном DPR и капе 5 Мп. |
| 6 | Tab/Shift+Tab между кнопками (`setFocusTraversalKeysEnabled(false)`); «гибрид со скрытыми Swing-кнопками» | ←/→/↑/↓ (roving-focus) циклично меняют `focusButton`, Enter/Space активируют; Tab не перехватывается; доступность — `AccessibleContext` панели с 4 детьми (`PUSH_BUTTON` + `AccessibleAction`) | Иначе ловушка фокуса и «мёртвые» Swing-кнопки вне раскладки. |
| 7 | stats «кадр N мс»: GL-атлас глифов / убрать / тултип | HUD-подпись Java2D слева сверху кадра (вне капсулы), без Timer | GL-текст — лишняя зависимость; подпись и так рисуется Swing поверх кадра (HINT). |
| 8 | Тултип dock «…или во вкладке» | «Показывать визуализацию в отдельном окне» / «Вернуть визуализацию в главное окно» | Вкладок в окне нет. |
| 9 | `StandDockHost` держит `view`-обёртку | `view` удалён: `panel` напрямую в хосте/диалоге | Плоская иерархия без пустой обёртки. |
| 10 | `frame()`/`Snapshot`: сначала `render()`, затем `renderUiControls()` | Один путь `render(pose, palette, uiState\|null)` | Исключает чтение устаревшего `finalFbo` при непарном вызове. |
| 11 | Ранний выход по SDF до `fwidth` | Производные считаются до ветвления | GLSL: `fwidth` в non-uniform flow не определён. |
| 12 | Визуал H/V «через harness/ручной запуск» | CLI `--stand-poster … --ui-controls H\|V` | Воспроизводимая проверка: вне `uOuter` пиксельно 1:1 с постером без UI. |
| 13 | `SetUiStyle` собирается в `StandRenderPanel` | Фабрика `StandCommand.SetUiStyle.fromUiTheme()` | Один маппинг токенов для GUI и постера. |

Проверено ревью и **оставлено как есть** (верно по коду): топ-даун координаты = `gl_FragCoord.xy` (композит переворачивает сцену через `suv=(vUv.x,1−vUv.y)`, `glReadPixels` читает снизу → строка 0 = верх кадра); `postTex` хранит BGR (`COMPOSITE_FS` пишет `vec4(col.b,col.g,col.r,1)`); UV-смещения `(dx/W, +dy/H)`; гистерезис и все пороги; BGR-конверсия `.bgr`; `Stop/Resume/SetDirection` обязаны ставить `dirty=true`.

## 1. Задача и принятые решения

1. Заменить нижнюю Swing-полосу (`StandControlsBar` на `FlowLayout`, `OverlayLayout`) плавающей капсулой в стиле WMP/macOS Liquid Glass: круглые кнопки «Остановить/Продолжить», «Влево», «Вправо», «Отстыковать/Пристыковать».
2. HORIZONTAL (по умолчанию) — снизу по центру поверх кадра; при сжатии только по ширине остаётся снизу. VERTICAL — справа внутри вьюшки по центру, когда при вертикальном сжатии капсула начинает перекрывать модель; рост возвращает H; гистерезис без осцилляции.
3. Панель — часть GL-кадра (один `readFrame`), ни отдельной Swing-вьюшки, ни constraint-layout; 3D-рендер/камера/масштаб (`fillDistance`, `unscaledHeightForWidth`), `StandCommand` прежних типов, SpaceMouse, пики, drag не меняются.
4. Стиль: blur реального кадра, линза/хроматика по кромке, блик/rim/кант/тень/шум; цвета только токены `UiTheme` + алгоритмические белые/чёрные alpha.
5. Решения по открытым вопросам: доступность — свой roving-focus + `AccessibleContext` (п. 0.6); stats — HUD (п. 0.7); blur — интегрированные 13 тапов в UI-шейдере (проверено прототипом; вариант с `BLUR_FS` в малый FBO не нужен); ориентацию/метрики считает controller на EDT, движок только рисует; переключение H↔V мгновенное (без анимации); размеры/радиусы — §4.4; отдельный токен «стеклянного акцента» не нужен (`coral`).

Не-цели: `ColorTables*`, `SelectedColorsCard`, `AssignmentCard`, `WindowLayoutOrchestrator`/`ColorPickerLayoutState` (политики ширин/высот/порядка деградации), минимумы окна/вьюшки 490×466, новые внешние зависимости.

## 2. Текущее состояние (что затрагивается)

- `StandDockHost`: `BorderLayout` → `view` (`OverlayLayout`) с детьми `controls` (`StandControlsBar`, `alignmentY=1`, `maximumSize=(MAX,32)`) и `panel` (`StandRenderPanel`); `view` переносится в `JDialog` при undock; `controls.setDocked(...)`; конструктор с `geometry == null`/headless → `controls=null, window=null`.
- `StandControlsBar`: `JPanel`, 4 `JButton` + `JLabel` stats, `Timer(500)`, `ThemeAware`, `panel.addStateListener`.
- `StandRenderPanel`: кадр `BufferedImage` в физических пикселях (`frameWidth/frameHeight`), `paintComponent` рисует кадр + подсказку HINT (Java2D), `requestResize()` (физический размер через `getDefaultTransform`), `bufferX/bufferY`, мышь drag/pick/зум, `Compressible`, `applyTheme(SceneTheme)` → `SetTheme`.
- Конвейер: тень → HDR MSAA → resolve → bloom → `COMPOSITE_FS` в `finalFbo` → `glReadPixels` → EDT. Кадр рисуется при `rotating || dirty`; `Stop/Resume/SetDirection` сейчас `dirty` не ставят.
- `StandCommand` — sealed (`permits`), движок — цепочка `instanceof`.
- Тест `testStandControlsBarFitsMinimumView` (полоса ≤490) подлежит замене; всего 150/150.

## 3. Классы и роли

| Класс | Слой | Роль/изменение |
|---|---|---|
| `StandControlsLayoutState` (новый) | `presentation.controller` | Чистая геометрия/гистерезис/hit-test/тексты (без Swing/GL); `enum Orientation`, `record Layout`. |
| `StandUiControlsState` (новый, record) | `presentation.controller` | Неизменяемый снимок UI для кадра. |
| `StandCommand` | `presentation.controller` | + `permits` и записи: `SetUiControlsLayout(Layout)`, `SetUiPointer(int hover,int pressed,int focus)`, `SetUiDocked(boolean)`, `SetUiStyle(int tintArgb,int accentArgb,int borderArgb,int iconArgb,int shadowArgb)` + `static SetUiStyle fromUiTheme()`. |
| `StandShaders` | `presentation.render` | + `UI_CONTROLS_FS` (переиспользует `FULLSCREEN_VS`). |
| `StandProgram` | `presentation.render` | + `setVec4Array`. |
| `StandTargets` | `presentation.render` | + `postTex/postFbo` (RGBA8, `GL_NEAREST`, физический размер кадра) в `resize`/`deleteSceneTargets`. |
| `StandUiControlsRenderer` (новый) | `presentation.render` | Один GL-проход: программа, VAO, uniforms; физические rect из `layout`. |
| `StandSceneRenderer` | `presentation.render` | Поле `uiControls`; `render(pose,palette)` → `render(pose,palette,null)`; `render(pose,palette,StandUiControlsState ui)`; dispose. |
| `StandRenderEngine` | `presentation.render` | Поля UI-состояния, обработка новых команд, `dirty` в `Stop/Resume/SetDirection`, передача UI в `frame()`/`Snapshot`. |
| `StandControlsBar` (переписан, **не JComponent**) | `presentation.view` | Владелец ввода/focus/тултипов/курсора/доступности GL-панели; хранит ориентацию. |
| `StandRenderPanel` | `presentation.view` | Хуки делегирования мыши, `send/addCommandListener`, тултипы, `AccessibleContext`, HUD, `SetUiStyle`. |
| `StandDockHost` | `presentation.view` | Без `OverlayLayout`/`view`; `controls` нового типа. |
| `CliOptions`/`CliRunner`/`StandPosterRunner` | `app` | Флаг `--ui-controls H\|V`. |

Правила: constructor injection, без static mutable/`getInstance`/`System.out` (guard), один public-класс на файл, wildcard-импорта нет, комментарии по-русски; `StandControlsBar` больше не `ThemeAware` (тема идёт через `StandRenderPanel.applyTheme`).

## 4. Спецификация

### 4.1 Конвейер и GL-проход
- `StandSceneRenderer.render(pose,palette,ui)`: шаги 1–4 без изменений; шаг 5 «Композит» пишет в `targets.finalFbo` при `ui == null`, иначе в `targets.postFbo`; затем `uiControls.render(targets.postTex, targets.finalFbo, targets.width, targets.height, ui)`. `readFrame`/`readIdBuffer`/`pick` не меняются.
- `StandUiControlsRenderer.render(postTex, targetFbo, w, h, state)` (только GL-поток): `glDisable(DEPTH_TEST)`, `glDisable(BLEND)`, `glViewport(0,0,w,h)`, `glBindFramebuffer(FRAMEBUFFER, targetFbo)`, `bindTexture(0, postTex)`, uniforms, один полноэкранный треугольник (`FULLSCREEN_VS`, свой пустой VAO), `glBindFramebuffer(…,0)`, вернуть `DEPTH_TEST`. Программа `UI_CONTROLS_FS` создаётся в конструкторе (ошибка компиляции → исключение на `create()` → `onError`), `dispose()` удаляет программу/VAO.
- Константы рендерера: `BLUR_RADIUS_LOGICAL=14`, `SHADOW_OFFSET_LOGICAL=2`, `SHADOW_BLUR_LOGICAL=SHADOW_MARGIN(8)−2=6`. Физические величины: `sx=frameW/layout.viewWidth`, `sy=frameH/layout.viewHeight` (по формуле `bufferX/bufferY`): `uOuter`, `uCapsule`, `uButtons[i]`; `uScale=min(sx,sy)` для радиуса/толщин/смещений.

### 4.2 Состояние и команды
- `StandUiControlsState(Layout layout, int hover, int pressed, int focus, boolean docked, boolean rotating, boolean clockwise, int tintArgb, int accentArgb, int borderArgb, int iconArgb, int shadowArgb)`.
- Движок: поля `uiLayout=null, uiHover=-1, uiPressed=-1, uiFocus=-1, uiDocked=true`, 5 цветов (0 до первого `SetUiStyle`). `apply`: `SetUiControlsLayout` → сохранить, сбросить hover/pressed/focus в −1, `dirty=true`; `SetUiPointer` → `dirty=true` только при изменении; `SetUiDocked`/`SetUiStyle` → при изменении, `dirty=true`; `Stop`/`Resume`/`SetDirection` → дополнительно `dirty=true` (иконка play/pause и активная стрелка обновляются в остановке).
- `frame()` и `Snapshot`: `renderer.render(pose, palette, uiLayout == null || viewWidth<=0 || viewHeight<=0 ? null : new StandUiControlsState(...))`. Постеры (3-аргументный движок) никогда не получают layout → путь 1:1 с прежним.
- `SetUiStyle.fromUiTheme()`: `tint=UiTheme.alpha(UiTheme.surfaceRaised(),150)`, `accent=UiTheme.coral()`, `border=UiTheme.alpha(UiTheme.borderLight(),215)`, `icon=UiTheme.alpha(UiTheme.text(),240)`, `shadow=0x73000000` (чёрный alpha 115 — алгоритмический).

### 4.3 Геометрия и политика (`StandControlsLayoutState`, логические px)
- Константы: `BUTTON_COUNT=4`, `BUTTON_DIAMETER=44`, `BUTTON_RADIUS=22`, `BUTTON_GAP=10`, `PANEL_PADDING=6`, `SHADOW_MARGIN=8`, `EDGE_MARGIN=8`, производные `CAPSULE_LONG=4·44+3·10+2·6=218`, `CAPSULE_SHORT=44+2·6=56`, `PANEL_MODEL_OVERLAP_ALLOWANCE=8`, `HYSTERESIS_GAP=4`.
- `record Layout(Orientation orientation, int viewWidth, int viewHeight, int capsuleX, int capsuleY, int capsuleWidth, int capsuleHeight, int[] buttonX, int[] buttonY)`: `hitButton(x,y)` → 0..3 или −1 (`dx²+dy² ≤ 22²`); `outer*` = капсула ± `SHADOW_MARGIN`.
- HORIZONTAL: капсула `218×56`, `x=(viewW−218)/2`, `y=viewH−8−56`; центры кнопок `(x+6+22+54·i, y+28)`. VERTICAL: `56×218`, `x=viewW−8−56`, `y=(viewH−218)/2`; центры `(x+28, y+6+22+54·i)`. Порядок: 0 toggle, 1 left, 2 right, 3 dock (= порядку `StandControlButton`).
- `orientation(viewW, viewH, previous)`: `gapAboveModel = StandCamera.VIEW_FILL_MARGIN_BOTTOM(0.08)·viewH − EDGE_MARGIN(8) − CAPSULE_SHORT(56)`. Из H → V при `gap < −8` (т.е. `viewH ≤ 699`); из V → H при `gap ≥ −8+4` (т.е. `viewH ≥ 750`); ширина не переключает, кроме форса V при `218+2·8 > viewW` (недостижимо при минимуме 490). Ожидания: старт экрана 583×754 — H (gap≈−3,7); min 490×466 — V (`x=426, y=124`, кнопки внутри); ширина 792→490 при высоте ≥750 — всегда H; 800×840 — H (`291,776`; центры 319/373/427/481, y 804); 800×760 — V (`736,271`; центры x 764, y 299/353/407/461).
- Тексты: `tooltip(button, docked)` — toggle «Остановить или продолжить автоматическое вращение», left «Во время вращения — направление влево; в остановке — повернуть на 5° влево», right аналогично, dock — п. 0.8; `name(button, docked, rotating)` — «Остановить»/«Продолжить», «Влево», «Вправо», «Отстыковать»/«Пристыковать».

### 4.4 Шейдер `UI_CONTROLS_FS`
- Uniforms: `sampler2D uPost`; `vec2 uFrameSize`; `vec4 uOuter, uCapsule`; `vec4 uButtons[4]` (физические px); `vec4 uTint,uAccent,uBorder,uIcon,uShadow` (RGB display-space + alpha); `float uScale,uBlurRadius,uShadowRange,uShadowOffset`; `int uHover,uPressed,uFocus,uRotating,uClockwise,uDocked`.
- Координаты/каналы: пиксель `p=gl_FragCoord.xy` — топ-даун визуального кадра; визуальный сдвиг `(dx,dy)` px → UV `(dx/W, +dy/H)`; сэмпл фона `texture(uPost,vUv).bgr` (в `postTex` BGR), вывод `fragColor=vec4(col.b,col.g,col.r,1.0)`; вне `uOuter` — сырой `texture(uPost,vUv)` (фон 1:1). `fwidth` вычисляется до раннего выхода.
- Слои (константы GLSL): (1) тень — SDF капсулы со сдвигом 2 вниз, диапазон 6, `uShadow`, смешивается с фоном; (2) backdrop blur — 13 тапов по `uPost` с линзовым сдвигом (центр 0,18; 4 оси r·0,55 по 0,12; 4 диагонали r·0,78·0,707 по 0,065; 4 внешних оси r по 0,02; сумма 1,0), `r=14·uScale`, только пиксели капсулы; (3) линза/хроматика — нормаль `sdRoundBox`, полоса `LENS_WIDTH=12` от кромки, сдвиг UV к центру `LENS_SHIFT=2,2`, R/B ±`CHROMA_SHIFT=0,8` (edgeFactor 0,55); (4) стекло — `mix(blur,uTint.rgb,uTint.a)`, нижнее затемнение 0,18 (`ty 0,55→1`), верхний блик 0,10 (`ty≤0,45`), внутренний rim 2,2/0,16, hash-шум 0,016, кант `BORDER_WIDTH=1,1` силой 0,65 цвета `uBorder`; (5) кнопки — circle SDF + AA, fill 0,18 (hover 0,26), блик 0,20, press ×0,86 (только при `hover==pressed`), нижнее затемнение 0,13, кольцо 1,3 (0,58/0,88), внутренний rim 2,0/0,12; иконки SDF (пауза — 2 бара, play — треугольник, шевроны ←/→ `ICON_STROKE=0,08`, dock — рамка+полоса+слот) цвета `uIcon`; `uAccent`: активное направление при вращении (лево при `!clockwise`, право при `clockwise`), dock при отстыковке, кольцо toggle при вращении (`ACTIVE_RING_INSET=2,6`, толщина 1, сила 0,55); focus-ring `br+FOCUS_RING_OFFSET(2,4)`, толщина 1,2, сила 0,85; (6) композит `mix(shadowed, glass, capCov)` с AA, вывод `.bgr`, alpha 1.
- Все логические размеры × `uScale`; состояний-таймеров и uniform времени нет (шум детерминирован по `gl_FragCoord`).

### 4.5 Ввод, фокус, тултипы, доступность
- `StandControlsBar(StandRenderPanel panel, Runnable onDockToggle)`: `panel.installControls(this)` (package-private, поле панели), слушатели клавиш/фокуса на панели через `getInputMap(WHEN_FOCUSED)`/`getActionMap()`: `VK_LEFT/VK_RIGHT/VK_UP/VK_DOWN` → предыдущая/следующая кнопка (циклически), `VK_ENTER/VK_SPACE` → активация; `FocusListener`: `focusGained` → `focusButton=max(0,focusButton)`, `focusLost` → кольцо снимается; Tab/Shift+Tab остаются стандартным обходом.
- Мышь (делегируется слушателями панели, порядок слушателей не важен): `mousePressed(e)` — ЛКМ по кнопке: `requestFocusInWindow()`, `pressActive=true`, `pressed=hover=focus=hit`, `send(SetUiPointer)`, вернуть `true` (панель не начинает drag/pick); иначе `false` — прежний код. `mouseReleased(e)` — при `pressActive`: отпускание над той же кнопкой → `activateControl(hit)` (0→`TOGGLE_ROTATION`, 1→`LEFT`, 2→`RIGHT` через `StandRenderViewState.commandFor(button, panel.rotationState())`, 3→`onDockToggle.run()`), сброс, вернуть `true`. `mouseDragged` при `pressActive` — только обновляет hover. `mouseMoved` — hover, курсор `HAND`/`DEFAULT`, `SetUiPointer` при смене. `mouseExited` — hover −1, курсор default.
- `viewResized(w,h)`: `orientation(w,h,previous)` → `layoutFor`; при смене `send(SetUiControlsLayout)` + `SetUiPointer(hover,pressed,focusOwner?focus:−1)`. `setDocked(boolean)`: флаг + `send(SetUiDocked)` (тултип/имя dock).
- Панель: в своих слушателях в начале — `if (controls != null && controls.mousePressed(e)) return;` (release — аналогично до проверки `pressed`; drag — `if (controls.pressActive()) {controls.mouseDragged(e); return;}`; `mouseMoved`/`mouseExited` — делегирование); `requestResize()` после `Resize` вызывает `controls.viewResized(getWidth(),getHeight())`; `setFocusable(true)`; `ToolTipManager.sharedInstance().registerComponent(panel)` + override `getToolTipText(MouseEvent)` → `controls.toolTipAt(x,y)` (тултип кнопки или `null`); override `getAccessibleContext()` → внутренний `AccessibleStandView extends AccessibleJPanel` с `getAccessibleChildrenCount()=4`/`getAccessibleChild(i)` из `controls.accessibleChild(i)` (`AccessibleRole.PUSH_BUTTON`, имя `name(...)`, `AccessibleAction.doAccessibleAction(0)` → `activateControl(i)` в EDT, состояние `FOCUSED/PRESSED`).
- Публичный API панели: `send(StandCommand)` (null-safe), `addCommandListener(Consumer<StandCommand>)` (EDT, для проверок «наблюдаемый результат»).

### 4.6 `StandDockHost`
- Удалить `OverlayLayout`, `view`, `alignmentX/Y`, `maximumSize 32`, импорты `Dimension`-полосы; `panel` — прямой ребёнок хоста (`BorderLayout.CENTER`) и диалога; `undock/dock`: `remove(panel)`/`window.add(panel)`/`add(panel)` + `controls.setDocked(false/true)`.
- `controls = new StandControlsBar(panel, this::toggleDock)` только при `panel.engine() != null`; `applyTheme(theme)` → `panel.applyTheme(theme)` (+ `repaint()`); остальные публичные методы (`applyThemeAndRefresh`, `setOnDockChanged`, `deliverPick`, `isDocked`, `renderPanel`, `toggleDock`, `setActive`, `update`, `dispose`, `window`, статические `minimumWindowSize/centerOnScreen/visibleOnScreens`) без изменений.

### 4.7 Темы UI + 3D (дефолт Wildberries)
- UI-стекло: `StandRenderPanel` шлёт `SetUiStyle.fromUiTheme()` в `addNotify()` после `engine.start()` и в `applyTheme(SceneTheme)` (вместе с `SetTheme`); оба ставят `dirty` → кадр перекрашивается в остановке. Тема применяется до создания окна (`ColorPickerApp`: `applyStartup` → `ColorPickerFrame`), поэтому первый кадр уже в токенах темы; headless/до `apply` — WB-fallback `UiTheme`.
- 3D: без изменений (`SetTheme`, `SceneTheme`, uniforms сцены). Обе темы `wildberries` (дефолт) и `dark` тёмные — иконки `text` (240) читаемы; для будущих светлых тем иконка/кант следуют токенам.
- Постеры: UI скрыт (нет layout), `--theme` влияет только на сцену; с `--ui-controls` стиль = `fromUiTheme()` (WB-fallback в CLI).
- `ThemeRefresh.apply(...)` больше не посещает `StandControlsBar`; `updateComponentTreeUI`/иконки диалога визуализации — как раньше.

### 4.8 Адаптивное сжатие окна: точки интеграции и инварианты
- Ориентация пересчитывается только из `componentResized` панели (перегородка `SplitDivider`, live-resize, dock↔undock, `setActive(true)` → `requestResize`); `Resize` и `SetUiControlsLayout` ставятся в одной EDT-операции и применяются в одном кадре (коалесцинг `Resize` в `frame()` сохранён).
- Инварианты (покрыты существующими тестами без изменения ожиданий): `StandRenderPanel` preferred 480×420 / minimum 490×466; `Compressible` (VERTICAL: `freeReserve`, шаг масштаба) и порядок деградации `AdaptiveColumnPanel`/`ColorPickerLayoutState`/`WindowLayoutOrchestrator` (`testResizeWidthOrderRegression`, `testResizeVerticalOrderCombined`, `testResizeOrderEventFlowOrchestrator`, `testStandAdaptiveFillScale`); панели кнопок нет в дереве → preferred/минимумы хоста и окна не меняются; экранный старт 583×754 — H; компактный режим — панель живёт в диалоге визуализации.
- При свёрнутом окне (`setActive(false)`) кадры не рисуются как раньше; `SetActive(true)` → `dirty`.

### 4.9 HUD «кадр N мс»
- В `StandRenderPanel.paintComponent` после подсказки HINT: `panel.engine().frameTimeMs()` (volatile) → `«кадр %.1f мс»` или `«кадр — мс»` при `≤0,1`, шрифт `UiTheme.font(PLAIN,11)`, цвет `UiTheme.textSoft()`, позиция `(10,16)`; обновляется с каждым кадром (перерисовка уже идёт), без Timer; в остановке значение замирает.

## 5. Шаги реализации (ветка `agent/2027-01-02-stand-liquid-glass-gl` от чистого `main`)

| Шаг | Содержание | Проверка/коммит |
|---|---|---|
| G0 | Решения §0–§1 приняты; спайков не требуется (прототип подтвердил GL-путь, BGR, Y). | — |
| G1 | `StandControlsLayoutState` + тесты §6.1. | `feat: политика раскладки GL-панели кнопок` |
| G2 | `StandCommand` (+`permits`, `SetUiStyle.fromUiTheme`), `StandUiControlsState`, ветки движка, `dirty` в `Stop/Resume/SetDirection`, `StandProgram.setVec4Array`; рендер не меняется (инертно). | `--test` PASS; `feat: команды UI-состояния GL-панели` |
| G3 | `StandTargets` (postTex/FBO), `UI_CONTROLS_FS`, `StandUiControlsRenderer`, `StandSceneRenderer.render(...,ui)`, движок `frame()/Snapshot`, dispose; CLI `--ui-controls`. | `./build.sh` → Built; `--stand-poster` без UI: `Color check: 48/48 OK`, `White clip check: OK`; с `--ui-controls H` (800×840) и `V` (800×760): вне `uOuter` пиксели совпадают с постером без UI (max diff 0, сравнение скриптом python3/PIL), внутри капсулы отличаются; PNG — визуальный контроль; `feat: GL-проход Liquid Glass панели` |
| G4 | `StandControlsBar` (переписан), хуки `StandRenderPanel` (мышь/фокус/тултипы/доступность/HUD/`send`/`addCommandListener`), `StandDockHost` без OverlayLayout/`view`, удаление `StandControlsBar`-JPanel/`Timer`; замена `testStandControlsBarFitsMinimumView`; тесты §6.3–6.4. | `feat: ввод и докинг GL-панели кнопок` |
| G5 | Интеграция resize/dock/тем: `viewResized`, `setDocked`, `SetUiStyle` в `addNotify`/`applyTheme`; свипы/оркестратор (§6.5). | `test:` + `fix:` |
| G6 | Документы (§9), `sh mac/build-app.sh`, установка в `/Applications`, ручные проверки Mac (скриншоты/видео — пользователь), `git push origin <ветка>`, merge `--no-ff` в `main`, `git push origin main` (коммиты/merge с `--no-gpg-sign`). | `docs:` |

## 6. Тесты (headless, `PresentationSelfTest`; ожидаемо 150 − 1 заменённый + новые ≈ 154, точное число по факту)

1. `testStandControlsLayoutState`: константы и производные (218/56); H/V rect и центры на 800×840, 800×760, 583×754 (H), 490×466 (V, капсула и кнопки внутри с полем ≥8); пороги: из H при 700 → H, 699 → V; из V при 749 → V, 750 → H; свип высоты 847→466→847 (ровно 2 переключения, без осцилляции); ширина 792→490 при высоте 847 — всегда H; `hitButton` центров/края (22 px)/вне круга/между кнопками; тултипы/имена во всех состояниях; форс V при ширине < 234.
2. `testStandUiCommandsAndStyle`: новые записи `instanceof StandCommand` и поля; `SetUiStyle.fromUiTheme()` равен токенам `UiTheme` (WB-fallback в headless) и `shadow==0x73000000`; `StandUiControlsState` неизменяем.
3. `testStandUiShaderContract` (текст/рефлексия, без GL): `UI_CONTROLS_FS` объявляет и использует все uniforms §4.4, содержит `sdRoundedBox`, `fwidth` до раннего выхода, `.bgr` на входе и выходе, ранний выход по `uOuter`, без `const vec3` литералов палитры; `StandTargets` имеет поля `postTex/postFbo`; `StandUiControlsRenderer.render(int,int,int,int,StandUiControlsState)`/`dispose()`, `StandSceneRenderer.render(StandOrbitPose,int[],StandUiControlsState)`, `StandProgram.setVec4Array`; в `StandRenderEngine.apply` текстово есть ветки `Stop/Resume/SetDirection` с `dirty = true`.
4. `testStandControlsInput`: `StandRenderPanel(null,"нет модели",null)` + `StandControlsBar` + рекордер `addCommandListener`: press/release по центрам в H и V → `Stop` (во вращении)/`Resume` (после `Stop`), `SetDirection(false/true)` во вращении, `Step` в остановке, dock → колбэк + `SetUiDocked`; press на кнопке не даёт `Pick/Orbit`; press на кнопке, release вне — без команды; press вне панели — команды панели не затрагиваются; `viewResized` шлёт `SetUiControlsLayout` только при смене; hover → `SetUiPointer` только при смене; клавиши ←/→/Enter → активация; `getAccessibleContext()` — 4 ребёнка с именами, `doAccessibleAction(0)` даёт команду; `toolTipAt` вне кнопок `null`; `applyTheme` шлёт `SetTheme` + `SetUiStyle`.
5. `testStandControlsDockHostFlat`: `StandDockHost(null-geometry)` без изменений (панель — прямой ребёнок); в хосте нет `OverlayLayout`, `panel` — прямой ребёнок хоста; `renderPanel()`/`getPreferredSize()` прежние; старые тесты деградации/минимумов зелёные без правки ожиданий.

## 7. Критерии приёмки

1. Панель и кнопки рисуются в том же GL-кадре (один `readFrame`), отдельной Swing-вьюшки/`OverlayLayout`/`FlowLayout`/MigLayout для панели нет; вне `uOuter` кадр совпадает с прежним (постеры `48/48 OK`, пиксельная проверка §5 G3).
2. Визуал: капсула с blur реального фона, линзой/хроматикой, бликом/кантом/тенью, круглые кнопки с SDF-иконками и состояниями hover/press/active/focus; цвета только токены `UiTheme` (дефолт `wildberries`) + белые/чёрные alpha.
3. 3D не задето: камера/масштаб/буфер/пики/drag/зум/SpaceMouse и порядок деградации окна прежние; клики/drag вне кнопок работают как раньше.
4. H снизу по умолчанию и при сжатии по ширине; V справа при высоте ≤699, возврат H при ≥750, без осцилляции; 583×754 — H, 490×466 — V; dock↔undock, минимумы окна/вьюшки сохранены.
5. Все действия кнопок сохранены, клавиатура (стрелки/Enter/Space, Tab без ловушки) и `AccessibleContext` работают; HUD «кадр N мс» виден; темы `wildberries`/`dark` меняют панель без перезапуска.
6. `./build.sh` → Built; `./run_colorPicker.sh --test` → PASS; `--stand-poster` (WB/dark) `48/48 OK`; на Mac — плавность 60 fps, `кадр N мс` без роста >0,5 мс, RSS без роста; документы обновлены; пользовательский `colors.json` не затронут.

## 8. Резерв: вариант A (Swing/MigLayout-оверлей) — если GL-путь придётся откатить
- Плоский MigLayout-корень вместо `BorderLayout`+`OverlayLayout`: `renderPanel` (`growx, growy`) и панель кнопок (`pos` с `container.x2/y2`, `w …!, h …!`) — прямые дети; спайк синтаксиса `pos`/`setComponentConstraints` в MigLayout 11.4.2 обязателен; Z-порядок — порядком добавления (canvas → панель).
- Внутренние констрейнты панели ряд↔столбец через `setOrientation`; чистая политика — тот же `StandControlsLayoutState` (пороги §4.3); кнопки `GlassRoundButton` + `StandControlIcon` (Java2D), капсула Java2D (тень/тонировка/блик/кант/шум), опционально backdrop-blur копии кадра (`StandRenderPanel.frameSnapshot()`, frame-listener на EDT, кэш ≤30 Гц, fallback-градиент).
- Причины выбора B: настоящий материал Liquid Glass (линза/хроматика) возможен только на GPU; панель не занимает layout-место; нет EDT-нагрузки на blur. Минус B (доступность/тултипы) закрыт §4.5.

## 9. Документы и завершение
- `colorPicker/AGENTS.md`: §0 — роли (+`StandUiControlsRenderer`, `StandControlsLayoutState`, `StandUiControlsState`; `StandControlsBar` — не-Component владелец ввода GL-панели); §6 — перечень тестов/счётчик; §9 — «полоса кнопок» → GL-панель, урок BUG-T3-02/03 (`OverlayLayout`) пометить устаревшим; §10 — убрать `StandControlsBar` из списка `ThemeAware`; §25 — итог задачи. `TESTING.md` (новый раздел 17), `README.md` (упоминания полосы и «кадр N мс»), `ARCHITECTURE.md` (роли/пакеты/список ThemeAware), `tools/mac_check.md` (раздел «Liquid Glass панель»: H/V, клики, hover, фокус, тултипы, dock, темы, 60 fps), `docs/BUGS.md` (дефекты реализации, если найдены; отметка об устаревании BUG-T3-02/03).
- Корень: `AGENTS.md` (ключевые точки — активная задача закрыта) и `ПАМЯТЬ_СЕССИИ.md` (запись о реализации).
- Ручная проверка macOS (пользователь): большая вьюшка — горизонтальная капсула снизу; сужение по ширине — остаётся снизу; сжатие по высоте — при ≤699 px капсула справа, модель вращается; рост возвращает снизу; клики/тултипы/hover/фокус; drag/клик по 3D вне кнопок; отстыкованное окно; обе темы; HUD слева сверху; без мигания на границе переключения.
