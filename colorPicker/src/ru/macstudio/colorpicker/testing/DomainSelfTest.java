package ru.macstudio.colorpicker.testing;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import ru.macstudio.colorpicker.data.palette.BuiltInPaletteSource;
import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.HslColor;
import ru.macstudio.colorpicker.domain.model.HsvColor;
import ru.macstudio.colorpicker.domain.model.SwatchSelection;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;
import ru.macstudio.colorpicker.domain.service.AssignmentService;
import ru.macstudio.colorpicker.domain.service.ColorSelectionService;
import ru.macstudio.colorpicker.domain.service.PaletteService;

/** Проверки доменного слоя: палитра/цвета, циклы, состояние и выделение, сервисы. */
public final class DomainSelfTest extends TestSuite {
    private static final PaletteService PALETTE_SERVICE = new PaletteService(new BuiltInPaletteSource());

    public DomainSelfTest(TestRecorder recorder) {
        super(recorder);
    }

    public void run() {
        test("palette has 24 colors in Cyberpunk/Wildberries/Azure/Spring groups, RGB/HEX consistent", this::testPalette);
        test("window numbering 1..44 maps to 4 corners x 11 windows and model names", this::testNumbering);
        test("3 colors / 10 windows repeat 1,2,3,1,2,3,1,2,3,1", this::testCycleThreeColorsTenWindows);
        test("3 colors / 44 windows: cyclic indices and counts 15/15/14", this::testCycleThreeColors44Windows);
        test("5 colors / 44 windows: color_index_in_cycle = (N-1) mod 5", this::testCycleFiveColors);
        test("single selected color fills all 44 windows", this::testSingleColor);
        test("empty selected list falls back to main color as a 1-color cycle", this::testFallbackToMain);
        test("state: duplicate rejection, remove, move up/down, clear, replace", this::testStateOperations);
        test("state: setSelected by index allows duplicates, bounds; active index rule", this::testSetSelectedAndActiveIndex);
        test("selection: none by default; main/small mutually exclusive; palette clears; move/remove rules", this::testSelection);
        test("state selection aggregate: palette clears, add keeps, move/remove/clear rules", this::testStateSelection);
        test("independence: main edits never mutate selected swatches or palette presets", this::testMainIndependence);
        test("HSL math: primaries, gray/black/white bounds, round-trip, HSL<->HSV hue preservation", this::testHslColor);
        test("services: palette/assignment/selection use cases, slot edit targets selected slot", this::testServices);
    }

