package ru.macstudio.colorpicker;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import ru.macstudio.colorpicker.data.json.ColorJsonMapper;
import ru.macstudio.colorpicker.data.json.Json;
import ru.macstudio.colorpicker.data.json.JsonColorStateRepository;
import ru.macstudio.colorpicker.data.palette.BuiltInPaletteSource;
import ru.macstudio.colorpicker.data.storage.OutputPathResolver;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.HsvColor;
import ru.macstudio.colorpicker.domain.model.PaletteGroup;
import ru.macstudio.colorpicker.domain.model.SwatchSelection;
import ru.macstudio.colorpicker.domain.service.PaletteService;
import ru.macstudio.colorpicker.presentation.view.component.BigSwatch;
import ru.macstudio.colorpicker.presentation.view.component.ColorPickerPanel;
import ru.macstudio.colorpicker.presentation.view.component.SelectedSwatch;
import ru.macstudio.colorpicker.presentation.view.component.SwatchWrapPanel;

/** Автономные проверки логики без GUI: java -jar color-picker.jar --test */
public final class SelfTest {
    private static final PaletteService PALETTE_SERVICE =
            new PaletteService(new BuiltInPaletteSource());
    private static int tests;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private SelfTest() {
    }

    public static int run() {
        tests = 0;
        passed = 0;
        failures.clear();
        System.out.println("Color Picker self-test (headless, no GUI)");
        test("palette has 18 colors in A/B/C groups, RGB and HEX are consistent", SelfTest::testPalette);
        test("window numbering 1..44 maps to 4 corners x 11 windows and model names", SelfTest::testNumbering);
        test("3 colors / 10 windows repeat 1,2,3,1,2,3,1,2,3,1", SelfTest::testCycleThreeColorsTenWindows);
        test("3 colors / 44 windows: cyclic indices and counts 15/15/14", SelfTest::testCycleThreeColors44Windows);
        test("5 colors / 44 windows: color_index_in_cycle = (N-1) mod 5", SelfTest::testCycleFiveColors);
        test("single selected color fills all 44 windows", SelfTest::testSingleColor);
        test("empty selected list falls back to main color as a 1-color cycle", SelfTest::testFallbackToMain);
        test("state: duplicate rejection, remove, move up/down, clear, replace", SelfTest::testStateOperations);
        test("state: setSelected by index allows duplicates, bounds; active index rule", SelfTest::testSetSelectedAndActiveIndex);
        test("selected list layout: 1.5x main swatch, 0.5 cm gap, wrap grid, wrap_content height", SelfTest::testSwatchLayout);
        test("selection: none by default; main/small mutually exclusive; palette clears; move/remove rules", SelfTest::testSelection);
        test("selection outline paint: clean light-blue ICE only when selected, no pink glow", SelfTest::testSelectionOutlinePaint);
        test("independence: main edits/copies never mutate selected swatches or palette presets", SelfTest::testMainIndependence);
        test("immediate persistence: each state change is written to JSON at once", SelfTest::testImmediatePersist);
        test("HSB/HSV <-> RGB conversion, primaries, round-trip, hue preservation", SelfTest::testHsvConversionAndHuePreservation);
        test("JSON round-trip with 3 selected colors (save -> parse -> load)", SelfTest::testJsonRoundTrip);
        test("JSON fallback when selected list is empty", SelfTest::testJsonFallback);
        test("JSON custom RGB main color and custom selected color", SelfTest::testCustomColorsJson);
        test("legacy JSON with non-empty palette still loads (palette ignored)", SelfTest::testLegacyPaletteJson);
        test("JSON parser: UTF-8 Cyrillic, escapes, invalid input handling", SelfTest::testJsonParser);
        test("output path normalization and colorPicker directory target", SelfTest::testOutputPath);
        System.out.println();
        if (failures.isEmpty()) {
            System.out.println("SELF-TEST RESULT: PASS (" + passed + "/" + tests + " tests)");
            return 0;
        }
        System.out.println("SELF-TEST RESULT: FAIL (" + passed + "/" + tests + ")");
        for (String f : failures) {
            System.out.println("  FAILED: " + f);
        }
        return 1;
    }

    private static JsonColorStateRepository repository(Path path) {
        return new JsonColorStateRepository(path, PALETTE_SERVICE);
    }

    private static Path save(ColorState state, Path path) {
        repository(path).save(state);
        return path.toAbsolutePath().normalize();
    }

    private static ColorState load(Path path) {
        return repository(path).load().orElse(null);
    }

