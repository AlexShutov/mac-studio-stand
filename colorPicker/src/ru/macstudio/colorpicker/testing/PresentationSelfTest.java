package ru.macstudio.colorpicker.testing;

import java.awt.Color;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.geom.AffineTransform;
import java.awt.image.ColorModel;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.Properties;

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleAction;
import javax.accessibility.AccessibleContext;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import ru.macstudio.colorpicker.app.CliOptions;
import ru.macstudio.colorpicker.app.StandTestGeometry;
import ru.macstudio.colorpicker.data.json.Json;
import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.exception.ThemeException;
import ru.macstudio.colorpicker.domain.model.ThemeCatalogModel;
import ru.macstudio.colorpicker.domain.model.ThemeModel;
import ru.macstudio.colorpicker.domain.port.ThemeRepository;
import ru.macstudio.colorpicker.domain.port.ThemeSource;
import ru.macstudio.colorpicker.data.json.JsonColorStateRepository;
import ru.macstudio.colorpicker.data.defaults.JsonDefaultColorSchemeSource;
import ru.macstudio.colorpicker.data.palette.BuiltInPaletteSource;
import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.HighlightState;
import ru.macstudio.colorpicker.domain.model.HslColor;
import ru.macstudio.colorpicker.domain.model.HsvColor;
import ru.macstudio.colorpicker.domain.model.MainColorRole;
import ru.macstudio.colorpicker.domain.model.DockState;
import ru.macstudio.colorpicker.domain.model.SpaceMouseSample;
import ru.macstudio.colorpicker.domain.model.SwatchSelection;
import ru.macstudio.colorpicker.domain.model.WindowBounds;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;
import ru.macstudio.colorpicker.domain.port.DockStateRepository;
import ru.macstudio.colorpicker.domain.service.AssignmentService;
import ru.macstudio.colorpicker.domain.service.ColorSelectionService;
import ru.macstudio.colorpicker.domain.service.PaletteService;
import ru.macstudio.colorpicker.presentation.controller.ColorInputParser;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.RussianPlural;
import ru.macstudio.colorpicker.presentation.controller.SpaceMouseMapper;
import ru.macstudio.colorpicker.presentation.controller.StandCamera;
import ru.macstudio.colorpicker.presentation.controller.StandCommand;
import ru.macstudio.colorpicker.presentation.controller.ThemeController;
import ru.macstudio.colorpicker.presentation.controller.WindowBoundsController;
import ru.macstudio.colorpicker.presentation.controller.StandControlButton;
import ru.macstudio.colorpicker.presentation.controller.StandControlsLayoutState;
import ru.macstudio.colorpicker.presentation.controller.StandControlsLayoutState.Layout;
import ru.macstudio.colorpicker.presentation.controller.StandControlsLayoutState.Orientation;
import ru.macstudio.colorpicker.presentation.controller.StandOrbitPose;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState.ClickTarget;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState.Kind;
import ru.macstudio.colorpicker.presentation.render.StandOverlayMesh;
import ru.macstudio.colorpicker.presentation.render.StandRenderEngine;
import ru.macstudio.colorpicker.presentation.render.StandSceneRenderer;
import ru.macstudio.colorpicker.presentation.render.StandShaders;
import ru.macstudio.colorpicker.presentation.render.StandTargets;
import ru.macstudio.colorpicker.presentation.render.StandUiControlsRenderer;
import ru.macstudio.colorpicker.presentation.controller.StandRotationState;
import ru.macstudio.colorpicker.presentation.controller.StandTonemap;
import ru.macstudio.colorpicker.presentation.controller.StandUiControlsState;
import ru.macstudio.colorpicker.presentation.controller.StatusMessage;
import ru.macstudio.colorpicker.presentation.controller.StandCommand;
import ru.macstudio.colorpicker.presentation.controller.ThemeController;
import ru.macstudio.colorpicker.presentation.render.StandSceneRenderer;
import ru.macstudio.colorpicker.presentation.render.StandShaders;
import ru.macstudio.colorpicker.presentation.theme.SceneTheme;
import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.ThemeRefresh;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.AppIconFactory;
import ru.macstudio.colorpicker.presentation.view.StandControlsBar;
import ru.macstudio.colorpicker.presentation.view.AssignmentCard;
import ru.macstudio.colorpicker.presentation.view.BrandMark;
import ru.macstudio.colorpicker.presentation.view.ColorPickerCard;
import ru.macstudio.colorpicker.presentation.view.CardWindowHost;
import ru.macstudio.colorpicker.presentation.view.CardWindowsHost;
import ru.macstudio.colorpicker.presentation.view.ColorTablesHost;
import ru.macstudio.colorpicker.presentation.view.DockedColumnsLayout;
import ru.macstudio.colorpicker.presentation.view.ColorPickerFrame;
import ru.macstudio.colorpicker.presentation.view.StatusBarPanel;
import ru.macstudio.colorpicker.presentation.view.ColorTablesPanel;
import ru.macstudio.colorpicker.presentation.view.ColorTablesOrchestrator;
import ru.macstudio.colorpicker.presentation.view.ColorPickerView;
import ru.macstudio.colorpicker.presentation.view.FallbackButtonsPanel;
import ru.macstudio.colorpicker.presentation.view.WindowBoundsHost;
import ru.macstudio.colorpicker.presentation.view.WindowLayoutOrchestrator;
import ru.macstudio.colorpicker.presentation.view.WindowShell;
import ru.macstudio.colorpicker.presentation.view.StandRenderPanel;
import ru.macstudio.colorpicker.presentation.view.HeaderPanel;
import ru.macstudio.colorpicker.presentation.view.PaletteCard;
import ru.macstudio.colorpicker.presentation.view.SelectedColorsCard;
import ru.macstudio.colorpicker.presentation.view.StandDockHost;
import ru.macstudio.colorpicker.presentation.view.WindowsResizeGuard;
import ru.macstudio.colorpicker.presentation.view.component.AccentButton;
import ru.macstudio.colorpicker.presentation.view.component.AdaptiveColumnPanel;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.PillLabel;
import ru.macstudio.colorpicker.presentation.view.component.CapacityOrientationStrategy;
import ru.macstudio.colorpicker.presentation.view.component.ClickGesture;
import ru.macstudio.colorpicker.presentation.view.component.Compressible;
import ru.macstudio.colorpicker.presentation.view.component.ColorGridContainer;
import ru.macstudio.colorpicker.presentation.view.component.ColorPicker;
import ru.macstudio.colorpicker.presentation.view.component.ColorPickerPanel;
import ru.macstudio.colorpicker.presentation.view.component.ColorSequence;
import ru.macstudio.colorpicker.presentation.view.component.ColorSlot;
import ru.macstudio.colorpicker.presentation.view.component.CornerLabel;
import ru.macstudio.colorpicker.presentation.view.component.FixedColumnsStrategy;
import ru.macstudio.colorpicker.presentation.view.component.HexagonalColorPicker;
import ru.macstudio.colorpicker.presentation.view.component.MainColorsContainer;
import ru.macstudio.colorpicker.presentation.view.component.MainSwatch;
import ru.macstudio.colorpicker.presentation.view.component.PaletteSwatch;
import ru.macstudio.colorpicker.presentation.view.component.SelectedColorsPanel;
import ru.macstudio.colorpicker.presentation.view.component.TranslucentButton;
import ru.macstudio.colorpicker.presentation.view.component.WidthColumnsStrategy;
import ru.macstudio.colorpicker.presentation.view.component.VerticalColumnLayout;
import ru.macstudio.colorpicker.presentation.view.component.RoundButton;
import ru.macstudio.colorpicker.presentation.view.component.TrashButton;
import ru.macstudio.colorpicker.presentation.view.component.SplitDivider;
import ru.macstudio.colorpicker.presentation.view.component.WindowTile;

/** Проверки слоя представления без Swing-окна: контроллер+фейковая view, парсеры, отрисовка, раскладка. */
public final class PresentationSelfTest extends TestSuite {
    private static final PaletteService PALETTE_SERVICE = new PaletteService(new BuiltInPaletteSource(),
            new JsonDefaultColorSchemeSource());

    public PresentationSelfTest(TestRecorder recorder) {
        super(recorder);
    }

    public void run() {
        test("ColorSequence layout: role slots 64x44, 0.5 cm gap, wrap grid, trailing empty slot, wrap height", this::testSwatchLayout);
        test("ColorGridContainer shared: 64x44 slots, 8/10 gaps, WidthColumnsStrategy vs FixedColumnsStrategy, wrap height", this::testSharedGridContainer);
        test("MainColorsContainer: wide 2 cols x 3 rows 136x152, vertical 1 col x 5 rows 64x260, role slots/glyphs/clicks", this::testMainColorsContainerOrientations);
        test("environment: adaptive coordinator wide<->vertical threshold, no oscillation, bounds, wrap height", this::testCoordinatorAdaptiveOrientation);
        test("SelectedColorsCard: hosts 5 role slots + sequence with 19 px gap, adaptive orientation, wrap height", this::testSelectedColorsCardIntegration);
        test("SelectedColorsCard: trash button flat-hierarchy corner pinned top-right, stays visible when header hides",
                this::testSelectedClearButtonTrashPinnedTopRight);
        test("HeaderPanel: left brand width fallback / fixed fill width via supplier, right side transparent", this::testHeaderPanelLeftWidth);
        test("palette strip: 3 swatches (236 px) baseline, columns follow width (10 at 792), swatch 64×44", this::testPaletteStripWidth);
        test("PaletteCard implements ColorPicker: click emits preset, showColor syncs without event", this::testPaletteCardColorPicker);
        test("assignment card: 4 corner labels and 44 compact window tiles", this::testAssignmentCard);
        test("assignment card horizontal: empty label slack compresses before window tiles shrink, restore at full width",
                this::testAssignmentHorizontalElasticOrder);
        test("assignment card deep horizontal compression: label slack then УГОЛ labels vanish, tiles become small squares, margins/gaps compress after tiles",
                this::testAssignmentHorizontalDeepCompression);
        test("assignment card vertical compression: tile inscriptions hide, tile height shrinks 44→22, paddings compress last",
                this::testAssignmentVerticalDeepCompression);
        test("assignment card stays visible compressed in width fallback until height exhaustion",
                this::testAssignmentWidthFallbackInlineCompression);
        test("assignment highlight follows edited color: reserve BACKLIGHT clears, SMALL/INFINITY frames by RGB, background no-op, tile paint",
                this::testAssignmentWindowSelection);
        test("palette card highlight: swatch selected paint ICE + inner light, showHighlight index, custom -> none",
                this::testPaletteHighlight);
        test("ColorSlot paint: clean light-blue ICE outline only selected, empty slot gray fill + outline", this::testSelectionOutlinePaint);
        test("ColorSlot EMPTY pending: split paint (left pending color, right gray, ICE outline), hit-test halves, callbacks, keyboard", this::testEmptySlotPendingSplit);
        test("ColorSequence wrap with 30 colors + empty slot: wide/narrow rows, last cell, pending does not change layout", this::testColorSequenceManyColors);
        test("ColorPicker contract: responsive rectangular picker sizes, showColor without event", this::testColorPickerContract);
        test("HexagonalColorPicker: honeycomb/hue/gray cells, paint colors, markers, preview", this::testHexagonalPickerPaint);
        test("HexagonalColorPicker: click/drag cells, hue strip, gray row keep hue, showColor sync", this::testHexagonalPickerInteraction);
        test("ColorPickerCard: responsive width (hex fixed, rect stretches, east fixed), unified controller state", this::testPickerCardUnifiedState);
        test("HSB/HSV <-> RGB conversion, primaries, round-trip, hue preservation", this::testHsvConversionAndHuePreservation);
        test("input helpers: ColorInputParser clamp/fallback and RussianPlural", this::testInputHelpers);
        test("controller: initial view-model, statuses and BACKLIGHT MAIN selected at start", this::testControllerInitial);
        test("controller: palette click edits current selected slot (ColorPicker contract), keeps selection, persists", this::testControllerPaletteClick);
        test("controller: main/small clicks select edit target, mutually exclusive, no write on click", this::testControllerSwatchClicks);
        test("controller: picker edit changes selected slot only, preserves HSV, persists on change", this::testControllerPickerEdit);
        test("controller: HEX/RGB/HSV fields parse, clamp, warn on bad HEX, keep hue", this::testControllerFields);
        test("controller: add duplicate beep, add, move/remove/clear selection rules, persist", this::testControllerListActions);
        test("controller: empty slot pending NEW (select, edit without save, right cancel, left commit, duplicates allowed, resets)", this::testControllerEmptySlot);
        test("controller: save failure -> warning status, UI state still applied", this::testControllerSaveError);
        test("controller roles: MAIN(role) clicks/edit only that role, status carries role title, pickers synced", this::testControllerRoles);
        test("controller roles: pending initial and Add button use active role color; NONE returns to last role", this::testControllerRolePendingAndAdd);
        test("stand: tonemap inverse round-trip, monotonic emissive mapping", this::testStandTonemap);
        test("stand: camera fit distance is positive, aspect-aware, center maps to screen center", this::testStandCameraFit);
        test("stand: close-up fill keeps model corners, glow ring and half-shadow arc inside frame, disk no longer fits, isotropic",
                this::testStandAdaptiveFillScale);
        test("compressible: vertical scale threshold by width (490/792/1200), constant pixel scale reserve, view panel protocol",
                this::testStandVerticalScaleThreshold);
        test("compressible: interface defaults reset/restore/degradedLevel on fake view", this::testCompressibleProtocolFake);
        test("header: vertical FULL 78 -> NO_SUBTITLE dynamic -> COLLAPSED 0, no paint collapsed, restore no oscillation",
                this::testHeaderVerticalCompression);
        test("adaptive column: fake views order view reserve -> header steps -> view scaling, boundaries ±1, restore, idempotent",
                this::testAdaptiveColumnOrchestratorFake);
        test("adaptive column: horizontal policy thresholds 720/450/260 applied by orchestrator, doLayout has no side effects",
                this::testAdaptiveColumnHeaderHorizontalPolicy);
        test("layout state: collapsed header (0) reduces docked minimum to status+18+max(floorH,466), real floorH 701 dominates",
                this::testLayoutStateCollapsedHeader);
        test("adaptive column real: StandRenderPanel reserve first, header subtitle/collapse before model scaling, restore",
                this::testAdaptiveColumnRealStandOrder);
        test("right cards Compressible: color modes, selected header rows/hide, palette columns/title, assignment, fallback row/column",
                this::testRightCardsCompressibleProtocol);
        test("tables orchestrator: policy modes/visibility/fallback metrics/details applied outside Frame, round-trip",
                this::testTablesOrchestrator);
        test("stand pose: 360° orbit through pole, orthonormal basis, yawWorld after roll, zoom/pan/reset", this::testStandOrbitPose);
        test("stand view state: palette, click targets incl. fallback and glow/slit -> MAIN BACKLIGHT, describe", this::testStandViewState);
        test("stand sign hit area: nearby sign within radius including glyph holes/around, windows/center sign priority", this::testStandSignHitArea);
        test("stand view state: wheel zoom keeps Windows notch step and precise trackpad fractions", this::testWheelZoom);
        test("ColorSlot keyboard: Backspace and Delete both remove a secondary slot, main slot has no remove", this::testSecondarySlotBackspaceRemove);
        test("ClickGesture: trackpad jitter within 4 px still clicks, larger move/outside/right button do not", this::testClickGesture);
        test("ColorSlot/PaletteSwatch click works with press/release jitter (macOS mouseClicked not needed)",
                this::testClickJitterSlots);
        test("layout state: widths table, modes, fallback and button metrics at threshold widths", this::testLayoutStateWidthsFallbackButtons);
        test("layout state: height fallback floorH < fullH, details open/close, SHOW_ASSIGNMENT=false", this::testLayoutStateHeightDetails);
        test("tables measurement: preferred heights at width without visibility changes or tables preferred size", this::testTablesMeasureHeights);
        test("ColorPickerCard modes: FULL/NO_DETAILS/HEX_ONLY sizes, visibility, clicks and round-trip", this::testPickerCardModes);
        test("fallback plaque: button composition, metrics, active, clicks, ellipsis and translucent paint", this::testFallbackButtons);
        test("card window host: fixed 792 card width, heights, toggle/setOpen idempotent and open callbacks", this::testCardWindowHost);
        test("card windows host: three dialogs toggle/close policy/sync/dispose and disabled assignment variant",
                this::testCardWindowsHostExtraction);
        test("WindowBoundsController: startup bounds restore saved/clamp and dock/compact plans with minimum",
                this::testWindowBoundsControllerStartupAndDockPlans);
        test("WindowBoundsHost: startup screen save, moved screen change, closed save, debounce 350 ms, dock remembered",
                this::testWindowBoundsHostLifecycle);
        test("WindowBoundsHost: HiDPI screen bounds stay logical, no double transform scaling on restore/center",
                this::testWindowBoundsHostHiDpiScreenBounds);
        test("WindowLayoutOrchestrator: frame resize dispatches card modes/window close/fallback active/min/growth",
                this::testWindowLayoutOrchestratorFrameDispatch);
        test("screen-fit: 1512x982 keeps full tables 792 and compact card spacing, tiny screens stay legacy",
                this::testScreenFitPlan);
        test("split divider: split widths clamp, solve with left cell keeps FULL tables, auto policy degrades",
                this::testSplitWidthsAndSolve);
        test("compact spacing: heights shrink without hiding titles/clear button, normal restores",
                this::testCompactSpacing);
        test("screen-fit startup: default divider 601/tables 879, all cards visible, compact spacing",
                this::testScreenFitStartupOrchestrator);
        test("screen-fit startup restores saved bounds and same width degradation state, divider persisted",
                this::testScreenFitStartupRestoresSavedBounds);
        test("staged height degradation: palette collapses first, selected grid absorbs, assignment collapses last",
                this::testStagedHeightDegradationOrchestrator);
        test("split divider drag: mouse drag clamps, relayouts tables/view, persists and reloads position",
                this::testSplitDividerDragAndPersistence);
        test("macOS Dock icon: side-view master extracted for apple.awt.application.icon",
                this::testMacDockIconResource);
        test("docked columns layout: policy widths, full preferred 1634 and min 870; stand panel min 490x466", this::testDockedColumnsAndStandMin);
        test("responsive header and selected card header rows: 207/348/366/810 and narrow 330", this::testResponsiveHeaderAndSelectedCard);
        test("dialog card duplicates sync color/HSV/palette/assignment from view-model", this::testDialogCardSync);
        test("layout boundaries ±1 px: modes, fallback, buttons switch once; height threshold and growth in fallback", this::testLayoutBoundariesAndGrowth);
        test("resize order: right column absorbs width first (tables 792→330, view fixed 792), view/model shrink only below 1172",
                this::testResizeWidthOrderRegression);
        test("resize order vertical: right height fallback before header collapse and model scaling, sweep no oscillation",
                this::testResizeVerticalOrderCombined);
        test("resize order event flow: orchestrator degrades right column before view narrows, restore without oscillation",
                this::testResizeOrderEventFlowOrchestrator);
        test("ui theme facade: WB fallback, apply/FlatLaf functions, tokens/HTML/pixels, missing key ThemeException", this::testUiThemeFacadeAndThemeApply);
        test("SceneTheme parse defaults/dark/WB/invalid, shader uniforms replace old constants, renderer/panel/host API", this::testSceneThemeAndShaders);
        test("ThemeController priority/refusals/switch/poster plus CLI --theme parsing, stdout/stderr empty", this::testThemeControllerCliAndPoster);
        test("theme refresh: recursive ThemeRefresh updates pixels/HTML/tooltips/buttons, icon theme swap and vector fallback",
                this::testThemeRefreshRuntimeAndIcon);
        test("fallback theme compatibility: WB plaque, translucent buttons, fallback cards and CardWindowHost refresh/sync",
                this::testFallbackAndCardHostThemes);
        test("WindowBoundsController: content bounds on screen keep full content size, center, respect insets and clamp", this::testContentBoundsOnScreen);
        test("WindowBoundsController: restore bounds keep saved position, expand to minimum and clamp into screen", this::testRestoreBoundsOnScreen);
        test("WindowsResizeGuard: subclass-based WM_GETMINMAXINFO ptMinTrackSize in HiDPI physical pixels",
                this::testWindowMinimumSize);
        test("minimum window: literal width formula, native min track and dock panel minimum",
                this::testMinimumWindowPolicy);
        test("icons: two masters, transparent 3D system master, ICO frames pixel-exact from system master",
                this::testAppIconIcoAsset);
        test("side-view icon: master independent of theme, window/generator side-view, system 3D generator differs",
                this::testSideViewIconMasterAndGenerators);
        test("side-view icon: BrandMark header paints same new icon in WB and dark themes",
                this::testHeaderBrandMarkSideViewThemes);
        test("fresh defaults match icon scheme: roles/cycle, palette, icon pixels and default scheme render",
                this::testFreshDefaultsMatchIconScheme);
        test("stand controls layout: constants, H/V rects/centers, hysteresis thresholds, sweep, hit-test, texts",
                this::testStandControlsLayoutState);
        test("stand ui commands: records instanceof StandCommand, SetUiStyle.fromUiTheme tokens/shadow, state immutable",
                this::testStandUiCommandsAndStyle);
        test("stand ui shader contract: UI_CONTROLS_FS uniforms/sdRoundedBox/fwidth/.bgr/early exit, renderer/targets/engine APIs",
                this::testStandUiShaderContract);
        test("stand controls input: mouse press/release H/V commands, pointer hover/dedupe, resize hover, keys, accessibility, tooltips, send/applyTheme headless",
                this::testStandControlsInput);
        test("StandDockHost flat: panel direct child, no OverlayLayout/view, preferred and renderPanel preserved",
                this::testStandControlsDockHostFlat);
        test("stand controls custom metrics: geometry, panel sizes, HUD/style injection change behavior without code edits",
                this::testStandControlsCustomMetrics);
        test("stand controls no magic numbers: new GL classes and UI_CONTROLS_FS use named constants/uniforms",
                this::testStandControlsNoMagicNumbers);
        test("WindowLayoutOrchestrator: docked content height puts header above left pane only, right tables start at top", this::testDockedContentHeight);
        test("StandDockHost: restored window position is kept only when its corner lies on a connected screen", this::testDockWindowVisible);
        test("StandDockHost: undocked window centers on the screen with the main window", this::testDockCenterOnScreen);
        test("stand grab: first drag stops auto-rotation and orbits immediately", this::testStandGrabStopsRotation);
        test("WindowBoundsController: remembered screen id selects its screen, unknown falls back to default", this::testScreenIndex);
        test("stand controls: button -> command mapping, click thresholds", this::testStandControlMapping);
        test("stand drag: right drag turns model right (yaw grows, +X face moves screen-right)", this::testStandDragDirection);
        test("stand frame size: HiDPI physical size, static pixel cap and MSAA rule", this::testStandFrameSize);
        test("stand shader: ribbon lights inner bottom in cavity (through slit) and exterior slit/table",
                this::testRibbonInnerBottomShader);
        test("spacemouse mapper: deadzone, linear curve, smoothing/dt cap, stale zero, Orca axes and pose manipulation",
                this::testSpaceMouseMapper);
        test("headless test run: true headless and no native windows after all presentation tests",
                this::testHeadlessModeNoWindows);
    }

    // ------------------------------------------------------------- component checks

    private void testSwatchLayout() {
        eq(64, ColorSlot.SMALL_W, "small slot width");
        eq(44, ColorSlot.SMALL_H, "small slot height");
        eq(64, ColorSlot.MAIN_W, "role main slot width equals small slot");
        eq(44, ColorSlot.MAIN_H, "role main slot height equals small slot");
        eq(ColorSlot.SMALL_W, ColorSlot.MAIN_W, "main width equals 64");
        eq(ColorSlot.SMALL_H, ColorSlot.MAIN_H, "main height equals 44");
        eq(19, ColorSequence.MAIN_TO_LIST_GAP, "0.5 cm at 96 dpi is 19 px");
        eq(19, ColorSequence.cmToPx(0.5), "cm to px converter");
        eq(4, ColorSequence.HGAP, "sequence horizontal gap 4 px");
        eq(6, ColorSequence.VGAP, "sequence vertical gap 6 px");

        AppColor gray = PALETTE_SERVICE.resolve(90, 90, 90);
        ColorSequence sequence = new ColorSequence();
        List<ColorSlot> secondary = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            secondary.add(ColorSlot.secondary(i, 12, gray, () -> { }, () -> { }, () -> { }, () -> { }));
        }
        ColorSlot emptySlot = ColorSlot.empty(() -> { }, () -> { }, () -> { });
        sequence.setSlots(secondary, emptySlot);
        eq(13, sequence.getSlots().size(), "12 secondary slots plus trailing empty slot");
        check(sequence.getEmptySlot() == emptySlot, "empty slot is last in sequence");
        eq(13, sequence.getComponentCount(), "sequence hosts 13 ColorSlot views");
        check(sequence.getComponent(12) == emptySlot, "empty ColorSlot is last child component");
        check(emptySlot.isEmpty(), "trailing slot reports empty");
        eq(64, emptySlot.getPreferredSize().width, "empty slot width equals small slot");
        eq(44, emptySlot.getPreferredSize().height, "empty slot height equals small slot");

        sequence.setSize(800, 100);
        sequence.getLayout().layoutContainer(sequence);
        int cols800 = sequence.columnsForWidth(800);
        check(cols800 >= 6, "wide sequence fits several columns: " + cols800);
        check(13 > cols800, "13 slots must wrap at width 800");
        eq(0, secondary.get(0).getX(), "first secondary slot starts at left edge");
        eq(0, secondary.get(0).getY(), "first secondary slot starts at top");
        eq(64, secondary.get(0).getWidth(), "secondary slot width fixed");
        eq(44, secondary.get(0).getHeight(), "secondary slot height fixed");
        eq(ColorSlot.SMALL_W + ColorSequence.HGAP, secondary.get(1).getX(), "horizontal grid step");
        eq(0, secondary.get(cols800 - 1).getY(), "last first-row slot stays on row 0");
        eq(0, secondary.get(cols800).getX(), "second row starts at same left edge");
        eq(ColorSlot.SMALL_H + ColorSequence.VGAP, secondary.get(cols800).getY(), "second row vertical step");
        eq(secondary.get(0).getX() + (cols800 - 1) * (ColorSlot.SMALL_W + ColorSequence.HGAP),
                secondary.get(cols800 - 1).getX(), "equal columns with fixed gap");
        eq((12 % cols800) * (ColorSlot.SMALL_W + ColorSequence.HGAP), emptySlot.getX(),
                "empty slot is laid out at the end of the wrapped sequence");
        eq((12 / cols800) * (ColorSlot.SMALL_H + ColorSequence.VGAP), emptySlot.getY(),
                "empty slot occupies the last grid cell");

        int prefH800 = sequence.getPreferredSize().height;
        eq(sequence.contentHeightForWidth(800), prefH800, "preferred height at width 800");
        int rows800 = (13 + cols800 - 1) / cols800;
        eq(rows800 * ColorSlot.SMALL_H + (rows800 - 1) * ColorSequence.VGAP, prefH800,
                "wrap_content height equals rows * slot height + gaps");

        sequence.setSize(320, 100);
        int cols320 = sequence.columnsForWidth(320);
        check(cols320 < cols800, "narrow sequence fits fewer columns: " + cols320);
        int prefH320 = sequence.getPreferredSize().height;
        eq(sequence.contentHeightForWidth(320), prefH320, "preferred height recalculated for width 320");
        check(prefH320 > prefH800, "narrow width increases wrap height");
        int rows320 = (13 + cols320 - 1) / cols320;
        eq(rows320 * ColorSlot.SMALL_H + (rows320 - 1) * ColorSequence.VGAP, prefH320,
                "height equals rows * slot height + gaps");
        sequence.getLayout().layoutContainer(sequence);
        eq(0, secondary.get(cols320).getX(), "narrow sequence wraps at first column");
        eq(64, secondary.get(cols320).getWidth(), "narrow sequence keeps slot width");
        eq(44, secondary.get(cols320).getHeight(), "narrow sequence keeps slot height");
        eq((12 % cols320) * (ColorSlot.SMALL_W + ColorSequence.HGAP), emptySlot.getX(),
                "empty slot remains last after wrapping");
        eq((12 / cols320) * (ColorSlot.SMALL_H + ColorSequence.VGAP), emptySlot.getY(),
                "empty slot still occupies last grid cell");

        ColorSequence onlyEmpty = new ColorSequence();
        onlyEmpty.setSlots(List.of(), emptySlot);
        eq(1, onlyEmpty.getSlots().size(), "empty list -> only trailing empty slot");
        check(onlyEmpty.getEmptySlot() == emptySlot, "only slot is empty");
        onlyEmpty.setSize(800, 100);
        eq(ColorSlot.SMALL_H, onlyEmpty.getPreferredSize().height, "empty-only sequence height is one slot");
    }

    private void testSharedGridContainer() {
        check(new ColorSequence() instanceof ColorGridContainer, "ColorSequence extends shared ColorGridContainer");
        EnumMap<MainColorRole, AppColor> allSame = allRolesSame(PALETTE_SERVICE.all().get(0));
        MainColorsContainer main = new MainColorsContainer(allSame, r -> { });
        check(main instanceof ColorGridContainer, "MainColorsContainer extends shared ColorGridContainer");

        eq(64, ColorSlot.SMALL_W, "shared grid slot width constant 64");
        eq(8, ColorGridContainer.HGAP, "shared grid horizontal gap 8");
        eq(10, ColorGridContainer.VGAP, "shared grid vertical gap 10");
        check(new ColorSequence().columnStrategy() instanceof WidthColumnsStrategy,
                "ColorSequence uses WidthColumnsStrategy");
        check(main.columnStrategy() instanceof FixedColumnsStrategy,
                "MainColorsContainer uses FixedColumnsStrategy");
        eq(2, ((FixedColumnsStrategy) main.columnStrategy()).columns(), "fixed strategy wide 2 columns");

        WidthColumnsStrategy width = new WidthColumnsStrategy();
        eq(1, width.columnsFor(0, 64, 8), "width strategy min 1 column at 0 width");
        eq(1, width.columnsFor(71, 64, 8), "width strategy 1 column below 72");
        eq(1, width.columnsFor(72, 64, 8), "width strategy still 1 column at 72");
        eq(1, width.columnsFor(135, 64, 8), "width strategy 1 column below two-slot width 136");
        eq(2, width.columnsFor(136, 64, 8), "width strategy 2 columns at 136");
        eq(14, width.columnsFor(1000, 64, 8), "width strategy 14 columns at 1000");
        FixedColumnsStrategy fixed = new FixedColumnsStrategy(2);
        eq(2, fixed.columnsFor(0, 64, 8), "fixed strategy ignores narrow width");
        eq(2, fixed.columnsFor(5000, 64, 8), "fixed strategy ignores wide width");
        eq(1, new FixedColumnsStrategy(1).columnsFor(500, 64, 8), "fixed strategy 1 column");
        boolean thrown = false;
        try {
            new FixedColumnsStrategy(0);
        } catch (IllegalArgumentException ex) {
            thrown = true;
        }
        check(thrown, "fixed strategy rejects 0 columns");

        AppColor gray = PALETTE_SERVICE.resolve(90, 90, 90);
        ColorSequence sequence = new ColorSequence();
        List<ColorSlot> secondary = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            secondary.add(ColorSlot.secondary(i, 12, gray, () -> { }, () -> { }, () -> { }, () -> { }));
        }
        ColorSlot empty = ColorSlot.empty(() -> { }, () -> { }, () -> { });
        sequence.setSlots(secondary, empty);
        sequence.setSize(800, 100);
        sequence.getLayout().layoutContainer(sequence);
        eq(11, sequence.columnsForWidth(800), "sequence width strategy at 800 -> 11 columns");
        eq(sequence.contentHeightForWidth(800), sequence.getPreferredSize().height,
                "sequence height from shared grid template");
        eq(2 * ColorSlot.SMALL_H + ColorSequence.VGAP, sequence.contentHeightForWidth(800),
                "13 slots at 11 columns -> 2 rows wrap height 94 (44+44+6)");
        for (ColorSlot slot : sequence.getSlots()) {
            eq(ColorSlot.SMALL_W, slot.getPreferredSize().width, "shared grid slot width 64");
            eq(ColorSlot.SMALL_H, slot.getPreferredSize().height, "shared grid slot height 44");
        }
        for (ColorSlot slot : main.getSlots()) {
            eq(ColorSlot.SMALL_W, slot.getPreferredSize().width, "main grid slot width 64 same as secondary");
            eq(ColorSlot.SMALL_H, slot.getPreferredSize().height, "main grid slot height 44 same as secondary");
        }
        check(sequence.getLayout().getClass().getEnclosingClass() == ColorGridContainer.class, "shared grid layout manager");
        check(main.getLayout().getClass().getEnclosingClass() == ColorGridContainer.class, "same shared layout manager class");
    }

    private void testMainColorsContainerOrientations() {
        eq(5, MainColorsContainer.ROLE_COUNT, "5 role slots");
        eq(2, MainColorsContainer.WIDE_COLUMNS, "wide 2 columns");
        eq(3, MainColorsContainer.WIDE_ROWS, "wide 3 rows (2+2+1)");
        eq(136, MainColorsContainer.WIDE_WIDTH, "wide width 2*64+8=136");
        eq(152, MainColorsContainer.WIDE_HEIGHT, "wide height 3*44+2*10=152");
        eq(1, MainColorsContainer.VERTICAL_COLUMNS, "vertical 1 column");
        eq(5, MainColorsContainer.VERTICAL_ROWS, "vertical 5 rows");
        eq(64, MainColorsContainer.VERTICAL_WIDTH, "vertical width 64");
        eq(260, MainColorsContainer.VERTICAL_HEIGHT, "vertical height 5*44+4*10=260");

        EnumMap<MainColorRole, AppColor> colors = new EnumMap<>(MainColorRole.class);
        colors.put(MainColorRole.BACKLIGHT, PALETTE_SERVICE.all().get(0));
        colors.put(MainColorRole.INFINITY, PALETTE_SERVICE.all().get(1));
        colors.put(MainColorRole.CLOSED_DOUBLE_INTEGRAL, PALETTE_SERVICE.all().get(2));
        colors.put(MainColorRole.LAPLACIAN, PALETTE_SERVICE.all().get(3));
        colors.put(MainColorRole.PARTIAL_DERIVATIVE, PALETTE_SERVICE.all().get(4));
        List<MainColorRole> clicked = new ArrayList<>();
        MainColorsContainer container = new MainColorsContainer(colors, clicked::add);
        eq(MainColorsContainer.Orientation.WIDE, container.getOrientation(), "default orientation wide");
        eq(136, container.getPreferredSize().width, "wide preferred width 136");
        eq(152, container.getPreferredSize().height, "wide preferred height 152");
        eq(5, container.getSlots().size(), "container hosts 5 role slots");
        eq(2, container.columnsForWidth(136), "wide columns fixed 2");
        eq(152, container.contentHeightForWidth(136), "wide content height 152");

        int idx = 0;
        for (MainColorRole role : MainColorRole.values()) {
            ColorSlot slot = container.getSlots().get(idx++);
            eq(ColorSlot.Kind.MAIN, slot.kind(), "role slot kind MAIN " + role.code());
            eq(role, slot.mainRole(), "role slot role " + role.code());
            eq(ColorSlot.SMALL_W, slot.getPreferredSize().width, "role slot 64 wide " + role.code());
            eq(ColorSlot.SMALL_H, slot.getPreferredSize().height, "role slot 44 high " + role.code());
            check(slot.getToolTipText().contains(role.title()), "role tooltip contains Russian title " + role.code());
            check(slot.getToolTipText().contains(role.glyph()), "role tooltip contains glyph " + role.code());
            eq(colors.get(role), slot.getColor(), "role slot initial color " + role.code());
            check(UiTheme.glyphFont(Font.BOLD, 20).canDisplayUpTo(role.glyph()) == -1,
                    "glyph font can display " + role.code());
            slot.setSize(ColorSlot.MAIN_W, ColorSlot.MAIN_H);
            BufferedImage mainImg = render(slot);
            ColorSlot control = ColorSlot.secondary(0, 1, colors.get(role), () -> { }, () -> { }, () -> { }, () -> { });
            control.setSize(ColorSlot.SMALL_W, ColorSlot.SMALL_H);
            BufferedImage controlImg = render(control);
            int glyphDiff = 0;
            for (int yy = 8; yy < ColorSlot.MAIN_H - 8; yy++) {
                for (int xx = 10; xx < ColorSlot.MAIN_W - 10; xx++) {
                    if (mainImg.getRGB(xx, yy) != controlImg.getRGB(xx, yy)) {
                        glyphDiff++;
                    }
                }
            }
            check(glyphDiff > 12, "role MAIN slot paints role glyph pixels " + role.code() + " diff=" + glyphDiff);
        }

        container.setSize(136, 152);
        layoutTree(container);
        ColorSlot s0 = container.slotFor(MainColorRole.BACKLIGHT);
        ColorSlot s1 = container.slotFor(MainColorRole.INFINITY);
        ColorSlot s2 = container.slotFor(MainColorRole.CLOSED_DOUBLE_INTEGRAL);
        ColorSlot s3 = container.slotFor(MainColorRole.LAPLACIAN);
        ColorSlot s4 = container.slotFor(MainColorRole.PARTIAL_DERIVATIVE);
        eq(0, container.getSlots().indexOf(s0), "slot order 0 BACKLIGHT");
        eq(0, s0.getX(), "wide slot 0 x");
        eq(0, s0.getY(), "wide slot 0 y");
        eq(64 + 8, s1.getX(), "wide slot 1 x = second column");
        eq(0, s1.getY(), "wide slot 1 y row 0");
        eq(0, s2.getX(), "wide slot 2 wraps to row 1 column 0");
        eq(44 + 10, s2.getY(), "wide slot 2 y row 1");
        eq(64 + 8, s3.getX(), "wide slot 3 row 1 column 1");
        eq(44 + 10, s3.getY(), "wide slot 3 y row 1");
        eq(0, s4.getX(), "wide slot 4 row 2 column 0");
        eq(2 * (44 + 10), s4.getY(), "wide slot 4 y row 2");
        for (ColorSlot slot : container.getSlots()) {
            eq(64, slot.getWidth(), "wide slot width 64");
            eq(44, slot.getHeight(), "wide slot height 44");
        }

        dispatchClick(s1, 32, 22);
        dispatchClick(s3, 32, 22);
        eq(List.of(MainColorRole.INFINITY, MainColorRole.LAPLACIAN), clicked, "role slot clicks dispatch role");

        EnumMap<MainColorRole, AppColor> updated = new EnumMap<>(colors);
        updated.put(MainColorRole.INFINITY, PALETTE_SERVICE.all().get(7));
        container.show(updated, MainColorRole.INFINITY);
        check(s1.getColor().sameRgb(PALETTE_SERVICE.all().get(7)), "show updates INFINITY color");
        check(s0.getColor().sameRgb(PALETTE_SERVICE.all().get(0)), "show keeps BACKLIGHT color");
        check(s1.isSelected(), "only INFINITY selected");
        check(!s0.isSelected() && !s2.isSelected() && !s3.isSelected() && !s4.isSelected(),
                "other role slots not selected");
        container.show(updated, null);
        check(!s1.isSelected(), "show null clears role outline");

        container.setOrientation(MainColorsContainer.Orientation.VERTICAL);
        eq(MainColorsContainer.Orientation.VERTICAL, container.getOrientation(), "vertical orientation set");
        eq(64, container.getPreferredSize().width, "vertical preferred width 64");
        eq(260, container.getPreferredSize().height, "vertical preferred height 260");
        eq(1, container.columnsForWidth(64), "vertical columns fixed 1");
        eq(260, container.contentHeightForWidth(64), "vertical content height 260");
        container.setSize(64, 260);
        layoutTree(container);
        int i = 0;
        for (MainColorRole role : MainColorRole.values()) {
            ColorSlot slot = container.slotFor(role);
            eq(0, slot.getX(), "vertical slot x column 0 " + role.code());
            eq(i * (44 + 10), slot.getY(), "vertical slot y row " + i);
            eq(64, slot.getWidth(), "vertical slot width 64");
            eq(44, slot.getHeight(), "vertical slot height 44");
            i++;
        }
        container.setOrientation(MainColorsContainer.Orientation.WIDE);
        eq(136, container.getPreferredSize().width, "wide restored width 136");
        eq(152, container.getPreferredSize().height, "wide restored height 152");
        boolean thrown = false;
        try {
            container.setOrientation(null);
        } catch (IllegalArgumentException ex) {
            thrown = true;
        }
        check(thrown, "null orientation rejected");
    }

    private static EnumMap<MainColorRole, AppColor> allRolesSame(AppColor color) {
        EnumMap<MainColorRole, AppColor> map = new EnumMap<>(MainColorRole.class);
        for (MainColorRole role : MainColorRole.values()) {
            map.put(role, color);
        }
        return map;
    }

    private static void setSecondaryCount(ColorSequence sequence, ColorSlot empty, int count) {
        AppColor gray = PALETTE_SERVICE.resolve(90, 90, 90);
        List<ColorSlot> secondary = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            secondary.add(ColorSlot.secondary(i, count, gray, () -> { }, () -> { }, () -> { }, () -> { }));
        }
        sequence.setSlots(secondary, empty);
    }

    private void testCoordinatorAdaptiveOrientation() {
        eq(136, CapacityOrientationStrategy.WIDE_MAIN_WIDTH, "policy wide main width 136");
        eq(64, CapacityOrientationStrategy.VERTICAL_MAIN_WIDTH, "policy vertical main width 64");
        eq(19, CapacityOrientationStrategy.MAIN_TO_LIST_GAP, "policy main-to-list gap 19");
        CapacityOrientationStrategy policy = new CapacityOrientationStrategy();
        // contentWidth 800 -> availableWide = 800-136-19=645 -> colsWide=(645+4)/68=9
        eq(9, CapacityOrientationStrategy.wideColumnsForContentWidth(800), "wide line capacity at 800 is 9");
        eq(10, CapacityOrientationStrategy.verticalColumnsForContentWidth(800),
                "vertical line capacity at 800 is 10 (more width for secondary)");
        eq(MainColorsContainer.Orientation.WIDE, policy.choose(800, 9), "9 slots fit wide line -> wide");
        eq(MainColorsContainer.Orientation.VERTICAL, policy.choose(800, 10), "10 slots exceed wide line -> vertical");
        eq(MainColorsContainer.Orientation.WIDE, policy.choose(800, 1), "empty list one slot -> wide");
        eq(MainColorsContainer.Orientation.WIDE, policy.choose(200, 1), "empty list stays wide even narrow");
        eq(MainColorsContainer.Orientation.VERTICAL, policy.choose(400, 5), "narrow width threshold 3+ -> vertical");
        eq(MainColorsContainer.Orientation.WIDE, policy.choose(400, 3), "narrow width 3 slots fit wide line");

        MainColorsContainer main = new MainColorsContainer(allRolesSame(PALETTE_SERVICE.all().get(0)), r -> { });
        ColorSequence sequence = new ColorSequence();
        ColorSlot empty = ColorSlot.empty(() -> { }, () -> { }, () -> { });
        SelectedColorsPanel panel = new SelectedColorsPanel(main, sequence, policy);
        setSecondaryCount(sequence, empty, 0);
        panel.setSize(800, 152);
        layoutTree(panel);
        eq(MainColorsContainer.Orientation.WIDE, main.getOrientation(), "empty list wide");
        eq(0, main.getX(), "main x=0");
        eq(0, main.getY(), "main y=0");
        eq(136, main.getWidth(), "wide main width 136");
        eq(152, main.getHeight(), "wide main height 152");
        eq(136 + 19, sequence.getX(), "secondary x = mainW + 19");
        eq(0, sequence.getY(), "secondary y=0");
        eq(800 - 136 - 19, sequence.getWidth(), "secondary gets remaining width in wide");
        eq(44, sequence.getHeight(), "one row secondary height 44");
        eq(152, panel.contentHeightForWidth(800), "body height max(main 152, seq 44) = 152");

        setSecondaryCount(sequence, empty, 8); // 9 slots with empty -> fits wide line
        panel.setSize(800, 152);
        layoutTree(panel);
        eq(MainColorsContainer.Orientation.WIDE, main.getOrientation(), "9 slots wide");
        eq(136, main.getWidth(), "9 slots wide main width 136");
        eq(800 - 136 - 19, sequence.getWidth(), "9 slots secondary width wide remainder");
        eq(44, sequence.getPreferredSize().height, "9 secondary slots single row");

        setSecondaryCount(sequence, empty, 9); // 10 slots -> > colsWide 9 -> vertical
        panel.setSize(800, 260);
        layoutTree(panel);
        eq(MainColorsContainer.Orientation.VERTICAL, main.getOrientation(), "10 slots switch to vertical");
        eq(64, main.getWidth(), "vertical main width 64");
        eq(260, main.getHeight(), "vertical main height 260 not clipped");
        eq(64 + 19, sequence.getX(), "vertical secondary x = 64+19=83");
        eq(800 - 64 - 19, sequence.getWidth(), "vertical secondary gets wider remaining width 717");
        check(sequence.getWidth() > 800 - 136 - 19, "vertical secondary gets more width than wide");
        eq(44, sequence.getHeight(), "10 slots fit one vertical row (colsVert=10)");
        eq(260, panel.contentHeightForWidth(800), "body height max(main 260, seq 44) = 260");
        eq(260, panel.getPreferredSize().height, "panel preferred height 260 in vertical");
        eq(0, sequence.getSlots().get(9).getY(), "empty slot last in vertical single row");
        eq(9 * (64 + 4), sequence.getSlots().get(9).getX(), "empty slot last at column 9 of wider secondary");

        // Детерминированное правило без осцилляции: повторные раскладки не меняют ориентацию.
        for (int repeat = 0; repeat < 6; repeat++) {
            panel.setSize(800, 260);
            layoutTree(panel);
            eq(MainColorsContainer.Orientation.VERTICAL, main.getOrientation(), "no oscillation stays vertical #" + repeat);
            eq(64, main.getWidth(), "vertical width stable #" + repeat);
            eq(260, main.getHeight(), "vertical height stable #" + repeat);
        }
        setSecondaryCount(sequence, empty, 8); // back to 9 slots -> fits wide line -> wide again
        panel.setSize(800, 152);
        layoutTree(panel);
        eq(MainColorsContainer.Orientation.WIDE, main.getOrientation(), "back to wide when slots <= colsWide");
        eq(136, main.getWidth(), "wide width restored 136");
        eq(152, main.getHeight(), "wide height restored 152");
        for (int repeat = 0; repeat < 4; repeat++) {
            layoutTree(panel);
            eq(MainColorsContainer.Orientation.WIDE, main.getOrientation(), "no oscillation stays wide #" + repeat);
        }

        // Изменение ширины карточки меняет порог: узко vertical, шире снова wide.
        setSecondaryCount(sequence, empty, 3); // 4 slots
        panel.setSize(400, 260);
        layoutTree(panel);
        // at 400 colsWide=(400-155+4)/68=3 -> 4 > 3 -> vertical
        eq(MainColorsContainer.Orientation.VERTICAL, main.getOrientation(), "width 400: 4 slots force vertical");
        eq(64, main.getWidth(), "width 400 vertical main width 64");
        panel.setSize(700, 152);
        layoutTree(panel);
        // at 700 colsWide=(700-155+4)/68=8 -> 4 <= 8 -> wide
        eq(MainColorsContainer.Orientation.WIDE, main.getOrientation(), "width 700: 4 slots fit wide -> wide");
        eq(136, main.getWidth(), "width 700 wide main width 136");

        // Много цветов: vertical остаётся vertical, даже если вертикальный режим требует несколько строк.
        setSecondaryCount(sequence, empty, 30); // 31 slots
        panel.setSize(400, 400);
        layoutTree(panel);
        eq(MainColorsContainer.Orientation.VERTICAL, main.getOrientation(), "31 slots narrow stay vertical (multi-row)");
        // vertical at 400 -> seqW=400-64-19=317 -> cols=(317+4)/68=4 -> rows=8 -> 8*44+7*6=394
        eq(4, CapacityOrientationStrategy.columnsForAvailable(400 - 64 - 19), "vertical capacity at 400 is 4");
        eq(394, panel.contentHeightForWidth(400), "31 slots at width 400 wrap to 394 high body");
        eq(394, sequence.getHeight(), "sequence height 394 after layout");
        eq(260, main.getHeight(), "vertical main height 260 not clipped by taller sequence");
        eq(394, panel.getPreferredSize().height, "panel wrap height follows taller secondary grid");
        panel.setSize(800, 280);
        layoutTree(panel);
        eq(MainColorsContainer.Orientation.VERTICAL, main.getOrientation(), "31 slots wide still vertical");
        eq(260, panel.contentHeightForWidth(800), "31 slots at 800: seq rows 4 (194) < main 260 -> body 260");
        eq(194, sequence.getHeight(), "31 slots at 800 vertical sequence height 4 rows = 194");
    }

    private void testSelectedColorsCardIntegration() throws IOException {
        Harness h = freshWithState(st -> {
            for (int i = 0; i < 12; i++) {
                st.addSelected(PALETTE_SERVICE.all().get(i));
            }
        });
        try {
            SelectedColorsCard card = new SelectedColorsCard(h.controller);
            SelectedColorsPanel panel = findComponent(card, SelectedColorsPanel.class);
            MainColorsContainer main = findComponent(card, MainColorsContainer.class);
            ColorSequence sequence = findComponent(card, ColorSequence.class);
            check(panel != null && main != null && sequence != null, "card hosts coordinator, main roles and sequence");
            check(panel.mainColors() == main && panel.sequence() == sequence, "coordinator owns both containers");

            card.setSize(1210, 600);
            layoutTree(card);
            eq(MainColorsContainer.Orientation.WIDE, main.getOrientation(), "wide card keeps main roles wide");
            eq(136, main.getWidth(), "card wide main width 136");
            eq(152, main.getHeight(), "card wide main height 152");
            eq(19, sequence.getX() - (main.getX() + main.getWidth()), "card gap main->sequence = 19 px");
            check(sequence.getWidth() > 0, "secondary sequence gets width in card");
            int prefHeightWide = card.getPreferredSize().height;

            ColorPickerViewModel vm = h.controller.viewModel();
            card.render(vm);
            for (MainColorRole role : MainColorRole.values()) {
                ColorSlot slot = main.slotFor(role);
                check(slot.getColor().sameRgb(PALETTE_SERVICE.all().get(6)), "role slot shows state color " + role.code());
                eq(role == MainColorRole.BACKLIGHT, slot.isSelected(),
                        "initial outline only BACKLIGHT " + role.code());
            }
            h.controller.onMainSwatchClicked(MainColorRole.LAPLACIAN);
            h.controller.onPickerColorChanged(AppColor.rgb(17, 34, 51), 210f, 60f, 80f);
            vm = h.controller.viewModel();
            card.render(vm);
            check(main.slotFor(MainColorRole.LAPLACIAN).isSelected(), "clicked role outlined in card");
            check(!main.slotFor(MainColorRole.BACKLIGHT).isSelected(), "other role not outlined");
            check(main.slotFor(MainColorRole.LAPLACIAN).getColor().sameRgb(AppColor.rgb(17, 34, 51)),
                    "edited role slot color updated");
            check(main.slotFor(MainColorRole.BACKLIGHT).getColor().sameRgb(PALETTE_SERVICE.all().get(6)),
                    "BACKLIGHT slot unchanged by LAPLACIAN edit");

            // Сужаем карточку: при 13 слотах и ширине 820 (контент 792) порог wide-строки 9 -> vertical, высота растёт.
            card.setSize(820, 600);
            layoutTree(card);
            eq(MainColorsContainer.Orientation.VERTICAL, main.getOrientation(), "narrow card switches roles to vertical");
            eq(64, main.getWidth(), "vertical card main width 64");
            eq(260, main.getHeight(), "vertical card main height 260");
            eq(19, sequence.getX() - (main.getX() + main.getWidth()), "vertical gap still 19 px");
            check(sequence.getWidth() > 0, "secondary sequence keeps width in vertical");
            eq(260, panel.getPreferredSize().height, "panel wrap height 260 in vertical");
            int prefHeightVertical = card.getPreferredSize().height;
            check(prefHeightVertical > prefHeightWide, "card wrap height grows in vertical: "
                    + prefHeightWide + " -> " + prefHeightVertical);
            check(prefHeightVertical >= 260 + 24 + 10, "card wrap height includes vertical main height 260 + header/insets: "
                    + prefHeightVertical);
            eq(prefHeightVertical, card.getPreferredSize().height, "card preferred height stays wrap height in vertical");

            card.setSize(1210, 600);
            layoutTree(card);
            eq(MainColorsContainer.Orientation.WIDE, main.getOrientation(), "widened card returns roles to wide");
            eq(136, main.getWidth(), "wide main width restored 136");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testSelectedClearButtonTrashPinnedTopRight() throws IOException {
        Harness h = fresh();
        try {
            for (int i = 0; i < 8; i++) {
                AppColor color = AppColor.rgb(20 + i * 25, 80, 140 - i * 8);
                h.controller.onPickerColorChanged(color, 210f, 50f, 60f);
                h.controller.onAddCurrentClicked();
            }
            SelectedColorsCard card = new SelectedColorsCard(h.controller);
            List<javax.swing.JLabel> labels = new ArrayList<>();
            collectComponents(card, javax.swing.JLabel.class, labels);
            javax.swing.JLabel title = null;
            for (javax.swing.JLabel label : labels) {
                if ("Список выбранных цветов".equals(label.getText())) {
                    title = label;
                }
            }
            List<TrashButton> trashButtons = new ArrayList<>();
            collectComponents(card, TrashButton.class, trashButtons);
            check(title != null && !trashButtons.isEmpty(), "selected card title and trash button found");
            TrashButton trash = trashButtons.get(0);
            SelectedColorsPanel gridBody = findComponent(card, SelectedColorsPanel.class);
            check(gridBody != null && trash.getParent() == title.getParent()
                            && trash.getParent() == gridBody.getParent(),
                    "flat root hierarchy: title, grid body and trash button are siblings in root MigLayout");
            eq(TrashButton.SIZE, trash.getPreferredSize().width, "trash button preferred width 28");
            eq(TrashButton.SIZE, trash.getPreferredSize().height, "trash button preferred height 28");
            check(trash.getText() == null || trash.getText().isEmpty(), "trash button has no text label");
            check(trash.getToolTipText() != null && trash.getToolTipText().contains("Очистить список"),
                    "trash button tooltip explains delete all");
            check(trash.getAccessibleContext().getAccessibleName() != null
                            && trash.getAccessibleContext().getAccessibleName().contains("Очистить список"),
                    "trash button accessible name explains delete all");

            BufferedImage buttonImg = new BufferedImage(TrashButton.SIZE, TrashButton.SIZE,
                    BufferedImage.TYPE_INT_ARGB);
            Graphics2D bgG = buttonImg.createGraphics();
            try {
                trash.setSize(TrashButton.SIZE, TrashButton.SIZE);
                trash.paint(bgG);
            } finally {
                bgG.dispose();
            }
            int cornerAlpha = (buttonImg.getRGB(4, 4) >>> 24) & 255;
            check(cornerAlpha > 40 && cornerAlpha < 240,
                    "trash button background is semi-transparent alpha=" + cornerAlpha);
            int maxAlpha = 0;
            for (int y = 0; y < TrashButton.SIZE; y++) {
                for (int x = 0; x < TrashButton.SIZE; x++) {
                    maxAlpha = Math.max(maxAlpha, (buttonImg.getRGB(x, y) >>> 24) & 255);
                }
            }
            check(maxAlpha > cornerAlpha + 20,
                    "trash icon strokes are more opaque than background: " + maxAlpha + " > " + cornerAlpha);

            int width = 810;
            card.setSize(width, card.preferredHeightForWidth(width));
            layoutTree(card);
            check(title.isVisible() && isVisibleInTree(trash, card), "full selected card shows title and trash button");
            int headerButtonY = absY(trash);
            int headerButtonRight = absX(trash) + trash.getWidth();
            check(headerButtonRight >= absX(card) + width - 9,
                    "header trash button sits at card top-right: right=" + headerButtonRight);
            int headerTopPadding = headerButtonY - absY(card);
            int headerRightPadding = absX(card) + width - headerButtonRight;
            check(Math.abs(headerTopPadding - headerRightPadding) <= 1,
                    "header trash button top/right paddings equal: top=" + headerTopPadding
                            + " right=" + headerRightPadding);

            int guard = 0;
            while (card.degradedLevel(Compressible.Axis.VERTICAL) < 5 && guard++ < 10) {
                check(card.applyNextStep(Compressible.Axis.VERTICAL) > 0,
                        "selected vertical step applies: " + card.degradedLevel(Compressible.Axis.VERTICAL));
                card.setSize(width, card.preferredHeightForWidth(width));
                layoutTree(card);
                check(isVisibleInTree(trash, card),
                        "trash button stays visible through vertical degradation level "
                                + card.degradedLevel(Compressible.Axis.VERTICAL));
            }
            eq(5, card.degradedLevel(Compressible.Axis.VERTICAL), "vertical degradation reaches header hide");
            check(!isVisibleInTree(title, card), "title hides at final vertical level");
            check(isVisibleInTree(trash, card), "trash button remains visible after header title hides");
            int hiddenButtonY = absY(trash);
            int cardTop = absY(card);
            check(hiddenButtonY == headerButtonY,
                    "trash button stays pinned at top padding without vertical movement: "
                            + headerButtonY + " vs " + hiddenButtonY);
            int topPadding = hiddenButtonY - cardTop;
            int rightPadding = absX(card) + width - (absX(trash) + trash.getWidth());
            check(topPadding <= 8, "trash button top corner padding is small: " + topPadding);
            check(Math.abs(topPadding - rightPadding) <= 1,
                    "trash button top and right corner paddings equal: top=" + topPadding
                            + " right=" + rightPadding);
            check(rightPadding <= 8 && rightPadding >= 5,
                    "trash button right padding is about half of side padding 14: " + rightPadding);
            int hiddenRight = absX(trash) + trash.getWidth();
            check(hiddenRight >= absX(card) + width - 9,
                    "hidden-header trash button stays pinned to right edge: right=" + hiddenRight);
            check(trash.getParent() == title.getParent() && trash.getParent() == gridBody.getParent(),
                    "hidden-header trash button still direct child of root container, not grid body");
            check(card.getPreferredSize().height > 0, "selected card remains measurable at hidden header");
            // Клик по иконке очищает список выбранных цветов
            int beforeSelected = h.controller.viewModel().selectedColors().size();
            check(beforeSelected > 0, "selected colors present before trash click");
            trash.doClick();
            eq(0, h.controller.viewModel().selectedColors().size(), "trash button click clears all selected colors");

            check(card.reset(Compressible.Axis.VERTICAL) > 0, "vertical reset occupied px");
            card.setSize(width, card.preferredHeightForWidth(width));
            layoutTree(card);
            check(card.degradedLevel(Compressible.Axis.VERTICAL) == 0, "vertical reset restored full selected card");
            check(isVisibleInTree(title, card), "title returns after reset");
            check(isVisibleInTree(trash, card), "trash button returns top-right after reset");
            check(Math.abs(absY(trash) - headerButtonY) <= 2,
                    "trash button returns to header row: " + headerButtonY + " vs " + absY(trash));
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testHeaderPanelLeftWidth() {
        HeaderPanel header = new HeaderPanel();
        header.setSize(1200, 78);
        BufferedImage img = new BufferedImage(1200, 78, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            header.paint(g);
        } finally {
            g.dispose();
        }
        check(alphaAt(img, 10, 40) > 0, "header paints background at left x=10");
        check(alphaAt(img, 1190, 40) == 0, "header right side stays transparent at x=1190");
        check(alphaAt(img, 10, 76) > 0, "accent line painted at left h-2");
        check(alphaAt(img, 1190, 76) == 0, "accent line not painted at right h-2");
        int rightmostPainted = -1;
        for (int x = 1199; x >= 0; x--) {
            if (alphaAt(img, x, 40) > 0) {
                rightmostPainted = x;
                break;
            }
        }
        check(rightmostPainted > 0 && rightmostPainted < 900,
                "header painted only in left brand width: " + rightmostPainted);

        HeaderPanel fixed = new HeaderPanel(() -> 500);
        fixed.setSize(1200, 78);
        BufferedImage fixedImg = new BufferedImage(1200, 78, BufferedImage.TYPE_INT_ARGB);
        Graphics2D fg = fixedImg.createGraphics();
        try {
            fixed.paint(fg);
        } finally {
            fg.dispose();
        }
        check(alphaAt(fixedImg, 499, 40) > 0, "header supplier fill paints background up to x=499");
        check(alphaAt(fixedImg, 500, 40) == 0, "header supplier fill stops at x=500");
        check(alphaAt(fixedImg, 10, 76) > 0, "header supplier fill paints accent line at left h-2");
        check(alphaAt(fixedImg, 499, 76) > 0, "header supplier fill paints accent line up to x=499");
        check(alphaAt(fixedImg, 500, 76) == 0, "header supplier fill accent line stops at x=500");
        check(alphaAt(fixedImg, 1190, 40) == 0, "header supplier fill leaves right edge transparent");

        HeaderPanel full = new HeaderPanel(() -> Integer.MAX_VALUE);
        full.setSize(1200, 78);
        BufferedImage fullImg = new BufferedImage(1200, 78, BufferedImage.TYPE_INT_ARGB);
        Graphics2D fullG = fullImg.createGraphics();
        try {
            full.paint(fullG);
        } finally {
            fullG.dispose();
        }
        check(alphaAt(fullImg, 0, 40) > 0, "header max fill paints left edge");
        check(alphaAt(fullImg, 1199, 40) > 0, "header max fill clamps to component width");
        check(alphaAt(fullImg, 1199, 76) > 0, "header max fill paints accent line at right edge");
    }

    private static int alphaAt(BufferedImage img, int x, int y) {
        return (img.getRGB(x, y) >>> 24) & 0xFF;
    }

    private static <T> T findComponent(Container root, Class<T> type) {
        if (type.isInstance(root)) {
            return type.cast(root);
        }
        for (Component child : root.getComponents()) {
            if (child instanceof Container nested) {
                T found = findComponent(nested, type);
                if (found != null) {
                    return found;
                }
            } else if (type.isInstance(child)) {
                return type.cast(child);
            }
        }
        return null;
    }

    private void testPaletteStripWidth() {
        eq(64, PaletteSwatch.WIDTH, "palette swatch width 64");
        eq(44, PaletteSwatch.HEIGHT, "palette swatch height 44");
        eq(64, ColorSlot.SMALL_W, "palette swatch width matches selected color slot");
        eq(44, ColorSlot.SMALL_H, "palette swatch height matches selected color slot");
        eq(236, PaletteCard.CARD_WIDTH, "palette card narrow width = 3 swatches 64 + gaps + padding + former scrollbar allowance");
        PaletteCard card = new PaletteCard(PALETTE_SERVICE.all());
        eq(236, card.getPreferredSize().width, "palette card preferred width stays narrow baseline 236");
        eq(24, PALETTE_SERVICE.all().size(), "24 presets in palette strip (4 themes)");
        check(card instanceof ColorPicker, "PaletteCard implements ColorPicker contract");
        eq(3, PaletteCard.columnsFor(236), "narrow palette card 236 has 3 columns");
        eq(10, PaletteCard.columnsFor(792), "full-width palette 792 has 10 columns");
        eq(11, PaletteCard.columnsFor(809), "full-width palette 809 has 11 columns");
        PaletteCard wide = new PaletteCard(PALETTE_SERVICE.all());
        wide.setSize(792, 100);
        java.awt.Dimension widePref = wide.getPreferredSize();
        eq(236, widePref.width, "wide palette preferred width stays reference 236");
        eq(3, (24 + PaletteCard.columnsFor(792) - 1) / PaletteCard.columnsFor(792),
                "24 presets at 792 (10 columns) wrap into 3 rows");
        check(widePref.height >= 170 && widePref.height <= 220,
                "wide palette height is compact 3 rows: " + widePref.height);
        PaletteCard narrow = new PaletteCard(PALETTE_SERVICE.all());
        narrow.setSize(PaletteCard.CARD_WIDTH, 100);
        java.awt.Dimension narrowPref = narrow.getPreferredSize();
        eq(8, (24 + PaletteCard.columnsFor(236) - 1) / PaletteCard.columnsFor(236),
                "24 presets at narrow 236 (3 columns) wrap into 8 rows");
        check(narrowPref.height > 360, "narrow palette 8 rows is taller than 360: " + narrowPref.height);
        check(widePref.height < narrowPref.height,
                "wide compact 3-row palette shorter than narrow 8-row: " + widePref.height + " < " + narrowPref.height);
    }

    private void testPaletteCardColorPicker() {
        PaletteCard card = new PaletteCard(PALETTE_SERVICE.all());
        check(card instanceof ColorPicker, "PaletteCard implements ColorPicker");
        check(card.component() == card, "palette ColorPicker component is the card itself");
        int[] events = {0};
        AppColor[] emitted = {null};
        HsvColor[] emittedHsv = {null};
        card.setOnColorChanged((c, hsv) -> {
            events[0]++;
            emitted[0] = c;
            emittedHsv[0] = hsv;
        });

        card.showColor(new HsvColor(210f, 0.6f, 0.8f));
        eq(0, events[0], "palette showColor emits no event");
        check(Math.abs(card.selectedHsv().hue() - 210f) < 1e-3f, "palette showColor stores hue");
        int[] rgb = HsvColor.hsvToRgb(210f, 0.6f, 0.8f);
        check(card.selectedColor().sameRgb(AppColor.rgb(rgb[0], rgb[1], rgb[2])), "palette showColor stores color");

        List<PaletteSwatch> swatches = new ArrayList<>();
        collectComponents(card, PaletteSwatch.class, swatches);
        eq(24, swatches.size(), "palette hosts 24 PaletteSwatch views");
        AppColor b2 = PALETTE_SERVICE.all().get(7);
        PaletteSwatch target = null;
        for (PaletteSwatch sw : swatches) {
            if (sw.getColor() == b2) {
                target = sw;
                break;
            }
        }
        check(target != null, "B2 swatch present");
        target.setSize(PaletteSwatch.WIDTH, PaletteSwatch.HEIGHT);
        dispatchClick(target, PaletteSwatch.WIDTH / 2, PaletteSwatch.HEIGHT / 2);
        eq(1, events[0], "palette swatch click emits one ColorPicker event");
        eq(b2, emitted[0], "emitted color is clicked palette preset");
        check(emittedHsv[0] != null && Math.abs(emittedHsv[0].saturation() - HsvColor.rgbToHsv(b2.r, b2.g, b2.b)[1]) < 1e-6f,
                "emitted HSV matches preset");
        eq(b2, card.selectedColor(), "clicked preset becomes selected color state");
        card.showColor(new HsvColor(120f, 0.5f, 0.5f));
        eq(1, events[0], "palette showColor after click still emits nothing");
    }

    private void testPaletteHighlight() {
        PaletteCard card = new PaletteCard(PALETTE_SERVICE.all());
        List<PaletteSwatch> swatches = new ArrayList<>();
        collectComponents(card, PaletteSwatch.class, swatches);
        eq(24, swatches.size(), "palette highlight test has 24 swatches");
        eq(-1, card.highlightedPresetIndex(), "palette starts without highlighted preset");
        for (PaletteSwatch swatch : swatches) {
            check(!swatch.isSelected(), "palette swatch starts unselected");
        }

        PaletteSwatch target = swatches.get(5);
        target.setSize(PaletteSwatch.WIDTH, PaletteSwatch.HEIGHT);
        eq(64, target.getWidth(), "swatch width 64");
        eq(44, target.getHeight(), "swatch height 44");
        BufferedImage idle = render(target);

        card.showHighlight(5);
        eq(5, card.highlightedPresetIndex(), "showHighlight stores preset index 5");
        for (int i = 0; i < swatches.size(); i++) {
            eq(i == 5, swatches.get(i).isSelected(), "only swatch 5 selected, index " + i);
        }
        check(target.isSelected(), "swatch 5 selected flag true");
        target.setSize(PaletteSwatch.WIDTH, PaletteSwatch.HEIGHT);
        eq(64, target.getWidth(), "selected swatch width stays 64");
        eq(44, target.getHeight(), "selected swatch height stays 44");
        BufferedImage lit = render(target);
        int diff = 0;
        int icePx = 0;
        int lightInner = 0;
        int idleIce = 0;
        for (int y = 0; y < target.getHeight(); y++) {
            for (int x = 0; x < target.getWidth(); x++) {
                int idlePx = idle.getRGB(x, y);
                int litPx = lit.getRGB(x, y);
                if (idlePx != litPx) {
                    diff++;
                }
                if (isLightBlueIce(litPx)) {
                    icePx++;
                }
                if (isLightBlueIce(idlePx)) {
                    idleIce++;
                }
                int r = (litPx >> 16) & 0xFF;
                int g = (litPx >> 8) & 0xFF;
                int b = litPx & 0xFF;
                if (r >= 180 && g >= 180 && b >= 180) {
                    lightInner++;
                }
            }
        }
        check(diff > 5, "selected palette swatch paints frame: diff=" + diff);
        check(icePx > 10, "selected palette swatch outer frame is ICE: " + icePx);
        check(icePx > idleIce, "ICE frame appears only when selected: " + idleIce + " -> " + icePx);
        check(lightInner > 3, "selected palette swatch has light inner edge: " + lightInner);

        card.showHighlight(-1);
        eq(-1, card.highlightedPresetIndex(), "showHighlight(-1) clears preset index");
        for (PaletteSwatch swatch : swatches) {
            check(!swatch.isSelected(), "showHighlight(-1) clears every swatch");
        }
        card.showHighlight(99);
        eq(-1, card.highlightedPresetIndex(), "showHighlight(99) outside palette clears");
        card.showColor(HsvColor.fromRgb(17, 34, 51));
        card.showHighlight(-1);
        eq(-1, card.highlightedPresetIndex(), "custom edited color leaves no palette frame");
        for (PaletteSwatch swatch : swatches) {
            check(!swatch.isSelected(), "custom color leaves every palette swatch unselected");
        }
        card.showHighlight(0);
        card.showHighlight(0);
        eq(0, card.highlightedPresetIndex(), "repeated showHighlight(0) keeps index 0");
        check(swatches.get(0).isSelected(), "repeated showHighlight keeps swatch 0 selected");
    }

    private void testAssignmentCard() throws IOException {
        Harness h = freshLegacy();
        try {
            AssignmentCard card = new AssignmentCard(h.controller.viewModel());
            List<WindowTile> tiles = new ArrayList<>();
            List<CornerLabel> corners = new ArrayList<>();
            collectComponents(card, WindowTile.class, tiles);
            collectComponents(card, CornerLabel.class, corners);
            eq(Assignment.WINDOWS_PER_CORNER, 11, "windows per corner");
            eq(Assignment.CORNERS, 4, "corners");
            eq(44, tiles.size(), "assignment card has 44 window tiles");
            eq(4, corners.size(), "assignment card has 4 corner labels");
            for (WindowTile tile : tiles) {
                eq(44, tile.getPreferredSize().height, "compact window tile height");
            }
            for (CornerLabel corner : corners) {
                eq(44, corner.getPreferredSize().height, "compact corner label height");
            }
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testAssignmentHorizontalElasticOrder() throws IOException {
        Harness h = freshLegacy();
        try {
            AssignmentCard card = new AssignmentCard(h.controller.viewModel());
            List<CornerLabel> corners = new ArrayList<>();
            List<WindowTile> tiles = new ArrayList<>();
            collectComponents(card, CornerLabel.class, corners);
            collectComponents(card, WindowTile.class, tiles);
            eq(4, corners.size(), "elastic test sees 4 corner labels");
            eq(44, tiles.size(), "elastic test sees 44 window tiles");

            card.setSize(ColorPickerLayoutState.ASSIGNMENT_HORIZONTAL_FULL_WIDTH, 500);
            layoutTree(card);
            int fullLabelWidth = corners.get(0).getWidth();
            int fullTileWidth = tiles.get(0).getWidth();
            eq(108, fullLabelWidth, "full assignment card keeps label column 108");

            card.setSize(860, 500);
            layoutTree(card);
            int midLabelWidth = corners.get(0).getWidth();
            check(midLabelWidth >= 88 && midLabelWidth <= 90,
                    "label column absorbs horizontal shrink first: " + midLabelWidth);
            int midTileWidth = tiles.get(0).getWidth();
            check(Math.abs(midTileWidth - fullTileWidth) <= 1,
                    "window tiles keep width while label slack remains: " + midTileWidth + " vs " + fullTileWidth);

            int sharedMinimum = 0;
            int sharedCompactMinimum = 0;
            for (CornerLabel corner : corners) {
                sharedMinimum = Math.max(sharedMinimum, corner.minimumContentWidth());
                sharedCompactMinimum = Math.max(sharedCompactMinimum, corner.minimumCompactContentWidth());
            }
            card.setSize(843, 500);
            layoutTree(card);
            eq(sharedMinimum, corners.get(0).getWidth(), "843 label column shrinks to dual-line text minimum");
            check(!corners.get(0).isTextHidden(), "843 left corner text still shown");
            check(tiles.get(0).isTextVisible(), "843 tile inscriptions still visible before tile shrink");
            check(Math.abs(tiles.get(0).getWidth() - fullTileWidth) <= 1, "843 tiles keep full width");

            card.setSize(825, 500);
            layoutTree(card);
            eq(sharedCompactMinimum, corners.get(0).getWidth(),
                    "825 empty space around left text removed down to compact single-line width");
            check(!corners.get(0).isTextHidden(), "825 compact УГОЛ text still shown");
            check(Math.abs(tiles.get(0).getWidth() - fullTileWidth) <= 1,
                    "825 tiles still keep full width while label column compresses");
            eq(44, tiles.get(0).getHeight(), "825 tiles keep height 44 while label compresses");
            check(tiles.get(0).isTextVisible(), "825 tile inscriptions still visible");

            card.setSize(800, 500);
            layoutTree(card);
            check(corners.get(0).isTextHidden() && corners.get(0).getWidth() < sharedCompactMinimum,
                    "800 corner label text disappears and its column collapses: " + corners.get(0).getWidth());
            check(Math.abs(tiles.get(0).getWidth() - fullTileWidth) <= 1,
                    "800 tiles still keep full width while label column collapses");
            check(tiles.get(0).isTextVisible(), "800 tile inscriptions remain until tiles actually shrink");

            card.setSize(763, 500);
            layoutTree(card);
            eq(0, corners.get(0).getWidth(), "763 label column fully collapsed to zero before tile shrink");
            check(Math.abs(tiles.get(0).getWidth() - fullTileWidth) <= 1,
                    "763 tiles keep full width after label column and left gap gone");
            check(tiles.get(0).isTextVisible(), "763 tile inscriptions still visible at tile shrink boundary");

            card.setSize(700, 500);
            layoutTree(card);
            eq(0, corners.get(0).getWidth(), "700 label column stays collapsed");
            check(!tiles.get(0).isTextVisible(),
                    "700 tile inscriptions disappear once window tiles really start shrinking");
            check(tiles.get(0).getWidth() < fullTileWidth - 3,
                    "700 tile width shrinks after left label slack exhausted: " + tiles.get(0).getWidth());

            card.setSize(ColorPickerLayoutState.ASSIGNMENT_HORIZONTAL_FULL_WIDTH, 500);
            layoutTree(card);
            eq(108, corners.get(0).getWidth(), "label blank restores at full width");
            check(!corners.get(0).isTextHidden(), "corner label text restores at full width");
            check(tiles.get(0).isTextVisible(), "tile inscriptions restore at full width");
            check(Math.abs(tiles.get(0).getWidth() - fullTileWidth) <= 1,
                    "window tiles restore full width after growth");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testAssignmentHorizontalDeepCompression() throws IOException {
        Harness h = freshLegacy();
        try {
            AssignmentCard card = new AssignmentCard(h.controller.viewModel());
            List<CornerLabel> corners = new ArrayList<>();
            List<WindowTile> tiles = new ArrayList<>();
            List<JPanel> grids = new ArrayList<>();
            collectComponents(card, CornerLabel.class, corners);
            collectComponents(card, WindowTile.class, tiles);
            collectComponents(card, JPanel.class, grids);
            JPanel tileGrid = null;
            for (JPanel panel : grids) {
                if (panel.getLayout() instanceof GridLayout && panel.getComponentCount() == 11) {
                    tileGrid = panel;
                    break;
                }
            }
            check(tileGrid != null, "tile grid found for horizontal compression test");

            card.setSize(879, 500);
            layoutTree(card);
            WindowTile fullTile = tiles.get(0);
            eq(108, corners.get(0).getWidth(), "879 label column full 108");
            eq(44, fullTile.getHeight(), "879 tile height 44");
            int fullTileWidth = fullTile.getWidth();
            check(fullTile.isTextVisible(), "879 tile inscriptions visible");
            eq(6, ((GridLayout) tileGrid.getLayout()).getHgap(), "879 tile gap 6");

            card.setSize(800, 500);
            layoutTree(card);
            WindowTile shrunkTile = tiles.get(0);
            check(corners.get(0).isTextHidden() && corners.get(0).getWidth() < 54,
                    "800 corner labels text hidden and column collapsing first: " + corners.get(0).getWidth());
            check(shrunkTile.isTextVisible(),
                    "800 tile inscriptions still visible while labels are removed, tiles not shrunk yet");
            check(Math.abs(shrunkTile.getWidth() - fullTileWidth) <= 1,
                    "800 tile width unchanged while label column absorbs shrink: " + shrunkTile.getWidth());
            check(shrunkTile.getHeight() <= 44, "tile height does not grow at 800");

            card.setSize(600, 500);
            layoutTree(card);
            WindowTile shrunk600 = tiles.get(0);
            check(!shrunk600.isTextVisible(), "600 tile inscriptions hidden once tiles shrink");
            check(shrunk600.getWidth() < fullTileWidth - 3,
                    "600 tile width shrinks after label space reused: " + shrunk600.getWidth());
            check(shrunk600.getHeight() <= 44, "600 tile height capped by row height 44");

            card.setSize(580, 500);
            layoutTree(card);
            WindowTile square580 = tiles.get(0);
            check(!square580.isTextVisible(), "580 tile inscriptions hidden");
            check(Math.abs(square580.getWidth() - square580.getHeight()) <= 2,
                    "580 tiles become square: " + square580.getWidth() + "x" + square580.getHeight());
            check(square580.getWidth() < 46, "580 tiles smaller than preferred 46: " + square580.getWidth());
            eq(6, ((GridLayout) tileGrid.getLayout()).getHgap(), "580 tile gaps still 6 before gap compression");
            eq(0, corners.get(0).getWidth(), "580 corner label column fully removed");
            check(corners.get(0).isTextHidden(), "580 corner label text hidden");
            int square580Width = square580.getWidth();

            card.setSize(450, 500);
            layoutTree(card);
            WindowTile midTile = tiles.get(0);
            check(midTile.getWidth() < square580Width, "450 tiles continue shrinking: " + midTile.getWidth());
            check(Math.abs(midTile.getWidth() - midTile.getHeight()) <= 2,
                    "450 tiles stay square: " + midTile.getWidth() + "x" + midTile.getHeight());
            eq(6, ((GridLayout) tileGrid.getLayout()).getHgap(), "450 tile gaps still 6 before gap compression");
            int midTileWidth = midTile.getWidth();

            card.setSize(380, 500);
            layoutTree(card);
            int gap380 = ((GridLayout) tileGrid.getLayout()).getHgap();
            check(gap380 < 6 && gap380 >= 2, "380 tile gaps start compressing after tiles: " + gap380);
            WindowTile tile380 = tiles.get(0);
            check(tile380.getWidth() < midTileWidth, "380 tiles continue shrinking: " + tile380.getWidth());

            card.setSize(330, 500);
            layoutTree(card);
            WindowTile tinyTile = tiles.get(0);
            eq(2, ((GridLayout) tileGrid.getLayout()).getHgap(), "330 tile gaps compressed to 2");
            check(tinyTile.getWidth() >= 24 && tinyTile.getWidth() <= 30
                            && tinyTile.getHeight() >= 24 && tinyTile.getHeight() <= 30,
                    "330 tiles stay visible squares with labels removed: "
                            + tinyTile.getWidth() + "x" + tinyTile.getHeight());
            check(Math.abs(tinyTile.getWidth() - tinyTile.getHeight()) <= 2,
                    "330 tiles stay square: " + tinyTile.getWidth() + "x" + tinyTile.getHeight());
            check(!tinyTile.isTextVisible(), "330 tile inscriptions hidden");
            eq(0, corners.get(0).getWidth(), "330 corner label column collapsed to zero for tile space");
            check(corners.get(0).isTextHidden(), "330 corner label text hidden");
            WindowTile lastTile = tiles.get(tiles.size() - 1);
            int rightEdge = SwingUtilities.convertPoint(lastTile, lastTile.getWidth(), 0, card).x;
            int rightMargin = 330 - rightEdge;
            check(rightMargin > 0 && rightMargin * 2 < tinyTile.getWidth(),
                    "330 right grid margin much smaller than half tile: margin=" + rightMargin
                            + " tile=" + tinyTile.getWidth());
            check(rightMargin <= 10, "330 right grid margin compressed to <=10 px: " + rightMargin);

            card.setSize(879, 500);
            layoutTree(card);
            eq(108, corners.get(0).getWidth(), "879 restores label column 108");
            eq(44, corners.get(0).getHeight(), "879 restores corner label height 44");
            check(!corners.get(0).isTextHidden(), "879 restores corner label text");
            check(tiles.get(0).isTextVisible(), "879 restores tile inscriptions");
            check(Math.abs(tiles.get(0).getWidth() - fullTileWidth) <= 1, "879 restores tile width");
            eq(44, tiles.get(0).getHeight(), "879 restores tile height 44");
            eq(6, ((GridLayout) tileGrid.getLayout()).getHgap(), "879 restores tile gap 6");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testAssignmentVerticalDeepCompression() throws IOException {
        Harness h = freshLegacy();
        try {
            AssignmentCard card = new AssignmentCard(h.controller.viewModel());
            List<WindowTile> tiles = new ArrayList<>();
            List<CornerLabel> corners = new ArrayList<>();
            collectComponents(card, WindowTile.class, tiles);
            collectComponents(card, CornerLabel.class, corners);
            card.setSize(879, 700);
            layoutTree(card);
            int fullHeight = card.preferredHeightForWidth(879);
            eq(44, tiles.get(0).getHeight(), "vertical test full tile height 44");
            check(tiles.get(0).isTextVisible(), "vertical test full tile text visible");

            int[] expectedRows = {44, 44, 44, 38, 32, 27, 22, 22};
            for (int level = 1; level <= 7; level++) {
                int release = card.nextStepRelease(Compressible.Axis.VERTICAL);
                check(release > 0, "vertical step " + level + " releases height: " + release);
                int applied = card.applyNextStep(Compressible.Axis.VERTICAL);
                check(applied > 0, "vertical step " + level + " applies: " + applied);
                eq(level, card.degradedLevel(Compressible.Axis.VERTICAL), "vertical level " + level);
                if (level == 3) {
                    check(!tiles.get(0).isTextVisible(),
                            "tile inscriptions disappear as soon as tile shrink starts at level 3");
                }
                card.setSize(879, 700);
                layoutTree(card);
                eq(expectedRows[level], tiles.get(0).getHeight(),
                        "vertical level " + level + " tile height");
                eq(expectedRows[level], corners.get(0).getHeight(),
                        "vertical level " + level + " corner label height follows tile row");
            }
            check(card.preferredHeightForWidth(879) < fullHeight - 80,
                    "vertical compression saves more than 80 px before collapse: "
                            + (fullHeight - card.preferredHeightForWidth(879)));
            eq(0, card.nextStepRelease(Compressible.Axis.VERTICAL), "no vertical steps after padding level 7");
            int compressedHeight = card.preferredHeightForWidth(879);
            check(card.reset(Compressible.Axis.VERTICAL) > 0, "vertical reset restores height");
            eq(0, card.degradedLevel(Compressible.Axis.VERTICAL), "vertical reset back to level 0");
            card.setSize(879, 700);
            layoutTree(card);
            eq(fullHeight, card.preferredHeightForWidth(879), "vertical full height restored");
            eq(44, tiles.get(0).getHeight(), "vertical full tile height restored");
            check(tiles.get(0).isTextVisible(), "vertical full tile text restored");
            check(compressedHeight < fullHeight, "compressed height below full");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testAssignmentWidthFallbackInlineCompression() throws IOException {
        Harness h = fresh();
        try {
            ColorPickerViewModel vm = h.controller.viewModel();
            ColorTablesHost tables = new ColorTablesHost(h.controller, vm, () -> { }, () -> { }, () -> { });
            List<WindowTile> tiles = new ArrayList<>();
            List<CornerLabel> corners = new ArrayList<>();
            collectComponents(tables.assignmentCard(), WindowTile.class, tiles);
            collectComponents(tables.assignmentCard(), CornerLabel.class, corners);
            check(!tiles.isEmpty() && !corners.isEmpty(), "assignment tiles and labels found in host");
            int statusH = new StatusBarPanel().getPreferredSize().height;
            int headerH = new HeaderPanel().getPreferredSize().height;
            ColorPickerLayoutState.Result narrow = tables.apply(true, 1620, 1200, statusH, headerH, false, 810);
            eq(778, narrow.widths().tablesWidth(), "1620 frame width fallback tables 778");
            check(narrow.widthFallback(), "1620 width fallback active");
            check(narrow.showAssignment() && !narrow.showAssignmentButton(),
                    "width fallback keeps compressed assignment inline");
            check(!tables.paletteCard().isVisible() && tables.assignmentCard().isVisible(),
                    "palette collapsed while assignment card remains visible");
            eq(2, tables.fallbackPanel().buttons().size(), "fallback plaque offers palette and details buttons only");
            eq(2, tables.assignmentCard().degradedLevel(Compressible.Axis.HORIZONTAL),
                    "width fallback hides assignment pill/subtitle horizontally");
            tables.panel().setSize(778, 1000);
            layoutTree(tables.panel());
            check(corners.get(0).isTextHidden() && corners.get(0).getWidth() < 30,
                    "width fallback removes УГОЛ labels and collapses their column first: "
                            + corners.get(0).getWidth());
            check(tiles.get(0).isTextVisible(),
                    "778 tiles not shrunk yet keep inscriptions after label space reuse");
            check(Math.abs(tiles.get(0).getWidth() - 61) <= 2,
                    "778 tiles stay full size while label column gives up space: " + tiles.get(0).getWidth());

            ColorPickerLayoutState.Result minimal = tables.apply(true, 1172, 1200, statusH, headerH, false, 810);
            eq(330, minimal.widths().tablesWidth(), "minimum tables width 330");
            check(minimal.showAssignment() && !minimal.showAssignmentButton(),
                    "assignment stays inline compressed at minimum tables width 330");
            check(tables.assignmentCard().isVisible(), "assignment card visible at minimum width");
            eq(2, tables.fallbackPanel().buttons().size(), "minimum width pager keeps palette+details buttons");
            check(!tables.fallbackPanel().isVertical(), "minimum width inline pager stays readable row");
            tables.panel().setSize(330, 1000);
            layoutTree(tables.panel());
            check(tiles.get(0).getWidth() >= 24 && tiles.get(0).getWidth() <= 30
                            && tiles.get(0).getHeight() >= 24 && tiles.get(0).getHeight() <= 30,
                    "minimum width compresses assignment tiles to visible squares: "
                            + tiles.get(0).getWidth() + "x" + tiles.get(0).getHeight());
            check(!tiles.get(0).isTextVisible(), "minimum width hides assignment tile inscriptions");
            eq(0, corners.get(0).getWidth(), "minimum width removes corner label column completely");
            WindowTile lastTile = tiles.get(tiles.size() - 1);
            int rightEdge = SwingUtilities.convertPoint(lastTile, lastTile.getWidth(), 0,
                    tables.assignmentCard()).x;
            int rightMargin = 330 - rightEdge;
            check(rightMargin > 0 && rightMargin * 2 < tiles.get(0).getWidth(),
                    "minimum width right grid margin much smaller than half tile: margin=" + rightMargin
                            + " tile=" + tiles.get(0).getWidth());

            ColorPickerLayoutState.Result restored = tables.apply(true, 1808, 1200, statusH, headerH, false);
            eq(879, restored.widths().tablesWidth(), "1808 frame restores tables 879");
            check(!restored.fallback() && restored.showAssignment(), "full width restores assignment card");
            eq(0, tables.assignmentCard().degradedLevel(Compressible.Axis.HORIZONTAL),
                    "full width restores assignment horizontal steps");
            tables.panel().setSize(879, 1000);
            layoutTree(tables.panel());
            check(tiles.get(0).isTextVisible(),
                    "full width restores tile inscriptions");
            check(!corners.get(0).isTextHidden() && corners.get(0).getWidth() == 108,
                    "full width restores corner labels 108 and their text");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testWheelZoom() {
        eq(0.15f, StandRenderViewState.wheelZoom(1).zoomLog(), "one notch up zooms in by 0.15");
        eq(-0.3f, StandRenderViewState.wheelZoom(-2).zoomLog(), "two notches down zoom out");
        check(!StandRenderEngine.hasMotion(StandRenderViewState.wheelZoom(0)), "zero rotation gives no motion");
        check(Math.abs(StandRenderViewState.wheelZoom(0.25).zoomLog() - 0.0375f) < 1e-6f,
                "precise trackpad rotation keeps fraction");
    }

    private void testSecondarySlotBackspaceRemove() {
        int[] removed = {0};
        ColorSlot slot = ColorSlot.secondary(0, 2, AppColor.rgb(10, 20, 30), () -> { }, () -> { }, () -> { },
                () -> removed[0]++);
        eq("remove", slot.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0)),
                "Backspace is bound to remove on a secondary slot");
        eq("remove", slot.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0)),
                "Delete stays bound to remove on a secondary slot");
        javax.swing.Action remove = slot.getActionMap().get("remove");
        check(remove != null, "remove action exists");
        remove.actionPerformed(null);
        eq(1, removed[0], "remove action removes the secondary slot");
        ColorSlot main = ColorSlot.main(MainColorRole.BACKLIGHT, AppColor.rgb(1, 2, 3), () -> { });
        eq(null, main.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0)),
                "main slot has no Backspace binding");
        ColorSlot empty = ColorSlot.empty(() -> { }, () -> { }, () -> { });
        eq(null, empty.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0)),
                "empty slot has no Backspace binding");
    }

    private void testClickGesture() {
        JPanel component = new JPanel();
        component.setSize(100, 100);
        ClickGesture gesture = new ClickGesture();

        gesture.pressed(mouseEvent(component, MouseEvent.MOUSE_PRESSED, 10, 10,
                MouseEvent.BUTTON1, MouseEvent.BUTTON1_DOWN_MASK));
        eq(10, gesture.pressX(), "pressX remembers press point");
        eq(10, gesture.pressY(), "pressY remembers press point");
        check(gesture.released(mouseEvent(component, MouseEvent.MOUSE_RELEASED, 13, 12,
                MouseEvent.BUTTON1, 0)), "trackpad jitter 3x2 px within 4 px still clicks");

        gesture.pressed(mouseEvent(component, MouseEvent.MOUSE_PRESSED, 10, 10,
                MouseEvent.BUTTON1, MouseEvent.BUTTON1_DOWN_MASK));
        check(!gesture.released(mouseEvent(component, MouseEvent.MOUSE_RELEASED, 15, 10,
                MouseEvent.BUTTON1, 0)), "5 px move is not a click");

        gesture.pressed(mouseEvent(component, MouseEvent.MOUSE_PRESSED, 10, 10,
                MouseEvent.BUTTON3, MouseEvent.BUTTON3_DOWN_MASK));
        check(!gesture.released(mouseEvent(component, MouseEvent.MOUSE_RELEASED, 10, 10,
                MouseEvent.BUTTON3, 0)), "right button press/release is not a left click");

        gesture.pressed(mouseEvent(component, MouseEvent.MOUSE_PRESSED, 10, 10,
                MouseEvent.BUTTON1, MouseEvent.BUTTON1_DOWN_MASK));
        check(gesture.released(mouseEvent(component, MouseEvent.MOUSE_RELEASED, 10, 10,
                MouseEvent.BUTTON1, 0)), "release inside component at press point clicks");

        gesture.pressed(mouseEvent(component, MouseEvent.MOUSE_PRESSED, 10, 10,
                MouseEvent.BUTTON1, MouseEvent.BUTTON1_DOWN_MASK));
        check(!gesture.released(mouseEvent(component, MouseEvent.MOUSE_RELEASED, 150, 150,
                MouseEvent.BUTTON1, 0)), "release outside component does not click");
        check(!gesture.released(mouseEvent(component, MouseEvent.MOUSE_RELEASED, 10, 10,
                MouseEvent.BUTTON1, 0)), "release after failed release without new press does not click");
    }

    private void testClickJitterSlots() {
        int[] selected = {0};
        ColorSlot slot = ColorSlot.secondary(0, 1, PALETTE_SERVICE.all().get(0), () -> selected[0]++,
                () -> { }, () -> { }, () -> { });
        slot.setSize(ColorSlot.SMALL_W, ColorSlot.SMALL_H);
        dispatchPressRelease(slot, 32, 22, 35, 23);
        eq(1, selected[0], "secondary ColorSlot jitter 3x1 px selects");
        dispatchPressRelease(slot, 32, 22, 45, 22);
        eq(1, selected[0], "secondary ColorSlot 13 px move does not select");

        int[] swatchClicks = {0};
        PaletteSwatch swatch = new PaletteSwatch(PALETTE_SERVICE.all().get(0), () -> swatchClicks[0]++);
        swatch.setSize(PaletteSwatch.WIDTH, PaletteSwatch.HEIGHT);
        dispatchPressRelease(swatch, 20, 20, 22, 21);
        eq(1, swatchClicks[0], "PaletteSwatch jitter 2x1 px clicks");
        dispatchPressRelease(swatch, 20, 20, 20, 30);
        eq(1, swatchClicks[0], "PaletteSwatch 10 px move does not click");

        int[] commits = {0};
        int[] cancels = {0};
        ColorSlot pending = ColorSlot.empty(() -> { }, () -> commits[0]++, () -> cancels[0]++);
        pending.setSize(ColorSlot.SMALL_W, ColorSlot.SMALL_H);
        pending.setPending(true, PALETTE_SERVICE.all().get(0));
        dispatchPressRelease(pending, 31, 22, 34, 22);
        eq(1, commits[0], "pending slot activates by press point (left half at x=31)");
        eq(0, cancels[0], "pending slot uses pressX, not release x=34 of right half");
    }

    private void testTablesMeasureHeights() throws IOException {
        Harness h = fresh();
        try {
            ColorTablesPanel col = new ColorTablesPanel(new VerticalColumnLayout(4));
            ColorPickerCard color = new ColorPickerCard(h.controller);
            SelectedColorsCard selected = new SelectedColorsCard(h.controller);
            PaletteCard palette = new PaletteCard(PALETTE_SERVICE.all());
            AssignmentCard assignment = new AssignmentCard(h.controller.viewModel());
            col.add(color);
            col.add(selected);
            col.add(palette);
            col.add(assignment);
            col.setSize(792, 100);
            boolean[] before = {color.isVisible(), selected.isVisible(), palette.isVisible(), assignment.isVisible(),
                    col.isVisible()};
            int[] heights792 = col.measureHeights(792);
            eq(4, heights792.length, "measureHeights returns 4 heights");
            boolean[] after = {color.isVisible(), selected.isVisible(), palette.isVisible(), assignment.isVisible(),
                    col.isVisible()};
            for (int i = 0; i < before.length; i++) {
                eq(before[i], after[i], "visibility unchanged by measurement " + i);
            }
            check(heights792[0] >= 272, "color FULL height >= 272: " + heights792[0]);
            eq(selected.preferredHeightForWidth(792), heights792[1], "selected height measured at width 792");
            eq(palette.preferredHeightForWidth(792), heights792[2], "palette height measured at width 792");
            eq(assignment.preferredHeightForWidth(792), heights792[3], "assignment height measured at width 792");
            check(heights792[2] >= 170 && heights792[2] <= 220, "palette at 792 wraps into 3 rows: " + heights792[2]);

            palette.setVisible(false);
            int[] hiddenHeights = col.measureHeights(330);
            check(!palette.isVisible(), "measurement keeps hidden palette hidden");
            check(hiddenHeights[2] > heights792[2], "hidden palette still measured at 330 (more rows): "
                    + hiddenHeights[2] + " > " + heights792[2]);
            eq(palette.preferredHeightForWidth(330), hiddenHeights[2], "hidden palette height at 330");
            palette.setVisible(true);

            eq(ColorTablesPanel.FULL_WIDTH, 792, "tables full width constant 792");
            eq(ColorTablesPanel.MIN_WIDTH, 330, "tables minimum width constant 330");
            col.setSize(330, 100);
            eq(792, col.getPreferredSize().width, "tables preferred width stays max(792, ...)");
            eq(330, col.getMinimumSize().width, "tables minimum width is 330, not hardcoded 792");
            int[] heights330 = col.measureHeights(330);
            eq(palette.preferredHeightForWidth(330), heights330[2], "palette at 330 measured without tables preferred size");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testLayoutStateWidthsFallbackButtons() {
        eq(490, ColorPickerLayoutState.VIEW_MIN_WIDTH, "view min width 490");
        eq(466, ColorPickerLayoutState.VIEW_MIN_HEIGHT, "view min height 466");
        eq(870, ColorPickerLayoutState.DOCKED_MIN_WIDTH, "docked min width 870");
        ColorPickerLayoutState.Widths w1634 = ColorPickerLayoutState.widths(true, 1634);
        eq(810, w1634.leftCell(), "1634 left cell 810");
        eq(810, w1634.rightCell(), "1634 right cell 810");
        eq(792, w1634.tablesWidth(), "1634 tables 792");
        eq(792, w1634.viewWidth(), "1634 view 792");
        ColorPickerLayoutState.Result r1634 = ColorPickerLayoutState.solve(input(true, 1634, 1200));
        eq(ColorPickerLayoutState.Mode.FULL, r1634.mode(), "1634 mode FULL");
        check(!r1634.fallback(), "1634 no fallback");
        ColorPickerLayoutState.Widths w1633 = ColorPickerLayoutState.widths(true, 1633);
        eq(810, w1633.leftCell(), "1633 left cell 810 (view keeps full width)");
        eq(809, w1633.rightCell(), "1633 right cell 809");
        eq(791, w1633.tablesWidth(), "1633 tables 791");
        eq(792, w1633.viewWidth(), "1633 view 792 unchanged");
        ColorPickerLayoutState.Result r1633 = ColorPickerLayoutState.solve(input(true, 1633, 1200));
        eq(ColorPickerLayoutState.Mode.NO_DETAILS, r1633.mode(), "1633 mode NO_DETAILS");
        check(r1633.fallback(), "1633 fallback true");
        eq(2, r1633.buttons().count(), "1633 palette+details buttons with assignment inline");
        ColorPickerLayoutState.Widths w1412 = ColorPickerLayoutState.widths(true, 1412);
        eq(810, w1412.leftCell(), "1412 left cell 810");
        eq(570, w1412.tablesWidth(), "1412 tables 570");
        eq(792, w1412.viewWidth(), "1412 view 792");
        eq(ColorPickerLayoutState.Mode.NO_DETAILS,
                ColorPickerLayoutState.solve(input(true, 1412, 1200)).mode(), "1412 NO_DETAILS boundary");
        ColorPickerLayoutState.Widths w1411 = ColorPickerLayoutState.widths(true, 1411);
        eq(569, w1411.tablesWidth(), "1411 tables 569");
        eq(792, w1411.viewWidth(), "1411 view 792");
        eq(ColorPickerLayoutState.Mode.HEX_ONLY,
                ColorPickerLayoutState.solve(input(true, 1411, 1200)).mode(), "1411 HEX_ONLY boundary");
        ColorPickerLayoutState.Widths w1300 = ColorPickerLayoutState.widths(true, 1300);
        eq(810, w1300.leftCell(), "1300 left cell 810");
        eq(476, w1300.rightCell(), "1300 right cell 476");
        eq(458, w1300.tablesWidth(), "1300 tables 458");
        eq(792, w1300.viewWidth(), "1300 view 792");
        ColorPickerLayoutState.Widths w1230 = ColorPickerLayoutState.widths(true, 1230);
        eq(388, w1230.tablesWidth(), "1230 tables 388");
        ColorPickerLayoutState.Widths w1229 = ColorPickerLayoutState.widths(true, 1229);
        eq(387, w1229.tablesWidth(), "1229 tables 387");
        ColorPickerLayoutState.Widths w1200 = ColorPickerLayoutState.widths(true, 1200);
        eq(810, w1200.leftCell(), "1200 left cell 810");
        eq(376, w1200.rightCell(), "1200 right cell 376");
        eq(358, w1200.tablesWidth(), "1200 tables 358");
        eq(792, w1200.viewWidth(), "1200 view 792");
        ColorPickerLayoutState.Widths w1172 = ColorPickerLayoutState.widths(true, 1172);
        eq(810, w1172.leftCell(), "1172 left cell 810");
        eq(348, w1172.rightCell(), "1172 right cell 348 minimum");
        eq(330, w1172.tablesWidth(), "1172 tables 330 minimum");
        eq(792, w1172.viewWidth(), "1172 view 792 unchanged");
        ColorPickerLayoutState.Widths w1171 = ColorPickerLayoutState.widths(true, 1171);
        eq(809, w1171.leftCell(), "1171 left cell starts shrinking");
        eq(348, w1171.rightCell(), "1171 right cell stays 348");
        eq(330, w1171.tablesWidth(), "1171 tables stay 330");
        eq(791, w1171.viewWidth(), "1171 view starts shrinking");
        ColorPickerLayoutState.Widths w1110 = ColorPickerLayoutState.widths(true, 1110);
        eq(748, w1110.leftCell(), "1110 left cell 748");
        eq(330, w1110.tablesWidth(), "1110 tables stay 330");
        eq(730, w1110.viewWidth(), "1110 view 730");
        ColorPickerLayoutState.Widths w1109 = ColorPickerLayoutState.widths(true, 1109);
        eq(747, w1109.leftCell(), "1109 left cell 747");
        eq(330, w1109.tablesWidth(), "1109 tables stay 330");
        eq(729, w1109.viewWidth(), "1109 view 729");
        ColorPickerLayoutState.Result r1109 = ColorPickerLayoutState.solve(input(true, 1109, 1200));
        eq(ColorPickerLayoutState.Mode.HEX_ONLY, r1109.mode(), "1109 mode HEX_ONLY");
        ColorPickerLayoutState.Widths w900 = ColorPickerLayoutState.widths(true, 900);
        eq(538, w900.leftCell(), "900 left cell 538");
        eq(330, w900.tablesWidth(), "900 tables 330");
        eq(520, w900.viewWidth(), "900 view 520");
        ColorPickerLayoutState.Widths w870 = ColorPickerLayoutState.widths(true, 870);
        eq(330, w870.tablesWidth(), "870 tables 330");
        eq(508, w870.leftCell(), "870 left cell 508");
        eq(490, w870.viewWidth(), "870 view 490");
        ColorPickerLayoutState.Widths w869 = ColorPickerLayoutState.widths(true, 869);
        eq(w870, w869, "below 870 clamped to policy minimum widths");
        ColorPickerLayoutState.Widths wCompact828 = ColorPickerLayoutState.widths(false, 828);
        eq(792, wCompact828.tablesWidth(), "compact 828 tables 792");
        ColorPickerLayoutState.Widths wCompact827 = ColorPickerLayoutState.widths(false, 827);
        eq(791, wCompact827.tablesWidth(), "compact 827 tables 791");
        ColorPickerLayoutState.Widths wCompact366 = ColorPickerLayoutState.widths(false, 366);
        eq(330, wCompact366.tablesWidth(), "compact 366 tables 330");

        ColorPickerLayoutState.ButtonMetrics m2 = ColorPickerLayoutState.solve(input(true, 1634, 1200, false)).buttons();
        eq(0, m2.count(), "full mode has no fallback buttons");

        ColorPickerLayoutState.Result rf792 = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 400, 30, 78, 272, 208, 188, 210, true, false));
        check(rf792.fallback(), "height fallback at small content height");
        ColorPickerLayoutState.ButtonMetrics b792Two = rf792.buttons();
        eq(2, b792Two.count(), "full-height fallback has palette + assignment buttons");
        eq(380, b792Two.buttonWidth(), "792/2 button width 380");
        eq(40, b792Two.buttonHeight(), "792/2 button height 40");
        eq(13, b792Two.fontSize(), "792/2 font 13");
        eq(56, b792Two.pagerHeight(), "792/2 pager height 56");

        ColorPickerLayoutState.Result rf1633 = ColorPickerLayoutState.solve(input(true, 1633, 1200));
        ColorPickerLayoutState.ButtonMetrics b792TwoInline = rf1633.buttons();
        eq(2, b792TwoInline.count(), "791 inline assignment fallback pager has palette+details buttons");
        eq(379, b792TwoInline.buttonWidth(), "791/2 button width 379");
        eq(40, b792TwoInline.buttonHeight(), "791/2 button height 40");
        eq(13, b792TwoInline.fontSize(), "791/2 font 13");
        eq(56, b792TwoInline.pagerHeight(), "791/2 pager height 56");
        check(rf1633.showAssignment(), "791 width keeps assignment card visible compressed");
        check(!rf1633.showAssignmentButton(), "no assignment button while assignment card visible");

        ColorPickerLayoutState.Result rf870 = ColorPickerLayoutState.solve(input(true, 870, 1200));
        ColorPickerLayoutState.ButtonMetrics b330TwoInline = rf870.buttons();
        eq(2, b330TwoInline.count(), "330 inline assignment fallback pager has palette+details buttons");
        eq(149, b330TwoInline.buttonWidth(), "330/2 button width 149");
        eq(24, b330TwoInline.buttonHeight(), "330/2 button height 24");
        eq(9, b330TwoInline.fontSize(), "330/2 font 9");
        eq(40, b330TwoInline.pagerHeight(), "330/2 row pager height 16+24");
        check(!b330TwoInline.vertical(), "330/2 inline buttons stay readable row");
        check(rf870.showAssignment(), "330 width keeps assignment card visible compressed");
        eq(272 + 208 + 128 + 8, rf870.floorH(), "330 floorH reserves deepest collapsed column pager 128");
        eq(30 + 18 + Math.max(272 + 208 + 128 + 8, 78 + 466), rf870.minContentH(),
                "docked minContentH accounts for deepest button column at 330");
        eq(664, rf870.minContentH(), "measured min content height with deepest column buttons 664");
        eq(30 + 18 + Math.max(rf870.visibleH(), 78 + 466), rf870.requiredContentH(),
                "docked requiredContentH includes compressed assignment card and inline pager");
        eq(790, rf870.requiredContentH(), "330 required content height with compressed assignment 790");
        check(!b792Two.vertical(), "792/2 stays horizontal row");

        ColorPickerLayoutState.Result rfNoAssign = ColorPickerLayoutState.solve(input(true, 870, 1200, false));
        ColorPickerLayoutState.ButtonMetrics b330Two = rfNoAssign.buttons();
        eq(2, b330Two.count(), "SHOW_ASSIGNMENT=false pager 2 buttons");
        eq(149, b330Two.buttonWidth(), "330/2 button width 149");
        eq(24, b330Two.buttonHeight(), "330/2 button height 24");
        eq(9, b330Two.fontSize(), "330/2 font 9");
        eq(40, b330Two.pagerHeight(), "330/2 row pager height 16+24");
        check(!b330Two.vertical(), "330/2 still fits readable row (149 >= 116)");
        check(!rfNoAssign.showAssignmentButton(), "no assignment button when hidden");
    }

    private void testLayoutStateHeightDetails() {
        ColorPickerLayoutState.Result full = ColorPickerLayoutState.solve(input(true, 1634, 1200));
        eq(272 + 208 + 188 + 210 + 4 * 3, full.fullH(), "fullH sums cards and 4 px gaps");
        check(full.floorH() < full.fullH(), "floorH smaller than fullH at full width");
        eq(272 + 208 + 56 + 8, full.floorH(), "full-width floorH 272+208+pager56+8");
        check(!full.heightFallback(), "tall content no height fallback");

        ColorPickerLayoutState.Result shortContent = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 700, 30, 78, 272, 208, 188, 210, true, false));
        check(shortContent.heightFallback(), "available height below fullH enters height fallback");
        check(shortContent.fallback(), "height fallback implies fallback");
        check(!shortContent.showPalette(), "fallback hides palette card");
        check(!shortContent.showAssignment(), "fallback hides assignment card");
        check(shortContent.showColor() && shortContent.showSelected(), "fallback keeps color and selected cards");
        check(shortContent.showFallback(), "fallback pager visible");
        eq(shortContent.floorH(), shortContent.visibleH(), "in degraded FULL state visibleH equals floorH");
        ColorPickerLayoutState.Result taller = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 1000, 30, 78, 272, 208, 188, 210, true, false));
        check(!taller.heightFallback(), "available height above fullH exits fallback");
        eq(taller.fullH(), taller.visibleH(), "exit fallback returns visibleH to fullH");

        ColorPickerLayoutState.Result noDetails = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1500, 1200, 30, 78, 269, 208, 188, 210, true, false));
        eq(ColorPickerLayoutState.Mode.NO_DETAILS, noDetails.mode(), "1500 no details mode");
        check(!noDetails.detailsOpen(), "details not open without request");
        check(noDetails.showDetailsButton(), "details button offered in fallback with non-FULL mode");
        ColorPickerLayoutState.Result details = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1500, 1200, 30, 78, 269, 208, 188, 210, true, true));
        check(details.detailsOpen(), "details open in fallback non-FULL");
        check(!details.showColor() && !details.showSelected(), "details hide color and selected cards in main window");
        eq(details.buttons().pagerHeight(), details.visibleH(), "details window content is pager only");
        eq(details.buttons().pagerHeight(), details.floorH(), "details floor is pager height");
        eq(269 + 208 + details.buttons().pagerHeight() + 8, noDetails.floorH(),
                "closed details floor keeps color+selected+pager+8");
        ColorPickerLayoutState.Result detailsNoFallback = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 1200, 30, 78, 272, 208, 188, 210, true, true));
        check(!detailsNoFallback.detailsOpen(), "details do not open at FULL width without fallback");
        ColorPickerLayoutState.Result detailsFull = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 700, 30, 78, 272, 208, 188, 210, true, true));
        check(!detailsFull.detailsOpen(), "details do not open in FULL mode even in height fallback");

        ColorPickerLayoutState.Result fullWidthDocked = ColorPickerLayoutState.solve(input(true, 1634, 1200));
        eq(30 + 18 + Math.max(fullWidthDocked.visibleH(), 78 + 466), fullWidthDocked.requiredContentH(),
                "docked requiredContentH uses status+18+max(visible, header+466)");
        eq(30 + 18 + Math.max(fullWidthDocked.fullH(), 78 + 466), fullWidthDocked.requiredFullContentH(),
                "docked requiredFullContentH uses fullH");
        eq(30 + 18 + Math.max(fullWidthDocked.floorH(), 78 + 466), fullWidthDocked.minContentH(),
                "docked minContentH uses floorH");
        eq(870, fullWidthDocked.minContentW(), "docked min width 870");
        eq(592, fullWidthDocked.minContentH(), "measured docked content minimum height 592");
        ColorPickerLayoutState.Result tinyCards = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 150, 30, 78, 10, 10, 10, 0, false, false));
        check(tinyCards.floorH() < 78 + 466, "tiny cards floor below view height");
        eq(30 + 18 + (78 + 466), tinyCards.minContentH(), "docked min height still keeps view 466");
        eq(30 + 18 + (78 + 466), tinyCards.requiredContentH(), "docked required height keeps view 466");
        eq(30 + 18 + (78 + 466), tinyCards.requiredFullContentH(), "docked required full height keeps view 466");
        ColorPickerLayoutState.Result compact = ColorPickerLayoutState.solve(input(false, 828, 1200));
        eq(78 + 18 + compact.visibleH() + 30, compact.requiredContentH(), "compact requiredContentH");
        eq(366, compact.minContentW(), "compact min width 366");
        ColorPickerLayoutState.Result noAssign = ColorPickerLayoutState.solve(input(true, 1500, 1200, false));
        eq(2, noAssign.buttons().count(), "no assignment -> 2 buttons");
        eq(272 + 208 + 188 + 4 * 2, ColorPickerLayoutState.solve(input(true, 1634, 1200, false)).fullH(),
                "SHOW_ASSIGNMENT=false fullH uses 3 cards");
    }

    private void testLayoutStateCollapsedHeader() {
        ColorPickerLayoutState.Result tinyFull = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 150, 30, 78, 10, 10, 10, 0, false, false));
        ColorPickerLayoutState.Result tinyNoSub = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 150, 30, 66, 10, 10, 10, 0, false, false));
        ColorPickerLayoutState.Result tinyCollapsed = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 150, 30, 0, 10, 10, 10, 0, false, false));
        eq(84, tinyCollapsed.floorH(), "tiny cards floorH 84");
        eq(30 + 18 + (78 + 466), tinyFull.minContentH(), "full header tiny cards min keeps 78+466");
        eq(30 + 18 + (66 + 466), tinyNoSub.minContentH(), "NO_SUBTITLE tiny cards min keeps 66+466");
        eq(30 + 18 + 466, tinyCollapsed.minContentH(), "collapsed header docked min = status+18+max(floorH,466)");
        eq(30 + 18 + 466, tinyCollapsed.requiredContentH(), "collapsed header requiredContentH uses 466 view");
        eq(30 + 18 + 466, tinyCollapsed.requiredFullContentH(), "collapsed header requiredFullContentH uses 466 view");
        eq(514, tinyCollapsed.minContentH(), "collapsed tiny cards min height 514 instead of 592");

        ColorPickerLayoutState.Result realFull = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 870, 1200, 30, 78, 293, 272, 188, 210, true, false));
        ColorPickerLayoutState.Result realCollapsed = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 870, 1200, 30, 0, 293, 272, 188, 210, true, false));
        eq(701, realFull.floorH(), "real colors floorH 701 (293+272+column pager 128+8)");
        check(realCollapsed.floorH() > 466, "real colors floorH dominates 466: " + realCollapsed.floorH());
        eq(30 + 18 + Math.max(realCollapsed.floorH(), 466), realCollapsed.minContentH(),
                "collapsed header docked min uses floorH when floorH > 466");
        eq(30 + 18 + Math.max(realCollapsed.fullH(), 466),
                realCollapsed.requiredFullContentH(), "collapsed header requiredFullContentH uses fullH");
        eq(30 + 18 + 701, realCollapsed.minContentH(), "real floorH 701 -> minContentH 749");
        eq(realFull.minContentH(), realCollapsed.minContentH(),
                "floorH 701 dominates header state for minimum window");
        check(realCollapsed.minContentH() > tinyCollapsed.minContentH(),
                "real floorH raises minimum above collapsed 514");

        ColorPickerLayoutState.Result compactFull = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(false, 828, 1200, 30, 78, 272, 208, 188, 210, true, false));
        ColorPickerLayoutState.Result compactCollapsed = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(false, 828, 1200, 30, 0, 272, 208, 188, 210, true, false));
        eq(78 + 18 + compactFull.visibleH() + 30, compactFull.requiredContentH(),
                "compact full header required height");
        eq(18 + compactCollapsed.visibleH() + 30, compactCollapsed.requiredContentH(),
                "compact collapsed header required height drops 78");

        eq(720, ColorPickerLayoutState.HEADER_SUBTITLE_MIN_WIDTH, "policy header threshold 720");
        eq(450, ColorPickerLayoutState.HEADER_FULL_TITLE_MIN_WIDTH, "policy header threshold 450");
        eq(260, ColorPickerLayoutState.HEADER_TITLE_MIN_WIDTH, "policy header threshold 260");
        eq(430, ColorPickerLayoutState.SELECTED_HEADER_TWO_ROWS_BELOW, "policy selected header threshold 430");
        eq(0, ColorPickerLayoutState.headerHorizontalLevel(720), "policy level 0 at 720");
        eq(1, ColorPickerLayoutState.headerHorizontalLevel(719), "policy level 1 at 719");
        eq(1, ColorPickerLayoutState.headerHorizontalLevel(450), "policy level 1 at 450");
        eq(2, ColorPickerLayoutState.headerHorizontalLevel(449), "policy level 2 at 449");
        eq(2, ColorPickerLayoutState.headerHorizontalLevel(260), "policy level 2 at 260");
        eq(3, ColorPickerLayoutState.headerHorizontalLevel(259), "policy level 3 at 259");
        eq(0, ColorPickerLayoutState.headerHorizontalLevel(0), "policy unknown width 0 keeps full");
    }

    private void testRightCardsCompressibleProtocol() throws IOException {
        Harness h = fresh();
        try {
            ColorPickerCard color = new ColorPickerCard(h.controller);
            color.setSize(792, 272);
            layoutTree(color);
            eq(ColorPickerLayoutState.Mode.FULL, color.mode(), "color card FULL initially");
            eq(222, color.nextStepRelease(Compressible.Axis.HORIZONTAL), "FULL->NO_DETAILS width release 222");
            eq(222, color.applyNextStep(Compressible.Axis.HORIZONTAL), "apply color horizontal step 1");
            eq(ColorPickerLayoutState.Mode.NO_DETAILS, color.mode(), "color card NO_DETAILS after step 1");
            eq(240, color.nextStepRelease(Compressible.Axis.HORIZONTAL), "NO_DETAILS->HEX_ONLY width release 240");
            eq(240, color.applyNextStep(Compressible.Axis.HORIZONTAL), "apply color horizontal step 2");
            eq(ColorPickerLayoutState.Mode.HEX_ONLY, color.mode(), "color card HEX_ONLY after step 2");
            eq(2, color.degradedLevel(Compressible.Axis.HORIZONTAL), "color horizontal level 2");
            eq(0, color.nextStepRelease(Compressible.Axis.HORIZONTAL), "no third color horizontal step");
            eq(240, color.restoreStep(Compressible.Axis.HORIZONTAL), "restore color step 2 occupied 240");
            eq(ColorPickerLayoutState.Mode.NO_DETAILS, color.mode(), "color card back to NO_DETAILS");
            eq(222, color.restoreStep(Compressible.Axis.HORIZONTAL), "restore color step 1 occupied 222");
            eq(ColorPickerLayoutState.Mode.FULL, color.mode(), "color card restored FULL");
            check(!color.isDegraded(Compressible.Axis.VERTICAL), "color vertical full");
            int v1 = color.applyNextStep(Compressible.Axis.VERTICAL);
            check(v1 > 0, "color vertical step 1 releases height: " + v1);
            eq(ColorPickerLayoutState.Mode.NO_DETAILS, color.mode(), "color vertical step moves to NO_DETAILS");
            int v2 = color.applyNextStep(Compressible.Axis.VERTICAL);
            check(v2 > 0, "color vertical step 2 releases height: " + v2);
            eq(ColorPickerLayoutState.Mode.HEX_ONLY, color.mode(), "color vertical step moves to HEX_ONLY");
            check(color.reset(Compressible.Axis.VERTICAL) > 0, "color vertical reset restores occupied px");
            eq(ColorPickerLayoutState.Mode.FULL, color.mode(), "color vertical reset FULL");

            SelectedColorsCard selected = new SelectedColorsCard(h.controller);
            selected.setSize(810, 500);
            layoutTree(selected);
            java.util.List<javax.swing.JLabel> selLabels = new ArrayList<>();
            collectComponents(selected, javax.swing.JLabel.class, selLabels);
            javax.swing.JLabel selTitle = null;
            for (javax.swing.JLabel label : selLabels) {
                if ("Список выбранных цветов".equals(label.getText())) {
                    selTitle = label;
                }
            }
            check(selTitle != null, "selected title found");
            check(selected.nextStepRelease(Compressible.Axis.VERTICAL) > 0,
                    "selected vertical spacing step available");
            int sh = selected.applyNextStep(Compressible.Axis.HORIZONTAL);
            check(sh > 0, "selected horizontal narrow step releases width px: " + sh);
            eq(1, selected.degradedLevel(Compressible.Axis.HORIZONTAL), "selected horizontal level 1");
            eq(0, selected.nextStepRelease(Compressible.Axis.HORIZONTAL),
                    "reserved horizontal absorption step is empty for now");
            check(sh == selected.restoreStep(Compressible.Axis.HORIZONTAL), "selected horizontal restore occupied");
            eq(0, selected.degradedLevel(Compressible.Axis.HORIZONTAL), "selected horizontal restored");
            int sv1 = selected.applyNextStep(Compressible.Axis.VERTICAL);
            check(sv1 > 0, "selected vertical spacing step releases height: " + sv1);
            eq(1, selected.degradedLevel(Compressible.Axis.VERTICAL), "selected vertical level 1");
            check(isVisibleInTree(selTitle, selected), "selected header stays visible after spacing step");
            int sv2 = selected.applyNextStep(Compressible.Axis.VERTICAL);
            check(sv2 > 0, "selected vertical grid scale step releases height: " + sv2);
            eq(2, selected.degradedLevel(Compressible.Axis.VERTICAL), "selected vertical level 2 grid scale");
            selected.setSize(810, 500);
            layoutTree(selected);
            List<ColorSlot> scaledSlots = new ArrayList<>();
            collectComponents(selected, ColorSlot.class, scaledSlots);
            check(!scaledSlots.isEmpty(), "selected card has color slots");
            check(scaledSlots.get(0).getWidth() < ColorSlot.SMALL_W
                            && scaledSlots.get(0).getHeight() < ColorSlot.SMALL_H,
                    "grid tiles shrink proportionally at scale 0.9: "
                            + scaledSlots.get(0).getWidth() + "x" + scaledSlots.get(0).getHeight());
            int guard = 0;
            while (selected.degradedLevel(Compressible.Axis.VERTICAL) < 5 && guard++ < 10) {
                check(selected.applyNextStep(Compressible.Axis.VERTICAL) > 0,
                        "selected vertical step " + selected.degradedLevel(Compressible.Axis.VERTICAL) + " applies");
            }
            eq(5, selected.degradedLevel(Compressible.Axis.VERTICAL), "selected vertical reaches header hide");
            check(!isVisibleInTree(selTitle, selected), "selected header hidden at final vertical level");
            check(selected.reset(Compressible.Axis.VERTICAL) > 0, "selected vertical reset restores occupied px");
            eq(0, selected.degradedLevel(Compressible.Axis.VERTICAL), "selected vertical restored to full");
            selected.setSize(810, 500);
            layoutTree(selected);
            List<ColorSlot> restoredSlots = new ArrayList<>();
            collectComponents(selected, ColorSlot.class, restoredSlots);
            eq(ColorSlot.SMALL_W, restoredSlots.get(0).getWidth(), "selected grid tile width restored");
            eq(ColorSlot.SMALL_H, restoredSlots.get(0).getHeight(), "selected grid tile height restored");
            check(isVisibleInTree(selTitle, selected), "selected header restored");

            PaletteCard palette = new PaletteCard(PALETTE_SERVICE.all());
            palette.setSize(792, 100);
            layoutTree(palette);
            eq(0, palette.degradedLevel(Compressible.Axis.HORIZONTAL), "palette horizontal normal at 792");
            eq(70, palette.applyNextStep(Compressible.Axis.HORIZONTAL), "palette horizontal step releases one column width");
            eq(1, palette.degradedLevel(Compressible.Axis.HORIZONTAL), "palette horizontal level 1");
            eq(70, palette.restoreStep(Compressible.Axis.HORIZONTAL), "palette horizontal restore column");
            eq(0, palette.degradedLevel(Compressible.Axis.HORIZONTAL), "palette horizontal restored");
            javax.swing.JLabel palTitle = null;
            java.util.List<javax.swing.JLabel> palLabels = new ArrayList<>();
            collectComponents(palette, javax.swing.JLabel.class, palLabels);
            for (javax.swing.JLabel label : palLabels) {
                if ("Палитра проекта".equals(label.getText())) {
                    palTitle = label;
                }
            }
            check(palTitle != null, "palette title found");
            int palHBefore = palette.preferredHeightForWidth(792);
            int pv = palette.applyNextStep(Compressible.Axis.VERTICAL);
            check(pv > 0, "palette vertical hide title releases height: " + pv);
            check(!isVisibleInTree(palTitle, palette), "palette title hidden by vertical step");
            check(palette.preferredHeightForWidth(792) < palHBefore, "palette height drops after title hidden");
            check(palette.restoreStep(Compressible.Axis.VERTICAL) > 0, "palette vertical restore title");
            check(isVisibleInTree(palTitle, palette), "palette title restored");
            eq(palHBefore, palette.preferredHeightForWidth(792), "palette height restored");

            AssignmentCard assignment = new AssignmentCard(h.controller.viewModel());
            assignment.setSize(792, 500);
            layoutTree(assignment);
            int ah1 = assignment.applyNextStep(Compressible.Axis.HORIZONTAL);
            int ah2 = assignment.applyNextStep(Compressible.Axis.HORIZONTAL);
            check(ah1 > 0 && ah2 > 0, "assignment horizontal steps release width px: " + ah1 + "," + ah2);
            eq(2, assignment.degradedLevel(Compressible.Axis.HORIZONTAL), "assignment horizontal level 2");
            eq(0, assignment.nextStepRelease(Compressible.Axis.HORIZONTAL), "assignment no third horizontal step");
            check(assignment.reset(Compressible.Axis.HORIZONTAL) > 0, "assignment horizontal reset occupied px");
            eq(0, assignment.degradedLevel(Compressible.Axis.HORIZONTAL), "assignment horizontal restored");
            int av1 = assignment.applyNextStep(Compressible.Axis.VERTICAL);
            int av2 = assignment.applyNextStep(Compressible.Axis.VERTICAL);
            check(av1 > 0 && av2 > 0, "assignment vertical steps release height px: " + av1 + "," + av2);
            eq(2, assignment.degradedLevel(Compressible.Axis.VERTICAL), "assignment vertical level 2");
            int avGuard = 0;
            while (assignment.nextStepRelease(Compressible.Axis.VERTICAL) > 0 && avGuard++ < 10) {
                check(assignment.applyNextStep(Compressible.Axis.VERTICAL) > 0,
                        "assignment vertical step " + assignment.degradedLevel(Compressible.Axis.VERTICAL) + " applies");
            }
            eq(7, assignment.degradedLevel(Compressible.Axis.VERTICAL), "assignment vertical reaches padding step 7");
            eq(0, assignment.nextStepRelease(Compressible.Axis.VERTICAL), "assignment vertical steps exhausted");
            check(assignment.reset(Compressible.Axis.VERTICAL) > 0, "assignment vertical reset occupied px");
            eq(0, assignment.degradedLevel(Compressible.Axis.VERTICAL), "assignment vertical restored");

            FallbackButtonsPanel fallback = new FallbackButtonsPanel(true, true, () -> { }, () -> { }, () -> { });
            ColorPickerLayoutState.ButtonMetrics rowMetrics = ColorPickerLayoutState.buttons(792, true, true);
            fallback.applyMetrics(rowMetrics);
            fallback.setSize(792, rowMetrics.pagerHeight());
            layoutTree(fallback);
            check(!fallback.isVertical(), "fallback starts row from row metrics");
            int fh = fallback.nextStepRelease(Compressible.Axis.HORIZONTAL);
            check(fh > 0, "fallback row->column horizontal release positive: " + fh);
            eq(fh, fallback.applyNextStep(Compressible.Axis.HORIZONTAL), "fallback horizontal step applies");
            check(fallback.isVertical(), "fallback horizontal step makes column");
            eq(1, fallback.degradedLevel(Compressible.Axis.HORIZONTAL), "fallback horizontal level 1");
            check(fallback.restoreStep(Compressible.Axis.HORIZONTAL) > 0, "fallback horizontal restore occupied");
            check(!fallback.isVertical(), "fallback horizontal restored row");
            int fv = fallback.applyNextStep(Compressible.Axis.VERTICAL);
            eq(rowMetrics.pagerHeight(), fv, "fallback vertical hide releases pager height");
            check(!fallback.isVisible(), "fallback vertical step hides panel");
            eq(rowMetrics.pagerHeight(), fallback.restoreStep(Compressible.Axis.VERTICAL), "fallback vertical restore shows");
            check(fallback.isVisible(), "fallback restored visible");
            ColorPickerLayoutState.ButtonMetrics colMetrics = ColorPickerLayoutState.buttons(330, true, true);
            fallback.applyMetrics(colMetrics);
            fallback.setSize(330, colMetrics.pagerHeight());
            layoutTree(fallback);
            check(fallback.isVertical(), "fallback metrics column orientation applied");
            java.util.List<TranslucentButton> fbButtons = new ArrayList<>();
            collectComponents(fallback, TranslucentButton.class, fbButtons);
            check(fbButtons.get(0).getY() < fbButtons.get(1).getY()
                    && fbButtons.get(1).getY() < fbButtons.get(2).getY(),
                    "fallback MigLayout column keeps button order top-to-bottom");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testTablesOrchestrator() throws IOException {
        Harness h = fresh();
        try {
            ColorTablesPanel col = new ColorTablesPanel(new VerticalColumnLayout(4));
            ColorPickerCard color = new ColorPickerCard(h.controller);
            SelectedColorsCard selected = new SelectedColorsCard(h.controller);
            PaletteCard palette = new PaletteCard(PALETTE_SERVICE.all());
            AssignmentCard assignment = new AssignmentCard(h.controller.viewModel());
            FallbackButtonsPanel fallback = new FallbackButtonsPanel(true, false, () -> { }, () -> { }, () -> { });
            fallback.setVisible(false);
            col.add(color);
            col.add(selected);
            col.add(palette);
            col.add(assignment);
            col.add(fallback);
            ColorTablesOrchestrator orchestrator = new ColorTablesOrchestrator(col, color, selected,
                    palette, assignment, fallback);

            ColorPickerLayoutState.Result wide = orchestrator.apply(true, 1634, 1200, 30, 78, false);
            eq(ColorPickerLayoutState.Mode.FULL, wide.mode(), "orchestrator 1634 mode FULL");
            eq(ColorPickerLayoutState.Mode.FULL, color.mode(), "orchestrator applies FULL mode to card");
            check(color.isVisible() && selected.isVisible() && palette.isVisible() && assignment.isVisible(),
                    "orchestrator shows all cards at full width");
            check(!fallback.isVisible(), "orchestrator hides fallback at full width");
            eq(0, fallback.getPreferredSize().width, "orchestrator clears fallback metrics at full width");
            eq(0, selected.degradedLevel(Compressible.Axis.HORIZONTAL), "selected wide at 792 tables");

            ColorPickerLayoutState.Result narrow = orchestrator.apply(true, 1500, 1200, 30, 78, false);
            eq(658, narrow.widths().tablesWidth(), "1500 tables width 658");
            eq(792, narrow.widths().viewWidth(), "1500 view stays full 792 while right degrades");
            eq(ColorPickerLayoutState.Mode.NO_DETAILS, narrow.mode(), "1500 policy NO_DETAILS");
            eq(ColorPickerLayoutState.Mode.NO_DETAILS, color.mode(), "orchestrator sets color NO_DETAILS");
            check(narrow.showColor() && narrow.showSelected(), "width fallback keeps color and selected");
            check(!palette.isVisible() && assignment.isVisible(),
                    "width fallback hides palette but keeps assignment card compressed");
            check(fallback.isVisible(), "width fallback shows plaque");
            eq(2, fallback.buttons().size(), "width fallback plaque has palette and details buttons");
            check(fallback.isActive(FallbackButtonsPanel.Kind.PALETTE) == false, "orchestrator does not alter active state");
            eq(0, selected.degradedLevel(Compressible.Axis.HORIZONTAL), "658 tables selected header wide");

            ColorPickerLayoutState.Result details = orchestrator.apply(true, 1500, 1200, 30, 78, true);
            check(details.detailsOpen(), "details open in width fallback non-FULL");
            check(!color.isVisible() && !selected.isVisible(), "details open hides color/selected cards");
            check(fallback.isVisible(), "details open keeps fallback plaque");

            ColorPickerLayoutState.Result tiny = orchestrator.apply(true, 870, 1200, 30, 0, false);
            eq(330, tiny.widths().tablesWidth(), "870 tables width 330");
            eq(ColorPickerLayoutState.Mode.HEX_ONLY, tiny.mode(), "870 policy HEX_ONLY");
            eq(ColorPickerLayoutState.Mode.HEX_ONLY, color.mode(), "orchestrator sets color HEX_ONLY");
            eq(1, selected.degradedLevel(Compressible.Axis.HORIZONTAL), "330 tables selected header narrow");
            check(fallback.isVisible() && !fallback.isVertical(), "330 fallback uses readable 2-button row");
            eq(40, fallback.getPreferredSize().height, "330 fallback row pager height 40");
            check(color.isVisible() && selected.isVisible(), "fallback keeps color/selected visible");
            check(!palette.isVisible() && assignment.isVisible(), "fallback keeps compressed assignment visible");

            orchestrator.apply(true, 870, 1200, 30, 0, false);
            eq(ColorPickerLayoutState.Mode.HEX_ONLY, color.mode(), "orchestrator idempotent HEX_ONLY");
            eq(1, selected.degradedLevel(Compressible.Axis.HORIZONTAL), "orchestrator idempotent selected narrow");
            check(!fallback.isVertical(), "orchestrator idempotent fallback row");

            ColorPickerLayoutState.Result back = orchestrator.apply(true, 1634, 1200, 30, 78, false);
            eq(ColorPickerLayoutState.Mode.FULL, back.mode(), "round-trip back FULL");
            eq(ColorPickerLayoutState.Mode.FULL, color.mode(), "round-trip restores card FULL mode");
            eq(0, selected.degradedLevel(Compressible.Axis.HORIZONTAL), "round-trip restores selected wide header");
            check(color.isVisible() && selected.isVisible() && palette.isVisible() && assignment.isVisible(),
                    "round-trip restores all cards visible");
            check(!fallback.isVisible(), "round-trip hides fallback");
            check(!fallback.isVertical(), "round-trip clears fallback column orientation");
            eq(0, fallback.getPreferredSize().width, "round-trip clears fallback metrics");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testAdaptiveColumnRealStandOrder() {
        HeaderPanel header = new HeaderPanel();
        StandRenderPanel view = new StandRenderPanel(StandTestGeometry.create(), "нет модели", null);
        AdaptiveColumnPanel panel = new AdaptiveColumnPanel();
        panel.addFixed(header, header, 0);
        panel.addStretch(view, view, 1);
        int width = 792;
        int threshold = view.unscaledHeightForWidth(width);
        int fullH = ColorPickerLayoutState.HEADER_FULL_HEIGHT;
        int subH = header.noSubtitleHeight();
        check(threshold > StandRenderPanel.MIN_HEIGHT, "real threshold above view minimum: " + threshold);
        int hReserve = threshold + fullH;
        int hSub = threshold + subH;

        panel.setSize(width, hReserve + 25);
        panel.doLayout();
        eq(HeaderPanel.State.FULL, header.verticalState(), "reserve: header full");
        eq(threshold + 25, view.getHeight(), "reserve: view gets threshold+25");
        eq(25, view.freeReserve(Compressible.Axis.VERTICAL), "reserve: view free reserve 25");
        check(!view.isDegraded(Compressible.Axis.VERTICAL), "reserve: model not scaled");

        panel.setSize(width, hReserve);
        panel.doLayout();
        eq(HeaderPanel.State.FULL, header.verticalState(), "exact threshold: header still full");
        eq(threshold, view.getHeight(), "exact threshold: view unscaled height");
        eq(0, view.freeReserve(Compressible.Axis.VERTICAL), "exact threshold: reserve 0");
        check(!view.isDegraded(Compressible.Axis.VERTICAL), "exact threshold: model not scaled");

        panel.setSize(width, hReserve - 1);
        panel.doLayout();
        eq(HeaderPanel.State.NO_SUBTITLE, header.verticalState(), "1 px below threshold: subtitle collapses");
        eq(subH, header.getPreferredSize().height, "header height dynamic NO_SUBTITLE");
        eq(hReserve - 1 - subH, view.getHeight(), "view grows above threshold after subtitle collapse");
        check(view.getHeight() >= threshold, "view unscaled after subtitle collapse");
        check(!view.isDegraded(Compressible.Axis.VERTICAL), "model not scaled after subtitle collapse");

        panel.setSize(width, hSub);
        panel.doLayout();
        eq(HeaderPanel.State.NO_SUBTITLE, header.verticalState(), "exact subtitle reserve: still NO_SUBTITLE");
        eq(threshold, view.getHeight(), "view threshold at subtitle exact boundary");

        panel.setSize(width, hSub - 1);
        panel.doLayout();
        eq(HeaderPanel.State.COLLAPSED, header.verticalState(), "1 px below subtitle reserve: full header collapse");
        eq(0, header.getPreferredSize().height, "collapsed header height 0");
        eq(hSub - 1, view.getHeight(), "view takes freed header height");
        check(view.getHeight() >= threshold, "view unscaled after header collapse");
        check(!view.isDegraded(Compressible.Axis.VERTICAL), "model still unscaled after header collapse");

        panel.setSize(width, threshold);
        panel.doLayout();
        eq(HeaderPanel.State.COLLAPSED, header.verticalState(), "header stays collapsed at model threshold");
        eq(threshold, view.getHeight(), "view threshold with header collapsed");
        check(!view.isDegraded(Compressible.Axis.VERTICAL), "model unscaled at threshold with collapsed header");

        panel.setSize(width, threshold - 1);
        panel.doLayout();
        eq(HeaderPanel.State.COLLAPSED, header.verticalState(), "header exhausted before model scaling");
        eq(1, view.degradedLevel(Compressible.Axis.VERTICAL), "model scaling only now");
        eq(threshold - 1, view.getHeight(), "view below threshold scales");
        float scaleBelow = view.fillScale();
        check(scaleBelow > 0f && scaleBelow < 1f, "model scale below 1 when scaling: " + scaleBelow);

        panel.setSize(width, threshold);
        panel.doLayout();
        eq(0, view.degradedLevel(Compressible.Axis.VERTICAL), "growth restores model scale first");
        eq(HeaderPanel.State.COLLAPSED, header.verticalState(), "header stays collapsed while view < subtitle reserve");

        panel.setSize(width, hSub);
        panel.doLayout();
        eq(HeaderPanel.State.NO_SUBTITLE, header.verticalState(), "growth restores subtitle step at exact threshold");
        eq(threshold, view.getHeight(), "view threshold at restored NO_SUBTITLE boundary");

        panel.setSize(width, hReserve);
        panel.doLayout();
        eq(HeaderPanel.State.FULL, header.verticalState(), "growth restores FULL header at exact threshold");
        eq(threshold, view.getHeight(), "view threshold at restored FULL boundary");

        panel.setSize(width, hReserve - 1);
        panel.doLayout();
        eq(HeaderPanel.State.NO_SUBTITLE, header.verticalState(), "no oscillation: shrink 1 px returns NO_SUBTITLE");
        panel.setSize(width, hReserve);
        panel.doLayout();
        eq(HeaderPanel.State.FULL, header.verticalState(), "no oscillation: expand 1 px returns FULL");
        panel.setSize(width, threshold - 1);
        panel.doLayout();
        eq(HeaderPanel.State.COLLAPSED, header.verticalState(), "deep shrink: header collapsed");
        eq(1, view.degradedLevel(Compressible.Axis.VERTICAL), "deep shrink: model scaling");
        panel.setSize(width, threshold);
        panel.doLayout();
        eq(0, view.degradedLevel(Compressible.Axis.VERTICAL), "deep expand: scaling restored");
    }

    private static ColorPickerLayoutState.Input input(boolean docked, int contentW, int contentH) {
        return input(docked, contentW, contentH, true);
    }

    private static ColorPickerLayoutState.Input input(boolean docked, int contentW, int contentH, boolean allowAssignment) {
        return new ColorPickerLayoutState.Input(docked, contentW, contentH, 30, 78, 272, 208, 188, 210,
                allowAssignment, false);
    }

    private void testContentBoundsOnScreen() {
        Insets menuBar = new Insets(38, 0, 0, 0);
        eq(new Rectangle(47, 38, 1634, 1095),
                WindowBoundsController.contentBoundsOnScreen(new Rectangle(0, 0, 1728, 1117), menuBar, 1634, 1095),
                "content taller than work area keeps size and pins below menu bar");
        eq(new Rectangle(264, 44, 1200, 800),
                WindowBoundsController.contentBoundsOnScreen(new Rectangle(0, 0, 1728, 1117), menuBar, 1200, 800),
                "content fitting work area is centered and top-aligned with 6 px margin");
        Insets rightBottom = new Insets(0, 0, 60, 80);
        eq(new Rectangle(1888, 6, 2160, 1200),
                WindowBoundsController.contentBoundsOnScreen(new Rectangle(1728, 0, 2560, 1440), rightBottom, 2160, 1200),
                "second screen with right/bottom insets centers within usable width");
        eq(new Rectangle(1728, 6, 3000, 1200),
                WindowBoundsController.contentBoundsOnScreen(new Rectangle(1728, 0, 2560, 1440), new Insets(0, 0, 60, 80),
                        3000, 1200),
                "content wider than usable area is not clipped and pins to left");
    }

    private void testRestoreBoundsOnScreen() {
        Rectangle screen = new Rectangle(1728, 0, 2560, 1440);
        eq(new Rectangle(1800, 100, 1500, 900),
                WindowBoundsController.restoreBoundsOnScreen(new Rectangle(1800, 100, 1500, 900), screen, 1200, 800),
                "saved bounds inside screen are kept unchanged");
        eq(new Rectangle(100, 120, 1200, 800),
                WindowBoundsController.restoreBoundsOnScreen(new Rectangle(100, 120, 900, 600),
                        new Rectangle(0, 0, 1920, 1080), 1200, 800),
                "saved bounds smaller than minimum expand to content minimum at same position");
        eq(new Rectangle(0, 0, 1200, 800),
                WindowBoundsController.restoreBoundsOnScreen(new Rectangle(-500, -300, 1200, 800),
                        new Rectangle(0, 0, 1920, 1080), 1000, 700),
                "saved bounds left/above screen clamp to screen origin");
        eq(new Rectangle(720, 280, 1200, 800),
                WindowBoundsController.restoreBoundsOnScreen(new Rectangle(5000, 3000, 1200, 800),
                        new Rectangle(0, 0, 1920, 1080), 1000, 700),
                "saved bounds right/below screen clamp to screen bottom-right");
        eq(new Rectangle(0, 0, 2200, 1200),
                WindowBoundsController.restoreBoundsOnScreen(new Rectangle(100, 100, 2200, 1200),
                        new Rectangle(0, 0, 1920, 1080), 1000, 700),
                "saved bounds larger than screen keep size and pin to screen origin");
        eq(new Rectangle(420, 100, 1500, 900),
                WindowBoundsController.restoreBoundsOnScreen(new Rectangle(2000, 100, 1500, 900),
                        new Rectangle(0, 0, 1920, 1080), 1200, 800),
                "missing saved screen falls back to default screen and clamps bounds into it");
    }

    private void testWindowMinimumSize() {
        eq(new Dimension(884, 631),
                WindowsResizeGuard.physicalMinimum(884, 631, 96),
                "Windows at 100% keeps logical minimum as physical pixels");
        eq(new Dimension(1326, 947),
                WindowsResizeGuard.physicalMinimum(884, 631, 144),
                "Windows at 150% scales minimum to physical pixels (WM_GETMINMAXINFO)");
        eq(new Dimension(1105, 789),
                WindowsResizeGuard.physicalMinimum(884, 631, 120),
                "Windows at 125% rounds minimum up to physical pixels");
        eq(new Dimension(1768, 1262),
                WindowsResizeGuard.physicalMinimum(884, 631, 192),
                "Windows at 200% scales minimum to physical pixels");
        eq(new Dimension(884, 631),
                WindowsResizeGuard.physicalMinimum(884, 631, 0),
                "unknown DPI falls back to 96");
        int[] empty = {0, 0};
        WindowsResizeGuard.applyMinimumTrackSize(empty, 884, 631);
        eq("[884, 631]", java.util.Arrays.toString(empty),
                "WM_GETMINMAXINFO writes content minimum into ptMinTrackSize");
        int[] systemLarger = {1000, 700};
        WindowsResizeGuard.applyMinimumTrackSize(systemLarger, 884, 631);
        eq("[1000, 700]", java.util.Arrays.toString(systemLarger),
                "ptMinTrackSize never decreases base system minimum");
        int[] oneAxis = {1200, 0};
        WindowsResizeGuard.applyMinimumTrackSize(oneAxis, 884, 631);
        eq("[1200, 631]", java.util.Arrays.toString(oneAxis),
                "ptMinTrackSize clamps each axis independently");
    }

    private void testMinimumWindowPolicy() {
        eq(870, ColorPickerLayoutState.CELL_INSET + ColorPickerLayoutState.VIEW_MIN_WIDTH
                        + ColorPickerLayoutState.HALF_GAP + ColorPickerLayoutState.TABLES_MIN_WIDTH
                        + ColorPickerLayoutState.CELL_INSET,
                "minimum width = 18 + view 490 + gap 14 + tables 330 + 18 = 870");
        eq(870, ColorPickerLayoutState.DOCKED_MIN_WIDTH, "DOCKED_MIN_WIDTH literal sum 870");
        ColorPickerLayoutState.Widths minWidths = ColorPickerLayoutState.widths(true, 870);
        eq(490, minWidths.viewWidth(), "minimum width keeps view 490");
        eq(330, minWidths.tablesWidth(), "minimum width keeps degraded tables 330");
        eq(new Dimension(1326, 947),
                WindowsResizeGuard.physicalMinimum(884, 631, 144),
                "native clamp of window 884x631 at 150% uses physical 1326x947");
        eq(new Dimension(756, 756),
                WindowsResizeGuard.physicalMinimum(
                        StandDockHost.minimumWindowSize(14, 38, 490, 466).width,
                        StandDockHost.minimumWindowSize(14, 38, 490, 466).height, 144),
                "dock window 504x504 at 150% clamps to physical 756x756");
        eq(new Dimension(490, 494),
                StandDockHost.minimumWindowSize(new Insets(28, 0, 0, 0), 490, 466),
                "dock outer minimum = panel 490x466 + FlatLaf top inset 28");
        eq(new Dimension(504, 504),
                StandDockHost.minimumWindowSize(new Insets(38, 7, 0, 7), 490, 466),
                "dock outer minimum adds decoration width 14 and height 38 to panel 490x466");
        eq(new Dimension(490, 466),
                StandDockHost.minimumWindowSize(null, 490, 466),
                "dock minimum without insets equals panel minimum");
        eq(new Dimension(504, 504),
                StandDockHost.minimumWindowSize(14, 38, 490, 466),
                "dock outer minimum from measured decorations 14x38 keeps panel 490x466");
    }

    private void testAppIconIcoAsset() throws IOException {
        byte[] bytes = resourceBytes("assets/app_icon.ico");
        check(bytes.length > 50_000, "ICO has real multi-size payload: " + bytes.length + " bytes");
        eq(0, le16(bytes, 0), "ICO reserved 0");
        eq(1, le16(bytes, 2), "ICO type 1");
        eq(7, le16(bytes, 4), "ICO has 7 frames");
        int[] sizes = {16, 24, 32, 48, 64, 128, 256};

        byte[] wbBytes = resourceBytes("assets/app_icon_wb.png");
        byte[] darkBytes = resourceBytes("assets/app_icon.png");
        check(Arrays.equals(wbBytes, darkBytes), "WB and dark PNG icons are the same side-view master");
        BufferedImage masterFull = ImageIO.read(new ByteArrayInputStream(wbBytes));
        eq(1024, masterFull.getWidth(), "side-view master width 1024");
        eq(1024, masterFull.getHeight(), "side-view master height 1024");
        eq(0, alphaAt(masterFull, 0, 0), "master rounded corner transparent");
        int masterCenter = masterFull.getRGB(512, 512);
        int mr = (masterCenter >> 16) & 0xFF;
        int mg = (masterCenter >> 8) & 0xFF;
        int mb = masterCenter & 0xFF;
        check(!(mr > 150 && mb > 150 && mg < 120),
                "master center no longer old WB pink/purple square: " + Integer.toHexString(masterCenter));
        check(darkPixelShare(masterFull, 256) > 0.35,
                "side-view master has dark tile/body background: " + darkPixelShare(masterFull, 256));

        byte[] systemBytes = resourceBytes("assets/app_icon_app.png");
        BufferedImage systemMaster = ImageIO.read(new ByteArrayInputStream(systemBytes));
        eq(1024, systemMaster.getWidth(), "system 3D master width 1024");
        eq(1024, systemMaster.getHeight(), "system 3D master height 1024");
        check(systemMaster.getColorModel().hasAlpha(), "system 3D master ARGB transparent format");
        eq(0, alphaAt(systemMaster, 0, 0), "system master top-left transparent");
        eq(0, alphaAt(systemMaster, 1023, 0), "system master top-right transparent");
        eq(0, alphaAt(systemMaster, 0, 1023), "system master bottom-left transparent");
        eq(0, alphaAt(systemMaster, 1023, 1023), "system master bottom-right transparent");
        eq(0, alphaAt(systemMaster, 512, 0), "system master top edge transparent outside model");
        eq(0, alphaAt(systemMaster, 0, 512), "system master left edge transparent outside model");
        eq(255, alphaAt(systemMaster, 512, 512), "system master model center opaque");
        check(opaquePixelCount(systemMaster) > 250_000,
                "system master has substantial opaque model pixels: " + opaquePixelCount(systemMaster));
        check(transparentPixelCount(systemMaster) > 250_000,
                "system master has transparent background outside model: " + transparentPixelCount(systemMaster));
        ru.macstudio.colorpicker.domain.model.DefaultColorScheme scheme = PALETTE_SERVICE.defaultScheme();
        check(scheme != null, "default scheme available for icon color checks");
        check(hasColorNear(systemMaster, rgbOf(scheme.mainColors().get(MainColorRole.INFINITY)), 95, 500),
                "system master shows infinity sign in default scheme color");
        check(hasColorNear(systemMaster, rgbOf(scheme.mainColors().get(MainColorRole.CLOSED_DOUBLE_INTEGRAL)), 95, 500),
                "system master shows closed double integral sign in default scheme color");
        List<AppColor> cycle = scheme.selectedColors().isEmpty()
                ? List.of(scheme.mainColors().get(MainColorRole.BACKLIGHT)) : scheme.selectedColors();
        check(anyColorNear(systemMaster, cycle, 95, 200), "system master shows windows in default cycle colors");
        check(pixelDiff(AppIconFactory.createMasterIcon(256), AppIconFactory.createSystemIcon(256)) > 30,
                "side-view header master differs from 3D system master");
        eq(BufferedImage.TYPE_INT_ARGB, AppIconFactory.createSystemIcon(64).getType(),
                "system icon render keeps ARGB transparency");

        Object savedIconResource = UIManager.get("MacStudio.iconResource");
        try {
            UIManager.put("MacStudio.iconResource", "/assets/app_icon_wb.png");
            check(pixelDiff(AppIconFactory.createAppIcon(64), AppIconFactory.createMasterIcon(64)) == 0,
                    "WB theme icon resource renders the side-view master");
            UIManager.put("MacStudio.iconResource", "/assets/app_icon.png");
            check(pixelDiff(AppIconFactory.createAppIcon(64), AppIconFactory.createMasterIcon(64)) == 0,
                    "dark theme icon resource renders the side-view master");
        } finally {
            UIManager.put("MacStudio.iconResource", savedIconResource);
        }
        ThemeModel wbTheme = loadThemeResource("wildberries");
        ThemeModel darkTheme = loadThemeResource("dark");
        eq("/assets/app_icon_wb.png", wbTheme.properties().get("MacStudio.iconResource"), "WB theme iconResource");
        eq("/assets/app_icon.png", darkTheme.properties().get("MacStudio.iconResource"), "dark theme iconResource");

        for (int i = 0; i < sizes.length; i++) {
            int entry = 6 + i * 16;
            int w = bytes[entry] & 0xFF;
            int h = bytes[entry + 1] & 0xFF;
            if (w == 0) {
                w = 256;
            }
            if (h == 0) {
                h = 256;
            }
            eq(sizes[i], w, "ICO frame " + sizes[i] + " width");
            eq(sizes[i], h, "ICO frame " + sizes[i] + " height");
            eq(1, le16(bytes, entry + 4), "ICO frame " + sizes[i] + " planes 1");
            eq(32, le16(bytes, entry + 6), "ICO frame " + sizes[i] + " bpp 32");
            int size = le32(bytes, entry + 8);
            int offset = le32(bytes, entry + 12);
            check(size > 0 && offset >= 6 + 16 * 7 && offset + size <= bytes.length,
                    "ICO frame " + sizes[i] + " offsets in bounds");
            BufferedImage expected = AppIconFactory.createSystemIcon(sizes[i]);
            BufferedImage actual;
            if (sizes[i] == 256) {
                check(bytes[offset] == (byte) 0x89 && bytes[offset + 1] == 0x50 && bytes[offset + 2] == 0x4E
                        && bytes[offset + 3] == 0x47, "256 frame stored as PNG");
                BufferedImage png = ImageIO.read(new ByteArrayInputStream(bytes, offset, size));
                eq(256, png.getWidth(), "PNG frame width");
                actual = png;
            } else {
                eq(40, le32(bytes, offset), "BMP DIB header 40 for " + sizes[i]);
                actual = decodeDibFrame(bytes, offset, sizes[i]);
            }
            eq(0, alphaAt(actual, 0, 0), "ICO frame " + sizes[i] + " corner transparent");
            eq(0, pixelDiff(expected, actual),
                    "ICO frame " + sizes[i] + " pixel-exact matches 3D system master");
        }
    }

    private void testSideViewIconMasterAndGenerators() throws IOException {
        BufferedImage master = AppIconFactory.createMasterIcon(64);
        eq(64, master.getWidth(), "master render width 64");
        eq(64, master.getHeight(), "master render height 64");
        eq(0, alphaAt(master, 0, 0), "master render rounded corner transparent");
        check(alphaAt(master, 32, 32) == 255, "master render center opaque");
        check(cyanPixelCount(master) > 120, "side-view master has cyan infinity/window glow: "
                + cyanPixelCount(master));
        check(gradientGlowPixels(master) > 30, "side-view master has bottom glow: "
                + gradientGlowPixels(master));
        check(opaqueDarkShare(master) > 0.35, "side-view master dark tile/body share: "
                + opaqueDarkShare(master));
        int center = master.getRGB(32, 32);
        check(!(((center >> 16) & 0xFF) > 150 && (center & 0xFF) > 150 && ((center >> 8) & 0xFF) < 120),
                "side-view master center replaces old pink/purple square: " + Integer.toHexString(center));

        Object savedIconResource = UIManager.get("MacStudio.iconResource");
        try {
            UIManager.put("MacStudio.iconResource", null);
            BufferedImage vectorFallback = AppIconFactory.createAppIcon(64);
            check(pixelDiff(vectorFallback, master) > 30,
                    "headless without theme resource createAppIcon falls back to vector");
            eq(0, pixelDiff(AppIconFactory.createMasterIcon(64), master),
                    "generator createMasterIcon stays raster master without theme resource");
            check(pixelDiff(AppIconFactory.createMasterIcon(1024), master) > 0,
                    "generator master 1024 differs in size from 64");
            eq(1024, AppIconFactory.createMasterIcon(1024).getWidth(), "generator master 1024 width");
            eq(0, alphaAt(AppIconFactory.createMasterIcon(1024), 0, 0), "master 1024 corner transparent");
            BufferedImage system = AppIconFactory.createSystemIcon(64);
            eq(0, alphaAt(system, 0, 0), "system generator corner transparent");
            check(alphaAt(system, 32, 32) > 0, "system generator model center opaque");
            check(pixelDiff(system, master) > 30, "system generator is 3D view, not side view");
        } finally {
            UIManager.put("MacStudio.iconResource", savedIconResource);
        }
        UiTheme.apply(loadThemeResource("wildberries"));
        List<Image> windowIcons = AppIconFactory.createWindowIcons();
        eq(3, windowIcons.size(), "three window/dialog icon sizes");
        int[] windowSizes = {64, 256, 1024};
        for (int i = 0; i < windowSizes.length; i++) {
            BufferedImage wi = (BufferedImage) windowIcons.get(i);
            eq(windowSizes[i], wi.getWidth(), "window/dialog icon size " + windowSizes[i]);
            eq(0, pixelDiff(wi, AppIconFactory.createMasterIcon(windowSizes[i])),
                    "window/dialog icon " + windowSizes[i] + " equals side-view master");
        }
    }

    private void testHeaderBrandMarkSideViewThemes() throws IOException {
        ThemeModel wb = loadThemeResource("wildberries");
        ThemeModel dark = loadThemeResource("dark");
        try {
            UiTheme.apply(wb);
            BrandMark markWb = new BrandMark();
            markWb.setSize(46, 46);
            BufferedImage wbPixels = renderTransparent(markWb);
            UiTheme.apply(dark);
            BrandMark markDark = new BrandMark();
            markDark.setSize(46, 46);
            BufferedImage darkPixels = renderTransparent(markDark);
            eq(46, markWb.getPreferredSize().width, "BrandMark 46 px wide");
            eq(0, pixelDiff(wbPixels, darkPixels), "BrandMark same side-view icon in WB and dark themes");
            eq(0, alphaAt(wbPixels, 0, 0), "BrandMark rounded tile corner transparent");
            eq(255, alphaAt(wbPixels, 23, 23), "BrandMark center opaque");
            check(cyanPixelCount(wbPixels) > 80,
                    "BrandMark shows cyan infinity/glow of side-view icon: " + cyanPixelCount(wbPixels));
            check(opaqueDarkShare(wbPixels) > 0.35, "BrandMark dark tile/body share: "
                    + opaqueDarkShare(wbPixels));
            int center = wbPixels.getRGB(23, 23);
            check(!(((center >> 16) & 0xFF) > 150 && (center & 0xFF) > 150 && ((center >> 8) & 0xFF) < 120),
                    "BrandMark center no longer old pink square: " + Integer.toHexString(center));
        } finally {
            UiTheme.apply(wb);
        }
    }

    private static int opaquePixelCount(BufferedImage img) {
        int count = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (alphaAt(img, x, y) >= 128) {
                    count++;
                }
            }
        }
        return count;
    }

    private static int transparentPixelCount(BufferedImage img) {
        int count = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (alphaAt(img, x, y) == 0) {
                    count++;
                }
            }
        }
        return count;
    }

    private static int rgbOf(AppColor color) {
        return (color.r << 16) | (color.g << 8) | color.b;
    }

    private static boolean anyColorNear(BufferedImage img, List<AppColor> colors, int tolerance, int minCount) {
        for (AppColor color : colors) {
            if (hasColorNear(img, rgbOf(color), tolerance, minCount)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasColorNear(BufferedImage img, int rgb, int tolerance, int minCount) {
        int tr = (rgb >> 16) & 0xFF;
        int tg = (rgb >> 8) & 0xFF;
        int tb = rgb & 0xFF;
        int count = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int p = img.getRGB(x, y);
                if (((p >>> 24) & 0xFF) < 128) {
                    continue;
                }
                if (Math.abs(((p >> 16) & 0xFF) - tr) <= tolerance
                        && Math.abs(((p >> 8) & 0xFF) - tg) <= tolerance
                        && Math.abs((p & 0xFF) - tb) <= tolerance) {
                    count++;
                    if (count >= minCount) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void testFreshDefaultsMatchIconScheme() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-defaults-");
        try {
            Path file = dir.resolve("colors.json");
            ColorSelectionService selection = new ColorSelectionService(repo(file), PALETTE_SERVICE);
            ColorSelectionService.LoadResult load = selection.loadOrDefault();
            check(!load.loadedExisting(), "fresh install uses defaults without file");
            check(!Files.exists(file), "fresh install does not write colors.json before first edit");
            ru.macstudio.colorpicker.domain.model.DefaultColorScheme scheme = PALETTE_SERVICE.defaultScheme();
            check(scheme != null, "default scheme is loaded");
            for (MainColorRole role : MainColorRole.values()) {
                eq(scheme.mainColors().get(role), selection.state().getMainColor(role),
                        "fresh role matches icon scheme " + role.code());
            }
            eq(scheme.selectedColors(), selection.state().getSelectedColors(),
                    "fresh selected cycle matches icon scheme");
            List<AppColor> effectiveCycle = scheme.selectedColors().isEmpty()
                    ? List.of(scheme.mainColors().get(MainColorRole.BACKLIGHT)) : scheme.selectedColors();
            for (int w = 1; w <= Assignment.WINDOW_COUNT; w++) {
                AppColor expected = effectiveCycle.get((w - 1) % effectiveCycle.size());
                eq(expected, selection.state().assignment().get(w - 1).color(),
                        "fresh window " + w + " cycles icon scheme colors");
            }

            ColorPickerController controller = new ColorPickerController(selection, PALETTE_SERVICE,
                    new AssignmentService(), load);
            ColorPickerViewModel vm = controller.viewModel();
            eq(scheme.mainColors().get(MainColorRole.BACKLIGHT), vm.mainColor(),
                    "fresh vm main color BACKLIGHT equals icon scheme");
            eq(scheme.selectedColors().size(), vm.selectedColors().size(), "fresh vm cycle size equals scheme");
            eq(scheme.selectedColors().isEmpty(), vm.fallbackCycle(), "fresh vm fallback flag reflects scheme cycle");
            eq(Math.max(1, scheme.selectedColors().size()), vm.cycleLength(), "fresh vm cycle length equals scheme");
            int backlightPresetIndex = -1;
            List<AppColor> all = PALETTE_SERVICE.all();
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).sameRgb(scheme.mainColors().get(MainColorRole.BACKLIGHT))) {
                    backlightPresetIndex = i;
                    break;
                }
            }
            eq(backlightPresetIndex, vm.highlight().paletteIndex(),
                    "fresh highlight matches BACKLIGHT preset from icon scheme");
            check(vm.highlight().isPaletteHighlighted() == (backlightPresetIndex >= 0),
                    "fresh highlight palette flag follows preset presence");
            int[] palette = StandRenderViewState.palette(vm);
            for (int w = 1; w <= Assignment.WINDOW_COUNT; w++) {
                int expected = argb(effectiveCycle.get((w - 1) % effectiveCycle.size()));
                eq(expected, palette[StandGeometry.ID_WINDOW_FIRST + w - 1],
                        "fresh render palette window " + w + " equals icon cycle");
            }
            for (MainColorRole role : MainColorRole.values()) {
                int id = StandGeometry.signId(role);
                if (id > 0) {
                    eq(argb(scheme.mainColors().get(role)), palette[id],
                            "fresh render palette sign " + role.code() + " equals icon scheme");
                }
            }
            eq(argb(scheme.mainColors().get(MainColorRole.BACKLIGHT)),
                    palette[StandGeometry.ID_BACKLIGHT], "fresh render palette backlight equals icon scheme");

            CliOptions poster = CliOptions.parse(new String[]{"--stand-poster", "x.png", "--transparent"});
            check(poster.posterTransparent(), "--transparent parsed for poster ARGB icons");
            CliOptions normal = CliOptions.parse(new String[]{"--stand-poster", "x.png"});
            check(!normal.posterTransparent(), "poster opaque by default");
        } finally {
            deleteTree(dir);
        }
    }

    private static int argb(AppColor color) {
        return 0xFF000000 | (color.r << 16) | (color.g << 8) | color.b;
    }

    private static ColorStateRepository repo(Path file) {
        return new JsonColorStateRepository(file, PALETTE_SERVICE);
    }

    private static double opaqueDarkShare(BufferedImage img) {
        int dark = 0;
        int opaque = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int rgb = img.getRGB(x, y);
                if (((rgb >>> 24) & 0xFF) <= 128) {
                    continue;
                }
                opaque++;
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                if (Math.max(r, Math.max(g, b)) < 90) {
                    dark++;
                }
            }
        }
        return opaque == 0 ? 0 : dark / (double) opaque;
    }

    private static byte[] resourceBytes(String name) throws IOException {
        try (InputStream in = PresentationSelfTest.class.getClassLoader().getResourceAsStream(name)) {
            if (in == null) {
                throw new IOException(name + " is missing from jar");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        }
    }

    private static BufferedImage decodeDibFrame(byte[] bytes, int offset, int size) {
        int row = size * 4;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            int pixel = offset + 40 + (size - 1 - y) * row;
            for (int x = 0; x < size; x++) {
                int p = pixel + x * 4;
                int b = bytes[p] & 0xFF;
                int g = bytes[p + 1] & 0xFF;
                int r = bytes[p + 2] & 0xFF;
                int a = bytes[p + 3] & 0xFF;
                img.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
            }
        }
        return img;
    }

    private static double darkPixelShare(BufferedImage img, int step) {
        int dark = 0;
        int total = 0;
        for (int y = 0; y < img.getHeight(); y += step) {
            for (int x = 0; x < img.getWidth(); x += step) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                if (Math.max(r, Math.max(g, b)) < 90) {
                    dark++;
                }
                total++;
            }
        }
        return total == 0 ? 0 : dark / (double) total;
    }

    private void testStandControlsInput() throws Exception {
        StandRenderPanel panel = new StandRenderPanel(null, "нет модели", null);
        List<StandCommand> commands = new ArrayList<>();
        panel.addCommandListener(commands::add);
        int[] dockCalls = {0};
        StandControlsBar[] barRef = new StandControlsBar[1];
        barRef[0] = new StandControlsBar(panel, () -> {
            dockCalls[0]++;
            barRef[0].setDocked(!barRef[0].isDocked());
        });
        StandControlsBar bar = barRef[0];
        check(panel.isFocusable(), "panel is focusable for GL controls keyboard");
        check(!panel.getFocusTraversalKeys(java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS).isEmpty()
                        && !panel.getFocusTraversalKeys(java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS).isEmpty(),
                "Tab focus traversal keys stay enabled (no focus trap)");

        bar.viewResized(800, 840);
        Layout hLayout = bar.layout();
        check(hLayout != null && hLayout.orientation() == Orientation.HORIZONTAL, "viewResized 800x840 gives H layout");
        eq(1, countCommands(commands, StandCommand.SetUiControlsLayout.class), "layout command sent once");
        StandCommand.SetUiControlsLayout sentLayout = lastCommand(commands, StandCommand.SetUiControlsLayout.class);
        eq(317, sentLayout.layout().capsuleX(), "layout sent to engine matches policy H x");

        int before = commands.size();
        bar.viewResized(800, 840);
        eq(before, commands.size(), "repeated same size sends no layout command");
        bar.viewResized(490, 466);
        Layout vLayout = bar.layout();
        eq(Orientation.VERTICAL, vLayout.orientation(), "viewResized 490x466 switches to V");
        eq(2, countCommands(commands, StandCommand.SetUiControlsLayout.class), "second layout command on orientation change");
        eq(441, lastCommand(commands, StandCommand.SetUiControlsLayout.class).layout().capsuleX(),
                "layout sent to engine matches policy V x");

        bar.viewResized(800, 840);
        eq(Orientation.HORIZONTAL, bar.layout().orientation(), "800x840 returns to H layout");
        commands.clear();
        dispatchPressRelease(panel, hLayout.buttonX()[0], hLayout.buttonY()[0],
                hLayout.buttonX()[0], hLayout.buttonY()[0]);
        check(lastCommand(commands, StandCommand.Stop.class) != null, "toggle press/release while rotating sends Stop");
        check(lastCommand(commands, StandCommand.Pick.class) == null
                        && lastCommand(commands, StandCommand.Orbit.class) == null,
                "press on button does not start Pick/Orbit");
        boolean pressPointerFound = false;
        for (StandCommand c : commands) {
            if (c instanceof StandCommand.SetUiPointer p && p.hover() == 0 && p.pressed() == 0 && p.focus() == 0) {
                pressPointerFound = true;
            }
        }
        check(pressPointerFound, "press sets hover/pressed/focus to hit button");

        commands.clear();
        setRotationState(panel, new StandRotationState(false, true, 0f, 15f));
        dispatchPressRelease(panel, hLayout.buttonX()[0], hLayout.buttonY()[0],
                hLayout.buttonX()[0], hLayout.buttonY()[0]);
        check(lastCommand(commands, StandCommand.Resume.class) != null, "toggle in stopped state sends Resume");

        commands.clear();
        setRotationState(panel, new StandRotationState(true, true, 0f, 15f));
        dispatchPressRelease(panel, hLayout.buttonX()[1], hLayout.buttonY()[1],
                hLayout.buttonX()[1], hLayout.buttonY()[1]);
        StandCommand.SetDirection leftDir = lastCommand(commands, StandCommand.SetDirection.class);
        check(leftDir != null && !leftDir.clockwise(), "left button while rotating sets direction left");
        commands.clear();
        dispatchPressRelease(panel, hLayout.buttonX()[2], hLayout.buttonY()[2],
                hLayout.buttonX()[2], hLayout.buttonY()[2]);
        StandCommand.SetDirection rightDir = lastCommand(commands, StandCommand.SetDirection.class);
        check(rightDir != null && rightDir.clockwise(), "right button while rotating sets direction right");

        commands.clear();
        setRotationState(panel, new StandRotationState(false, true, 0f, 15f));
        dispatchPressRelease(panel, hLayout.buttonX()[1], hLayout.buttonY()[1],
                hLayout.buttonX()[1], hLayout.buttonY()[1]);
        StandCommand.Step leftStep = lastCommand(commands, StandCommand.Step.class);
        check(leftStep != null && !leftStep.clockwise(), "left button in stop steps left");
        commands.clear();
        dispatchPressRelease(panel, hLayout.buttonX()[2], hLayout.buttonY()[2],
                hLayout.buttonX()[2], hLayout.buttonY()[2]);
        StandCommand.Step rightStep = lastCommand(commands, StandCommand.Step.class);
        check(rightStep != null && rightStep.clockwise(), "right button in stop steps right");

        commands.clear();
        dispatchPressRelease(panel, hLayout.buttonX()[3], hLayout.buttonY()[3],
                hLayout.buttonX()[3], hLayout.buttonY()[3]);
        eq(1, dockCalls[0], "dock button runs onDockToggle callback");
        StandCommand.SetUiDocked dockedCmd = lastCommand(commands, StandCommand.SetUiDocked.class);
        check(dockedCmd != null && !dockedCmd.docked(), "dock callback updates docked state with SetUiDocked(false)");
        eq(StandControlsLayoutState.tooltip(3, false), bar.toolTipAt(hLayout.buttonX()[3], hLayout.buttonY()[3]),
                "dock tooltip follows undocked state");
        eq(StandControlsLayoutState.name(3, false, false),
                panel.getAccessibleContext().getAccessibleChild(3).getAccessibleContext().getAccessibleName(),
                "dock accessible name follows undocked state");

        commands.clear();
        dispatchPressRelease(panel, hLayout.buttonX()[0], hLayout.buttonY()[0],
                hLayout.buttonX()[0] + 20, hLayout.buttonY()[0] - 60);
        check(lastCommand(commands, StandCommand.Stop.class) == null
                        && lastCommand(commands, StandCommand.Resume.class) == null,
                "press on button released outside does not activate");
        StandCommand.SetUiPointer releasedPointer = lastCommand(commands, StandCommand.SetUiPointer.class);
        check(releasedPointer != null && releasedPointer.pressed() == -1 && releasedPointer.hover() == -1,
                "release outside clears pressed and hover");

        commands.clear();
        int gapX = (hLayout.buttonX()[0] + hLayout.buttonX()[1]) / 2;
        dispatchPressRelease(panel, gapX, hLayout.buttonY()[0], gapX, hLayout.buttonY()[0]);
        eq(0, commands.size(), "press outside buttons leaves panel commands untouched");

        commands.clear();
        setRotationState(panel, new StandRotationState(true, true, 0f, 15f));
        bar.viewResized(490, 466);
        commands.clear();
        dispatchPressRelease(panel, vLayout.buttonX()[0], vLayout.buttonY()[0],
                vLayout.buttonX()[0], vLayout.buttonY()[0]);
        check(lastCommand(commands, StandCommand.Stop.class) != null, "V layout toggle center sends Stop");

        bar.viewResized(800, 840);
        commands.clear();
        panel.dispatchEvent(mouseEvent(panel, MouseEvent.MOUSE_MOVED, hLayout.buttonX()[1],
                hLayout.buttonY()[1], MouseEvent.NOBUTTON, 0));
        StandCommand.SetUiPointer hover1 = lastCommand(commands, StandCommand.SetUiPointer.class);
        check(hover1 != null && hover1.hover() == 1 && hover1.pressed() == -1,
                "mouseMoved over button sets hover 1");
        eq(Cursor.HAND_CURSOR, panel.getCursor().getType(), "cursor HAND over button");
        int countAfterHover = countCommands(commands, StandCommand.SetUiPointer.class);
        panel.dispatchEvent(mouseEvent(panel, MouseEvent.MOUSE_MOVED, hLayout.buttonX()[1] + 3,
                hLayout.buttonY()[1] - 2, MouseEvent.NOBUTTON, 0));
        eq(countAfterHover, countCommands(commands, StandCommand.SetUiPointer.class),
                "hover unchanged sends no duplicate SetUiPointer");
        panel.dispatchEvent(mouseEvent(panel, MouseEvent.MOUSE_MOVED, hLayout.buttonX()[2],
                hLayout.buttonY()[2], MouseEvent.NOBUTTON, 0));
        StandCommand.SetUiPointer hover2 = lastCommand(commands, StandCommand.SetUiPointer.class);
        check(hover2 != null && hover2.hover() == 2, "hover changed to button 2 sends pointer");
        panel.dispatchEvent(mouseEvent(panel, MouseEvent.MOUSE_MOVED, 20, hLayout.capsuleY() - 40,
                MouseEvent.NOBUTTON, 0));
        eq(Cursor.DEFAULT_CURSOR, panel.getCursor().getType(), "cursor DEFAULT outside buttons");
        StandCommand.SetUiPointer noHover = lastCommand(commands, StandCommand.SetUiPointer.class);
        check(noHover != null && noHover.hover() == -1, "mouseMoved away clears hover");
        panel.dispatchEvent(mouseEvent(panel, MouseEvent.MOUSE_EXITED, 20, 20, MouseEvent.NOBUTTON, 0));
        StandCommand.SetUiPointer exited = lastCommand(commands, StandCommand.SetUiPointer.class);
        check(exited != null && exited.hover() == -1, "mouseExited keeps hover on panel cleared");
        eq(Cursor.DEFAULT_CURSOR, panel.getCursor().getType(), "mouseExited resets cursor to default");

        commands.clear();
        panel.dispatchEvent(mouseEvent(panel, MouseEvent.MOUSE_MOVED, 764, 206, MouseEvent.NOBUTTON, 0));
        commands.clear();
        bar.viewResized(800, 466);
        eq(Orientation.VERTICAL, bar.layout().orientation(), "800x466 switches to V");
        StandCommand.SetUiPointer resizedPointer = lastCommand(commands, StandCommand.SetUiPointer.class);
        check(resizedPointer != null && resizedPointer.hover() == 1 && resizedPointer.pressed() == -1,
                "viewResized recomputes hover from last cursor position (button 1 in new V layout): "
                        + (resizedPointer == null ? "null" : resizedPointer.hover()));

        commands.clear();
        dispatchPress(panel, bar.layout().buttonX()[0], bar.layout().buttonY()[0]);
        commands.clear();
        bar.viewResized(800, 570);
        eq(Orientation.VERTICAL, bar.layout().orientation(), "height 570 from V stays V");
        StandCommand.SetUiPointer afterPressResize = lastCommand(commands, StandCommand.SetUiPointer.class);
        check(afterPressResize != null && afterPressResize.pressed() == -1,
                "viewResized resets pressed while pointer was down");
        dispatchPressRelease(panel, bar.layout().buttonX()[0], bar.layout().buttonY()[0],
                bar.layout().buttonX()[0], bar.layout().buttonY()[0]);

        commands.clear();
        setRotationState(panel, new StandRotationState(true, true, 0f, 15f));
        java.lang.reflect.Field focusField = StandControlsBar.class.getDeclaredField("focusButton");
        focusField.setAccessible(true);
        focusField.setInt(bar, -1);
        for (String pointerField : List.of("lastPointerHover", "lastPointerPressed", "lastPointerFocus")) {
            java.lang.reflect.Field field = StandControlsBar.class.getDeclaredField(pointerField);
            field.setAccessible(true);
            field.setInt(bar, -2);
        }
        check(panel.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0)) != null,
                "VK_LEFT bound in WHEN_FOCUSED");
        check(panel.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0)) != null,
                "VK_RIGHT bound in WHEN_FOCUSED");
        check(panel.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0)) != null,
                "VK_UP bound in WHEN_FOCUSED");
        check(panel.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0)) != null,
                "VK_DOWN bound in WHEN_FOCUSED");
        check(panel.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0)) == null,
                "Tab is not captured by controls");
        String nextKey = (String) panel.getInputMap(JComponent.WHEN_FOCUSED)
                .get(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0));
        String activateKey = (String) panel.getInputMap(JComponent.WHEN_FOCUSED)
                .get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
        fireAction(panel, nextKey);
        StandCommand.SetUiPointer focus0 = lastCommand(commands, StandCommand.SetUiPointer.class);
        check(focus0 != null && focus0.focus() == 0, "right arrow focuses first button cyclically");
        fireAction(panel, nextKey);
        StandCommand.SetUiPointer focus1 = lastCommand(commands, StandCommand.SetUiPointer.class);
        check(focus1 != null && focus1.focus() == 1, "second right arrow focuses next button");
        String prevKey = (String) panel.getInputMap(JComponent.WHEN_FOCUSED)
                .get(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0));
        fireAction(panel, prevKey);
        StandCommand.SetUiPointer focusBack = lastCommand(commands, StandCommand.SetUiPointer.class);
        check(focusBack != null && focusBack.focus() == 0, "left arrow returns focus to previous button");
        fireAction(panel, prevKey);
        StandCommand.SetUiPointer focusWrap = lastCommand(commands, StandCommand.SetUiPointer.class);
        check(focusWrap != null && focusWrap.focus() == 3, "left arrow wraps focus cyclically to dock");
        fireAction(panel, activateKey);
        check(lastCommand(commands, StandCommand.Pick.class) == null, "activate focus command is not a Pick");
        bar.setDocked(false);

        commands.clear();
        setRotationState(panel, new StandRotationState(true, true, 0f, 15f));
        fireAction(panel, nextKey);
        fireAction(panel, activateKey);
        check(lastCommand(commands, StandCommand.Stop.class) != null, "Enter activates focused toggle (Stop)");
        setRotationState(panel, new StandRotationState(false, true, 0f, 15f));
        commands.clear();
        fireAction(panel, activateKey);
        check(lastCommand(commands, StandCommand.Resume.class) != null, "Space/Enter resumes focused toggle in stop");

        commands.clear();
        AccessibleContext accessible = panel.getAccessibleContext();
        eq(4, accessible.getAccessibleChildrenCount(), "accessible context exposes four GL buttons");
        setRotationState(panel, new StandRotationState(true, true, 0f, 15f));
        for (int i = 0; i < 4; i++) {
            Accessible child = accessible.getAccessibleChild(i);
            check(child != null, "accessible child " + i + " exists");
            check(child instanceof AccessibleAction, "accessible child " + i + " supports AccessibleAction");
            AccessibleContext childCtx = child.getAccessibleContext();
            eq(javax.accessibility.AccessibleRole.PUSH_BUTTON, childCtx.getAccessibleRole(),
                    "accessible child " + i + " role PUSH_BUTTON");
            eq(StandControlsLayoutState.name(i, false, true), childCtx.getAccessibleName(),
                    "accessible child " + i + " name follows docked/rotating");
            eq(1, ((AccessibleAction) child).getAccessibleActionCount(), "accessible child " + i + " one action");
            check(((AccessibleAction) child).getAccessibleActionDescription(0) != null,
                    "accessible child " + i + " action description present");
        }
        Accessible toggleChild = accessible.getAccessibleChild(0);
        commands.clear();
        SwingUtilities.invokeAndWait(() -> ((AccessibleAction) toggleChild).doAccessibleAction(0));
        check(lastCommand(commands, StandCommand.Stop.class) != null,
                "doAccessibleAction(0) on toggle sends Stop (in EDT)");
        check(!((AccessibleAction) toggleChild).doAccessibleAction(1), "unknown accessible action rejected");

        eq(null, bar.toolTipAt(5, 5), "toolTipAt outside buttons is null");
        eq(null, bar.toolTipAt(0, 0), "toolTipAt corner is null");
        Layout finalLayout = bar.layout();
        eq(StandControlsLayoutState.tooltip(1, false), bar.toolTipAt(finalLayout.buttonX()[1], finalLayout.buttonY()[1]),
                "toolTipAt button center returns button tooltip");
        MouseEvent tipEvent = mouseEvent(panel, MouseEvent.MOUSE_MOVED, finalLayout.buttonX()[1],
                finalLayout.buttonY()[1], MouseEvent.NOBUTTON, 0);
        eq(StandControlsLayoutState.tooltip(1, false), panel.getToolTipText(tipEvent),
                "panel getToolTipText delegates to controls.toolTipAt");
        eq(null, panel.getToolTipText(mouseEvent(panel, MouseEvent.MOUSE_MOVED, 5, 5, MouseEvent.NOBUTTON, 0)),
                "panel tooltip null outside buttons");

        commands.clear();
        SceneTheme dark = SceneTheme.defaults();
        panel.applyTheme(dark);
        StandCommand.SetTheme sentTheme = lastCommand(commands, StandCommand.SetTheme.class);
        check(sentTheme != null && sentTheme.theme() == dark, "applyTheme with engine==null still sends SetTheme via send");
        StandCommand.SetUiStyle sentStyle = lastCommand(commands, StandCommand.SetUiStyle.class);
        check(sentStyle != null, "applyTheme with engine==null sends SetUiStyle via send");
        eq(StandCommand.SetUiStyle.fromUiTheme(panel.metrics()), sentStyle,
                "applyTheme UI style equals fromUiTheme tokens for panel metrics");
        commands.clear();
        panel.send(new StandCommand.SetUiDocked(true));
        check(lastCommand(commands, StandCommand.SetUiDocked.class) != null,
                "public send notifies command listeners without engine");
        bar.setDocked(true);
        eq(true, bar.isDocked(), "setDocked restores docked flag");
        commands.clear();
        panel.update((ColorPickerViewModel) null);
        eq(0, commands.size(), "update(null) sends nothing");

        String panelSource = Files.readString(Path.of(System.getProperty("user.dir"), "src", "ru", "macstudio",
                "colorpicker", "presentation", "view", "StandRenderPanel.java"), StandardCharsets.UTF_8);
        int addNotifyAt = panelSource.indexOf("public void addNotify()");
        int addNotifyEnd = panelSource.indexOf("public String getToolTipText", addNotifyAt);
        check(addNotifyAt > 0 && addNotifyEnd > addNotifyAt, "addNotify hook found in panel source");
        String addNotifyBlock = panelSource.substring(addNotifyAt, addNotifyEnd);
        check(addNotifyBlock.contains("SetUiStyle.fromUiTheme(metrics)")
                        && addNotifyBlock.contains("requestResize()")
                        && addNotifyBlock.contains("SetUiDocked"),
                "addNotify sends initial UI style, layout via requestResize and docked state");
        int styleSendAt = addNotifyBlock.indexOf("SetUiStyle.fromUiTheme(metrics)");
        int engineStartAt = addNotifyBlock.indexOf("engine.start()");
        check(styleSendAt >= 0 && engineStartAt > styleSendAt,
                "startup UI commands queued before GL thread start so first frame already has panel/theme");
        check(panelSource.contains("controls.viewResized(getWidth(), getHeight())"),
                "requestResize delegates size changes to controls.viewResized");
        int applyThemeAt = panelSource.indexOf("public void applyTheme(SceneTheme theme)");
        int applyThemeEnd = panelSource.indexOf("public StandRenderEngine engine()", applyThemeAt);
        String applyThemeBlock = panelSource.substring(applyThemeAt, applyThemeEnd);
        check(applyThemeBlock.contains("SetTheme") && applyThemeBlock.contains("SetUiStyle.fromUiTheme(metrics)"),
                "applyTheme sends SetTheme and SetUiStyle through send()");
    }

    private static <T extends StandCommand> int countCommands(List<StandCommand> commands, Class<T> type) {
        int count = 0;
        for (StandCommand c : commands) {
            if (type.isInstance(c)) {
                count++;
            }
        }
        return count;
    }

    private static <T extends StandCommand> T lastCommand(List<StandCommand> commands, Class<T> type) {
        T last = null;
        for (StandCommand c : commands) {
            if (type.isInstance(c)) {
                last = type.cast(c);
            }
        }
        return last;
    }

    private static void setRotationState(StandRenderPanel panel, StandRotationState state) throws Exception {
        java.lang.reflect.Field field = StandRenderPanel.class.getDeclaredField("rotationState");
        field.setAccessible(true);
        field.set(panel, state);
    }

    private void testStandControlsDockHostFlat() throws Exception {
        StandDockHost host = new StandDockHost(null, null, null, null, null);
        check(host.getLayout() instanceof BorderLayout, "host uses BorderLayout without OverlayLayout wrapper");
        eq(1, host.getComponentCount(), "host has exactly one direct child");
        check(host.getComponent(0) == host.renderPanel(), "render panel is a direct child of the host");
        check(host.renderPanel().getParent() == host, "render panel parent is host");
        eq(new Dimension(480, 420), host.renderPanel().getPreferredSize(), "render panel preferred stays 480x420");
        eq(host.renderPanel().getPreferredSize(), host.getPreferredSize(), "host preferred equals direct render panel");
        eq(new Dimension(490, 466), host.renderPanel().getMinimumSize(), "render panel minimum stays 490x466");
        boolean overlayFound = false;
        for (Component child : host.getComponents()) {
            if (child instanceof Container container && container.getLayout() instanceof javax.swing.OverlayLayout) {
                overlayFound = true;
            }
        }
        check(!overlayFound, "no OverlayLayout in host");
        boolean viewField = true;
        try {
            StandDockHost.class.getDeclaredField("view");
        } catch (NoSuchFieldException ex) {
            viewField = false;
        }
        check(!viewField, "StandDockHost no longer holds view wrapper field");
        String hostSource = Files.readString(Path.of(System.getProperty("user.dir"), "src", "ru", "macstudio",
                "colorpicker", "presentation", "view", "StandDockHost.java"), StandardCharsets.UTF_8);
        check(!hostSource.contains("OverlayLayout"), "StandDockHost source has no OverlayLayout");
        check(!hostSource.contains("view.add") && !hostSource.contains("add(view"),
                "StandDockHost source has no view wrapper usage");
        StandRenderPanel panel = host.renderPanel();
        panel.setSize(600, 500);
        host.setSize(600, 500);
        host.doLayout();
        eq(600, panel.getWidth(), "direct panel fills host width");
        eq(500, panel.getHeight(), "direct panel fills host height");
    }

    private static int le16(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8);
    }

    private static int le32(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8)
                | ((b[off + 2] & 0xFF) << 16) | ((b[off + 3] & 0xFF) << 24);
    }

    private void testDockedContentHeight() {
        eq(973, WindowLayoutOrchestrator.dockedContentHeight(925, 78, 452, 30, 18),
                "tables dominate: 30 + 18 + max(925, 78+452=530) = 973");
        eq(578, WindowLayoutOrchestrator.dockedContentHeight(500, 78, 452, 30, 18),
                "left column header+stand dominates: 30 + 18 + max(500, 530) = 578");
        eq(973, WindowLayoutOrchestrator.dockedContentHeight(925, 78, 0, 30, 18),
                "zero stand preferred keeps tables height: 30 + 18 + max(925, 78) = 973");
        eq(126, WindowLayoutOrchestrator.dockedContentHeight(50, 78, 0, 30, 18),
                "header alone counts when stand is 0 and tables are smaller: 30 + 18 + 78");
    }

    private void testDockWindowVisible() {
        Rectangle[] screens = {new Rectangle(0, 38, 1728, 1079), new Rectangle(1728, 0, 2560, 1440)};
        check(StandDockHost.visibleOnScreens(200, 200, screens), "position on main screen kept");
        check(StandDockHost.visibleOnScreens(2000, 100, screens), "position on second screen kept");
        check(!StandDockHost.visibleOnScreens(-1900, 200, screens), "position of disconnected monitor rejected");
        check(!StandDockHost.visibleOnScreens(5000, 5000, screens), "far off-screen position rejected");
    }

    private void testDockCenterOnScreen() {
        Rectangle first = new Rectangle(0, 0, 1728, 1117);
        Rectangle second = new Rectangle(1728, 0, 2560, 1440);
        Dimension window = new Dimension(960, 640);
        eq(new Point(2528, 400), StandDockHost.centerOnScreen(second, window), "window centered on second screen");
        eq(new Point(384, 238), StandDockHost.centerOnScreen(first, window), "window centered on first screen");
        eq(new Point(100, 50), StandDockHost.centerOnScreen(new Rectangle(100, 50, 400, 300), window),
                "window larger than screen pins to screen origin");
    }

    private void testStandControlsLayoutState() {
        StandControlsMetrics defaults = StandControlsMetrics.defaults();
        eq(4, StandControlsLayoutState.BUTTON_COUNT, "four buttons");
        eq(0, StandControlsLayoutState.BUTTON_TOGGLE, "toggle button index 0");
        eq(1, StandControlsLayoutState.BUTTON_LEFT, "left button index 1");
        eq(2, StandControlsLayoutState.BUTTON_RIGHT, "right button index 2");
        eq(3, StandControlsLayoutState.BUTTON_DOCK, "dock button index 3");
        eq(-1, StandControlsLayoutState.NO_BUTTON, "no button sentinel -1");
        eq(33, defaults.buttonDiameter(), "button diameter 33 (0.75 of 44)");
        eq(16, defaults.buttonRadius(), "button radius 16");
        eq(8, defaults.buttonGap(), "button gap 8");
        eq(5, defaults.panelPadding(), "panel padding 5");
        eq(6, defaults.shadowMargin(), "shadow margin 6");
        eq(6, defaults.edgeMargin(), "edge margin 6");
        eq(6, defaults.modelOverlapAllowance(), "overlap allowance 6");
        eq(3, defaults.hysteresisGap(), "hysteresis gap 3");
        StandControlsLayoutState state = new StandControlsLayoutState(defaults);

        Layout h840 = state.layoutFor(Orientation.HORIZONTAL, 800, 840);
        eq(Orientation.HORIZONTAL, h840.orientation(), "forced H orientation");
        eq(317, h840.capsuleX(), "H 800x840 capsule x=(800-166)/2=317");
        eq(791, h840.capsuleY(), "H 800x840 capsule y=840-6-43=791");
        eq(166, h840.capsuleWidth(), "H capsule width 166");
        eq(43, h840.capsuleHeight(), "H capsule height 43");
        eq(16, h840.buttonRadius(), "H layout stores button radius 16");
        eq(6, h840.shadowMargin(), "H layout stores shadow margin 6");
        eq(338, h840.buttonX()[0], "H button 0 x 338");
        eq(379, h840.buttonX()[1], "H button 1 x 379");
        eq(420, h840.buttonX()[2], "H button 2 x 420");
        eq(461, h840.buttonX()[3], "H button 3 x 461");
        for (int i = 0; i < StandControlsLayoutState.BUTTON_COUNT; i++) {
            eq(812, h840.buttonY()[i], "H button y 812 at index " + i);
        }
        eq(311, h840.outerX(), "outer x = capsule - 6");
        eq(785, h840.outerY(), "outer y = capsule - 6");
        eq(178, h840.outerWidth(), "outer width = capsule + 12");
        eq(55, h840.outerHeight(), "outer height = capsule + 12");

        Layout h760 = state.layoutFor(Orientation.HORIZONTAL, 800, 760);
        eq(317, h760.capsuleX(), "H 800x760 capsule x 317");
        eq(711, h760.capsuleY(), "H 800x760 capsule y=760-49=711");
        eq(338, h760.buttonX()[0], "H 800x760 button 0 x 338");
        eq(461, h760.buttonX()[3], "H 800x760 button 3 x 461");
        for (int i = 0; i < StandControlsLayoutState.BUTTON_COUNT; i++) {
            eq(732, h760.buttonY()[i], "H 800x760 button y 732 at index " + i);
        }

        Layout v760 = state.layoutFor(Orientation.VERTICAL, 800, 760);
        eq(Orientation.VERTICAL, v760.orientation(), "forced V orientation");
        eq(751, v760.capsuleX(), "V 800x760 capsule x=800-6-43=751");
        eq(297, v760.capsuleY(), "V 800x760 capsule y=(760-166)/2=297");
        eq(43, v760.capsuleWidth(), "V capsule width 43");
        eq(166, v760.capsuleHeight(), "V capsule height 166");
        for (int i = 0; i < StandControlsLayoutState.BUTTON_COUNT; i++) {
            eq(772, v760.buttonX()[i], "V button x 772 at index " + i);
        }
        eq(318, v760.buttonY()[0], "V button 0 y 318");
        eq(359, v760.buttonY()[1], "V button 1 y 359");
        eq(400, v760.buttonY()[2], "V button 2 y 400");
        eq(441, v760.buttonY()[3], "V button 3 y 441");

        eq(Orientation.HORIZONTAL, state.orientation(800, 840, Orientation.HORIZONTAL),
                "policy 800x840 -> H");
        eq(Orientation.HORIZONTAL, state.orientation(800, 760, Orientation.HORIZONTAL),
                "policy 800x760 -> H (gap 60.8-49=11.8 >= -6)");
        eq(Orientation.HORIZONTAL, state.orientation(800, 760, Orientation.VERTICAL),
                "policy 800x760 from V -> H (gap 11.8 >= -3)");
        eq(Orientation.HORIZONTAL, state.orientation(583, 754, null),
                "screen start 583x754 -> H (gap ~11.3)");

        Layout screenStart = state.layoutFor(
                state.orientation(583, 754, null), 583, 754);
        eq(Orientation.HORIZONTAL, screenStart.orientation(), "screen start layout is H");
        eq(208, screenStart.capsuleX(), "583 width H capsule x=(583-166)/2=208");
        eq(705, screenStart.capsuleY(), "583x754 H capsule y=754-49=705");

        Orientation minOrient = state.orientation(490, 466, Orientation.HORIZONTAL);
        eq(Orientation.VERTICAL, minOrient, "minimum 490x466 -> V");
        Layout min = state.layoutFor(minOrient, 490, 466);
        eq(441, min.capsuleX(), "490x466 V capsule x=490-6-43=441");
        eq(150, min.capsuleY(), "490x466 V capsule y=(466-166)/2=150");
        int minRadius = min.buttonRadius();
        int minMargin = min.shadowMargin();
        eq(16, minRadius, "minimum layout button radius 16");
        eq(6, minMargin, "minimum layout shadow margin 6");
        check(min.capsuleX() >= minMargin && min.capsuleY() >= minMargin
                        && min.capsuleX() + min.capsuleWidth() <= 490 - minMargin
                        && min.capsuleY() + min.capsuleHeight() <= 466 - minMargin,
                "minimum capsule stays inside view with margin >= " + minMargin);
        for (int i = 0; i < StandControlsLayoutState.BUTTON_COUNT; i++) {
            int cx = min.buttonX()[i];
            int cy = min.buttonY()[i];
            check(cx - minRadius >= minMargin
                            && cx + minRadius <= 490 - minMargin
                            && cy - minRadius >= minMargin
                            && cy + minRadius <= 466 - minMargin,
                    "minimum V button " + i + " inside view with margin >= " + minMargin);
        }

        eq(Orientation.HORIZONTAL, state.orientation(800, 538, Orientation.HORIZONTAL),
                "threshold H at 538 -> H (gap -5.96 not < -6)");
        eq(Orientation.VERTICAL, state.orientation(800, 537, Orientation.HORIZONTAL),
                "threshold 537 from H -> V (gap 42.96-49=-6.04)");
        eq(Orientation.VERTICAL, state.orientation(800, 574, Orientation.VERTICAL),
                "threshold 574 from V -> V (gap -3.08 < -3)");
        eq(Orientation.HORIZONTAL, state.orientation(800, 575, Orientation.VERTICAL),
                "threshold 575 from V -> H (gap -3 >= -3)");

        Orientation current = Orientation.HORIZONTAL;
        int switches = 0;
        for (int hgt = 847; hgt >= 466; hgt--) {
            Orientation next = state.orientation(792, hgt, current);
            if (next != current) {
                switches++;
                current = next;
            }
        }
        eq(Orientation.VERTICAL, current, "sweep down ends in V");
        for (int hgt = 466; hgt <= 847; hgt++) {
            Orientation next = state.orientation(792, hgt, current);
            if (next != current) {
                switches++;
                current = next;
            }
        }
        eq(Orientation.HORIZONTAL, current, "sweep up ends in H");
        eq(2, switches, "height sweep 847->466->847 switches exactly twice without oscillation");

        for (int w = 792; w >= 490; w -= 7) {
            eq(Orientation.HORIZONTAL, state.orientation(w, 847, Orientation.HORIZONTAL),
                    "width sweep " + w + " at height 847 stays H");
        }

        Layout hit = state.layoutFor(Orientation.HORIZONTAL, 800, 840);
        int hitRadius = hit.buttonRadius();
        eq(16, hitRadius, "hit-test radius from metrics");
        for (int i = 0; i < StandControlsLayoutState.BUTTON_COUNT; i++) {
            eq(i, hit.hitButton(hit.buttonX()[i], hit.buttonY()[i]), "hit center of button " + i);
            eq(i, hit.hitButton(hit.buttonX()[i] + hitRadius, hit.buttonY()[i]),
                    "edge radius right hits button " + i);
            eq(i, hit.hitButton(hit.buttonX()[i], hit.buttonY()[i] - hitRadius),
                    "edge radius up hits button " + i);
            eq(StandControlsLayoutState.NO_BUTTON,
                    hit.hitButton(hit.buttonX()[i] + hitRadius + 1, hit.buttonY()[i]),
                    "radius+1 right misses button " + i);
        }
        eq(StandControlsLayoutState.NO_BUTTON,
                hit.hitButton((hit.buttonX()[0] + hit.buttonX()[1]) / 2, hit.buttonY()[0]),
                "midpoint between buttons is outside both circles");
        eq(StandControlsLayoutState.NO_BUTTON, hit.hitButton(0, 0), "far corner misses panel");
        eq(StandControlsLayoutState.NO_BUTTON, hit.hitButton(400, 500), "center of view misses panel");

        eq("Остановить или продолжить автоматическое вращение",
                StandControlsLayoutState.tooltip(0, true), "toggle tooltip");
        eq("Во время вращения — направление влево; в остановке — повернуть на 5° влево",
                StandControlsLayoutState.tooltip(1, true), "left tooltip");
        eq("Во время вращения — направление вправо; в остановке — повернуть на 5° вправо",
                StandControlsLayoutState.tooltip(2, true), "right tooltip");
        eq("Показывать визуализацию в отдельном окне",
                StandControlsLayoutState.tooltip(3, true), "dock tooltip docked");
        eq("Вернуть визуализацию в главное окно",
                StandControlsLayoutState.tooltip(3, false), "dock tooltip undocked");
        eq(null, StandControlsLayoutState.tooltip(4, true), "unknown button tooltip null");

        eq("Остановить", StandControlsLayoutState.name(0, true, true), "toggle name rotating");
        eq("Продолжить", StandControlsLayoutState.name(0, true, false), "toggle name stopped");
        eq("Влево", StandControlsLayoutState.name(1, true, true), "left name");
        eq("Вправо", StandControlsLayoutState.name(2, true, false), "right name");
        eq("Отстыковать", StandControlsLayoutState.name(3, true, true), "dock name docked");
        eq("Пристыковать", StandControlsLayoutState.name(3, false, true), "dock name undocked");

        eq(Orientation.VERTICAL, state.orientation(177, 840, Orientation.HORIZONTAL),
                "forced V when width < 178 (capsule 166 + 2*6 > 177)");
        eq(Orientation.HORIZONTAL, state.orientation(178, 840, Orientation.HORIZONTAL),
                "width 178 fits capsule with margins");
        Layout forcedNarrow = state.layoutFor(Orientation.VERTICAL, 177, 840);
        eq(128, forcedNarrow.capsuleX(), "narrow V capsule x=177-49=128");

        StandControlsLayoutState nullFallback = new StandControlsLayoutState(null);
        eq(317, nullFallback.layoutFor(Orientation.HORIZONTAL, 800, 840).capsuleX(),
                "null metrics fall back to defaults");
    }

    private void testStandUiCommandsAndStyle() {
        StandControlsMetrics defaults = StandControlsMetrics.defaults();
        Layout layout = new StandControlsLayoutState(defaults).layoutFor(Orientation.HORIZONTAL, 800, 840);
        StandCommand.SetUiControlsLayout setLayout = new StandCommand.SetUiControlsLayout(layout);
        check(setLayout instanceof StandCommand, "SetUiControlsLayout is a StandCommand");
        eq(layout, setLayout.layout(), "SetUiControlsLayout carries layout");
        StandCommand.SetUiPointer pointer = new StandCommand.SetUiPointer(1, 2, 3);
        check(pointer instanceof StandCommand, "SetUiPointer is a StandCommand");
        eq(1, pointer.hover(), "pointer hover");
        eq(2, pointer.pressed(), "pointer pressed");
        eq(3, pointer.focus(), "pointer focus");
        StandCommand.SetUiDocked docked = new StandCommand.SetUiDocked(false);
        check(docked instanceof StandCommand, "SetUiDocked is a StandCommand");
        eq(false, docked.docked(), "SetUiDocked carries flag");
        StandCommand.SetUiStyle style = StandCommand.SetUiStyle.fromUiTheme(defaults);
        check(style instanceof StandCommand, "SetUiStyle is a StandCommand");
        eq(UiTheme.alpha(UiTheme.surfaceRaised(), defaults.tintAlpha()).getRGB(), style.tintArgb(),
                "tint ARGB = surfaceRaised alpha from metrics");
        eq(UiTheme.coral().getRGB(), style.accentArgb(), "accent ARGB = coral");
        eq(UiTheme.alpha(UiTheme.borderLight(), defaults.borderAlpha()).getRGB(), style.borderArgb(),
                "border ARGB = borderLight alpha from metrics");
        eq(UiTheme.alpha(UiTheme.text(), defaults.iconAlpha()).getRGB(), style.iconArgb(),
                "icon ARGB = text alpha from metrics");
        eq(defaults.shadowArgb(), style.shadowArgb(), "shadow ARGB from metrics");
        eq(defaults.tintAlpha(), (style.tintArgb() >>> 24) & 0xFF, "tint alpha byte from metrics");
        eq(defaults.borderAlpha(), (style.borderArgb() >>> 24) & 0xFF, "border alpha byte from metrics");
        eq(defaults.iconAlpha(), (style.iconArgb() >>> 24) & 0xFF, "icon alpha byte from metrics");
        eq(StandCommand.SetUiStyle.fromUiTheme(), style, "no-arg fromUiTheme equals defaults metrics");
        check(StandCommand.SetUiStyle.class.isRecord(), "SetUiStyle is a record");

        int[] bx = {10, 20, 30, 40};
        int[] by = {11, 21, 31, 41};
        Layout defensive = new Layout(Orientation.HORIZONTAL, 100, 100, 1, 2, 3, 4, 22, 8, bx, by);
        bx[0] = 999;
        by[0] = 999;
        eq(10, defensive.buttonX()[0], "layout copies buttonX array on construction");
        eq(11, defensive.buttonY()[0], "layout copies buttonY array on construction");
        eq(22, defensive.buttonRadius(), "layout stores button radius for hit-test");
        eq(8, defensive.shadowMargin(), "layout stores shadow margin for outer rect");
        int[] returned = defensive.buttonX();
        returned[1] = 777;
        eq(20, defensive.buttonX()[1], "layout buttonX accessor returns defensive copy");

        StandUiControlsState state = new StandUiControlsState(layout, 1, 2, 3, true, true, false,
                style.tintArgb(), style.accentArgb(), style.borderArgb(), style.iconArgb(), style.shadowArgb());
        check(StandUiControlsState.class.isRecord(), "StandUiControlsState is a record");
        eq(layout, state.layout(), "state keeps layout");
        eq(1, state.hover(), "state hover");
        eq(2, state.pressed(), "state pressed");
        eq(3, state.focus(), "state focus");
        eq(true, state.docked(), "state docked");
        eq(true, state.rotating(), "state rotating");
        eq(false, state.clockwise(), "state clockwise");
        eq(style.tintArgb(), state.tintArgb(), "state tint");
        eq(style.accentArgb(), state.accentArgb(), "state accent");
        eq(style.borderArgb(), state.borderArgb(), "state border");
        eq(style.iconArgb(), state.iconArgb(), "state icon");
        eq(style.shadowArgb(), state.shadowArgb(), "state shadow");
        boolean allFinal = true;
        for (java.lang.reflect.Field field : StandUiControlsState.class.getDeclaredFields()) {
            allFinal &= java.lang.reflect.Modifier.isFinal(field.getModifiers());
        }
        check(allFinal, "StandUiControlsState fields are final");
        standProgramSetVec4();
    }

    private void testStandControlsCustomMetrics() throws Exception {
        StandControlsMetrics defaults = StandControlsMetrics.defaults();
        StandControlsMetrics custom = new StandControlsMetrics(
                60, 12, 8, 10, 10, 10, 6,
                520, 460, 500, 480,
                14, 12, 0.2f,
                18, 3, 8,
                30f, 16f, 3.1f, 0.9f, 0.6f, 1.3f, 0.7f, 0.09f, 2.9f, 2.7f,
                160, 220, 245, 0x80000000);
        StandControlsLayoutState state = new StandControlsLayoutState(custom);
        Layout h = state.layoutFor(Orientation.HORIZONTAL, 900, 800);
        eq(292, h.capsuleWidth(), "custom capsule long 4*60+3*12+2*8=292");
        eq(76, h.capsuleHeight(), "custom capsule short 60+2*8=76");
        eq(304, h.capsuleX(), "custom H capsule x=(900-292)/2=304");
        eq(714, h.capsuleY(), "custom H capsule y=800-10-76=714");
        eq(30, h.buttonRadius(), "custom button radius 30");
        eq(10, h.shadowMargin(), "custom layout shadow margin 10");
        eq(342, h.buttonX()[0], "custom H button 0 x=304+8+30");
        eq(414, h.buttonX()[1], "custom H button 1 x");
        eq(486, h.buttonX()[2], "custom H button 2 x");
        eq(558, h.buttonX()[3], "custom H button 3 x");
        for (int i = 0; i < StandControlsLayoutState.BUTTON_COUNT; i++) {
            eq(752, h.buttonY()[i], "custom H button y 752 at index " + i);
        }
        eq(294, h.outerX(), "custom outer x = capsule - 10");
        eq(704, h.outerY(), "custom outer y = capsule - 10");
        eq(312, h.outerWidth(), "custom outer width = capsule + 20");
        eq(96, h.outerHeight(), "custom outer height = capsule + 20");
        for (int i = 0; i < StandControlsLayoutState.BUTTON_COUNT; i++) {
            int cx = h.buttonX()[i];
            int cy = h.buttonY()[i];
            eq(i, h.hitButton(cx, cy), "custom hit center button " + i);
            eq(i, h.hitButton(cx + 30, cy), "custom hit edge radius 30 button " + i);
            eq(i, h.hitButton(cx, cy - 30), "custom hit edge up radius 30 button " + i);
            eq(StandControlsLayoutState.NO_BUTTON, h.hitButton(cx + 31, cy),
                    "custom miss radius+1 button " + i);
        }
        eq(StandControlsLayoutState.NO_BUTTON,
                h.hitButton((h.buttonX()[0] + h.buttonX()[1]) / 2, h.buttonY()[0]),
                "custom gap midpoint misses buttons (radius 30 < 36)");

        eq(Orientation.HORIZONTAL, state.orientation(1000, 950, Orientation.HORIZONTAL),
                "custom H threshold 950 stays H (gap -10 not < -10)");
        eq(Orientation.VERTICAL, state.orientation(1000, 949, Orientation.HORIZONTAL),
                "custom H threshold 949 -> V (gap -10.08)");
        eq(Orientation.VERTICAL, state.orientation(1000, 1024, Orientation.VERTICAL),
                "custom V threshold 1024 stays V (gap -4.08 < -4)");
        eq(Orientation.HORIZONTAL, state.orientation(1000, 1025, Orientation.VERTICAL),
                "custom V threshold 1025 -> H (gap -4 >= -4)");
        eq(Orientation.VERTICAL, state.orientation(311, 1000, Orientation.HORIZONTAL),
                "custom forced V width 311 < 292+20");
        eq(Orientation.HORIZONTAL, state.orientation(312, 1000, Orientation.HORIZONTAL),
                "custom width 312 fits capsule and margins");

        Layout v = state.layoutFor(Orientation.VERTICAL, 900, 800);
        eq(814, v.capsuleX(), "custom V capsule x=900-10-76=814");
        eq(254, v.capsuleY(), "custom V capsule y=(800-292)/2=254");
        eq(76, v.capsuleWidth(), "custom V capsule width 76");
        eq(292, v.capsuleHeight(), "custom V capsule height 292");
        for (int i = 0; i < StandControlsLayoutState.BUTTON_COUNT; i++) {
            eq(852, v.buttonX()[i], "custom V button x 852 at index " + i);
        }
        eq(292, v.buttonY()[0], "custom V button 0 y");
        eq(364, v.buttonY()[1], "custom V button 1 y step 72");
        eq(436, v.buttonY()[2], "custom V button 2 y step 72");
        eq(508, v.buttonY()[3], "custom V button 3 y step 72");

        StandRenderPanel panel = new StandRenderPanel(null, "нет модели", null,
                SceneTheme.defaults(), custom);
        eq(custom, panel.metrics(), "panel exposes injected metrics");
        eq(new Dimension(520, 460), panel.getPreferredSize(), "custom preferred size 520x460");
        eq(new Dimension(500, 480), panel.getMinimumSize(), "custom minimum size 500x480");
        StandCommand.SetUiStyle customStyle = StandCommand.SetUiStyle.fromUiTheme(custom);
        eq(UiTheme.alpha(UiTheme.surfaceRaised(), 160).getRGB(), customStyle.tintArgb(),
                "custom tint ARGB = surfaceRaised alpha 160");
        eq(UiTheme.alpha(UiTheme.borderLight(), 220).getRGB(), customStyle.borderArgb(),
                "custom border ARGB = borderLight alpha 220");
        eq(UiTheme.alpha(UiTheme.text(), 245).getRGB(), customStyle.iconArgb(),
                "custom icon ARGB = text alpha 245");
        eq(0x80000000, customStyle.shadowArgb(), "custom shadow ARGB");
        check(!customStyle.equals(StandCommand.SetUiStyle.fromUiTheme(defaults)),
                "custom style differs from defaults");
        List<StandCommand> panelCommands = new ArrayList<>();
        panel.addCommandListener(panelCommands::add);
        panel.applyTheme(SceneTheme.defaults());
        eq(customStyle, lastCommand(panelCommands, StandCommand.SetUiStyle.class),
                "panel applyTheme sends style from injected metrics");

        List<StandCommand> barCommands = new ArrayList<>();
        panel.addCommandListener(barCommands::add);
        StandControlsBar bar = new StandControlsBar(panel, null, custom);
        bar.viewResized(1000, 1100);
        Layout barLayout = bar.layout();
        eq(Orientation.HORIZONTAL, barLayout.orientation(), "custom bar 1000x1100 gives H");
        eq(354, barLayout.capsuleX(), "custom bar capsule x=(1000-292)/2=354");
        eq(1014, barLayout.capsuleY(), "custom bar capsule y=1100-10-76=1014");
        eq(292, barLayout.capsuleWidth(), "custom bar capsule width 292");
        eq(76, barLayout.capsuleHeight(), "custom bar capsule height 76");
        eq(30, barLayout.buttonRadius(), "custom bar hit radius 30");
        StandCommand.SetUiControlsLayout sentLayout =
                lastCommand(barCommands, StandCommand.SetUiControlsLayout.class);
        check(sentLayout != null && sentLayout.layout().capsuleWidth() == 292
                        && sentLayout.layout().buttonRadius() == 30,
                "bar sends layout built from injected metrics");
        eq(StandControlsLayoutState.tooltip(0, true), bar.toolTipAt(392, 1052),
                "custom bar tooltip hits button 0 with radius 30");
        eq(null, bar.toolTipAt(423, 1052), "custom bar tooltip misses at radius+1");

        StandDockHost host = new StandDockHost(null, null, null, null, null, null, null, custom);
        eq(custom, host.renderPanel().metrics(), "dock host passes metrics to render panel");
        eq(new Dimension(520, 460), host.renderPanel().getPreferredSize(),
                "dock host panel preferred follows injected metrics");
        eq(new Dimension(500, 480), host.renderPanel().getMinimumSize(),
                "dock host panel minimum follows injected metrics");

        StandRenderEngine.class.getConstructor(StandGeometry.class,
                ru.macstudio.colorpicker.presentation.render.StandEngineListener.class, SceneTheme.class,
                boolean.class, StandControlsMetrics.class);
        StandSceneRenderer.class.getConstructor(StandGeometry.class, SceneTheme.class,
                StandControlsMetrics.class);
        StandUiControlsRenderer.class.getConstructor(StandControlsMetrics.class);
        ru.macstudio.colorpicker.app.StandPosterRunner.class.getConstructor(PaletteService.class,
                SceneTheme.class, StandControlsMetrics.class);
        ru.macstudio.colorpicker.app.CliRunner.class.getConstructor(PaletteService.class,
                ThemeController.class, StandControlsMetrics.class);
        ColorPickerFrame.class.getConstructor(ColorPickerController.class, StandGeometry.class,
                DockStateRepository.class, Runnable.class,
                ru.macstudio.colorpicker.domain.port.SpaceMouseSource.class, ThemeController.class,
                StandControlsMetrics.class);
    }

    private void testStandControlsNoMagicNumbers() throws IOException {
        List<String> classes = List.of(
                "domain/model/StandControlsMetrics.java",
                "domain/port/StandControlsMetricsSource.java",
                "domain/exception/StandControlsMetricsException.java",
                "data/asset/PropertiesStandControlsMetricsSource.java",
                "presentation/controller/StandControlsLayoutState.java",
                "presentation/controller/StandCommand.java",
                "presentation/render/StandUiControlsRenderer.java",
                "presentation/view/StandControlsBar.java");
        java.util.regex.Pattern numeric = java.util.regex.Pattern.compile(
                "(?<![A-Za-z0-9_.])(?:0x[0-9A-Fa-f]+|\\d+(?:\\.\\d+)?[fFdDlL]?)(?![A-Za-z0-9_.])");
        List<String> violations = new ArrayList<>();
        Path root = Path.of(System.getProperty("user.dir"), "src", "ru", "macstudio", "colorpicker");
        for (String rel : classes) {
            List<String> lines = Files.readAllLines(root.resolve(rel), StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                String raw = lines.get(i);
                String trimmed = raw.trim();
                if (trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")) {
                    continue;
                }
                String code = raw.replaceAll("\"(\\\\.|[^\"\\\\])*\"", "\"\"");
                int comment = code.indexOf("//");
                if (comment >= 0) {
                    code = code.substring(0, comment);
                }
                if (code.contains("static final")) {
                    continue;
                }
                java.util.regex.Matcher m = numeric.matcher(code);
                while (m.find()) {
                    String token = m.group();
                    if (!token.equals("0") && !token.equals("1")) {
                        violations.add(rel + ":" + (i + 1) + " literal " + token);
                    }
                }
            }
        }
        check(violations.isEmpty(), "new GL metrics classes have no magic numeric literals: " + violations);
        List<String> shaderViolations = new ArrayList<>();
        String fs = StandShaders.UI_CONTROLS_FS;
        String[] shaderLines = fs.split("\n");
        for (int i = 0; i < shaderLines.length; i++) {
            String code = shaderLines[i];
            int comment = code.indexOf("//");
            if (comment >= 0) {
                code = code.substring(0, comment);
            }
            String trimmed = code.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#version") || trimmed.startsWith("const float")
                    || trimmed.startsWith("const int")) {
                continue;
            }
            java.util.regex.Matcher m = numeric.matcher(code);
            while (m.find()) {
                shaderViolations.add("UI_CONTROLS_FS:" + (i + 1) + " literal " + m.group());
            }
        }
        check(shaderViolations.isEmpty(), "UI_CONTROLS_FS formulas use named constants only: " + shaderViolations);
    }

    private static void standProgramSetVec4() {
        try {
            java.lang.reflect.Method m = ru.macstudio.colorpicker.presentation.render.StandProgram.class
                    .getMethod("setVec4Array", String.class, float[].class);
            eq(void.class, m.getReturnType(), "StandProgram.setVec4Array returns void");
        } catch (NoSuchMethodException ex) {
            throw new AssertionError("StandProgram.setVec4Array missing");
        }
    }

    private void testStandUiShaderContract() throws Exception {
        String fs = StandShaders.UI_CONTROLS_FS;
        check(fs.startsWith("#version 330 core"), "UI_CONTROLS_FS starts with GLSL 330 core");
        List<String> declarations = List.of(
                "uniform sampler2D uPost;", "uniform vec2 uFrameSize;", "uniform vec4 uOuter;",
                "uniform vec4 uCapsule;", "uniform vec4 uButtons[BUTTON_COUNT];", "uniform vec4 uTint;",
                "uniform vec4 uAccent;", "uniform vec4 uBorder;", "uniform vec4 uIcon;", "uniform vec4 uShadow;",
                "uniform float uScale;", "uniform float uBlurRadius;", "uniform float uShadowRange;",
                "uniform float uShadowOffset;", "uniform float uCapsuleRadius;", "uniform float uLensWidth;",
                "uniform float uLensShift;", "uniform float uChromaShift;", "uniform float uEdgeFactor;",
                "uniform float uBorderWidth;", "uniform float uBorderStrength;", "uniform float uIconStroke;",
                "uniform float uActiveRingInset;", "uniform float uFocusRingOffset;",
                "uniform int uHover;", "uniform int uPressed;", "uniform int uFocus;",
                "uniform int uRotating;", "uniform int uClockwise;", "uniform int uDocked;");
        for (String decl : declarations) {
            check(fs.contains(decl), "UI_CONTROLS_FS declares " + decl);
            String name = decl.substring(decl.indexOf(' ') + 1, decl.length() - 1);
            name = name.replace("sampler2D ", "").replace("vec2 ", "").replace("vec4 ", "").replace("float ", "");
            if (decl.contains("uniform int ")) {
                name = name.replace("int ", "");
            }
            if (name.contains("[")) {
                name = name.substring(0, name.indexOf('['));
            }
            check(fs.indexOf(name) != fs.lastIndexOf(name), "UI_CONTROLS_FS uses uniform " + name);
        }
        check(fs.contains("float sdRoundedBox("), "UI_CONTROLS_FS defines sdRoundedBox");
        check(fs.indexOf("sdRoundedBox(") != fs.lastIndexOf("sdRoundedBox("), "UI_CONTROLS_FS uses sdRoundedBox");
        int fwidthAt = fs.indexOf("fwidth");
        int outerAt = fs.indexOf("if (p.x < uOuter.x");
        check(fwidthAt > 0 && outerAt > 0 && fwidthAt < outerAt,
                "fwidth computed before early exit branch (uniform control flow): " + fwidthAt + " < " + outerAt);
        check(fs.contains("if (p.x < uOuter.x") && fs.contains("fragColor = texture(uPost, uv);")
                        && fs.contains("return;"),
                "early exit outside uOuter outputs raw post texture");
        check(fs.contains(".bgr"), "UI_CONTROLS_FS reads/writes BGR via .bgr");
        check(fs.contains("vec4(col.b, col.g, col.r, ONE)"), "UI_CONTROLS_FS writes BGR back and alpha 1");
        check(!fs.contains("const vec3"), "UI_CONTROLS_FS has no const vec3 palette literals");
        check(!fs.contains("BUTTON_DIAMETER"), "UI_CONTROLS_FS has no hardcoded BUTTON_DIAMETER");
        check(fs.contains("DIAMETER_FROM_RADIUS") && fs.contains("uButtons[i].z"),
                "UI_CONTROLS_FS derives button diameter from uButtons[i].z radius");
        check(fs.contains("for (int i = INDEX_START; i < BUTTON_COUNT; i += INDEX_STEP)"),
                "UI_CONTROLS_FS loops buttons via named BUTTON_COUNT/index constants");
        for (String constant : List.of("ZERO", "ONE", "HALF", "BUTTON_COUNT", "BUTTON_TOGGLE", "BUTTON_LEFT",
                "BUTTON_RIGHT", "BUTTON_DOCK", "BLUR_WEIGHT_CENTER", "BLUR_WEIGHT_AXIS", "BLUR_WEIGHT_DIAG",
                "BLUR_WEIGHT_OUTER", "GLASS_BOTTOM_DARKEN", "GLASS_TOP_HIGHLIGHT", "GLASS_RIM_STRENGTH",
                "GLASS_NOISE_STRENGTH", "HOVER_TINT_MIN", "HOVER_TINT_MAX", "PRESSED_DARKEN",
                "RING_ALPHA_MIN", "RING_ALPHA_MAX", "ACTIVE_RING_STRENGTH", "FOCUS_RING_STRENGTH",
                "ICON_PAUSE_BAR_OFFSET_X", "ICON_CHEVRON_TIP_X", "ICON_DOCK_FRAME_X", "HASH_MUL_X",
                "HASH_MUL_Y", "HASH_SCALE")) {
            check(fs.contains(constant), "UI_CONTROLS_FS keeps named constant " + constant);
        }

        java.lang.reflect.Field postTex = StandTargets.class.getDeclaredField("postTex");
        java.lang.reflect.Field postFbo = StandTargets.class.getDeclaredField("postFbo");
        eq(int.class, postTex.getType(), "StandTargets.postTex is int GL name");
        eq(int.class, postFbo.getType(), "StandTargets.postFbo is int GL name");
        StandUiControlsRenderer.class.getConstructor(StandControlsMetrics.class);
        StandUiControlsRenderer.class.getConstructor();
        StandUiControlsRenderer.class.getMethod("render", int.class, int.class, int.class, int.class,
                StandUiControlsState.class);
        StandUiControlsRenderer.class.getMethod("dispose");
        StandSceneRenderer.class.getMethod("render", StandOrbitPose.class, int[].class,
                StandUiControlsState.class);
        StandSceneRenderer.class.getMethod("render", StandOrbitPose.class, int[].class);
        StandSceneRenderer.class.getConstructor(StandGeometry.class, SceneTheme.class,
                StandControlsMetrics.class);
        StandRenderEngine.class.getConstructor(StandGeometry.class,
                ru.macstudio.colorpicker.presentation.render.StandEngineListener.class, SceneTheme.class,
                boolean.class, StandControlsMetrics.class);
        ru.macstudio.colorpicker.presentation.render.StandProgram.class.getMethod("setVec4Array", String.class,
                float[].class);
        StandControlsMetrics defaults = StandControlsMetrics.defaults();
        check(defaults.blurRadius() == 11, "default blur radius logical 11");
        check(defaults.shadowOffset() == 2, "default shadow offset logical 2");
        check(defaults.shadowBlur() == 5, "default shadow blur logical 5 from metrics (not margin-2)");

        String sceneSource = Files.readString(Path.of(System.getProperty("user.dir"), "src", "ru", "macstudio",
                "colorpicker", "presentation", "render", "StandSceneRenderer.java"), StandardCharsets.UTF_8);
        int finishAt = sceneSource.indexOf("GL11.glFinish()");
        int uiRenderAt = sceneSource.indexOf("uiControls.render(");
        check(finishAt > 0 && uiRenderAt > finishAt,
                "scene visibility barrier glFinish precedes UI pass sampling postTex (exact copy outside uOuter)");
        String engineSource = Files.readString(Path.of(System.getProperty("user.dir"), "src", "ru", "macstudio",
                "colorpicker", "presentation", "render", "StandRenderEngine.java"), StandardCharsets.UTF_8);
        check(engineSource.contains("rotating = false;\n            dirty = true;\n            publishState();"),
                "engine Stop sets dirty");
        check(engineSource.contains("rotating = true;\n            dirty = true;\n            publishState();"),
                "engine Resume sets dirty");
        check(engineSource.contains("clockwise = direction.clockwise();\n            dirty = true;"),
                "engine SetDirection sets dirty");
        check(engineSource.contains("instanceof StandCommand.SetUiControlsLayout")
                        && engineSource.contains("instanceof StandCommand.SetUiPointer")
                        && engineSource.contains("instanceof StandCommand.SetUiDocked")
                        && engineSource.contains("instanceof StandCommand.SetUiStyle"),
                "engine handles all UI commands");
        check(engineSource.contains("pose.yawWorld((clockwise ? AUTO_SPEED_DEG : -AUTO_SPEED_DEG) * dt)"),
                "engine auto rotation: clockwise=true turns model right (positive yaw), false turns left");
        check(engineSource.contains("pose.yawWorld(step.clockwise() ? STEP_DEG : -STEP_DEG)"),
                "engine step: clockwise=true turns model right (+5 deg), false turns left");
        check(engineSource.contains("protected void loop()") && engineSource.contains("glListener.runLoop()")
                        && engineSource.contains("LockSupport.parkNanos(remaining)")
                        && !engineSource.contains("glfwPollEvents"),
                "engine uses own frame loop without glfwPollEvents (no render freeze during live resize on macOS)");

        eq("--ui-controls", CliOptions.UI_CONTROLS_OPTION, "--ui-controls option constant");
        eq("--ui-controls=", CliOptions.UI_CONTROLS_OPTION_PREFIX, "--ui-controls= prefix constant");
        eq("H", CliOptions.UI_CONTROLS_HORIZONTAL, "H orientation constant");
        eq("V", CliOptions.UI_CONTROLS_VERTICAL, "V orientation constant");
        CliOptions uiH = CliOptions.parse(new String[] {"--stand-poster", "p.png", "--ui-controls", "H"});
        eq("H", uiH.uiControls(), "--ui-controls H parsed");
        check(!uiH.hasErrors(), "no errors for --ui-controls H");
        CliOptions uiV = CliOptions.parse(new String[] {"--stand-poster", "p.png", "--ui-controls=V"});
        eq("V", uiV.uiControls(), "--ui-controls=V parsed");
        check(!uiV.hasErrors(), "no errors for --ui-controls=V");
        CliOptions uiBad = CliOptions.parse(new String[] {"--ui-controls", "X"});
        check(uiBad.hasErrors(), "--ui-controls X rejected");
        eq(null, uiBad.uiControls(), "invalid --ui-controls leaves value null");
        CliOptions uiMissing = CliOptions.parse(new String[] {"--ui-controls"});
        check(uiMissing.hasErrors(), "missing --ui-controls value rejected");
        eq(null, CliOptions.parse(new String[] {"--stand-poster", "p.png"}).uiControls(),
                "poster without --ui-controls has no UI layout");
    }

    private void testStandGrabStopsRotation() {
        StandRotationState rotating = new StandRotationState(true, true, 0f, 15f);
        StandRotationState stopped = new StandRotationState(false, true, 0f, 15f);
        check(StandRenderViewState.grabStopsRotation(rotating, false), "rotating and not stopped -> grab stops rotation");
        check(!StandRenderViewState.grabStopsRotation(rotating, true), "already stopped -> no repeated stop");
        check(!StandRenderViewState.grabStopsRotation(stopped, false), "stopped state -> no stop");
        check(!StandRenderViewState.grabStopsRotation(null, false), "null state -> no stop");
    }

    private void testScreenIndex() {
        String[] ids = {"Color LCD", "DELL U2720Q"};
        eq(1, WindowBoundsController.screenIndex(ids, 0, "DELL U2720Q"), "saved second screen -> index 1");
        eq(0, WindowBoundsController.screenIndex(ids, 0, "Color LCD"), "saved first screen -> index 0");
        eq(0, WindowBoundsController.screenIndex(ids, 0, "Missing"), "unknown saved screen -> default 0");
        eq(0, WindowBoundsController.screenIndex(ids, 0, null), "null saved screen -> default 0");
        eq(1, WindowBoundsController.screenIndex(ids, 1, "Missing"), "unknown saved screen -> default 1");
        eq(0, WindowBoundsController.screenIndex(new String[0], 1, "DELL U2720Q"), "empty screen list -> 0");
    }

    private void testAssignmentWindowSelection() throws IOException {
        Harness h = freshLegacy();
        try {
            ColorPickerViewModel vm = h.controller.viewModel();
            AssignmentCard card = new AssignmentCard(vm);
            List<WindowTile> tiles = new ArrayList<>();
            collectComponents(card, WindowTile.class, tiles);
            eq(44, tiles.size(), "44 tiles for selection checks");
            StandDockHost host = new StandDockHost(null, h.controller, vm, null, null);

            int saves0 = h.repo.saves;
            host.deliverPick(new StandRenderViewState.Pick(5, StandRenderViewState.clickTarget(5, vm)));
            vm = h.controller.viewModel();
            card.update(vm);
            check(vm.mainSelected(), "empty list window click selects MAIN");
            eq(MainColorRole.BACKLIGHT, vm.activeMainRole(), "empty list window click edits BACKLIGHT role");
            check(vm.highlight().highlightedWindows().isEmpty(), "reserve BACKLIGHT click highlights no tiles");
            for (WindowTile tile : tiles) {
                check(!tile.isSelected(), "reserve BACKLIGHT click leaves every tile unselected");
            }
            eq(saves0, h.repo.saves, "window click does not persist");

            h.controller.onAddCurrentClicked();
            h.controller.onPaletteSwatchClicked(PALETTE_SERVICE.all().get(7));
            h.controller.onAddCurrentClicked();
            vm = h.controller.viewModel();
            host.update(vm);
            card.update(vm);
            eq(List.of(PALETTE_SERVICE.all().get(0), PALETTE_SERVICE.all().get(7)),
                    vm.selectedColors(), "selected list holds A1 and B2");
            check(vm.highlight().highlightedWindows().isEmpty(),
                    "MAIN BACKLIGHT still edits no tiles before window click");
            int savesAfterPrep = h.repo.saves;

            ClickTarget window2 = StandRenderViewState.clickTarget(3, vm);
            eq(Kind.SMALL, window2.kind(), "window 2 click targets SMALL as before");
            eq(1, window2.colorIndex(), "window 2 color index as before");
            host.deliverPick(new StandRenderViewState.Pick(3, window2));
            vm = h.controller.viewModel();
            card.update(vm);
            eq(1, vm.selectedSmallIndex(), "window click selects the same small slot");
            check(!vm.mainSelected(), "small slot click clears MAIN outline");
            eq(PALETTE_SERVICE.all().get(7), vm.editedColor(), "edited color is window 2 slot color B2");
            eq(7, vm.highlight().paletteIndex(), "SMALL B2 highlights palette preset B2 index 7");
            eq(22, vm.highlight().highlightedWindows().size(), "SMALL B2 highlights windows of B2 only");
            for (int i = 0; i < tiles.size(); i++) {
                eq((i + 1) % 2 == 0, tiles.get(i).isSelected(),
                        "tile follows B2 RGB highlight, window " + (i + 1));
            }
            eq(savesAfterPrep, h.repo.saves, "small slot window click does not persist");

            ColorPickerViewModel beforeBg = h.controller.viewModel();
            int savesBg = h.repo.saves;
            host.deliverPick(new StandRenderViewState.Pick(0, StandRenderViewState.clickTarget(0, beforeBg)));
            ColorPickerViewModel afterBg = h.controller.viewModel();
            eq(beforeBg.highlight(), afterBg.highlight(), "background click keeps highlight unchanged");
            eq(beforeBg.selectedSmallIndex(), afterBg.selectedSmallIndex(), "background click keeps slot selection");
            eq(beforeBg.editedColor(), afterBg.editedColor(), "background click keeps edited color");
            card.update(afterBg);
            check(tiles.get(1).isSelected() && !tiles.get(0).isSelected(),
                    "background click keeps B2 tile frames");
            eq(savesBg, h.repo.saves, "background click does not persist");

            host.deliverPick(new StandRenderViewState.Pick(46, StandRenderViewState.clickTarget(46, afterBg)));
            vm = h.controller.viewModel();
            card.update(vm);
            check(vm.mainSelected(), "sign click selects MAIN");
            eq(MainColorRole.INFINITY, vm.activeMainRole(), "sign click selects sign role");
            eq(0, vm.highlight().paletteIndex(), "INFINITY color A1 highlights palette preset index 0");
            eq(22, vm.highlight().highlightedWindows().size(), "INFINITY color A1 frames A1 windows only");
            for (int i = 0; i < tiles.size(); i++) {
                eq((i + 1) % 2 == 1, tiles.get(i).isSelected(),
                        "tile follows INFINITY A1 RGB highlight, window " + (i + 1));
            }
            eq(savesBg, h.repo.saves, "sign click does not persist");

            ClickTarget footClick = StandRenderViewState.clickTarget(StandGeometry.ID_FOOT, vm);
            eq(Kind.MAIN, footClick.kind(), "foot click targets MAIN");
            eq(MainColorRole.BACKLIGHT, footClick.role(), "foot click edits BACKLIGHT role");
            ClickTarget body = StandRenderViewState.clickTarget(1, vm);
            eq(Kind.MAIN, body.kind(), "body click targets MAIN");
            eq(MainColorRole.BACKLIGHT, body.role(), "body click edits BACKLIGHT role");
            int savesBody = h.repo.saves;
            host.deliverPick(new StandRenderViewState.Pick(1, body));
            ColorPickerViewModel afterBody = h.controller.viewModel();
            card.update(afterBody);
            check(afterBody.mainSelected(), "body click selects MAIN");
            eq(MainColorRole.BACKLIGHT, afterBody.activeMainRole(), "body click selects BACKLIGHT role");
            check(afterBody.highlight().highlightedWindows().isEmpty(), "BACKLIGHT click clears tile frames");
            for (WindowTile tile : tiles) {
                check(!tile.isSelected(), "no tile highlighted after BACKLIGHT click");
            }
            eq(savesBody, h.repo.saves, "body click does not persist");

            Assignment.Entry dark = Assignment.assign(List.of(AppColor.rgb(30, 30, 30)),
                    AppColor.rgb(30, 30, 30)).get(0);
            WindowTile sample = new WindowTile(dark, false);
            sample.setSize(46, 44);
            check(!sample.isSelected(), "new window tile is not selected");
            BufferedImage idle = render(sample);
            sample.setSelected(true);
            check(sample.isSelected(), "window tile selected flag set");
            BufferedImage lit = render(sample);
            int diff = 0;
            int icePx = 0;
            int lightInner = 0;
            for (int y = 0; y < sample.getHeight(); y++) {
                for (int x = 0; x < sample.getWidth(); x++) {
                    int idlePx = idle.getRGB(x, y);
                    int litPx = lit.getRGB(x, y);
                    if (idlePx != litPx) {
                        diff++;
                    }
                    if (isLightBlueIce(litPx)) {
                        icePx++;
                    }
                    int r = (litPx >> 16) & 0xFF;
                    int g = (litPx >> 8) & 0xFF;
                    int b = litPx & 0xFF;
                    if (r >= 180 && g >= 180 && b >= 180) {
                        lightInner++;
                    }
                }
            }
            check(diff > 5, "selected window tile paints outline: diff=" + diff);
            check(icePx > 10, "selected tile outer outline is ICE: " + icePx);
            check(lightInner > 3, "selected tile has light inner edge: " + lightInner);
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private static <T> void collectComponents(java.awt.Container root, Class<T> type, List<T> out) {
        for (java.awt.Component child : root.getComponents()) {
            if (type.isInstance(child)) {
                out.add(type.cast(child));
            }
            if (child instanceof java.awt.Container nested) {
                collectComponents(nested, type, out);
            }
        }
    }

    private static BufferedImage render(JComponent component) {
        BufferedImage img = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(10, 6, 20));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        component.paint(g);
        g.dispose();
        return img;
    }

    private void testSelectionOutlinePaint() {
        AppColor gray = PALETTE_SERVICE.resolve(90, 90, 90);
        ColorSlot small = ColorSlot.secondary(0, 1, gray, null, null, null, null);
        small.setSize(ColorSlot.SMALL_W, ColorSlot.SMALL_H);
        BufferedImage idleSmall = render(small);
        int bg = idleSmall.getRGB(small.getWidth() / 2, 1) & 0xFFFFFF;
        small.setSelected(true);
        BufferedImage activeSmall = render(small);
        int smallEdge = activeSmall.getRGB(small.getWidth() / 2, 1);
        check((smallEdge & 0xFFFFFF) != bg, "selected secondary ColorSlot must show outline");
        check(isLightBlueIce(smallEdge), "secondary outline must be clean light-blue ICE, got " + hexColor(smallEdge));
        checkNoPink(activeSmall, "secondary outline");
        small.setSelected(false);
        check((render(small).getRGB(small.getWidth() / 2, 1) & 0xFFFFFF) == bg,
                "inactive secondary ColorSlot has no outline");

        ColorSlot roleSlot = ColorSlot.main(MainColorRole.BACKLIGHT, gray, null);
        roleSlot.setSize(ColorSlot.MAIN_W, ColorSlot.MAIN_H);
        eq(64, roleSlot.getPreferredSize().width, "role main slot preferred width 64");
        eq(44, roleSlot.getPreferredSize().height, "role main slot preferred height 44");
        BufferedImage idleRole = render(roleSlot);
        int roleBg = idleRole.getRGB(roleSlot.getWidth() / 2, 1) & 0xFFFFFF;
        roleSlot.setSelected(true);
        BufferedImage activeRole = render(roleSlot);
        int roleEdge = activeRole.getRGB(roleSlot.getWidth() / 2, 1);
        check((roleEdge & 0xFFFFFF) != roleBg, "selected role main ColorSlot must show outline");
        check(isLightBlueIce(roleEdge), "role main outline must be clean light-blue ICE, got " + hexColor(roleEdge));
        checkNoPink(activeRole, "role main outline");
        roleSlot.setSelected(false);
        check((render(roleSlot).getRGB(roleSlot.getWidth() / 2, 1) & 0xFFFFFF) == roleBg,
                "inactive role main ColorSlot has no outline");

        ColorSlot empty = ColorSlot.empty(() -> { }, () -> { }, () -> { });
        empty.setSize(ColorSlot.SMALL_W, ColorSlot.SMALL_H);
        BufferedImage emptyImg = render(empty);
        int center = emptyImg.getRGB(empty.getWidth() / 2, empty.getHeight() / 2);
        int outline = emptyImg.getRGB(empty.getWidth() / 2, 4);
        int darkBg = new Color(10, 6, 20).getRGB();
        check((center & 0xFFFFFF) != (darkBg & 0xFFFFFF), "empty slot paints translucent gray fill over dark bg");
        int cr = (center >> 16) & 0xFF;
        int cg = (center >> 8) & 0xFF;
        int cb = center & 0xFF;
        check(cr >= 25 && cg >= 25 && cb >= 25 && Math.abs(cr - cg) <= 25 && Math.abs(cb - cg) <= 25,
                "empty slot center is translucent gray, got " + hexColor(center));
        int er = (outline >> 16) & 0xFF;
        int eg = (outline >> 8) & 0xFF;
        int eb = outline & 0xFF;
        Color iceToken = UiTheme.ice();
        int bgR = darkBg >> 16 & 0xFF;
        int bgG = darkBg >> 8 & 0xFF;
        int bgB = darkBg & 0xFF;
        boolean towardIce = er - bgR >= (iceToken.getRed() - bgR) / 5
                && eg - bgG >= (iceToken.getGreen() - bgG) / 5
                && eb - bgB >= (iceToken.getBlue() - bgB) / 5;
        check((outline & 0xFFFFFF) != (center & 0xFFFFFF) && towardIce && eb >= er && eb >= eg,
                "empty slot draws visible ICE-token outline, got " + hexColor(outline));
        checkNoPink(emptyImg, "empty slot");
    }

    private void testEmptySlotPendingSplit() {
        int[] select = {0};
        int[] commit = {0};
        int[] cancel = {0};
        ColorSlot empty = ColorSlot.empty(() -> select[0]++, () -> commit[0]++, () -> cancel[0]++);
        empty.setSize(ColorSlot.SMALL_W, ColorSlot.SMALL_H);
        check(!empty.isPending(), "empty slot starts idle");
        check(empty.getColor() == null, "idle empty slot has no color");
        check(empty.isLeftHalf(0) && empty.isLeftHalf(31), "left half is x < width/2");
        check(!empty.isLeftHalf(32) && !empty.isLeftHalf(63), "right half is x >= width/2");

        BufferedImage idleImg = render(empty);
        int idleCenter = idleImg.getRGB(32, 22);
        dispatchClick(empty, 10, 22);
        eq(1, select[0], "idle left click selects NEW (no commit)");
        eq(0, commit[0], "idle click never commits");
        eq(0, cancel[0], "idle click never cancels");

        AppColor pending = PALETTE_SERVICE.all().get(0);
        empty.setPending(true, pending);
        check(empty.isPending(), "empty slot pending after select");
        check(empty.isSelected(), "pending slot is highlighted as selected");
        check(empty.getColor().sameRgb(pending), "pending slot keeps pending color");
        BufferedImage splitImg = render(empty);
        int leftPx = splitImg.getRGB(12, 22) & 0xFFFFFF;
        eq((pending.r << 16) | (pending.g << 8) | pending.b, leftPx,
                "left half filled with pending color");
        int rightPx = splitImg.getRGB(50, 22);
        int rr = (rightPx >> 16) & 0xFF;
        int rg = (rightPx >> 8) & 0xFF;
        int rb = rightPx & 0xFF;
        check(rr < 120 && rg < 120 && rb < 120, "right half is translucent gray, not pending color: " + hexColor(rightPx));
        check(Math.abs(rr - rg) <= 25 && rb - rr <= 50, "right half is neutral gray: " + hexColor(rightPx));
        eq(idleCenter & 0xFFFFFF, rightPx & 0xFFFFFF, "right half stays the same translucent gray as idle");
        int topPixel = splitImg.getRGB(32, 1);
        check(isLightBlueIce(topPixel), "pending split has clean ICE outline, got " + hexColor(topPixel));
        check(countIceAround(splitImg, 32, 22, 44) > 12, "pending split ICE outline spans the slot");
        checkNoPink(splitImg, "pending empty slot");

        dispatchClick(empty, 31, 22);
        eq(1, commit[0], "pending left half commits");
        eq(0, cancel[0], "cancel count unchanged after left click");
        dispatchClick(empty, 32, 22);
        eq(1, cancel[0], "pending right half at x=width/2 cancels");
        eq(1, commit[0], "commit count unchanged after right click");
        dispatchClick(empty, 10, 22);
        eq(2, commit[0], "pending left click after right click commits");
        eq(1, cancel[0], "cancel count unchanged after left click again");
        fireAction(empty, "activate");
        eq(3, commit[0], "Enter/Space on pending commits (not cancel)");
        fireAction(empty, "cancel");
        eq(2, cancel[0], "Esc on pending cancels");

        empty.setPending(false, null);
        check(!empty.isPending() && !empty.isSelected(), "cancel clears pending state and highlight");
        check(empty.getColor() == null, "idle again has no color");
        fireAction(empty, "activate");
        eq(2, select[0], "Enter/Space on idle selects NEW");
        fireAction(empty, "cancel");
        eq(2, cancel[0], "Esc on idle does nothing");
        int afterIdleCenter = render(empty).getRGB(32, 22);
        check((afterIdleCenter & 0xFFFFFF) != ((pending.r << 16) | (pending.g << 8) | pending.b),
                "idle empty slot returns to gray without pending color");
    }

    private void testColorSequenceManyColors() {
        AppColor gray = PALETTE_SERVICE.resolve(90, 90, 90);
        ColorSequence sequence = new ColorSequence();
        List<ColorSlot> secondary = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            secondary.add(ColorSlot.secondary(i, 30, gray, () -> { }, () -> { }, () -> { }, () -> { }));
        }
        int[] sel = {0};
        int[] com = {0};
        int[] can = {0};
        ColorSlot emptySlot = ColorSlot.empty(() -> sel[0]++, () -> com[0]++, () -> can[0]++);
        sequence.setSlots(secondary, emptySlot);
        eq(31, sequence.getSlots().size(), "30 colors + trailing empty slot");
        eq(30, sequence.getSecondarySlots().size(), "30 secondary slots");
        check(sequence.getSlots().get(30) == emptySlot, "empty slot is last sequence element");
        check(sequence.getEmptySlot() == emptySlot, "getEmptySlot returns trailing empty slot");
        check(sequence.getComponent(30) == emptySlot, "empty slot is last child component");

        sequence.setSize(2000, 100);
        sequence.getLayout().layoutContainer(sequence);
        int colsWide = sequence.columnsForWidth(2000);
        eq(29, colsWide, "wide 2000 px fits 29 columns");
        eq(2, (31 + colsWide - 1) / colsWide, "31 slots wrap into 2 rows wide");
        eq((30 % colsWide) * (ColorSlot.SMALL_W + ColorSequence.HGAP), emptySlot.getX(),
                "wide: empty slot at last grid cell x");
        eq((30 / colsWide) * (ColorSlot.SMALL_H + ColorSequence.VGAP), emptySlot.getY(),
                "wide: empty slot at last grid cell y");
        eq(2 * ColorSlot.SMALL_H + ColorSequence.VGAP, sequence.getPreferredSize().height,
                "wide wrap height = 2 rows");
        eq(94, sequence.contentHeightForWidth(2000), "content height wide 94");

        sequence.setSize(240, 100);
        sequence.getLayout().layoutContainer(sequence);
        int colsNarrow = sequence.columnsForWidth(240);
        eq(3, colsNarrow, "narrow 240 px fits 3 columns");
        int rowsNarrow = (31 + colsNarrow - 1) / colsNarrow;
        eq(11, rowsNarrow, "31 slots wrap into 11 rows narrow");
        eq(0, emptySlot.getX(), "narrow: trailing empty slot starts row 11 column 0");
        eq(10 * (ColorSlot.SMALL_H + ColorSequence.VGAP), emptySlot.getY(),
                "narrow: empty slot on last row");
        eq(rowsNarrow * ColorSlot.SMALL_H + (rowsNarrow - 1) * ColorSequence.VGAP,
                sequence.getPreferredSize().height, "narrow wrap height = 11 rows * slot height + gaps");
        eq(544, sequence.getPreferredSize().height, "narrow wrap height 544");
        for (int i = 0; i < 31; i++) {
            ColorSlot s = sequence.getSlots().get(i);
            eq((i % colsNarrow) * (ColorSlot.SMALL_W + ColorSequence.HGAP), s.getX(),
                    "slot " + i + " x in narrow grid");
            eq((i / colsNarrow) * (ColorSlot.SMALL_H + ColorSequence.VGAP), s.getY(),
                    "slot " + i + " y in narrow grid");
            eq(ColorSlot.SMALL_W, s.getWidth(), "slot " + i + " fixed width");
            eq(ColorSlot.SMALL_H, s.getHeight(), "slot " + i + " fixed height");
        }
        check(emptySlot.getY() >= secondary.get(29).getY(), "empty slot is on last row after all colors");

        int[] beforeX = new int[31];
        int[] beforeY = new int[31];
        for (int i = 0; i < 31; i++) {
            ColorSlot s = sequence.getSlots().get(i);
            beforeX[i] = s.getX();
            beforeY[i] = s.getY();
        }
        int prefHBefore = sequence.getPreferredSize().height;
        emptySlot.setPending(true, PALETTE_SERVICE.all().get(0));
        sequence.setSize(240, 100);
        sequence.getLayout().layoutContainer(sequence);
        eq(prefHBefore, sequence.getPreferredSize().height, "pending split keeps wrap height");
        for (int i = 0; i < 31; i++) {
            ColorSlot s = sequence.getSlots().get(i);
            eq(beforeX[i], s.getX(), "pending split keeps slot " + i + " x");
            eq(beforeY[i], s.getY(), "pending split keeps slot " + i + " y");
        }
        check(sequence.getComponent(30) == emptySlot, "pending split keeps empty slot last");
    }

    private static void dispatchClick(JComponent c, int x, int y) {
        dispatchPressRelease(c, x, y, x, y);
    }

    private static void dispatchPressRelease(JComponent c, int pressX, int pressY, int releaseX, int releaseY) {
        long when = System.currentTimeMillis();
        MouseEvent press = new MouseEvent(c, MouseEvent.MOUSE_PRESSED, when,
                MouseEvent.BUTTON1_DOWN_MASK, pressX, pressY, 1, false, MouseEvent.BUTTON1);
        c.dispatchEvent(press);
        MouseEvent release = new MouseEvent(c, MouseEvent.MOUSE_RELEASED, when,
                0, releaseX, releaseY, 1, false, MouseEvent.BUTTON1);
        c.dispatchEvent(release);
    }

    private static MouseEvent mouseEvent(JComponent c, int id, int x, int y, int button, int modifiers) {
        return new MouseEvent(c, id, System.currentTimeMillis(), modifiers, x, y, 1, false, button);
    }

    private static void fireAction(JComponent c, String key) {
        javax.swing.Action action = c.getActionMap().get(key);
        check(action != null, "action '" + key + "' installed on ColorSlot");
        action.actionPerformed(new ActionEvent(c, ActionEvent.ACTION_PERFORMED, key));
    }

    private static boolean isLightBlueIce(int argb) {
        Color ice = UiTheme.ice();
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        int dr = Math.abs(r - ice.getRed());
        int dg = Math.abs(g - ice.getGreen());
        int db = Math.abs(b - ice.getBlue());
        return b >= 120 && b >= r - 15 && b >= g - 15 && dr <= 150 && dg <= 150 && db <= 150 && r >= 60;
    }

    private static String hexColor(int argb) {
        return String.format("#%06X", argb & 0xFFFFFF);
    }

    private static void checkNoPink(BufferedImage img, String what) {
        int w = img.getWidth();
        int h = img.getHeight();
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                int p = img.getRGB(x, y);
                int r = (p >> 16) & 0xFF;
                int g = (p >> 8) & 0xFF;
                int b = p & 0xFF;
                boolean pink = r > 200 && g < 150 && b > 90 && (r - g) > 100;
                check(!pink, "pink glow pixel in " + what + " at " + x + "," + y + " = " + hexColor(p));
            }
        }
    }

    private void testColorPickerContract() {
        ColorPickerPanel panel = new ColorPickerPanel(PALETTE_SERVICE.resolve(0, 240, 255));
        check(panel instanceof ColorPicker, "ColorPickerPanel implements ColorPicker");
        check(panel.component() == panel, "color picker component is the panel itself");
        eq(230, panel.getPreferredSize().width, "compact preferred width 230");
        eq(166, panel.getPreferredSize().height, "compact preferred height 166");
        eq(230, panel.getMinimumSize().width, "minimum width equals compact 230");
        eq(166, panel.getMinimumSize().height, "minimum height equals compact 166");
        eq(Integer.MAX_VALUE, panel.getMaximumSize().width, "panel may stretch horizontally");
        eq(166, panel.getMaximumSize().height, "panel height stays constant 166");
        eq(200, ColorPickerPanel.SV_PREF_W, "SV canvas preferred width 200");
        eq(150, ColorPickerPanel.SV_PREF_H, "SV canvas preferred height 150");
        eq(200, panel.getComponent(0).getMinimumSize().width, "SV canvas minimum width 200");
        eq(150, panel.getComponent(0).getMinimumSize().height, "SV canvas minimum height 150");
        eq(22, ColorPickerPanel.HUE_PREF_W, "hue bar width 22");
        eq(22, panel.getComponent(1).getPreferredSize().width, "hue bar stays 22 wide");
        eq(230, ColorPickerPanel.PREFIX_W, "picker width = SV + gap + hue");
        eq(166, ColorPickerPanel.PREFIX_H, "picker height matches SV canvas");

        int[] events = {0};
        panel.setOnColorChanged((c, hsv) -> events[0]++);
        panel.showColor(new HsvColor(210f, 0.6f, 0.8f));
        eq(0, events[0], "showColor must not emit change event");
        check(Math.abs(panel.selectedHsv().hue() - 210f) < 1e-3f, "showColor updates hue");
        check(Math.abs(panel.selectedHsv().saturation() - 0.6f) < 1e-3f, "showColor updates saturation");
        check(Math.abs(panel.selectedHsv().value() - 0.8f) < 1e-3f, "showColor updates value");
        int[] rgb = HsvColor.hsvToRgb(210f, 0.6f, 0.8f);
        eq(AppColor.rgb(rgb[0], rgb[1], rgb[2]), panel.selectedColor(), "showColor updates selected color");
        panel.showColor(new HsvColor(210f, 0f, 0.5f));
        eq(0, events[0], "showColor gray also emits nothing");
        check(Math.abs(panel.selectedHsv().hue() - 210f) < 1e-3f, "gray keeps hue from showColor");
        eq(0f, panel.selectedHsv().saturation(), "gray saturation 0");
        eq(0.5f, panel.selectedHsv().value(), "gray value 0.5");
    }

    private void testHexagonalPickerPaint() {
        HexagonalColorPicker hex = new HexagonalColorPicker();
        check(hex instanceof ColorPicker, "HexagonalColorPicker implements ColorPicker");
        check(hex.component() == hex, "hex picker component is itself");
        eq(300, hex.getPreferredSize().width, "hex picker preferred width 300");
        eq(204, hex.getPreferredSize().height, "hex picker preferred height 204");
        eq(300, hex.getMinimumSize().width, "hex picker constant width 300");
        eq(204, hex.getMinimumSize().height, "hex picker constant height 204");
        eq(300, hex.getMaximumSize().width, "hex picker maximum width 300");
        eq(204, hex.getMaximumSize().height, "hex picker maximum height 204");
        eq(61, hex.colorCellCount(), "honeycomb has 9 rows 5..9..5 = 61 cells");
        eq(24, hex.hueCellCount(), "hue strip has 24 hexagonal cells");
        eq(6, hex.grayCellCount(), "gray row has 6 hexagonal cells");
        eq(0f, hex.hueAtCell(0), "first hue cell 0");
        eq(345f, hex.hueAtCell(23), "last hue cell 345");
        eq(15f, hex.hueAtCell(1) - hex.hueAtCell(0), "hue step 15");
        check(hex.grayValueAtCell(0) > 0f && hex.grayValueAtCell(5) <= 1f, "gray values within range");
        check(hex.grayValueAtCell(5) - hex.grayValueAtCell(0) > 0.7f, "gray row spans dark to light");

        int[] events = {0};
        hex.setOnColorChanged((c, hsv) -> events[0]++);
        hex.showColor(new HsvColor(210f, 0.6f, 0.8f));
        eq(0, events[0], "hex showColor emits no event");
        check(Math.abs(hex.selectedHsv().hue() - 210f) < 1e-3f, "hex showColor hue");
        check(Math.abs(hex.selectedHsv().saturation() - 0.6f) < 1e-3f, "hex showColor saturation");
        check(Math.abs(hex.selectedHsv().value() - 0.8f) < 1e-3f, "hex showColor value");
        int[] rgb = HsvColor.hsvToRgb(210f, 0.6f, 0.8f);
        check(hex.selectedColor().sameRgb(AppColor.rgb(rgb[0], rgb[1], rgb[2])), "hex showColor selected rgb");
        hex.showColor(new HsvColor(210f, 0f, 0.42f));
        eq(0, events[0], "hex showColor gray emits no event");
        eq(210f, hex.selectedHsv().hue(), "hex gray keeps hue");
        eq(0f, hex.selectedHsv().saturation(), "hex gray saturation 0");

        hex.setSize(HexagonalColorPicker.PREF_W, HexagonalColorPicker.PREF_H);
        hex.showColor(new HsvColor(210f, 0.6f, 0.8f));
        BufferedImage img = render(hex);
        int[] samples = {0, 10, 30, 45, 60};
        List<Integer> seen = new ArrayList<>();
        for (int idx : samples) {
            Point p = hex.colorCellCenter(idx);
            AppColor expected = hex.colorAtCell(idx, 210f);
            int px = img.getRGB(p.x, p.y) & 0xFFFFFF;
            eq((expected.r << 16) | (expected.g << 8) | expected.b, px,
                    "honeycomb cell " + idx + " filled with HSL(hue,cellS,cellL)");
            if (!seen.contains(px)) {
                seen.add(px);
            }
        }
        check(seen.size() >= 3, "honeycomb cells use different saturation/lightness, got " + seen.size());
        int[] hueIdx = {0, 6, 12, 18};
        for (int i : hueIdx) {
            Point p = hex.hueCellCenter(i);
            int[] expected = HslColor.hslToRgb(hex.hueAtCell(i), 1f, 0.5f);
            int px = img.getRGB(p.x, p.y) & 0xFFFFFF;
            eq(((expected[0] << 16) | (expected[1] << 8) | expected[2]), px, "hue cell " + i + " paint");
        }
        for (int i : new int[]{0, 3, 5}) {
            Point p = hex.grayCellCenter(i);
            int[] expected = HslColor.hslToRgb(210f, 0f, hex.grayValueAtCell(i));
            int px = img.getRGB(p.x, p.y) & 0xFFFFFF;
            eq(((expected[0] << 16) | (expected[1] << 8) | expected[2]), px, "gray cell " + i + " paint");
        }
        Point preview = hex.previewCenter();
        int previewPx = img.getRGB(preview.x, preview.y) & 0xFFFFFF;
        eq((rgb[0] << 16) | (rgb[1] << 8) | rgb[2], previewPx, "preview hex shows current color");
        check(countIceAround(img, preview.x, preview.y, hex.previewRadius() + 3) > 3,
                "preview hex has ICE outline");
        Point hueMarker = hex.hueCellCenter(14);
        check(countIceAround(img, hueMarker.x, hueMarker.y, 12) > 3,
                "nearest hue cell (210 deg) marked with ICE outline");
        hex.showColor(new HsvColor(210f, 0f, 0.42f));
        BufferedImage grayImg = render(hex);
        Point grayMarker = hex.grayCellCenter(2);
        check(countIceAround(grayImg, grayMarker.x, grayMarker.y, 12) > 3,
                "gray color marks nearest gray cell with ICE outline");
        check(countIceAround(grayImg, hueMarker.x, hueMarker.y, 12) > 3, "gray color keeps hue marker");
    }

    private void testHexagonalPickerInteraction() {
        HexagonalColorPicker hex = new HexagonalColorPicker();
        hex.setSize(HexagonalColorPicker.PREF_W, HexagonalColorPicker.PREF_H);
        int[] events = {0};
        AppColor[] lastColor = {null};
        HsvColor[] lastHsv = {null};
        hex.setOnColorChanged((c, hsv) -> {
            events[0]++;
            lastColor[0] = c;
            lastHsv[0] = hsv;
        });
        hex.showColor(new HsvColor(210f, 0.6f, 0.8f));
        Point p30 = hex.colorCellCenter(30);
        dispatchPress(hex, p30.x, p30.y);
        eq(1, events[0], "click on honeycomb cell emits once");
        AppColor expected30 = hex.colorAtCell(30, 210f);
        check(lastColor[0].sameRgb(expected30), "clicked honeycomb cell emits its HSL(hue,cell) color");
        check(Math.abs(lastHsv[0].hue() - 210f) < 0.5f, "honeycomb click keeps current hue 210");
        int[] lastRgb = lastHsv[0].toRgb();
        check(Math.abs(lastRgb[0] - expected30.r) <= 1 && Math.abs(lastRgb[1] - expected30.g) <= 1
                && Math.abs(lastRgb[2] - expected30.b) <= 1, "HSV of honeycomb cell matches RGB");
        check(hex.selectedColor().sameRgb(expected30), "selected color reflects clicked cell");
        check(Math.abs(hex.selectedHsv().saturation() - lastHsv[0].saturation()) < 1e-3f, "selected hsv sat after click");

        hex.showColor(new HsvColor(210f, 0.6f, 0.8f));
        Point hue30 = hex.hueCellCenter(2);
        dispatchPress(hex, hue30.x, hue30.y);
        eq(2, events[0], "hue cell click emits");
        check(Math.abs(lastHsv[0].hue() - 30f) < 1e-3f, "hue cell 2 sets hue 30");
        check(Math.abs(lastHsv[0].saturation() - 0.6f) < 1e-3f, "hue click keeps saturation");
        check(Math.abs(lastHsv[0].value() - 0.8f) < 1e-3f, "hue click keeps value");
        int[] expectHue = HsvColor.hsvToRgb(30f, 0.6f, 0.8f);
        check(lastColor[0].sameRgb(AppColor.rgb(expectHue[0], expectHue[1], expectHue[2])),
                "hue cell click recolors RGB keeping S/V");

        hex.showColor(new HsvColor(210f, 0f, 0.5f));
        Point hue60 = hex.hueCellCenter(4);
        dispatchPress(hex, hue60.x, hue60.y);
        eq(3, events[0], "hue click on gray emits");
        check(Math.abs(lastHsv[0].hue() - 60f) < 1e-3f, "gray hue click stores new hue 60");
        eq(0f, lastHsv[0].saturation(), "gray hue click keeps saturation 0");
        eq(0.5f, lastHsv[0].value(), "gray hue click keeps value 0.5");
        check(lastColor[0].sameRgb(AppColor.rgb(128, 128, 128)), "gray hue click keeps gray RGB");
        check(Math.abs(hex.selectedHsv().hue() - 60f) < 1e-3f, "gray hue retained in picker");

        hex.showColor(new HsvColor(210f, 0.6f, 0.8f));
        Point gray3 = hex.grayCellCenter(3);
        dispatchPress(hex, gray3.x, gray3.y);
        eq(4, events[0], "gray cell click emits");
        check(Math.abs(lastHsv[0].hue() - 210f) < 1e-3f, "gray click keeps hue 210");
        eq(0f, lastHsv[0].saturation(), "gray click sets saturation 0");
        float gv = hex.grayValueAtCell(3);
        check(Math.abs(lastHsv[0].value() - gv) < 1e-4f, "gray click value matches gray cell");
        int g8 = Math.round(gv * 255f);
        check(lastColor[0].sameRgb(AppColor.rgb(g8, g8, g8)), "gray click RGB is neutral gray");

        hex.showColor(new HsvColor(210f, 0.6f, 0.8f));
        Point a = hex.colorCellCenter(10);
        Point b = hex.colorCellCenter(20);
        dispatchPress(hex, a.x, a.y);
        eq(5, events[0], "drag press emits first cell");
        AppColor colorA = hex.colorAtCell(10, 210f);
        check(lastColor[0].sameRgb(colorA), "press cell 10 color");
        dispatchDrag(hex, b.x, b.y);
        eq(6, events[0], "drag to other cell emits second color");
        AppColor colorB = hex.colorAtCell(20, 210f);
        check(lastColor[0].sameRgb(colorB), "drag cell 20 color");
        check(!colorA.sameRgb(colorB), "dragged cells differ");
        dispatchDrag(hex, b.x + 1, b.y);
        eq(6, events[0], "drag inside same cell does not re-emit");
    }

    private void testThemeControllerCliAndPoster() throws Exception {
        ThemeModel wb = loadThemeResource("wildberries");
        ThemeModel dark = loadThemeResource("dark");
        ThemeModel badRender = modelWith(wb, "badrender", "Bad Render", Map.of("MacStudio.render.envHigh", "0.1,NaN,0.2"));
        ThemeModel badUi = modelWithout(wb, "badui", "Bad UI", "MacStudio.pinkColor");
        ThemeModel badUiValue = modelWith(wb, "badcolorvalue", "Bad Color Value",
                Map.of("MacStudio.pinkColor", "#ZZZZZZ"));
        List<String> listenerLog = new ArrayList<>();
        try {
            FakeRepo repo = new FakeRepo();
            ThemeController controller = new ThemeController(() -> new ThemeCatalogModel(List.of(wb, dark), List.of()),
                    repo);
            controller.addListener(m -> listenerLog.add(m == null ? "<null>" : m.id()));
            eq(List.of("wildberries", "dark"), controller.themes().stream().map(ThemeModel::id).toList(),
                    "controller exposes catalog themes");
            ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
            ByteArrayOutputStream errBuf = new ByteArrayOutputStream();
            PrintStream oldOut = System.out;
            PrintStream oldErr = System.err;
            System.setOut(new PrintStream(outBuf, true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(errBuf, true, StandardCharsets.UTF_8));
            try {
                controller.applyStartup(null);
                check(controller.currentTheme() != null && controller.currentTheme().id().equals("wildberries"),
                        "no flag/no prefs -> wildberries");
                eq(SceneTheme.defaults(), controller.currentSceneTheme(), "startup WB scene theme");
                eq(0, repo.saves, "default WB not saved");
                check(listenerLog.isEmpty(), "listeners not notified on startup");
                check(controller.warnings().isEmpty(), "clean startup has no warnings");
                eqColor(0xE313BF, UiTheme.pink(), "WB UI applied at startup");

                repo.stored = Optional.of("dark");
                repo.saves = 0;
                repo.loads = 0;
                ThemeController savedController = new ThemeController(
                        () -> new ThemeCatalogModel(List.of(wb, dark), List.of()), repo);
                savedController.applyStartup(null);
                check(savedController.currentTheme().id().equals("dark"), "saved Preferences dark starts dark");
                eq(SceneTheme.parse(dark), savedController.currentSceneTheme(), "saved dark scene theme");
                eq(0, repo.saves, "saved theme startup does not rewrite Preferences");
                check(repo.loads > 0, "saved theme startup reads Preferences");
                eqColor(0xF8268E, UiTheme.pink(), "dark UI applied from Preferences");

                repo.stored = Optional.of("dark");
                repo.saves = 0;
                ThemeController cliController = new ThemeController(
                        () -> new ThemeCatalogModel(List.of(wb, dark), List.of()), repo);
                cliController.applyStartup("wildberries");
                check(cliController.currentTheme().id().equals("wildberries"), "CLI theme beats saved dark");
                eq(1, repo.saves, "successful explicit CLI theme saved");
                eq(Optional.of("wildberries"), repo.stored, "CLI choice persisted");

                repo.stored = Optional.of("dark");
                repo.saves = 0;
                repo.loads = 0;
                ThemeController invalidCli = new ThemeController(
                        () -> new ThemeCatalogModel(List.of(wb, dark), List.of()), repo);
                invalidCli.applyStartup("nope");
                check(invalidCli.currentTheme().id().equals("wildberries"), "unknown CLI id falls back to wildberries");
                eq(0, repo.saves, "failed explicit CLI id does not save");
                eq(Optional.of("dark"), repo.stored, "failed explicit CLI id keeps saved Preferences");
                check(invalidCli.warnings().stream().anyMatch(w -> w.contains("nope")),
                        "unknown CLI id produces warning");
                eq(0, repo.loads, "invalid explicit CLI id does not read Preferences");

                repo.stored = Optional.of("dark");
                repo.saves = 0;
                ThemeController brokenRenderCli = new ThemeController(
                        () -> new ThemeCatalogModel(List.of(wb, dark, badRender), List.of()), repo);
                brokenRenderCli.applyStartup("badrender");
                check(brokenRenderCli.currentTheme().id().equals("wildberries"),
                        "broken render token fallback to wildberries");
                check(brokenRenderCli.warnings().stream().anyMatch(w -> w.contains("badrender")),
                        "broken render token warning");
                eq(0, repo.saves, "broken render theme not saved");
                eq(Optional.of("dark"), repo.stored, "broken render keeps saved Preferences");

                repo.stored = Optional.of("dark");
                repo.saves = 0;
                ThemeController brokenUiCli = new ThemeController(
                        () -> new ThemeCatalogModel(List.of(wb, dark, badUi), List.of()), repo);
                brokenUiCli.applyStartup("badui");
                check(brokenUiCli.currentTheme().id().equals("wildberries"),
                        "missing MacStudio color fallback to wildberries");
                check(brokenUiCli.warnings().stream().anyMatch(w -> w.contains("badui")),
                        "missing color warning");
                eq(0, repo.saves, "broken UI theme not saved");
                eq(Optional.of("dark"), repo.stored, "broken UI keeps saved Preferences");
                eqColor(0xE313BF, UiTheme.pink(), "WB UI active after broken UI refusal");

                FakeRepo noPrefsRepo = new FakeRepo();
                ThemeController noWbController = new ThemeController(
                        () -> new ThemeCatalogModel(List.of(dark), List.of()), noPrefsRepo);
                noWbController.applyStartup(null);
                check(noWbController.currentTheme().id().equals("dark"),
                        "catalog without wildberries picks first valid theme");
                eq(0, noPrefsRepo.saves, "first-valid fallback does not save");

                ThemeController fallbackOnly = new ThemeController(
                        () -> new ThemeCatalogModel(List.of(badRender, badUi), List.of()), new FakeRepo());
                fallbackOnly.applyStartup(null);
                check(fallbackOnly.currentTheme() == null, "no valid themes -> builtin fallback without model");
                eq(SceneTheme.defaults(), fallbackOnly.currentSceneTheme(), "fallback uses WB scene defaults");
                eqColor(0xE313BF, UiTheme.pink(), "fallback applies WB UI tokens");
                check(!fallbackOnly.warnings().isEmpty(), "fallback chain reports warnings");

                FakeRepo switchRepo = new FakeRepo();
                ThemeController switchController = new ThemeController(
                        () -> new ThemeCatalogModel(List.of(wb, dark, badRender, badUi), List.of()), switchRepo);
                switchController.addListener(m -> listenerLog.add(m == null ? "<null>" : m.id()));
                switchController.applyStartup(null);
                listenerLog.clear();
                check(switchController.switchTheme("dark"), "runtime switch to dark succeeds");
                check(switchController.currentTheme().id().equals("dark"), "current theme dark after switch");
                eq(SceneTheme.parse(dark), switchController.currentSceneTheme(), "scene theme dark after switch");
                eq(1, switchRepo.saves, "successful runtime switch saved");
                eq(Optional.of("dark"), switchRepo.stored, "runtime switch persisted");
                eq(List.of("dark"), listenerLog, "successful switch notifies listener once");
                eqColor(0xF8268E, UiTheme.pink(), "dark UI token after switch");

                int savesAfterDark = switchRepo.saves;
                listenerLog.clear();
                check(!switchController.switchTheme("missing"), "unknown runtime switch returns false");
                check(switchController.currentTheme().id().equals("dark"), "unknown switch keeps current theme");
                eq(SceneTheme.parse(dark), switchController.currentSceneTheme(), "unknown switch keeps scene theme");
                eq(savesAfterDark, switchRepo.saves, "unknown switch keeps Preferences");
                eqColor(0xF8268E, UiTheme.pink(), "unknown switch keeps dark LAF");
                check(listenerLog.isEmpty(), "unknown switch does not notify listeners");

                check(!switchController.switchTheme("badrender"), "broken render runtime switch returns false");
                check(switchController.currentTheme().id().equals("dark"), "broken render keeps current theme");
                eq(savesAfterDark, switchRepo.saves, "broken render keeps Preferences");
                eqColor(0xF8268E, UiTheme.pink(), "broken render keeps dark LAF");
                check(listenerLog.isEmpty(), "broken render does not notify listeners");

                check(!switchController.switchTheme("badui"), "broken UI runtime switch returns false");
                check(switchController.currentTheme().id().equals("dark"), "broken UI keeps current theme");
                eq(SceneTheme.parse(dark), switchController.currentSceneTheme(), "broken UI keeps scene theme");
                eq(savesAfterDark, switchRepo.saves, "broken UI keeps Preferences");
                eqColor(0xF8268E, UiTheme.pink(), "broken UI restores dark LAF tokens");
                eq(List.of("dark"), listenerLog, "broken UI notifies listeners to rebuild tree");

                FakeRepo valueRepo = new FakeRepo();
                valueRepo.stored = Optional.of("dark");
                ThemeController valueController = new ThemeController(
                        () -> new ThemeCatalogModel(List.of(wb, dark, badUiValue), List.of()), valueRepo);
                valueController.applyStartup(null);
                valueController.addListener(m -> listenerLog.add(m == null ? "<null>" : m.id()));
                listenerLog.clear();
                int savesBeforeValue = valueRepo.saves;
                check(!valueController.switchTheme("badcolorvalue"), "invalid UI color value switch returns false");
                check(valueController.currentTheme().id().equals("dark"),
                        "invalid UI color value keeps current theme");
                eq(SceneTheme.parse(dark), valueController.currentSceneTheme(),
                        "invalid UI color value keeps scene theme");
                eq(savesBeforeValue, valueRepo.saves, "invalid UI color value keeps Preferences");
                eqColor(0xF8268E, UiTheme.pink(), "invalid UI color value restores dark LAF token");
                check(valueController.warnings().stream().anyMatch(w -> w.contains("MacStudio.pinkColor")),
                        "invalid UI color value warning names token: " + valueController.warnings());
                eq(List.of("dark"), listenerLog, "invalid UI color value notifies listeners to rebuild tree");

                check(!switchController.switchTheme("  "), "blank runtime switch returns false");
                check(switchController.currentTheme().id().equals("dark"), "blank switch keeps current theme");

                FakeRepo posterRepo = new FakeRepo();
                posterRepo.stored = Optional.of("dark");
                ThemeController posterController = new ThemeController(
                        () -> new ThemeCatalogModel(List.of(wb, dark, badRender), List.of()), posterRepo);
                eq(SceneTheme.defaults(), posterController.resolvePosterTheme(null),
                        "poster without flag uses WB and ignores Preferences");
                eq(0, posterRepo.loads, "poster does not read Preferences");
                eq(SceneTheme.parse(dark), posterController.resolvePosterTheme("dark"),
                        "poster --theme dark gives dark scene");
                eq(SceneTheme.defaults(), posterController.resolvePosterTheme("wildberries"),
                        "poster --theme wildberries gives WB scene");
                eq(0, posterRepo.loads, "poster still does not touch Preferences");
                check(posterController.warnings().isEmpty(), "valid poster themes have no warnings");
                eq(SceneTheme.defaults(), posterController.resolvePosterTheme("badrender"),
                        "poster broken render token falls back to WB");
                check(posterController.warnings().stream().anyMatch(w -> w.contains("badrender")),
                        "poster broken render warning returned");
                eq(SceneTheme.defaults(), posterController.resolvePosterTheme("missing"),
                        "poster unknown id falls back to WB");
                check(posterController.warnings().stream().anyMatch(w -> w.contains("missing")),
                        "poster unknown id warning returned");
                ThemeController posterNoWb = new ThemeController(
                        () -> new ThemeCatalogModel(List.of(badRender), List.of()), new FakeRepo());
                eq(SceneTheme.defaults(), posterNoWb.resolvePosterTheme("badrender"),
                        "poster without valid WB falls back to defaults");

                check(outBuf.size() == 0, "ThemeController wrote nothing to stdout: " + outBuf);
            } finally {
                System.setOut(oldOut);
                System.setErr(oldErr);
            }
            check(errBuf.size() == 0, "ThemeController wrote nothing to stderr: " + errBuf);

            CliOptions themeSpace = CliOptions.parse(new String[] {"--theme", "dark", "--out", "/tmp/x.json"});
            check(!themeSpace.hasErrors(), "CLI --theme dark parses without errors");
            eq("dark", themeSpace.themeArg(), "CLI --theme space form id");
            eq("/tmp/x.json", themeSpace.outArg(), "CLI --theme preserves following options");
            CliOptions themeEq = CliOptions.parse(new String[] {"--theme=wildberries"});
            check(!themeEq.hasErrors(), "CLI --theme=wildberries parses");
            eq("wildberries", themeEq.themeArg(), "CLI --theme= form id");
            CliOptions noValue = CliOptions.parse(new String[] {"--theme"});
            check(noValue.hasErrors(), "CLI --theme without value is an error");
            CliOptions emptyEq = CliOptions.parse(new String[] {"--theme="});
            check(emptyEq.hasErrors(), "CLI --theme= empty id is an error");
            CliOptions emptyValue = CliOptions.parse(new String[] {"--theme", ""});
            check(emptyValue.hasErrors(), "CLI --theme empty value is an error");
            CliOptions flagAsValue = CliOptions.parse(new String[] {"--theme", "--out", "x.json"});
            check(flagAsValue.hasErrors(), "CLI --theme followed by flag is an error");
            ByteArrayOutputStream usage = new ByteArrayOutputStream();
            ru.macstudio.colorpicker.app.CliRunner.printUsage(new PrintStream(usage, true, StandardCharsets.UTF_8));
            check(usage.toString(StandardCharsets.UTF_8).contains("--theme"),
                    "CLI help documents --theme");
        } finally {
            UiTheme.apply(wb);
        }
    }

    private static final class ThemeProbe extends JComponent implements ThemeAware {
        int calls;

        @Override
        public void applyTheme() {
            calls++;
        }
    }

    private static ThemeModel syntheticTheme(ThemeModel base, String id, String name) {
        Map<String, String> synMap = new LinkedHashMap<>(base.properties());
        synMap.put("@bgDeep", "#102030");
        synMap.put("@bg", "#204060");
        synMap.put("@surface", "darken(@bg, 10%)");
        synMap.put("@surfaceRaised", "lighten(@bgDeep, 20%)");
        synMap.put("@surfaceHover", "#305070");
        synMap.put("@fieldBg", "#0A0B0C");
        synMap.put("@border", "#334455");
        synMap.put("@borderLight", "#445566");
        synMap.put("@text", "#AABBCC");
        synMap.put("@textSoft", "#BBCBDD");
        synMap.put("@textMuted", "#112233");
        synMap.put("@pink", "#123456");
        synMap.put("@coral", "#FFAA11");
        synMap.put("@cyan", "#ABCDEF");
        synMap.put("@ice", "#778899");
        synMap.put("@purple", "#654321");
        synMap.put("@purpleDark", "#221100");
        synMap.put("@graphite", "#555555");
        synMap.put("@channelRed", "#AA0000");
        synMap.put("@channelGreen", "#00AA00");
        synMap.put("@channelBlue", "#0000AA");
        synMap.put("@lavender", "#987654");
        synMap.put("@cardTop", "#223344");
        synMap.put("@slotNeutral", "#445566");
        synMap.put("@onColorDark", "#010101");
        synMap.put("@onColorLight", "#FAFAFA");
        synMap.put("@onAccent", "#010203");
        synMap.put("MacStudio.iconResource", "/assets/no_such_icon_resource.png");
        return new ThemeModel(id, name, synMap);
    }

    private void testThemeRefreshRuntimeAndIcon() throws IOException {
        ThemeModel wb = loadThemeResource("wildberries");
        ThemeModel dark = loadThemeResource("dark");
        ThemeModel synthetic = syntheticTheme(wb, "synthetic-refresh", "Synthetic Refresh");
        Harness h = fresh();
        try {
            UiTheme.apply(wb);
            JPanel root = new JPanel();
            root.setLayout(null);
            root.setSize(1200, 700);
            HeaderPanel header = new HeaderPanel();
            header.setSize(810, 78);
            CardPanel card = new CardPanel(new BorderLayout());
            card.setSize(300, 120);
            AccentButton accent = new AccentButton("Кнопка", UiTheme::purple, UiTheme::pink);
            accent.setSize(220, 40);
            RoundButton round = new RoundButton("Очистить список", UiTheme::coral, true);
            round.setSize(140, 28);
            PillLabel pill = new PillLabel("Цикл: 3 цвета", UiTheme::cyan, UiTheme::ice);
            pill.setSize(pill.getPreferredSize());
            ColorSlot slot = ColorSlot.empty(() -> { }, () -> { }, () -> { });
            slot.setSize(ColorSlot.SMALL_W, ColorSlot.SMALL_H);
            StatusBarPanel status = new StatusBarPanel();
            status.setSize(600, 30);
            status.showStatus(StatusMessage.ok("Проверка темы"));
            ColorPickerController c = h.controller;
            c.onPickerColorChanged(AppColor.rgb(241, 17, 191), 321f, 93f, 95f);
            c.onAddCurrentClicked();
            AssignmentCard assignment = new AssignmentCard(c.viewModel());
            int ah = assignment.preferredHeightForWidth(792);
            assignment.setSize(792, ah);
            BrandMark mark = new BrandMark();
            mark.setSize(46, 46);
            ThemeProbe probe = new ThemeProbe();
            probe.setSize(10, 10);
            JPanel nested = new JPanel();
            nested.setLayout(null);
            nested.setSize(20, 20);
            nested.add(probe);
            root.add(header);
            root.add(card);
            root.add(accent);
            root.add(round);
            root.add(pill);
            root.add(slot);
            root.add(status);
            root.add(assignment);
            root.add(mark);
            root.add(nested);
            layoutTree(root);

            ThemeRefresh.apply(null);
            ThemeRefresh.apply(root);
            eq(1, probe.calls, "ThemeRefresh walks nested containers once");
            check(ThemeAware.class.isInstance(pill), "PillLabel participates in ThemeRefresh");
            check(ThemeAware.class.isInstance(accent) && ThemeAware.class.isInstance(round),
                    "buttons participate in ThemeRefresh");
            BufferedImage headerWb = render(header);
            BufferedImage cardWb = render(card);
            BufferedImage accentWb = render(accent);
            BufferedImage roundWb = render(round);
            BufferedImage pillWb = render(pill);
            BufferedImage slotWb = render(slot);
            BufferedImage assignmentWb = render(assignment);
            BufferedImage markWb = render(mark);
            BufferedImage iconWb = AppIconFactory.createAppIcon(64);
            check(labelContains(header, "#E313BF"), "HeaderPanel HTML uses WB pink hex");
            check(slot.getToolTipText() != null && slot.getToolTipText().contains("#A98EC4"),
                    "ColorSlot tooltip uses WB textMuted hex");
            eqColor(rgbInt(UiTheme.cyan()), status.getComponent(0).getForeground(),
                    "status OK color WB cyan before refresh");

            UiTheme.apply(synthetic);
            ThemeRefresh.apply(root);
            eq(2, probe.calls, "second ThemeRefresh visits nested ThemeAware again");
            check(labelContains(header, "#123456"), "HeaderPanel HTML updated to synthetic pink hex after ThemeRefresh");
            check(slot.getToolTipText() != null && slot.getToolTipText().contains("#112233"),
                    "ColorSlot tooltip updated to synthetic textMuted hex after ThemeRefresh");
            eqColor(0x010203, accent.getForeground(), "AccentButton cached foreground follows onAccent token");
            eqColor(0xBBCBDD, round.getForeground(), "RoundButton cached foreground follows textSoft token");
            eqColor(rgbInt(UiTheme.cyan()), status.getComponent(0).getForeground(),
                    "status OK color follows synthetic cyan after ThemeRefresh");
            BufferedImage headerSyn = render(header);
            BufferedImage cardSyn = render(card);
            BufferedImage accentSyn = render(accent);
            BufferedImage roundSyn = render(round);
            BufferedImage pillSyn = render(pill);
            BufferedImage slotSyn = render(slot);
            BufferedImage assignmentSyn = render(assignment);
            BufferedImage markSyn = render(mark);
            check(pixelDiff(headerSyn, headerWb) > 50, "ThemeRefresh changes HeaderPanel pixels");
            check(pixelDiff(cardSyn, cardWb) > 50, "ThemeRefresh changes CardPanel pixels");
            check(pixelDiff(accentSyn, accentWb) > 30, "ThemeRefresh changes AccentButton pixels");
            check(pixelDiff(roundSyn, roundWb) > 20, "ThemeRefresh changes RoundButton pixels");
            check(pixelDiff(pillSyn, pillWb) > 10, "ThemeRefresh changes PillLabel pixels");
            check(pixelDiff(slotSyn, slotWb) > 10, "ThemeRefresh changes ColorSlot pixels");
            check(pixelDiff(assignmentSyn, assignmentWb) > 50, "ThemeRefresh changes AssignmentCard pixels");
            check(pixelDiff(markSyn, markWb) > 10, "ThemeRefresh regenerates BrandMark icon cache");

            UiTheme.apply(dark);
            BufferedImage iconDark = AppIconFactory.createAppIcon(64);
            eq(0, pixelDiff(iconWb, iconDark), "WB and dark theme icons are the same side-view icon");
            check(pixelDiff(iconWb, AppIconFactory.createMasterIcon(64)) == 0,
                    "theme icon matches side-view master");
            ThemeRefresh.apply(root);
            BufferedImage markDark = render(mark);
            eq(0, pixelDiff(markDark, markWb), "BrandMark keeps side-view icon after dark theme refresh");
            eq("/assets/app_icon.png", UiTheme.iconResource(), "dark iconResource");
            BufferedImage markAlpha = renderTransparent(mark);
            eq(46, mark.getPreferredSize().width, "BrandMark preferred size 46");
            eq(0, alphaAt(markAlpha, 0, 0), "BrandMark rounded tile corner transparent");
            check(cyanPixelCount(markAlpha) > 80,
                    "BrandMark paints side-view icon cyan glow/infinity: " + cyanPixelCount(markAlpha));
            check(labelContains(header, "MAC STUDIO") && labelContains(header, "COLOR PICKER"),
                    "header keeps MAC STUDIO · COLOR PICKER brand title");
            check(findComponent(header, BrandMark.class) != null, "header embeds BrandMark side-view icon");

            Map<String, String> missMap = new LinkedHashMap<>(wb.properties());
            missMap.put("MacStudio.iconResource", "/assets/no_such_icon_resource.png");
            missMap.put("@pink", "#123456");
            missMap.put("@purple", "#654321");
            missMap.put("@cyan", "#ABCDEF");
            missMap.put("@ice", "#778899");
            missMap.put("@coral", "#FFAA11");
            missMap.put("@onAccent", "#010203");
            ThemeModel missingIcon = new ThemeModel("missingicon", "Missing Icon", missMap);
            UiTheme.apply(missingIcon);
            eq("/assets/no_such_icon_resource.png", UiTheme.iconResource(), "missing iconResource kept as token");
            BufferedImage vectorA = AppIconFactory.createAppIcon(64);
            eq(64, vectorA.getWidth(), "vector fallback width 64");
            eq(64, vectorA.getHeight(), "vector fallback height 64");
            eq(0, alphaAt(vectorA, 0, 0), "vector fallback rounded corner transparent");
            int fallbackTile = vectorA.getRGB(8, 8);
            check(((fallbackTile >> 16) & 0xFF) < 100 && ((fallbackTile >> 8) & 0xFF) < 100
                    && (fallbackTile & 0xFF) < 100,
                    "vector fallback dark tile replaces old pink square: " + Integer.toHexString(fallbackTile));
            int fallbackCenter = vectorA.getRGB(32, 32);
            check(!(((fallbackCenter >> 16) & 0xFF) > 150 && (fallbackCenter & 0xFF) > 150
                    && ((fallbackCenter >> 8) & 0xFF) < 120),
                    "vector fallback center no longer old pink/purple gradient");
            check(gradientGlowPixels(vectorA) > 20,
                    "vector fallback paints cyan/pink bottom glow: " + gradientGlowPixels(vectorA));
            missMap.put("@pink", "#ABCDEF");
            missMap.put("@purple", "#123456");
            missMap.put("@cyan", "#654321");
            missMap.put("@ice", "#FFAA11");
            missMap.put("@coral", "#112233");
            UiTheme.apply(new ThemeModel("missingicon2", "Missing Icon 2", missMap));
            BufferedImage vectorB = AppIconFactory.createAppIcon(64);
            check(pixelDiff(vectorA, vectorB) > 50, "vector fallback icon uses current theme tokens");
            check(pixelDiff(vectorA, iconWb) > 30, "vector fallback differs from raster WB icon");

            UiTheme.applyFallback();
            check(UiTheme.iconResource() == null, "fallback has no icon resource");
            BufferedImage fallbackIcon = AppIconFactory.createAppIcon(64);
            eq(64, fallbackIcon.getWidth(), "fallback vector icon width 64");
        } finally {
            deleteTree(tmpDir(h));
            UiTheme.apply(wb);
        }
    }

    private void testFallbackAndCardHostThemes() throws IOException {
        ThemeModel wb = loadThemeResource("wildberries");
        ThemeModel synthetic = syntheticTheme(wb, "synthetic-fallback", "Synthetic Fallback");
        Harness h = fresh();
        try {
            UiTheme.apply(wb);
            FallbackButtonsPanel plaque = new FallbackButtonsPanel(true, true, () -> { }, () -> { }, () -> { });
            plaque.applyMetrics(ColorPickerLayoutState.buttons(792, true, true));
            plaque.setSize(plaque.getPreferredSize());
            layoutTree(plaque);
            BufferedImage plaqueWb = render(plaque);
            plaque.setActive(FallbackButtonsPanel.Kind.PALETTE, true);
            BufferedImage plaqueActiveWb = render(plaque);
            check(pixelDiff(plaqueActiveWb, plaqueWb) > 10, "WB plaque active button stands out");
            TranslucentButton paletteButton = plaque.button(FallbackButtonsPanel.Kind.PALETTE);
            check(ThemeAware.class.isInstance(paletteButton), "TranslucentButton participates in ThemeRefresh");
            paletteButton.setSize(paletteButton.getPreferredSize());
            BufferedImage buttonWb = paintTransparent(paletteButton);
            check(partialAlphaPixels(buttonWb) > 1000, "WB plaque button paints semi-transparent pixels");

            ColorPickerCard fallbackHex = new ColorPickerCard(h.controller);
            fallbackHex.setMode(ColorPickerLayoutState.Mode.HEX_ONLY);
            fallbackHex.setSize(330, 224);
            layoutTree(fallbackHex);
            ColorPickerCard fallbackNoDetails = new ColorPickerCard(h.controller);
            fallbackNoDetails.setMode(ColorPickerLayoutState.Mode.NO_DETAILS);
            fallbackNoDetails.setSize(570, fallbackNoDetails.preferredHeightForWidth(570));
            layoutTree(fallbackNoDetails);
            PaletteCard fallbackPalette = new PaletteCard(PALETTE_SERVICE.all());
            fallbackPalette.setSize(330, fallbackPalette.preferredHeightForWidth(330));
            layoutTree(fallbackPalette);
            BufferedImage hexWb = render(fallbackHex);
            BufferedImage noDetailsWb = render(fallbackNoDetails);
            BufferedImage paletteWb = render(fallbackPalette);

            ColorPickerController c = h.controller;
            c.onPickerColorChanged(AppColor.rgb(241, 17, 191), 321f, 93f, 95f);
            ColorPickerViewModel vm = c.viewModel();
            ColorPickerCard dialogColor = new ColorPickerCard(c);
            PaletteCard dialogPalette = new PaletteCard(PALETTE_SERVICE.all());
            AssignmentCard dialogAssignment = new AssignmentCard(vm);
            CardWindowsHost.syncCardWindows(dialogColor, dialogPalette, dialogAssignment, vm);
            CardWindowHost host = new CardWindowHost(null, "Цвет", dialogColor);
            List<JTextField> fields = new ArrayList<>();
            collectComponents(dialogColor, JTextField.class, fields);
            JTextField hexField = fieldByTooltip(fields, "HEX");
            eq(vm.editedColor().hex(), hexField.getText(), "dialog card synced before theme refresh");
            BufferedImage hostWb = render(host.contentPanel());

            UiTheme.apply(synthetic);
            ThemeRefresh.apply(plaque);
            BufferedImage plaqueSyn = render(plaque);
            check(pixelDiff(plaqueSyn, plaqueActiveWb) > 50, "plaque active state repaints with synthetic theme");
            plaque.setActive(FallbackButtonsPanel.Kind.PALETTE, false);
            BufferedImage plaqueNormalSyn = render(plaque);
            check(pixelDiff(plaqueNormalSyn, plaqueWb) > 50, "plaque normal state repaints with synthetic theme");
            BufferedImage buttonSyn = paintTransparent(paletteButton);
            check(pixelDiff(buttonSyn, buttonWb) > 30, "TranslucentButton repaints with synthetic theme tokens");
            check(partialAlphaPixels(buttonSyn) > 1000, "synthetic plaque button remains translucent");

            ThemeRefresh.apply(fallbackHex);
            ThemeRefresh.apply(fallbackNoDetails);
            ThemeRefresh.apply(fallbackPalette);
            check(pixelDiff(render(fallbackHex), hexWb) > 30, "HEX_ONLY fallback ColorPickerCard repaints with theme");
            check(pixelDiff(render(fallbackNoDetails), noDetailsWb) > 30,
                    "NO_DETAILS fallback ColorPickerCard repaints with theme");
            check(pixelDiff(render(fallbackPalette), paletteWb) > 30, "fallback PaletteCard repaints with theme");

            host.applyThemeAndRefresh();
            BufferedImage hostSyn = render(host.contentPanel());
            check(pixelDiff(hostSyn, hostWb) > 100, "CardWindowHost repaints dialog card with synthetic theme");
            eq(792, dialogColor.getWidth(), "dialog card keeps width 792 after theme refresh");
            eq(vm.editedColor().hex(), hexField.getText(), "dialog card keeps edited HEX after theme refresh");
            eqColor(rgbInt(UiTheme.text()), hexField.getForeground(), "dialog card HEX field follows text token");
            AppColor next = AppColor.rgb(12, 34, 56);
            c.onPickerColorChanged(next, 200f, 30f, 40f);
            vm = c.viewModel();
            CardWindowsHost.syncCardWindows(dialogColor, dialogPalette, dialogAssignment, vm);
            eq(vm.editedColor().hex(), hexField.getText(), "dialog cards remain synchronized after theme refresh");
        } finally {
            deleteTree(tmpDir(h));
            UiTheme.apply(wb);
        }
    }

    private static int partialAlphaPixels(BufferedImage image) {
        int count = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int a = (image.getRGB(x, y) >>> 24) & 0xFF;
                if (a > 0 && a < 255) {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean labelContains(Container root, String fragment) {
        List<javax.swing.JLabel> labels = new ArrayList<>();
        collectComponents(root, javax.swing.JLabel.class, labels);
        for (javax.swing.JLabel label : labels) {
            if (label.getText() != null && label.getText().contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    private static final class FakeRepo implements ThemeRepository {
        Optional<String> stored = Optional.empty();
        int saves;
        int loads;
        RuntimeException saveError;
        RuntimeException loadError;

        @Override
        public Optional<String> loadThemeId() {
            loads++;
            if (loadError != null) {
                throw loadError;
            }
            return stored;
        }

        @Override
        public void saveThemeId(String themeId) {
            saves++;
            if (saveError != null) {
                throw saveError;
            }
            stored = Optional.ofNullable(themeId);
        }
    }

    private static ThemeModel modelWith(ThemeModel base, String id, String name, Map<String, String> overrides) {
        Map<String, String> map = new LinkedHashMap<>(base.properties());
        map.putAll(overrides);
        return new ThemeModel(id, name, map);
    }

    private static ThemeModel modelWithout(ThemeModel base, String id, String name, String removedKey) {
        Map<String, String> map = new LinkedHashMap<>(base.properties());
        map.remove(removedKey);
        return new ThemeModel(id, name, map);
    }

    private void testSceneThemeAndShaders() throws Exception {
        SceneTheme wbDefault = SceneTheme.defaults();
        SceneTheme wbParsed = SceneTheme.parse(loadThemeResource("wildberries"));
        eq(wbDefault, wbParsed, "SceneTheme.defaults equals parsed wildberries");
        SceneTheme dark = SceneTheme.parse(loadThemeResource("dark"));
        eqArr(new float[] {0.105f, 0.112f, 0.135f}, dark.metalBase(), "dark metalBase = old BASE");
        eqArr(new float[] {0.052f, 0.055f, 0.064f}, dark.graphiteAlbedo(), "dark graphiteAlbedo");
        eqArr(new float[] {0.040f, 0.043f, 0.052f}, dark.graphiteF0(), "dark graphiteF0");
        eqArr(new float[] {0.024f, 0.026f, 0.032f}, dark.tableAlbedo(), "dark tableAlbedo");
        eqArr(new float[] {0.04f, 0.04f, 0.04f}, dark.tableF0(), "dark tableF0");
        eqArr(new float[] {3.0f, 2.9f, 2.8f}, dark.keyLight(), "dark keyLight");
        eqArr(new float[] {0.35f, 0.45f, 0.70f}, dark.fillLight(), "dark fillLight");
        eqArr(new float[] {0.0108f, 0.0042f, 0.0132f}, dark.rimLight(), "dark rimLight");
        eqArr(new float[] {0.010f, 0.008f, 0.014f}, dark.envLow(), "dark envLow");
        eqArr(new float[] {0.040f, 0.034f, 0.055f}, dark.envMid(), "dark envMid");
        eqArr(new float[] {0.11f, 0.12f, 0.17f}, dark.envHigh(), "dark envHigh");
        eqArr(new float[] {2.6f, 2.5f, 2.4f}, dark.softboxKey(), "dark softboxKey");
        eqArr(new float[] {0.5f, 0.65f, 1.0f}, dark.softboxFill(), "dark softboxFill");
        eqArr(new float[] {0.55f, 0.18f, 0.8f}, dark.softboxRim(), "dark softboxRim");
        eqArr(new float[] {0.070f, 0.050f, 0.100f}, dark.bgInner(), "dark bgInner");
        eqArr(new float[] {0.012f, 0.008f, 0.020f}, dark.bgOuter(), "dark bgOuter");
        eqArr(new float[] {0.10f, 0.035f, 0.12f}, dark.bgGlow(), "dark bgGlow");
        eqArr(new float[] {0.120f, 0.095f, 0.155f}, wbDefault.metalBase(), "WB metalBase");
        eqArr(new float[] {0.55f, 0.35f, 1.0f}, wbDefault.softboxFill(), "WB softboxFill");
        eqArr(new float[] {0.30f, 0.09f, 0.45f}, wbDefault.bgGlow(), "WB bgGlow");
        eqArr(new float[] {0.62f, 0.60f, 0.56f}, wbDefault.footAlbedo(), "WB footAlbedo");
        eqArr(new float[] {0.62f, 0.60f, 0.56f}, dark.footAlbedo(), "dark footAlbedo");
        float[] copy = wbDefault.metalBase();
        copy[0] = 99f;
        eqArr(new float[] {0.120f, 0.095f, 0.155f}, wbDefault.metalBase(), "SceneTheme accessor returns defensive copy");

        Map<String, String> base = new LinkedHashMap<>(loadThemeResource("wildberries").properties());
        Map<String, String> missing = new LinkedHashMap<>(base);
        missing.remove("MacStudio.render.bgGlow");
        assertSceneParseThrows(new ThemeModel("missing", "Missing", missing), "missing render token");
        Map<String, String> nan = new LinkedHashMap<>(base);
        nan.put("MacStudio.render.envHigh", "0.1,NaN,0.2");
        assertSceneParseThrows(new ThemeModel("nan", "NaN", nan), "NaN render token");
        Map<String, String> neg = new LinkedHashMap<>(base);
        neg.put("MacStudio.render.keyLight", "-0.1,0.2,0.3");
        assertSceneParseThrows(new ThemeModel("neg", "Neg", neg), "negative render token");
        Map<String, String> two = new LinkedHashMap<>(base);
        two.put("MacStudio.render.fillLight", "0.1,0.2");
        assertSceneParseThrows(new ThemeModel("two", "Two", two), "two-component render token");
        Map<String, String> text = new LinkedHashMap<>(base);
        text.put("MacStudio.render.rimLight", "a,b,c");
        assertSceneParseThrows(new ThemeModel("text", "Text", text), "non-numeric render token");

        String scene = StandShaders.SCENE_FS;
        List<String> sceneUniforms = List.of("uMetalBase", "uFootAlbedo", "uGraphiteAlbedo", "uGraphiteF0",
                "uTableAlbedo", "uTableF0", "uKeyLightColor", "uFillLightColor", "uRimLightColor", "uEnvLow",
                "uEnvMid", "uEnvHigh", "uSoftboxKey", "uSoftboxFill", "uSoftboxRim");
        check(scene.contains("id == 51"), "SCENE_FS shades feet id 51 as light matte plastic");
        for (String u : sceneUniforms) {
            check(scene.contains("uniform vec3 " + u + ";"), "SCENE_FS declares uniform " + u);
            check(scene.indexOf(u) != scene.lastIndexOf(u), "SCENE_FS uses uniform " + u + " in shader body");
        }
        check(!scene.contains("const vec3 BASE") && !scene.contains("GRAPHITE_ALBEDO") && !scene.contains("GRAPHITE_F0"),
                "SCENE_FS old color constants removed");
        for (String oldLiteral : List.of("0.105, 0.112, 0.135", "0.052, 0.055, 0.064", "0.040, 0.043, 0.052",
                "0.024, 0.026, 0.032", "3.0, 2.9, 2.8", "0.35, 0.45, 0.70", "0.0108, 0.0042, 0.0132",
                "0.010, 0.008, 0.014", "0.040, 0.034, 0.055", "0.11, 0.12, 0.17", "2.6, 2.5, 2.4",
                "0.5, 0.65, 1.0", "0.55, 0.18, 0.8")) {
            check(!scene.contains(oldLiteral), "SCENE_FS has no old render literal " + oldLiteral);
        }
        String composite = StandShaders.COMPOSITE_FS;
        for (String u : List.of("uBgInner", "uBgOuter", "uBgGlow")) {
            check(composite.contains("uniform vec3 " + u + ";"), "COMPOSITE_FS declares uniform " + u);
            check(composite.indexOf(u) != composite.lastIndexOf(u), "COMPOSITE_FS uses uniform " + u);
        }
        for (String oldLiteral : List.of("0.070, 0.050, 0.100", "0.012, 0.008, 0.020", "0.10, 0.035, 0.12")) {
            check(!composite.contains(oldLiteral), "COMPOSITE_FS has no old bg literal " + oldLiteral);
        }

        classify(StandSceneRenderer.class);
        StandSceneRenderer.class.getConstructor(StandGeometry.class, SceneTheme.class);
        StandSceneRenderer.class.getConstructor(StandGeometry.class);
        StandSceneRenderer.class.getMethod("setTheme", SceneTheme.class);
        StandSceneRenderer.class.getMethod("setViewFillEnabled", boolean.class);
        StandRenderPanel.class.getConstructor(StandGeometry.class, String.class, java.util.function.Consumer.class,
                SceneTheme.class);
        StandRenderPanel.class.getMethod("applyTheme", SceneTheme.class);
        StandDockHost.class.getMethod("applyTheme", SceneTheme.class);
        StandCommand.SetTheme setTheme = new StandCommand.SetTheme(dark);
        check(setTheme instanceof StandCommand, "SetTheme implements StandCommand");
        eq(dark, setTheme.theme(), "SetTheme carries SceneTheme");

        StandRenderPanel stand = new StandRenderPanel(null, "нет модели", null, dark);
        stand.applyTheme(wbDefault);
        stand.applyTheme(null);
        eq(490, stand.getMinimumSize().width, "stand panel headless applyTheme keeps MIN_WIDTH");
        eq(466, stand.getMinimumSize().height, "stand panel headless applyTheme keeps MIN_HEIGHT");
    }

    private void classify(Class<?> type) {
        check(type != null, "class present: " + type);
    }

    private static void eqArr(float[] expected, float[] actual, String what) {
        check(actual != null && expected.length == actual.length && java.util.Arrays.equals(expected, actual),
                what + ": expected " + java.util.Arrays.toString(expected) + ", got "
                        + java.util.Arrays.toString(actual));
    }

    private void assertSceneParseThrows(ThemeModel model, String what) {
        boolean thrown = false;
        try {
            SceneTheme.parse(model);
        } catch (ThemeException ex) {
            thrown = true;
        }
        check(thrown, what + " throws ThemeException");
    }

    private void testUiThemeFacadeAndThemeApply() throws IOException {
        ThemeModel wb = loadThemeResource("wildberries");
        try {
            UiTheme.apply(wb);
            eqColor(0x0F0618, UiTheme.bgDeep(), "WB bgDeep fallback/apply");
            eqColor(0x1B0B2C, UiTheme.bg(), "WB bg");
            eqColor(0x1B0B2C, UiTheme.surface(), "WB surface");
            eqColor(0x29123E, UiTheme.surfaceRaised(), "WB surfaceRaised");
            eqColor(0x371850, UiTheme.surfaceHover(), "WB surfaceHover");
            eqColor(0x140924, UiTheme.fieldBg(), "WB fieldBg");
            eqColor(0x4C2B69, UiTheme.border(), "WB border");
            eqColor(0x6A3D8F, UiTheme.borderLight(), "WB borderLight");
            eqColor(0xF6F6F9, UiTheme.text(), "WB text");
            eqColor(0xD7CAE8, UiTheme.textSoft(), "WB textSoft");
            eqColor(0xA98EC4, UiTheme.textMuted(), "WB textMuted");
            eqColor(0xE313BF, UiTheme.pink(), "WB pink");
            eqColor(0xEC238D, UiTheme.coral(), "WB coral");
            eqColor(0xC77DFF, UiTheme.cyan(), "WB cyan");
            eqColor(0xE9DDFF, UiTheme.ice(), "WB ice");
            eqColor(0xA73AFD, UiTheme.purple(), "WB purple");
            eqColor(0x481173, UiTheme.purpleDark(), "WB purpleDark");
            eqColor(0x5A3A75, UiTheme.graphite(), "WB graphite");
            eqColor(0xFF4D8D, UiTheme.channelRed(), "WB channelRed");
            eqColor(0x3ED598, UiTheme.channelGreen(), "WB channelGreen");
            eqColor(0x8E6BFF, UiTheme.channelBlue(), "WB channelBlue");
            eqColor(0xC77DFF, UiTheme.lavender(), "WB lavender");
            eqColor(0x33194F, UiTheme.cardTop(), "WB cardTop");
            eqColor(0xB8A5CF, UiTheme.slotNeutral(), "WB slotNeutral");
            eqColor(0x242424, UiTheme.onColorDark(), "WB onColorDark");
            eqColor(0xF6F6F9, UiTheme.onColorLight(), "WB onColorLight");
            eqColor(0xFFFFFF, UiTheme.onAccent(), "WB onAccent");
            eq("#E313BF", UiTheme.hex(), "hex() returns pink hex");
            eq("#E313BF", UiTheme.hex(UiTheme.pink()), "hex(Color)");
            eq("/assets/app_icon_wb.png", UiTheme.iconResource(), "WB iconResource");
            eqColor(0x1B0B2C, UIManager.getColor("Panel.background"), "Panel.background mapped to bg");
            eqColor(0x140924, UIManager.getColor("TextField.background"), "TextField background mapped");
            eqColor(0xE313BF, UIManager.getColor("Button.focusedBorderColor"), "Button focused border mapped");
            check(UIManager.get("MacStudio.render.metalBase") == null,
                    "render tokens not passed to FlatPropertiesLaf/UIManager");
            check(UIManager.get("MacStudio.render.bgGlow") == null, "render bgGlow not passed");
            eq(12, UIManager.get("Component.arc"), "non-color geometry arc kept in UiTheme.apply");
            eq(999, UIManager.get("ScrollBar.thumbArc"), "ScrollBar thumbArc kept in UiTheme.apply");

            Map<String, String> synMap = new LinkedHashMap<>(wb.properties());
            synMap.put("@bgDeep", "#102030");
            synMap.put("@bg", "#204060");
            synMap.put("@surface", "darken(@bg, 10%)");
            synMap.put("@pink", "#123456");
            synMap.put("@purple", "#654321");
            synMap.put("@ice", "#778899");
            synMap.put("@cardTop", "#223344");
            synMap.put("@surfaceRaised", "lighten(@bgDeep, 20%)");
            synMap.put("MacStudio.iconResource", "/assets/app_icon.png");
            ThemeModel synthetic = new ThemeModel("synthetic", "Synthetic", synMap);
            UiTheme.apply(synthetic);
            eqColor(0x102030, UiTheme.bgDeep(), "applied synthetic bgDeep");
            eqColor(0x204060, UiTheme.bg(), "applied synthetic bg");
            eqColor(0x123456, UiTheme.pink(), "applied synthetic pink");
            eqColor(0x654321, UiTheme.purple(), "applied synthetic purple");
            eqColor(0x778899, UiTheme.ice(), "applied synthetic ice");
            Color darkSurface = UiTheme.surface();
            check(!sameColor(darkSurface, UiTheme.bg()), "FlatLaf darken() function resolved surface differently from bg");
            eq(UIManager.getColor("MacStudio.surfaceColor"), darkSurface, "surface getter matches UIManager token");
            check(!sameColor(UiTheme.surfaceRaised(), UiTheme.bgDeep()),
                    "FlatLaf lighten() function resolved surfaceRaised");
            eqColor(0x204060, UIManager.getColor("Panel.background"), "Panel.background follows theme bg");
            eq("/assets/app_icon.png", UiTheme.iconResource(), "iconResource updated in UIManager");
            check(UIManager.get("MacStudio.render.metalBase") == null, "render token still absent from UIManager");

            HeaderPanel header = new HeaderPanel();
            header.setSize(810, 78);
            layoutTree(header);
            header.applyTheme();
            List<javax.swing.JLabel> hLabels = new ArrayList<>();
            collectComponents(header, javax.swing.JLabel.class, hLabels);
            boolean htmlHasThemeHex = false;
            for (javax.swing.JLabel label : hLabels) {
                if (label.getText() != null && label.getText().contains("#123456")) {
                    htmlHasThemeHex = true;
                }
            }
            check(htmlHasThemeHex, "HeaderPanel HTML brand color uses theme pink hex #123456");
            BufferedImage headerSyn = render(header);

            CardPanel card = new CardPanel(new BorderLayout());
            card.setSize(120, 70);
            layoutTree(card);
            BufferedImage cardSyn = render(card);

            PillLabel pill = new PillLabel("Тест", UiTheme::pink, UiTheme::onAccent);
            pill.setSize(pill.getPreferredSize());
            BufferedImage pillSyn = render(pill);

            AccentButton btn = new AccentButton("Кнопка", UiTheme::pink, UiTheme::purple);
            btn.setSize(140, 36);
            layoutTree(btn);
            BufferedImage btnSyn = render(btn);

            StatusBarPanel status = new StatusBarPanel();
            status.setSize(600, 30);
            layoutTree(status);
            status.showStatus(StatusMessage.ok("Проверка темы"));
            status.applyTheme();

            Harness h = fresh();
            AssignmentCard assignment;
            try {
                ColorPickerController c = h.controller;
                c.onPickerColorChanged(AppColor.rgb(241, 17, 191), 321f, 93f, 95f);
                c.onAddCurrentClicked();
                assignment = new AssignmentCard(c.viewModel());
                int ah = assignment.preferredHeightForWidth(792);
                assignment.setSize(792, ah);
                layoutTree(assignment);
                BufferedImage assignmentSyn = render(assignment);

                UiTheme.apply(wb);
                header.applyTheme();
                BufferedImage headerWb = render(header);
                BufferedImage cardWb = render(card);
                BufferedImage pillWb = render(pill);
                BufferedImage btnWb = render(btn);
                assignment.applyTheme();
                BufferedImage assignmentWb = render(assignment);
                status.applyTheme();
                eqColor(UiTheme.cyan().getRGB() & 0xFFFFFF, status.getComponent(0).getForeground(),
                        "status OK color restored to WB cyan");

                check(pixelDiff(headerSyn, headerWb) > 50, "synthetic theme changes HeaderPanel pixels");
                check(pixelDiff(cardSyn, cardWb) > 50, "synthetic theme changes CardPanel pixels");
                check(pixelDiff(pillSyn, pillWb) > 10, "synthetic theme changes PillLabel pixels");
                check(pixelDiff(btnSyn, btnWb) > 50, "synthetic theme changes AccentButton pixels");
                check(pixelDiff(assignmentSyn, assignmentWb) > 50, "synthetic theme changes AssignmentCard pixels");
                boolean htmlRestored = false;
                collectComponents(header, javax.swing.JLabel.class, hLabels);
                for (javax.swing.JLabel label : hLabels) {
                    if (label.getText() != null && label.getText().contains("#E313BF")) {
                        htmlRestored = true;
                    }
                }
                check(htmlRestored, "HeaderPanel HTML color restored to WB pink hex after applyTheme");
            } finally {
                deleteTree(tmpDir(h));
            }

            Map<String, String> missing = new LinkedHashMap<>(wb.properties());
            missing.remove("MacStudio.iceColor");
            boolean missingThrown = false;
            try {
                UiTheme.apply(new ThemeModel("missing", "Missing", missing));
            } catch (ThemeException ex) {
                missingThrown = true;
                check(ex.getMessage().contains("iceColor"), "ThemeException names missing token: " + ex.getMessage());
            }
            check(missingThrown, "missing MacStudio.*Color key throws ThemeException");

        } finally {
            UiTheme.apply(loadThemeResource("wildberries"));
        }
    }

    private static ThemeModel loadThemeResource(String id) throws IOException {
        Properties props = new Properties();
        try (InputStream in = PresentationSelfTest.class.getClassLoader()
                .getResourceAsStream("assets/themes/" + id + ".properties")) {
            if (in == null) {
                throw new IOException("theme resource missing: " + id);
            }
            props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        Map<String, String> map = new LinkedHashMap<>();
        List<String> keys = new ArrayList<>(props.stringPropertyNames());
        keys.sort(String::compareTo);
        for (String key : keys) {
            map.put(key, props.getProperty(key));
        }
        return new ThemeModel(id, props.getProperty("@themeName", id), map);
    }

    private static int rgbInt(Color color) {
        return color.getRGB() & 0xFFFFFF;
    }

    private void eqColor(int expectedRgb, Color actual, String what) {
        check(actual != null, what + ": color is null");
        eq(String.format("#%06X", expectedRgb), String.format("#%06X", rgbInt(actual)), what);
    }

    private static boolean sameColor(Color a, Color b) {
        return a != null && b != null && rgbInt(a) == rgbInt(b);
    }

    private static BufferedImage renderTransparent(JComponent component) {
        BufferedImage img = new BufferedImage(component.getWidth(), component.getHeight(),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        component.paint(g);
        g.dispose();
        return img;
    }

    private static int cyanPixelCount(BufferedImage img) {
        int count = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int rgb = img.getRGB(x, y);
                int a = (rgb >>> 24) & 0xFF;
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                if (a > 128 && b > 140 && g > 100 && r < 130) {
                    count++;
                }
            }
        }
        return count;
    }

    private static int gradientGlowPixels(BufferedImage img) {
        int count = 0;
        int y0 = img.getHeight() * 43 / 64;
        int y1 = img.getHeight() * 53 / 64;
        for (int y = y0; y < y1 && y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int rgb = img.getRGB(x, y);
                int a = (rgb >>> 24) & 0xFF;
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                boolean cyanGlow = b > 120 && g > 80 && r < 130;
                boolean pinkGlow = r > 120 && b > 90 && g < 120;
                if (a > 128 && (cyanGlow || pinkGlow)) {
                    count++;
                }
            }
        }
        return count;
    }

    private static int pixelDiff(BufferedImage a, BufferedImage b) {
        if (a == null || b == null || a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) {
            return Integer.MAX_VALUE;
        }
        int diff = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) {
                    diff++;
                }
            }
        }
        return diff;
    }

    private void testLayoutBoundariesAndGrowth() {
        ColorPickerLayoutState.Result d1634 = ColorPickerLayoutState.solve(input(true, 1634, 1200));
        ColorPickerLayoutState.Result d1633 = ColorPickerLayoutState.solve(input(true, 1633, 1200));
        eq(792, d1634.widths().viewWidth(), "1634 view 792");
        eq(792, d1633.widths().viewWidth(), "1633 view stays 792 while right absorbs");
        eq(791, d1633.widths().tablesWidth(), "1633 tables 791");
        eq(ColorPickerLayoutState.Mode.NO_DETAILS, d1633.mode(), "1633 NO_DETAILS 1 px below full tables");
        check(d1633.fallback(), "1633 fallback");
        eq(2, d1633.buttons().count(), "1633 palette+details buttons with assignment inline");
        check(d1633.showAssignment() && !d1633.showAssignmentButton(),
                "1633 keeps compressed assignment card inline");

        ColorPickerLayoutState.Result d1332 = ColorPickerLayoutState.solve(input(true, 1332, 1200));
        ColorPickerLayoutState.Result d1331 = ColorPickerLayoutState.solve(input(true, 1331, 1200));
        eq(490, d1332.widths().tablesWidth(), "1332 tables 490 (right already absorbing)");
        eq(792, d1332.widths().viewWidth(), "1332 view stays 792");
        eq(ColorPickerLayoutState.Mode.HEX_ONLY, d1332.mode(), "1332 HEX_ONLY");
        check(d1332.fallback(), "1332 fallback");
        eq(2, d1332.buttons().count(), "1332 palette+details buttons with assignment inline");
        check(d1332.showAssignment() && !d1332.showAssignmentButton(),
                "1332 keeps compressed assignment card inline");
        eq(489, d1331.widths().tablesWidth(), "1331 tables 489");
        eq(792, d1331.widths().viewWidth(), "1331 view stays 792");
        eq(ColorPickerLayoutState.Mode.HEX_ONLY, d1331.mode(), "1331 HEX_ONLY");
        check(d1331.fallback(), "1331 fallback");
        eq(2, d1331.buttons().count(), "1331 palette+details buttons with assignment inline");

        ColorPickerLayoutState.Result d1412 = ColorPickerLayoutState.solve(input(true, 1412, 1200));
        ColorPickerLayoutState.Result d1411 = ColorPickerLayoutState.solve(input(true, 1411, 1200));
        eq(570, d1412.widths().tablesWidth(), "1412 tables 570");
        eq(ColorPickerLayoutState.Mode.NO_DETAILS, d1412.mode(), "1412 NO_DETAILS");
        eq(569, d1411.widths().tablesWidth(), "1411 tables 569");
        eq(ColorPickerLayoutState.Mode.HEX_ONLY, d1411.mode(), "1411 HEX_ONLY");
        eq(2, d1411.buttons().count(), "1411 palette+details buttons with assignment inline");
        ColorPickerLayoutState.Result row388 = ColorPickerLayoutState.solve(input(true, 1230, 1200));
        ColorPickerLayoutState.Result col387 = ColorPickerLayoutState.solve(input(true, 1229, 1200));
        eq(388, row388.widths().tablesWidth(), "1230 tables 388");
        eq(387, col387.widths().tablesWidth(), "1229 tables 387");
        check(row388.showAssignment() && !row388.showAssignmentButton(),
                "388 keeps compressed assignment inline so pager has 2 buttons");
        eq(178, row388.buttons().buttonWidth(), "388/2 inline buttons width 178");
        check(!row388.buttons().vertical() && !col387.buttons().vertical(),
                "388/2 and 387/2 inline buttons stay row");
        eq(177, col387.buttons().buttonWidth(), "387/2 inline buttons width 177");
        eq(116, ColorPickerLayoutState.BUTTON_READABLE_MIN_WIDTH, "readable button threshold 116");
        ColorPickerLayoutState.ButtonMetrics deepest387 = ColorPickerLayoutState.buttons(387, true, true, true);
        eq(3, deepest387.count(), "387 deepest collapsed pager has 3 buttons");
        eq(115, (387 - 2 * 12 - 2 * 8) / 3, "387/3 hypothetical row width 115 below threshold");
        check(deepest387.vertical(), "387/3 deepest collapsed pager switches to column");
        eq(363, deepest387.buttonWidth(), "387/3 column button spans inner width 363");
        eq(16, deepest387.pagerHeight() - 3 * deepest387.buttonHeight() - 2 * 8,
                "column pager height keeps 2*8 vertical insets");

        ColorPickerLayoutState.Widths w870 = ColorPickerLayoutState.widths(true, 870);
        ColorPickerLayoutState.Widths w871 = ColorPickerLayoutState.widths(true, 871);
        ColorPickerLayoutState.Widths w869 = ColorPickerLayoutState.widths(true, 869);
        eq(330, w870.tablesWidth(), "870 tables 330");
        eq(330, w871.tablesWidth(), "871 tables stay 330 while view grows");
        eq(w870, w869, "below 870 clamped to policy minimum widths");
        eq(491, w871.viewWidth(), "871 view grows to 491");

        ColorPickerLayoutState.Widths c827 = ColorPickerLayoutState.widths(false, 827);
        ColorPickerLayoutState.Widths c828 = ColorPickerLayoutState.widths(false, 828);
        eq(791, c827.tablesWidth(), "compact 827 tables 791");
        eq(792, c828.tablesWidth(), "compact 828 tables 792");
        eq(ColorPickerLayoutState.Mode.NO_DETAILS, ColorPickerLayoutState.solve(input(false, 827, 1200)).mode(),
                "compact 827 NO_DETAILS");
        eq(ColorPickerLayoutState.Mode.FULL, ColorPickerLayoutState.solve(input(false, 828, 1200)).mode(),
                "compact 828 FULL");

        int fullH = 272 + 208 + 188 + 210 + 12;
        ColorPickerLayoutState.Result atThreshold = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 30 + 18 + fullH, 30, 78, 272, 208, 188, 210, true, false));
        ColorPickerLayoutState.Result belowThreshold = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 30 + 18 + fullH - 1, 30, 78, 272, 208, 188, 210, true, false));
        ColorPickerLayoutState.Result backAbove = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 30 + 18 + fullH + 1, 30, 78, 272, 208, 188, 210, true, false));
        check(!atThreshold.heightFallback(), "at fullH threshold no height fallback");
        eq(fullH, atThreshold.visibleH(), "at threshold visible fullH");
        check(belowThreshold.heightFallback(), "1 px below fullH enters height fallback");
        check(!belowThreshold.showPalette(), "palette collapses first below fullH");
        check(belowThreshold.showAssignment(), "assignment card stays visible after palette collapse");
        eq(1, belowThreshold.buttons().count(), "only palette button appears at first height fallback");
        eq(272 + 208 + 210 + 56 + 12, belowThreshold.visibleH(),
                "stage1 visible height keeps assignment card plus palette-only pager");
        eq(544, belowThreshold.floorH(), "deep degraded floor remains 544");
        check(30 + 18 + belowThreshold.floorH() <= atThreshold.requiredContentH(),
                "fallback required height is at most full height");
        check(!backAbove.heightFallback(), "1 px above fullH exits height fallback");
        eq(fullH, backAbove.visibleH(), "exit fallback returns FULL visibleH");

        ColorPickerLayoutState.Result fallbackBefore = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1500, 1200, 30, 78, 269, 208, 188, 210, true, false));
        ColorPickerLayoutState.Result fallbackGrown = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1500, 1200, 30, 78, 269, 322, 188, 210, true, false));
        check(fallbackGrown.requiredContentH() > fallbackBefore.requiredContentH(),
                "content growth in width fallback increases required height");
        eq(30 + 18 + Math.max(269 + 322 + 210 + fallbackGrown.buttons().pagerHeight() + 12, 78 + 466),
                fallbackGrown.requiredContentH(),
                "growth in width fallback counts compressed assignment inline above fixed view minimum");
        eq(910, fallbackGrown.requiredContentH(), "1500 width fallback grown required height 910");
        check(fallbackGrown.minContentH() > fallbackBefore.minContentH(),
                "fallback min height follows content growth");
        ColorPickerLayoutState.Result heightFallbackBefore = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 400, 30, 78, 272, 208, 188, 210, true, false));
        ColorPickerLayoutState.Result heightFallbackGrown = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(true, 1634, 400, 30, 78, 272, 322, 188, 210, true, false));
        eq(322 - 208, heightFallbackGrown.requiredContentH() - heightFallbackBefore.requiredContentH(),
                "full-width height fallback growth delta equals selected height delta");

        ColorPickerLayoutState.Result compactNoAssign = ColorPickerLayoutState.solve(
                new ColorPickerLayoutState.Input(false, 828, 1200, 30, 78, 272, 208, 188, 0, false, false));
        check(!compactNoAssign.showAssignmentButton(), "SHOW_ASSIGNMENT=false hides assignment button in compact");
        eq(272 + 208 + 188 + 8, compactNoAssign.fullH(), "SHOW_ASSIGNMENT=false fullH 3 cards + 2 gaps");
    }

    private static double resizeModelPixelProxy(float[] min, float[] max, int viewWidth, int viewHeight) {
        int threshold = StandCamera.unscaledHeightForWidth(min, max, 30f, viewWidth);
        float scale = StandCamera.fillScale(min, max, 30f, viewWidth, viewHeight);
        return threshold * scale;
    }

    private void testResizeWidthOrderRegression() {
        ColorPickerLayoutState.Widths w1634 = ColorPickerLayoutState.widths(true, 1634);
        eq(810, w1634.leftCell(), "1634 left cell 810");
        eq(810, w1634.rightCell(), "1634 right cell 810");
        eq(792, w1634.tablesWidth(), "1634 tables 792");
        eq(792, w1634.viewWidth(), "1634 view 792");
        ColorPickerLayoutState.Result r1634 = ColorPickerLayoutState.solve(input(true, 1634, 1200));
        eq(ColorPickerLayoutState.Mode.FULL, r1634.mode(), "1634 mode FULL");
        check(!r1634.fallback(), "1634 no fallback");
        eq(0, r1634.buttons().count(), "1634 no fallback buttons");

        for (int w = 1634; w >= 1172; w--) {
            ColorPickerLayoutState.Widths widths = ColorPickerLayoutState.widths(true, w);
            eq(810, widths.leftCell(), "W=" + w + " left cell stays full 810 while right absorbs");
            eq(792, widths.viewWidth(), "W=" + w + " view stays full 792 while right absorbs");
            eq(w - 824, widths.rightCell(), "W=" + w + " right cell = W-14-810");
            eq(w - 842, widths.tablesWidth(), "W=" + w + " tables = right-18 (792 down to 330)");
            ColorPickerLayoutState.Result res = ColorPickerLayoutState.solve(input(true, w, 1200));
            ColorPickerLayoutState.Mode expectedMode = ColorPickerLayoutState.modeForTablesWidth(widths.tablesWidth());
            eq(expectedMode, res.mode(), "W=" + w + " mode follows tables width " + widths.tablesWidth());
            if (w == 1634) {
                check(!res.fallback(), "W=1634 full tables no fallback");
            } else {
                check(res.fallback(), "W=" + w + " right panels degrade before view shrinks");
                eq(2, res.buttons().count(), "W=" + w + " fallback plaque has palette+details buttons");
                check(res.showFallback() && res.showPaletteButton() && !res.showAssignmentButton(),
                        "W=" + w + " palette becomes button, assignment stays inline compressed");
                check(res.showDetailsButton(), "W=" + w + " details button offered in non-FULL mode");
                check(!res.showPalette() && res.showAssignment(),
                        "W=" + w + " palette hidden, compressed assignment visible");
            }
        }

        ColorPickerLayoutState.Widths w1633 = ColorPickerLayoutState.widths(true, 1633);
        eq(810, w1633.leftCell(), "1633 left cell 810 unchanged");
        eq(792, w1633.viewWidth(), "1633 view 792 unchanged");
        eq(809, w1633.rightCell(), "1633 right cell 809");
        eq(791, w1633.tablesWidth(), "1633 tables 791");
        ColorPickerLayoutState.Result r1633 = ColorPickerLayoutState.solve(input(true, 1633, 1200));
        eq(ColorPickerLayoutState.Mode.NO_DETAILS, r1633.mode(), "1633 NO_DETAILS 1 px below full tables");
        check(r1633.fallback(), "1633 fallback true");
        check(!r1633.heightFallback(), "1633 width fallback only, tall frame");
        eq(2, r1633.buttons().count(), "1633 palette+details buttons with assignment inline");
        check(r1633.showAssignment(), "1633 compressed assignment visible");

        eq(570, ColorPickerLayoutState.widths(true, 1412).tablesWidth(), "1412 tables 570");
        eq(ColorPickerLayoutState.Mode.NO_DETAILS,
                ColorPickerLayoutState.solve(input(true, 1412, 1200)).mode(), "1412 NO_DETAILS boundary");
        eq(569, ColorPickerLayoutState.widths(true, 1411).tablesWidth(), "1411 tables 569");
        eq(ColorPickerLayoutState.Mode.HEX_ONLY,
                ColorPickerLayoutState.solve(input(true, 1411, 1200)).mode(), "1411 HEX_ONLY boundary");

        eq(388, ColorPickerLayoutState.widths(true, 1230).tablesWidth(), "1230 tables 388");
        ColorPickerLayoutState.Result row388 = ColorPickerLayoutState.solve(input(true, 1230, 1200));
        check(!row388.buttons().vertical(), "1230/388 inline buttons stay row");
        eq(178, row388.buttons().buttonWidth(), "1230/388 inline row button width 178");
        check(row388.showAssignment(), "1230/388 compressed assignment visible inline");
        eq(387, ColorPickerLayoutState.widths(true, 1229).tablesWidth(), "1229 tables 387");
        ColorPickerLayoutState.Result col387 = ColorPickerLayoutState.solve(input(true, 1229, 1200));
        check(!col387.buttons().vertical(), "1229/387 inline buttons stay row too");
        eq(177, col387.buttons().buttonWidth(), "1229/387 inline button width 177");
        eq(ColorPickerLayoutState.Mode.HEX_ONLY, col387.mode(), "1229 HEX_ONLY");

        ColorPickerLayoutState.Widths w1172 = ColorPickerLayoutState.widths(true, 1172);
        eq(810, w1172.leftCell(), "1172 left cell still 810");
        eq(792, w1172.viewWidth(), "1172 view still 792");
        eq(348, w1172.rightCell(), "1172 right cell at minimum 348");
        eq(330, w1172.tablesWidth(), "1172 tables minimum 330");
        ColorPickerLayoutState.Result r1172 = ColorPickerLayoutState.solve(input(true, 1172, 1200));
        eq(ColorPickerLayoutState.Mode.HEX_ONLY, r1172.mode(), "1172 HEX_ONLY");
        check(r1172.fallback(), "1172 width fallback");
        check(!r1172.buttons().vertical(), "1172 inline palette/details buttons stay readable row");
        eq(149, r1172.buttons().buttonWidth(), "1172 inline row button width 149");
        eq(24, r1172.buttons().buttonHeight(), "1172 inline row button height 24");
        eq(9, r1172.buttons().fontSize(), "1172 inline row font 9");
        eq(40, r1172.buttons().pagerHeight(), "1172 inline row pager 40");
        check(r1172.showAssignment() && !r1172.showAssignmentButton(),
                "1172 compressed assignment stays inline at tables minimum");

        ColorPickerLayoutState.Widths w1171 = ColorPickerLayoutState.widths(true, 1171);
        eq(809, w1171.leftCell(), "1171 left cell starts shrinking 1 px");
        eq(791, w1171.viewWidth(), "1171 view starts shrinking 1 px");
        eq(348, w1171.rightCell(), "1171 right cell stays minimum 348");
        eq(330, w1171.tablesWidth(), "1171 tables stay minimum 330");
        for (int w = 1171; w >= 870; w--) {
            ColorPickerLayoutState.Widths widths = ColorPickerLayoutState.widths(true, w);
            eq(348, widths.rightCell(), "W=" + w + " right cell fixed 348");
            eq(330, widths.tablesWidth(), "W=" + w + " tables fixed 330");
            eq(w - 362, widths.leftCell(), "W=" + w + " left cell = W-14-348");
            eq(w - 380, widths.viewWidth(), "W=" + w + " view = left-18 (792 down to 490)");
        }
        ColorPickerLayoutState.Widths w870 = ColorPickerLayoutState.widths(true, 870);
        eq(508, w870.leftCell(), "870 left cell 508");
        eq(348, w870.rightCell(), "870 right cell 348");
        eq(330, w870.tablesWidth(), "870 tables 330");
        eq(490, w870.viewWidth(), "870 view 490");
        eq(w870, ColorPickerLayoutState.widths(true, 869), "below 870 clamped to docked minimum");
        eq(w870, ColorPickerLayoutState.widths(true, 500), "far below 870 clamped to docked minimum");

        eq(792, ColorPickerLayoutState.widths(false, 828).tablesWidth(), "compact 828 tables 792 unchanged");
        eq(791, ColorPickerLayoutState.widths(false, 827).tablesWidth(), "compact 827 tables 791 unchanged");
        eq(330, ColorPickerLayoutState.widths(false, 366).tablesWidth(), "compact 366 tables 330 unchanged");
        eq(0, ColorPickerLayoutState.widths(false, 828).viewWidth(), "compact has no view width");

        StandGeometry geom = StandTestGeometry.create();
        float[] min = geom.boundsMin;
        float[] max = geom.boundsMax;
        int threshold792 = StandCamera.unscaledHeightForWidth(min, max, 30f, 792);
        check(threshold792 > ColorPickerLayoutState.VIEW_MIN_HEIGHT, "threshold at 792 above view minimum");
        double modelPxFull = resizeModelPixelProxy(min, max, 792, threshold792);
        check(modelPxFull > 0, "model pixel scale proxy positive");
        for (int w = 1634; w >= 1172; w--) {
            ColorPickerLayoutState.Widths widths = ColorPickerLayoutState.widths(true, w);
            eq(792, widths.viewWidth(), "W=" + w + " model frame width unchanged at 792");
            eq(threshold792, StandCamera.unscaledHeightForWidth(min, max, 30f, widths.viewWidth()),
                    "W=" + w + " model scale threshold unchanged");
            eq(modelPxFull, resizeModelPixelProxy(min, max, widths.viewWidth(), threshold792),
                    "W=" + w + " model pixel scale unchanged while right panels degrade");
        }
        int threshold791 = StandCamera.unscaledHeightForWidth(min, max, 30f, 791);
        check(threshold791 < threshold792, "model scale threshold drops only when view starts shrinking: "
                + threshold791 + " < " + threshold792);
        int threshold490 = StandCamera.unscaledHeightForWidth(min, max, 30f, 490);
        check(threshold490 < threshold791 && threshold490 < threshold792,
                "model threshold drops further at minimum view: " + threshold490);
        double modelPx1171 = resizeModelPixelProxy(min, max, 791, threshold792);
        check(modelPx1171 < modelPxFull, "model pixel scale shrinks below 1172: "
                + modelPx1171 + " < " + modelPxFull);
        double modelPx870 = resizeModelPixelProxy(min, max, 490, threshold792);
        check(modelPx870 < modelPx1171, "model pixel scale at 870 smaller than at 1171: "
                + modelPx870 + " < " + modelPx1171);
    }

    private void testResizeVerticalOrderCombined() throws IOException {
        Harness h = fresh();
        try {
            ColorPickerViewModel vm = h.controller.viewModel();
            ColorTablesHost tables = new ColorTablesHost(h.controller, vm, () -> { }, () -> { }, () -> { });
            int[] heights = tables.panel().measureHeights(792);
            check(heights.length >= 4, "measured color/selected/palette/assignment heights: " + heights.length);
            int colorH = heights[0];
            int selectedH = heights[1];
            int paletteH = heights[2];
            int assignmentH = heights[3];
            int fullH = tables.tablesHeightForWidth(792);
            check(fullH >= colorH + selectedH + paletteH + assignmentH, "fullH includes cards and gaps: " + fullH);
            int statusH = new StatusBarPanel().getPreferredSize().height;
            int insetV = ColorPickerLayoutState.VERTICAL_INSET;

            HeaderPanel header = new HeaderPanel();
            StandRenderPanel view = new StandRenderPanel(StandTestGeometry.create(), "нет модели", null);
            JPanel standPane = new JPanel(new BorderLayout());
            standPane.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, ColorPickerLayoutState.CELL_INSET, 8, 0));
            standPane.add(view, BorderLayout.CENTER);
            AdaptiveColumnPanel left = new AdaptiveColumnPanel();
            left.addFixed(header, header, 0);
            left.addStretch(standPane, view, 1);

            int threshold = view.unscaledHeightForWidth(792);
            int rightFallbackFirst = fullH + statusH + insetV - 1;
            int modelScaleFirst = threshold + statusH + insetV - 1;
            check(rightFallbackFirst > modelScaleFirst,
                    "right height fallback threshold " + rightFallbackFirst
                            + " is reached before model scaling threshold " + modelScaleFirst);
            check(fullH > threshold, "right column full height exceeds view unscaled height: "
                    + fullH + " > " + threshold);

            int headerFullMin = threshold + statusH + insetV + ColorPickerLayoutState.HEADER_FULL_HEIGHT;
            int subH = header.noSubtitleHeight();
            int headerCollapseMin = threshold + statusH + insetV + subH;

            layoutLeftColumn(left, 810, rightFallbackFirst - statusH);
            ColorPickerLayoutState.Result rightFallback = ColorPickerLayoutState.solve(
                    new ColorPickerLayoutState.Input(true, 1634, rightFallbackFirst, statusH,
                            header.getPreferredSize().height, colorH, selectedH, paletteH, assignmentH,
                            true, false));
            check(rightFallback.heightFallback(), "right column enters height fallback at first px");
            check(rightFallback.fallback(), "height fallback implies fallback");
            check(rightFallback.showFallback(), "fallback plaque visible first");
            check(!rightFallback.showPalette(), "height fallback collapses palette card first");
            check(rightFallback.showAssignment(), "assignment card remains visible after palette collapse");
            eq(1, rightFallback.buttons().count(), "first height fallback offers only palette button");
            check(!view.isDegraded(Compressible.Axis.VERTICAL), "model not scaled when right panels turn to buttons");
            eq(1f, view.fillScale(), "model pixel scale still full when right panels turn to buttons");
            eq(threshold, view.unscaledHeightForWidth(view.getWidth()), "view threshold unchanged at full width");

            layoutLeftColumn(left, 810, headerFullMin - statusH);
            eq(HeaderPanel.State.FULL, header.verticalState(), "header full at exact full-header threshold");
            check(!view.isDegraded(Compressible.Axis.VERTICAL), "model unscaled at full header boundary");
            layoutLeftColumn(left, 810, headerFullMin - 1 - statusH);
            eq(HeaderPanel.State.NO_SUBTITLE, header.verticalState(), "subtitle hides 1 px below full header");
            check(!view.isDegraded(Compressible.Axis.VERTICAL), "model unscaled after subtitle hides");

            layoutLeftColumn(left, 810, headerCollapseMin - statusH);
            eq(HeaderPanel.State.NO_SUBTITLE, header.verticalState(), "subtitle stays at exact collapse boundary");
            check(!view.isDegraded(Compressible.Axis.VERTICAL), "model unscaled at collapse boundary");
            layoutLeftColumn(left, 810, headerCollapseMin - 1 - statusH);
            eq(HeaderPanel.State.COLLAPSED, header.verticalState(), "header collapses 1 px below boundary");
            check(!view.isDegraded(Compressible.Axis.VERTICAL), "model unscaled right after header collapse");

            layoutLeftColumn(left, 810, modelScaleFirst + 1 - statusH);
            check(!view.isDegraded(Compressible.Axis.VERTICAL), "model unscaled at exact scaling threshold");
            layoutLeftColumn(left, 810, modelScaleFirst - statusH);
            check(view.isDegraded(Compressible.Axis.VERTICAL), "model scales only after right buttons and header collapse");
            check(view.fillScale() > 0f && view.fillScale() < 1f, "model fill scale below 1 when scaling: "
                    + view.fillScale());
            ColorPickerLayoutState.Result modelStart = ColorPickerLayoutState.solve(
                    new ColorPickerLayoutState.Input(true, 1634, modelScaleFirst, statusH,
                            header.getPreferredSize().height, colorH, selectedH, paletteH, assignmentH,
                            true, false));
            check(modelStart.heightFallback(), "right fallback already active when model starts scaling");

            int startH = rightFallbackFirst + 120;
            ColorPickerLayoutState.Result atBottom = ColorPickerLayoutState.solve(
                    new ColorPickerLayoutState.Input(true, 1634, 600, statusH, 0,
                            colorH, selectedH, paletteH, assignmentH, true, false));
            int endH = Math.max(600, atBottom.minContentH());
            List<Integer> heightsDesc = new ArrayList<>();
            java.util.TreeSet<Integer> critical = new java.util.TreeSet<>(java.util.Comparator.reverseOrder());
            critical.add(startH);
            critical.add(endH);
            critical.add(rightFallbackFirst);
            critical.add(rightFallbackFirst + 1);
            critical.add(headerFullMin);
            critical.add(headerFullMin - 1);
            critical.add(headerCollapseMin);
            critical.add(headerCollapseMin - 1);
            critical.add(modelScaleFirst + 1);
            critical.add(modelScaleFirst);
            for (int ch = startH; ch >= endH; ch -= 7) {
                critical.add(ch);
            }
            for (int ch : critical) {
                if (ch >= endH && ch <= startH) {
                    heightsDesc.add(ch);
                }
            }
            LinkedHashMap<Integer, String> statesDown = new LinkedHashMap<>();
            for (int ch : heightsDesc) {
                layoutLeftColumn(left, 810, ch - statusH);
                ColorPickerLayoutState.Result res = ColorPickerLayoutState.solve(
                        new ColorPickerLayoutState.Input(true, 1634, ch, statusH,
                                header.getPreferredSize().height, colorH, selectedH, paletteH, assignmentH,
                                true, false));
                ColorPickerLayoutState.Result policyOnly = ColorPickerLayoutState.solve(
                        new ColorPickerLayoutState.Input(true, 1634, ch, statusH,
                                header.getPreferredSize().height, colorH, selectedH, paletteH, assignmentH,
                                true, false));
                eq(res.requiredContentH(), policyOnly.requiredContentH(), "layout deterministic at contentH=" + ch);
                if (view.isDegraded(Compressible.Axis.VERTICAL)) {
                    check(res.heightFallback(), "right panels already in height fallback when model scales at H=" + ch);
                }
                if (ch <= rightFallbackFirst) {
                    check(res.heightFallback(), "right panels height fallback active for H=" + ch
                            + " (threshold " + rightFallbackFirst + ")");
                }
                String state = header.verticalState() + "|" + view.degradedLevel(Compressible.Axis.VERTICAL)
                        + "|" + res.heightFallback() + "|" + res.mode() + "|" + res.buttons().count()
                        + "|" + res.buttons().vertical() + "|" + view.getHeight();
                statesDown.put(ch, state);
            }
            for (int i = heightsDesc.size() - 1; i >= 0; i--) {
                int ch = heightsDesc.get(i);
                layoutLeftColumn(left, 810, ch - statusH);
                ColorPickerLayoutState.Result res = ColorPickerLayoutState.solve(
                        new ColorPickerLayoutState.Input(true, 1634, ch, statusH,
                                header.getPreferredSize().height, colorH, selectedH, paletteH, assignmentH,
                                true, false));
                String state = header.verticalState() + "|" + view.degradedLevel(Compressible.Axis.VERTICAL)
                        + "|" + res.heightFallback() + "|" + res.mode() + "|" + res.buttons().count()
                        + "|" + res.buttons().vertical() + "|" + view.getHeight();
                eq(statesDown.get(ch), state, "expand restores same state without oscillation at H=" + ch);
            }
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private static void layoutLeftColumn(AdaptiveColumnPanel left, int width, int heightWithoutStatus) {
        left.setSize(width, Math.max(1, heightWithoutStatus));
        layoutTree(left);
    }

    private void testResizeOrderEventFlowOrchestrator() throws IOException {
        Harness h = fresh();
        try {
            ColorPickerViewModel vm = h.controller.viewModel();
            ColorTablesHost tables = new ColorTablesHost(h.controller, vm, () -> { }, () -> { }, () -> { });
            CardWindowsHost cards = new CardWindowsHost(null, h.controller, vm, true);
            FakeDockRepository repo = new FakeDockRepository();
            StubGraphicsDevice device = new StubGraphicsDevice("Color LCD");
            StubGraphicsConfiguration config = new StubGraphicsConfiguration(device, new Rectangle(0, 0, 1728, 1117));
            device.attach(config);
            StubWindow win = new StubWindow(new Rectangle(0, 0, 1634, 1200), config);
            WindowBoundsHost bounds = new WindowBoundsHost(win, repo);
            JPanel root = new JPanel(new BorderLayout());
            StatusBarPanel status = new StatusBarPanel();
            StandDockHost dock = new StandDockHost(null, h.controller, vm, null, null);
            List<Dimension> minRequests = new ArrayList<>();
            WindowLayoutOrchestrator layout = new WindowLayoutOrchestrator(win, root, status, dock, tables, cards,
                    bounds, (mw, mh) -> minRequests.add(new Dimension(mw, mh)));
            root.add(layout.centerPanel(), BorderLayout.CENTER);
            root.add(status, BorderLayout.SOUTH);
            layout.setDecorations(0, 0);
            repo.dividerLeftCell = 810;
            layout.prepareStartupLayout();
            layout.finishStartup();
            root.setSize(1634, 1200);
            layoutTree(root);
            StandRenderPanel view = findComponent(root, StandRenderPanel.class);
            check(view != null, "real StandRenderPanel present in orchestrator tree");
            eq(792, view.getWidth(), "startup view width 792");
            eq(ColorPickerLayoutState.Mode.FULL, tables.colorPickerCard().mode(), "startup FULL mode");
            check(!tables.fallbackPanel().isVisible(), "startup fallback hidden");
            int thresholdStart = view.unscaledHeightForWidth(view.getWidth());

            win.setBounds(new Rectangle(0, 0, 1620, 1200));
            check(layout.onFrameSizeChanged(1620, 1200), "frame resize 1634->1620 detected");
            eq(ColorPickerLayoutState.Mode.NO_DETAILS, tables.colorPickerCard().mode(),
                    "right color card degrades synchronously on resize event");
            check(tables.fallbackPanel().isVisible(), "fallback plaque shown before layout shrinks anything");
            eq(2, tables.fallbackPanel().buttons().size(), "fallback plaque has palette/details buttons");
            check(!tables.paletteCard().isVisible() && tables.assignmentCard().isVisible(),
                    "palette collapses into button first while assignment stays visible compressed");
            eq(792, view.getWidth(), "before layout view still old width 792 (right already degraded)");
            layoutTree(root);
            eq(792, view.getWidth(), "after layout at 1620 view width unchanged 792");
            eq(810, layout.headerPanel().getWidth(), "header cell stays 810 while right absorbs width");
            eq(778, tables.panel().getWidth(), "right tables width 778 at content 1620");
            eq(ColorPickerLayoutState.Mode.NO_DETAILS, tables.colorPickerCard().mode(), "1620 NO_DETAILS");
            check(tables.fallbackPanel().isVisible(), "1620 fallback visible");
            check(!tables.fallbackPanel().isVertical(), "1620 fallback row");
            eq(thresholdStart, view.unscaledHeightForWidth(view.getWidth()), "1620 model threshold unchanged");
            eq(1f, view.fillScale(), "1620 model scale unchanged");

            win.setBounds(new Rectangle(0, 0, 1400, 1200));
            check(layout.onFrameSizeChanged(1400, 1200), "frame resize 1620->1400 detected");
            layoutTree(root);
            eq(792, view.getWidth(), "1400 view still 792");
            eq(558, tables.panel().getWidth(), "1400 right tables 558");
            eq(ColorPickerLayoutState.Mode.HEX_ONLY, tables.colorPickerCard().mode(), "1400 HEX_ONLY");
            check(tables.fallbackPanel().isVisible(), "1400 fallback visible");
            eq(thresholdStart, view.unscaledHeightForWidth(view.getWidth()), "1400 model threshold unchanged");

            win.setBounds(new Rectangle(0, 0, 1172, 1200));
            check(layout.onFrameSizeChanged(1172, 1200), "frame resize 1400->1172 detected");
            layoutTree(root);
            eq(792, view.getWidth(), "1172 view still full 792 at right minimum");
            eq(330, tables.panel().getWidth(), "1172 right tables minimum 330");
            check(tables.fallbackPanel().isVisible() && !tables.fallbackPanel().isVertical(),
                    "1172 fallback readable 2-button row with compressed assignment");
            eq(ColorPickerLayoutState.Mode.HEX_ONLY, tables.colorPickerCard().mode(), "1172 HEX_ONLY");
            eq(thresholdStart, view.unscaledHeightForWidth(view.getWidth()), "1172 model threshold unchanged");

            win.setBounds(new Rectangle(0, 0, 1171, 1200));
            check(layout.onFrameSizeChanged(1171, 1200), "frame resize 1172->1171 detected");
            check(tables.fallbackPanel().isVisible() && !tables.fallbackPanel().isVertical(),
                    "right panels remain degraded at 1171");
            eq(330, tables.panel().getWidth() == 330 ? 330 : tables.panel().getWidth(),
                    "1171 right tables stay 330 before layout");
            layoutTree(root);
            eq(791, view.getWidth(), "1171 view starts shrinking to 791");
            eq(330, tables.panel().getWidth(), "1171 right tables stay minimum 330");
            int threshold1171 = view.unscaledHeightForWidth(view.getWidth());
            check(threshold1171 < thresholdStart, "1171 model threshold drops only after view shrinks");
            check(threshold1171 * view.fillScale() < thresholdStart,
                    "1171 model pixel scale drops after view shrinks");

            win.setBounds(new Rectangle(0, 0, 1200, 1200));
            check(layout.onFrameSizeChanged(1200, 1200), "frame resize 1171->1200 detected");
            layoutTree(root);
            eq(792, view.getWidth(), "expand to 1200 restores view width 792 first");
            eq(358, tables.panel().getWidth(), "expand to 1200 right tables 358 still degraded");
            check(tables.fallbackPanel().isVisible() && !tables.fallbackPanel().isVertical(),
                    "right panels still degraded while view already restored");

            win.setBounds(new Rectangle(0, 0, 1633, 1200));
            check(layout.onFrameSizeChanged(1633, 1200), "frame resize 1200->1633 detected");
            layoutTree(root);
            eq(792, view.getWidth(), "1633 view full 792");
            eq(791, tables.panel().getWidth(), "1633 right tables 791");
            eq(ColorPickerLayoutState.Mode.NO_DETAILS, tables.colorPickerCard().mode(), "1633 NO_DETAILS");
            check(tables.fallbackPanel().isVisible() && !tables.fallbackPanel().isVertical(),
                    "1633 fallback row 1 px below full tables");

            win.setBounds(new Rectangle(0, 0, 1634, 1200));
            check(layout.onFrameSizeChanged(1634, 1200), "frame resize 1633->1634 detected");
            layoutTree(root);
            eq(792, view.getWidth(), "1634 view full 792");
            eq(792, tables.panel().getWidth(), "1634 tables full 792");
            eq(ColorPickerLayoutState.Mode.FULL, tables.colorPickerCard().mode(), "1634 restores FULL");
            check(!tables.fallbackPanel().isVisible(), "1634 hides fallback plaque");
            eq(thresholdStart, view.unscaledHeightForWidth(view.getWidth()), "1634 model threshold back to start");

            for (int round = 0; round < 3; round++) {
                win.setBounds(new Rectangle(0, 0, 1620, 1200));
                layout.onFrameSizeChanged(1620, 1200);
                layoutTree(root);
                eq(ColorPickerLayoutState.Mode.NO_DETAILS, tables.colorPickerCard().mode(),
                        "round " + round + " 1620 NO_DETAILS no oscillation");
                eq(792, view.getWidth(), "round " + round + " 1620 view 792");
                win.setBounds(new Rectangle(0, 0, 1634, 1200));
                layout.onFrameSizeChanged(1634, 1200);
                layoutTree(root);
                eq(ColorPickerLayoutState.Mode.FULL, tables.colorPickerCard().mode(),
                        "round " + round + " 1634 FULL no oscillation");
                check(!tables.fallbackPanel().isVisible(), "round " + round + " 1634 fallback hidden");
            }
            cards.dispose();
            dock.dispose();
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testDockedColumnsAndStandMin() {
        DockedColumnsLayout layout = new DockedColumnsLayout();
        JPanel container = new JPanel(layout);
        JComponent left = new JComponent() { };
        left.setPreferredSize(new Dimension(100, 50));
        left.setMinimumSize(new Dimension(10, 10));
        JComponent right = new JComponent() { };
        right.setPreferredSize(new Dimension(9999, 200));
        right.setMinimumSize(new Dimension(5000, 50));
        container.add(left);
        container.add(right);
        container.setSize(1634, 500);
        container.doLayout();
        eq(0, left.getX(), "1634 left x=0");
        eq(810, left.getWidth(), "1634 left width 810");
        eq(500, left.getHeight(), "1634 left full height");
        eq(824, right.getX(), "1634 right x=810+14");
        eq(810, right.getWidth(), "1634 right width 810");
        eq(500, right.getHeight(), "1634 right full height");
        container.setSize(1633, 500);
        container.doLayout();
        eq(810, left.getWidth(), "1633 left width 810");
        eq(809, right.getWidth(), "1633 right width 809");
        eq(824, right.getX(), "1633 right x=810+14");
        container.setSize(1332, 500);
        container.doLayout();
        eq(810, left.getWidth(), "1332 left width 810");
        eq(508, right.getWidth(), "1332 right width 508");
        eq(824, right.getX(), "1332 right x=810+14");
        container.setSize(1172, 500);
        container.doLayout();
        eq(810, left.getWidth(), "1172 left width 810");
        eq(348, right.getWidth(), "1172 right width 348 minimum");
        container.setSize(1171, 500);
        container.doLayout();
        eq(809, left.getWidth(), "1171 left width 809 starts shrinking");
        eq(348, right.getWidth(), "1171 right width 348 stays minimum");
        eq(823, right.getX(), "1171 right x=809+14");
        container.setSize(1200, 500);
        container.doLayout();
        eq(810, left.getWidth(), "1200 left width 810");
        eq(376, right.getWidth(), "1200 right width 376");
        container.setSize(900, 500);
        container.doLayout();
        eq(538, left.getWidth(), "900 left width 538");
        eq(348, right.getWidth(), "900 right width 348");
        container.setSize(870, 500);
        container.doLayout();
        eq(508, left.getWidth(), "870 left width 508");
        eq(348, right.getWidth(), "870 right width 348");
        eq(1634, layout.preferredLayoutSize(container).width, "docked layout preferred width 1634");
        eq(870, layout.minimumLayoutSize(container).width, "docked layout minimum width 870 from policy");
        check(left.getWidth() != left.getPreferredSize().width
                && right.getWidth() != right.getPreferredSize().width,
                "layout ignores children preferred widths");

        StandRenderPanel stand = new StandRenderPanel(null, "нет модели", null);
        eq(490, StandRenderPanel.MIN_WIDTH, "stand panel MIN_WIDTH 490");
        eq(466, StandRenderPanel.MIN_HEIGHT, "stand panel MIN_HEIGHT 466");
        eq(ColorPickerLayoutState.VIEW_MIN_WIDTH, StandRenderPanel.MIN_WIDTH, "MIN_WIDTH equals policy view min");
        eq(ColorPickerLayoutState.VIEW_MIN_HEIGHT, StandRenderPanel.MIN_HEIGHT,
                "MIN_HEIGHT equals policy view min");
        eq(490, stand.getMinimumSize().width, "stand minimum width 490");
        eq(466, stand.getMinimumSize().height, "stand minimum height 466");
        eq(480, stand.getPreferredSize().width, "stand preferred width unchanged 480");
        eq(420, stand.getPreferredSize().height, "stand preferred height unchanged 420");
    }

    private void testResponsiveHeaderAndSelectedCard() throws IOException {
        HeaderPanel header = new HeaderPanel();
        List<javax.swing.JLabel> hLabels = new ArrayList<>();
        collectComponents(header, javax.swing.JLabel.class, hLabels);
        javax.swing.JLabel hTitle = null;
        javax.swing.JLabel hSubtitle = null;
        for (javax.swing.JLabel label : hLabels) {
            if (label.getText() != null && label.getText().contains("MAC STUDIO")) {
                hTitle = label;
            } else if (label.getText() != null && label.getText().contains("Подбор цветов")) {
                hSubtitle = label;
            }
        }
        check(hTitle != null && hSubtitle != null, "header title and subtitle found");
        eq(78, header.getPreferredSize().height, "header height stays 78");
        header.setSize(810, 78);
        header.doLayout();
        check(hTitle.isVisible() && hSubtitle.isVisible(), "810 header shows full title and subtitle");
        check(hTitle.getText().contains("COLOR PICKER"), "810 header title is full");
        header.setSize(366, 78);
        header.doLayout();
        check(hTitle.isVisible() && hSubtitle.isVisible(),
                "doLayout has no side effects: horizontal level unchanged before orchestrator");
        eq(0, header.horizontalLevel(), "doLayout does not mutate horizontal level");
        applyHeaderWidth(header, 366);
        check(hTitle.isVisible() && !hSubtitle.isVisible(), "366 header hides subtitle");
        check(hTitle.getText().contains("MAC STUDIO") && !hTitle.getText().contains("COLOR PICKER"),
                "366 header uses short MAC STUDIO");
        eq(78, header.getPreferredSize().height, "366 header height 78");
        header.setSize(348, 78);
        header.doLayout();
        applyHeaderWidth(header, 348);
        check(hTitle.isVisible() && !hSubtitle.isVisible(), "348 header hides subtitle");
        check(!hTitle.getText().contains("COLOR PICKER"), "348 header short title");
        header.setSize(207, 78);
        header.doLayout();
        applyHeaderWidth(header, 207);
        check(!hTitle.isVisible() && !hSubtitle.isVisible(), "207 header leaves only brand mark");
        eq(78, header.getPreferredSize().height, "207 header height 78");
        applyHeaderWidth(header, 810);
        check(hTitle.isVisible() && hSubtitle.isVisible(), "810 restores title and subtitle");

        Harness h = fresh();
        try {
            ColorPickerController c = h.controller;
            for (int i = 0; i < 4; i++) {
                AppColor color = AppColor.rgb(20 + i * 30, 60, 120 - i * 10);
                c.onPickerColorChanged(color, 210f, 50f, 60f);
                c.onAddCurrentClicked();
            }
            SelectedColorsCard card = new SelectedColorsCard(c);
            card.render(c.viewModel());
            List<javax.swing.JLabel> labels = new ArrayList<>();
            collectComponents(card, javax.swing.JLabel.class, labels);
            javax.swing.JLabel title = null;
            for (javax.swing.JLabel label : labels) {
                if ("Список выбранных цветов".equals(label.getText())) {
                    title = label;
                }
            }
            List<TrashButton> clearButtons = new ArrayList<>();
            collectComponents(card, TrashButton.class, clearButtons);
            TrashButton clear = clearButtons.isEmpty() ? null : clearButtons.get(0);
            check(title != null && clear != null, "selected card title and trash clear button found");
            check(clear.getWidth() == 0 || clear.getPreferredSize().width == TrashButton.SIZE && clear.getPreferredSize().height == TrashButton.SIZE,
                    "clear trash button is small 28x28");
            check(clear.getToolTipText() != null && clear.getToolTipText().contains("Очистить список"),
                    "clear trash button tooltip explains deletion");

            card.setSize(810, 500);
            applySelectedWidth(card, 810);
            layoutTree(card);
            java.awt.Rectangle wideTitle = new java.awt.Rectangle(absX(title), absY(title),
                    title.getWidth(), title.getHeight());
            java.awt.Rectangle wideClear = new java.awt.Rectangle(absX(clear), absY(clear),
                    clear.getWidth(), clear.getHeight());
            check(!wideTitle.intersects(wideClear), "wide header title and clear do not overlap");
            check(wideClear.x > wideTitle.x, "wide header clear button is to the right of title");
            eq(TrashButton.SIZE, clear.getWidth(), "wide clear button width 28");
            eq(TrashButton.SIZE, clear.getHeight(), "wide clear button height 28");
            int wideHeaderHeight = wideClear.y + wideClear.height - wideTitle.y;

            card.setSize(330, 500);
            applySelectedWidth(card, 330);
            layoutTree(card);
            java.awt.Rectangle narrowTitle = new java.awt.Rectangle(absX(title), absY(title),
                    title.getWidth(), title.getHeight());
            java.awt.Rectangle narrowClear = new java.awt.Rectangle(absX(clear), absY(clear),
                    clear.getWidth(), clear.getHeight());
            check(!narrowTitle.intersects(narrowClear), "narrow 330 header title and clear do not overlap");
            check(narrowClear.x > narrowTitle.x, "narrow 330 clear trash button stays to the right of title");
            check(Math.abs(narrowClear.y - narrowTitle.y) <= 4,
                    "narrow 330 clear trash button stays pinned to top same row: "
                            + narrowTitle.y + " vs " + narrowClear.y);
            check(title.getWidth() >= title.getPreferredSize().width,
                    "narrow 330 title fits fully without wrapping: " + title.getWidth()
                            + " >= " + title.getPreferredSize().width);
            int narrowHeaderHeight = narrowClear.y + narrowClear.height - narrowTitle.y;
            eq(wideHeaderHeight, narrowHeaderHeight, "narrow header keeps same single-row height as wide");
            int measured330 = card.preferredHeightForWidth(330);
            check(measured330 > 0, "measured height includes narrow header: " + measured330);
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testDialogCardSync() throws IOException {
        Harness h = freshLegacy();
        try {
            ColorPickerController c = h.controller;
            ColorPickerCard dialogColor = new ColorPickerCard(c);
            PaletteCard dialogPalette = new PaletteCard(PALETTE_SERVICE.all());
            dialogPalette.setOnColorChanged(c::onPaletteColorPicked);
            AssignmentCard dialogAssignment = new AssignmentCard(c.viewModel());
            CardWindowsHost.syncCardWindows(dialogColor, dialogPalette, dialogAssignment, c.viewModel());

            List<JTextField> fields = new ArrayList<>();
            collectComponents(dialogColor, JTextField.class, fields);
            JTextField hexField = fieldByTooltip(fields, "HEX");
            List<HexagonalColorPicker> hexes = new ArrayList<>();
            collectComponents(dialogColor, HexagonalColorPicker.class, hexes);
            HexagonalColorPicker hex = hexes.get(0);
            HsvColor hsv = new HsvColor(212f, 0.41f, 0.63f);
            int[] rgb = hsv.toRgb();
            AppColor color = AppColor.rgb(rgb[0], rgb[1], rgb[2]);
            c.onPickerColorChanged(color, hsv.hue(), hsv.saturation() * 100f, hsv.value() * 100f);
            ColorPickerViewModel vm = c.viewModel();
            CardWindowsHost.syncCardWindows(dialogColor, dialogPalette, dialogAssignment, vm);
            eq(vm.editedColor().hex(), hexField.getText(), "dialog color card HEX field synced");
            check(hex.selectedColor().sameRgb(vm.editedColor()), "dialog color card hex picker color synced");
            check(Math.abs(hex.selectedHsv().hue() - vm.hsv().hue()) < 1.0f, "dialog color card HSV hue synced");
            check(dialogPalette.selectedColor().sameRgb(vm.editedColor()), "dialog palette color synced");

            int saves = h.repo.saves;
            dialogPalette.setSize(792, dialogPalette.preferredHeightForWidth(792));
            layoutTree(dialogPalette);
            List<PaletteSwatch> swatches = new ArrayList<>();
            collectComponents(dialogPalette, PaletteSwatch.class, swatches);
            PaletteSwatch targetSwatch = swatches.get(5);
            dispatchClick(targetSwatch, PaletteSwatch.WIDTH / 2, PaletteSwatch.HEIGHT / 2);
            check(h.repo.saves > saves, "dialog palette click goes to controller onPaletteColorPicked");
            vm = c.viewModel();
            CardWindowsHost.syncCardWindows(dialogColor, dialogPalette, dialogAssignment, vm);
            eq(vm.editedColor().hex(), hexField.getText(), "dialog color card synced after dialog palette click");
            check(hex.selectedColor().sameRgb(vm.editedColor()), "dialog hex picker synced after palette click");
            check(dialogPalette.selectedColor().sameRgb(vm.editedColor()), "dialog palette keeps picked color");

            AppColor added = AppColor.rgb(11, 22, 33);
            c.onPickerColorChanged(added, 200f, 40f, 50f);
            c.onAddCurrentClicked();
            vm = c.viewModel();
            CardWindowsHost.syncCardWindows(dialogColor, dialogPalette, dialogAssignment, vm);
            List<WindowTile> tiles = new ArrayList<>();
            collectComponents(dialogAssignment, WindowTile.class, tiles);
            eq(44, tiles.size(), "dialog assignment has 44 window tiles");
            String expectedHex = vm.assignment().get(0).color().hex();
            check(tiles.get(0).getToolTipText() != null && tiles.get(0).getToolTipText().contains(expectedHex),
                    "dialog assignment tile synced to first view-model cycle color " + expectedHex);

            c.onSelectedSwatchClicked(0);
            dispatchClick(targetSwatch, PaletteSwatch.WIDTH / 2, PaletteSwatch.HEIGHT / 2);
            vm = c.viewModel();
            eq(5, vm.highlight().paletteIndex(), "vm highlight palette index 5 for SMALL preset 5");
            eq(44, vm.highlight().highlightedWindows().size(), "vm highlight all 44 windows of single cycle color");
            CardWindowsHost.syncCardWindows(dialogColor, dialogPalette, dialogAssignment, vm);
            eq(5, dialogPalette.highlightedPresetIndex(), "dialog palette highlighted preset synced");
            check(swatches.get(5).isSelected(), "dialog swatch 5 selected from view-model highlight");
            for (int i = 0; i < swatches.size(); i++) {
                eq(i == 5, swatches.get(i).isSelected(), "dialog swatch selection matches highlight, index " + i);
            }
            for (int i = 0; i < tiles.size(); i++) {
                check(tiles.get(i).isSelected(), "dialog tile highlighted from view-model, window " + (i + 1));
            }

            CardWindowHost paletteHost = new CardWindowHost(null, "Палитра проекта", dialogPalette);
            CardWindowHost assignmentHost = new CardWindowHost(null, "Назначение цветов окон 1–44", dialogAssignment);
            paletteHost.setOpen(true);
            assignmentHost.setOpen(true);
            paletteHost.setOpen(false);
            assignmentHost.setOpen(false);
            CardWindowsHost.syncCardWindows(dialogColor, dialogPalette, dialogAssignment, vm);
            eq(5, dialogPalette.highlightedPresetIndex(), "dialog palette highlight kept while host closed");
            check(swatches.get(5).isSelected(), "dialog swatch selection kept while host closed");
            check(tiles.get(0).isSelected() && tiles.get(43).isSelected(),
                    "dialog tile selection kept while host closed");
            paletteHost.setOpen(true);
            assignmentHost.setOpen(true);
            CardWindowsHost.syncCardWindows(dialogColor, dialogPalette, dialogAssignment, vm);
            eq(5, dialogPalette.highlightedPresetIndex(), "dialog palette highlight kept after host reopen");
            check(swatches.get(5).isSelected(), "dialog swatch selection kept after host reopen");
            check(tiles.get(0).isSelected() && tiles.get(43).isSelected(),
                    "dialog tile selection kept after host reopen");
            paletteHost.dispose();
            assignmentHost.dispose();
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testCardWindowsHostExtraction() throws IOException {
        Harness h = fresh();
        try {
            check(GraphicsEnvironment.isHeadless(), "self-test runs in true headless mode");
            ColorPickerController c = h.controller;
            ColorPickerViewModel vm = c.viewModel();
            CardWindowsHost host = new CardWindowsHost(null, c, vm, true);
            check(host.dialogColorCard() != null && host.dialogPaletteCard() != null
                    && host.dialogAssignmentCard() != null, "three dialog duplicate cards created");
            check(host.colorDetailHost() != null && host.paletteWindowHost() != null
                    && host.assignmentWindowHost() != null, "three card window hosts created");
            check(!host.isDetailsOpen() && !host.isPaletteOpen() && !host.isAssignmentOpen(),
                    "all card windows start closed");

            List<Boolean> detailsEvents = new ArrayList<>();
            List<Boolean> paletteEvents = new ArrayList<>();
            List<Boolean> assignmentEvents = new ArrayList<>();
            host.setOnDetailsOpenChanged(detailsEvents::add);
            host.setOnPaletteOpenChanged(paletteEvents::add);
            host.setOnAssignmentOpenChanged(assignmentEvents::add);

            host.toggleDetailsWindow();
            check(host.isDetailsOpen(), "toggleDetailsWindow opens details host");
            check(host.colorDetailHost().isWindowInitialized(),
                    "headless details host marks window initialized on open");
            eq(0, Window.getWindows().length, "headless details window creates no native windows");
            eq(List.of(true), detailsEvents, "details open event fired once");
            host.toggleDetailsWindow();
            check(!host.isDetailsOpen(), "second toggleDetailsWindow closes details host");
            eq(List.of(true, false), detailsEvents, "details close event fired");
            host.setDetailsOpen(true);
            host.colorDetailHost().closeRequested();
            check(!host.isDetailsOpen(), "closeRequested on owned host closes through same path");
            eq(List.of(true, false, true, false), detailsEvents, "closeRequested fires close event once");

            host.setPaletteOpen(true);
            check(host.isPaletteOpen(), "setPaletteOpen(true) opens palette window");
            check(host.paletteWindowHost().isWindowInitialized(),
                    "headless palette host marks window initialized on open");
            eq(0, Window.getWindows().length, "headless palette window creates no native windows");
            eq(List.of(true), paletteEvents, "palette open event fired once");
            host.setPaletteOpen(true);
            eq(List.of(true), paletteEvents, "repeated palette open is idempotent");
            host.togglePaletteWindow();
            check(!host.isPaletteOpen(), "togglePaletteWindow closes palette window");
            eq(List.of(true, false), paletteEvents, "palette close event fired");
            host.toggleAssignmentWindow();
            check(host.isAssignmentOpen(), "toggleAssignmentWindow opens assignment window");
            check(host.assignmentWindowHost().isWindowInitialized(),
                    "headless assignment host marks window initialized on open");
            eq(0, Window.getWindows().length, "headless assignment window creates no native windows");
            eq(List.of(true), assignmentEvents, "assignment open event fired once");
            host.setAssignmentOpen(false);
            check(!host.isAssignmentOpen(), "setAssignmentOpen(false) closes assignment window");
            eq(List.of(true, false), assignmentEvents, "assignment close event fired");

            host.setPaletteOpen(true);
            host.setAssignmentOpen(true);
            host.setDetailsOpen(true);
            host.closeUnavailable(true, true, true);
            check(host.isPaletteOpen() && host.isAssignmentOpen() && host.isDetailsOpen(),
                    "closeUnavailable keeps all allowed windows open");
            host.closeUnavailable(false, true, false);
            check(!host.isPaletteOpen() && host.isAssignmentOpen() && !host.isDetailsOpen(),
                    "closeUnavailable closes only unavailable palette/details windows");
            eq(List.of(true, false, true, false), paletteEvents, "palette close via layout policy fires event");
            host.closeUnavailable(false, false, false);
            check(!host.isAssignmentOpen(), "closeUnavailable closes unavailable assignment window");
            eq(List.of(true, false, true, false), assignmentEvents, "assignment close via layout policy fires event");

            host.setPaletteOpen(true);
            host.setAssignmentOpen(true);
            host.setDetailsOpen(true);
            int dBefore = detailsEvents.size();
            int pBefore = paletteEvents.size();
            int aBefore = assignmentEvents.size();
            eq(0, Window.getWindows().length,
                    "headless card windows host opens all three windows without native windows");
            host.dispose();
            check(!host.isDetailsOpen() && !host.isPaletteOpen() && !host.isAssignmentOpen(),
                    "dispose closes all card windows");
            eq(dBefore, detailsEvents.size(), "dispose does not fire details open listener");
            eq(pBefore, paletteEvents.size(), "dispose does not fire palette open listener");
            eq(aBefore, assignmentEvents.size(), "dispose does not fire assignment open listener");
            eq(0, Window.getWindows().length, "headless card windows host disposes without native windows");

            HsvColor pickedHsv = new HsvColor(20f, 0.7f, 0.8f);
            int[] pickedRgb = pickedHsv.toRgb();
            AppColor picked = AppColor.rgb(pickedRgb[0], pickedRgb[1], pickedRgb[2]);
            c.onPickerColorChanged(picked, pickedHsv.hue(),
                    pickedHsv.saturation() * 100f, pickedHsv.value() * 100f);
            vm = c.viewModel();
            host.sync(vm);
            List<JTextField> fields = new ArrayList<>();
            collectComponents(host.dialogColorCard(), JTextField.class, fields);
            JTextField hexField = fieldByTooltip(fields, "HEX");
            eq(vm.editedColor().hex(), hexField.getText(), "host sync updates dialog color HEX field");
            check(host.dialogPaletteCard().selectedColor().sameRgb(vm.editedColor()),
                    "host sync updates dialog palette color");
            c.onAddCurrentClicked();
            vm = c.viewModel();
            host.sync(vm);
            List<WindowTile> tiles = new ArrayList<>();
            collectComponents(host.dialogAssignmentCard(), WindowTile.class, tiles);
            eq(44, tiles.size(), "host dialog assignment has 44 tiles");
            String expectedHex = vm.assignment().get(0).color().hex();
            check(tiles.get(0).getToolTipText() != null && tiles.get(0).getToolTipText().contains(expectedHex),
                    "host sync updates dialog assignment tile tooltip " + expectedHex);

            CardWindowsHost noAssignment = new CardWindowsHost(null, c, c.viewModel(), false);
            check(noAssignment.dialogAssignmentCard() == null && noAssignment.assignmentWindowHost() == null,
                    "disabled assignment variant creates no assignment dialog");
            noAssignment.toggleAssignmentWindow();
            noAssignment.setAssignmentOpen(true);
            check(!noAssignment.isAssignmentOpen(), "disabled assignment variant toggle is no-op");
            noAssignment.sync(c.viewModel());
            noAssignment.closeUnavailable(false, false, false);
            noAssignment.dispose();
            eq(0, Window.getWindows().length,
                    "headless disabled assignment variant creates no native windows");
            check(noAssignment.dialogColorCard() != null && noAssignment.dialogPaletteCard() != null,
                    "disabled assignment variant keeps color/palette dialogs usable");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testWindowBoundsControllerStartupAndDockPlans() {
        Rectangle screen = new Rectangle(0, 0, 1728, 1117);
        Insets insets = new Insets(38, 0, 0, 0);
        int decoW = 16;
        int decoH = 38;
        int[] args = new int[3];
        WindowBoundsController.LayoutMinimum dockedMin = (d, w, h) -> {
            args[0] = d ? 1 : 0;
            args[1] = w;
            args[2] = h;
            return 900;
        };
        WindowBoundsController.BoundsPlan dockedDefault = WindowBoundsController.startupBounds(true, null,
                screen, insets, decoW, decoH, 1634, 973, 828, 1051, dockedMin);
        eq(new Rectangle(39, 44, 1650, 1011), dockedDefault.bounds(),
                "docked startup uses full docked content centered in work area");
        eq(886, dockedDefault.minWindowWidth(), "docked startup minimum width 870+deco");
        eq(938, dockedDefault.minWindowHeight(), "docked startup minimum height minContentH+deco");
        eq(1, args[0], "docked startup measures docked layout");
        eq(1634, args[1], "docked startup measures content width");
        eq(973, args[2], "docked startup measures content height");

        WindowBoundsController.BoundsPlan savedDocked = WindowBoundsController.startupBounds(true,
                new Rectangle(200, 100, 1600, 900), screen, insets, decoW, decoH, 1634, 973, 828, 1051,
                (d, w, h) -> {
                    args[0] = d ? 1 : 0;
                    args[1] = w;
                    args[2] = h;
                    return 800;
                });
        eq(new Rectangle(128, 100, 1600, 900), savedDocked.bounds(),
                "docked saved bounds restored and clamped to screen right edge");
        eq(886, savedDocked.minWindowWidth(), "docked saved plan keeps minimum width");
        eq(838, savedDocked.minWindowHeight(), "docked saved plan minimum from measured content");
        eq(1, args[0], "docked saved plan measures docked layout");
        eq(1584, args[1], "docked saved plan measures content width from saved window width");
        eq(862, args[2], "docked saved plan measures content height from saved window height");

        WindowBoundsController.BoundsPlan smallSaved = WindowBoundsController.startupBounds(true,
                new Rectangle(-500, -300, 900, 600), screen, insets, decoW, decoH, 1634, 973, 828, 1051,
                (d, w, h) -> {
                    args[0] = d ? 1 : 0;
                    args[1] = w;
                    args[2] = h;
                    return 800;
                });
        eq(new Rectangle(0, 0, 900, 838), smallSaved.bounds(),
                "saved bounds below minimum expand to minimum height and clamp to screen origin");
        eq(884, args[1], "minimum width target drives content width measurement");
        eq(562, args[2], "saved height minus decorations drives content height measurement");

        WindowBoundsController.BoundsPlan compactDefault = WindowBoundsController.startupBounds(false, null,
                screen, insets, decoW, decoH, 1634, 973, 828, 1051,
                (d, w, h) -> {
                    args[0] = d ? 1 : 0;
                    args[1] = w;
                    args[2] = h;
                    return 700;
                });
        eq(new Rectangle(442, 38, 844, 1089), compactDefault.bounds(),
                "compact startup centered in usable width and pinned below menu bar");
        eq(382, compactDefault.minWindowWidth(), "compact startup minimum width 366+deco");
        eq(738, compactDefault.minWindowHeight(), "compact startup minimum height minContentH+deco");
        eq(0, args[0], "compact startup measures compact layout");
        eq(828, args[1], "compact startup measures compact content width");
        eq(1051, args[2], "compact startup measures compact content height");

        WindowBoundsController.BoundsPlan savedCompact = WindowBoundsController.startupBounds(false,
                new Rectangle(5000, 3000, 900, 600), screen, insets, decoW, decoH, 1634, 973, 828, 1051,
                (d, w, h) -> {
                    args[0] = d ? 1 : 0;
                    args[1] = w;
                    args[2] = h;
                    return 700;
                });
        eq(new Rectangle(828, 379, 900, 738), savedCompact.bounds(),
                "compact saved bounds clamp to screen bottom-right and expand to minimum height");
        eq(0, args[0], "compact saved plan measures compact layout");
        eq(884, args[1], "compact saved plan measures content width from saved width minimum");
        eq(562, args[2], "compact saved plan measures content height from saved height");

        WindowBoundsController.BoundsPlan savedFitPreferred = WindowBoundsController.startupBounds(true,
                new Rectangle(95, 52, 992, 780), screen, insets, decoW, decoH, 1634, 973, 828, 1051,
                (d, w, h) -> 800, true);
        eq(new Rectangle(95, 52, 992, 838), savedFitPreferred.bounds(),
                "screenFitPreferred still restores saved bounds instead of replacing them with screen plan");
        eq(886, savedFitPreferred.minWindowWidth(), "screenFitPreferred restored plan keeps minimum width");
        eq(838, savedFitPreferred.minWindowHeight(), "screenFitPreferred restored plan keeps measured minimum");

        WindowBoundsController.LayoutMinimum dockMin = (d, w, h) -> {
            args[0] = d ? 1 : 0;
            args[1] = w;
            args[2] = h;
            return d ? 850 : 700;
        };
        WindowBoundsController.BoundsPlan dockPlan = WindowBoundsController.dockedBounds(screen,
                new Rectangle(100, 50, 900, 700), new Rectangle(200, 100, 1650, 1011),
                new Rectangle(39, 44, 1650, 1011), 1634, 973, decoW, decoH, dockMin);
        eq(new Rectangle(78, 100, 1650, 1011), dockPlan.bounds(),
                "dock plan uses remembered docked bounds clamped to screen and minimum");
        eq(886, dockPlan.minWindowWidth(), "dock plan minimum width");
        eq(888, dockPlan.minWindowHeight(), "dock plan minimum height from content minimum");
        eq(1, args[0], "dock plan measures docked layout");
        eq(1634, args[1], "dock plan measures content width of remembered window");
        eq(973, args[2], "dock plan measures content height of remembered window");

        WindowBoundsController.BoundsPlan dockFallback = WindowBoundsController.dockedBounds(screen,
                new Rectangle(100, 50, 900, 700), null, null, 1634, 973, decoW, decoH, dockMin);
        eq(new Rectangle(78, 50, 1650, 1011), dockFallback.bounds(),
                "dock plan without remembered/default target starts from current position and full docked content");

        WindowBoundsController.BoundsPlan compactPlan = WindowBoundsController.compactBounds(screen,
                new Rectangle(500, 1000, 1650, 800), 828, 1051, decoW, decoH, dockMin);
        eq(new Rectangle(500, 28, 844, 1089), compactPlan.bounds(),
                "compact plan uses current position, compact content size and screen clamp");
        eq(382, compactPlan.minWindowWidth(), "compact plan minimum width");
        eq(738, compactPlan.minWindowHeight(), "compact plan minimum height");
        eq(0, args[0], "compact plan measures compact layout");
        eq(828, args[1], "compact plan measures compact content width");
        eq(1051, args[2], "compact plan measures compact content height");
    }

    private void testWindowBoundsHostLifecycle() throws Exception {
        FakeDockRepository repo = new FakeDockRepository();
        repo.screenId = "Color LCD";
        StubGraphicsDevice firstDevice = new StubGraphicsDevice("Color LCD");
        StubGraphicsConfiguration firstConfig = new StubGraphicsConfiguration(firstDevice,
                new Rectangle(0, 0, 1728, 1117));
        firstDevice.attach(firstConfig);
        StubGraphicsDevice secondDevice = new StubGraphicsDevice("DELL");
        StubGraphicsConfiguration secondConfig = new StubGraphicsConfiguration(secondDevice,
                new Rectangle(1728, 0, 2560, 1440));
        secondDevice.attach(secondConfig);
        StubWindow win = new StubWindow(new Rectangle(50, 40, 900, 700), firstConfig);
        WindowBoundsHost host = new WindowBoundsHost(win, repo);
        int[] args = new int[3];

        WindowBoundsController.BoundsPlan startup = host.planStartup(true, 16, 38, 1634, 973, 828, 1051,
                (d, w, h) -> {
                    args[0] = d ? 1 : 0;
                    args[1] = w;
                    args[2] = h;
                    return d ? 900 : 800;
                });
        eq(new Rectangle(39, 6, 1650, 1011), startup.bounds(),
                "host startup docked bounds centered in screen without saved bounds");
        eq(886, startup.minWindowWidth(), "host startup returns docked minimum width");
        eq(938, startup.minWindowHeight(), "host startup returns minimum height from layout");
        eq(1, args[0], "host startup measures docked layout");
        eq(1634, args[1], "host startup passes docked content width");
        eq(973, args[2], "host startup passes docked content height");
        eq(1, repo.screenSaves, "host startup saves chosen screen id");
        eq("Color LCD", repo.screenId, "host startup saved screen id matches window screen");

        host.persistScreenId();
        eq(1, repo.screenSaves, "persistScreenId does not rewrite unchanged screen");
        win.configuration = secondConfig;
        host.persistScreenId();
        eq(2, repo.screenSaves, "moving to another screen saves its id");
        eq("DELL", repo.screenId, "saved screen id follows the new screen");
        host.persistScreenId();
        eq(2, repo.screenSaves, "repeated persistScreenId on same new screen is idempotent");

        win.setBounds(new Rectangle(120, 90, 1000, 800));
        host.saveNow();
        eq(1, repo.boundsSaves, "saveNow writes current window bounds once");
        eq(new WindowBounds(120, 90, 1000, 800), repo.bounds, "saveNow persists exact current bounds");

        host.scheduleSave(false);
        Thread.sleep(450);
        eq(1, repo.boundsSaves, "scheduleSave(false) does not save bounds");
        win.setBounds(new Rectangle(130, 90, 1000, 800));
        host.scheduleSave(true);
        host.scheduleSave(true);
        long deadline = System.currentTimeMillis() + 1500;
        while (repo.boundsSaves < 2 && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        eq(2, repo.boundsSaves, "debounced scheduleSave saves once after coalescing restarts");
        eq(new WindowBounds(130, 90, 1000, 800), repo.bounds, "debounced save persists latest bounds");
        long stopDeadline = System.currentTimeMillis() + 400;
        while (System.currentTimeMillis() < stopDeadline && repo.boundsSaves == 2) {
            win.setBounds(new Rectangle(140, 90, 1000, 800));
            host.scheduleSave(true);
            host.stopDebounce();
            Thread.sleep(450);
        }
        eq(new WindowBounds(130, 90, 1000, 800), repo.bounds, "stopDebounce cancels pending bounds save");
        eq(WindowBoundsController.SAVE_DELAY_MS, 350, "bounds save debounce delay 350 ms");

        win.configuration = firstConfig;
        win.setBounds(new Rectangle(200, 100, 1000, 800));
        WindowBoundsController.LayoutMinimum min = (d, w, h) -> {
            args[0] = d ? 1 : 0;
            args[1] = w;
            args[2] = h;
            return d ? 900 : 800;
        };
        WindowBoundsController.BoundsPlan compact = host.planCompact(true, 16, 38, 828, 1051, min);
        eq(new Rectangle(200, 28, 844, 1089), compact.bounds(),
                "host compact plan uses current position, compact content and screen clamp");
        eq(382, compact.minWindowWidth(), "host compact plan returns minimum width");
        eq(838, compact.minWindowHeight(), "host compact plan returns minimum height");
        eq(0, args[0], "host compact plan measures compact layout");
        eq(828, args[1], "host compact plan passes compact content width");
        eq(1051, args[2], "host compact plan passes compact content height");
        win.setBounds(compact.bounds());
        WindowBoundsController.BoundsPlan docked = host.planDocked(16, 38, 1634, 973, min);
        eq(new Rectangle(200, 100, 1000, 938), docked.bounds(),
                "host dock plan restores remembered docked size at saved position and clamps minimum");
        eq(886, docked.minWindowWidth(), "host dock plan returns minimum width");
        eq(938, docked.minWindowHeight(), "host dock plan returns minimum height");
        eq(1, args[0], "host dock plan measures docked layout");
        eq(984, args[1], "host dock plan measures remembered content width");
        eq(762, args[2], "host dock plan measures remembered content height");
        win.setBounds(new Rectangle(10, 20, 900, 700));
        host.planCompact(false, 16, 38, 828, 1051, min);
        win.setBounds(new Rectangle(200, 100, 1000, 800));
        WindowBoundsController.BoundsPlan dockedAgain = host.planDocked(16, 38, 1634, 973, min);
        eq(new Rectangle(200, 100, 1000, 938), dockedAgain.bounds(),
                "planCompact(false) keeps previously remembered docked bounds");
        host.stopDebounce();
    }

    private void testWindowBoundsHostHiDpiScreenBounds() {
        FakeDockRepository repo = new FakeDockRepository();
        repo.screenId = "HiDPI";
        StubGraphicsDevice device = new StubGraphicsDevice("HiDPI");
        StubGraphicsConfiguration config = new StubGraphicsConfiguration(device,
                new Rectangle(0, 0, 2560, 1440), 1.5);
        device.attach(config);
        StubWindow win = new StubWindow(new Rectangle(0, 0, 1400, 1000), config);
        WindowBoundsHost host = new WindowBoundsHost(win, repo);
        WindowBoundsController.LayoutMinimum min = (d, w, h) -> 800;
        WindowBoundsController.BoundsPlan centered = host.planStartup(true, 16, 38, 1634, 973, 828, 1051, min);
        eq(new Rectangle(455, 6, 1650, 1011), centered.bounds(),
                "HiDPI no saved bounds centered in logical 2560x1440 screen, not double-scaled 1707x960");
        repo.bounds = new WindowBounds(300, 120, 1400, 1000);
        WindowBoundsController.BoundsPlan restored = host.planStartup(true, 16, 38, 1634, 973, 828, 1051, min);
        eq(new Rectangle(300, 120, 1400, 1000), restored.bounds(),
                "HiDPI saved bounds restore Y=120 in logical screen coordinates");
        eq(886, restored.minWindowWidth(), "HiDPI restored plan keeps docked minimum width");
        eq(838, restored.minWindowHeight(), "HiDPI restored plan keeps measured minimum height");
        repo.bounds = new WindowBounds(1200, 700, 1400, 1000);
        WindowBoundsController.BoundsPlan clamped = host.planStartup(true, 16, 38, 1634, 973, 828, 1051, min);
        eq(new Rectangle(1160, 440, 1400, 1000), clamped.bounds(),
                "HiDPI saved bounds clamp to logical screen edges (2560-1400, 1440-1000)");
    }


    private void testScreenFitPlan() {
        ColorPickerLayoutState.ScreenFit mac = ColorPickerLayoutState.screenFit(true,
                1512, 944, 0, 28, 1634, 973, 862);
        check(mac.active(), "1512x982 logical screen (944 usable) activates screen-fit");
        eq(1512, mac.contentW(), "screen-fit width equals screen width 1512");
        eq(862, mac.contentH(), "screen-fit height is compact full tables");
        ColorPickerLayoutState.ScreenFit wide = ColorPickerLayoutState.screenFit(true,
                1728, 1079, 0, 28, 1634, 973, 862);
        check(!wide.active(), "1728x1117 (1079 usable) fits natural content, no compact needed");
        eq(1634, wide.contentW(), "natural width kept on large screen");
        eq(973, wide.contentH(), "natural height kept on large screen");
        ColorPickerLayoutState.ScreenFit wideShort = ColorPickerLayoutState.screenFit(true,
                1728, 944, 0, 28, 1634, 973, 862);
        check(wideShort.active(), "1728x982 is wide but short: compact spacing with natural width");
        eq(1634, wideShort.contentW(), "wide short screen keeps natural 1634 width");
        eq(862, wideShort.contentH(), "wide short screen uses compact height 862");
        ColorPickerLayoutState.ScreenFit small1200 = ColorPickerLayoutState.screenFit(true,
                1200, 762, 0, 28, 1634, 973, 862);
        check(!small1200.active(), "1200x800 is too narrow for full controls, legacy degradation");
        ColorPickerLayoutState.ScreenFit tiny = ColorPickerLayoutState.screenFit(true,
                800, 562, 0, 28, 1634, 973, 862);
        check(!tiny.active(), "800x600 is too small for full controls");
        ColorPickerLayoutState.ScreenFit short1366 = ColorPickerLayoutState.screenFit(true,
                1366, 730, 0, 28, 1634, 973, 862);
        check(!short1366.active(), "1366x768 lacks height for compact all-controls plan");
        ColorPickerLayoutState.ScreenFit portrait = ColorPickerLayoutState.screenFit(true,
                1000, 1300, 0, 28, 1634, 973, 862);
        check(!portrait.active(), "narrow portrait screen cannot fit 1332 full-controls width");
        ColorPickerLayoutState.ScreenFit compact = ColorPickerLayoutState.screenFit(false,
                1512, 944, 0, 28, 828, 1051, 1075);
        check(!compact.active(), "undocked compact mode never uses screen-fit split");
        eq(828, compact.contentW(), "undocked keeps compact content width");
    }

    private void testSplitWidthsAndSolve() {
        ColorPickerLayoutState.Widths split = ColorPickerLayoutState.splitWidths(1512, 688);
        eq(688, split.leftCell(), "screen-fit split left cell 688");
        eq(810, split.rightCell(), "screen-fit split right cell 810");
        eq(792, split.tablesWidth(), "screen-fit split keeps full tables 792");
        eq(670, split.viewWidth(), "screen-fit split shrinks view to 670");
        ColorPickerLayoutState.Widths minView = ColorPickerLayoutState.splitWidths(1512, 100);
        eq(508, minView.leftCell(), "left cell clamps to view min 490 + inset 18");
        eq(990, minView.rightCell(), "right cell gets remainder");
        eq(972, minView.tablesWidth(), "right tables absorb extra width");
        eq(490, minView.viewWidth(), "view width clamps at 490");
        ColorPickerLayoutState.Widths minTables = ColorPickerLayoutState.splitWidths(1512, 5000);
        eq(1150, minTables.leftCell(), "left cell clamps to leave right minimum cell 348");
        eq(348, minTables.rightCell(), "right cell clamps at minimum");
        eq(330, minTables.tablesWidth(), "tables clamp at 330");
        eq(1132, minTables.viewWidth(), "view takes all remaining width");
        ColorPickerLayoutState.Widths minWindow = ColorPickerLayoutState.splitWidths(870, 999);
        eq(508, minWindow.leftCell(), "min window left cell 508");
        eq(348, minWindow.rightCell(), "min window right cell 348");
        eq(330, minWindow.tablesWidth(), "min window tables 330");
        eq(490, minWindow.viewWidth(), "min window view 490");
        eq(601, ColorPickerLayoutState.screenFitSplitLeftCell(1512), "screen-fit default left cell 601 for 1512");

        ColorPickerLayoutState.Input fullInput = new ColorPickerLayoutState.Input(true,
                1512, 910, 30, 78, 258, 194, 173, 225, true, false);
        ColorPickerLayoutState.Result withSplit = ColorPickerLayoutState.solve(fullInput, 688);
        eq(ColorPickerLayoutState.Mode.FULL, withSplit.mode(), "split keeps FULL color card at tables 792");
        check(!withSplit.fallback(), "split layout fits all four compact cards without fallback");
        eq(792, withSplit.widths().tablesWidth(), "split result tables width 792");
        eq(670, withSplit.widths().viewWidth(), "split result view width 670");
        check(withSplit.showPalette() && withSplit.showAssignment(),
                "palette and assignment cards visible with split");
        ColorPickerLayoutState.Result withoutSplit = ColorPickerLayoutState.solve(fullInput);
        eq(ColorPickerLayoutState.Mode.NO_DETAILS, withoutSplit.mode(),
                "auto policy at width 1512 degrades color card to NO_DETAILS");
        check(withoutSplit.fallback(), "auto policy at width 1512 hides palette/assignment behind fallback");
        eq(670, withoutSplit.widths().tablesWidth(), "auto policy tables width 670 at 1512");
        eq(792, withoutSplit.widths().viewWidth(), "auto policy keeps view 792 at 1512");
    }

    private void testCompactSpacing() throws IOException {
        Harness h = fresh();
        try {
            ColorTablesHost tables = new ColorTablesHost(h.controller, h.controller.viewModel(),
                    () -> { }, () -> { }, () -> { });
            eq(925, tables.tablesHeightForWidth(792), "normal tables height at 792 remains 925");
            check(!tables.isCompactSpacing(), "normal spacing by default");
            tables.setCompactSpacing(true);
            check(tables.isCompactSpacing(), "compact spacing enabled");
            eq(258, tables.colorPickerCard().preferredHeightForWidth(792), "compact color card 258");
            eq(194, tables.selectedColorsCard().preferredHeightForWidth(792), "compact selected card 194");
            eq(173, tables.paletteCard().preferredHeightForWidth(792), "compact palette card 173");
            eq(225, tables.assignmentCard().preferredHeightForWidth(792), "compact assignment card 225");
            eq(862, tables.tablesHeightForWidth(792), "compact tables height at 792 is 862");
            check(tables.colorPickerCard().isCompactSpacing() && tables.selectedColorsCard().isCompactSpacing()
                            && tables.paletteCard().isCompactSpacing() && tables.assignmentCard().isCompactSpacing(),
                    "all cards report compact spacing");
            eq(ColorPickerLayoutState.Mode.FULL, tables.colorPickerCard().mode(),
                    "compact spacing keeps color card FULL");
            List<javax.swing.JLabel> paletteLabels = new ArrayList<>();
            collectComponents(tables.paletteCard(), javax.swing.JLabel.class, paletteLabels);
            check(paletteLabels.stream().anyMatch(l -> "Палитра проекта".equals(l.getText()) && l.isVisible()),
                    "compact palette keeps its title visible");
            List<javax.swing.JLabel> assignmentLabels = new ArrayList<>();
            collectComponents(tables.assignmentCard(), javax.swing.JLabel.class, assignmentLabels);
            check(assignmentLabels.stream().anyMatch(l -> "Назначение цветов окнам 1–44".equals(l.getText())
                            && l.isVisible()),
                    "compact assignment keeps title visible");
            List<TrashButton> selectedButtons = new ArrayList<>();
            collectComponents(tables.selectedColorsCard(), TrashButton.class, selectedButtons);
            check(selectedButtons.stream().anyMatch(b -> b.getToolTipText() != null
                            && b.getToolTipText().contains("Очистить список") && b.isVisible()),
                    "compact selected card keeps trash clear button visible");
            tables.setCompactSpacing(false);
            eq(925, tables.tablesHeightForWidth(792), "normal spacing restores tables height 925");
            eq(272, tables.colorPickerCard().preferredHeightForWidth(792), "normal color card restored to 272");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testScreenFitStartupOrchestrator() throws IOException {
        Harness h = fresh();
        try {
            ColorPickerViewModel vm = h.controller.viewModel();
            ColorTablesHost tables = new ColorTablesHost(h.controller, vm, () -> { }, () -> { }, () -> { });
            CardWindowsHost cards = new CardWindowsHost(null, h.controller, vm, true);
            FakeDockRepository repo = new FakeDockRepository();
            repo.screenId = "MacBook";
            StubGraphicsDevice device = new StubGraphicsDevice("MacBook");
            StubGraphicsConfiguration config = new StubGraphicsConfiguration(device,
                    new Rectangle(0, 0, 1512, 982));
            device.attach(config);
            StubWindow win = new StubWindow(new Rectangle(95, 52, 992, 780), config);
            JPanel root = new JPanel();
            StatusBarPanel status = new StatusBarPanel();
            StandDockHost dock = new StandDockHost(null, h.controller, vm, null, null);
            WindowBoundsHost bounds = new WindowBoundsHost(win, repo);
            WindowLayoutOrchestrator layout = new WindowLayoutOrchestrator(win, root, status, dock,
                    tables, cards, bounds, (w, hh) -> { });
            layout.setDecorations(0, 28);
            Rectangle usable = bounds.startupUsableBounds();
            eq(1512, usable.width, "stub screen work area width is logical 1512");
            check(usable.height >= 938 && usable.height <= 982,
                    "stub screen usable height leaves room for screen-fit window: " + usable.height);
            layout.prepareStartupLayout(usable);
            check(layout.screenFitActive(), "1512x982 startup activates screen-fit mode");
            check(layout.isCompactSpacing(), "screen-fit startup enables compact spacing");
            eq(1512, layout.dockedContentWidth(), "screen-fit content width fills usable width 1512");
            int fitContentH = layout.dockedContentHeight();
            check(fitContentH > 0 && fitContentH <= 954, "screen-fit content height fits 982-28: " + fitContentH);

            WindowBoundsController.BoundsPlan plan = bounds.planStartup(true, 0, 28,
                    layout.dockedContentWidth(), layout.dockedContentHeight(),
                    layout.compactContentWidth(), layout.compactContentHeight(),
                    layout::minContentHeight, layout.screenFitActive());
            check(plan.bounds().width <= 1512 && plan.bounds().height <= 982
                            && plan.bounds().x >= 0 && plan.bounds().y >= 0
                            && plan.bounds().x + plan.bounds().width <= 1512
                            && plan.bounds().y + plan.bounds().height <= 982,
                    "screen-fit window fits monitor area: " + plan.bounds());
            eq(1512, plan.bounds().width, "screen-fit window uses screen width 1512");
            check(plan.bounds().height < 973 + 28, "screen-fit window shorter than natural 1001");
            win.setBounds(plan.bounds());
            layout.finishStartup();

            JPanel center = layout.centerPanel();
            center.setSize(1512, fitContentH);
            center.doLayout();
            Component divider = center.getComponent(1);
            Component tablesPane = center.getComponent(2);
            eq(601, center.getComponent(0).getWidth(), "screen-fit default left column 601 (view 583)");
            eq(601, divider.getX(), "screen-fit divider sits at default x=601");
            eq(14, divider.getWidth(), "divider width 14");
            eq(615, tablesPane.getX(), "right tables pane starts at 615");
            eq(897, tablesPane.getWidth(), "right tables pane width 897");
            ((JPanel) tablesPane).doLayout();
            eq(879, tables.panel().getWidth(), "tables panel width 879 FULL");
            eq(ColorPickerLayoutState.Mode.FULL, tables.colorPickerCard().mode(),
                    "screen-fit startup shows FULL color card controls");
            check(tables.colorPickerCard().isVisible() && tables.selectedColorsCard().isVisible()
                            && tables.paletteCard().isVisible() && tables.assignmentCard().isVisible(),
                    "screen-fit startup shows all four cards (palette and assignment not collapsed)");
            check(!tables.fallbackPanel().isVisible(), "screen-fit startup hides fallback plaque");
            cards.dispose();
            dock.dispose();
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testScreenFitStartupRestoresSavedBounds() throws IOException {
        Harness h = fresh();
        try {
            ColorPickerViewModel vm = h.controller.viewModel();
            ColorTablesHost tables = new ColorTablesHost(h.controller, vm, () -> { }, () -> { }, () -> { });
            CardWindowsHost cards = new CardWindowsHost(null, h.controller, vm, true);
            FakeDockRepository repo = new FakeDockRepository();
            repo.screenId = "MacBook";
            repo.bounds = new WindowBounds(54, 61, 1360, 832);
            repo.dividerLeftCell = 601;
            StubGraphicsDevice device = new StubGraphicsDevice("MacBook");
            StubGraphicsConfiguration config = new StubGraphicsConfiguration(device,
                    new Rectangle(0, 0, 1512, 982));
            device.attach(config);
            StubWindow win = new StubWindow(new Rectangle(54, 61, 1360, 832), config);
            JPanel root = new JPanel();
            StatusBarPanel status = new StatusBarPanel();
            StandDockHost dock = new StandDockHost(null, h.controller, vm, null, null);
            WindowBoundsHost bounds = new WindowBoundsHost(win, repo);
            WindowLayoutOrchestrator layout = new WindowLayoutOrchestrator(win, root, status, dock,
                    tables, cards, bounds, (w, hh) -> { });
            layout.setDecorations(0, 28);
            Rectangle usable = bounds.startupUsableBounds();
            layout.prepareStartupLayout(usable);
            check(layout.screenFitActive(), "screen-fit mode detected on 1512 screen");
            check(layout.isCompactSpacing(), "screen-fit startup enables compact spacing");
            eq(601, layout.dividerLeftCellWidth(), "saved divider 601 loaded");
            WindowBoundsController.BoundsPlan plan = bounds.planStartup(true, 0, 28,
                    layout.dockedContentWidth(), layout.dockedContentHeight(),
                    layout.compactContentWidth(), layout.compactContentHeight(),
                    layout::minContentHeight, layout.screenFitActive());
            eq(new Rectangle(54, 61, 1360, 832), plan.bounds(),
                    "saved window bounds restored on repeat launch even with screen-fit available");
            check(plan.minWindowWidth() <= 1360 && plan.minWindowHeight() <= 832,
                    "saved bounds satisfy restored minimum: " + plan.minWindowWidth() + "x" + plan.minWindowHeight());
            win.setBounds(plan.bounds());
            layout.finishStartup();
            JPanel center = layout.centerPanel();
            center.setSize(1360, 832 - 28);
            center.doLayout();
            Component divider = center.getComponent(1);
            Component tablesPane = center.getComponent(2);
            eq(601, divider.getX(), "restored divider sits at persisted x=601");
            eq(14, divider.getWidth(), "restored divider width 14");
            eq(615, tablesPane.getX(), "tables pane starts after restored divider");
            eq(745, tablesPane.getWidth(), "right tables pane width 745 at saved 1360 width");
            ((JPanel) tablesPane).doLayout();
            eq(727, tables.panel().getWidth(), "tables width 727 from restored window and divider");
            eq(ColorPickerLayoutState.Mode.NO_DETAILS, tables.colorPickerCard().mode(),
                    "restored saved width reproduces NO_DETAILS degradation state");
            check(tables.colorPickerCard().isVisible() && tables.selectedColorsCard().isVisible(),
                    "restored state keeps color and selected cards visible");
            check(!tables.paletteCard().isVisible() && tables.assignmentCard().isVisible(),
                    "restored narrow width hides palette but keeps compressed assignment visible");
            eq(2, tables.fallbackPanel().buttons().size(),
                    "restored fallback plaque has palette/details buttons");
            eq(0, tables.selectedColorsCard().degradedLevel(Compressible.Axis.VERTICAL),
                    "restored layout has no unnecessary vertical degradation");
            cards.dispose();
            dock.dispose();
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testStagedHeightDegradationOrchestrator() throws IOException {
        Harness h = fresh();
        try {
            ColorPickerViewModel vm = h.controller.viewModel();
            ColorTablesHost tables = new ColorTablesHost(h.controller, vm, () -> { }, () -> { }, () -> { });
            int statusH = new StatusBarPanel().getPreferredSize().height;
            int headerH = new HeaderPanel().getPreferredSize().height;
            int gap = ColorPickerLayoutState.TABLES_GAP;
            int[] heights = tables.panel().measureHeights(792);
            check(heights.length >= 4, "measured color/selected/palette/assignment heights");
            int colorH = heights[0];
            int selectedH = heights[1];
            int paletteH = heights[2];
            int assignmentH = heights[3];
            int fullH = colorH + selectedH + paletteH + assignmentH + 3 * gap;
            int paletteOnlyPagerH = ColorPickerLayoutState.buttons(792, true, false, false).pagerHeight();
            int stage1Need = colorH + selectedH + assignmentH + paletteOnlyPagerH + 3 * gap;
            int twoButtonsPagerH = ColorPickerLayoutState.buttons(792, true, true, false).pagerHeight();
            int stage2Need = colorH + selectedH + twoButtonsPagerH + 2 * gap;

            ColorPickerLayoutState.Result full = tables.apply(true, 1634,
                    statusH + 18 + fullH + 50, statusH, headerH, false, 810);
            check(!full.fallback(), "tall frame keeps all cards visible");
            eq(0, tables.selectedColorsCard().degradedLevel(Compressible.Axis.VERTICAL),
                    "tall frame keeps selected card undegraded");

            int stage1WithDeficit = stage1Need - 30;
            ColorPickerLayoutState.Result staged = tables.apply(true, 1634,
                    statusH + 18 + stage1WithDeficit, statusH, headerH, false, 810);
            check(staged.heightFallback(), "height deficit triggers height fallback");
            check(!staged.showPalette(), "palette card collapsed first");
            check(staged.showAssignment(), "assignment card stays visible while selected card absorbs deficit");
            check(staged.showFallback(), "fallback plaque visible with palette button");
            eq(1, tables.fallbackPanel().buttons().size(), "only one palette button shown at first stage");
            eq(FallbackButtonsPanel.Kind.PALETTE, fallbackKind(tables, 0), "palette button shown alone");
            int selectedLevel = tables.selectedColorsCard().degradedLevel(Compressible.Axis.VERTICAL);
            check(selectedLevel >= 1 && selectedLevel < 5,
                    "selected card absorbs height deficit before assignment collapses: level " + selectedLevel);
            check(tables.selectedColorsCard().preferredHeightForWidth(792) < selectedH,
                    "selected card preferred height reduced by degradation");
            boolean sawCompressedAssignmentInline = false;
            int collapseH = -1;
            int assignmentLevelBeforeCollapse = 0;
            int selectedLevelBeforeCollapse = 0;
            for (int deficit = 0; deficit <= 500; deficit += 5) {
                int probeH = statusH + 18 + stage1Need - deficit;
                ColorPickerLayoutState.Result probe = tables.apply(true, 1634, probeH, statusH, headerH, false, 810);
                int aLevel = tables.assignmentCard().degradedLevel(Compressible.Axis.VERTICAL);
                if (probe.showAssignment() && aLevel >= 3) {
                    sawCompressedAssignmentInline = true;
                }
                if (!probe.showAssignment()) {
                    collapseH = probeH;
                    assignmentLevelBeforeCollapse = aLevel;
                    selectedLevelBeforeCollapse = tables.selectedColorsCard().degradedLevel(Compressible.Axis.VERTICAL);
                    break;
                }
            }
            check(sawCompressedAssignmentInline,
                    "assignment card compresses tiles vertically inline before collapsing into button");
            check(collapseH > 0, "deficit large enough collapses assignment into button");
            ColorPickerLayoutState.Result twoButtons = tables.apply(true, 1634, collapseH, statusH, headerH, false, 810);
            check(twoButtons.heightFallback(), "deeper deficit stays in height fallback");
            check(!twoButtons.showPalette() && !twoButtons.showAssignment(),
                    "palette and assignment both collapsed after their compression steps exhausted");
            check(twoButtons.showFallback(), "fallback plaque shows palette and assignment buttons");
            eq(2, tables.fallbackPanel().buttons().size(), "only after all compression steps second button appears");
            eq(FallbackButtonsPanel.Kind.ASSIGNMENT, fallbackKind(tables, 0), "assignment button first");
            eq(FallbackButtonsPanel.Kind.PALETTE, fallbackKind(tables, 1), "palette button second");
            eq(5, selectedLevelBeforeCollapse,
                    "selected card reaches full vertical degradation before assignment collapses");
            eq(7, assignmentLevelBeforeCollapse,
                    "assignment card exhausts tile shrink and padding steps before collapsing");
            check(tables.colorPickerCard().isVisible() && tables.selectedColorsCard().isVisible(),
                    "color and selected cards stay visible at deepest height stage");

            ColorPickerLayoutState.Result restored = tables.apply(true, 1634,
                    statusH + 18 + fullH + 50, statusH, headerH, false, 810);
            check(!restored.fallback() && restored.showPalette() && restored.showAssignment(),
                    "growing frame restores palette and assignment cards");
            eq(0, tables.selectedColorsCard().degradedLevel(Compressible.Axis.VERTICAL),
                    "growing frame resets selected card degradation");
            check(tables.paletteCard().isVisible() && tables.assignmentCard().isVisible(),
                    "palette and assignment visible again after growth");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private static FallbackButtonsPanel.Kind fallbackKind(ColorTablesHost tables, int index) {
        List<TranslucentButton> buttons = tables.fallbackPanel().buttons();
        if (index < 0 || index >= buttons.size()) {
            return null;
        }
        TranslucentButton button = buttons.get(index);
        if (button == tables.fallbackPanel().button(FallbackButtonsPanel.Kind.ASSIGNMENT)) {
            return FallbackButtonsPanel.Kind.ASSIGNMENT;
        }
        if (button == tables.fallbackPanel().button(FallbackButtonsPanel.Kind.PALETTE)) {
            return FallbackButtonsPanel.Kind.PALETTE;
        }
        return FallbackButtonsPanel.Kind.DETAILS;
    }

    private void testSplitDividerDragAndPersistence() throws IOException {
        Harness h = fresh();
        try {
            ColorPickerViewModel vm = h.controller.viewModel();
            ColorTablesHost tables = new ColorTablesHost(h.controller, vm, () -> { }, () -> { }, () -> { });
            CardWindowsHost cards = new CardWindowsHost(null, h.controller, vm, true);
            FakeDockRepository repo = new FakeDockRepository();
            StubGraphicsDevice device = new StubGraphicsDevice("Color LCD");
            StubGraphicsConfiguration config = new StubGraphicsConfiguration(device,
                    new Rectangle(0, 0, 1728, 1117));
            device.attach(config);
            StubWindow win = new StubWindow(new Rectangle(0, 0, 1634, 1000), config);
            JPanel root = new JPanel();
            StatusBarPanel status = new StatusBarPanel();
            StandDockHost dock = new StandDockHost(null, h.controller, vm, null, null);
            WindowBoundsHost bounds = new WindowBoundsHost(win, repo);
            WindowLayoutOrchestrator layout = new WindowLayoutOrchestrator(win, root, status, dock,
                    tables, cards, bounds, (w, hh) -> { });
            layout.setDecorations(0, 0);
            layout.prepareStartupLayout();
            layout.finishStartup();
            JPanel center = layout.centerPanel();
            center.setSize(1634, 1000);
            center.doLayout();
            SplitDivider divider = layout.splitDivider();
            eq(Cursor.E_RESIZE_CURSOR, divider.getCursor().getType(), "divider has east-resize cursor");
            eq(14, divider.getPreferredSize().width, "divider preferred width 14");
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(14, 200,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB);
            divider.setSize(14, 200);
            divider.paint(img.createGraphics());
            boolean painted = false;
            for (int x = 0; x < 14 && !painted; x++) {
                for (int y = 0; y < 200; y++) {
                    if ((img.getRGB(x, y) >>> 24) > 0) {
                        painted = true;
                        break;
                    }
                }
            }
            check(painted, "divider paints visible line/handle pixels");
            eq(601, divider.getX(), "default divider x=601 for 1634 content");
            JPanel tablesPane = (JPanel) center.getComponent(2);
            tablesPane.doLayout();
            eq(1001, tables.panel().getWidth(), "default tables width 1001");

            divider.dispatchEvent(mouseEvent(divider, MouseEvent.MOUSE_PRESSED, 7, 50,
                    MouseEvent.BUTTON1, MouseEvent.BUTTON1_DOWN_MASK));
            divider.dispatchEvent(mouseEvent(divider, MouseEvent.MOUSE_DRAGGED, 6, 50,
                    0, MouseEvent.BUTTON1_DOWN_MASK));
            divider.dispatchEvent(mouseEvent(divider, MouseEvent.MOUSE_RELEASED, 7, 50,
                    MouseEvent.BUTTON1, 0));
            eq(600, layout.dividerLeftCellWidth(), "drag sets manual left cell 600");
            eq(600, repo.dividerLeftCell, "drag release persists divider left cell 600");
            eq(1, repo.dividerSaves, "divider position saved once on release");
            center.doLayout();
            tablesPane.doLayout();
            eq(600, divider.getX(), "divider moves to dragged x=600");
            eq(14, divider.getWidth(), "divider keeps width 14 while dragging");
            eq(614, tablesPane.getX(), "tables pane starts right after divider");
            eq(1020, tablesPane.getWidth(), "tables pane takes remaining 1020");
            eq(1002, tables.panel().getWidth(), "tables width grows to 1002");
            eq(ColorPickerLayoutState.Mode.FULL, tables.colorPickerCard().mode(),
                    "wider tables stay FULL after divider drag");

            eq(508, layout.moveDividerTo(100), "drag far left clamps left cell 508");
            center.doLayout();
            tablesPane.doLayout();
            eq(508, divider.getX(), "divider clamped to x=508");
            eq(490, ColorPickerLayoutState.splitWidths(1634, 100).viewWidth(), "left view stays >=490");
            eq(1272, layout.moveDividerTo(5000), "drag far right clamps left cell 1272");
            center.doLayout();
            tablesPane.doLayout();
            eq(1272, divider.getX(), "divider clamped to x=1272");
            eq(348, tablesPane.getWidth(), "right tables cell clamps at 348");
            eq(330, tables.panel().getWidth(), "tables clamp at 330");
            eq(ColorPickerLayoutState.Mode.HEX_ONLY, tables.colorPickerCard().mode(),
                    "tables 330 degrade color card to HEX_ONLY");
            check(tables.fallbackPanel().isVisible(), "tables 330 show fallback plaque");

            layout.moveDividerTo(800);
            eq(800, layout.dividerLeftCellWidth(), "manual divider set to 800 before reload check");
            layout.prepareStartupLayout();
            eq(600, layout.dividerLeftCellWidth(), "prepareStartupLayout reloads persisted divider 600");
            cards.dispose();
            dock.dispose();
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testMacDockIconResource() throws IOException {
        String path = ru.macstudio.colorpicker.ColorPickerApp.prepareMacDockIcon();
        check(path != null && !path.isBlank(), "prepareMacDockIcon returns temp file path");
        java.nio.file.Path icon = java.nio.file.Paths.get(path);
        check(java.nio.file.Files.isRegularFile(icon), "prepared Dock icon file exists");
        byte[] prepared = java.nio.file.Files.readAllBytes(icon);
        byte[] master;
        try (java.io.InputStream in = PresentationSelfTest.class.getResourceAsStream("/assets/app_icon_wb.png")) {
            check(in != null, "side-view master resource present");
            master = in.readAllBytes();
        }
        check(java.util.Arrays.equals(master, prepared),
                "Dock icon bytes equal side-view master (same as in-app window icon)");
        check(prepared.length > 1024, "Dock icon is non-trivial PNG");
        java.nio.file.Files.deleteIfExists(icon);
        check(ru.macstudio.colorpicker.ColorPickerApp.isMacOs()
                        == System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("mac"),
                "isMacOs matches os.name");
    }

    private void testWindowLayoutOrchestratorFrameDispatch() throws IOException {
        Harness h = fresh();
        try {
            ColorPickerViewModel vm = h.controller.viewModel();
            ColorTablesHost tables = new ColorTablesHost(h.controller, vm, () -> { }, () -> { }, () -> { });
            CardWindowsHost cards = new CardWindowsHost(null, h.controller, vm, true);
            FakeDockRepository repo = new FakeDockRepository();
            StubGraphicsDevice device = new StubGraphicsDevice("Color LCD");
            StubGraphicsConfiguration config = new StubGraphicsConfiguration(device,
                    new Rectangle(0, 0, 1728, 1117));
            device.attach(config);
            StubWindow win = new StubWindow(new Rectangle(0, 0, 1634, 1400), config);
            WindowBoundsHost bounds = new WindowBoundsHost(win, repo);
            List<Dimension> minRequests = new ArrayList<>();
            JPanel root = new JPanel();
            StatusBarPanel status = new StatusBarPanel();
            StandDockHost dock = new StandDockHost(null, h.controller, vm, null, null);
            WindowLayoutOrchestrator layout = new WindowLayoutOrchestrator(win, root, status, dock,
                    tables, cards, bounds, (mw, mh) -> minRequests.add(new Dimension(mw, mh)));
            layout.setDecorations(0, 0);
            repo.dividerLeftCell = 810;
            layout.prepareStartupLayout();
            layout.finishStartup();
            check(layout.canScheduleBoundsSave(), "bounds save allowed after startup");
            eq(ColorPickerLayoutState.Mode.FULL, tables.colorPickerCard().mode(),
                    "startup full frame applies FULL color card mode");
            check(tables.colorPickerCard().isVisible() && tables.selectedColorsCard().isVisible()
                            && tables.paletteCard().isVisible() && tables.assignmentCard().isVisible(),
                    "startup full frame shows all cards");
            check(!tables.fallbackPanel().isVisible(), "startup full frame hides fallback plaque");
            check(!cards.isDetailsOpen() && !cards.isPaletteOpen() && !cards.isAssignmentOpen(),
                    "startup full frame keeps card windows closed");
            check(!minRequests.isEmpty(), "startup requests minimum window size");
            Dimension startupMin = minRequests.get(minRequests.size() - 1);
            eq(ColorPickerLayoutState.DOCKED_MIN_WIDTH, startupMin.width,
                    "startup minimum width from layout policy");

            cards.setPaletteOpen(true);
            cards.setAssignmentOpen(true);
            layout.updateResponsiveLayout(false);
            check(!cards.isPaletteOpen() && !cards.isAssignmentOpen(),
                    "full width layout closes windows whose buttons are hidden");
            check(!tables.fallbackPanel().isActive(FallbackButtonsPanel.Kind.PALETTE)
                            && !tables.fallbackPanel().isActive(FallbackButtonsPanel.Kind.ASSIGNMENT),
                    "full width layout clears fallback button active states");

            win.setBounds(new Rectangle(0, 0, 1500, 1400));
            check(layout.onFrameSizeChanged(1500, 1400), "frame resize 1634->1500 detected");
            check(!layout.onFrameSizeChanged(1500, 1400), "identical frame size ignored");
            eq(ColorPickerLayoutState.Mode.NO_DETAILS, tables.colorPickerCard().mode(),
                    "1500 frame applies NO_DETAILS color card mode");
            check(tables.fallbackPanel().isVisible(), "1500 frame shows fallback plaque");
            check(tables.colorPickerCard().isVisible() && tables.selectedColorsCard().isVisible(),
                    "1500 frame keeps color and selected cards visible");
            check(!tables.paletteCard().isVisible() && tables.assignmentCard().isVisible(),
                    "1500 frame hides palette card and keeps compressed assignment visible");
            cards.setPaletteOpen(true);
            check(tables.fallbackPanel().isActive(FallbackButtonsPanel.Kind.PALETTE),
                    "opening palette window activates palette fallback button");
            cards.setAssignmentOpen(true);
            check(tables.fallbackPanel().isActive(FallbackButtonsPanel.Kind.ASSIGNMENT),
                    "opening assignment window activates assignment fallback button");
            cards.setDetailsOpen(true);
            check(cards.isDetailsOpen(), "details window opens in NO_DETAILS fallback");
            check(tables.fallbackPanel().isActive(FallbackButtonsPanel.Kind.DETAILS),
                    "open details window activates details fallback button");
            check(!tables.colorPickerCard().isVisible() && !tables.selectedColorsCard().isVisible(),
                    "open details window hides color and selected cards");

            win.setBounds(new Rectangle(0, 0, 870, 1400));
            check(layout.onFrameSizeChanged(870, 1400), "frame resize 1500->870 detected");
            eq(ColorPickerLayoutState.Mode.HEX_ONLY, tables.colorPickerCard().mode(),
                    "870 frame applies HEX_ONLY color card mode");
            check(tables.fallbackPanel().isVertical(), "870 frame uses vertical fallback plaque");
            check(cards.isDetailsOpen() && !tables.colorPickerCard().isVisible(),
                    "details window and hidden cards persist at 870");
            eq(ColorPickerLayoutState.DOCKED_MIN_WIDTH,
                    minRequests.get(minRequests.size() - 1).width,
                    "870 frame requests docked minimum width");

            win.setBounds(new Rectangle(0, 0, 1634, 1400));
            check(layout.onFrameSizeChanged(1634, 1400), "frame resize 870->1634 detected");
            eq(ColorPickerLayoutState.Mode.FULL, tables.colorPickerCard().mode(),
                    "back to full width restores FULL color card mode");
            check(!cards.isDetailsOpen() && !cards.isPaletteOpen() && !cards.isAssignmentOpen(),
                    "full width closes all card windows through layout policy");
            check(!tables.fallbackPanel().isActive(FallbackButtonsPanel.Kind.PALETTE)
                            && !tables.fallbackPanel().isActive(FallbackButtonsPanel.Kind.ASSIGNMENT)
                            && !tables.fallbackPanel().isActive(FallbackButtonsPanel.Kind.DETAILS),
                    "full width clears all fallback button active states");
            check(tables.colorPickerCard().isVisible() && tables.selectedColorsCard().isVisible()
                            && tables.paletteCard().isVisible() && tables.assignmentCard().isVisible(),
                    "full width restores all card visibility");
            check(!tables.fallbackPanel().isVisible(), "full width hides fallback plaque again");

            int headerH = layout.headerHeight();
            int statusH = status.getPreferredSize().height;
            int expectedFullH = tables.apply(true, 1634, 700, statusH, headerH, false).requiredFullContentH();
            win.setBounds(new Rectangle(0, 0, 1634, 700));
            layout.updateResponsiveLayout(true);
            eq(new Rectangle(0, 0, 1634, expectedFullH), win.getBounds(),
                    "contentChanged grows frame to required full content height");

            win.setBounds(new Rectangle(0, 0, 1634, 700));
            check(layout.onFrameSizeChanged(1634, 700), "plain resize to smaller height detected");
            eq(new Rectangle(0, 0, 1634, 700), win.getBounds(),
                    "plain resize does not grow frame window bounds");
            cards.dispose();
            dock.dispose();
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testCardWindowHost() throws IOException {
        Harness h = fresh();
        try {
            check(GraphicsEnvironment.isHeadless(), "self-test runs in true headless mode");
            ColorPickerCard colorCard = new ColorPickerCard(h.controller);
            colorCard.setMode(ColorPickerLayoutState.Mode.NO_DETAILS);
            CardWindowHost colorHost = new CardWindowHost(null, "Цвет", colorCard);
            eq(ColorPickerLayoutState.Mode.FULL, colorCard.mode(), "host forces color card FULL mode");
            eq(792, colorCard.getWidth(), "color host card width exactly 792");
            eq(272, colorCard.getHeight(), "color host card height 272 at 792");
            eq(792 + 24, colorHost.contentPanel().getWidth(), "color host content width 792 + 2*12");
            eq(272 + 24, colorHost.contentPanel().getHeight(), "color host content height 272 + 2*12");

            PaletteCard paletteCard = new PaletteCard(PALETTE_SERVICE.all());
            CardWindowHost paletteHost = new CardWindowHost(null, "Палитра проекта", paletteCard);
            eq(792, paletteCard.getWidth(), "palette host card width exactly 792 (not 236)");
            int paletteH = paletteCard.preferredHeightForWidth(792);
            eq(paletteH, paletteCard.getHeight(), "palette host card height by layout at 792");
            check(paletteH >= 170 && paletteH <= 220, "palette 792 has 3 rows height ~187: " + paletteH);
            eq(paletteH + 24, paletteHost.contentPanel().getHeight(), "palette host content height + insets");
            eq(10, PaletteCard.columnsFor(paletteCard.getWidth()), "palette card at 792 lays out 10 columns");
            eq(3, (24 + PaletteCard.columnsFor(792) - 1) / PaletteCard.columnsFor(792), "palette 792 lays out 3 rows");

            AssignmentCard assignmentCard = new AssignmentCard(h.controller.viewModel());
            CardWindowHost assignmentHost = new CardWindowHost(null, "Назначение цветов", assignmentCard);
            eq(792, assignmentCard.getWidth(), "assignment host card width exactly 792");
            eq(assignmentCard.preferredHeightForWidth(792), assignmentCard.getHeight(),
                    "assignment host card height by layout at 792");
            eq(assignmentCard.getHeight() + 24, assignmentHost.contentPanel().getHeight(),
                    "assignment host content height + insets");

            List<Boolean> events = new ArrayList<>();
            colorHost.setOnOpenChanged(events::add);
            check(!colorHost.isOpen(), "host starts closed");
            check(!colorHost.isWindowInitialized(),
                    "hidden dialog window is not created at startup (no macOS flash)");
            eq(0, Window.getWindows().length, "headless card host has no native windows before open");
            colorHost.setOpen(true);
            check(colorHost.isWindowInitialized(),
                    "dialog window is created lazily on first open");
            eq(0, Window.getWindows().length,
                    "headless setOpen(true) marks initialized without creating a native JDialog window");
            check(colorHost.isOpen(), "setOpen(true) opens");
            eq(List.of(true), events, "open callback fired once");
            colorHost.setOpen(true);
            eq(List.of(true), events, "repeated setOpen(true) is idempotent");
            eq(0, Window.getWindows().length, "repeated headless setOpen(true) creates no native window");
            colorHost.toggle();
            check(!colorHost.isOpen(), "toggle closes open host");
            eq(List.of(true, false), events, "close callback fired");
            colorHost.setOpen(false);
            eq(List.of(true, false), events, "repeated setOpen(false) is idempotent");
            colorHost.toggle();
            eq(List.of(true, false, true), events, "toggle reopens");
            colorHost.closeRequested();
            check(!colorHost.isOpen(), "window close request closes host");
            eq(List.of(true, false, true, false), events, "window closing uses same setOpen path");
            colorHost.closeRequested();
            eq(List.of(true, false, true, false), events, "repeated window close does not fire twice");
            eq(0, Window.getWindows().length,
                    "repeated headless opens/closes leave no native windows");
            colorHost.dispose();
            check(!colorHost.isOpen(), "dispose closes host");
            eq(List.of(true, false, true, false), events, "dispose does not fire open listener");
            eq(0, Window.getWindows().length, "headless card host leaves no native windows after dispose");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testHeadlessModeNoWindows() throws IOException {
        Harness h = fresh();
        try {
            check(GraphicsEnvironment.isHeadless(), "test run uses true headless mode");
            eq(0, Window.getWindows().length, "all earlier presentation tests left zero native windows");
            ColorPickerViewModel vm = h.controller.viewModel();
            CardWindowsHost host = new CardWindowsHost(null, h.controller, vm, true);
            host.setDetailsOpen(true);
            host.setPaletteOpen(true);
            host.setAssignmentOpen(true);
            eq(0, Window.getWindows().length,
                    "opening all card windows in headless creates no AWT windows");
            check(host.colorDetailHost().isWindowInitialized()
                            && host.paletteWindowHost().isWindowInitialized()
                            && host.assignmentWindowHost().isWindowInitialized(),
                    "headless card hosts mark window initialized on first open");
            host.setDetailsOpen(false);
            host.setPaletteOpen(false);
            host.closeUnavailable(false, false, false);
            host.dispose();
            eq(0, Window.getWindows().length, "headless card windows leave Window.getWindows() empty");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testFallbackButtons() {
        int[] clicks = {0, 0, 0};
        FallbackButtonsPanel three = new FallbackButtonsPanel(true, true,
                () -> clicks[0]++, () -> clicks[1]++, () -> clicks[2]++);
        List<TranslucentButton> btns = new ArrayList<>();
        collectComponents(three, TranslucentButton.class, btns);
        eq(3, btns.size(), "three buttons with assignment and details");
        eq("Назначение цветов", btns.get(0).getToolTipText(), "first button assignment");
        eq("Палитра проекта", btns.get(1).getToolTipText(), "second button palette");
        eq("Детали цвета", btns.get(2).getToolTipText(), "third button details");
        ColorPickerLayoutState.ButtonMetrics m330Three = ColorPickerLayoutState.buttons(330, true, true);
        three.applyMetrics(m330Three);
        eq(m330Three.pagerHeight(), three.getPreferredSize().height, "plaque preferred height = pagerH");
        for (TranslucentButton b : btns) {
            eq(m330Three.buttonWidth(), b.getPreferredSize().width, "button preferred width from policy");
            eq(m330Three.buttonHeight(), b.getPreferredSize().height, "button preferred height from policy");
            eq(m330Three.fontSize(), b.getFont().getSize(), "button font size from policy");
        }
        check(three.isVertical(), "330/3 plaque is vertical column");
        eq(330, three.getPreferredSize().width, "column plaque preferred width spans tables 330");
        eq(128, three.getPreferredSize().height, "column plaque preferred height 128");
        three.setSize(330, m330Three.pagerHeight());
        layoutTree(three);
        check(btns.get(0).getY() < btns.get(1).getY() && btns.get(1).getY() < btns.get(2).getY(),
                "column preserves button order top-to-bottom");
        eq(btns.get(0).getWidth(), btns.get(1).getWidth(), "column buttons equal width");
        eq(btns.get(0).getHeight(), btns.get(1).getHeight(), "column buttons equal height");
        check(btns.get(0).getWidth() >= 306 && btns.get(1).getWidth() >= 306,
                "column buttons span inner tables width");
        for (int i = 0; i < btns.size(); i++) {
            TranslucentButton b = btns.get(i);
            dispatchClick(b, b.getWidth() / 2, b.getHeight() / 2);
        }
        eq(1, clicks[0], "assignment click callback");
        eq(1, clicks[1], "palette click callback");
        eq(1, clicks[2], "details click callback");

        three.setActive(FallbackButtonsPanel.Kind.PALETTE, true);
        check(three.button(FallbackButtonsPanel.Kind.PALETTE).isActive(), "palette button active");
        check(!three.button(FallbackButtonsPanel.Kind.ASSIGNMENT).isActive(), "assignment stays inactive");
        three.setActive(FallbackButtonsPanel.Kind.PALETTE, false);
        check(!three.button(FallbackButtonsPanel.Kind.PALETTE).isActive(), "palette button deactivated");

        three.setShowDetails(false);
        List<TranslucentButton> twoBtns = new ArrayList<>();
        collectComponents(three, TranslucentButton.class, twoBtns);
        eq(2, twoBtns.size(), "details hidden leaves 2 buttons");
        eq("Назначение цветов", twoBtns.get(0).getToolTipText(), "assignment remains first");
        eq("Палитра проекта", twoBtns.get(1).getToolTipText(), "palette remains second");
        ColorPickerLayoutState.ButtonMetrics m792Two = ColorPickerLayoutState.buttons(792, true, false);
        three.applyMetrics(m792Two);
        eq(380, m792Two.buttonWidth(), "792/2 policy width 380");
        eq(40, m792Two.buttonHeight(), "792/2 policy height 40");
        eq(13, m792Two.fontSize(), "792/2 policy font 13");
        for (TranslucentButton b : twoBtns) {
            eq(380, b.getPreferredSize().width, "792/2 button width 380");
            eq(40, b.getPreferredSize().height, "792/2 button height 40");
            eq(13, b.getFont().getSize(), "792/2 button font 13");
        }
        eq(56, three.getPreferredSize().height, "792/2 plaque height 56");
        three.setShowDetails(true);
        ColorPickerLayoutState.ButtonMetrics m792Three = ColorPickerLayoutState.buttons(792, true, true);
        three.applyMetrics(m792Three);
        eq(250, m792Three.buttonWidth(), "792/3 policy width 250");
        eq(26, m792Three.buttonHeight(), "792/3 policy height 26");
        eq(9, m792Three.fontSize(), "792/3 policy font 9");
        eq(42, three.getPreferredSize().height, "792/3 plaque height 42");
        check(!three.isVertical(), "792/3 plaque returns to horizontal row");
        ColorPickerLayoutState.ButtonMetrics rowEdge = ColorPickerLayoutState.buttons(388, true, true);
        ColorPickerLayoutState.ButtonMetrics colEdge = ColorPickerLayoutState.buttons(387, true, true);
        check(!rowEdge.vertical() && rowEdge.buttonWidth() == 116, "388/3 policy stays row width 116");
        check(colEdge.vertical() && colEdge.buttonWidth() == 363, "387/3 policy column width 363");
        ColorPickerLayoutState.ButtonMetrics twoEdge = ColorPickerLayoutState.buttons(264, false, true);
        ColorPickerLayoutState.ButtonMetrics twoCol = ColorPickerLayoutState.buttons(263, false, true);
        check(!twoEdge.vertical() && twoEdge.buttonWidth() == 116, "264/2 policy row width 116");
        check(twoCol.vertical() && twoCol.buttonWidth() == 239, "263/2 policy column width 239");

        FallbackButtonsPanel one = new FallbackButtonsPanel(false, false, null, null, null);
        List<TranslucentButton> oneBtns = new ArrayList<>();
        collectComponents(one, TranslucentButton.class, oneBtns);
        eq(1, oneBtns.size(), "no assignment/no details leaves 1 palette button");
        eq("Палитра проекта", oneBtns.get(0).getToolTipText(), "single button is palette");
        ColorPickerLayoutState.ButtonMetrics m330One = ColorPickerLayoutState.buttons(330, false, false);
        one.applyMetrics(m330One);
        eq(306, m330One.buttonWidth(), "330/1 policy width 306");
        eq(32, m330One.buttonHeight(), "330/1 policy height 32 (scale 306/380)");
        eq(10, m330One.fontSize(), "330/1 policy font 10 (scale 306/380)");

        FallbackButtonsPanel twoNoAssign = new FallbackButtonsPanel(false, true, null, null, null);
        List<TranslucentButton> noAssignBtns = new ArrayList<>();
        collectComponents(twoNoAssign, TranslucentButton.class, noAssignBtns);
        eq(2, noAssignBtns.size(), "no assignment with details leaves palette + details");
        eq("Палитра проекта", noAssignBtns.get(0).getToolTipText(), "palette first without assignment");
        eq("Детали цвета", noAssignBtns.get(1).getToolTipText(), "details second without assignment");
        ColorPickerLayoutState.ButtonMetrics m330Two = ColorPickerLayoutState.buttons(330, false, true);
        twoNoAssign.applyMetrics(m330Two);
        eq(149, m330Two.buttonWidth(), "2/330 policy width 149");
        eq(24, m330Two.buttonHeight(), "2/330 policy height 24");
        eq(9, m330Two.fontSize(), "2/330 policy font 9");

        TranslucentButton button = new TranslucentButton("Палитра проекта", null);
        button.setMetrics(380, 40, 13);
        button.setSize(380, 40);
        check(!button.isOpaque(), "translucent button is not opaque");
        BufferedImage normal = paintTransparent(button);
        int partialNormal = 0;
        int centerNormal = normal.getRGB(190, 20);
        int brightNormal = brightness(centerNormal);
        for (int y = 0; y < normal.getHeight(); y++) {
            for (int x = 0; x < normal.getWidth(); x++) {
                int a = (normal.getRGB(x, y) >>> 24) & 0xFF;
                if (a > 0 && a < 255) {
                    partialNormal++;
                }
            }
        }
        check(partialNormal > 1000, "normal paint has semi-transparent pixels 0<alpha<255: " + partialNormal);
        int alphaNormal = (centerNormal >>> 24) & 0xFF;
        check(alphaNormal > 0 && alphaNormal < 255, "center pixel translucent alpha: " + alphaNormal);

        button.dispatchEvent(new MouseEvent(button, MouseEvent.MOUSE_ENTERED, System.currentTimeMillis(),
                0, 190, 20, 0, false, MouseEvent.NOBUTTON));
        BufferedImage hover = paintTransparent(button);
        check(brightness(hover.getRGB(190, 20)) != brightNormal || ((hover.getRGB(190, 20) >>> 24) & 0xFF) != alphaNormal,
                "hover state changes paint");
        button.dispatchEvent(new MouseEvent(button, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                MouseEvent.BUTTON1_DOWN_MASK, 190, 20, 1, false, MouseEvent.BUTTON1));
        BufferedImage pressed = paintTransparent(button);
        check(brightness(pressed.getRGB(190, 20)) != brightness(hover.getRGB(190, 20)),
                "pressed state changes paint vs hover");
        button.dispatchEvent(new MouseEvent(button, MouseEvent.MOUSE_RELEASED, System.currentTimeMillis(),
                0, 190, 20, 1, false, MouseEvent.BUTTON1));
        button.dispatchEvent(new MouseEvent(button, MouseEvent.MOUSE_EXITED, System.currentTimeMillis(),
                0, -1, -1, 0, false, MouseEvent.NOBUTTON));

        button.setActive(true);
        BufferedImage active = paintTransparent(button);
        int brightActive = brightness(active.getRGB(190, 20));
        check(brightActive > brightNormal + 30, "active state noticeably stronger than normal: "
                + brightNormal + " -> " + brightActive);
        check(((active.getRGB(190, 20) >>> 24) & 0xFF) > alphaNormal, "active state more opaque than normal");
        button.setActive(false);

        button.setEnabled(false);
        BufferedImage disabled = paintTransparent(button);
        check(brightness(disabled.getRGB(190, 20)) != brightNormal, "disabled state changes paint");
        button.setEnabled(true);

        int[] keyboardClicks = {0};
        TranslucentButton keyButton = new TranslucentButton("Палитра проекта", () -> keyboardClicks[0]++);
        keyButton.setMetrics(200, 32, 11);
        keyButton.setSize(200, 32);
        javax.swing.Action activate = keyButton.getActionMap().get("activate");
        check(activate != null, "space/enter activation action installed");
        activate.actionPerformed(new ActionEvent(keyButton, ActionEvent.ACTION_PERFORMED, "activate"));
        eq(1, keyboardClicks[0], "keyboard activation invokes callback");
        dispatchClick(keyButton, 10, 10);
        eq(2, keyboardClicks[0], "mouse click invokes callback");
        keyButton.setEnabled(false);
        dispatchClick(keyButton, 10, 10);
        eq(2, keyboardClicks[0], "disabled button ignores click");
        activate.actionPerformed(new ActionEvent(keyButton, ActionEvent.ACTION_PERFORMED, "activate"));
        eq(2, keyboardClicks[0], "disabled button ignores keyboard activation");

        BufferedImage dummy = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dummy.createGraphics();
        java.awt.FontMetrics fm = g.getFontMetrics(UiTheme.font(Font.BOLD, 9));
        String longText = "Назначение цветов";
        String clipped = TranslucentButton.ellipsize(longText, fm, 40);
        check(!clipped.equals(longText), "ellipsis shortens long label: " + clipped);
        check(clipped.endsWith("…"), "ellipsis ends with U+2026: " + clipped);
        check(fm.stringWidth(clipped) <= 40, "ellipsized text fits max width: " + fm.stringWidth(clipped));
        eq("Палитра", TranslucentButton.ellipsize("Палитра", fm, 300), "short label fits without change");
        eq("", TranslucentButton.ellipsize(longText, fm, 2), "zero-fit width returns empty text");
        g.dispose();
    }

    private static BufferedImage paintTransparent(JComponent component) {
        BufferedImage img = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        component.paint(g);
        g.dispose();
        return img;
    }

    private static int brightness(int argb) {
        return ((argb >> 16) & 0xFF) + ((argb >> 8) & 0xFF) + (argb & 0xFF);
    }

    private void testPickerCardModes() throws IOException {
        Harness h = fresh();
        try {
            ColorPickerCard card = new ColorPickerCard(h.controller);
            ColorPickerViewModel vmInit = h.controller.viewModel();
            card.showEditedColor(vmInit.editedColor(), vmInit.hsv(), null);
            CardView view = new CardView(card);
            h.controller.attachView(view);
            eq(ColorPickerLayoutState.Mode.FULL, card.mode(), "card defaults to FULL mode");
            eq(792, card.getPreferredSize().width, "FULL preferred width 792");
            eq(272, card.getPreferredSize().height, "FULL preferred height 272");
            eq(792, card.getMinimumSize().width, "FULL minimum width 792");
            eq(272, card.getMinimumSize().height, "FULL minimum height 272");

            List<HexagonalColorPicker> hexes = new ArrayList<>();
            collectComponents(card, HexagonalColorPicker.class, hexes);
            List<ColorPickerPanel> rects = new ArrayList<>();
            collectComponents(card, ColorPickerPanel.class, rects);
            List<MainSwatch> swatches = new ArrayList<>();
            collectComponents(card, MainSwatch.class, swatches);
            List<JTextField> fields = new ArrayList<>();
            collectComponents(card, JTextField.class, fields);
            List<AccentButton> buttons = new ArrayList<>();
            collectComponents(card, AccentButton.class, buttons);
            List<javax.swing.JLabel> labels = new ArrayList<>();
            collectComponents(card, javax.swing.JLabel.class, labels);
            HexagonalColorPicker hex = hexes.get(0);
            ColorPickerPanel rect = rects.get(0);
            MainSwatch swatch = swatches.get(0);
            JTextField hexField = fieldByTooltip(fields, "HEX");
            AccentButton addButton = buttons.get(0);
            javax.swing.JLabel title = null;
            javax.swing.JLabel subtitle = null;
            for (javax.swing.JLabel label : labels) {
                if ("Цвет".equals(label.getText())) {
                    title = label;
                } else if (label.getText() != null && label.getText().contains("·")) {
                    subtitle = label;
                }
            }
            check(title != null && subtitle != null, "title and subtitle labels present");

            card.setSize(1210, 282);
            layoutTree(card);
            eq(300, hex.getWidth(), "FULL hex width 300");
            eq(204, hex.getHeight(), "FULL hex height 204");
            eq(166, rect.getHeight(), "FULL rect height 166");
            eq(212, swatch.getWidth(), "FULL east preview width 212");
            check(isVisibleInTree(hex, card) && isVisibleInTree(rect, card) && isVisibleInTree(swatch, card),
                    "FULL shows hex, rect and east preview");
            check(isVisibleInTree(hexField, card) && isVisibleInTree(addButton, card),
                    "FULL shows HEX field and add button");

            card.setMode(ColorPickerLayoutState.Mode.NO_DETAILS);
            eq(ColorPickerLayoutState.Mode.NO_DETAILS, card.mode(), "mode NO_DETAILS");
            eq(570, card.getPreferredSize().width, "NO_DETAILS preferred width 570");
            eq(570, card.getMinimumSize().width, "NO_DETAILS minimum width 570");
            int noDetailsH = card.getPreferredSize().height;
            check(noDetailsH >= 250 && noDetailsH <= 280, "NO_DETAILS height by layout ~269: " + noDetailsH);
            eq(card.preferredHeightForWidth(700), noDetailsH, "NO_DETAILS measured height matches layout");
            card.setSize(700, 300);
            layoutTree(card);
            check(isVisibleInTree(title, card) && isVisibleInTree(subtitle, card), "NO_DETAILS keeps title and subtitle");
            check(isVisibleInTree(hex, card) && isVisibleInTree(rect, card), "NO_DETAILS keeps hex and rect");
            check(!isVisibleInTree(hexField, card) && !isVisibleInTree(addButton, card),
                    "NO_DETAILS hides HEX field and add button");
            check(!isVisibleInTree(swatch, card), "NO_DETAILS hides east preview/fields");
            eq(300, hex.getWidth(), "NO_DETAILS hex width 300");
            eq(204, hex.getHeight(), "NO_DETAILS hex height 204");
            eq(166, rect.getHeight(), "NO_DETAILS rect height 166");
            check(rect.getWidth() >= 230, "NO_DETAILS rect at least 230 wide: " + rect.getWidth());
            card.setSize(570, 300);
            layoutTree(card);
            eq(230, rect.getWidth(), "NO_DETAILS rect width 230 at 570");

            int saves = h.repo.saves;
            JComponent canvas = null;
            for (Component ch : rect.getComponents()) {
                if (ch instanceof JComponent jc && jc.getWidth() > 100) {
                    canvas = jc;
                    break;
                }
            }
            check(canvas != null && canvas.getWidth() == 200, "NO_DETAILS rect canvas compact width 200");
            AppColor beforeClick = h.controller.viewModel().editedColor();
            dispatchPress(canvas, canvas.getWidth() * 2 / 10, canvas.getHeight() * 8 / 10);
            check(h.repo.saves > saves, "rect click in NO_DETAILS persists edited color");
            ColorPickerViewModel afterRect = h.controller.viewModel();
            check(!afterRect.editedColor().sameRgb(beforeClick), "rect click changed edited color");
            check(hex.selectedColor().sameRgb(afterRect.editedColor()), "hidden hex picker synced in NO_DETAILS");

            card.setMode(ColorPickerLayoutState.Mode.HEX_ONLY);
            eq(ColorPickerLayoutState.Mode.HEX_ONLY, card.mode(), "mode HEX_ONLY");
            eq(330, card.getPreferredSize().width, "HEX_ONLY preferred width 330");
            eq(224, card.getPreferredSize().height, "HEX_ONLY preferred height 224");
            eq(330, card.getMinimumSize().width, "HEX_ONLY minimum width 330");
            eq(224, card.getMinimumSize().height, "HEX_ONLY minimum height 224");
            eq(224, card.preferredHeightForWidth(560), "HEX_ONLY measured height 224");
            card.setSize(560, 300);
            layoutTree(card);
            check(isVisibleInTree(hex, card), "HEX_ONLY shows hex picker");
            check(!isVisibleInTree(rect, card) && !isVisibleInTree(swatch, card) && !isVisibleInTree(hexField, card)
                    && !isVisibleInTree(addButton, card), "HEX_ONLY hides header controls, rect and east");
            check(!isVisibleInTree(title, card) && !isVisibleInTree(subtitle, card), "HEX_ONLY hides header title/subtitle");
            eq(300, hex.getWidth(), "HEX_ONLY hex width 300");
            eq(204, hex.getHeight(), "HEX_ONLY hex height 204");
            int hexCenter = absX(hex) + hex.getWidth() / 2;
            check(Math.abs(hexCenter - card.getWidth() / 2) <= 1, "HEX_ONLY centers hex horizontally: center="
                    + hexCenter + " card=" + card.getWidth());

            int savesHex = h.repo.saves;
            AppColor beforeHex = h.controller.viewModel().editedColor();
            Point cell = hex.colorCellCenter(30);
            dispatchPress(hex, cell.x, cell.y);
            check(h.repo.saves > savesHex, "hex click in HEX_ONLY persists edited color");
            ColorPickerViewModel afterHex = h.controller.viewModel();
            check(!afterHex.editedColor().sameRgb(beforeHex), "hex click changed edited color in HEX_ONLY");
            check(rect.selectedColor().sameRgb(afterHex.editedColor()), "hidden rect picker synced in HEX_ONLY");
            eq(afterHex.editedColor().hex(), hexField.getText(), "hidden HEX field still synced in HEX_ONLY");

            card.setMode(ColorPickerLayoutState.Mode.FULL);
            card.setSize(792, 272);
            layoutTree(card);
            eq(300, hex.getWidth(), "round-trip FULL hex width 300");
            eq(204, hex.getHeight(), "round-trip FULL hex height 204");
            eq(230, rect.getWidth(), "round-trip FULL rect width 230 at 792");
            eq(166, rect.getHeight(), "round-trip FULL rect height 166");
            eq(212, swatch.getWidth(), "round-trip FULL east width 212");
            eq(116, hexField.getWidth(), "round-trip FULL HEX field width 116");
            eq(196, addButton.getWidth(), "round-trip FULL add button width 196");
            check(isVisibleInTree(swatch, card) && isVisibleInTree(hexField, card) && isVisibleInTree(addButton, card),
                    "round-trip FULL restores all controls visibility");
            int savesFull = h.repo.saves;
            Point cellAfter = hex.colorCellCenter(20);
            dispatchPress(hex, cellAfter.x, cellAfter.y);
            check(h.repo.saves > savesFull, "hex click still works after mode round-trip");
            check(rect.selectedColor().sameRgb(h.controller.viewModel().editedColor()),
                    "rect synced after FULL round-trip click");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private static boolean isVisibleInTree(Component component, Container root) {
        if (component == null) {
            return false;
        }
        Component cur = component;
        while (cur != null) {
            if (!cur.isVisible()) {
                return false;
            }
            if (cur == root) {
                return true;
            }
            cur = cur.getParent();
        }
        return false;
    }

    private void testPickerCardUnifiedState() throws IOException {
        Harness h = freshLegacy();
        try {
            ColorPickerCard card = new ColorPickerCard(h.controller);
            CardView view = new CardView(card);
            h.controller.attachView(view);
            card.setSize(1210, 282);
            layoutTree(card);

            List<HexagonalColorPicker> hexes = new ArrayList<>();
            collectComponents(card, HexagonalColorPicker.class, hexes);
            List<ColorPickerPanel> rects = new ArrayList<>();
            collectComponents(card, ColorPickerPanel.class, rects);
            List<MainSwatch> swatches = new ArrayList<>();
            collectComponents(card, MainSwatch.class, swatches);
            List<JTextField> fields = new ArrayList<>();
            collectComponents(card, JTextField.class, fields);
            eq(1, hexes.size(), "card hosts one HexagonalColorPicker");
            eq(1, rects.size(), "card hosts one rectangular ColorPickerPanel");
            eq(1, swatches.size(), "preview swatch present");
            HexagonalColorPicker hex = hexes.get(0);
            ColorPickerPanel rect = rects.get(0);
            MainSwatch swatch = swatches.get(0);
            check(hex instanceof ColorPicker && rect instanceof ColorPicker, "both pickers use ColorPicker contract");

            eq(300, hex.getWidth(), "hex picker keeps constant width 300 in card");
            eq(204, hex.getHeight(), "hex picker keeps constant height 204 in card");
            eq(648, rect.getWidth(), "rect picker stretches to fill center at card width 1210 (EAST 212, gaps 10)");
            eq(166, rect.getHeight(), "rect picker keeps constant height 166");
            check(hex.getHeight() >= 180 && hex.getHeight() <= 210, "hex picker height fills card content: " + hex.getHeight());
            check(absX(hex) + hex.getWidth() <= absX(rect), "hex picker is WEST of rect picker");
            check(absX(rect) + rect.getWidth() <= absX(swatch), "rect picker is WEST of EAST fields/preview");
            check(absX(swatch) + swatch.getWidth() <= card.getWidth(), "EAST preview fits card width");
            check(hex.getY() == rect.getY(), "hex and rect pickers top-aligned in content row");
            for (JTextField f : fields) {
                check(absX(f) + f.getWidth() <= card.getWidth(), "field fits card width: " + f.getText());
            }
            JTextField hexField = fieldByTooltip(fields, "HEX");
            JTextField rField = fieldByTooltip(fields, "Канал R");
            JTextField gField = fieldByTooltip(fields, "Канал G");
            JTextField bField = fieldByTooltip(fields, "Канал B");
            JTextField hField = fieldByTooltip(fields, "Оттенок H");
            JTextField sField = fieldByTooltip(fields, "Насыщенность S");
            JTextField vField = fieldByTooltip(fields, "Яркость V");
            check(hexField != null && rField != null && gField != null && bField != null
                    && hField != null && sField != null && vField != null, "all HEX/RGB/HSV fields found");

            // Горизонтальное масштабирование: только прямоугольный пикер растягивается/сжимается;
            // hex-пикер и EAST-контролы (код цвета, поля, кнопка/превью) постоянны.
            List<AccentButton> addButtons = new ArrayList<>();
            collectComponents(card, AccentButton.class, addButtons);
            eq(1, addButtons.size(), "add button present");
            AccentButton addButton = addButtons.get(0);
            eq(212, swatch.getWidth(), "EAST preview width constant 212 at card width 1210");
            eq(116, hexField.getWidth(), "HEX code field constant width 116");
            eq(196, addButton.getWidth(), "add button constant width 196");
            card.setSize(792, 272);
            layoutTree(card);
            eq(300, hex.getWidth(), "hex width constant at card minimum width 792");
            eq(204, hex.getHeight(), "hex height constant at card minimum width");
            eq(230, rect.getWidth(), "rect picker minimum width 230 at card minimum width 792");
            eq(166, rect.getHeight(), "rect height constant at minimum width");
            eq(212, swatch.getWidth(), "EAST preview width constant 212 at minimum width");
            eq(116, hexField.getWidth(), "HEX code field width constant at minimum width");
            eq(196, addButton.getWidth(), "add button width constant at minimum width");
            check(swatch.getX() + swatch.getWidth() <= card.getWidth(), "EAST controls fit at minimum width");
            card.setSize(1600, 282);
            layoutTree(card);
            eq(300, hex.getWidth(), "hex width constant at card width 1600");
            eq(204, hex.getHeight(), "hex height constant at card width 1600");
            eq(1038, rect.getWidth(), "rect picker grows with card width (1600 -> 1038)");
            eq(166, rect.getHeight(), "rect height constant at wide card");
            eq(212, swatch.getWidth(), "EAST preview width constant 212 at wide card");
            eq(116, hexField.getWidth(), "HEX code field width constant at wide card");
            eq(196, addButton.getWidth(), "add button width constant at wide card");
            card.setSize(1210, 282);
            layoutTree(card);
            eq(648, rect.getWidth(), "rect picker restored to center width 648");
            eq(300, hex.getWidth(), "hex width constant after resize back");
            eq(212, swatch.getWidth(), "EAST preview width constant after resize back");

            // Вертикальное растягивание: пикеры и контролы не масштабируются по высоте.
            eq(272, card.getMinimumSize().height, "color card minimum height keeps pickers unscaled");
            card.setSize(1210, 500);
            layoutTree(card);
            eq(300, hex.getWidth(), "hex width stays 300 when card is taller");
            eq(204, hex.getHeight(), "hex height stays 204 when card is taller");
            eq(166, rect.getHeight(), "rect picker height stays 166 when card is taller");
            eq(150, rect.getComponent(0).getHeight(), "SV canvas height stays 150 when card is taller");
            eq(22, rect.getComponent(1).getWidth(), "hue width stays 22 when card is taller");
            eq(84, swatch.getHeight(), "EAST preview height stays 84 when card is taller");
            card.setSize(1210, 282);
            layoutTree(card);
            eq(204, hex.getHeight(), "hex height restored 204");
            eq(166, rect.getHeight(), "rect height restored 166");

            ColorPickerViewModel vm0 = h.controller.viewModel();
            check(hex.selectedColor().sameRgb(vm0.editedColor()), "initial hex picker shows edited color");
            check(rect.selectedColor().sameRgb(vm0.editedColor()), "initial rect picker shows edited color");
            check(Math.abs(hex.selectedHsv().hue() - vm0.hsv().hue()) < 1e-3f, "initial hex hue synced");
            check(Math.abs(rect.selectedHsv().hue() - vm0.hsv().hue()) < 1e-3f, "initial rect hue synced");

            int savesBefore = h.repo.saves;
            hex.showColor(new HsvColor(300f, 0.5f, 0.5f));
            eq(savesBefore, h.repo.saves, "external showColor causes no save");
            check(hex.selectedHsv().hue() == 300f, "direct showColor applied without event");
            card.showEditedColor(vm0.editedColor(), vm0.hsv());

            Point hexPoint = hex.colorCellCenter(30);
            dispatchPress(hex, hexPoint.x, hexPoint.y);
            eq(savesBefore + 1, h.repo.saves, "hex picker click persists edited color");
            ColorPickerViewModel vm1 = h.controller.viewModel();
            check(!vm1.editedColor().sameRgb(vm0.editedColor()), "hex picker click changes edited color");
            check(rect.selectedColor().sameRgb(vm1.editedColor()), "rect picker synced from hex picker click");
            check(Math.abs(rect.selectedHsv().hue() - hex.selectedHsv().hue()) < 1e-3f,
                    "rect hue matches hex picker hue after hex click");
            check(Math.abs(rect.selectedHsv().saturation() - vm1.hsv().saturation()) < 1e-3f,
                    "rect sat synced from vm after hex click");
            check(Math.abs(rect.selectedHsv().value() - vm1.hsv().value()) < 1e-3f,
                    "rect val synced from vm after hex click");
            eq(vm1.editedColor().hex(), hexField.getText(), "HEX field synced after hex picker click");
            eq(String.valueOf(vm1.editedColor().r), rField.getText(), "R field synced after hex picker click");

            ColorPickerPanel canvasOwner = rect;
            canvasOwner.setSize(230, 166);
            layoutTree(canvasOwner);
            JComponent canvas = null;
            for (Component ch : canvasOwner.getComponents()) {
                if (ch instanceof JComponent jc && jc.getWidth() > 100) {
                    canvas = jc;
                    break;
                }
            }
            check(canvas != null && canvas.getWidth() == 200, "compact SV canvas width is 200");
            eq(150, canvas.getHeight(), "compact SV canvas actual height is 150");
            dispatchPress(canvas, canvas.getWidth() * 3 / 10, canvas.getHeight() * 3 / 10);
            eq(savesBefore + 2, h.repo.saves, "rect picker click persists edited color");
            ColorPickerViewModel vm2 = h.controller.viewModel();
            check(!vm2.editedColor().sameRgb(vm1.editedColor()), "rect picker click changes edited color");
            check(hex.selectedColor().sameRgb(vm2.editedColor()), "hex picker synced from rect picker click");
            check(Math.abs(hex.selectedHsv().hue() - rect.selectedHsv().hue()) < 1e-2f,
                    "hex hue matches rect hue after rect click");
            check(Math.abs(hex.selectedHsv().saturation() - vm2.hsv().saturation()) < 1e-3f,
                    "hex sat synced after rect click");
            check(Math.abs(hex.selectedHsv().value() - vm2.hsv().value()) < 1e-3f,
                    "hex val synced after rect click");
            eq(vm2.editedColor().hex(), hexField.getText(), "HEX field synced after rect click");

            hexField.setText("#123456");
            hexField.postActionEvent();
            eq(savesBefore + 3, h.repo.saves, "HEX field submit persists");
            ColorPickerViewModel vm3 = h.controller.viewModel();
            eq("#123456", vm3.editedColor().hex(), "HEX field parsed to edited color");
            check(hex.selectedColor().sameRgb(vm3.editedColor()) && rect.selectedColor().sameRgb(vm3.editedColor()),
                    "HEX input updates both pickers");
            check(Math.abs(hex.selectedHsv().hue() - rect.selectedHsv().hue()) < 1e-2f,
                    "both pickers share hue after HEX input");
            eq("18", rField.getText(), "R field updated after HEX");
            eq("52", gField.getText(), "G field updated after HEX");
            eq("86", bField.getText(), "B field updated after HEX");

            AppColor preset = PALETTE_SERVICE.all().get(7);
            h.controller.onPaletteSwatchClicked(preset);
            eq(savesBefore + 4, h.repo.saves, "palette click persists");
            ColorPickerViewModel vm4 = h.controller.viewModel();
            eq(preset.hex(), vm4.editedColor().hex(), "palette click sets edited color");
            check(hex.selectedColor().sameRgb(preset) && rect.selectedColor().sameRgb(preset),
                    "palette click updates both pickers");
            check(Math.abs(hex.selectedHsv().hue() - vm4.hsv().hue()) < 1e-3f, "hex hue synced from palette");
            check(Math.abs(rect.selectedHsv().hue() - vm4.hsv().hue()) < 1e-3f, "rect hue synced from palette");
            eq(preset.hex(), hexField.getText(), "HEX field updated from palette");

            h.controller.onAddCurrentClicked();
            eq(savesBefore + 5, h.repo.saves, "add current persists");
            AppColor otherMain = PALETTE_SERVICE.all().get(0);
            h.controller.onPaletteSwatchClicked(otherMain);
            eq(savesBefore + 6, h.repo.saves, "second palette click persists");
            h.controller.onSelectedSwatchClicked(0);
            eq(savesBefore + 6, h.repo.saves, "slot selection click does not persist");
            ColorPickerViewModel vm5 = h.controller.viewModel();
            eq(preset.hex(), vm5.editedColor().hex(), "slot selection edits slot color");
            check(hex.selectedColor().sameRgb(preset) && rect.selectedColor().sameRgb(preset),
                    "slot click updates both pickers to slot color");
            eq(preset.hex(), hexField.getText(), "HEX field shows slot color after slot click");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private static int absX(Component c) {
        int x = 0;
        Component cur = c;
        while (cur != null) {
            x += cur.getX();
            cur = cur.getParent();
        }
        return x;
    }

    private static int absY(Component c) {
        int y = 0;
        Component cur = c;
        while (cur != null) {
            y += cur.getY();
            cur = cur.getParent();
        }
        return y;
    }

    private static JTextField fieldByTooltip(List<JTextField> fields, String needle) {
        for (JTextField f : fields) {
            String tip = f.getToolTipText();
            if (tip != null && tip.contains(needle)) {
                return f;
            }
        }
        return null;
    }

    private static void layoutTree(Container c) {
        c.doLayout();
        for (Component ch : c.getComponents()) {
            if (ch instanceof Container nested) {
                layoutTree(nested);
            }
        }
    }

    private static void dispatchPress(JComponent c, int x, int y) {
        MouseEvent ev = new MouseEvent(c, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                MouseEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1);
        c.dispatchEvent(ev);
    }

    private static void dispatchDrag(JComponent c, int x, int y) {
        MouseEvent ev = new MouseEvent(c, MouseEvent.MOUSE_DRAGGED, System.currentTimeMillis(),
                MouseEvent.BUTTON1_DOWN_MASK, x, y, 0, false, MouseEvent.NOBUTTON);
        c.dispatchEvent(ev);
    }

    private static int countIceAround(BufferedImage img, int cx, int cy, int radius) {
        int count = 0;
        int x0 = Math.max(0, cx - radius);
        int x1 = Math.min(img.getWidth() - 1, cx + radius);
        int y0 = Math.max(0, cy - radius);
        int y1 = Math.min(img.getHeight() - 1, cy + radius);
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                if (isLightBlueIce(img.getRGB(x, y))) {
                    count++;
                }
            }
        }
        return count;
    }

    private static final class CardView implements ColorPickerView {
        final ColorPickerCard card;
        ColorPickerViewModel lastVm;
        StatusMessage lastStatus;
        int renders;
        int beeps;

        CardView(ColorPickerCard card) {
            this.card = card;
        }

        @Override
        public void render(ColorPickerViewModel viewModel) {
            lastVm = viewModel;
            renders++;
            card.showEditedColor(viewModel.editedColor(), viewModel.hsv(),
                    viewModel.editingMain() ? viewModel.activeMainRole() : null);
        }

        @Override
        public void showStatus(StatusMessage status) {
            lastStatus = status;
        }

        @Override
        public void beep() {
            beeps++;
        }
    }

    private void testHsvConversionAndHuePreservation() {
        int[][] primaries = {
                {0, 255, 0, 0},
                {60, 255, 255, 0},
                {120, 0, 255, 0},
                {180, 0, 255, 255},
                {240, 0, 0, 255},
                {300, 255, 0, 255},
                {360, 255, 0, 0}
        };
        for (int[] p : primaries) {
            int[] rgb = HsvColor.hsvToRgb(p[0], 1f, 1f);
            eq(p[1], rgb[0], "hsvToRgb R at hue " + p[0]);
            eq(p[2], rgb[1], "hsvToRgb G at hue " + p[0]);
            eq(p[3], rgb[2], "hsvToRgb B at hue " + p[0]);
        }
        int[] gray = HsvColor.hsvToRgb(210f, 0f, 0.5f);
        eq(gray[0], gray[1], "gray R=G");
        eq(gray[1], gray[2], "gray G=B");
        int[] black = HsvColor.hsvToRgb(123f, 1f, 0f);
        eq(0, black[0] + black[1] + black[2], "val 0 -> black");
        int[] white = HsvColor.hsvToRgb(123f, 0f, 1f);
        eq(255, white[0], "sat 0 val 1 -> white R");
        eq(255, white[1], "sat 0 val 1 -> white G");
        eq(255, white[2], "sat 0 val 1 -> white B");

        float[] red = HsvColor.rgbToHsv(255, 0, 0);
        eq(0f, red[0], "red hue");
        eq(1f, red[1], "red sat");
        eq(1f, red[2], "red val");
        eq(120f, HsvColor.rgbToHsv(0, 255, 0)[0], "green hue");
        eq(240f, HsvColor.rgbToHsv(0, 0, 255)[0], "blue hue");
        float[] whiteHsv = HsvColor.rgbToHsv(255, 255, 255);
        eq(0f, whiteHsv[1], "white sat");
        eq(1f, whiteHsv[2], "white val");
        float[] blackHsv = HsvColor.rgbToHsv(0, 0, 0);
        eq(0f, blackHsv[1], "black sat");
        eq(0f, blackHsv[2], "black val");
        float[] grayHsv = HsvColor.rgbToHsv(128, 128, 128);
        eq(0f, grayHsv[1], "gray sat");

        for (AppColor c : PALETTE_SERVICE.all()) {
            float[] hsv = HsvColor.rgbToHsv(c.r, c.g, c.b);
            int[] back = HsvColor.hsvToRgb(hsv[0], hsv[1], hsv[2]);
            check(Math.abs(back[0] - c.r) <= 1 && Math.abs(back[1] - c.g) <= 1 && Math.abs(back[2] - c.b) <= 1,
                    "round-trip palette color " + c.code + " -> " + back[0] + "," + back[1] + "," + back[2]);
        }

        ColorPickerPanel panel = new ColorPickerPanel(PALETTE_SERVICE.resolve(0, 240, 255));
        float hueBefore = panel.getHueDegrees();
        panel.setColor(PALETTE_SERVICE.resolve(128, 128, 128));
        eq(hueBefore, panel.getHueDegrees(), "gray keeps chosen hue");
        eq(0f, panel.getSaturationPercent(), "gray sat 0%");
        panel.setColor(PALETTE_SERVICE.resolve(0, 0, 0));
        eq(hueBefore, panel.getHueDegrees(), "black keeps chosen hue");
        eq(0f, panel.getValuePercent(), "black val 0%");
        AppColor picked = panel.setHsvFromUi(210f, 60f, 80f);
        check(Math.abs(panel.getHueDegrees() - 210f) < 1e-3f, "setHsvFromUi hue");
        check(Math.abs(panel.getSaturationPercent() - 60f) < 1e-3f, "setHsvFromUi sat");
        check(Math.abs(panel.getValuePercent() - 80f) < 1e-3f, "setHsvFromUi val");
        int[] expect = HsvColor.hsvToRgb(210f, 0.6f, 0.8f);
        eq(PALETTE_SERVICE.resolve(expect[0], expect[1], expect[2]), picked, "setHsvFromUi rgb");
        panel.setColor(PALETTE_SERVICE.resolve(128, 128, 128));
        eq(210f, panel.getHueDegrees(), "gray after Ui HSV keeps hue 210");
        panel.setHsv(new HsvColor(15f, 0.5f, 0.25f), PALETTE_SERVICE.resolve(1, 2, 3));
        check(Math.abs(panel.getHueDegrees() - 15f) < 1e-3f, "setHsv display hue");
        check(Math.abs(panel.getSaturationPercent() - 50f) < 1e-3f, "setHsv display sat");
        check(Math.abs(panel.getValuePercent() - 25f) < 1e-3f, "setHsv display val");
    }

    private void testInputHelpers() {
        eq(255, ColorInputParser.readClamped("300", 10, 0, 255), "clamp high");
        eq(0, ColorInputParser.readClamped("-5", 10, 0, 255), "clamp low");
        eq(10, ColorInputParser.readClamped("abc", 10, 0, 255), "invalid -> fallback");
        eq(42, ColorInputParser.readClamped(" 42 ", 10, 0, 255), "trim valid");
        eq(10, ColorInputParser.readClamped(null, 10, 0, 255), "null -> fallback");
        eq(360, ColorInputParser.readClamped("400", 0, 0, 360), "hue clamp 360");
        eq(100, ColorInputParser.readClamped("150", 0, 0, 100), "percent clamp 100");

        eq("цвет", RussianPlural.colorsWord(1), "1 цвет");
        eq("цвета", RussianPlural.colorsWord(2), "2 цвета");
        eq("цвета", RussianPlural.colorsWord(4), "4 цвета");
        eq("цветов", RussianPlural.colorsWord(5), "5 цветов");
        eq("цветов", RussianPlural.colorsWord(11), "11 цветов");
        eq("цветов", RussianPlural.colorsWord(14), "14 цветов");
        eq("цвет", RussianPlural.colorsWord(21), "21 цвет");
        eq("цвета", RussianPlural.colorsWord(44), "44 цвета");
        eq("цветов", RussianPlural.colorsWord(0), "0 цветов");
    }

    // ------------------------------------------------------------- controller fixtures

    private static final class CountingRepository implements ColorStateRepository {
        final JsonColorStateRepository delegate;
        int saves;
        String forcedSaveError;

        CountingRepository(Path path) {
            this.delegate = new JsonColorStateRepository(path, PALETTE_SERVICE);
        }

        @Override
        public Optional<ColorState> load() {
            return delegate.load();
        }

        @Override
        public void save(ColorState state) {
            if (forcedSaveError != null) {
                throw new StorageException(forcedSaveError);
            }
            saves++;
            delegate.save(state);
        }

        @Override
        public String locationDescription() {
            return delegate.locationDescription();
        }

        Path path() {
            return delegate.path();
        }
    }

    private static final class FakeView implements ColorPickerView {
        ColorPickerViewModel lastVm;
        StatusMessage lastStatus;
        int renders;
        int statusCount;
        int beeps;

        @Override
        public void render(ColorPickerViewModel viewModel) {
            lastVm = viewModel;
            renders++;
        }

        @Override
        public void showStatus(StatusMessage status) {
            lastStatus = status;
            statusCount++;
        }

        @Override
        public void beep() {
            beeps++;
        }
    }

    private static final class Harness {
        final Path file;
        final CountingRepository repo;
        final ColorSelectionService selection;
        final ColorPickerController controller;
        final FakeView view = new FakeView();

        Harness(Path file) {
            this(file, false);
        }

        Harness(Path file, boolean legacyBaseline) {
            this.file = file;
            this.repo = new CountingRepository(file);
            this.selection = new ColorSelectionService(repo, PALETTE_SERVICE);
            ColorSelectionService.LoadResult load = selection.loadOrDefault();
            if (legacyBaseline) {
                AppColor a1 = PALETTE_SERVICE.all().get(0);
                selection.state().clearSelected();
                for (MainColorRole role : MainColorRole.values()) {
                    selection.setMainColor(role, a1);
                }
                selection.selectMain();
            }
            this.controller = new ColorPickerController(selection, PALETTE_SERVICE, new AssignmentService(), load);
            controller.attachView(view);
        }
    }

    private Harness fresh() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-ctl-");
        return new Harness(dir.resolve("colors.json"));
    }

    private Harness freshLegacy() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-ctl-");
        return new Harness(dir.resolve("colors.json"), true);
    }

    private static void writeState(Path file, ColorState st) {
        new JsonColorStateRepository(file, PALETTE_SERVICE).save(st);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> readJson(Path file) throws IOException {
        return (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
    }

    private static void deleteTree(Path dir) throws IOException {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (java.util.stream.Stream<Path> s = Files.walk(dir)) {
            s.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        }
    }

    private Path tmpDir(Harness h) {
        return h.file.getParent();
    }

    // ------------------------------------------------------------- controller checks

    private void testControllerInitial() throws IOException {
        Harness h = fresh();
        try {
            ColorPickerViewModel vm = h.controller.viewModel();
            eq(PALETTE_SERVICE.defaultColor(), vm.mainColor(), "default main BACKLIGHT from icon scheme");
            eq(5, vm.mainColors().size(), "vm has 5 main role views");
            eq(List.of(MainColorRole.values()), vm.mainColors().stream().map(ColorPickerViewModel.MainColorView::role).toList(),
                    "main role views ordered");
            ru.macstudio.colorpicker.domain.model.DefaultColorScheme scheme = PALETTE_SERVICE.defaultScheme();
            for (ColorPickerViewModel.MainColorView view : vm.mainColors()) {
                eq(scheme.mainColors().get(view.role()), view.color(),
                        "default role color from icon scheme " + view.role().code());
                eq(view.role().glyph(), view.glyph(), "role view glyph " + view.role().code());
                eq(view.role().title(), view.title(), "role view title " + view.role().code());
                eq(view.role() == MainColorRole.BACKLIGHT, view.selected(),
                        "only BACKLIGHT role selected at start " + view.role().code());
            }
            eq(MainColorRole.BACKLIGHT, vm.activeMainRole(), "active main role BACKLIGHT at start");
            check(vm.editingMain(), "initial edit target is active main role");
            eq(scheme.selectedColors().size(), vm.selectedColors().size(), "selected cycle from icon scheme");
            eq(scheme.selectedColors(), vm.selectedColors(), "vm selected cycle equals icon scheme");
            check(vm.mainSelected(), "BACKLIGHT MAIN selected at start");
            check(vm.mainRoleSelected(MainColorRole.BACKLIGHT), "vm BACKLIGHT role flag true at start");
            check(!vm.mainRoleSelected(MainColorRole.INFINITY), "vm INFINITY role flag false at start");
            eq(-1, vm.selectedSmallIndex(), "small index none at start");
            eq(24, vm.paletteColors().size(), "vm has 24 palette presets");
            int backlightPresetIndex = -1;
            List<AppColor> allPresets = PALETTE_SERVICE.all();
            for (int i = 0; i < allPresets.size(); i++) {
                if (allPresets.get(i).sameRgb(scheme.mainColors().get(MainColorRole.BACKLIGHT))) {
                    backlightPresetIndex = i;
                    break;
                }
            }
            eq(backlightPresetIndex, vm.highlight().paletteIndex(),
                    "fresh highlight palette preset equals BACKLIGHT scheme color");
            check(vm.highlight().isPaletteHighlighted() == (backlightPresetIndex >= 0), "fresh palette frame flag");
            check(vm.highlight().highlightedWindows().isEmpty(), "fresh BACKLIGHT edits main -> no window frames");
            eq(44, vm.assignment().size(), "vm has hidden assignment 44 windows");
            eq(scheme.selectedColors().isEmpty(), vm.fallbackCycle(), "cycle fallback flag follows scheme");
            eq(Math.max(1, scheme.selectedColors().size()), vm.cycleLength(), "cycle length follows scheme");
            check(vm.canClearSelected() == !scheme.selectedColors().isEmpty(), "clear enabled with explicit cycle");
            check(h.view.renders >= 1, "attachView renders initial VM");
            eq(StatusMessage.Level.INFO, h.view.lastStatus.level(), "initial status info");
            check(h.view.lastStatus.text().contains("Файл будет создан при первом изменении: " + h.repo.locationDescription()),
                    "initial no-file status: " + h.view.lastStatus.text());
        } finally {
            deleteTree(tmpDir(h));
        }

        Harness existing = freshWithState((st) -> {
            st.addSelected(PALETTE_SERVICE.all().get(0));
            st.addSelected(PALETTE_SERVICE.all().get(7));
        });
        try {
            ColorPickerViewModel vm = existing.controller.viewModel();
            eq(PALETTE_SERVICE.all().get(6), vm.mainColor(), "loaded main B1");
            for (ColorPickerViewModel.MainColorView view : vm.mainColors()) {
                eq(PALETTE_SERVICE.all().get(6), view.color(), "loaded role B1 " + view.role().code());
            }
            eq(2, vm.selectedColors().size(), "loaded selected 2");
            check(vm.mainSelected(), "existing file: BACKLIGHT MAIN selected at start");
            check(vm.mainRoleSelected(MainColorRole.BACKLIGHT), "existing file: BACKLIGHT role flag true");
            check(!vm.mainRoleSelected(MainColorRole.LAPLACIAN), "existing file: other role flags false");
            eq(-1, vm.selectedSmallIndex(), "existing file: no auto small selection");
            eq(6, vm.highlight().paletteIndex(), "existing highlight palette preset B1 index 6");
            check(vm.highlight().isPaletteHighlighted(), "existing palette frame set");
            check(vm.highlight().highlightedWindows().isEmpty(), "existing BACKLIGHT edits main -> no window frames");
            eq(StatusMessage.Level.INFO, existing.view.lastStatus.level(), "loaded status info");
            check(existing.view.lastStatus.text().contains("Загружено при старте: " + existing.repo.locationDescription()),
                    "loaded status path");
            check(existing.view.lastStatus.text().contains("цикл: 2 цвета"), "loaded status cycle word");
        } finally {
            deleteTree(tmpDir(existing));
        }

        Path dir = Files.createTempDirectory("cp-selftest-ctl-bad-");
        try {
            Path broken = dir.resolve("colors.json");
            Files.writeString(broken, "{ broken", StandardCharsets.UTF_8);
            CountingRepository repo = new CountingRepository(broken);
            ColorSelectionService sel = new ColorSelectionService(repo, PALETTE_SERVICE);
            ColorSelectionService.LoadResult load = sel.loadOrDefault();
            check(load.errorMessage() != null, "load error message present");
            ColorPickerController ctl = new ColorPickerController(sel, PALETTE_SERVICE, new AssignmentService(), load);
            FakeView v = new FakeView();
            ctl.attachView(v);
            eq(StatusMessage.Level.WARN, v.lastStatus.level(), "load error -> WARN status");
            check(v.lastStatus.text().contains("Не удалось прочитать") && v.lastStatus.text().contains("цвет по умолчанию"),
                    "load error status text: " + v.lastStatus.text());
            eq(PALETTE_SERVICE.defaultColor(), ctl.viewModel().mainColor(),
                    "load error -> default main BACKLIGHT from icon scheme");
            eq(PALETTE_SERVICE.defaultScheme().selectedColors(), ctl.viewModel().selectedColors(),
                    "load error -> default cycle from icon scheme");
        } finally {
            deleteTree(dir);
        }
    }

    private Harness freshWithState(java.util.function.Consumer<ColorState> setup) throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-ctl-loaded-");
        Path file = dir.resolve("colors.json");
        ColorState st = new ColorState(PALETTE_SERVICE.all().get(6));
        setup.accept(st);
        writeState(file, st);
        return new Harness(file);
    }

    @SuppressWarnings("unchecked")
    private void testControllerPaletteClick() throws IOException {
        Harness h = freshWithState(st -> {
            st.addSelected(PALETTE_SERVICE.all().get(0));
            st.addSelected(PALETTE_SERVICE.all().get(7));
        });
        try {
            AppColor a1 = PALETTE_SERVICE.all().get(0);
            AppColor b1 = PALETTE_SERVICE.all().get(6);
            AppColor b2 = PALETTE_SERVICE.all().get(7);
            h.controller.onSelectedSwatchClicked(0);
            eq(0, h.controller.viewModel().selectedSmallIndex(), "small selected before palette click");
            int savesBefore = h.repo.saves;
            h.controller.onPaletteColorPicked(b2, HsvColor.fromRgb(b2.r, b2.g, b2.b));
            ColorPickerViewModel vm = h.controller.viewModel();
            eq(b1, vm.mainColor(), "palette click edits selected slot, main stays B1");
            eq("B1", vm.mainColor().code, "main code preserved");
            check(!vm.mainSelected(), "main not selected");
            eq(0, vm.selectedSmallIndex(), "palette click keeps small selection");
            eq(b2, vm.editedColor(), "palette preset becomes edited color");
            eq("B2", vm.editedColor().code, "preset code preserved");
            eq(List.of(b2, b2), vm.selectedColors(), "palette click edits selected slot only (duplicate allowed)");
            eq(b2, vm.paletteColors().get(7), "palette preset unchanged");
            eq(savesBefore + 1, h.repo.saves, "palette click persists immediately");
            Map<String, Object> json = readJson(h.file);
            eq("#481173", ((Map<String, Object>) json.get("main_color")).get("hex"), "file main unchanged B1");
            eq("B1", ((Map<String, Object>) json.get("main_color")).get("code"), "file main code B1");
            check(((List<Object>) json.get("palette")).isEmpty(), "file palette still []");
            List<Object> fileSelected = (List<Object>) json.get("selected_colors");
            eq(2, fileSelected.size(), "file selected size unchanged");
            eq("#CB11AB", ((Map<String, Object>) fileSelected.get(0)).get("hex"), "file selected slot edited to B2");
            eq("B2", ((Map<String, Object>) fileSelected.get(0)).get("code"), "file edited slot code B2");
            eq(StatusMessage.Level.OK, h.view.lastStatus.level(), "saved status level OK");
            check(h.view.lastStatus.text().startsWith("Сохранено: ")
                    && h.view.lastStatus.text().contains("Цвет позиции 1: B2")
                    && h.view.lastStatus.text().contains("из палитры проекта"),
                    "saved status text: " + h.view.lastStatus.text());

            // Совместимый вход тоже меняет выбранный слот и не сбрасывает выделение.
            AppColor a2 = PALETTE_SERVICE.all().get(1);
            h.controller.onPaletteSwatchClicked(a2);
            vm = h.controller.viewModel();
            eq(0, vm.selectedSmallIndex(), "compat palette click keeps selection");
            eq(a2, vm.selectedColors().get(0), "compat palette click edits selected slot");
            eq(b1, vm.mainColor(), "compat palette click keeps main");
            eq(a2, vm.paletteColors().get(1), "palette A2 unchanged");
            eq(savesBefore + 2, h.repo.saves, "compat palette click persists");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private void testControllerSwatchClicks() throws IOException {
        Harness h = freshWithState(st -> {
            st.addSelected(PALETTE_SERVICE.all().get(0));
            st.addSelected(PALETTE_SERVICE.all().get(7));
        });
        try {
            AppColor b1 = PALETTE_SERVICE.all().get(6);
            AppColor a1 = PALETTE_SERVICE.all().get(0);
            int saves0 = h.repo.saves;
            h.controller.onBigSwatchClicked();
            check(h.controller.viewModel().mainSelected(), "big click selects MAIN");
            eq(-1, h.controller.viewModel().selectedSmallIndex(), "big click clears small selection");
            eq(b1, h.controller.viewModel().editedColor(), "main click makes main editable");
            eq(saves0, h.repo.saves, "big click does not write file");
            eq(StatusMessage.Level.INFO, h.view.lastStatus.level(), "big click info status");
            check(h.view.lastStatus.text().contains("Выделен основной слот «Нижняя подсветка»"),
                    "big click status text: " + h.view.lastStatus.text());

            h.controller.onSelectedSwatchClicked(0);
            ColorPickerViewModel vm = h.controller.viewModel();
            eq(b1, vm.mainColor(), "small click does not copy its color to main");
            eq(a1, vm.editedColor(), "small click makes selected slot editable");
            check(!vm.mainSelected(), "small click clears main selection");
            eq(0, vm.selectedSmallIndex(), "small click selects SMALL 0");
            eq(List.of(a1, PALETTE_SERVICE.all().get(7)), vm.selectedColors(), "selected swatch unchanged");
            eq(saves0, h.repo.saves, "small click does not write file");
            eq(StatusMessage.Level.INFO, h.view.lastStatus.level(), "small click info status");
            check(h.view.lastStatus.text().contains("Выделен цвет позиции 1 из 2"), "small click status text");
            float hueA1 = HsvColor.rgbToHsv(a1.r, a1.g, a1.b)[0];
            check(Math.abs(vm.hsv().hue() - hueA1) < 0.01f, "picker HSV synced to selected slot color");

            h.controller.onSelectedSwatchClicked(7);
            eq(StatusMessage.Level.INFO, h.view.lastStatus.level(), "out-of-range small click ignored");
            eq(saves0, h.repo.saves, "out-of-range click does not save");
            eq(0, h.controller.viewModel().selectedSmallIndex(), "out-of-range keeps previous selection");

            h.controller.onBigSwatchClicked();
            check(h.controller.viewModel().mainSelected(), "big click again selects main");
            eq(-1, h.controller.viewModel().selectedSmallIndex(), "small selection cleared again");
            eq(b1, h.controller.viewModel().editedColor(), "main editable again");
            float hueB1 = HsvColor.rgbToHsv(b1.r, b1.g, b1.b)[0];
            check(Math.abs(h.controller.viewModel().hsv().hue() - hueB1) < 0.01f, "HSV synced back to main color");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    @SuppressWarnings("unchecked")
    private void testControllerPickerEdit() throws IOException {
        Harness h = freshWithState(st -> {
            st.addSelected(PALETTE_SERVICE.all().get(0));
            st.addSelected(PALETTE_SERVICE.all().get(7));
        });
        try {
            AppColor a1 = PALETTE_SERVICE.all().get(0);
            AppColor b1 = PALETTE_SERVICE.all().get(6);
            h.controller.onSelectedSwatchClicked(1);
            int saves0 = h.repo.saves;
            AppColor edited = AppColor.rgb(17, 34, 51);
            h.controller.onPickerColorChanged(edited, 210f, 60f, 80f);
            ColorPickerViewModel vm = h.controller.viewModel();
            eq(b1, vm.mainColor(), "picker edit does not touch main color");
            eq("#112233", vm.editedColor().hex(), "picker edit updates selected slot color");
            check(!vm.editedColor().isPalette(), "custom edit is not palette");
            eq(List.of(a1, edited), vm.selectedColors(), "picker edit mutates only selected slot");
            eq(1, vm.selectedSmallIndex(), "selection stays on small swatch");
            eq(210f, vm.hsv().hue(), "vm hsv hue");
            eq(0.6f, vm.hsv().saturation(), "vm hsv saturation");
            eq(0.8f, vm.hsv().value(), "vm hsv value");
            eq(PALETTE_SERVICE.all().get(7), PALETTE_SERVICE.findByRgb(203, 17, 171), "palette preset unchanged");
            eq(saves0 + 1, h.repo.saves, "picker edit persists when changed");
            Map<String, Object> json = readJson(h.file);
            eq("#481173", ((Map<String, Object>) json.get("main_color")).get("hex"), "file main unchanged");
            eq("#112233", ((Map<String, Object>) ((List<Object>) json.get("selected_colors")).get(1)).get("hex"),
                    "file selected slot edited");
            eq(StatusMessage.Level.OK, h.view.lastStatus.level(), "picker edit saved status");
            check(h.view.lastStatus.text().contains("Цвет позиции 2: Пользовательский #112233"), "picker status action");

            h.controller.onPickerColorChanged(AppColor.rgb(17, 34, 51), 210f, 60f, 80f);
            eq(saves0 + 1, h.repo.saves, "same color does not persist again");

            h.controller.onPickerColorChanged(AppColor.rgb(128, 128, 128), 210f, 0f, 50f);
            eq(210f, h.controller.viewModel().hsv().hue(), "gray picker keeps hue 210");
            eq("#808080", h.controller.viewModel().editedColor().hex(), "gray selected slot color");
            eq(b1, h.controller.viewModel().mainColor(), "gray edit keeps main");
            eq(saves0 + 2, h.repo.saves, "gray change persisted");

            h.controller.onPickerColorChanged(AppColor.rgb(72, 17, 115), 330f, 85f, 97f);
            eq("B1", h.controller.viewModel().editedColor().code, "picker color recognized as palette B1");
            eq("Фиолетовый WB", h.controller.viewModel().editedColor().name, "palette name preserved");
            eq(b1, h.controller.viewModel().mainColor(), "preset edit still keeps main");
            eq("B1", h.controller.viewModel().selectedColors().get(1).code, "selected slot got palette resolution");
            eq(saves0 + 3, h.repo.saves, "preset color change persisted");

            h.controller.onBigSwatchClicked();
            h.controller.onPickerColorChanged(AppColor.rgb(1, 2, 3), 100f, 50f, 50f);
            vm = h.controller.viewModel();
            eq("#010203", vm.mainColor().hex(), "main click + picker edits main only");
            eq("#010203", vm.editedColor().hex(), "edited target is main");
            eq("B1", vm.selectedColors().get(1).code, "selected slot stays B1 while main edited");
            eq(saves0 + 4, h.repo.saves, "main edit persisted");
            check(h.view.lastStatus.text().contains("Нижняя подсветка: Пользовательский #010203"), "main edit status action");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    @SuppressWarnings("unchecked")
    private void testControllerFields() throws IOException {
        Harness h = freshLegacy();
        try {
            int saves = h.repo.saves;
            h.controller.onHexSubmitted("112233");
            eq("#112233", h.controller.viewModel().mainColor().hex(), "HEX valid sets main");
            eq(saves + 1, h.repo.saves, "HEX valid persists");
            check(h.view.lastStatus.text().contains("Нижняя подсветка: Пользовательский #112233"), "HEX valid status");

            h.controller.onHexSubmitted("zzz");
            eq("#112233", h.controller.viewModel().mainColor().hex(), "bad HEX keeps previous color");
            eq(saves + 1, h.repo.saves, "bad HEX does not persist");
            eq(StatusMessage.Level.WARN, h.view.lastStatus.level(), "bad HEX warning");
            eq("HEX должен быть вида #RRGGBB — оставлено прежнее значение #112233", h.view.lastStatus.text(),
                    "bad HEX message");

            h.controller.onHexSubmitted("#CB11AB");
            eq("B2", h.controller.viewModel().mainColor().code, "HEX recognized as palette B2");
            eq(saves + 2, h.repo.saves, "HEX palette persists");
            float hueB2 = h.controller.viewModel().hsv().hue();
            float expectedHue = HsvColor.rgbToHsv(203, 17, 171)[0];
            check(Math.abs(hueB2 - expectedHue) < 0.01f, "HSV updated from palette color: " + hueB2);

            int savesBeforeNoop = h.repo.saves;
            float satBeforeNoop = h.controller.viewModel().hsv().saturation();
            float valBeforeNoop = h.controller.viewModel().hsv().value();
            h.controller.onHsvSubmitted("310", "92", "80");
            ColorPickerViewModel noopVm = h.controller.viewModel();
            eq("B2", noopVm.editedColor().code, "HSV no-op keeps edited color B2");
            eq(savesBeforeNoop, h.repo.saves, "HSV no-op does not persist");
            eq(hueB2, noopVm.hsv().hue(), "HSV no-op keeps hue");
            eq(satBeforeNoop, noopVm.hsv().saturation(), "HSV no-op keeps saturation");
            eq(valBeforeNoop, noopVm.hsv().value(), "HSV no-op keeps value");

            h.controller.onRgbSubmitted("300", "-5", "abc");
            ColorPickerViewModel vm = h.controller.viewModel();
            eq(255, vm.mainColor().r, "RGB R clamped 255");
            eq(0, vm.mainColor().g, "RGB G clamped 0");
            eq(171, vm.mainColor().b, "RGB B invalid -> fallback 171");
            eq(saves + 3, h.repo.saves, "RGB change persists");
            check(vm.selectedColors().isEmpty(), "RGB edit does not create list items");

            h.controller.onRgbSubmitted("203", "17", "171");
            eq("B2", h.controller.viewModel().mainColor().code, "RGB back to palette B2 recognized");
            eq(saves + 4, h.repo.saves, "RGB palette persists");

            h.controller.onHsvSubmitted("400", "150", "-10");
            vm = h.controller.viewModel();
            eq(360f, vm.hsv().hue(), "H clamped 360");
            eq(1f, vm.hsv().saturation(), "S clamped 1");
            eq(0f, vm.hsv().value(), "V clamped 0");
            eq("#000000", vm.mainColor().hex(), "HSV H360 S100 V0 -> black");
            eq(saves + 5, h.repo.saves, "HSV change persists");

            h.controller.onHsvSubmitted("210", "0", "50");
            vm = h.controller.viewModel();
            eq(210f, vm.hsv().hue(), "HSV gray keeps entered hue 210");
            eq(0f, vm.hsv().saturation(), "HSV gray sat 0");
            eq(0.5f, vm.hsv().value(), "HSV gray val 0.5");
            eq("#808080", vm.mainColor().hex(), "HSV gray RGB");
            eq(saves + 6, h.repo.saves, "HSV gray persists");

            h.controller.onHsvSubmitted("abc", "xyz", "42");
            vm = h.controller.viewModel();
            eq(210f, vm.hsv().hue(), "invalid H -> fallback 210");
            eq(0f, vm.hsv().saturation(), "invalid S -> fallback 0");
            eq(42, Math.round(vm.hsv().value() * 100f), "valid V 42");
            check(vm.selectedColors().isEmpty(), "HSV edits never touch selected list");

            Map<String, Object> json = readJson(h.file);
            Map<String, Object> mainNode = (Map<String, Object>) json.get("main_color");
            List<Object> mainRgb = (List<Object>) mainNode.get("rgb");
            eq(107, ((Number) mainRgb.get(0)).intValue(), "fallback H210 S0 V42% -> gray 107");
            check(((List<Object>) json.get("palette")).isEmpty(), "palette [] after field edits");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    @SuppressWarnings("unchecked")
    private void testControllerListActions() throws IOException {
        Harness h = freshWithState(st -> {
            st.setMainColor(PALETTE_SERVICE.all().get(7));
            st.addSelected(PALETTE_SERVICE.all().get(7));
        });
        try {
            AppColor b2 = PALETTE_SERVICE.all().get(7);
            AppColor custom = AppColor.rgb(17, 34, 51);
            h.controller.onSelectedSwatchClicked(0);
            eq(b2, h.controller.viewModel().editedColor(), "small slot selected for editing");
            int saves = h.repo.saves;
            h.controller.onAddCurrentClicked();
            eq(1, h.view.beeps, "duplicate add beeps");
            eq(StatusMessage.Level.WARN, h.view.lastStatus.level(), "duplicate add warning");
            check(h.view.lastStatus.text().contains("уже есть в списке (позиция 1) — дубль не добавлен"),
                    "duplicate text: " + h.view.lastStatus.text());
            eq(saves, h.repo.saves, "duplicate add does not persist");
            eq(1, h.controller.viewModel().selectedColors().size(), "duplicate not added");
            eq(b2, h.controller.viewModel().mainColor(), "duplicate add keeps main");

            h.controller.onPickerColorChanged(custom, 210f, 60f, 80f);
            eq(saves + 1, h.repo.saves, "color edit of selected slot persisted before add");
            ColorPickerViewModel vm = h.controller.viewModel();
            eq(b2, vm.mainColor(), "editing selected slot keeps main B2");
            eq(List.of(custom), vm.selectedColors(), "selected slot itself edited");
            h.controller.onAddCurrentClicked();
            vm = h.controller.viewModel();
            eq(List.of(custom, b2), vm.selectedColors(), "add main B2 at end after slot edit");
            eq(0, vm.selectedSmallIndex(), "add does not move selection automatically");
            eq(saves + 2, h.repo.saves, "add persists immediately");
            check(h.view.lastStatus.text().contains("добавлен в список (позиция 2 из 2)"), "add status text");
            eq(2, ((List<Object>) readJson(h.file).get("selected_colors")).size(), "file selected 2 after add");
            eq("#CB11AB", ((Map<String, Object>) readJson(h.file).get("main_color")).get("hex"), "file main stays B2");

            // select added swatch then move up -> selection follows, no save on plain select
            int savesAfterAdd = h.repo.saves;
            h.controller.onSelectedSwatchClicked(1);
            eq(1, h.controller.viewModel().selectedSmallIndex(), "selected added swatch");
            eq(b2, h.controller.viewModel().editedColor(), "added swatch editable");
            eq(savesAfterAdd, h.repo.saves, "plain small click does not persist");
            h.controller.onMoveSwatch(1, -1);
            vm = h.controller.viewModel();
            eq(List.of(b2, custom), vm.selectedColors(), "move up reorders");
            eq(0, vm.selectedSmallIndex(), "selection follows moved element");
            eq(b2, vm.editedColor(), "edited color follows selection");
            eq(savesAfterAdd + 1, h.repo.saves, "move persists");
            eq("#CB11AB", ((Map<String, Object>) ((List<Object>) readJson(h.file).get("selected_colors")).get(0)).get("hex"),
                    "file order after move");

            int savesBeforeNoMove = h.repo.saves;
            h.controller.onMoveSwatch(0, -1);
            eq(savesBeforeNoMove, h.repo.saves, "no-op move does not persist");

            // remove selected -> selection none (no auto-select neighbour), main unchanged
            h.controller.onRemoveSwatch(0);
            vm = h.controller.viewModel();
            eq(1, vm.selectedColors().size(), "remove leaves one color");
            check(!vm.mainSelected() && vm.selectedSmallIndex() == -1, "removing selected clears outline (NONE)");
            eq(b2, vm.mainColor(), "removing swatch keeps main color");
            eq(b2, vm.editedColor(), "selection cleared -> main editable");
            eq(savesBeforeNoMove + 1, h.repo.saves, "remove persists (saves incremented)");
            check(h.view.lastStatus.text().contains("осталось 1 цвет"), "remove status word");
            eq(1, ((List<Object>) readJson(h.file).get("selected_colors")).size(), "file selected 1 after remove");

            int savesBeforeClear = h.repo.saves;
            h.controller.onClearClicked();
            vm = h.controller.viewModel();
            check(vm.selectedColors().isEmpty(), "clear empties list");
            check(vm.fallbackCycle(), "clear -> fallback cycle");
            eq(1, vm.cycleLength(), "fallback cycle length 1");
            check(!vm.mainSelected() && vm.selectedSmallIndex() == -1, "clear keeps NONE selection");
            eq(b2, vm.mainColor(), "clear keeps main color");
            eq(b2, vm.editedColor(), "clear leaves main editable");
            eq(44, vm.assignment().size(), "assignment still 44 windows");
            eq(b2, vm.assignment().get(0).color(), "fallback assignment uses main");
            eq(savesBeforeClear + 1, h.repo.saves, "clear persists");
            check(h.view.lastStatus.text().contains("Список выбранных цветов очищен"), "clear status text");
            check(h.controller.status().text().startsWith("Сохранено: "), "clear saved status prefix");
            Map<String, Object> json = readJson(h.file);
            eq(Boolean.TRUE, ((Map<String, Object>) json.get("cycle")).get("fallback_to_main_color"), "file fallback true");
            eq(0, ((List<Object>) json.get("selected_colors")).size(), "file selected empty");

            h.controller.onClearClicked();
            eq(savesBeforeClear + 1, h.repo.saves, "second clear is no-op");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    @SuppressWarnings("unchecked")
    private void testControllerEmptySlot() throws IOException {
        Harness h = freshLegacy();
        try {
            AppColor a1 = PALETTE_SERVICE.all().get(0);
            AppColor b2 = PALETTE_SERVICE.all().get(7);
            AppColor custom = AppColor.rgb(17, 34, 51);
            int saves = 0;

            h.controller.onEmptySlotSelected();
            ColorPickerViewModel vm = h.controller.viewModel();
            check(vm.newSlotSelected(), "idle empty click selects NEW pending state");
            check(vm.pendingColor().sameRgb(a1), "empty list pending color = main color A1");
            eq(List.of(), vm.selectedColors(), "selecting new slot does not add to list");
            eq(SwatchSelection.Kind.NEW, h.selection.state().selectionKind(), "domain selection kind NEW");
            eq(a1, vm.mainColor(), "pending select keeps main A1");
            eq(a1, vm.editedColor(), "pending color is edit target");
            eq(saves, h.repo.saves, "pending select does not persist");
            check(!Files.exists(h.file), "pending select does not create file");
            check(h.view.lastStatus.text().contains("Выбран новый цвет")
                    && h.view.lastStatus.text().contains("ЛКМ по левой половине"), "pending select status: "
                    + h.view.lastStatus.text());

            h.controller.onPickerColorChanged(custom, 210f, 60f, 80f);
            vm = h.controller.viewModel();
            check(vm.pendingColor().sameRgb(custom), "picker edits pending color");
            eq(List.of(), vm.selectedColors(), "pending edit does not add list item");
            eq(a1, vm.mainColor(), "pending edit keeps main A1");
            eq(custom, vm.editedColor(), "edited pending color is edit target");
            eq(saves, h.repo.saves, "pending edit does not persist");
            check(!Files.exists(h.file), "pending edit creates no file");
            check(h.view.lastStatus.text().contains("новый цвет ещё не добавлен"), "pending edit status: "
                    + h.view.lastStatus.text());
            check(Math.abs(vm.hsv().hue() - 210f) < 1e-3f && Math.abs(vm.hsv().saturation() - 0.6f) < 1e-3f
                    && Math.abs(vm.hsv().value() - 0.8f) < 1e-3f, "pending edit updates HSV state");

            h.controller.onHexSubmitted("#112233");
            vm = h.controller.viewModel();
            eq("#112233", vm.pendingColor().hex(), "HEX field edits pending color");
            eq(saves, h.repo.saves, "pending HEX edit does not persist");
            h.controller.onRgbSubmitted("10", "20", "30");
            eq("#0A141E", h.controller.viewModel().pendingColor().hex(), "RGB fields edit pending color");
            eq(saves, h.repo.saves, "pending RGB edit does not persist");
            h.controller.onHsvSubmitted("300", "50", "40");
            vm = h.controller.viewModel();
            int[] hsvRgb = HsvColor.hsvToRgb(300f, 0.5f, 0.4f);
            check(vm.pendingColor().sameRgb(AppColor.rgb(hsvRgb[0], hsvRgb[1], hsvRgb[2])),
                    "HSV fields edit pending color");
            check(Math.abs(vm.hsv().hue() - 300f) < 1e-3f && Math.abs(vm.hsv().saturation() - 0.5f) < 1e-3f
                    && Math.abs(vm.hsv().value() - 0.4f) < 1e-3f, "pending HSV fields keep exact HSV");
            eq(saves, h.repo.saves, "pending HSV edit does not persist");
            h.controller.onHexSubmitted("#112233");
            eq("#112233", h.controller.viewModel().pendingColor().hex(), "pending back to #112233");

            h.controller.onEmptySlotRightClicked();
            vm = h.controller.viewModel();
            check(!vm.newSlotSelected(), "right half click cancels pending");
            check(vm.pendingColor() == null, "cancel clears pending color");
            eq(SwatchSelection.Kind.NONE, h.selection.state().selectionKind(), "cancel sets selection NONE");
            eq(List.of(), vm.selectedColors(), "cancel adds nothing");
            eq(a1, vm.mainColor(), "cancel keeps main");
            eq(a1, vm.editedColor(), "cancel returns edit target to main");
            eq(saves, h.repo.saves, "cancel does not persist");
            check(!Files.exists(h.file), "cancel leaves no file");
            check(h.view.lastStatus.text().contains("отменено"), "cancel status: " + h.view.lastStatus.text());

            h.controller.onEmptySlotSelected();
            check(h.controller.viewModel().pendingColor().sameRgb(a1), "pending starts from main when list empty");
            h.controller.onEmptySlotCommitted();
            vm = h.controller.viewModel();
            eq(List.of(a1), vm.selectedColors(), "left half commit adds pending color (main A1)");
            eq(0, vm.selectedSmallIndex(), "committed slot selected SMALL index 0");
            check(!vm.newSlotSelected() && vm.pendingColor() == null, "commit clears pending state");
            eq(SwatchSelection.Kind.SMALL, h.selection.state().selectionKind(), "commit selection SMALL");
            eq(a1, vm.mainColor(), "commit keeps main A1");
            eq(a1, vm.editedColor(), "committed slot is edit target");
            eq(saves + 1, h.repo.saves, "commit persists immediately");
            check(h.view.lastStatus.text().startsWith("Сохранено:"), "commit status starts with Сохранено");
            check(h.view.lastStatus.text().contains("добавлен и выделен (позиция 1 из 1)"),
                    "commit status text: " + h.view.lastStatus.text());
            eq(1, ((List<Object>) readJson(h.file).get("selected_colors")).size(), "file has 1 color after commit");

            h.controller.onEmptySlotSelected();
            vm = h.controller.viewModel();
            check(vm.pendingColor().sameRgb(a1), "pending starts from previous list element (last selected A1)");
            h.controller.onPickerColorChanged(custom, 210f, 60f, 80f);
            eq(saves + 1, h.repo.saves, "editing pending after list non-empty still does not persist");
            h.controller.onEmptySlotCommitted();
            vm = h.controller.viewModel();
            eq(2, vm.selectedColors().size(), "second committed slot appended");
            check(vm.selectedColors().get(1).sameRgb(custom), "second slot has edited pending color");
            eq(1, vm.selectedSmallIndex(), "second committed slot selected");
            eq(saves + 2, h.repo.saves, "second commit persists");
            check(h.view.lastStatus.text().contains("позиция 2 из 2"), "second commit status position");
            eq(2, ((List<Object>) readJson(h.file).get("selected_colors")).size(), "file has 2 colors");

            h.controller.onEmptySlotSelected();
            vm = h.controller.viewModel();
            check(vm.pendingColor().sameRgb(custom), "pending starts from last element (custom)");
            h.controller.onEmptySlotCommitted();
            vm = h.controller.viewModel();
            eq(3, vm.selectedColors().size(), "duplicate pending commit allowed");
            check(vm.selectedColors().get(1).sameRgb(custom) && vm.selectedColors().get(2).sameRgb(custom),
                    "duplicate color appended next to identical previous element");
            eq(2, vm.selectedSmallIndex(), "new duplicate slot selected (last)");
            eq(saves + 3, h.repo.saves, "duplicate commit persists");
            eq(0, h.view.beeps, "duplicate commit does not beep");
            eq(3, vm.cycleLength(), "cycle length 3 with duplicate");
            check(h.view.lastStatus.text().contains("позиция 3 из 3"), "duplicate commit status position");
            List<Object> fileColors = (List<Object>) readJson(h.file).get("selected_colors");
            eq(3, fileColors.size(), "file has 3 colors including duplicate");
            eq("#112233", ((Map<String, Object>) fileColors.get(1)).get("hex"), "file duplicate 1 hex");
            eq("#112233", ((Map<String, Object>) fileColors.get(2)).get("hex"), "file duplicate 2 hex");

            h.controller.onEmptySlotSelected();
            check(h.controller.viewModel().pendingColor().sameRgb(custom), "pending picks up duplicate last");
            h.controller.onEmptySlotRightClicked();
            vm = h.controller.viewModel();
            check(!vm.newSlotSelected() && vm.pendingColor() == null, "right click cancels after duplicate");
            eq(SwatchSelection.Kind.NONE, h.selection.state().selectionKind(), "cancel from SMALL -> NONE");
            eq(saves + 3, h.repo.saves, "cancel persists nothing");

            h.controller.onEmptySlotSelected();
            h.controller.onBigSwatchClicked();
            vm = h.controller.viewModel();
            check(!vm.newSlotSelected() && vm.pendingColor() == null, "big slot click resets pending");
            check(vm.mainSelected(), "big slot click selects MAIN");
            eq(saves + 3, h.repo.saves, "big click no persist");

            h.controller.onEmptySlotSelected();
            h.controller.onSelectedSwatchClicked(0);
            vm = h.controller.viewModel();
            check(!vm.newSlotSelected() && vm.pendingColor() == null, "small slot click resets pending");
            eq(0, vm.selectedSmallIndex(), "small slot click selects SMALL 0");
            eq(saves + 3, h.repo.saves, "small click no persist");

            h.controller.onEmptySlotSelected();
            h.controller.onPickerColorChanged(custom, 210f, 60f, 80f);
            h.controller.onPaletteSwatchClicked(b2);
            vm = h.controller.viewModel();
            check(vm.newSlotSelected(), "palette acts as ColorPicker: pending NEW selection preserved");
            check(vm.pendingColor() != null && vm.pendingColor().sameRgb(b2),
                    "palette click edits pending color to B2");
            eq(SwatchSelection.Kind.NEW, h.selection.state().selectionKind(), "palette click keeps NEW");
            eq(a1, vm.mainColor(), "palette click in pending keeps main A1");
            eq(b2, vm.editedColor(), "palette pending edit updates edited color");
            eq(saves + 3, h.repo.saves, "palette pending edit does not persist");
            eq(3, vm.selectedColors().size(), "palette click in pending keeps list");
            check(h.view.lastStatus.text().contains("из палитры проекта")
                    && h.view.lastStatus.text().contains("новый цвет ещё не добавлен"),
                    "pending palette status: " + h.view.lastStatus.text());

            h.controller.onEmptySlotRightClicked();
            vm = h.controller.viewModel();
            check(!vm.newSlotSelected() && vm.pendingColor() == null, "right click cancels pending palette edit");
            eq(SwatchSelection.Kind.NONE, h.selection.state().selectionKind(), "cancel after palette edit -> NONE");
            eq(a1, vm.mainColor(), "cancel after palette edit keeps main A1");
            eq(saves + 3, h.repo.saves, "cancel after palette edit persists nothing");

            h.controller.onPaletteSwatchClicked(b2);
            vm = h.controller.viewModel();
            eq(SwatchSelection.Kind.NONE, h.selection.state().selectionKind(), "palette click in NONE stays NONE");
            eq(b2, vm.mainColor(), "palette click with NONE edits main B2");
            eq(saves + 4, h.repo.saves, "palette main edit persists once (pending edit not saved)");
            eq(3, vm.selectedColors().size(), "palette click keeps list");

            h.controller.onEmptySlotSelected();
            h.controller.onAddCurrentClicked();
            vm = h.controller.viewModel();
            check(!vm.newSlotSelected() && vm.pendingColor() == null, "add button resets pending");
            eq(4, vm.selectedColors().size(), "add button appends main B2");
            eq(SwatchSelection.Kind.NONE, h.selection.state().selectionKind(), "add button keeps selection NONE");
            eq(saves + 5, h.repo.saves, "add button persists");
            check(vm.selectedColors().get(3).sameRgb(b2), "added color is main B2");

            h.controller.onEmptySlotSelected();
            h.controller.onAddCurrentClicked();
            vm = h.controller.viewModel();
            check(!vm.newSlotSelected() && vm.pendingColor() == null, "duplicate add button resets pending");
            eq(1, h.view.beeps, "duplicate add button beeps");
            eq(4, vm.selectedColors().size(), "duplicate add button adds nothing");
            eq(saves + 5, h.repo.saves, "duplicate add button does not persist");

            h.controller.onEmptySlotSelected();
            h.controller.onMoveSwatch(1, 1);
            vm = h.controller.viewModel();
            check(!vm.newSlotSelected() && vm.pendingColor() == null, "move resets pending");
            eq(saves + 6, h.repo.saves, "move persists");

            h.controller.onEmptySlotSelected();
            h.controller.onRemoveSwatch(0);
            vm = h.controller.viewModel();
            check(!vm.newSlotSelected() && vm.pendingColor() == null, "remove resets pending");
            eq(3, vm.selectedColors().size(), "remove drops one color");
            eq(saves + 7, h.repo.saves, "remove persists");

            h.controller.onEmptySlotSelected();
            h.controller.onClearClicked();
            vm = h.controller.viewModel();
            check(!vm.newSlotSelected() && vm.pendingColor() == null, "clear resets pending");
            check(vm.selectedColors().isEmpty(), "clear empties list");
            eq(SwatchSelection.Kind.NONE, h.selection.state().selectionKind(), "clear keeps NONE");
            eq(saves + 8, h.repo.saves, "clear persists");

            h.controller.onEmptySlotSelected();
            check(h.controller.viewModel().newSlotSelected(), "pending can be selected with empty list");
            h.controller.onClearClicked();
            vm = h.controller.viewModel();
            check(!vm.newSlotSelected() && vm.pendingColor() == null, "clear on empty list still resets pending");
            eq(SwatchSelection.Kind.NONE, h.selection.state().selectionKind(), "clear-empty selects NONE");
            eq(saves + 8, h.repo.saves, "clear-empty no persist");
            eq(b2, vm.editedColor(), "clear-empty returns to main B2");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    @SuppressWarnings("unchecked")
    private void testControllerSaveError() throws IOException {
        Harness h = fresh();
        try {
            h.repo.forcedSaveError = "disk full";
            h.controller.onPaletteSwatchClicked(PALETTE_SERVICE.all().get(7));
            eq("B2", h.controller.viewModel().mainColor().code, "UI state applied despite save error");
            eq(-1, h.controller.viewModel().selectedSmallIndex(), "selection cleared despite save error");
            eq(StatusMessage.Level.WARN, h.view.lastStatus.level(), "save error warning level");
            check(h.view.lastStatus.text().startsWith("Ошибка сохранения " + h.repo.locationDescription()),
                    "save error prefix: " + h.view.lastStatus.text());
            check(h.view.lastStatus.text().contains("disk full") && h.view.lastStatus.text().contains("из палитры проекта"),
                    "save error detail + action");
            check(!Files.exists(h.file), "failed save did not create file");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    @SuppressWarnings("unchecked")
    private void testControllerRoles() throws IOException {
        Harness h = freshWithState(st -> {
            st.setMainColor(MainColorRole.BACKLIGHT, PALETTE_SERVICE.all().get(6));
            st.setMainColor(MainColorRole.INFINITY, PALETTE_SERVICE.all().get(1));
            st.setMainColor(MainColorRole.CLOSED_DOUBLE_INTEGRAL, PALETTE_SERVICE.all().get(12));
            st.setMainColor(MainColorRole.LAPLACIAN, PALETTE_SERVICE.all().get(18));
            st.setMainColor(MainColorRole.PARTIAL_DERIVATIVE, PALETTE_SERVICE.all().get(5));
            st.addSelected(PALETTE_SERVICE.all().get(0));
            st.addSelected(PALETTE_SERVICE.all().get(7));
        });
        try {
            AppColor b1 = PALETTE_SERVICE.all().get(6);
            AppColor a2 = PALETTE_SERVICE.all().get(1);
            AppColor c1 = PALETTE_SERVICE.all().get(12);
            AppColor d1 = PALETTE_SERVICE.all().get(18);
            AppColor a6 = PALETTE_SERVICE.all().get(5);
            AppColor a1 = PALETTE_SERVICE.all().get(0);
            AppColor b2 = PALETTE_SERVICE.all().get(7);
            int[] pickedRgb = HsvColor.hsvToRgb(210f, 0.6f, 0.8f);
            AppColor picked = AppColor.rgb(pickedRgb[0], pickedRgb[1], pickedRgb[2]);

            ColorPickerCard card = new ColorPickerCard(h.controller);
            CardView cv = new CardView(card);
            h.controller.attachView(cv);
            List<HexagonalColorPicker> hexes = new ArrayList<>();
            collectComponents(card, HexagonalColorPicker.class, hexes);
            List<ColorPickerPanel> rects = new ArrayList<>();
            collectComponents(card, ColorPickerPanel.class, rects);
            List<JTextField> fields = new ArrayList<>();
            collectComponents(card, JTextField.class, fields);
            List<javax.swing.JLabel> labels = new ArrayList<>();
            collectComponents(card, javax.swing.JLabel.class, labels);
            HexagonalColorPicker hex = hexes.get(0);
            ColorPickerPanel rect = rects.get(0);
            JTextField hexField = fieldByTooltip(fields, "HEX");
            JTextField rField = fieldByTooltip(fields, "Канал R");
            JTextField gField = fieldByTooltip(fields, "Канал G");
            JTextField bField = fieldByTooltip(fields, "Канал B");
            JTextField hField = fieldByTooltip(fields, "Оттенок H");
            check(hexField != null && rField != null && gField != null && bField != null && hField != null,
                    "role test fields found");
            int saves0 = h.repo.saves;

            h.controller.onMainSwatchClicked(MainColorRole.INFINITY);
            ColorPickerViewModel vm = h.controller.viewModel();
            eq(MainColorRole.INFINITY, vm.activeMainRole(), "clicked role INFINITY active");
            check(vm.mainSelected(), "MAIN selected after role click");
            check(vm.mainRoleSelected(MainColorRole.INFINITY), "INFINITY role outline flag true");
            check(!vm.mainRoleSelected(MainColorRole.BACKLIGHT), "BACKLIGHT role outline flag false");
            check(!vm.mainRoleSelected(MainColorRole.LAPLACIAN), "LAPLACIAN role outline flag false");
            eq(a2, vm.editedColor(), "edited color is INFINITY role color A2");
            eq(a2, vm.mainColor(), "legacy mainColor accessor returns active role color");
            check(hex.selectedColor().sameRgb(a2) && rect.selectedColor().sameRgb(a2),
                    "both pickers show INFINITY role color");
            eq(a2.hex(), hexField.getText(), "HEX field shows INFINITY role color");
            check(statusContains(labels, "Бесконечность"), "card subtitle shows role title when main role targeted");
            eq(saves0, h.repo.saves, "role click does not persist");
            eq(StatusMessage.Level.INFO, cv.lastStatus.level(), "role click INFO status");
            check(cv.lastStatus.text().contains("Бесконечность"), "role click status carries role title: "
                    + cv.lastStatus.text());

            h.controller.onPickerColorChanged(picked, 210f, 60f, 80f);
            vm = h.controller.viewModel();
            eq(picked, vm.mainView(MainColorRole.INFINITY).color(), "picker edit updates INFINITY role");
            eq(b1, vm.mainView(MainColorRole.BACKLIGHT).color(), "BACKLIGHT unchanged by INFINITY edit");
            eq(c1, vm.mainView(MainColorRole.CLOSED_DOUBLE_INTEGRAL).color(), "CLOSED unchanged");
            eq(d1, vm.mainView(MainColorRole.LAPLACIAN).color(), "LAPLACIAN unchanged");
            eq(a6, vm.mainView(MainColorRole.PARTIAL_DERIVATIVE).color(), "PARTIAL unchanged");
            eq(List.of(a1, b2), vm.selectedColors(), "selected list unchanged by role edit");
            eq(saves0 + 1, h.repo.saves, "role edit persists immediately");
            check(hex.selectedColor().sameRgb(picked) && rect.selectedColor().sameRgb(picked),
                    "both pickers synced after role edit");
            check(cv.lastStatus.text().contains("Бесконечность: Пользовательский " + picked.hex()),
                    "role edit status carries role title: " + cv.lastStatus.text());
            Map<String, Object> json = readJson(h.file);
            eq("#481173", ((Map<String, Object>) json.get("main_color")).get("hex"),
                    "main_color mirror stays BACKLIGHT B1 after INFINITY edit");
            eq(picked.hex(), roleNode(json, MainColorRole.INFINITY).get("hex"), "INFINITY persisted in main_colors");
            eq("#481173", roleNode(json, MainColorRole.BACKLIGHT).get("hex"), "BACKLIGHT persisted B1");
            eq("#007FFF", roleNode(json, MainColorRole.CLOSED_DOUBLE_INTEGRAL).get("hex"), "CLOSED persisted C1");

            h.controller.onHexSubmitted("#123456");
            vm = h.controller.viewModel();
            eq("#123456", vm.mainView(MainColorRole.INFINITY).color().hex(), "HEX edits active INFINITY role");
            eq(b1, vm.mainView(MainColorRole.BACKLIGHT).color(), "HEX edit keeps BACKLIGHT");
            eq(saves0 + 2, h.repo.saves, "HEX role edit persists");
            check(hex.selectedColor().sameRgb(AppColor.rgb(18, 52, 86))
                    && rect.selectedColor().sameRgb(AppColor.rgb(18, 52, 86)),
                    "HEX role edit updates both pickers");
            eq("18", rField.getText(), "R field synced for role edit");
            eq("52", gField.getText(), "G field synced for role edit");
            eq("86", bField.getText(), "B field synced for role edit");
            check(cv.lastStatus.text().contains("Бесконечность: Пользовательский #123456"),
                    "HEX role status carries role title");
            json = readJson(h.file);
            eq("#123456", roleNode(json, MainColorRole.INFINITY).get("hex"), "INFINITY HEX persisted");
            eq("#481173", ((Map<String, Object>) json.get("main_color")).get("hex"), "main_color mirror still B1");

            h.controller.onMainSwatchClicked(MainColorRole.LAPLACIAN);
            vm = h.controller.viewModel();
            eq(MainColorRole.LAPLACIAN, vm.activeMainRole(), "LAPLACIAN active");
            check(vm.mainRoleSelected(MainColorRole.LAPLACIAN), "LAPLACIAN outlined");
            check(!vm.mainRoleSelected(MainColorRole.INFINITY), "INFINITY outline cleared");
            eq(d1, vm.editedColor(), "edited color is LAPLACIAN role color D1");
            check(hex.selectedColor().sameRgb(d1) && rect.selectedColor().sameRgb(d1),
                    "pickers synced to LAPLACIAN role color");
            eq(d1.hex(), hexField.getText(), "HEX field synced to LAPLACIAN role color");
            check(Math.abs(hex.selectedHsv().hue() - rect.selectedHsv().hue()) < 1e-2f,
                    "both pickers share hue after role switch");
            eq(saves0 + 2, h.repo.saves, "role switch does not persist");
            check(statusContains(labels, "Лапласиан"), "subtitle switches to LAPLACIAN role");
            check(cv.lastStatus.text().contains("Лапласиан"), "role click status for LAPLACIAN");

            h.controller.onPaletteSwatchClicked(b2);
            vm = h.controller.viewModel();
            eq(b2, vm.mainView(MainColorRole.LAPLACIAN).color(), "palette click edits active LAPLACIAN role");
            eq(AppColor.rgb(18, 52, 86), vm.mainView(MainColorRole.INFINITY).color(), "INFINITY stays edited color");
            eq(b1, vm.mainView(MainColorRole.BACKLIGHT).color(), "BACKLIGHT stays B1");
            eq(List.of(a1, b2), vm.selectedColors(), "palette role edit keeps selected list");
            eq(saves0 + 3, h.repo.saves, "palette role edit persists");
            check(hex.selectedColor().sameRgb(b2) && rect.selectedColor().sameRgb(b2),
                    "palette role edit syncs both pickers");
            check(cv.lastStatus.text().contains("Лапласиан: B2 · Маджента WB"), "palette role status title: "
                    + cv.lastStatus.text());
            json = readJson(h.file);
            eq("#CB11AB", roleNode(json, MainColorRole.LAPLACIAN).get("hex"), "LAPLACIAN palette edit persisted");
            eq("#123456", roleNode(json, MainColorRole.INFINITY).get("hex"), "INFINITY persisted separate");
            eq("#481173", ((Map<String, Object>) json.get("main_color")).get("hex"), "main_color mirror untouched");

            h.controller.onSelectedSwatchClicked(0);
            vm = h.controller.viewModel();
            eq(0, vm.selectedSmallIndex(), "small slot selected");
            check(!vm.mainSelected(), "MAIN outline cleared when SMALL selected");
            eq(a1, vm.editedColor(), "edited color is selected small slot A1");
            check(!vm.editingMain(), "SMALL is not main target");
            check(hex.selectedColor().sameRgb(a1) && rect.selectedColor().sameRgb(a1),
                    "pickers synced to selected small slot");
            eq(MainColorRole.LAPLACIAN, vm.activeMainRole(), "last main role remembered while SMALL selected");
            h.controller.onMainSwatchClicked(MainColorRole.LAPLACIAN);
            vm = h.controller.viewModel();
            eq(b2, vm.editedColor(), "returning to LAPLACIAN role shows its edited color B2");
            check(hex.selectedColor().sameRgb(b2) && rect.selectedColor().sameRgb(b2),
                    "pickers synced back to role after SMALL");
            check(cv.lastStatus.text().contains("Лапласиан"), "role click after SMALL status");
            h.controller.onMainSwatchClicked(null);
            eq(MainColorRole.LAPLACIAN, h.controller.viewModel().activeMainRole(), "null role click ignored");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    @SuppressWarnings("unchecked")
    private void testControllerRolePendingAndAdd() throws IOException {
        Harness h = freshWithState(st -> {
            st.setMainColor(MainColorRole.BACKLIGHT, PALETTE_SERVICE.all().get(6));
            st.setMainColor(MainColorRole.INFINITY, PALETTE_SERVICE.all().get(1));
            st.setMainColor(MainColorRole.CLOSED_DOUBLE_INTEGRAL, PALETTE_SERVICE.all().get(12));
            st.setMainColor(MainColorRole.LAPLACIAN, PALETTE_SERVICE.all().get(18));
            st.replaceSelected(List.of());
        });
        try {
            AppColor b1 = PALETTE_SERVICE.all().get(6);
            AppColor a2 = PALETTE_SERVICE.all().get(1);
            AppColor c1 = PALETTE_SERVICE.all().get(12);
            AppColor d1 = PALETTE_SERVICE.all().get(18);
            AppColor custom = AppColor.rgb(17, 34, 51);
            int saves = h.repo.saves;

            h.controller.onMainSwatchClicked(MainColorRole.INFINITY);
            eq(a2, h.controller.viewModel().editedColor(), "INFINITY role editable");
            int savesBefore = h.repo.saves;
            h.controller.onEmptySlotSelected();
            ColorPickerViewModel vm = h.controller.viewModel();
            check(vm.newSlotSelected(), "NEW selected");
            eq(a2, vm.pendingColor(), "empty list pending starts from active role INFINITY color A2, not BACKLIGHT B1");
            eq(savesBefore, h.repo.saves, "pending select does not persist");
            eq(a2, vm.editedColor(), "pending color is edit target");

            h.controller.onPickerColorChanged(custom, 210f, 60f, 80f);
            vm = h.controller.viewModel();
            eq(custom, vm.pendingColor(), "pending edit updates pending only");
            eq(a2, vm.mainView(MainColorRole.INFINITY).color(), "pending edit keeps INFINITY role color");
            eq(b1, vm.mainView(MainColorRole.BACKLIGHT).color(), "pending edit keeps BACKLIGHT color");
            eq(savesBefore, h.repo.saves, "pending edit does not persist");

            h.controller.onEmptySlotRightClicked();
            vm = h.controller.viewModel();
            eq(SwatchSelection.Kind.NONE, h.selection.state().selectionKind(), "cancel -> NONE");
            eq(MainColorRole.INFINITY, vm.activeMainRole(), "active role remembered as INFINITY after NONE");
            eq(a2, vm.editedColor(), "NONE edit target returns to last active role INFINITY color A2");
            check(h.view.lastStatus.text().contains("отменено") && h.view.lastStatus.text().contains("Бесконечность"),
                    "cancel status names active role: " + h.view.lastStatus.text());
            eq(savesBefore, h.repo.saves, "cancel does not persist");

            h.controller.onAddCurrentClicked();
            vm = h.controller.viewModel();
            eq(List.of(a2), vm.selectedColors(), "Add button adds active role INFINITY color A2");
            eq(savesBefore + 1, h.repo.saves, "add active role persists");
            check(h.view.lastStatus.text().contains("роль «Бесконечность»"), "add status names active role: "
                    + h.view.lastStatus.text());
            h.controller.onAddCurrentClicked();
            eq(1, h.view.beeps, "duplicate active role color beeps");
            eq(1, vm.selectedColors().size(), "duplicate active role color not added");
            eq(savesBefore + 1, h.repo.saves, "duplicate add does not persist");

            h.controller.onMainSwatchClicked(MainColorRole.CLOSED_DOUBLE_INTEGRAL);
            h.controller.onEmptySlotSelected();
            vm = h.controller.viewModel();
            eq(a2, vm.pendingColor(), "non-empty list pending starts from last selected A2, not active role C1");
            h.controller.onEmptySlotRightClicked();

            h.controller.onAddCurrentClicked();
            vm = h.controller.viewModel();
            eq(List.of(a2, c1), vm.selectedColors(), "add active CLOSED role color C1 at end");
            eq(savesBefore + 2, h.repo.saves, "second active role add persists");

            h.controller.onSelectedSwatchClicked(0);
            h.controller.onPickerColorChanged(custom, 210f, 60f, 80f);
            vm = h.controller.viewModel();
            eq(List.of(custom, c1), vm.selectedColors(), "small slot edited to custom");
            eq(b1, vm.mainView(MainColorRole.BACKLIGHT).color(), "small edit keeps BACKLIGHT B1");
            eq(a2, vm.mainView(MainColorRole.INFINITY).color(), "small edit keeps INFINITY A2");
            eq(MainColorRole.CLOSED_DOUBLE_INTEGRAL, vm.activeMainRole(), "active role stays CLOSED in SMALL");
            h.controller.onAddCurrentClicked();
            eq(2, h.view.beeps, "active CLOSED color C1 duplicate rejected even while SMALL custom edited");
            eq(savesBefore + 3, h.repo.saves, "small edit persisted; duplicate add no persist");

            h.controller.onClearClicked();
            eq(savesBefore + 4, h.repo.saves, "clear persists");
            h.controller.onMainSwatchClicked(MainColorRole.CLOSED_DOUBLE_INTEGRAL);
            h.controller.onEmptySlotSelected();
            vm = h.controller.viewModel();
            eq(c1, vm.pendingColor(), "empty list pending starts from active CLOSED role color C1");
            h.controller.onEmptySlotRightClicked();

            h.controller.onMainSwatchClicked(MainColorRole.LAPLACIAN);
            h.controller.onBigSwatchClicked();
            vm = h.controller.viewModel();
            eq(MainColorRole.LAPLACIAN, vm.activeMainRole(), "legacy big click selects last active role");
            check(vm.mainRoleSelected(MainColorRole.LAPLACIAN), "legacy big click outlines LAPLACIAN");
            eq(d1, vm.editedColor(), "legacy big click edits active LAPLACIAN color D1");
            eq(savesBefore + 4, h.repo.saves, "legacy big click does not persist");

            Map<String, Object> json = readJson(h.file);
            eq("#481173", ((Map<String, Object>) json.get("main_color")).get("hex"),
                    "main_color mirror remains BACKLIGHT B1");
            eq("#007FFF", roleNode(json, MainColorRole.CLOSED_DOUBLE_INTEGRAL).get("hex"),
                    "CLOSED role persisted in main_colors");
            eq("#00F0FF", roleNode(json, MainColorRole.INFINITY).get("hex"),
                    "INFINITY role persisted in main_colors");
            eq(0, ((List<Object>) json.get("selected_colors")).size(), "clear persisted empty selected");
            eq(saves, savesBefore, "sanity: saves counter initial");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    private static boolean statusContains(List<javax.swing.JLabel> labels, String text) {
        for (javax.swing.JLabel label : labels) {
            if (label.getText() != null && label.getText().contains(text)) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> roleNode(Map<String, Object> root, MainColorRole role) {
        List<Object> nodes = (List<Object>) root.get("main_colors");
        for (Object nodeObj : nodes) {
            Map<String, Object> node = (Map<String, Object>) nodeObj;
            if (role.code().equals(node.get("role"))) {
                return node;
            }
        }
        throw new AssertionError("role node not found: " + role.code());
    }

    private void testStandTonemap() {
        eq(0.0, StandTonemap.inverse(0.0), "inverse(0)");
        double white = StandTonemap.inverse(1.0);
        check(white > 7.0 && white < 7.5, "inverse(1) is about 7.24: " + white);
        for (double x = 0.05; x <= 7.0; x += 0.05) {
            double back = StandTonemap.inverse(StandTonemap.forward(x));
            check(Math.abs(StandTonemap.forward(back) - StandTonemap.forward(x)) < 1e-9, "round-trip at " + x);
        }
        eq(0.0f, StandTonemap.emissive(0), "black has zero emissive");
        check(StandTonemap.emissive(255) > 7.0f, "white has large emissive");
        double previous = -1.0;
        for (int channel = 0; channel <= 255; channel++) {
            double value = StandTonemap.emissive(channel);
            check(value >= previous, "emissive is monotonic at " + channel);
            previous = value;
        }
    }

    private void testStandCameraFit() {
        float[] min = {-145f, -7f, -145f};
        float[] max = {145f, 147f, 145f};
        float wide = StandCamera.fitDistance(min, max, 30f, 1.083f);
        float poster = StandCamera.fitDistance(min, max, 30f, 1210f / 250f);
        float narrow = StandCamera.fitDistance(min, max, 30f, 0.5f);
        check(wide > 250f, "distance is beyond the model: " + wide);
        check(Math.abs(wide - 1168f) < 12f, "sphere distance of docked panel is about 1168 mm: " + wide);
        check(Math.abs(wide - poster) < 1e-3f,
                "fitDistance is view-independent (docked vs poster): " + wide + " vs " + poster);
        check(narrow > wide, "narrow aspect needs a larger distance");
        float[] center = StandCamera.center(min, max);
        StandOrbitPose pose = StandOrbitPose.fromYawPitchRoll(0f, 15f, 0f);
        float[] eye = StandCamera.eye(pose, center, wide);
        float[] clip = StandCamera.transformPoint(StandCamera.viewProj(pose, center, wide, 30f, 5f), center);
        check(Math.abs(clip[0] / clip[3]) < 0.01f && Math.abs(clip[1] / clip[3]) < 0.01f,
                "model center maps to screen center");
        float sphere = StandCamera.radius(min, max);
        float minDistance = Math.max(wide * StandOrbitPose.MIN_ZOOM, sphere * 1.05f);
        float[] nearEye = StandCamera.eye(pose, center, minDistance);
        check(eyeDistance(nearEye, center) > sphere,
                "eye stays outside model sphere at min zoom: " + eyeDistance(nearEye, center) + " > " + sphere);
    }

    private void testStandAdaptiveFillScale() {
        float[] min = {-145f, -7f, -145f};
        float[] max = {145f, 147f, 145f};
        int refW = ColorPickerLayoutState.VIEW_MIN_WIDTH;
        int refH = ColorPickerLayoutState.VIEW_MIN_HEIGHT;
        eq(490, refW, "fill view minimum width 490");
        eq(466, refH, "fill view minimum height 466");
        eq(360f, StandCamera.TABLE_RADIUS, "table disk radius 360 mm");
        eq(-7.2f, StandCamera.TABLE_Y, "table disk y -7.2 mm");
        eq(StandCamera.TABLE_RADIUS, StandOverlayMesh.TABLE_RADIUS, "overlay uses camera table radius");
        eq(-12.2f, StandOverlayMesh.TABLE_Y, "overlay table lowered under 5 mm feet");
        eq(55f, StandCamera.GLOW_MARGIN_MM, "glow margin 55 mm");
        eq(0.5f, StandCamera.SHADOW_FRACTION, "half-shadow fraction 0.5");
        eq(36f, StandCamera.SHADOW_ARC_DEG, "half-shadow arc ±36 deg");
        eq(12, StandCamera.SHADOW_ARC_STEPS, "half-shadow arc steps 12");
        eq(96, StandCamera.GLOW_RING_SAMPLES, "glow ring samples 96");
        eq(0.04f, StandCamera.VIEW_FILL_MARGIN, "side/top margin 4%");
        eq(0.08f, StandCamera.VIEW_FILL_MARGIN_BOTTOM, "bottom margin 8%");
        eq(200f, StandCamera.glowRadius(min, max), "glow radius = 145 + 55 = 200 mm");
        eq(280f, StandCamera.shadowRadius(min, max), "half-shadow radius = 200 + 160*0.5 = 280 mm");
        float[][] samples = StandCamera.fillSamples(min, max);
        eq(8 + 96 + 13, samples.length, "fill samples: 8 corners + 96 glow ring + 13 arc");
        StandOrbitPose pose = StandOrbitPose.canonical();
        float[] center = StandCamera.center(min, max);
        float sphere = StandCamera.radius(min, max);
        float margin = StandCamera.VIEW_FILL_MARGIN;
        float bottomMargin = StandCamera.VIEW_FILL_MARGIN_BOTTOM;
        float fitMin = StandCamera.fitDistance(min, max, 30f, (float) refW / (float) refH);
        float minFill = StandCamera.fillDistance(min, max, 30f, (float) refW / (float) refH);
        check(minFill < fitMin, "close-up fill zooms in vs sphere-only fit: " + minFill + " < " + fitMin);
        int[][] sizes = {{490, 466}, {792, 847}, {490, 900}, {1200, 466}, {980, 932}, {1584, 1694}};
        float[] expectedDistance = {903.8f, 912.8f, 1482.7f, 903.8f, 903.8f, 912.8f};
        double minSphereWidth = -1;
        double ringMaxXAt900 = -1;
        for (int index = 0; index < sizes.length; index++) {
            int w = sizes[index][0];
            int h = sizes[index][1];
            float aspect = (float) w / (float) h;
            float fill = StandCamera.fillDistance(min, max, 30f, aspect);
            float distance = Math.max(fill, sphere * 1.05f);
            check(Math.abs(fill - expectedDistance[index]) <= 1f,
                    "close-up distance at " + w + "x" + h + ": " + fill + " (expected "
                            + expectedDistance[index] + " ±1)");
            float[] viewProj = StandCamera.viewProj(pose, center, distance, 30f, aspect);
            float[] right = pose.right();
            float[] up = pose.up();
            float[] rPlus = projectPixel(viewProj, offsetPoint(center, right, sphere), w, h);
            float[] rMinus = projectPixel(viewProj, offsetPoint(center, right, -sphere), w, h);
            float[] uPlus = projectPixel(viewProj, offsetPoint(center, up, sphere), w, h);
            float[] uMinus = projectPixel(viewProj, offsetPoint(center, up, -sphere), w, h);
            float[] c = projectPixel(viewProj, center, w, h);
            double widthPx = Math.hypot(rPlus[0] - rMinus[0], rPlus[1] - rMinus[1]);
            double heightPx = Math.hypot(uPlus[0] - uMinus[0], uPlus[1] - uMinus[1]);
            check(Math.abs(widthPx - heightPx) / Math.max(1e-6, widthPx) < 1e-3,
                    "horizontal and vertical pixel scale equal at " + w + "x" + h + ": "
                            + widthPx + " vs " + heightPx);
            check(Math.abs(c[0] - w / 2.0) < 0.05 && Math.abs(c[1] - h / 2.0) < 0.05,
                    "model center stays frame center at " + w + "x" + h);
            double marginX = w * margin - 0.5;
            double marginTop = h * (1.0 - margin) + 0.5;
            double marginBottom = h * bottomMargin - 0.5;
            double samplesMinX = Double.MAX_VALUE;
            double samplesMaxX = -Double.MAX_VALUE;
            double samplesMinY = Double.MAX_VALUE;
            double samplesMaxY = -Double.MAX_VALUE;
            for (float[] p : samples) {
                float[] px = projectPixel(viewProj, p, w, h);
                samplesMinX = Math.min(samplesMinX, px[0]);
                samplesMaxX = Math.max(samplesMaxX, px[0]);
                samplesMinY = Math.min(samplesMinY, px[1]);
                samplesMaxY = Math.max(samplesMaxY, px[1]);
            }
            check(samplesMinX >= marginX && samplesMaxX <= w - marginX,
                    "fill samples fit horizontally at " + w + "x" + h + ": x["
                            + samplesMinX + ", " + samplesMaxX + "] in [" + marginX + ", " + (w - marginX) + "]");
            check(samplesMinY >= marginBottom && samplesMaxY <= marginTop,
                    "fill samples fit vertically with 8% bottom at " + w + "x" + h + ": y["
                            + samplesMinY + ", " + samplesMaxY + "] in [" + marginBottom + ", " + marginTop + "]");
            float[] diskSidePlus = projectPixel(viewProj, new float[] {0f, StandCamera.TABLE_Y,
                    StandCamera.TABLE_RADIUS}, w, h);
            float[] diskSideMinus = projectPixel(viewProj, new float[] {0f, StandCamera.TABLE_Y,
                    -StandCamera.TABLE_RADIUS}, w, h);
            float[] diskNear = projectPixel(viewProj, new float[] {StandCamera.TABLE_RADIUS, StandCamera.TABLE_Y,
                    0f}, w, h);
            if (!(w == 1200 && h == 466)) {
                check(Math.min(diskSidePlus[0], diskSideMinus[0]) < marginX
                                && Math.max(diskSidePlus[0], diskSideMinus[0]) > w - marginX,
                        "table disk ±90° cuts sides at " + w + "x" + h + ": x " + diskSideMinus[0] + " / "
                                + diskSidePlus[0]);
            }
            if (!(w == 490 && h == 900)) {
                check(diskNear[1] < marginBottom,
                        "table disk near edge stays below 8% bottom margin at " + w + "x" + h + ": y "
                                + diskNear[1] + " < " + marginBottom);
            }
            float[] shadowCenter = projectPixel(viewProj, new float[] {StandCamera.shadowRadius(min, max),
                    StandCamera.TABLE_Y, 0f}, w, h);
            if (w == 490 && h == 466 || w == 1200 && h == 466 || w == 980 && h == 932) {
                check(Math.abs(shadowCenter[1] - h * bottomMargin) <= 1.0,
                        "half-shadow θ=0 sits on bottom margin line at " + w + "x" + h + ": y "
                                + shadowCenter[1] + " vs " + (h * bottomMargin));
            } else {
                check(shadowCenter[1] > h * bottomMargin + 1.0,
                        "half-shadow θ=0 stays above bottom margin at " + w + "x" + h + ": y "
                                + shadowCenter[1] + " > " + (h * bottomMargin));
            }
            if (w == 490 && h == 900) {
                double ringMaxX = 0;
                for (float[] p : samples) {
                    if (p[1] == StandCamera.TABLE_Y) {
                        float[] px = projectPixel(viewProj, p, w, h);
                        ringMaxX = Math.max(ringMaxX, Math.abs(px[0] - w / 2.0));
                    }
                }
                ringMaxXAt900 = ringMaxX;
                check(Math.abs(ringMaxX - w * (1.0 - 2 * margin) / 2.0) <= 1.0,
                        "glow ring at 490x900 reaches side margin: " + ringMaxX + " vs "
                                + (w * (1.0 - 2 * margin) / 2.0));
            }
            if (w == refW && h == refH) {
                minSphereWidth = widthPx;
                check(widthPx >= 260, "model sphere at minimum stays >= 260 px: " + widthPx);
            }
            if (w == 980 && h == 932) {
                check(Math.abs(widthPx - 2 * minSphereWidth) < 1.0,
                        "HiDPI x2 frame doubles model pixel size: " + widthPx + " vs " + (2 * minSphereWidth));
            }
            if (w == 792 && h == 847) {
                check(widthPx > minSphereWidth * 1.3 && widthPx >= 260,
                        "larger docked view grows model with available frame: " + widthPx + " vs "
                                + minSphereWidth);
            }
        }
        check(ringMaxXAt900 > 0, "490x900 frame measured ring side margin");
        float zoomedDistance = Math.max(minFill * 0.5f, sphere * 1.05f);
        float[] zoomedVp = StandCamera.viewProj(pose, center, zoomedDistance, 30f, (float) refW / (float) refH);
        float[] zrPlus = projectPixel(zoomedVp, offsetPoint(center, pose.right(), sphere), refW, refH);
        float[] zrMinus = projectPixel(zoomedVp, offsetPoint(center, pose.right(), -sphere), refW, refH);
        double zoomedPx = Math.hypot(zrPlus[0] - zrMinus[0], zrPlus[1] - zrMinus[1]);
        check(Math.abs(zoomedPx - 2 * minSphereWidth) < 1.0,
                "zoom 0.5 doubles pixel scale uniformly: " + zoomedPx + " vs " + (2 * minSphereWidth));
        float posterDistance = StandCamera.fitDistance(min, max, 30f, 1210f / 250f);
        float widePoster = StandCamera.fitDistance(min, max, 30f, 1210f / 900f);
        check(Math.abs(posterDistance - widePoster) < 0.01f,
                "poster aspect-fit distance remains aspect-independent for 1210-wide frames");
    }

    private void testStandVerticalScaleThreshold() {
        float[] min = {-145f, -7f, -145f};
        float[] max = {145f, 147f, 145f};
        float base = StandCamera.fillBaseDistance(min, max, 30f);
        check(Math.abs(base - 903.76f) <= 0.5f, "base fill distance 903.76: " + base);
        float aspect = StandCamera.fillUnscaledAspect(min, max, 30f);
        check(aspect > 0.90f && aspect < 1.00f, "unscaled threshold aspect around 0.947: " + aspect);
        int u490 = StandCamera.unscaledHeightForWidth(min, max, 30f, 490);
        int u792 = StandCamera.unscaledHeightForWidth(min, max, 30f, 792);
        int u1200 = StandCamera.unscaledHeightForWidth(min, max, 30f, 1200);
        eq((int) Math.ceil(490 / aspect), u490, "490 threshold follows width/aspect");
        eq((int) Math.ceil(792 / aspect), u792, "792 threshold follows width/aspect");
        eq((int) Math.ceil(1200 / aspect), u1200, "1200 threshold follows width/aspect");
        check(u490 >= 516 && u490 <= 520, "490 unscaled height ~518: " + u490);
        check(u792 >= 835 && u792 <= 839, "792 unscaled height ~837: " + u792);
        check(u1200 >= 1266 && u1200 <= 1270, "1200 unscaled height ~1268: " + u1200);
        check(u490 < u792 && u792 < u1200, "threshold grows with width");
        check(u490 != 466, "threshold is not hardcoded 466");
        float scaleAt = StandCamera.fillScale(min, max, 30f, 792, u792);
        eq(1f, scaleAt, "scale 1 at unscaled height");
        eq(1f, StandCamera.fillScale(min, max, 30f, 792, u792 + 120), "scale stays 1 in free reserve");
        check(Math.abs(StandCamera.fillScale(min, max, 30f, 792, u792 - 1) - (u792 - 1f) / u792) < 1e-4f,
                "scale drops proportionally 1 px below threshold");
        check(Math.abs(StandCamera.fillScale(min, max, 30f, 490, 466) - 466f / u490) < 1e-4f,
                "minimum 490x466 scales by 466/threshold");

        StandOrbitPose pose = StandOrbitPose.canonical();
        float[] center = StandCamera.center(min, max);
        float sphere = StandCamera.radius(min, max);
        float[][] heights = {{u792, 0}, {u792 + 100, 1}, {u792 + 300, 2}};
        double thresholdWidthPx = -1;
        for (float[] pair : heights) {
            int h = (int) pair[0];
            float distance = StandCamera.fillViewDistance(min, max, 30f, 792, h);
            check(Math.abs(distance - base * Math.max(1f, h / (float) u792)) < 0.01f,
                    "view distance formula at 792x" + h + ": " + distance);
            float[] vp = StandCamera.viewProj(pose, center, distance, 30f, 792f / h);
            float[] a = projectPixel(vp, offsetPoint(center, pose.right(), sphere), 792, h);
            float[] b = projectPixel(vp, offsetPoint(center, pose.right(), -sphere), 792, h);
            double widthPx = Math.hypot(a[0] - b[0], a[1] - b[1]);
            if (thresholdWidthPx < 0) {
                thresholdWidthPx = widthPx;
            } else {
                check(Math.abs(widthPx - thresholdWidthPx) / thresholdWidthPx < 1e-3,
                        "pixel scale constant in vertical reserve at 792x" + h + ": "
                                + widthPx + " vs " + thresholdWidthPx);
            }
        }
        int below = u792 - 100;
        float belowDistance = StandCamera.fillViewDistance(min, max, 30f, 792, below);
        check(Math.abs(belowDistance - base) < 0.01f, "below threshold distance stays base");
        float[] belowVp = StandCamera.viewProj(pose, center, belowDistance, 30f, 792f / below);
        float[] ba = projectPixel(belowVp, offsetPoint(center, pose.right(), sphere), 792, below);
        float[] bb = projectPixel(belowVp, offsetPoint(center, pose.right(), -sphere), 792, below);
        double belowPx = Math.hypot(ba[0] - bb[0], ba[1] - bb[1]);
        check(Math.abs(belowPx / thresholdWidthPx - below / (double) u792) < 1e-3,
                "below threshold pixel scale follows height/threshold: " + belowPx / thresholdWidthPx);

        StandRenderPanel panel = new StandRenderPanel(StandTestGeometry.create(), "нет модели", null);
        int panelThreshold = panel.unscaledHeightForWidth(792);
        check(panelThreshold > 0, "panel threshold available with geometry: " + panelThreshold);
        panel.setSize(792, panelThreshold + 25);
        eq(25, panel.freeReserve(Compressible.Axis.VERTICAL), "panel reserve = height - unscaled threshold");
        eq(0, panel.freeReserve(Compressible.Axis.HORIZONTAL), "panel has no horizontal reserve");
        int capacity = panel.nextStepRelease(Compressible.Axis.VERTICAL);
        check(capacity > 0, "model scaling step capacity positive: " + capacity);
        eq(capacity, panel.applyNextStep(Compressible.Axis.VERTICAL), "apply scaling returns released px");
        check(panel.isDegraded(Compressible.Axis.VERTICAL), "panel scaling step is degraded");
        eq(1, panel.degradedLevel(Compressible.Axis.VERTICAL), "scaling degraded level 1");
        eq(0, panel.nextStepRelease(Compressible.Axis.VERTICAL), "no second scaling step");
        eq(capacity, panel.restoreStep(Compressible.Axis.VERTICAL), "restore returns occupied px");
        check(!panel.isDegraded(Compressible.Axis.VERTICAL), "panel restored to unscaled state");
        panel.setSize(792, panelThreshold - 10);
        eq(0, panel.freeReserve(Compressible.Axis.VERTICAL), "reserve clamps to 0 below threshold");
        eq(466, StandRenderPanel.MIN_HEIGHT, "minimum height 466 preserved");
        eq(490, StandRenderPanel.MIN_WIDTH, "minimum width 490 preserved");
    }

    private void testCompressibleProtocolFake() {
        int[] reserve = {40};
        int[] steps = {2};
        int[] release = {10};
        int[] restore = {10};
        boolean[] degraded = {false};
        Compressible fake = new Compressible() {
            @Override
            public int freeReserve(Axis axis) {
                return axis == Axis.VERTICAL ? reserve[0] : 0;
            }

            @Override
            public int nextStepRelease(Axis axis) {
                return axis == Axis.VERTICAL && steps[0] > 0 ? release[0] : 0;
            }

            @Override
            public int applyNextStep(Axis axis) {
                if (axis != Axis.VERTICAL || steps[0] <= 0) {
                    return 0;
                }
                steps[0]--;
                degraded[0] = true;
                return release[0];
            }

            @Override
            public int restoreStep(Axis axis) {
                if (axis != Axis.VERTICAL || !degraded[0]) {
                    return 0;
                }
                degraded[0] = false;
                steps[0]++;
                return restore[0];
            }

            @Override
            public boolean isDegraded(Axis axis) {
                return axis == Axis.VERTICAL && degraded[0];
            }
        };
        eq(40, fake.freeReserve(Compressible.Axis.VERTICAL), "fake free reserve");
        eq(10, fake.nextStepRelease(Compressible.Axis.VERTICAL), "fake next step");
        eq(10, fake.applyNextStep(Compressible.Axis.VERTICAL), "fake applies step");
        check(fake.isDegraded(Compressible.Axis.VERTICAL), "fake degraded");
        eq(1, fake.degradedLevel(Compressible.Axis.VERTICAL), "fake level 1");
        eq(10, fake.reset(Compressible.Axis.VERTICAL), "reset returns restored px");
        check(!fake.isDegraded(Compressible.Axis.VERTICAL), "reset returns full state");
        eq(10, fake.nextStepRelease(Compressible.Axis.VERTICAL), "step available again after reset");
        eq(0, fake.reset(Compressible.Axis.HORIZONTAL), "horizontal reset no-op");
        eq(0, fake.unstretchedExtent(Compressible.Axis.VERTICAL, 100), "default unstretched extent 0");
    }

    private static void applyHeaderWidth(HeaderPanel header, int width) {
        int target = ColorPickerLayoutState.headerHorizontalLevel(width);
        while (header.degradedLevel(Compressible.Axis.HORIZONTAL) < target) {
            header.applyNextStep(Compressible.Axis.HORIZONTAL);
        }
        while (header.degradedLevel(Compressible.Axis.HORIZONTAL) > target) {
            header.restoreStep(Compressible.Axis.HORIZONTAL);
        }
    }

    private static void applySelectedWidth(SelectedColorsCard card, int width) {
        int target = width < ColorPickerLayoutState.SELECTED_HEADER_TWO_ROWS_BELOW ? 1 : 0;
        while (card.degradedLevel(Compressible.Axis.HORIZONTAL) < target) {
            card.applyNextStep(Compressible.Axis.HORIZONTAL);
        }
        while (card.degradedLevel(Compressible.Axis.HORIZONTAL) > target) {
            card.restoreStep(Compressible.Axis.HORIZONTAL);
        }
    }

    private void testHeaderVerticalCompression() throws IOException {
        HeaderPanel header = new HeaderPanel();
        java.util.List<javax.swing.JLabel> labels = new java.util.ArrayList<>();
        collectComponents(header, javax.swing.JLabel.class, labels);
        javax.swing.JLabel title = null;
        javax.swing.JLabel subtitle = null;
        for (javax.swing.JLabel label : labels) {
            if (label.getText() != null && label.getText().contains("MAC STUDIO")) {
                title = label;
            } else if (label.getText() != null && label.getText().contains("Подбор цветов")) {
                subtitle = label;
            }
        }
        BrandMark mark = findComponent(header, BrandMark.class);
        check(title != null && subtitle != null && mark != null, "header parts found");
        eq(HeaderPanel.State.FULL, header.verticalState(), "header starts FULL");
        eq(78, header.getPreferredSize().height, "FULL height 78");
        header.setSize(810, 78);
        layoutTree(header);
        check(title.getWidth() >= title.getPreferredSize().width,
                "full width 810 title fits one line without wrap: width=" + title.getWidth()
                        + " pref=" + title.getPreferredSize().width);
        check(subtitle.getY() >= title.getY() + title.getHeight(),
                "MigLayout stacks title and subtitle rows: title bottom=" + (title.getY() + title.getHeight())
                        + " subtitle y=" + subtitle.getY());
        check(subtitle.getWidth() >= subtitle.getPreferredSize().width,
                "subtitle fits one line at full width: width=" + subtitle.getWidth());
        int dynamic = header.noSubtitleHeight();
        check(dynamic > 40 && dynamic < 78, "NO_SUBTITLE dynamic height based on content: " + dynamic);
        int step1 = header.nextStepRelease(Compressible.Axis.VERTICAL);
        eq(78 - dynamic, step1, "FULL->NO_SUBTITLE release equals height delta");
        eq(step1, header.applyNextStep(Compressible.Axis.VERTICAL), "apply subtitle step returns released px");
        eq(HeaderPanel.State.NO_SUBTITLE, header.verticalState(), "state NO_SUBTITLE");
        check(isVisibleInTree(title, header) && !isVisibleInTree(subtitle, header),
                "NO_SUBTITLE hides only subtitle");
        check(isVisibleInTree(mark, header), "NO_SUBTITLE keeps brand mark");
        eq(dynamic, header.getPreferredSize().height, "NO_SUBTITLE preferred height dynamic");
        eq(1, header.degradedLevel(Compressible.Axis.VERTICAL), "vertical level 1");
        int step2 = header.nextStepRelease(Compressible.Axis.VERTICAL);
        eq(dynamic, step2, "NO_SUBTITLE->COLLAPSED release equals remaining header height");
        eq(step2, header.applyNextStep(Compressible.Axis.VERTICAL), "apply header collapse returns released px");
        eq(HeaderPanel.State.COLLAPSED, header.verticalState(), "state COLLAPSED");
        eq(0, header.getPreferredSize().height, "COLLAPSED height 0");
        check(!isVisibleInTree(title, header) && !isVisibleInTree(subtitle, header)
                && !isVisibleInTree(mark, header), "COLLAPSED hides title, subtitle and brand mark");
        eq(0, header.nextStepRelease(Compressible.Axis.VERTICAL), "COLLAPSED has no next step");
        header.setSize(810, 78);
        BufferedImage collapsedImg = new BufferedImage(810, 78, BufferedImage.TYPE_INT_ARGB);
        Graphics2D cg = collapsedImg.createGraphics();
        try {
            header.paint(cg);
        } finally {
            cg.dispose();
        }
        int painted = 0;
        for (int y = 0; y < 78; y++) {
            for (int x = 0; x < 810; x++) {
                if (alphaAt(collapsedImg, x, y) != 0) {
                    painted++;
                }
            }
        }
        eq(0, painted, "collapsed header draws nothing even at requested bounds");
        int restore2 = header.restoreStep(Compressible.Axis.VERTICAL);
        eq(dynamic, restore2, "restore collapse returns occupied px");
        eq(HeaderPanel.State.NO_SUBTITLE, header.verticalState(), "restore returns NO_SUBTITLE");
        check(isVisibleInTree(title, header) && isVisibleInTree(mark, header) && !isVisibleInTree(subtitle, header),
                "restored NO_SUBTITLE visibility");
        int restore1 = header.restoreStep(Compressible.Axis.VERTICAL);
        eq(78 - dynamic, restore1, "restore subtitle returns occupied px");
        eq(HeaderPanel.State.FULL, header.verticalState(), "restore returns FULL");
        eq(78, header.getPreferredSize().height, "restored FULL height 78");
        check(isVisibleInTree(subtitle, header), "restored FULL shows subtitle");
        eq(0, header.reset(Compressible.Axis.VERTICAL), "reset from FULL is no-op");
        check(!header.isDegraded(Compressible.Axis.VERTICAL), "reset returns full state");

        int r1 = header.applyNextStep(Compressible.Axis.VERTICAL);
        int r2 = header.applyNextStep(Compressible.Axis.VERTICAL);
        eq(r1 + r2, header.reset(Compressible.Axis.VERTICAL), "reset from COLLAPSED returns both steps px");
        eq(HeaderPanel.State.FULL, header.verticalState(), "reset returns FULL from collapsed");
        header.applyNextStep(Compressible.Axis.VERTICAL);
        header.applyNextStep(Compressible.Axis.VERTICAL);
        header.applyTheme();
        eq(HeaderPanel.State.COLLAPSED, header.verticalState(), "applyTheme preserves COLLAPSED state");
        eq(0, header.getPreferredSize().height, "applyTheme keeps collapsed height 0");
        header.restoreStep(Compressible.Axis.VERTICAL);
        header.restoreStep(Compressible.Axis.VERTICAL);
        check(title.getText().contains("MAC STUDIO"), "theme refresh rebuilds title html in restored FULL");
    }

    private void testAdaptiveColumnOrchestratorFake() {
        FakeCompressibleView fixed = new FakeCompressibleView(90, 70, new int[] {20, 30}, new int[0]);
        FakeCompressibleView fill = new FakeCompressibleView(150, 100, new int[] {80}, new int[0]);
        fill.threshold = 200;
        AdaptiveColumnPanel panel = new AdaptiveColumnPanel();
        panel.addFixed(fixed, fixed, 0);
        panel.addStretch(fill, fill, 1);
        eq(240, panel.getPreferredSize().height, "orchestrator preferred height sums fixed+fill preferred");
        eq(170, panel.getMinimumSize().height, "orchestrator minimum height sums minimums");
        eq(2, panel.layoutEngine().nodeCount(), "two registered nodes");

        panel.setSize(300, 320);
        panel.doLayout();
        eq(90, fixed.getHeight(), "full header 90 at 320");
        eq(230, fill.getHeight(), "fill gets 230 (reserve 30, no degradation)");
        eq(0, fixed.degradedLevel(Compressible.Axis.VERTICAL), "header full in reserve");
        eq(0, fill.degradedLevel(Compressible.Axis.VERTICAL), "view unscaled in reserve");
        eq(90, fill.getY(), "fill starts below fixed");
        eq(300, fixed.getWidth(), "fixed spans container width");
        eq(300, fill.getWidth(), "fill spans container width");

        panel.setSize(300, 290);
        panel.doLayout();
        eq(200, fill.getHeight(), "reserve consumed exactly to threshold 200");
        eq(0, fixed.degradedLevel(Compressible.Axis.VERTICAL), "header still full at exact threshold");
        eq(0, fill.degradedLevel(Compressible.Axis.VERTICAL), "view still unscaled at exact threshold");

        panel.setSize(300, 289);
        panel.doLayout();
        eq(1, fixed.degradedLevel(Compressible.Axis.VERTICAL), "1 px below: first header step applied");
        eq(70, fixed.getHeight(), "header shrinks to 70");
        eq(219, fill.getHeight(), "view keeps >= threshold 219");
        eq(70, fill.getY(), "fill y follows shrunk header");

        panel.setSize(300, 270);
        panel.doLayout();
        eq(1, fixed.degradedLevel(Compressible.Axis.VERTICAL), "header stays level 1 at 270");
        eq(200, fill.getHeight(), "view exact threshold at 270");

        panel.setSize(300, 269);
        panel.doLayout();
        eq(2, fixed.degradedLevel(Compressible.Axis.VERTICAL), "1 px below 270: second header step applied");
        eq(40, fixed.getHeight(), "header shrinks to 40");
        eq(229, fill.getHeight(), "view recovers to 229");
        eq(0, fill.degradedLevel(Compressible.Axis.VERTICAL), "model still unscaled before header exhausted");

        panel.setSize(300, 240);
        panel.doLayout();
        eq(2, fixed.degradedLevel(Compressible.Axis.VERTICAL), "header collapsed stays level 2 at 240");
        eq(200, fill.getHeight(), "view threshold 200 with collapsed header");
        eq(0, fill.degradedLevel(Compressible.Axis.VERTICAL), "model unscaled at 240");

        panel.setSize(300, 239);
        panel.doLayout();
        eq(2, fixed.degradedLevel(Compressible.Axis.VERTICAL), "header exhausted at 239");
        eq(1, fill.degradedLevel(Compressible.Axis.VERTICAL), "model scaling starts only after header exhausted");
        eq(199, fill.getHeight(), "view allowed below threshold by scaling step");
        eq(40, fill.getY(), "fill y with collapsed header");

        panel.doLayout();
        eq(199, fill.getHeight(), "idempotent layout same height");
        eq(1, fill.degradedLevel(Compressible.Axis.VERTICAL), "idempotent scaling level");

        panel.setSize(300, 240);
        panel.doLayout();
        eq(0, fill.degradedLevel(Compressible.Axis.VERTICAL), "growth restores model scaling");
        eq(2, fixed.degradedLevel(Compressible.Axis.VERTICAL), "header stays collapsed while view reserve returns");
        eq(200, fill.getHeight(), "fill 200 after scaling restored");

        panel.setSize(300, 270);
        panel.doLayout();
        eq(1, fixed.degradedLevel(Compressible.Axis.VERTICAL), "growth 270 restores collapse step");
        eq(70, fixed.getHeight(), "header 70 at 270");
        eq(200, fill.getHeight(), "fill 200 at 270");

        panel.setSize(300, 290);
        panel.doLayout();
        eq(0, fixed.degradedLevel(Compressible.Axis.VERTICAL), "growth 290 restores subtitle step");
        eq(90, fixed.getHeight(), "header 90 at 290");
        eq(200, fill.getHeight(), "fill 200 at 290");

        panel.setSize(300, 289);
        panel.doLayout();
        eq(1, fixed.degradedLevel(Compressible.Axis.VERTICAL), "shrink 289 degrades again to level 1");
        eq(219, fill.getHeight(), "view 219 again");
        panel.setSize(300, 290);
        panel.doLayout();
        eq(0, fixed.degradedLevel(Compressible.Axis.VERTICAL), "no oscillation: 290 full");
        panel.setSize(300, 289);
        panel.doLayout();
        eq(1, fixed.degradedLevel(Compressible.Axis.VERTICAL), "no oscillation: 289 level 1");
        panel.setSize(300, 239);
        panel.doLayout();
        eq(2, fixed.degradedLevel(Compressible.Axis.VERTICAL), "239 header collapsed");
        eq(1, fill.degradedLevel(Compressible.Axis.VERTICAL), "239 model scaling");
    }

    private void testAdaptiveColumnHeaderHorizontalPolicy() throws IOException {
        HeaderPanel header = new HeaderPanel();
        FakeCompressibleView fill = new FakeCompressibleView(100, 50, new int[0], new int[0]);
        fill.threshold = 0;
        AdaptiveColumnPanel panel = new AdaptiveColumnPanel();
        panel.addFixed(header, header, 0);
        panel.addStretch(fill, fill, 1);
        panel.setHorizontalPolicy(header, ColorPickerLayoutState::headerHorizontalLevel);

        java.util.List<javax.swing.JLabel> labels = new java.util.ArrayList<>();
        collectComponents(header, javax.swing.JLabel.class, labels);
        javax.swing.JLabel title = null;
        javax.swing.JLabel subtitle = null;
        for (javax.swing.JLabel label : labels) {
            if (label.getText() != null && label.getText().contains("MAC STUDIO")) {
                title = label;
            } else if (label.getText() != null && label.getText().contains("Подбор цветов")) {
                subtitle = label;
            }
        }
        BrandMark mark = findComponent(header, BrandMark.class);
        panel.setSize(810, 100);
        panel.doLayout();
        eq(0, header.horizontalLevel(), "810 full");
        check(title.isVisible() && subtitle.isVisible() && mark.isVisible(), "810 all header parts visible");
        eq(720, ColorPickerLayoutState.HEADER_SUBTITLE_MIN_WIDTH, "subtitle threshold 720");
        eq(450, ColorPickerLayoutState.HEADER_FULL_TITLE_MIN_WIDTH, "short title threshold 450");
        eq(260, ColorPickerLayoutState.HEADER_TITLE_MIN_WIDTH, "title hide threshold 260");

        panel.setSize(720, 100);
        panel.doLayout();
        eq(0, header.horizontalLevel(), "720 keeps subtitle at threshold");
        panel.setSize(719, 100);
        panel.doLayout();
        eq(1, header.horizontalLevel(), "719 hides subtitle");
        check(title.isVisible() && !subtitle.isVisible(), "719 title without subtitle");
        check(title.getText().contains("COLOR PICKER"), "719 keeps full title");
        panel.setSize(450, 100);
        panel.doLayout();
        eq(1, header.horizontalLevel(), "450 keeps full title at threshold");
        check(title.getText().contains("COLOR PICKER"), "450 full title");
        panel.setSize(449, 100);
        panel.doLayout();
        eq(2, header.horizontalLevel(), "449 switches to short title");
        check(title.isVisible() && !subtitle.isVisible() && title.getText().contains("MAC STUDIO")
                && !title.getText().contains("COLOR PICKER"), "449 short MAC STUDIO");
        panel.setSize(260, 100);
        panel.doLayout();
        eq(2, header.horizontalLevel(), "260 title still visible at threshold");
        check(title.isVisible(), "260 title visible");
        panel.setSize(259, 100);
        panel.doLayout();
        eq(3, header.horizontalLevel(), "259 hides title");
        check(!title.isVisible() && !subtitle.isVisible() && mark.isVisible(), "259 brand mark only");
        panel.setSize(810, 100);
        panel.doLayout();
        eq(0, header.horizontalLevel(), "expand restores full title and subtitle");
        check(title.isVisible() && subtitle.isVisible() && title.getText().contains("COLOR PICKER"),
                "810 restored full title");
        panel.setSize(259, 100);
        panel.doLayout();
        panel.setSize(810, 100);
        panel.doLayout();
        eq(0, header.horizontalLevel(), "no oscillation horizontal expand");
        panel.setSize(259, 100);
        panel.doLayout();
        eq(3, header.horizontalLevel(), "no oscillation horizontal shrink");
        panel.doLayout();
        eq(3, header.horizontalLevel(), "horizontal idempotent");
    }

    private static final class FakeCompressibleView extends JComponent implements Compressible {
        private final int basePreferredHeight;
        private final int baseMinimumHeight;
        private final int[] verticalReleases;
        private final int[] horizontalReleases;
        private int verticalLevel;
        private int horizontalLevel;
        int threshold;
        int reserve;

        FakeCompressibleView(int preferredHeight, int minimumHeight, int[] verticalReleases,
                             int[] horizontalReleases) {
            this.basePreferredHeight = preferredHeight;
            this.baseMinimumHeight = minimumHeight;
            this.verticalReleases = verticalReleases;
            this.horizontalReleases = horizontalReleases;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(120, Math.max(0, basePreferredHeight - released(verticalReleases, verticalLevel)));
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(80, baseMinimumHeight);
        }

        private static int released(int[] releases, int level) {
            int sum = 0;
            for (int i = 0; i < level && i < releases.length; i++) {
                sum += releases[i];
            }
            return sum;
        }

        @Override
        public int freeReserve(Axis axis) {
            return axis == Axis.VERTICAL ? reserve : 0;
        }

        @Override
        public int nextStepRelease(Axis axis) {
            if (axis == Axis.VERTICAL) {
                return verticalLevel < verticalReleases.length ? verticalReleases[verticalLevel] : 0;
            }
            return horizontalLevel < horizontalReleases.length ? horizontalReleases[horizontalLevel] : 0;
        }

        @Override
        public int applyNextStep(Axis axis) {
            int px = nextStepRelease(axis);
            if (px <= 0) {
                return 0;
            }
            if (axis == Axis.VERTICAL) {
                verticalLevel++;
            } else {
                horizontalLevel++;
            }
            return px;
        }

        @Override
        public int restoreStep(Axis axis) {
            if (axis == Axis.VERTICAL) {
                if (verticalLevel <= 0) {
                    return 0;
                }
                verticalLevel--;
                return verticalReleases[verticalLevel];
            }
            if (horizontalLevel <= 0) {
                return 0;
            }
            horizontalLevel--;
            return horizontalReleases[horizontalLevel];
        }

        @Override
        public boolean isDegraded(Axis axis) {
            return axis == Axis.VERTICAL ? verticalLevel > 0 : horizontalLevel > 0;
        }

        @Override
        public int degradedLevel(Axis axis) {
            return axis == Axis.VERTICAL ? verticalLevel : horizontalLevel;
        }

        @Override
        public int unstretchedExtent(Axis axis, int crossExtent) {
            return axis == Axis.VERTICAL ? threshold : 0;
        }
    }

    private static float[] offsetPoint(float[] base, float[] direction, float k) {
        return new float[] {base[0] + direction[0] * k, base[1] + direction[1] * k, base[2] + direction[2] * k};
    }

    private static float[] projectPixel(float[] viewProj, float[] point, int width, int height) {
        float[] clip = StandCamera.transformPoint(viewProj, point);
        float ndcX = clip[0] / clip[3];
        float ndcY = clip[1] / clip[3];
        return new float[] {(ndcX * 0.5f + 0.5f) * width, (ndcY * 0.5f + 0.5f) * height};
    }

    private void testStandOrbitPose() {
        float[] worldY = {0f, 1f, 0f};
        StandOrbitPose canonical = StandOrbitPose.canonical();
        assertOrthonormal(canonical, "canonical");
        eq(0f, canonical.yawDeg(), "canonical yaw 0");
        check(Math.abs(canonical.pitchDeg() - 15f) < 0.01f, "canonical pitch 15: " + canonical.pitchDeg());
        check(Math.abs(canonical.zoomFactor() - 1f) < 1e-5f, "canonical zoom 1");
        check(canonical.panLength() < 1e-5f, "canonical pan 0");

        StandOrbitPose level = StandOrbitPose.fromYawPitchRoll(0f, 0f, 0f);
        assertOrthonormal(level, "fromYawPitchRoll level");
        StandOrbitPose flipped = level.orbitScreen(0f, 180f);
        assertOrthonormal(flipped, "180 vertical orbit");
        check(poseDot(flipped.back(), level.back()) <= -0.999f,
                "180° vertical orbit reaches opposite side: back·back0=" + poseDot(flipped.back(), level.back()));
        check(poseDot(flipped.up(), worldY) <= -0.999f,
                "180° vertical orbit flips image: up·Y=" + poseDot(flipped.up(), worldY));
        StandOrbitPose fullVert = flipped.orbitScreen(0f, 180f);
        assertSamePose(fullVert, level, "360° vertical orbit returns original pose");
        StandOrbitPose fullHoriz = level.orbitScreen(180f, 0f).orbitScreen(180f, 0f);
        assertSamePose(fullHoriz, level, "360° horizontal orbit returns original pose");

        StandOrbitPose pole = level.orbitScreen(0f, 90f);
        assertOrthonormal(pole, "pole view");
        check(Math.abs(pole.pitchDeg() - 90f) < 0.05f, "top view through pole has pitch 90: " + pole.pitchDeg());
        StandOrbitPose bottom = level.orbitScreen(0f, 270f);
        assertOrthonormal(bottom, "bottom view");
        check(poseDot(bottom.back(), worldY) <= -0.999f,
                "270° vertical orbit reaches bottom view: back·Y=" + poseDot(bottom.back(), worldY));

        StandOrbitPose arbitrary = StandOrbitPose.fromYawPitchRoll(123f, -42f, 37f);
        assertOrthonormal(arbitrary, "fromYawPitchRoll arbitrary");
        assertOrthonormal(arbitrary.orbitScreen(-50f, 15f), "orbitScreen after arbitrary");
        assertOrthonormal(arbitrary.roll(-25f), "roll after arbitrary");
        assertOrthonormal(arbitrary.yawWorld(40f), "yawWorld after arbitrary");
        assertOrthonormal(arbitrary.panScreen(20f, -30f), "panScreen after arbitrary");
        assertOrthonormal(arbitrary.zoom(0.3f), "zoom after arbitrary");
        assertOrthonormal(StandOrbitPose.fromYawPitchRoll(10f, 90f, 20f), "pole roll");

        StandOrbitPose rolled = canonical.roll(60f);
        assertOrthonormal(rolled, "rolled 60");
        check(Math.abs(poseDot(rolled.up(), worldY) - poseDot(canonical.up(), worldY)) > 0.3f,
                "roll changes up·Y: " + poseDot(rolled.up(), worldY));
        StandOrbitPose autoAfterRoll = rolled.yawWorld(40f);
        assertOrthonormal(autoAfterRoll, "yawWorld after roll");
        check(Math.abs(poseDot(autoAfterRoll.up(), worldY) - poseDot(rolled.up(), worldY)) < 1e-4f,
                "world-Y auto-rotation keeps up·Y invariant after roll: "
                        + poseDot(autoAfterRoll.up(), worldY) + " vs " + poseDot(rolled.up(), worldY));
        check(Math.abs(poseDot(autoAfterRoll.back(), worldY) - poseDot(rolled.back(), worldY)) < 1e-4f,
                "world-Y auto-rotation keeps back·Y invariant after roll");

        StandOrbitPose zoomOut = canonical.zoom(10f);
        check(Math.abs(zoomOut.zoomFactor() - StandOrbitPose.MAX_ZOOM) < 1e-4f,
                "zoom clamps at MAX_ZOOM 2.5: " + zoomOut.zoomFactor());
        StandOrbitPose zoomIn = canonical.zoom(-10f);
        check(Math.abs(zoomIn.zoomFactor() - StandOrbitPose.MIN_ZOOM) < 1e-4f,
                "zoom clamps at MIN_ZOOM 0.45: " + zoomIn.zoomFactor());
        StandOrbitPose medium = canonical.zoom((float) Math.log(1.5f));
        check(Math.abs(medium.zoomFactor() - 1.5f) < 1e-3f, "log zoom factor 1.5: " + medium.zoomFactor());
        StandOrbitPose panned = canonical.panScreen(500f, 500f);
        check(panned.panLength() <= StandOrbitPose.MAX_PAN_MM + 1e-3f
                        && panned.panLength() > StandOrbitPose.MAX_PAN_MM - 1e-2f,
                "pan clamps to 80 mm: " + panned.panLength());
        StandOrbitPose pannedMore = panned.panScreen(10f, -10f);
        check(pannedMore.panLength() <= StandOrbitPose.MAX_PAN_MM + 1e-3f,
                "pan keeps limit after more input: " + pannedMore.panLength());
        StandOrbitPose reset = panned.zoom(1f).roll(20f).reset();
        assertSamePose(reset, canonical, "reset returns canonical view");
        check(Math.abs(reset.zoomFactor() - 1f) < 1e-5f && reset.panLength() < 1e-4f,
                "reset clears zoom and pan");
    }

    private static void assertOrthonormal(StandOrbitPose pose, String what) {
        float[] r = pose.right();
        float[] u = pose.up();
        float[] b = pose.back();
        check(Math.abs(poseNorm(r) - 1f) < 1e-4f && Math.abs(poseNorm(u) - 1f) < 1e-4f
                        && Math.abs(poseNorm(b) - 1f) < 1e-4f,
                what + ": basis vectors are unit length");
        check(Math.abs(poseDot(r, u)) < 1e-4f && Math.abs(poseDot(r, b)) < 1e-4f
                        && Math.abs(poseDot(u, b)) < 1e-4f,
                what + ": basis vectors are pairwise orthogonal");
        check(poseDot(poseCross(r, u), b) > 0.999f, what + ": basis is right-handed (r×u=b)");
    }

    private static void assertSamePose(StandOrbitPose actual, StandOrbitPose expected, String what) {
        check(vectorNear(actual.back(), expected.back()) && vectorNear(actual.up(), expected.up())
                        && vectorNear(actual.right(), expected.right()),
                what + ": orientation matches");
    }

    private static boolean vectorNear(float[] a, float[] b) {
        return Math.abs(a[0] - b[0]) < 1e-3f && Math.abs(a[1] - b[1]) < 1e-3f && Math.abs(a[2] - b[2]) < 1e-3f;
    }

    private static float[] poseCross(float[] a, float[] b) {
        return new float[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static float poseDot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static float poseNorm(float[] a) {
        return (float) Math.sqrt(poseDot(a, a));
    }

    private static float eyeDistance(float[] eye, float[] center) {
        float dx = eye[0] - center[0];
        float dy = eye[1] - center[1];
        float dz = eye[2] - center[2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private void testStandViewState() {
        AppColor cyan = AppColor.rgb(0, 240, 255);
        AppColor magenta = AppColor.rgb(203, 17, 171);
        AppColor backlight = AppColor.rgb(17, 203, 171);
        ColorPickerViewModel two = standVm(List.of(cyan, magenta), MainColorRole.BACKLIGHT, 0, false);
        int[] palette = StandRenderViewState.palette(two);
        eq(0xFF00F0FF, palette[2], "window 1 takes first color");
        eq(0xFFCB11AB, palette[3], "window 2 takes second color");
        eq(0xFF00F0FF, palette[4], "window 3 wraps to first color");
        eq(0xFFCB11AB, palette[45], "window 44 takes second color");
        eq(0xFF00F0FF, palette[46], "infinity sign color");
        eq(0xFF007FFF, palette[47], "oiint sign color");
        eq(0xFF7ED957, palette[48], "laplacian sign color");
        eq(0xFFFF6B00, palette[49], "partial derivative sign color");
        eq(0, palette[0], "background has no color");
        eq(0, palette[1], "body walls have no color");
        eq(0, palette[50], "metal has no color");
        eq(0, palette[52], "corner backing has no palette color");
        eq(64, palette.length, "palette covers all 64 ids");
        eq(0xFF11CBAB, palette[60], "bottom backlight takes BACKLIGHT role color");
        ColorPickerViewModel empty = standVm(List.of(), MainColorRole.INFINITY, -1, false);
        eq(0xFF11CBAB, StandRenderViewState.palette(empty)[2], "empty list falls back to BACKLIGHT role color");
        eq(0xFF11CBAB, StandRenderViewState.palette(empty)[60], "empty list bottom backlight = BACKLIGHT color");
        eq(Kind.MAIN, StandRenderViewState.clickTarget(2, empty).kind(), "fallback click targets MAIN");
        eq(MainColorRole.BACKLIGHT, StandRenderViewState.clickTarget(2, empty).role(), "fallback role is BACKLIGHT");
        ClickTarget second = StandRenderViewState.clickTarget(3, two);
        eq(Kind.SMALL, second.kind(), "window 2 click targets SMALL");
        eq(1, second.colorIndex(), "window 2 color index");
        eq(1, StandRenderViewState.clickTarget(45, two).colorIndex(), "window 44 color index");
        eq(Kind.MAIN, StandRenderViewState.clickTarget(46, two).kind(), "sign click targets MAIN");
        eq(MainColorRole.INFINITY, StandRenderViewState.clickTarget(46, two).role(), "sign role");
        eq(MainColorRole.PARTIAL_DERIVATIVE, StandRenderViewState.clickTarget(49, two).role(), "last sign role");
        for (int id : new int[] {1, 50, 52, 55, 60, 62, 63}) {
            ClickTarget glow = StandRenderViewState.clickTarget(id, two);
            eq(Kind.MAIN, glow.kind(), "glow/slit/body/table click targets MAIN: " + id);
            eq(MainColorRole.BACKLIGHT, glow.role(), "glow/slit/body/table edit BACKLIGHT: " + id);
        }
        for (int id : new int[] {0, -1, 64}) {
            eq(Kind.NONE, StandRenderViewState.clickTarget(id, two).kind(),
                    "background/unknown click is NONE: " + id);
        }
        eq(Kind.NONE, StandRenderViewState.clickTarget(2, null).kind(), "no view-model");
        eq("Угол 1 · окно 11", StandRenderViewState.describe(12), "describe window 11 (id 12 = 1 + 11)");
        eq("Знак ∞", StandRenderViewState.describe(46), "describe sign");
        eq(1, StandRenderViewState.windowNumber(2), "id 2 is window 1");
        eq(11, StandRenderViewState.windowNumber(12), "id 12 is window 11");
        eq(44, StandRenderViewState.windowNumber(45), "id 45 is window 44");
        for (int id : new int[] {0, 1, 46, 49, 50, -1}) {
            eq(-1, StandRenderViewState.windowNumber(id), "non-window id has no tile: " + id);
        }
    }

    private void testStandSignHitArea() {
        int[] patch = new int[7 * 7];
        patch[3 * 7 + 3] = 1;
        patch[3 * 7 + 5] = 46;
        eq(46, StandRenderViewState.nearbySignId(1, patch, 7, 7, 3, 3, 3),
                "nearby sign within radius fills click on body");
        int[] far = new int[9 * 9];
        far[4 * 9 + 4] = 1;
        far[4 * 9 + 8] = 46;
        eq(1, StandRenderViewState.nearbySignId(1, far, 9, 9, 4, 4, 3),
                "sign at distance 4 outside radius 3 is not picked");

        int[] ring = new int[7 * 7];
        ring[3 * 7 + 3] = 1;
        for (int[] p : new int[][] {{3, 1}, {5, 3}, {3, 5}, {1, 3}, {1, 1}, {5, 1}, {1, 5}, {5, 5}}) {
            ring[p[1] * 7 + p[0]] = 46;
        }
        eq(46, StandRenderViewState.nearbySignId(1, ring, 7, 7, 3, 3, 4),
                "glyph hole inside ring of sign picks nearest sign");

        int[] window = new int[5 * 5];
        window[2 * 5 + 2] = 5;
        window[2 * 5 + 3] = 46;
        eq(5, StandRenderViewState.nearbySignId(5, window, 5, 5, 2, 2, 2),
                "window center has priority over nearby sign");

        int[] centerSign = new int[5 * 5];
        centerSign[2 * 5 + 2] = 47;
        centerSign[2 * 5 + 3] = 46;
        eq(47, StandRenderViewState.nearbySignId(47, centerSign, 5, 5, 2, 2, 2),
                "center sign has priority over nearby smaller sign");

        int[] tie = new int[5 * 5];
        tie[2 * 5 + 2] = 1;
        tie[2 * 5 + 3] = 48;
        tie[2 * 5 + 1] = 46;
        eq(46, StandRenderViewState.nearbySignId(1, tie, 5, 5, 2, 2, 2),
                "equal distance picks smaller sign id");

        eq(1, StandRenderViewState.nearbySignId(1, patch, 7, 7, -1, 3, 3), "control x out of patch");
        eq(1, StandRenderViewState.nearbySignId(1, patch, 7, 7, 3, 7, 3), "control y out of patch");
        eq(1, StandRenderViewState.nearbySignId(1, patch, 0, 7, 0, 0, 3), "zero width returns center");
        eq(1, StandRenderViewState.nearbySignId(1, new int[3], 3, 3, 0, 0, 2), "short patch returns center");
        eq(1, StandRenderViewState.nearbySignId(1, null, 7, 7, 3, 3, 3), "null patch returns center");
        int[] edge = new int[3 * 3];
        edge[0] = 1;
        edge[2 * 3 + 2] = 46;
        eq(46, StandRenderViewState.nearbySignId(1, edge, 3, 3, 0, 0, 3),
                "search skips coordinates outside patch");

        eq(8, StandRenderViewState.signPickRadius(1210, 250), "sign radius 1210x250 is 8");
        eq(12, StandRenderViewState.signPickRadius(800, 600), "sign radius 800x600 is 12");
        eq(24, StandRenderViewState.signPickRadius(1600, 1600), "sign radius 1600x1600 is 24");
        eq(8, StandRenderViewState.signPickRadius(1, 1), "sign radius tiny frame is 8");
    }

    private void testStandControlMapping() {
        StandRotationState rotating = new StandRotationState(true, true, 10f, 15f);
        StandRotationState stopped = new StandRotationState(false, true, 10f, 15f);
        eq(new StandCommand.Stop(),
                StandRenderViewState.commandFor(StandControlButton.TOGGLE_ROTATION, rotating), "toggle stops");
        eq(new StandCommand.Resume(),
                StandRenderViewState.commandFor(StandControlButton.TOGGLE_ROTATION, stopped), "toggle resumes");
        eq(new StandCommand.SetDirection(false),
                StandRenderViewState.commandFor(StandControlButton.LEFT, rotating), "left sets direction");
        eq(new StandCommand.SetDirection(true),
                StandRenderViewState.commandFor(StandControlButton.RIGHT, rotating), "right sets direction");
        eq(new StandCommand.Step(false),
                StandRenderViewState.commandFor(StandControlButton.LEFT, stopped), "left steps");
        eq(new StandCommand.Step(true),
                StandRenderViewState.commandFor(StandControlButton.RIGHT, stopped), "right steps");
        eq(null, StandRenderViewState.commandFor(StandControlButton.DOCK, stopped), "dock is not an engine command");
        check(StandRenderViewState.isClick(4, -4, 400), "click within thresholds");
        check(!StandRenderViewState.isClick(5, 0, 100), "too far horizontally");
        check(!StandRenderViewState.isClick(0, 5, 100), "too far vertically");
        check(!StandRenderViewState.isClick(0, 0, 401), "too long");
    }

    private void testStandDragDirection() {
        StandCommand right = StandRenderViewState.dragOrbit(100, 50);
        check(right instanceof StandCommand.Orbit, "drag produces an orbit command");
        StandCommand.Orbit orbitRight = (StandCommand.Orbit) right;
        eq(-50f, orbitRight.dYawDeg(), "drag right (dx=100) gives negative dYaw");
        check(Math.abs(orbitRight.dPitchDeg() - 15f) < 1e-3f,
                "vertical drag keeps 0.3 deg per pixel: " + orbitRight.dPitchDeg());
        StandCommand.Orbit orbitLeft = (StandCommand.Orbit) StandRenderViewState.dragOrbit(-40, 0);
        eq(20f, orbitLeft.dYawDeg(), "drag left (dx=-40) gives positive dYaw");
        eq(0f, orbitLeft.dPitchDeg(), "horizontal drag has no pitch");

        // Движок применяет yaw = yaw - dYaw: при перетаскивании вправо yaw растёт.
        float yawBefore = 10f;
        float yawAfterRightDrag = yawBefore - orbitRight.dYawDeg();
        check(yawAfterRightDrag > yawBefore, "right drag increases yaw: " + yawAfterRightDrag);

        // При росте yaw точка передней грани +X уходит вправо на экране.
        float[] min = {-145f, -7f, -145f};
        float[] max = {145f, 147f, 145f};
        float[] center = StandCamera.center(min, max);
        float[] point = {145f, 77f, 0f};
        StandOrbitPose pose0 = StandOrbitPose.fromYawPitchRoll(0f, 15f, 0f);
        StandOrbitPose pose20 = StandOrbitPose.fromYawPitchRoll(20f, 15f, 0f);
        float[] clip0 = StandCamera.transformPoint(
                StandCamera.viewProj(pose0, center, 600f, 30f, 1.5f), point);
        float[] clip20 = StandCamera.transformPoint(
                StandCamera.viewProj(pose20, center, 600f, 30f, 1.5f), point);
        float x0 = clip0[0] / clip0[3];
        float x20 = clip20[0] / clip20[3];
        check(x20 > x0, "increasing yaw moves +X face screen-right: x0=" + x0 + " x20=" + x20);
        // Новый движок применяет Orbit как orbitScreen: drag right (dYaw=-50) двигает камеру влево экрана.
        StandOrbitPose dragged = pose0.orbitScreen(orbitRight.dYawDeg(), orbitRight.dPitchDeg());
        float[] clipDrag = StandCamera.transformPoint(
                StandCamera.viewProj(dragged, center, 600f, 30f, 1.5f), point);
        float xDrag = clipDrag[0] / clipDrag[3];
        check(xDrag > x0, "right drag via orbitScreen moves +X face screen-right: x0=" + x0 + " drag=" + xDrag);
        check(poseDot(dragged.back(), new float[] {0f, 1f, 0f}) > poseDot(pose0.back(), new float[] {0f, 1f, 0f}),
                "vertical drag raises the camera (back.y grows): "
                        + poseDot(pose0.back(), new float[] {0f, 1f, 0f}) + " -> "
                        + poseDot(dragged.back(), new float[] {0f, 1f, 0f}));
    }

    private void testStandFrameSize() {
        // HiDPI 150%: логические 820×780 → физические 1230×1170 (1,44 Мп).
        int[] physical = StandRenderViewState.physicalSize(820, 780, 1.5, 1.5);
        eq(1230, physical[0], "HiDPI physical width");
        eq(1170, physical[1], "HiDPI physical height");
        eq(100, StandRenderViewState.physicalSize(100, 50, 0.0, -2.0)[0], "degenerate scale falls back to 1");
        int[] full = StandRenderViewState.cappedSize(1230, 1170);
        eq(1230, full[0], "frame under cap keeps native width");
        eq(1170, full[1], "frame under cap keeps native height");
        eq(4, StandRenderViewState.sampleCount(1230, 1170), "MSAA 4 up to pixel limit");
        int[] fullHd = StandRenderViewState.physicalSize(1920, 1080, 1.5, 1.5);
        eq(2880, fullHd[0], "HiDPI 1080p width");
        eq(1620, fullHd[1], "HiDPI 1080p height");
        eq(4, StandRenderViewState.sampleCount(fullHd[0], fullHd[1]), "4,67 Мп still has MSAA 4 (limit 5 Мп)");
        eq(2880, StandRenderViewState.cappedSize(2880, 1620)[0], "1080p native under cap");
        int[] capped = StandRenderViewState.cappedSize(4000, 2000);
        eq(3162, capped[0], "8 Мп frame scaled down width");
        eq(1581, capped[1], "8 Мп frame scaled down height");
        check((long) capped[0] * capped[1] <= StandRenderViewState.PIXEL_LIMIT, "capped frame fits pixel limit");
        eq(0, StandRenderViewState.sampleCount(4000, 2000), "no MSAA above pixel limit");
        eq(16, StandRenderViewState.cappedSize(1, 1)[0], "tiny frame min 16 px");
        // Правило статическое: одинаковый входной размер даёт одинаковые масштаб и сэмплы.
        eq(StandRenderViewState.cappedSize(3000, 2000)[0], StandRenderViewState.cappedSize(3000, 2000)[0],
                "pixel rule does not depend on frame history");
    }

    private static ColorPickerViewModel standVm(List<AppColor> selected, MainColorRole active, int smallIndex,
                                                boolean editingMain) {
        AppColor backlight = AppColor.rgb(17, 203, 171);
        java.util.Map<MainColorRole, AppColor> colors = new java.util.EnumMap<>(MainColorRole.class);
        colors.put(MainColorRole.BACKLIGHT, backlight);
        colors.put(MainColorRole.INFINITY, AppColor.rgb(0, 240, 255));
        colors.put(MainColorRole.CLOSED_DOUBLE_INTEGRAL, AppColor.rgb(0, 127, 255));
        colors.put(MainColorRole.LAPLACIAN, AppColor.rgb(126, 217, 87));
        colors.put(MainColorRole.PARTIAL_DERIVATIVE, AppColor.rgb(255, 107, 0));
        List<ColorPickerViewModel.MainColorView> views = new ArrayList<>();
        for (MainColorRole role : MainColorRole.values()) {
            views.add(new ColorPickerViewModel.MainColorView(role, colors.get(role), editingMain && role == active));
        }
        return new ColorPickerViewModel(views, active, backlight, selected, editingMain, smallIndex,
                HsvColor.fromRgb(0, 0, 0), selected.isEmpty(), Math.max(1, selected.size()),
                Assignment.assign(selected, backlight), List.of(), "test", false, false, null,
                HighlightState.NONE);
    }

    private void testSpaceMouseMapper() {
        eq(0f, SpaceMouseMapper.shape(0f), "shape zero");
        eq(0f, SpaceMouseMapper.shape(0.05f), "below dead zone");
        eq(0f, SpaceMouseMapper.shape(-0.08f), "dead zone boundary");
        float half = SpaceMouseMapper.shape(0.5f);
        float expectedHalf = (0.5f - SpaceMouseMapper.DEAD_ZONE) / (1f - SpaceMouseMapper.DEAD_ZONE);
        check(Math.abs(half - expectedHalf) < 1e-5f, "linear characteristic after deadzone renormalization: " + half);
        check(half > 0.4f && half < 0.5f, "mid deflection linear (no cubic slowdown): " + half);
        eq(-half, SpaceMouseMapper.shape(-0.5f), "symmetric shaping");
        eq(1f, SpaceMouseMapper.shape(1f), "full deflection");
        eq(-1f, SpaceMouseMapper.shape(-1f), "full negative deflection");

        long now = 1_000_000_000L;
        SpaceMouseMapper mapper = new SpaceMouseMapper();
        StandCommand.Manipulate idle = mapper.step(SpaceMouseSample.zero(now), now, 1f / 60f);
        check(isZeroManipulate(idle), "zero sample gives zero manipulation");
        check(!StandRenderEngine.hasMotion(idle), "zero manipulation has no motion");

        // OrcaSlicer/Creality Print: Rz (yaw) -> горизонтальная орбита вокруг вертикали экрана.
        SpaceMouseSample yawRight = new SpaceMouseSample(now, 0f, 0f, 0f, 0f, 0f, 1f, 0);
        StandCommand.Manipulate first = mapper.step(yawRight, now, 1f / 60f);
        check(StandRenderEngine.hasMotion(first), "full Rz gives motion");
        check(first.orbitRightDeg() > 0f && first.orbitRightDeg() <= 240f / 60f + 1e-4f,
                "Rz positive orbits camera screen-right, rate limited: " + first.orbitRightDeg());
        eq(0f, first.orbitUpDeg(), "Rz does not pitch");
        eq(0f, first.rollDeg(), "Rz does not twist");
        eq(0f, first.panRightMm(), "Rz does not pan x");
        eq(0f, first.panUpMm(), "Rz does not pan y");
        eq(0f, first.zoomLog(), "Rz does not zoom");

        SpaceMouseMapper pitchM = new SpaceMouseMapper();
        StandCommand.Manipulate pm = pitchM.step(new SpaceMouseSample(now, 0f, 0f, 0f, 1f, 0f, 0f, 0), now, 0.05f);
        check(pm.orbitUpDeg() > 0f && pm.orbitRightDeg() == 0f && pm.rollDeg() == 0f,
                "Rx (pitch) orbits vertically");
        SpaceMouseMapper rollM = new SpaceMouseMapper();
        StandCommand.Manipulate rm = rollM.step(new SpaceMouseSample(now, 0f, 0f, 0f, 0f, 1f, 0f, 0), now, 0.05f);
        check(rm.rollDeg() < 0f && rm.orbitRightDeg() == 0f && rm.orbitUpDeg() == 0f,
                "Ry (roll) rolls camera around view axis");
        SpaceMouseMapper panXM = new SpaceMouseMapper();
        check(panXM.step(new SpaceMouseSample(now, 1f, 0f, 0f, 0f, 0f, 0f, 0), now, 0.05f).panRightMm() > 0f,
                "X positive pans target right (model follows knob right)");
        SpaceMouseMapper zoomM = new SpaceMouseMapper();
        check(zoomM.step(new SpaceMouseSample(now, 0f, 1f, 0f, 0f, 0f, 0f, 0), now, 0.05f).zoomLog() < 0f,
                "Y positive zooms in (negative log distance)");
        SpaceMouseMapper panZM = new SpaceMouseMapper();
        check(panZM.step(new SpaceMouseSample(now, 0f, 0f, 1f, 0f, 0f, 0f, 0), now, 0.05f).panUpMm() > 0f,
                "Z positive pans target up screen");

        StandOrbitPose pose = StandOrbitPose.canonical();
        StandOrbitPose moved = pose;
        mapper.reset();
        long t = now;
        for (int i = 0; i < 120; i++) {
            t += 16_666_667L;
            moved = StandRenderEngine.applyManipulate(moved, mapper.step(new SpaceMouseSample(t, 0f, 0f, 0f, 0f, 0f, 1f, 0), t, 1f / 60f));
        }
        check(!vectorNear(moved.back(), pose.back()) || !vectorNear(moved.up(), pose.up()),
                "nonzero manipulation changes pose orientation");
        StandOrbitPose untouched = StandRenderEngine.applyManipulate(pose, idle);
        assertSamePose(untouched, pose, "zero manipulation leaves pose unchanged");

        SpaceMouseMapper cap05 = new SpaceMouseMapper();
        SpaceMouseMapper cap2 = new SpaceMouseMapper();
        StandCommand.Manipulate c05 = cap05.step(yawRight, now, 0.05f);
        StandCommand.Manipulate c2 = cap2.step(yawRight, now, 2.0f);
        check(Math.abs(c05.orbitRightDeg() - c2.orbitRightDeg()) < 1e-5f, "dt clipped to 0.05 s");

        mapper.reset();
        mapper.step(yawRight, now, 1f / 60f);
        StandCommand.Manipulate stale = mapper.step(yawRight, now + 300_000_000L, 1f / 60f);
        check(Math.abs(stale.orbitRightDeg()) < Math.abs(first.orbitRightDeg()),
                "stale sample (>150 ms) decays instead of holding full input");

        SpaceMouseMapper all = new SpaceMouseMapper();
        StandCommand.Manipulate six = all.step(new SpaceMouseSample(now, 1f, 1f, 1f, 1f, 1f, 1f, 0), now, 0.05f);
        check(six.orbitRightDeg() != 0f && six.orbitUpDeg() != 0f && six.rollDeg() != 0f
                        && six.panRightMm() != 0f && six.panUpMm() != 0f && six.zoomLog() != 0f,
                "all six axes mapped when all deflected");
        check(StandRenderEngine.hasMotion(six), "six-axis manipulation has motion");
    }

    private static boolean isZeroManipulate(StandCommand.Manipulate m) {
        return m.orbitRightDeg() == 0f && m.orbitUpDeg() == 0f && m.rollDeg() == 0f
                && m.panRightMm() == 0f && m.panUpMm() == 0f && m.zoomLog() == 0f;
    }

    private void testRibbonInnerBottomShader() {
        String fs = StandShaders.SCENE_FS;
        check(fs.contains("float split = smoothstep(4.5, 5.5, nd);"),
                "shader splits inner cavity and exterior slit by inner skin offset");
        check(fs.contains("float wOut = wTop * wBot * split;"),
                "outer slit aperture keeps slit/table ray gating");
        check(fs.contains("float wIn = p.y > -1.0 ? 1.0 - split : 0.0;"),
                "inner cavity lobe covers bottom plane y~0 inside housing");
        check(fs.contains("float emitOut = c * c;"),
                "exterior stays outward-down cos2 cone");
        check(fs.contains("float emitIn = max(-dir.y, 0.0);"),
                "inner cavity uses downward hemisphere from the same point stations");
        check(fs.contains("(wOut * emitOut + wIn * emitIn) * surf * att"),
                "both lobes share surface and distance attenuation");
        check(fs.contains("uHasRibbon > 0.5 && vWorld.y > -1.0 && vWorld.y < 115.0"),
                "metal ribbon branch includes inner bottom tolerance around y=0");
    }

    private static final class StubWindow implements WindowShell {
        private Rectangle bounds;
        private GraphicsConfiguration configuration;

        StubWindow(Rectangle bounds, GraphicsConfiguration configuration) {
            this.bounds = new Rectangle(bounds);
            this.configuration = configuration;
        }

        @Override
        public Rectangle getBounds() {
            return new Rectangle(bounds);
        }

        @Override
        public void setBounds(Rectangle value) {
            bounds = new Rectangle(value);
        }

        @Override
        public int getWidth() {
            return bounds.width;
        }

        @Override
        public int getHeight() {
            return bounds.height;
        }

        @Override
        public int getX() {
            return bounds.x;
        }

        @Override
        public int getY() {
            return bounds.y;
        }

        @Override
        public GraphicsConfiguration getGraphicsConfiguration() {
            return configuration;
        }
    }

    private static final class StubGraphicsConfiguration extends GraphicsConfiguration {
        private final GraphicsDevice device;
        private final Rectangle bounds;
        private final double scale;

        StubGraphicsConfiguration(GraphicsDevice device, Rectangle bounds) {
            this(device, bounds, 1.0);
        }

        StubGraphicsConfiguration(GraphicsDevice device, Rectangle bounds, double scale) {
            this.device = device;
            this.bounds = new Rectangle(bounds);
            this.scale = scale;
        }

        @Override
        public GraphicsDevice getDevice() {
            return device;
        }

        @Override
        public Rectangle getBounds() {
            return new Rectangle(bounds);
        }

        @Override
        public AffineTransform getDefaultTransform() {
            return AffineTransform.getScaleInstance(scale, scale);
        }

        @Override
        public AffineTransform getNormalizingTransform() {
            return AffineTransform.getScaleInstance(scale, scale);
        }

        @Override
        public ColorModel getColorModel() {
            return ColorModel.getRGBdefault();
        }

        @Override
        public ColorModel getColorModel(int transparency) {
            return ColorModel.getRGBdefault();
        }
    }

    private static final class StubGraphicsDevice extends GraphicsDevice {
        private final String id;
        private StubGraphicsConfiguration configuration;

        StubGraphicsDevice(String id) {
            this.id = id;
        }

        void attach(StubGraphicsConfiguration config) {
            configuration = config;
        }

        @Override
        public int getType() {
            return TYPE_RASTER_SCREEN;
        }

        @Override
        public String getIDstring() {
            return id;
        }

        @Override
        public GraphicsConfiguration[] getConfigurations() {
            return configuration == null ? new GraphicsConfiguration[0]
                    : new GraphicsConfiguration[] {configuration};
        }

        @Override
        public GraphicsConfiguration getDefaultConfiguration() {
            return configuration;
        }
    }

    private static final class FakeDockRepository implements DockStateRepository {
        private DockState dockState;
        private String screenId;
        private WindowBounds bounds;
        private int screenSaves;
        private int boundsSaves;
        private Integer dividerLeftCell;
        private int dividerSaves;

        @Override
        public Optional<DockState> load() {
            return Optional.ofNullable(dockState);
        }

        @Override
        public void save(DockState state) {
            dockState = state;
        }

        @Override
        public Optional<String> loadScreenId() {
            return Optional.ofNullable(screenId);
        }

        @Override
        public void saveScreenId(String id) {
            screenId = id;
            screenSaves++;
        }

        @Override
        public Optional<WindowBounds> loadWindowBounds() {
            return Optional.ofNullable(bounds);
        }

        @Override
        public void saveWindowBounds(WindowBounds value) {
            bounds = value;
            boundsSaves++;
        }

        @Override
        public java.util.OptionalInt loadDividerLeftCellWidth() {
            return dividerLeftCell == null || dividerLeftCell <= 0
                    ? java.util.OptionalInt.empty() : java.util.OptionalInt.of(dividerLeftCell);
        }

        @Override
        public void saveDividerLeftCellWidth(int leftCellWidth) {
            dividerLeftCell = leftCellWidth > 0 ? leftCellWidth : null;
            dividerSaves++;
        }
    }

}