    private void testPalette() {
        eq(24, PALETTE_SERVICE.all().size(), "palette size");
        eq(4, PALETTE_SERVICE.groups().size(), "group count");
        for (ru.macstudio.colorpicker.domain.model.PaletteGroup g : PALETTE_SERVICE.groups()) {
            eq(6, g.colors().size(), "group " + g.code() + " size");
        }
        eq("Киберпанк 2077", PALETTE_SERVICE.groups().get(0).title(), "group A title");
        eq("Wildberries", PALETTE_SERVICE.groups().get(1).title(), "group B title");
        eq("Лазурные оттенки", PALETTE_SERVICE.groups().get(2).title(), "group C title");
        eq("Весенние свежие", PALETTE_SERVICE.groups().get(3).title(), "group D title");
        java.util.Set<Integer> rgbKeys = new java.util.HashSet<>();
        java.util.Set<String> codes = new java.util.HashSet<>();
        String[][] expected = {
                {"A1", "Неон жёлтый", "252", "238", "10", "#FCEE0A"},
                {"A2", "Кибер-циан", "0", "240", "255", "#00F0FF"},
                {"A3", "Неон маджента", "255", "42", "109", "#FF2A6D"},
                {"A4", "Неон фиолетовый", "176", "38", "255", "#B026FF"},
                {"A5", "Неон зелёный", "0", "255", "156", "#00FF9C"},
                {"A6", "Неон оранжевый", "255", "107", "0", "#FF6B00"},
                {"B1", "Фиолетовый WB", "72", "17", "115", "#481173"},
                {"B2", "Маджента WB", "203", "17", "171", "#CB11AB"},
                {"B3", "Ягодный розовый", "255", "46", "154", "#FF2E9A"},
                {"B4", "Сиреневая упаковка", "168", "85", "247", "#A855F7"},
                {"B5", "Брусничный", "214", "51", "108", "#D6336C"},
                {"B6", "Светлая сирень", "233", "200", "255", "#E9C8FF"},
                {"C1", "Лазурный", "0", "127", "255", "#007FFF"},
                {"C2", "Светло-лазурный", "63", "169", "245", "#3FA9F5"},
                {"C3", "Небесно-лазурный", "110", "198", "255", "#6EC6FF"},
                {"C4", "Бледно-лазурный", "179", "229", "252", "#B3E5FC"},
                {"C5", "Глубокий лазурный", "30", "111", "168", "#1E6FA8"},
                {"C6", "Лазурная бирюза", "0", "168", "204", "#00A8CC"},
                {"D1", "Весенняя зелень", "126", "217", "87", "#7ED957"},
                {"D2", "Свежая мята", "124", "245", "192", "#7CF5C0"},
                {"D3", "Свежий лимон", "239", "255", "107", "#EFFF6B"},
                {"D4", "Яблочный", "168", "224", "99", "#A8E063"},
                {"D5", "Весенний цвет", "255", "183", "213", "#FFB7D5"},
                {"D6", "Свежая аква", "107", "240", "224", "#6BF0E0"}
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
            eq(c, PALETTE_SERVICE.resolve(c.r, c.g, c.b), "resolve must return palette entry for " + c.code);
            eq(c, PALETTE_SERVICE.fromHex(c.hex()), "fromHex roundtrip for " + c.code);
        }
        AppColor custom = PALETTE_SERVICE.resolve(1, 2, 3);
        check(!custom.isPalette(), "custom color must not be palette");
        eq("Пользовательский", custom.displayName(), "custom name");
        eq("#010203", custom.hex(), "custom hex");
        eq(PALETTE_SERVICE.all().get(0), PALETTE_SERVICE.defaultColor(), "default color is A1");
        eq(null, PALETTE_SERVICE.fromHex("not-hex"), "invalid hex -> null");
    }