    private static void test(String name, ThrowingRunnable body) {
        tests++;
        try {
            body.run();
            passed++;
            System.out.println("[OK]   " + name);
        } catch (Throwable t) {
            failures.add(name + " -> " + t.getMessage());
            System.out.println("[FAIL] " + name + " -> " + t.getMessage());
        }
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void eq(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + ": expected=" + expected + " actual=" + actual);
        }
    }

    private static void testPalette() {
        eq(18, PALETTE_SERVICE.all().size(), "palette size");
        eq(3, PALETTE_SERVICE.groups().size(), "group count");
        for (PaletteGroup g : PALETTE_SERVICE.groups()) {
            eq(6, g.colors().size(), "group " + g.code() + " size");
        }
        java.util.Set<Integer> rgbKeys = new java.util.HashSet<>();
        java.util.Set<String> codes = new java.util.HashSet<>();
        String[][] expected = {
                {"A1", "Ледяной голубой", "140", "230", "255", "#8CE6FF"},
                {"A2", "Электрик циан", "110", "238", "255", "#6EEEFF"},
                {"A3", "Аква-свет", "150", "225", "255", "#96E1FF"},
                {"A4", "Ледяной белый", "235", "250", "255", "#EBFAFF"},
                {"A5", "Бледный PETG", "232", "244", "255", "#E8F4FF"},
                {"A6", "Бледный TPU", "217", "242", "255", "#D9F2FF"},
                {"B1", "Малина", "248", "38", "142", "#F8268E"},
                {"B2", "Коралл", "255", "126", "74", "#FF7E4A"},
                {"B3", "Розовый блик", "255", "80", "140", "#FF508C"},
                {"B4", "Румянец кромки", "255", "210", "225", "#FFD2E1"},
                {"B5", "Малиновый bloom", "255", "64", "155", "#FF409B"},
                {"B6", "Фиолетовый bloom", "150", "40", "210", "#9628D2"},
                {"C1", "Графитовая слива верх", "62", "46", "78", "#3E2E4E"},
                {"C2", "Графитовая полоса", "78", "60", "98", "#4E3C62"},
                {"C3", "Тёмно-пурпурная кромка", "120", "40", "120", "#782878"},
                {"C4", "Фиолетовая кромка", "150", "120", "190", "#9678BE"},
                {"C5", "Графит стенки", "72", "84", "100", "#485464"},
                {"C6", "Островок / деталь", "96", "108", "122", "#606C7A"}
        };
        for (int i = 0; i < expected.length; i++) {
            AppColor c = PALETTE_SERVICE.all().get(i);
            eq(expected[i][0], c.code, "code at " + i);
            eq(expected[i][1], c.name, "name at " + i);
            eq(Integer.parseInt(expected[i][2]), c.r, "R at " + i);
            eq(Integer.parseInt(expected[i][3]), c.g, "G at " + i);
            eq(Integer.parseInt(expected[i][4]), c.b, "B at " + i);
            eq(expected[i][5], c.hex(), "hex at " + i);
            check(rgbKeys.add((c.r << 16) | (c.g << 8) | c.b), "duplicate RGB in palette: " + c);
            check(codes.add(c.code), "duplicate code in palette: " + c.code);
            check(PALETTE_SERVICE.findByRgb(c.r, c.g, c.b) == c, "findByRgb must return palette entry for " + c.code);
            eq(c, PALETTE_SERVICE.resolve(c.r, c.g, c.b), "AppColor.rgb must resolve palette entry " + c.code);
            eq(c, PALETTE_SERVICE.fromHex(c.hex()), "fromHex roundtrip for " + c.code);
        }
        AppColor custom = PALETTE_SERVICE.resolve(1, 2, 3);
        check(!custom.isPalette(), "custom color must not be palette");
        eq("Пользовательский", custom.displayName(), "custom name");
        eq("#010203", custom.hex(), "custom hex");
    }

    private static void testNumbering() {
        eq(44, Assignment.WINDOW_COUNT, "window count");
        eq(4, Assignment.CORNERS, "corners");
        eq(11, Assignment.WINDOWS_PER_CORNER, "windows per corner");
        Pattern modelPattern = Pattern.compile("вставка_угол_[1-4]_окно_(0[1-9]|1[01])");
        java.util.Set<String> models = new java.util.HashSet<>();
        int[] cornerCounts = new int[5];
        for (int w = 1; w <= 44; w++) {
            int corner = Assignment.cornerOf(w);
            int local = Assignment.windowInCorner(w);
            eq((w - 1) / 11 + 1, corner, "corner of " + w);
            eq((w - 1) % 11 + 1, local, "window_in_corner of " + w);
            cornerCounts[corner]++;
            String model = Assignment.modelName(corner, local);
            check(modelPattern.matcher(model).matches(), "bad model name: " + model);
            check(models.add(model), "duplicate model: " + model);
            eq(w, Assignment.windowNumber(corner, local), "windowNumber inverse for " + w);
        }
        for (int c = 1; c <= 4; c++) {
            eq(11, cornerCounts[c], "windows in corner " + c);
        }
        eq("вставка_угол_1_окно_01", Assignment.modelName(1, 1), "model 1");
        eq("вставка_угол_1_окно_11", Assignment.modelName(1, 11), "model 11");
        eq("вставка_угол_2_окно_01", Assignment.modelName(2, 1), "model 12");
        eq("вставка_угол_2_окно_11", Assignment.modelName(2, 11), "model 22");
        eq("вставка_угол_3_окно_01", Assignment.modelName(3, 1), "model 23");
        eq("вставка_угол_3_окно_11", Assignment.modelName(3, 11), "model 33");
        eq("вставка_угол_4_окно_01", Assignment.modelName(4, 1), "model 34");
        eq("вставка_угол_4_окно_11", Assignment.modelName(4, 11), "model 44");
    }

    private static void testCycleThreeColorsTenWindows() {
        AppColor c0 = PALETTE_SERVICE.all().get(6); // B1
        AppColor c1 = PALETTE_SERVICE.all().get(0); // A1
        AppColor c2 = PALETTE_SERVICE.all().get(11); // B6
        List<AppColor> cycle = List.of(c0, c1, c2);
        List<Assignment.Entry> entries = Assignment.assign(cycle, PALETTE_SERVICE.all().get(7));
        int[] expectedIndices = {0, 1, 2, 0, 1, 2, 0, 1, 2, 0};
        for (int w = 1; w <= 10; w++) {
            Assignment.Entry e = entries.get(w - 1);
            eq(w, e.window(), "window field");
            eq(expectedIndices[w - 1], e.colorIndexInCycle(), "cycle index for window " + w);
            eq(cycle.get(expectedIndices[w - 1]), e.color(), "color for window " + w);
        }
    }

    private static void testCycleThreeColors44Windows() {
        List<AppColor> cycle = List.of(PALETTE_SERVICE.all().get(6), PALETTE_SERVICE.all().get(0), PALETTE_SERVICE.all().get(11));
        List<Assignment.Entry> entries = Assignment.assign(cycle, PALETTE_SERVICE.all().get(7));
        eq(44, entries.size(), "assignment size");
        int[] counts = new int[3];
        for (int w = 1; w <= 44; w++) {
            Assignment.Entry e = entries.get(w - 1);
            int idx = (w - 1) % 3;
            eq(idx, e.colorIndexInCycle(), "index for window " + w);
            eq(cycle.get(idx), e.color(), "color for window " + w);
            eq(Assignment.cornerOf(w), e.corner(), "corner field");
            eq(Assignment.windowInCorner(w), e.windowInCorner(), "window_in_corner field");
            eq(Assignment.modelName(e.corner(), e.windowInCorner()), e.model(), "model field");
            counts[idx]++;
        }
        eq(15, counts[0], "index 0 count");
        eq(15, counts[1], "index 1 count");
        eq(14, counts[2], "index 2 count");
        eq(0, entries.get(0).colorIndexInCycle(), "window 1 index");
        eq(1, entries.get(1).colorIndexInCycle(), "window 2 index");
        eq(2, entries.get(2).colorIndexInCycle(), "window 3 index");
        eq(1, entries.get(43).colorIndexInCycle(), "window 44 index ((44-1) mod 3 = 1)");
    }

    private static void testCycleFiveColors() {
        List<AppColor> cycle = List.of(PALETTE_SERVICE.all().get(0), PALETTE_SERVICE.all().get(1), PALETTE_SERVICE.all().get(6), PALETTE_SERVICE.all().get(7), PALETTE_SERVICE.all().get(11));
        List<Assignment.Entry> entries = Assignment.assign(cycle, PALETTE_SERVICE.all().get(4));
        eq(5, Assignment.cycleLength(cycle), "cycle length");
        for (int w = 1; w <= 44; w++) {
            eq((w - 1) % 5, entries.get(w - 1).colorIndexInCycle(), "5-color index at window " + w);
            eq(cycle.get((w - 1) % 5), entries.get(w - 1).color(), "5-color at window " + w);
        }
    }

    private static void testSingleColor() {
        List<AppColor> cycle = List.of(PALETTE_SERVICE.all().get(6));
        List<Assignment.Entry> entries = Assignment.assign(cycle, PALETTE_SERVICE.all().get(0));
        for (Assignment.Entry e : entries) {
            eq(0, e.colorIndexInCycle(), "single color index");
            eq(cycle.get(0), e.color(), "single color");
        }
    }

    private static void testFallbackToMain() {
        AppColor main = PALETTE_SERVICE.all().get(7); // B2 Коралл
        List<AppColor> empty = List.of();
        check(Assignment.usesFallback(empty), "empty list must use fallback");
        eq(1, Assignment.cycleLength(empty), "fallback cycle length");
        List<Assignment.Entry> entries = Assignment.assign(empty, main);
        eq(44, entries.size(), "fallback assignment size");
        for (Assignment.Entry e : entries) {
            eq(0, e.colorIndexInCycle(), "fallback index");
            eq(main, e.color(), "fallback color must be main");
        }
        List<Assignment.Entry> viaNull = Assignment.assign(null, main);
        eq(44, viaNull.size(), "null selected list also falls back");
        eq(main, viaNull.get(20).color(), "null list color");
    }

    private static void testStateOperations() {
        ColorState st = new ColorState(PALETTE_SERVICE.all().get(0));
        AppColor a = PALETTE_SERVICE.all().get(0);
        AppColor b = PALETTE_SERVICE.all().get(7);
        AppColor c = PALETTE_SERVICE.all().get(11);
        check(st.addSelected(a), "add a");
        check(!st.addSelected(a), "duplicate a rejected");
        check(!st.addSelected(PALETTE_SERVICE.resolve(a.r, a.g, a.b)), "duplicate by RGB rejected");
        check(st.addSelected(b), "add b");
        check(st.addSelected(c), "add c");
        eq(3, st.getSelectedColors().size(), "selected size");
        eq(0, st.indexOfRgb(a.r, a.g, a.b), "indexOfRgb");
        eq(List.of(a, b, c), st.getSelectedColors(), "order preserved");
        check(!st.moveUp(0), "moveUp at first is no-op");
        check(st.moveUp(2), "moveUp last");
        eq(List.of(a, c, b), st.getSelectedColors(), "after moveUp");
        check(st.moveDown(0), "moveDown first");
        eq(List.of(c, a, b), st.getSelectedColors(), "after moveDown");
        check(!st.moveDown(2), "moveDown at last is no-op");
        eq(a, st.removeSelected(1), "remove middle");
        eq(List.of(c, b), st.getSelectedColors(), "after remove");
        st.replaceSelected(List.of(b, b, a, c));
        eq(List.of(b, a, c), st.getSelectedColors(), "replaceSelected deduplicates");
        st.clearSelected();
        check(st.isFallback(), "clear -> fallback");
        eq(1, st.cycleLength(), "fallback cycle length");
        st.setMainColor(PALETTE_SERVICE.resolve(10, 20, 30));
        eq("#0A141E", st.getMainColor().hex(), "setMainColor custom");
        eq(44, st.assignment().size(), "assignment size");
        eq(PALETTE_SERVICE.resolve(10, 20, 30), st.assignment().get(0).color(), "fallback assignment uses new main");
    }

    private static void testSetSelectedAndActiveIndex() {
        ColorState st = new ColorState(PALETTE_SERVICE.all().get(0));
        eq(-1, st.activeIndexForMain(), "empty list -> active -1");
        AppColor a = PALETTE_SERVICE.all().get(0);
        AppColor b = PALETTE_SERVICE.all().get(7);
        AppColor c = PALETTE_SERVICE.all().get(11);
        st.addSelected(a);
        st.addSelected(b);
        st.addSelected(c);
        eq(0, st.activeIndexForMain(), "main matches index 0");
        st.setMainColor(b);
        eq(1, st.activeIndexForMain(), "main matches index 1");
        st.setMainColor(PALETTE_SERVICE.resolve(1, 2, 3));
        eq(0, st.activeIndexForMain(), "main not in list -> active 0");

        eq(b, st.getSelectedColors().get(1), "initial index 1");
        st.setSelected(1, a);
        eq(a, st.getSelectedColors().get(1), "setSelected replaces only the given index");
        eq(List.of(a, a, c), st.getSelectedColors(), "editing may create duplicates");
        eq(0, st.indexOfRgb(a.r, a.g, a.b), "indexOfRgb returns first duplicate");
        AppColor before = st.getSelectedColors().get(2);
        st.setSelected(2, null);
        eq(before, st.getSelectedColors().get(2), "setSelected(null) keeps color");
        boolean thrown = false;
        try {
            st.setSelected(3, a);
        } catch (IndexOutOfBoundsException ex) {
            thrown = true;
        }
        check(thrown, "setSelected out of range throws");
        thrown = false;
        try {
            st.setSelected(-1, a);
        } catch (IndexOutOfBoundsException ex) {
            thrown = true;
        }
        check(thrown, "setSelected negative index throws");
    }

    private static void testSwatchLayout() {
        eq(64, SwatchWrapPanel.SWATCH_W, "small swatch width");
        eq(44, SwatchWrapPanel.SWATCH_H, "small swatch height");
        eq(96, SwatchWrapPanel.BIG_W, "main swatch width is 1.5x");
        eq(66, SwatchWrapPanel.BIG_H, "main swatch height is 1.5x");
        check(SwatchWrapPanel.BIG_W * 2 == SwatchWrapPanel.SWATCH_W * 3, "width ratio 1.5");
        check(SwatchWrapPanel.BIG_H * 2 == SwatchWrapPanel.SWATCH_H * 3, "height ratio 1.5");
        eq(19, SwatchWrapPanel.MAIN_TO_LIST_GAP, "0.5 cm at 96 dpi is 19 px");
        eq(19, SwatchWrapPanel.cmToPx(0.5), "cm to px converter");

        SwatchWrapPanel panel = new SwatchWrapPanel();
        javax.swing.JComponent big = new javax.swing.JComponent() {
        };
        panel.setBig(big);
        List<javax.swing.JComponent> small = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            small.add(new javax.swing.JComponent() {
            });
        }
        panel.setSmall(small);
        panel.setSize(800, 100);
        panel.getLayout().layoutContainer(panel);
        eq(0, big.getX(), "main swatch pinned to left");
        eq(0, big.getY(), "main swatch pinned to top");
        eq(96, big.getWidth(), "main swatch width");
        eq(66, big.getHeight(), "main swatch height");
        int firstX = SwatchWrapPanel.BIG_W + SwatchWrapPanel.MAIN_TO_LIST_GAP;
        eq(firstX, small.get(0).getX(), "grid starts 0.5 cm right of main swatch");
        eq(0, small.get(0).getY(), "grid starts on the same top line as main swatch");
        eq(64, small.get(0).getWidth(), "grid swatch width fixed");
        eq(44, small.get(0).getHeight(), "grid swatch height fixed");
        int cols800 = panel.columnsForWidth(800);
        check(cols800 >= 3, "wide panel fits several columns: " + cols800);
        check(12 > cols800, "12 colors must wrap at width 800");
        eq(0, small.get(cols800 - 1).getY(), "last first-row swatch stays on row 0");
        eq(firstX, small.get(cols800).getX(), "second row starts at same left edge");
        eq(SwatchWrapPanel.SWATCH_H + SwatchWrapPanel.SWATCH_VGAP, small.get(cols800).getY(), "second row vertical step");
        eq(small.get(0).getX() + (cols800 - 1) * (SwatchWrapPanel.SWATCH_W + SwatchWrapPanel.SWATCH_HGAP),
                small.get(cols800 - 1).getX(), "equal columns with fixed gap");
        int prefH800 = panel.getPreferredSize().height;
        eq(panel.contentHeightForWidth(800), prefH800, "preferred height at width 800");
        eq(2 * SwatchWrapPanel.SWATCH_H + SwatchWrapPanel.SWATCH_VGAP, prefH800, "two rows height");

        panel.setSize(320, 100);
        int cols320 = panel.columnsForWidth(320);
        check(cols320 < cols800, "narrow panel fits fewer columns: " + cols320);
        int prefH320 = panel.getPreferredSize().height;
        eq(panel.contentHeightForWidth(320), prefH320, "preferred height recalculated for width 320");
        check(prefH320 > prefH800, "narrow width increases wrap_content height");
        int rows320 = (12 + cols320 - 1) / cols320;
        eq(rows320 * SwatchWrapPanel.SWATCH_H + (rows320 - 1) * SwatchWrapPanel.SWATCH_VGAP, prefH320,
                "height equals rows * swatch height + gaps");
        panel.getLayout().layoutContainer(panel);
        eq(firstX, small.get(cols320).getX(), "narrow panel wraps at first column");
        eq(64, small.get(cols320).getWidth(), "narrow panel keeps swatch width");
        eq(44, small.get(cols320).getHeight(), "narrow panel keeps swatch height");

        SwatchWrapPanel empty = new SwatchWrapPanel();
        empty.setBig(new javax.swing.JComponent() {
        });
        empty.setSize(800, 100);
        eq(SwatchWrapPanel.BIG_H, empty.getPreferredSize().height, "empty list height equals main swatch height");
    }

    private static void testSelection() {
        SwatchSelection s = new SwatchSelection();
        eq(SwatchSelection.Kind.NONE, s.kind(), "default selection is none");
        check(!s.isMainSelected(), "main not selected by default");
        eq(-1, s.smallIndex(), "no small selected by default");

        s.selectMain();
        eq(SwatchSelection.Kind.MAIN, s.kind(), "select main");
        check(s.isMainSelected(), "main selected flag");
        eq(-1, s.smallIndex(), "main selection has no small index");
        check(!s.isSmallSelected(0), "small not selected with main");

        s.selectSmall(2);
        eq(SwatchSelection.Kind.SMALL, s.kind(), "select small");
        check(!s.isMainSelected(), "main deselected when small selected");
        eq(2, s.smallIndex(), "small index");
        check(s.isSmallSelected(2), "small 2 selected");
        check(!s.isSmallSelected(1), "small 1 not selected");

        s.selectMain();
        check(s.isMainSelected(), "clicking main moves selection to main");
        eq(-1, s.smallIndex(), "small outline cleared when main selected");

        s.selectSmall(1);
        s.onPaletteClick();
        eq(SwatchSelection.Kind.NONE, s.kind(), "palette click clears selection");
        check(!s.isMainSelected(), "main outline cleared by palette click");
        eq(-1, s.smallIndex(), "no small outline after palette click");

        s.selectSmall(2);
        s.onListSizeChanged(5);
        eq(2, s.smallIndex(), "adding a color keeps selection (no new outline)");
        s.onMove(2, 3);
        eq(3, s.smallIndex(), "selection follows moved element down");
        s.onMove(3, 2);
        eq(2, s.smallIndex(), "selection follows moved element up");
        s.onMove(0, 1);
        eq(2, s.smallIndex(), "moving other rows keeps index");
        s.selectSmall(1);
        s.onMove(0, 1);
        eq(0, s.smallIndex(), "neighbor moved into selected slot keeps selection on same color");

        s.selectSmall(2);
        s.onListSizeChanged(2);
        eq(SwatchSelection.Kind.NONE, s.kind(), "shrinking list clears out-of-range small selection");
        s.selectMain();
        s.onListSizeChanged(0);
        check(s.isMainSelected(), "clearing list keeps main outline");

        s.selectSmall(2);
        s.onRemove(2);
        eq(SwatchSelection.Kind.NONE, s.kind(), "removing selected small clears outline (no auto-select)");
        s.selectSmall(2);
        s.onRemove(0);
        eq(1, s.smallIndex(), "removing earlier item shifts selected index");
        s.onRemove(9);
        eq(1, s.smallIndex(), "removing later item keeps selected index");

        s.selectMain();
        s.onRemove(0);
        check(s.isMainSelected(), "removing a small keeps main selected");

        s.selectSmall(0);
        s.onClear();
        eq(SwatchSelection.Kind.NONE, s.kind(), "clear list clears small selection");
        s.selectMain();
        s.onClear();
        check(s.isMainSelected(), "clear list keeps main selected");
    }

    private static java.awt.image.BufferedImage render(javax.swing.JComponent component) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(component.getWidth(), component.getHeight(),
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = img.createGraphics();
        g.setColor(new java.awt.Color(10, 6, 20));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        component.paint(g);
        g.dispose();
        return img;
    }

    private static void testSelectionOutlinePaint() {
        AppColor gray = PALETTE_SERVICE.resolve(90, 90, 90);
        SelectedSwatch small = new SelectedSwatch(0, 1, gray, null, null, null, null);
        small.setSize(SwatchWrapPanel.SWATCH_W, SwatchWrapPanel.SWATCH_H);
        java.awt.image.BufferedImage idleSmall = render(small);
        int bg = idleSmall.getRGB(small.getWidth() / 2, 1) & 0xFFFFFF;
        small.setActive(true);
        java.awt.image.BufferedImage activeSmall = render(small);
        int smallEdge = activeSmall.getRGB(small.getWidth() / 2, 1);
        check((smallEdge & 0xFFFFFF) != bg, "selected small swatch must show outline");
        check(isLightBlueIce(smallEdge), "small outline must be clean light-blue ICE, got " + hexColor(smallEdge));
        checkNoPink(activeSmall, "small outline");
        small.setActive(false);
        check((render(small).getRGB(small.getWidth() / 2, 1) & 0xFFFFFF) == bg,
                "inactive small swatch has no outline");

        BigSwatch big = new BigSwatch(gray);
        big.setSize(SwatchWrapPanel.BIG_W, SwatchWrapPanel.BIG_H);
        java.awt.image.BufferedImage idleBig = render(big);
        int bigBg = idleBig.getRGB(big.getWidth() / 2, 2) & 0xFFFFFF;
        big.setSelected(true);
        java.awt.image.BufferedImage activeBig = render(big);
        int bigEdge = activeBig.getRGB(big.getWidth() / 2, 2);
        check((bigEdge & 0xFFFFFF) != bigBg, "selected main swatch must show outline");
        check(isLightBlueIce(bigEdge), "main outline must be clean light-blue ICE, got " + hexColor(bigEdge));
        checkNoPink(activeBig, "main outline");
        big.setSelected(false);
        check((render(big).getRGB(big.getWidth() / 2, 2) & 0xFFFFFF) == bigBg,
                "inactive main swatch has no outline");
    }

    private static boolean isLightBlueIce(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return r >= 100 && r <= 200 && g >= 175 && b >= 215;
    }

    private static String hexColor(int argb) {
        return String.format("#%06X", argb & 0xFFFFFF);
    }

    private static void checkNoPink(java.awt.image.BufferedImage img, String what) {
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

    private static void testMainIndependence() {
        AppColor a1 = PALETTE_SERVICE.all().get(0);
        AppColor b2 = PALETTE_SERVICE.all().get(7);
        AppColor b6 = PALETTE_SERVICE.all().get(11);
        ColorState st = new ColorState(PALETTE_SERVICE.all().get(6));
        check(st.addSelected(a1), "add A1");
        check(st.addSelected(b2), "add B2");
        check(st.addSelected(b6), "add B6");
        List<AppColor> snapshot = List.copyOf(st.getSelectedColors());

        AppColor picked = PALETTE_SERVICE.resolve(b2.r, b2.g, b2.b);
        eq(b2, picked, "palette click resolves palette preset via AppColor.rgb");
        st.setMainColor(picked);
        eq(b2, st.getMainColor(), "palette click copies preset into main");
        eq(snapshot, st.getSelectedColors(), "palette click leaves selected list untouched");

        AppColor fromList = st.getSelectedColors().get(1);
        st.setMainColor(fromList);
        eq(b2, st.getMainColor(), "selected swatch click copies its color to main");
        eq(snapshot, st.getSelectedColors(), "selected swatch itself stays unchanged");

        for (int i = 0; i < 3; i++) {
            st.setMainColor(PALETTE_SERVICE.resolve(10 + i, 20 + i, 30 + i));
        }
        AppColor edited = PALETTE_SERVICE.resolve(17, 34, 51);
        st.setMainColor(edited);
        eq(edited, st.getMainColor(), "picker edit updates main");
        eq(snapshot, st.getSelectedColors(), "picker edit never mutates selected list");
        eq(a1, st.getSelectedColors().get(0), "first selected swatch keeps preset");
        eq(b2, st.getSelectedColors().get(1), "second selected swatch keeps preset");
        eq(b6, st.getSelectedColors().get(2), "third selected swatch keeps preset");

        eq("#8CE6FF", PALETTE_SERVICE.findByRgb(a1.r, a1.g, a1.b).hex(), "palette A1 unchanged");
        eq("#FF7E4A", PALETTE_SERVICE.findByRgb(b2.r, b2.g, b2.b).hex(), "palette B2 unchanged");
        eq("#9628D2", PALETTE_SERVICE.findByRgb(b6.r, b6.g, b6.b).hex(), "palette B6 unchanged");
        for (AppColor p : PALETTE_SERVICE.all()) {
            eq(p, PALETTE_SERVICE.resolve(p.r, p.g, p.b), "palette preset immutable and resolvable: " + p.code);
        }

        check(st.addSelected(st.getMainColor()), "add current main color to list");
        eq(4, st.getSelectedColors().size(), "list grows by one");
        eq(edited, st.getSelectedColors().get(3), "added main color at the end");
        check(!st.addSelected(PALETTE_SERVICE.resolve(edited.r, edited.g, edited.b)), "duplicate main rejected");
        eq(snapshot, st.getSelectedColors().subList(0, 3), "previous swatches unchanged after add");

        st.removeSelected(1);
        eq(edited, st.getMainColor(), "removing selected swatch does not change main");
        st.clearSelected();
        eq(edited, st.getMainColor(), "clearing list does not change main");
    }

    @SuppressWarnings("unchecked")
    private static void testImmediatePersist() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-persist-");
        try {
            Path file = dir.resolve("colors.json");
            ColorState st = new ColorState(PALETTE_SERVICE.all().get(0));
            save(st, file);
            save(st, file);
            Map<String, Object> root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            eq("#8CE6FF", ((Map<String, Object>) root.get("main_color")).get("hex"), "initial save main");
            eq(0, ((List<Object>) root.get("selected_colors")).size(), "initial save selected empty");
            eq(0, ((List<Object>) root.get("palette")).size(), "palette empty in JSON");

            st.setMainColor(PALETTE_SERVICE.resolve(255, 126, 74));
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            eq("#FF7E4A", ((Map<String, Object>) root.get("main_color")).get("hex"), "main edit persisted immediately");
            eq("B2", ((Map<String, Object>) root.get("main_color")).get("code"), "palette code resolved in JSON");

            st.addSelected(PALETTE_SERVICE.all().get(0));
            st.addSelected(PALETTE_SERVICE.all().get(11));
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            List<Object> selected = (List<Object>) root.get("selected_colors");
            eq(2, selected.size(), "added colors persisted immediately");
            eq("#8CE6FF", ((Map<String, Object>) selected.get(0)).get("hex"), "first added color in JSON");
            eq("#9628D2", ((Map<String, Object>) selected.get(1)).get("hex"), "second added color in JSON");

            st.setMainColor(PALETTE_SERVICE.resolve(1, 2, 3));
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            eq("#010203", ((Map<String, Object>) root.get("main_color")).get("hex"), "picker edit persisted immediately");
            selected = (List<Object>) root.get("selected_colors");
            eq("#8CE6FF", ((Map<String, Object>) selected.get(0)).get("hex"), "selected kept after main edit in JSON");

            st.moveUp(1);
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            selected = (List<Object>) root.get("selected_colors");
            eq("#9628D2", ((Map<String, Object>) selected.get(0)).get("hex"), "move persisted immediately");

            st.removeSelected(0);
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            selected = (List<Object>) root.get("selected_colors");
            eq(1, selected.size(), "remove persisted immediately");
            eq("#8CE6FF", ((Map<String, Object>) selected.get(0)).get("hex"), "remaining color in JSON");

            st.clearSelected();
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            eq(0, ((List<Object>) root.get("selected_colors")).size(), "clear persisted immediately");
            eq(Boolean.TRUE, ((Map<String, Object>) root.get("cycle")).get("fallback_to_main_color"), "fallback flag");
            eq(0, ((List<Object>) root.get("palette")).size(), "palette still empty after edits");
        } finally {
            deleteTree(dir);
        }
    }

    private static void testHsvConversionAndHuePreservation() {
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

        ColorPickerPanel panel = new ColorPickerPanel(PALETTE_SERVICE.resolve(248, 38, 142));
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
    }

    @SuppressWarnings("unchecked")
    private static void testJsonRoundTrip() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-rt-");
        try {
            Path file = dir.resolve("sub").resolve("colors.json");
            ColorState st = new ColorState(PALETTE_SERVICE.all().get(6)); // main B1
            st.addSelected(PALETTE_SERVICE.all().get(0));  // A1
            st.addSelected(PALETTE_SERVICE.all().get(7));  // B2
            st.addSelected(PALETTE_SERVICE.all().get(11)); // B6
            Path saved = save(st, file);
            eq(file.toAbsolutePath().normalize(), saved, "saved path");
            check(Files.exists(saved), "file exists");
            String text = Files.readString(saved, StandardCharsets.UTF_8);
            check(text.contains("\"window_count\": 44"), "json has window_count 44");
            check(text.contains("\"schema_version\": \"1.0\""), "json has schema_version");
            check(text.contains("\"assignment\""), "json has assignment");
            check(text.contains("\"вставка_угол_4_окно_11\""), "json has last model name");
            check(text.contains("\"Малина\""), "json keeps Cyrillic readable");

            Object parsed = Json.parse(text);
            check(parsed instanceof Map, "root is object");
            Map<String, Object> root = (Map<String, Object>) parsed;
            eq("macstudio.colorpicker.colors", root.get("schema"), "schema");
            eq("1.0", root.get("schema_version"), "schema_version");
            eq(44, ((Number) root.get("window_count")).intValue(), "window_count");
            check(root.get("date") instanceof String d && d.matches("\\d{4}-\\d{2}-\\d{2}"), "date YYYY-MM-DD");
            check(root.get("saved_at") instanceof String s && s.contains("T"), "saved_at ISO datetime");
            check(root.get("numbering") instanceof String n && n.contains("Угол 1") && n.contains("окна 34..44"), "numbering text");

            check(root.containsKey("palette"), "palette key present");
            check(root.get("palette") instanceof List<?>, "palette is array");
            List<Object> palette = (List<Object>) root.get("palette");
            eq(0, palette.size(), "palette is empty in saved JSON");
            check(text.contains("\"palette\": []"), "json has palette: []");
            Map<String, Object> main = (Map<String, Object>) root.get("main_color");
            eq(List.of(248, 38, 142), main.get("rgb"), "main rgb");
            eq("#F8268E", main.get("hex"), "main hex");
            eq("B1", main.get("code"), "main code");
            eq("Малина", main.get("name"), "main name");

            List<Object> selected = (List<Object>) root.get("selected_colors");
            eq(3, selected.size(), "selected nodes");
            String[] expectedHex = {"#8CE6FF", "#FF7E4A", "#9628D2"};
            for (int i = 0; i < 3; i++) {
                Map<String, Object> node = (Map<String, Object>) selected.get(i);
                eq(i + 1, ((Number) node.get("position")).intValue(), "position " + i);
                eq(expectedHex[i], node.get("hex"), "selected hex " + i);
                check(node.get("rgb") instanceof List<?> l && l.size() == 3, "selected rgb list " + i);
            }

            Map<String, Object> cycle = (Map<String, Object>) root.get("cycle");
            eq(3, ((Number) cycle.get("length")).intValue(), "cycle length");
            eq(Boolean.FALSE, cycle.get("fallback_to_main_color"), "no fallback with selected colors");

            List<Object> assignment = (List<Object>) root.get("assignment");
            eq(44, assignment.size(), "assignment nodes");
            Pattern hexPattern = Pattern.compile("#[0-9A-F]{6}");
            List<AppColor> cycleColors = List.of(PALETTE_SERVICE.all().get(0), PALETTE_SERVICE.all().get(7), PALETTE_SERVICE.all().get(11));
            for (int w = 1; w <= 44; w++) {
                Map<String, Object> node = (Map<String, Object>) assignment.get(w - 1);
                eq(w, ((Number) node.get("window")).intValue(), "window node " + w);
                int corner = (w - 1) / 11 + 1;
                int inCorner = (w - 1) % 11 + 1;
                eq(corner, ((Number) node.get("corner")).intValue(), "corner node " + w);
                eq(inCorner, ((Number) node.get("window_in_corner")).intValue(), "in corner node " + w);
                eq(String.format("вставка_угол_%d_окно_%02d", corner, inCorner), node.get("model"), "model node " + w);
                int idx = (w - 1) % 3;
                eq(idx, ((Number) node.get("color_index_in_cycle")).intValue(), "index node " + w);
                AppColor expected = cycleColors.get(idx);
                eq(List.of(expected.r, expected.g, expected.b), node.get("rgb"), "rgb node " + w);
                check(node.get("hex") instanceof String hex && hexPattern.matcher(hex).matches(), "hex format node " + w);
                eq(expected.hex(), node.get("hex"), "hex node " + w);
            }

            ColorState loaded = load(saved);
            check(loaded != null, "loaded state");
            eq(st.getMainColor(), loaded.getMainColor(), "loaded main color");
            eq(st.getSelectedColors(), loaded.getSelectedColors(), "loaded selected colors");
            List<Assignment.Entry> expectedEntries = st.assignment();
            List<Assignment.Entry> loadedEntries = loaded.assignment();
            eq(expectedEntries.size(), loadedEntries.size(), "loaded assignment size");
            for (int i = 0; i < expectedEntries.size(); i++) {
                eq(expectedEntries.get(i), loadedEntries.get(i), "loaded assignment at " + i);
            }
        } finally {
            deleteTree(dir);
        }
    }

    @SuppressWarnings("unchecked")
    private static void testJsonFallback() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-fb-");
        try {
            Path file = dir.resolve("colors.json");
            ColorState st = new ColorState(PALETTE_SERVICE.all().get(7)); // B2 Коралл
            Path saved = save(st, file);
            Map<String, Object> root = (Map<String, Object>) Json.parse(Files.readString(saved, StandardCharsets.UTF_8));
            Map<String, Object> cycle = (Map<String, Object>) root.get("cycle");
            eq(1, ((Number) cycle.get("length")).intValue(), "fallback cycle length");
            eq(Boolean.TRUE, cycle.get("fallback_to_main_color"), "fallback flag");
            eq("main_color", cycle.get("source"), "fallback source");
            check(root.get("palette") instanceof List<?>, "palette is array in fallback JSON");
            List<Object> paletteNodes = (List<Object>) root.get("palette");
            eq(0, paletteNodes.size(), "palette empty in fallback JSON");
            List<Object> selected = (List<Object>) root.get("selected_colors");
            eq(0, selected.size(), "selected empty");
            List<Object> assignment = (List<Object>) root.get("assignment");
            eq(44, assignment.size(), "fallback assignment size");
            for (int w = 1; w <= 44; w++) {
                Map<String, Object> node = (Map<String, Object>) assignment.get(w - 1);
                eq(List.of(255, 126, 74), node.get("rgb"), "fallback rgb at " + w);
                eq("#FF7E4A", node.get("hex"), "fallback hex at " + w);
                eq(0, ((Number) node.get("color_index_in_cycle")).intValue(), "fallback index at " + w);
            }
            ColorState loaded = load(saved);
            eq(PALETTE_SERVICE.all().get(7), loaded.getMainColor(), "fallback loaded main");
            eq(0, loaded.getSelectedColors().size(), "fallback loaded selected");
            eq(1, loaded.cycleLength(), "fallback loaded cycle length");
        } finally {
            deleteTree(dir);
        }
    }

    @SuppressWarnings("unchecked")
    private static void testCustomColorsJson() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-custom-");
        try {
            Path file = dir.resolve("colors.json");
            ColorState st = new ColorState(PALETTE_SERVICE.resolve(10, 20, 30));
            st.addSelected(PALETTE_SERVICE.resolve(11, 22, 33));
            st.addSelected(PALETTE_SERVICE.all().get(0));
            Path saved = save(st, file);
            Map<String, Object> root = (Map<String, Object>) Json.parse(Files.readString(saved, StandardCharsets.UTF_8));
            Map<String, Object> main = (Map<String, Object>) root.get("main_color");
            eq("#0A141E", main.get("hex"), "custom main hex");
            eq("Пользовательский", main.get("name"), "custom main name");
            eq(null, main.get("code"), "custom main code null");
            List<Object> selected = (List<Object>) root.get("selected_colors");
            Map<String, Object> first = (Map<String, Object>) selected.get(0);
            eq("#0B1621", first.get("hex"), "custom selected hex");
            eq("Пользовательский", first.get("name"), "custom selected name");
            Map<String, Object> second = (Map<String, Object>) selected.get(1);
            eq("A1", second.get("code"), "palette selected keeps code");
            ColorState loaded = load(saved);
            eq(10, loaded.getMainColor().r, "custom loaded r");
            eq(20, loaded.getMainColor().g, "custom loaded g");
            eq(30, loaded.getMainColor().b, "custom loaded b");
            eq(PALETTE_SERVICE.resolve(11, 22, 33), loaded.getSelectedColors().get(0), "custom selected loaded");
            eq(PALETTE_SERVICE.all().get(0), loaded.getSelectedColors().get(1), "palette selected loaded");
        } finally {
            deleteTree(dir);
        }
    }

    @SuppressWarnings("unchecked")
    private static void testLegacyPaletteJson() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-legacy-");
        try {
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("schema", ColorJsonMapper.SCHEMA);
            root.put("schema_version", ColorJsonMapper.SCHEMA_VERSION);
            List<Object> legacyPalette = new ArrayList<>();
            for (AppColor c : PALETTE_SERVICE.all()) {
                Map<String, Object> node = new LinkedHashMap<>();
                node.put("code", c.code);
                node.put("name", c.displayName());
                node.put("rgb", List.of(c.r, c.g, c.b));
                node.put("hex", c.hex());
                legacyPalette.add(node);
            }
            root.put("palette", legacyPalette);
            Map<String, Object> main = new LinkedHashMap<>();
            main.put("code", "B1");
            main.put("name", "Малина");
            main.put("rgb", List.of(248, 38, 142));
            main.put("hex", "#F8268E");
            root.put("main_color", main);
            List<Object> sel = new ArrayList<>();
            Map<String, Object> first = new LinkedHashMap<>();
            first.put("position", 1);
            first.put("code", "A1");
            first.put("name", "Ледяной голубой");
            first.put("rgb", List.of(140, 230, 255));
            first.put("hex", "#8CE6FF");
            sel.add(first);
            Map<String, Object> second = new LinkedHashMap<>();
            second.put("position", 2);
            second.put("code", "B1");
            second.put("name", "Малина");
            second.put("rgb", List.of(248, 38, 142));
            second.put("hex", "#F8268E");
            sel.add(second);
            Map<String, Object> third = new LinkedHashMap<>();
            third.put("position", 3);
            third.put("code", null);
            third.put("name", "Пользовательский");
            third.put("rgb", List.of(11, 22, 33));
            third.put("hex", "#0B1621");
            sel.add(third);
            root.put("selected_colors", sel);

            Path file = dir.resolve("legacy_colors.json");
            Files.writeString(file, Json.stringify(root), StandardCharsets.UTF_8);
            ColorState loaded = load(file);
            check(loaded != null, "legacy file loaded");
            eq(PALETTE_SERVICE.all().get(6), loaded.getMainColor(), "legacy main loaded");
            eq(3, loaded.getSelectedColors().size(), "legacy selected loaded");
            eq(PALETTE_SERVICE.all().get(0), loaded.getSelectedColors().get(0), "legacy first selected");
            eq(PALETTE_SERVICE.all().get(6), loaded.getSelectedColors().get(1), "legacy palette selected");
            eq(PALETTE_SERVICE.resolve(11, 22, 33), loaded.getSelectedColors().get(2), "legacy custom selected");
            eq(1, loaded.activeIndexForMain(), "legacy active index matches main at position 2");

            Path resaved = save(loaded, dir.resolve("resaved.json"));
            Map<String, Object> resavedRoot = (Map<String, Object>) Json.parse(
                    Files.readString(resaved, StandardCharsets.UTF_8));
            check(((List<Object>) resavedRoot.get("palette")).isEmpty(), "resaved palette is empty");
        } finally {
            deleteTree(dir);
        }
    }

    private static void testJsonParser() {
        Map<String, Object> obj = new LinkedHashMap<>();
        obj.put("строка", "Кавычки \" и \\ слэш, перевод\nстроки, таб\t, юникод \u00A9");
        obj.put("числа", List.of(0, -1, 255, 3.5, 1e3));
        obj.put("да/нет", Boolean.TRUE);
        obj.put("пусто", null);
        obj.put("вложенный", Map.of("массив", List.of(1, 2, 3)));
        String text = Json.stringify(obj);
        @SuppressWarnings("unchecked")
        Map<String, Object> back = (Map<String, Object>) Json.parse(text);
        eq(obj.get("строка"), back.get("строка"), "string roundtrip");
        eq("Кавычки \" и \\ слэш, перевод\nстроки, таб\t, юникод \u00A9", back.get("строка"), "exact string");
        eq(Boolean.TRUE, back.get("да/нет"), "boolean");
        check(back.containsKey("пусто") && back.get("пусто") == null, "null value");
        check(Json.parse("{\"a\":[1,2,{\"b\":true}]}") instanceof Map, "valid parse");
        boolean thrown = false;
        try {
            Json.parse("{\"a\": }");
        } catch (IllegalArgumentException ex) {
            thrown = true;
        }
        check(thrown, "invalid JSON must throw");
        thrown = false;
        try {
            Json.parse("");
        } catch (IllegalArgumentException ex) {
            thrown = true;
        }
        check(thrown, "empty JSON must throw");
    }

    private static void testOutputPath() {
        String cwd = System.getProperty("user.dir");
        Path defaultPath = OutputPathResolver.resolveDefault();
        check(defaultPath.isAbsolute(), "default output path is absolute");
        if (System.getenv("COLOR_PICKER_OUT") == null) {
            eq(Path.of(cwd).resolve("colors.json").toAbsolutePath().normalize(), defaultPath, "default path under cwd");
        }
        Path p1 = OutputPathResolver.normalizeTarget(Path.of("C:", "temp", "my_colors.json"));
        eq("my_colors.json", p1.getFileName().toString(), "json file name kept");
        Path p2 = OutputPathResolver.normalizeTarget(Path.of("C:", "temp", "colorPicker"));
        eq("colors.json", p2.getFileName().toString(), "directory gets colors.json");
        eq("colorPicker", p2.getParent().getFileName().toString(), "directory kept as parent");
    }

    private static void deleteTree(Path dir) throws IOException {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        }
    }
}