    private void testNumbering() {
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

    private void testCycleThreeColorsTenWindows() {
        AppColor c0 = PALETTE_SERVICE.all().get(6);
        AppColor c1 = PALETTE_SERVICE.all().get(0);
        AppColor c2 = PALETTE_SERVICE.all().get(11);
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

    private void testCycleThreeColors44Windows() {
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

    private void testCycleFiveColors() {
        List<AppColor> cycle = List.of(PALETTE_SERVICE.all().get(0), PALETTE_SERVICE.all().get(1),
                PALETTE_SERVICE.all().get(6), PALETTE_SERVICE.all().get(7), PALETTE_SERVICE.all().get(11));
        List<Assignment.Entry> entries = Assignment.assign(cycle, PALETTE_SERVICE.all().get(4));
        eq(5, Assignment.cycleLength(cycle), "cycle length");
        for (int w = 1; w <= 44; w++) {
            eq((w - 1) % 5, entries.get(w - 1).colorIndexInCycle(), "5-color index at window " + w);
            eq(cycle.get((w - 1) % 5), entries.get(w - 1).color(), "5-color at window " + w);
        }
    }

    private void testSingleColor() {
        List<AppColor> cycle = List.of(PALETTE_SERVICE.all().get(6));
        List<Assignment.Entry> entries = Assignment.assign(cycle, PALETTE_SERVICE.all().get(0));
        for (Assignment.Entry e : entries) {
            eq(0, e.colorIndexInCycle(), "single color index");
            eq(cycle.get(0), e.color(), "single color");
        }
    }

    private void testFallbackToMain() {
        AppColor main = PALETTE_SERVICE.all().get(7);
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

    private void testStateOperations() {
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

    private void testSetSelectedAndActiveIndex() {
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

    private void testSelection() {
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

    private void testStateSelection() {
        AppColor a = PALETTE_SERVICE.all().get(0);
        AppColor b = PALETTE_SERVICE.all().get(7);
        AppColor c = PALETTE_SERVICE.all().get(11);
        ColorState st = new ColorState(PALETTE_SERVICE.all().get(6));
        eq(SwatchSelection.Kind.NONE, st.selectionKind(), "start none");
        st.addSelected(a);
        st.addSelected(b);
        st.addSelected(c);
        check(st.isFallback() == false, "list not empty");
        eq(SwatchSelection.Kind.NONE, st.selectionKind(), "add keeps none");
        st.selectSmall(1);
        eq(1, st.smallSelectedIndex(), "select small");
        st.moveUp(1);
        eq(0, st.smallSelectedIndex(), "selection follows moveUp");
        st.moveDown(0);
        eq(1, st.smallSelectedIndex(), "selection follows moveDown");
        st.selectMain();
        check(st.isMainSelected(), "main selected");
        check(st.smallSelectedIndex() == -1, "no small with main");
        st.selectSmall(2);
        st.removeSelected(2);
        eq(SwatchSelection.Kind.NONE, st.selectionKind(), "removed selected small -> none");
        st.selectSmall(1);
        st.removeSelected(0);
        eq(0, st.smallSelectedIndex(), "remove earlier shifts");
        st.selectSmall(0);
        st.clearSelected();
        eq(SwatchSelection.Kind.NONE, st.selectionKind(), "clear clears small");
        st.selectMain();
        st.clearSelected();
        check(st.isMainSelected(), "clear keeps main selected");
        st.onPaletteClick();
        eq(SwatchSelection.Kind.NONE, st.selectionKind(), "palette click clears");
    }

    private void testMainIndependence() {
        AppColor a1 = PALETTE_SERVICE.all().get(0);
        AppColor b2 = PALETTE_SERVICE.all().get(7);
        AppColor b6 = PALETTE_SERVICE.all().get(11);
        ColorState st = new ColorState(PALETTE_SERVICE.all().get(6));
        check(st.addSelected(a1), "add A1");
        check(st.addSelected(b2), "add B2");
        check(st.addSelected(b6), "add B6");
        List<AppColor> snapshot = List.copyOf(st.getSelectedColors());

        AppColor picked = PALETTE_SERVICE.resolve(b2.r, b2.g, b2.b);
        eq(b2, picked, "palette click resolves palette preset via PaletteService");
        st.setMainColor(picked);
        eq(b2, st.getMainColor(), "palette click copies preset into main");
        eq(snapshot, st.getSelectedColors(), "palette click leaves selected list untouched");

        AppColor fromList = st.getSelectedColors().get(1);
        st.setMainColor(fromList);
        eq(b2, st.getMainColor(), "copying swatch color to main");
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

        eq("#FCEE0A", PALETTE_SERVICE.findByRgb(a1.r, a1.g, a1.b).hex(), "palette A1 unchanged");
        eq("#CB11AB", PALETTE_SERVICE.findByRgb(b2.r, b2.g, b2.b).hex(), "palette B2 unchanged");
        eq("#E9C8FF", PALETTE_SERVICE.findByRgb(b6.r, b6.g, b6.b).hex(), "palette B6 unchanged");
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

    private void testHslColor() {
        int[][] primaries = {
                {0, 255, 0, 0},
                {60, 255, 255, 0},
                {120, 0, 255, 0},
                {180, 0, 255, 255},
                {240, 0, 0, 255},
                {300, 255, 0, 255}
        };
        for (int[] p : primaries) {
            int[] rgb = HslColor.hslToRgb(p[0], 1f, 0.5f);
            eq(p[1], rgb[0], "hslToRgb R hue " + p[0]);
            eq(p[2], rgb[1], "hslToRgb G hue " + p[0]);
            eq(p[3], rgb[2], "hslToRgb B hue " + p[0]);
        }
        int[] gray = HslColor.hslToRgb(210f, 0f, 0.5f);
        eq(128, gray[0], "gray R 128");
        eq(128, gray[1], "gray G 128");
        eq(128, gray[2], "gray B 128");
        int[] black = HslColor.hslToRgb(123f, 0.8f, 0f);
        eq(0, black[0] + black[1] + black[2], "lightness 0 -> black");
        int[] white = HslColor.hslToRgb(123f, 0.8f, 1f);
        eq(255, white[0], "lightness 1 -> white R");
        eq(255, white[1], "lightness 1 -> white G");
        eq(255, white[2], "lightness 1 -> white B");
        int[] clamped = HslColor.hslToRgb(400f, 5f, 1.5f);
        eq(255, clamped[0], "out-of-range saturation/lightness clamp");
        eq(255, clamped[1], "out-of-range clamped G");
        eq(255, clamped[2], "out-of-range clamped B");

        HslColor red = HslColor.fromRgb(255, 0, 0);
        eq(0f, red.hue(), "red hue");
        eq(1f, red.saturation(), "red saturation");
        eq(0.5f, red.lightness(), "red lightness");
        HslColor green = HslColor.fromRgb(0, 255, 0);
        eq(120f, green.hue(), "green hue");
        HslColor blue = HslColor.fromRgb(0, 0, 255);
        eq(240f, blue.hue(), "blue hue");
        HslColor midGray = HslColor.fromRgb(128, 128, 128);
        eq(0f, midGray.saturation(), "gray saturation 0");
        check(Math.abs(midGray.lightness() - 128f / 255f) < 1e-4f, "gray lightness 128/255");
        HslColor whiteC = HslColor.fromRgb(255, 255, 255);
        eq(0f, whiteC.saturation(), "white saturation 0");
        eq(1f, whiteC.lightness(), "white lightness 1");
        HslColor blackC = HslColor.fromRgb(0, 0, 0);
        eq(0f, blackC.saturation(), "black saturation 0");
        eq(0f, blackC.lightness(), "black lightness 0");
        HslColor clampedRgb = HslColor.fromRgb(-20, 400, 128);
        eq(HslColor.fromRgb(0, 255, 128), clampedRgb, "fromRgb clamps channels to 0..255");
        check(clampedRgb.lightness() == 0.5f && clampedRgb.saturation() == 1f, "clamped RGB 0/255/128 -> l=0.5 s=1");

        float[] arr = HslColor.rgbToHsl(255, 0, 0);
        eq(0f, arr[0], "rgbToHsl hue");
        eq(1f, arr[1], "rgbToHsl saturation");
        eq(0.5f, arr[2], "rgbToHsl lightness");
        HslColor normalized = new HslColor(-30f, -0.5f, 1.5f);
        eq(330f, normalized.hue(), "hue normalized to [0,360)");
        eq(0f, normalized.saturation(), "saturation clamped low");
        eq(1f, normalized.lightness(), "lightness clamped high");
        eq(0f, new HslColor(360f, 0.5f, 0.5f).hue(), "hue 360 normalized to 0");

        for (AppColor c : PALETTE_SERVICE.all()) {
            HslColor hsl = HslColor.fromRgb(c.r, c.g, c.b);
            int[] back = hsl.toRgb();
            check(Math.abs(back[0] - c.r) <= 1 && Math.abs(back[1] - c.g) <= 1 && Math.abs(back[2] - c.b) <= 1,
                    "HSL round-trip " + c.code + " -> " + back[0] + "," + back[1] + "," + back[2]);
            HsvColor backHsv = hsl.toHsv();
            int[] viaHsv = backHsv.toRgb();
            check(Math.abs(viaHsv[0] - c.r) <= 2 && Math.abs(viaHsv[1] - c.g) <= 2 && Math.abs(viaHsv[2] - c.b) <= 2,
                    "HSL->HSV->RGB round-trip " + c.code + " -> " + viaHsv[0] + "," + viaHsv[1] + "," + viaHsv[2]);
        }

        HslColor fromHsv = HslColor.fromHsv(new HsvColor(210f, 0.6f, 0.8f));
        check(Math.abs(fromHsv.hue() - 210f) < 1e-3f, "HSV->HSL hue");
        HsvColor back = fromHsv.toHsv();
        check(Math.abs(back.hue() - 210f) < 1e-3f, "HSL->HSV keeps hue");
        check(Math.abs(back.saturation() - 0.6f) < 1e-3f, "HSL->HSV round-trip saturation");
        check(Math.abs(back.value() - 0.8f) < 1e-3f, "HSL->HSV round-trip value");
        HslColor grayHsl = HslColor.fromHsv(new HsvColor(210f, 0f, 0.5f));
        eq(210f, grayHsl.hue(), "gray HSL keeps hue");
        eq(0f, grayHsl.saturation(), "gray HSL saturation 0");
        eq(0.5f, grayHsl.lightness(), "gray HSL lightness 0.5");
        HsvColor grayBack = grayHsl.toHsv();
        eq(210f, grayBack.hue(), "gray HSL->HSV keeps hue");
        eq(0f, grayBack.saturation(), "gray HSL->HSV saturation 0");
        eq(0.5f, grayBack.value(), "gray HSL->HSV value 0.5");
        eq(20f, HslColor.hueDistance(350f, 10f), "hue distance wraps around");
        eq(180f, HslColor.hueDistance(0f, 180f), "hue distance opposite");
        eq(0f, HslColor.hueDistance(45f, 45f), "hue distance same");
    }

    private void testServices() {
        AppColor a1 = PALETTE_SERVICE.all().get(0);
        AppColor b1 = PALETTE_SERVICE.all().get(6);
        AppColor b2 = PALETTE_SERVICE.all().get(7);

        FakeRepository repo = new FakeRepository();
        ColorSelectionService service = new ColorSelectionService(repo, PALETTE_SERVICE);
        ColorSelectionService.LoadResult absent = service.loadOrDefault();
        check(!absent.loadedExisting(), "missing file -> not loaded");
        eq(null, absent.errorMessage(), "missing file -> no error");
        eq(a1, service.state().getMainColor(), "default main A1");
        eq(SwatchSelection.Kind.NONE, service.state().selectionKind(), "default selection none");

        ColorState preloaded = new ColorState(b1);
        preloaded.addSelected(a1);
        preloaded.addSelected(b2);
        repo.loaded = preloaded;
        ColorSelectionService.LoadResult loaded = service.loadOrDefault();
        check(loaded.loadedExisting(), "existing state loaded");
        eq(b1, service.state().getMainColor(), "loaded main B1");
        eq(List.of(a1, b2), service.state().getSelectedColors(), "loaded selected");
        eq(SwatchSelection.Kind.NONE, service.state().selectionKind(), "loaded selection none");

        repo.loadError = "boom";
        ColorSelectionService.LoadResult failed = service.loadOrDefault();
        check(!failed.loadedExisting(), "load error -> not loaded");
        check(failed.errorMessage().contains("Не удалось прочитать") && failed.errorMessage().contains("boom"),
                "load error message: " + failed.errorMessage());
        eq(a1, service.state().getMainColor(), "load error -> default main");
        repo.loadError = null;

        repo.loaded = null;
        service.loadOrDefault();
        service.selectSmall(0);
        AppColor picked = service.copyPalettePreset(203, 17, 171);
        eq(b2, picked, "palette preset resolved");
        eq("B2", picked.code, "palette code preserved");
        eq(SwatchSelection.Kind.NONE, service.state().selectionKind(), "palette click clears selection");
        eq(b2, service.state().getMainColor(), "palette click sets main");

        service.state().addSelected(a1);
        service.state().addSelected(b2);
        service.state().clearSelection();
        service.setMainColor(b1);
        AppColor chosen = service.selectSmall(1);
        eq(b2, chosen, "selectSmall returns swatch color");
        eq(SwatchSelection.Kind.SMALL, service.state().selectionKind(), "small selection");
        eq(1, service.state().smallSelectedIndex(), "small index");
        eq(b1, service.state().getMainColor(), "small click does not copy to main");
        eq(a1, service.state().getSelectedColors().get(0), "other swatch unchanged");
        eq(1, service.editTargetIndex(), "edit target is selected small slot");
        eq(b2, service.editTargetColor(), "edit target color is selected swatch");

        AppColor customColor = AppColor.rgb(17, 34, 51);
        ColorSelectionService.SlotEdit smallEdit = service.editSelectedSlot(customColor);
        check(smallEdit.changed(), "selected slot edit changed");
        eq(1, smallEdit.slotIndex(), "edited slot index");
        eq("#112233", smallEdit.color().hex(), "edited slot hex");
        eq(b1, service.state().getMainColor(), "selected slot edit keeps main");
        eq(a1, service.state().getSelectedColors().get(0), "first swatch unchanged");
        eq(customColor, service.state().getSelectedColors().get(1), "selected slot updated only");
        eq(customColor, service.editTargetColor(), "edit target now edited color");
        ColorSelectionService.SlotEdit again = service.editSelectedSlot(customColor);
        check(!again.changed(), "same selected slot color not changed");

        service.selectMain();
        eq(-1, service.editTargetIndex(), "main selected -> edit target main");
        eq(b1, service.editTargetColor(), "main edit target color");
        ColorSelectionService.SlotEdit mainEdit = service.editSelectedSlot(customColor);
        check(mainEdit.changed(), "selected main edit changed");
        eq(-1, mainEdit.slotIndex(), "edited main slot index");
        eq(customColor, service.state().getMainColor(), "main slot updated");
        eq(List.of(a1, customColor), service.state().getSelectedColors(), "main edit keeps selected list");

        ColorSelectionService.ColorChange custom = service.setMainColor(AppColor.rgb(9, 8, 7));
        check(custom.changed(), "new main color changed");
        eq("#090807", custom.color().hex(), "custom main hex");
        ColorSelectionService.ColorChange same = service.setMainColor(AppColor.rgb(9, 8, 7));
        check(!same.changed(), "same color not changed");
        eq(List.of(a1, customColor), service.state().getSelectedColors(), "main edit keeps list");
        eq(SwatchSelection.Kind.MAIN, service.state().selectionKind(), "main edit keeps selection");

        // add / duplicate / move / remove / clear
        service.state().clearSelected();
        service.selectMain();
        ColorSelectionService.AddResult added = service.addCurrentToSelected();
        check(added.added(), "add current main");
        eq(1, added.position(), "added at position 1");
        check(service.state().isMainSelected(), "add keeps main selection");
        ColorSelectionService.AddResult dup = service.addCurrentToSelected();
        check(!dup.added(), "duplicate rejected");
        eq(0, dup.duplicateIndex(), "duplicate index 0");

        service.state().clearSelected();
        service.state().addSelected(a1);
        service.state().addSelected(b2);
        ColorSelectionService.MoveResult moved = service.moveSelected(0, 1);
        check(moved.moved(), "move down");
        eq(1, moved.targetIndex(), "target index");
        eq(a1, moved.color(), "moved color");
        eq(List.of(b2, a1), service.state().getSelectedColors(), "order after move");
        ColorSelectionService.MoveResult noMove = service.moveSelected(0, -1);
        check(!noMove.moved(), "move up at first is no-op");
        ColorSelectionService.MoveResult noMove2 = service.moveSelected(5, 1);
        check(!noMove2.moved(), "out of range move is no-op");

        AppColor removed = service.removeSelected(1);
        eq(a1, removed, "removed color");
        eq(List.of(b2), service.state().getSelectedColors(), "after remove");
        eq(null, service.removeSelected(7), "remove out of range -> null");
        eq(custom.color(), service.state().getMainColor(), "remove keeps main");

        service.save();
        eq(custom.color(), repo.savedState.getMainColor(), "save persists current main via port");
        eq(List.of(b2), repo.savedState.getSelectedColors(), "save persists selected via port");
        eq(1, repo.saves, "save called once");

        repo.saveError = "disk full";
        boolean thrown = false;
        try {
            service.save();
        } catch (StorageException ex) {
            thrown = ex.getMessage().contains("disk full");
        }
        check(thrown, "save error propagates StorageException");

        check(service.clearSelected(), "clear non-empty list");
        check(!service.clearSelected(), "second clear is no-op");
        eq(custom.color(), service.state().getMainColor(), "clear keeps main");
        eq("memory://colors.json", service.locationDescription(), "repository location description");
    }

    private static final class FakeRepository implements ColorStateRepository {
        ColorState loaded;
        String loadError;
        String saveError;
        ColorState savedState;
        int saves;

        @Override
        public Optional<ColorState> load() {
            if (loadError != null) {
                throw new StorageException(loadError);
            }
            return Optional.ofNullable(loaded);
        }

        @Override
        public void save(ColorState state) {
            if (saveError != null) {
                throw new StorageException(saveError);
            }
            savedState = state;
            saves++;
        }

        @Override
        public String locationDescription() {
            return "memory://colors.json";
        }
    }
}
