package ru.macstudio.colorpicker.testing;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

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
import ru.macstudio.colorpicker.domain.model.SpaceMouseSample;
import ru.macstudio.colorpicker.domain.model.SwatchSelection;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;
import ru.macstudio.colorpicker.domain.service.AssignmentHighlightPolicy;
import ru.macstudio.colorpicker.domain.service.AssignmentService;
import ru.macstudio.colorpicker.domain.service.ColorSelectionService;
import ru.macstudio.colorpicker.domain.service.HighlightPolicy;
import ru.macstudio.colorpicker.domain.service.HighlightService;
import ru.macstudio.colorpicker.domain.service.PaletteHighlightPolicy;
import ru.macstudio.colorpicker.domain.service.PaletteService;

/** Проверки доменного слоя: палитра/цвета, циклы, состояние и выделение, сервисы. */
public final class DomainSelfTest extends TestSuite {
    private static final PaletteService PALETTE_SERVICE = new PaletteService(new BuiltInPaletteSource(),
            new JsonDefaultColorSchemeSource());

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
        test("selection: none by default; main/small/new mutually exclusive; move/remove rules", this::testSelection);
        test("state selection aggregate: add keeps, move/remove/clear rules", this::testStateSelection);
        test("independence: main edits never mutate selected swatches or palette presets", this::testMainIndependence);
        test("HSL math: primaries, gray/black/white bounds, round-trip, HSL<->HSV hue preservation", this::testHslColor);
        test("pending NEW slot model: kind NEW, initial from last selected/main, duplicate commit allowed, reset rules", this::testPendingNewSlot);
        test("pending service: begin/edit/clear/commit, SlotEdit targets PENDING/MAIN/SELECTED, duplicates, resets", this::testPendingService);
        test("services: palette/assignment/selection use cases, slot edit targets selected slot", this::testServices);
        test("main color roles: 5 fixed roles in order, codes, Russian titles, glyphs, fromCode", this::testMainColorRoles);
        test("state: 5 independent role colors, map constructor, active/last role, BACKLIGHT fallback assignment", this::testMainRoleColorsIndependent);
        test("selection: MAIN(role) role-aware, active role remembered through SMALL/NEW/NONE", this::testRoleAwareSelection);
        test("pending initial: last selected, else active main role color (BACKLIGHT by default)", this::testPendingInitialActiveRole);
        test("service roles: selectMain(role), SlotEdit MAIN(role), per-role setMainColor, add active role", this::testServiceRoles);
        test("spacemouse sample: immutable, axes clamped to [-1,1], non-finite -> 0, buttons mask 2 bits", this::testSpaceMouseSample);
        test("highlight: HighlightState value object, palette/assignment policies, service merge", this::testHighlightPolicies);
        test("default color scheme: icon roles/cycle resolved to presets; fallback without scheme source", this::testDefaultColorScheme);
    }

    private void testDefaultColorScheme() {
        ru.macstudio.colorpicker.domain.model.DefaultColorScheme scheme = PALETTE_SERVICE.defaultScheme();
        check(scheme != null, "default scheme loaded from resource");
        eq(5, scheme.mainColors().size(), "default scheme defines all 5 roles");
        for (MainColorRole role : MainColorRole.values()) {
            AppColor color = scheme.mainColors().get(role);
            check(color != null, "role color present " + role.code());
            eq(PALETTE_SERVICE.resolve(color.r, color.g, color.b), color,
                    "scheme role resolved to palette preset or custom " + role.code());
        }
        eq(scheme.mainColors().get(MainColorRole.BACKLIGHT), PALETTE_SERVICE.defaultColor(),
                "PaletteService.defaultColor is scheme BACKLIGHT");
        ColorState state = scheme.createState();
        for (MainColorRole role : MainColorRole.values()) {
            eq(scheme.mainColors().get(role), state.getMainColor(role), "scheme state role " + role.code());
        }
        eq(scheme.selectedColors(), state.getSelectedColors(), "scheme state cycle");
        eq(MainColorRole.BACKLIGHT, state.activeMainRole(), "scheme state active BACKLIGHT");
        List<AppColor> effectiveCycle = scheme.selectedColors().isEmpty()
                ? List.of(scheme.mainColors().get(MainColorRole.BACKLIGHT)) : scheme.selectedColors();
        for (int w = 1; w <= Assignment.WINDOW_COUNT; w++) {
            AppColor expected = effectiveCycle.get((w - 1) % effectiveCycle.size());
            eq(expected, state.assignment().get(w - 1).color(), "scheme window " + w + " color");
        }

        AppColor a1 = PALETTE_SERVICE.all().get(0);
        PaletteService fallbackPalette = new PaletteService(new BuiltInPaletteSource(),
                new JsonDefaultColorSchemeSource("/assets/no_such_scheme.json"));
        eq(null, fallbackPalette.defaultScheme(), "missing scheme resource -> no default scheme");
        eq(a1, fallbackPalette.defaultColor(), "fallback default color A1 without scheme");
        ColorSelectionService fallbackService = new ColorSelectionService(new FakeRepository(), fallbackPalette);
        fallbackService.loadOrDefault();
        for (MainColorRole role : MainColorRole.values()) {
            eq(a1, fallbackService.state().getMainColor(role), "fallback role A1 " + role.code());
        }
        check(fallbackService.state().getSelectedColors().isEmpty(), "fallback cycle empty (legacy behavior)");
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
        eq(PALETTE_SERVICE.resolve(0, 240, 255), PALETTE_SERVICE.defaultColor(),
                "default color is BACKLIGHT A2 from icon scheme");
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
        s.selectNew();
        eq(SwatchSelection.Kind.NEW, s.kind(), "select new slot");
        check(!s.isMainSelected(), "new selection is not main");
        eq(-1, s.smallIndex(), "new selection has no small index");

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
        st.beginNewSlot();
        eq(SwatchSelection.Kind.NEW, st.selectionKind(), "select new slot in aggregate");
        st.clearSelection();
        eq(SwatchSelection.Kind.NONE, st.selectionKind(), "clear selection");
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

    private void testPendingNewSlot() {
        AppColor a1 = PALETTE_SERVICE.all().get(0);
        AppColor b1 = PALETTE_SERVICE.all().get(6);
        AppColor b2 = PALETTE_SERVICE.all().get(7);
        AppColor custom = AppColor.rgb(17, 34, 51);

        ColorState emptyList = new ColorState(a1);
        eq(SwatchSelection.Kind.NONE, emptyList.selectionKind(), "initial selection NONE");
        check(!emptyList.isNewSelected(), "not NEW initially");
        eq(null, emptyList.pendingColor(), "no pending color initially");
        AppColor pending = emptyList.beginNewSlot();
        eq(a1, pending, "empty list pending starts from main color");
        eq(SwatchSelection.Kind.NEW, emptyList.selectionKind(), "beginNewSlot sets kind NEW");
        check(emptyList.isNewSelected(), "isNewSelected true");
        check(!emptyList.isMainSelected(), "NEW is not MAIN");
        eq(-1, emptyList.smallSelectedIndex(), "NEW has no small index");
        eq(List.of(), emptyList.getSelectedColors(), "begin does not add list item");
        eq(a1, emptyList.getMainColor(), "begin keeps main color");
        emptyList.setPendingColor(custom);
        eq(custom, emptyList.pendingColor(), "edit pending color");
        eq(List.of(), emptyList.getSelectedColors(), "edit pending keeps list empty");
        eq(a1, emptyList.getMainColor(), "edit pending keeps main");
        AppColor committed = emptyList.commitPending();
        eq(custom, committed, "commit returns appended pending color");
        eq(List.of(custom), emptyList.getSelectedColors(), "commit adds pending color");
        eq(SwatchSelection.Kind.SMALL, emptyList.selectionKind(), "commit selects SMALL");
        eq(0, emptyList.smallSelectedIndex(), "commit selects last slot");
        check(!emptyList.isNewSelected(), "commit clears NEW");
        eq(null, emptyList.pendingColor(), "commit clears pending color");
        eq(a1, emptyList.getMainColor(), "commit keeps main");
        eq(null, emptyList.commitPending(), "commit without NEW returns null");

        emptyList.beginNewSlot();
        eq(custom, emptyList.pendingColor(), "non-empty list pending starts from previous/last element");
        emptyList.clearPending();
        eq(SwatchSelection.Kind.NONE, emptyList.selectionKind(), "cancel clears NEW selection");
        eq(null, emptyList.pendingColor(), "cancel clears pending");
        eq(List.of(custom), emptyList.getSelectedColors(), "cancel keeps list");
        eq(a1, emptyList.getMainColor(), "cancel keeps main");

        emptyList.beginNewSlot();
        emptyList.commitPending();
        eq(List.of(custom, custom), emptyList.getSelectedColors(), "commitPending allows duplicates");
        eq(1, emptyList.smallSelectedIndex(), "duplicate committed slot selected");

        ColorState withList = new ColorState(a1);
        withList.addSelected(b1);
        withList.addSelected(b2);
        eq(b2, withList.beginNewSlot(), "pending starts from last element b2 not main");
        withList.setPendingColor(b1);
        withList.commitPending();
        eq(List.of(b1, b2, b1), withList.getSelectedColors(), "commit appends edited pending color");
        eq(2, withList.smallSelectedIndex(), "edited pending slot selected");

        ColorState r1 = new ColorState(a1);
        r1.addSelected(b1);
        r1.addSelected(b2);
        r1.beginNewSlot();
        r1.selectMain();
        eq(SwatchSelection.Kind.MAIN, r1.selectionKind(), "selectMain resets pending to MAIN");
        eq(null, r1.pendingColor(), "selectMain clears pendingColor");

        ColorState r2 = new ColorState(a1);
        r2.addSelected(b1);
        r2.addSelected(b2);
        r2.beginNewSlot();
        r2.selectSmall(0);
        eq(SwatchSelection.Kind.SMALL, r2.selectionKind(), "selectSmall resets pending to SMALL");
        eq(null, r2.pendingColor(), "selectSmall clears pendingColor");

        ColorState r3 = new ColorState(a1);
        r3.addSelected(b1);
        r3.addSelected(b2);
        r3.beginNewSlot();
        r3.selectMain();
        eq(SwatchSelection.Kind.MAIN, r3.selectionKind(), "selectMain resets NEW to MAIN");
        eq(null, r3.pendingColor(), "selectMain clears pending");

        ColorState r4 = new ColorState(a1);
        r4.addSelected(b1);
        r4.addSelected(b2);
        r4.beginNewSlot();
        r4.clearSelection();
        eq(SwatchSelection.Kind.NONE, r4.selectionKind(), "clearSelection resets NEW");
        eq(null, r4.pendingColor(), "clearSelection clears pending");

        ColorState r5 = new ColorState(a1);
        r5.addSelected(b1);
        r5.addSelected(b2);
        r5.beginNewSlot();
        check(!r5.addSelected(b2), "duplicate addSelected still returns false");
        eq(SwatchSelection.Kind.NONE, r5.selectionKind(), "duplicate add resets pending selection");
        eq(null, r5.pendingColor(), "duplicate add clears pendingColor");

        ColorState r6 = new ColorState(a1);
        r6.addSelected(b1);
        r6.addSelected(b2);
        r6.beginNewSlot();
        check(r6.moveUp(1), "move valid");
        eq(null, r6.pendingColor(), "moveUp clears pending");
        eq(SwatchSelection.Kind.NONE, r6.selectionKind(), "moveUp resets NEW to NONE");
        eq(List.of(b2, b1), r6.getSelectedColors(), "moveUp reorders list");
        r6.beginNewSlot();
        check(r6.moveDown(0), "moveDown valid");
        eq(null, r6.pendingColor(), "moveDown clears pending");

        ColorState r7 = new ColorState(a1);
        r7.addSelected(b1);
        r7.addSelected(b2);
        r7.beginNewSlot();
        eq(b1, r7.removeSelected(0), "remove valid");
        eq(null, r7.pendingColor(), "removeSelected clears pending");
        eq(SwatchSelection.Kind.NONE, r7.selectionKind(), "remove resets NEW to NONE");
        eq(List.of(b2), r7.getSelectedColors(), "remove drops item");

        ColorState r8 = new ColorState(a1);
        r8.addSelected(b1);
        r8.addSelected(b2);
        r8.beginNewSlot();
        r8.clearSelected();
        eq(null, r8.pendingColor(), "clearSelected clears pending");
        eq(SwatchSelection.Kind.NONE, r8.selectionKind(), "clearSelected resets NEW");
        check(r8.getSelectedColors().isEmpty(), "clearSelected empties list");

        ColorState r9 = new ColorState(a1);
        r9.addSelected(b1);
        r9.addSelected(b2);
        r9.beginNewSlot();
        r9.replaceSelected(List.of(b1));
        eq(null, r9.pendingColor(), "replaceSelected clears pending");
        eq(SwatchSelection.Kind.NONE, r9.selectionKind(), "replaceSelected resets NEW");

        SwatchSelection direct = new SwatchSelection();
        direct.selectNew();
        check(direct.isNewSelected(), "SwatchSelection selectNew");
        direct.selectMain();
        eq(SwatchSelection.Kind.MAIN, direct.kind(), "SwatchSelection selectMain replaces NEW");
        direct.selectNew();
        direct.onClear();
        eq(SwatchSelection.Kind.NONE, direct.kind(), "SwatchSelection onClear clears NEW");
    }

    private void testPendingService() {
        AppColor a1 = PALETTE_SERVICE.all().get(0);
        AppColor b2 = PALETTE_SERVICE.all().get(7);
        FakeRepository repo = new FakeRepository();
        ColorSelectionService service = new ColorSelectionService(repo, PALETTE_SERVICE);
        service.loadOrDefault();
        service.state().clearSelected();
        service.setMainColor(a1);
        eq(a1, service.editTargetColor(), "main is edit target initially");
        eq(-1, service.editTargetIndex(), "main edit target index -1");

        eq(a1, service.beginNewSlot(), "service beginNewSlot with empty list returns main");
        eq(SwatchSelection.Kind.NEW, service.state().selectionKind(), "service kind NEW");
        eq(ColorSelectionService.PENDING_SLOT_INDEX, service.editTargetIndex(), "pending edit index -2");
        eq(-2, ColorSelectionService.PENDING_SLOT_INDEX, "PENDING_SLOT_INDEX constant -2");
        eq(a1, service.editTargetColor(), "pending color is edit target");

        AppColor custom = AppColor.rgb(17, 34, 51);
        ColorSelectionService.SlotEdit edit = service.editSelectedSlot(custom);
        check(edit.changed(), "pending edit changed");
        eq(ColorSelectionService.EditTarget.PENDING, edit.target(), "SlotEdit target PENDING");
        eq(null, edit.mainRole(), "pending SlotEdit has no main role");
        eq(ColorSelectionService.PENDING_SLOT_INDEX, edit.slotIndex(), "pending SlotEdit index -2");
        check(edit.color().sameRgb(custom), "pending SlotEdit resolved color");
        check(service.state().pendingColor().sameRgb(custom), "pending color updated in state");
        eq(List.of(), service.state().getSelectedColors(), "pending edit keeps list empty");
        eq(a1, service.state().getMainColor(), "pending edit keeps main");
        check(service.editTargetColor().sameRgb(custom), "edit target is edited pending color");
        ColorSelectionService.SlotEdit same = service.editSelectedSlot(custom);
        check(!same.changed(), "same pending color not changed");
        eq(ColorSelectionService.EditTarget.PENDING, same.target(), "same edit still target PENDING");

        AppColor committed = service.commitPendingSlot();
        check(committed != null && committed.sameRgb(custom), "commitPendingSlot returns appended color");
        eq(1, service.state().getSelectedColors().size(), "commit adds one list item");
        check(service.state().getSelectedColors().get(0).sameRgb(custom), "committed color stored");
        eq(SwatchSelection.Kind.SMALL, service.state().selectionKind(), "commit selects SMALL");
        eq(0, service.editTargetIndex(), "after commit edit target index 0");
        check(!service.state().isNewSelected(), "after commit NEW cleared");
        eq(null, service.state().pendingColor(), "after commit pending cleared");
        eq(null, service.commitPendingSlot(), "second commit returns null");
        eq(custom, service.beginNewSlot(), "pending now starts from last selected custom");
        check(service.state().pendingColor().sameRgb(custom), "pending matches last selected");
        AppColor b2Rgb = AppColor.rgb(203, 17, 171);
        ColorSelectionService.SlotEdit paletteEdit = service.editSelectedSlot(b2Rgb);
        eq(ColorSelectionService.EditTarget.PENDING, paletteEdit.target(), "pending palette edit target");
        eq("B2", paletteEdit.color().code, "pending edit resolves palette preset");
        check(paletteEdit.changed(), "pending palette edit changed");
        AppColor committedB2 = service.commitPendingSlot();
        eq("B2", committedB2.code, "committed palette-resolved color");
        eq(2, service.state().getSelectedColors().size(), "second commit adds another item");
        eq(1, service.editTargetIndex(), "second commit selects last index 1");

        service.beginNewSlot();
        service.clearPendingSlot();
        eq(SwatchSelection.Kind.NONE, service.state().selectionKind(), "clearPendingSlot -> NONE");
        eq(null, service.state().pendingColor(), "clearPendingSlot clears color");
        eq(a1, service.editTargetColor(), "after cancel edit target is main");
        eq(-1, service.editTargetIndex(), "after cancel edit index -1");

        service.beginNewSlot();
        service.selectMain();
        check(!service.state().isNewSelected(), "selectMain clears pending");
        service.beginNewSlot();
        service.selectSmall(0);
        eq(SwatchSelection.Kind.SMALL, service.state().selectionKind(), "selectSmall clears pending to SMALL");
        eq(null, service.state().pendingColor(), "selectSmall pending null");

        service.beginNewSlot();
        AppColor a2 = PALETTE_SERVICE.all().get(1);
        ColorSelectionService.SlotEdit pendingPalette = service.editSelectedSlot(AppColor.rgb(a2.r, a2.g, a2.b));
        eq(ColorSelectionService.EditTarget.PENDING, pendingPalette.target(), "pending palette edit target");
        eq("A2", pendingPalette.color().code, "pending palette edit resolves preset");
        check(pendingPalette.changed(), "pending palette edit changed");
        eq(SwatchSelection.Kind.NEW, service.state().selectionKind(), "pending palette edit keeps NEW");
        eq("A2", service.state().pendingColor().code, "pending palette edit updates pending color");

        repo.loaded = null;
        service.loadOrDefault();
        service.state().clearSelected();
        service.setMainColor(a1);
        service.addCurrentToSelected();
        eq(List.of(a1), service.state().getSelectedColors(), "button add main A1");
        service.beginNewSlot();
        ColorSelectionService.AddResult dup = service.addCurrentToSelected();
        check(!dup.added() && dup.duplicateIndex() == 0, "duplicate button add rejected");
        check(!service.state().isNewSelected(), "duplicate add resets NEW");
        eq(null, service.state().pendingColor(), "duplicate add clears pending");
        eq(List.of(a1), service.state().getSelectedColors(), "duplicate add keeps list");

        service.beginNewSlot();
        service.commitPendingSlot();
        eq(2, service.state().getSelectedColors().size(), "pending duplicate commit allowed");
        check(service.state().getSelectedColors().get(0).sameRgb(a1)
                && service.state().getSelectedColors().get(1).sameRgb(a1), "both list colors A1");
        eq(1, service.state().smallSelectedIndex(), "duplicate committed slot selected");

        service.beginNewSlot();
        ColorSelectionService.MoveResult moved = service.moveSelected(1, -1);
        check(moved.moved(), "move while pending succeeds");
        eq(null, service.state().pendingColor(), "move clears pending");
        check(!service.state().isNewSelected(), "move resets NEW");

        service.beginNewSlot();
        check(service.removeSelected(0) != null, "remove while pending succeeds");
        eq(null, service.state().pendingColor(), "remove clears pending");
        eq(1, service.state().getSelectedColors().size(), "remove drops one item");

        service.beginNewSlot();
        check(service.clearSelected(), "clear while pending succeeds");
        check(!service.state().isNewSelected(), "clear resets NEW");
        eq(null, service.state().pendingColor(), "clear clears pending");
        check(service.state().getSelectedColors().isEmpty(), "clear empties list");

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
        eq(PALETTE_SERVICE.defaultColor(), service.state().getMainColor(), "default main BACKLIGHT A2");
        eq(PALETTE_SERVICE.defaultScheme().selectedColors(), service.state().getSelectedColors(),
                "default selected cycle from icon scheme");
        eq(PALETTE_SERVICE.resolve(0, 127, 255), service.state().getMainColor(MainColorRole.CLOSED_DOUBLE_INTEGRAL),
                "default role ∯ from icon scheme");
        eq(SwatchSelection.Kind.MAIN, service.state().selectionKind(), "default selection MAIN BACKLIGHT at start");
        check(service.state().isMainSelected(MainColorRole.BACKLIGHT), "default BACKLIGHT MAIN selected at start");
        eq(MainColorRole.BACKLIGHT, service.state().selectedMainRole(), "default selected role BACKLIGHT");

        ColorState preloaded = new ColorState(b1);
        preloaded.addSelected(a1);
        preloaded.addSelected(b2);
        repo.loaded = preloaded;
        ColorSelectionService.LoadResult loaded = service.loadOrDefault();
        check(loaded.loadedExisting(), "existing state loaded");
        eq(b1, service.state().getMainColor(), "loaded main B1");
        eq(List.of(a1, b2), service.state().getSelectedColors(), "loaded selected");
        eq(SwatchSelection.Kind.MAIN, service.state().selectionKind(), "loaded selection MAIN BACKLIGHT at start");
        check(service.state().isMainSelected(MainColorRole.BACKLIGHT), "loaded BACKLIGHT MAIN selected at start");

        repo.loadError = "boom";
        ColorSelectionService.LoadResult failed = service.loadOrDefault();
        check(!failed.loadedExisting(), "load error -> not loaded");
        check(failed.errorMessage().contains("Не удалось прочитать") && failed.errorMessage().contains("boom"),
                "load error message: " + failed.errorMessage());
        eq(PALETTE_SERVICE.defaultColor(), service.state().getMainColor(), "load error -> default main BACKLIGHT");
        eq(PALETTE_SERVICE.defaultScheme().selectedColors(), service.state().getSelectedColors(),
                "load error -> default cycle from icon scheme");
        check(service.state().isMainSelected(MainColorRole.BACKLIGHT), "load error -> BACKLIGHT MAIN selected at start");
        repo.loadError = null;

        repo.loaded = null;
        service.loadOrDefault();
        service.state().clearSelected();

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
        eq(ColorSelectionService.EditTarget.SELECTED, smallEdit.target(), "selected slot target SELECTED");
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
        eq(ColorSelectionService.EditTarget.MAIN, mainEdit.target(), "main slot target MAIN");
        eq(MainColorRole.BACKLIGHT, mainEdit.mainRole(), "main target role BACKLIGHT by default");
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

    private void testMainColorRoles() {
        MainColorRole[] roles = MainColorRole.values();
        eq(5, roles.length, "role count");
        eq(5, MainColorRole.COUNT, "role count constant");
        eq(MainColorRole.BACKLIGHT, MainColorRole.DEFAULT, "default role BACKLIGHT");
        eq(List.of(MainColorRole.BACKLIGHT, MainColorRole.INFINITY,
                MainColorRole.CLOSED_DOUBLE_INTEGRAL, MainColorRole.LAPLACIAN,
                MainColorRole.PARTIAL_DERIVATIVE), List.of(roles), "fixed display order");
        String[] codes = {"BACKLIGHT", "INFINITY", "CLOSED_DOUBLE_INTEGRAL", "LAPLACIAN", "PARTIAL_DERIVATIVE"};
        String[] titles = {"Нижняя подсветка", "Бесконечность", "Замкнутый двойной интеграл",
                "Лапласиан", "Частная производная"};
        String[] glyphs = {"↓", "∞", "∯", "∇²", "∂"};
        java.util.Set<String> seenTitles = new java.util.HashSet<>();
        java.util.Set<String> seenGlyphs = new java.util.HashSet<>();
        for (int i = 0; i < roles.length; i++) {
            MainColorRole role = roles[i];
            eq(codes[i], role.code(), "stable code " + i);
            eq(titles[i], role.title(), "Russian title " + i);
            eq(glyphs[i], role.glyph(), "short glyph " + i);
            check(!role.code().isBlank() && !role.title().isBlank() && !role.glyph().isBlank(), "non-blank role fields " + i);
            check(seenTitles.add(role.title()), "unique title " + role.title());
            check(seenGlyphs.add(role.glyph()), "unique glyph " + role.glyph());
            eq(role, MainColorRole.fromCode(role.code()), "fromCode exact " + role.code());
            eq(role, MainColorRole.fromCode(role.code().toLowerCase(java.util.Locale.ROOT)), "fromCode case-insensitive");
        }
        eq(null, MainColorRole.fromCode(null), "fromCode null");
        eq(null, MainColorRole.fromCode("UNKNOWN"), "fromCode unknown");
        eq(null, MainColorRole.fromCode("  "), "fromCode blank");
    }

    private void testMainRoleColorsIndependent() {
        AppColor a1 = PALETTE_SERVICE.all().get(0);
        AppColor a2 = PALETTE_SERVICE.all().get(1);
        AppColor b2 = PALETTE_SERVICE.all().get(7);
        AppColor c1 = PALETTE_SERVICE.all().get(12);
        ColorState st = new ColorState(a1);
        eq(5, st.getMainColors().size(), "5 main colors");
        eq(List.of(MainColorRole.values()), new ArrayList<>(st.getMainColors().keySet()),
                "main colors ordered by role");
        for (MainColorRole role : MainColorRole.values()) {
            eq(a1, st.getMainColor(role), "constructor fills role " + role.code());
        }
        eq(MainColorRole.BACKLIGHT, st.activeMainRole(), "default active role BACKLIGHT");
        eq(a1, st.getMainColor(), "legacy mainColor is active BACKLIGHT");

        st.setMainColor(MainColorRole.INFINITY, a2);
        eq(a2, st.getMainColor(MainColorRole.INFINITY), "INFINITY changed");
        eq(a1, st.getMainColor(MainColorRole.BACKLIGHT), "BACKLIGHT unchanged");
        eq(a1, st.getMainColor(MainColorRole.CLOSED_DOUBLE_INTEGRAL), "CLOSED_DOUBLE_INTEGRAL unchanged");
        eq(a1, st.getMainColor(MainColorRole.LAPLACIAN), "LAPLACIAN unchanged");
        eq(a1, st.getMainColor(MainColorRole.PARTIAL_DERIVATIVE), "PARTIAL_DERIVATIVE unchanged");
        eq(MainColorRole.BACKLIGHT, st.activeMainRole(), "role edit does not switch active role");

        st.setMainColor(MainColorRole.LAPLACIAN, b2);
        st.setMainColor(AppColor.rgb(10, 20, 30));
        eq(AppColor.rgb(10, 20, 30), st.getMainColor(MainColorRole.BACKLIGHT), "legacy setMainColor edits active BACKLIGHT only");
        eq(a2, st.getMainColor(MainColorRole.INFINITY), "legacy edit keeps INFINITY");
        eq(b2, st.getMainColor(MainColorRole.LAPLACIAN), "legacy edit keeps LAPLACIAN");
        eq(a1, st.getMainColor(MainColorRole.PARTIAL_DERIVATIVE), "legacy edit keeps PARTIAL_DERIVATIVE");

        boolean unmodifiable = false;
        try {
            st.getMainColors().put(MainColorRole.BACKLIGHT, a1);
        } catch (UnsupportedOperationException ex) {
            unmodifiable = true;
        }
        check(unmodifiable, "getMainColors is unmodifiable");

        EnumMap<MainColorRole, AppColor> partial = new EnumMap<>(MainColorRole.class);
        partial.put(MainColorRole.BACKLIGHT, b2);
        partial.put(MainColorRole.INFINITY, a2);
        ColorState fromMap = new ColorState(partial);
        eq(b2, fromMap.getMainColor(MainColorRole.BACKLIGHT), "map BACKLIGHT kept");
        eq(a2, fromMap.getMainColor(MainColorRole.INFINITY), "map INFINITY kept");
        eq(b2, fromMap.getMainColor(MainColorRole.LAPLACIAN), "missing role filled from BACKLIGHT");
        eq(b2, fromMap.getMainColor(MainColorRole.PARTIAL_DERIVATIVE), "missing role filled from BACKLIGHT");
        eq(MainColorRole.BACKLIGHT, fromMap.activeMainRole(), "map constructor active BACKLIGHT");

        EnumMap<MainColorRole, AppColor> onlyOne = new EnumMap<>(MainColorRole.class);
        onlyOne.put(MainColorRole.CLOSED_DOUBLE_INTEGRAL, c1);
        ColorState onlyOneState = new ColorState(onlyOne);
        eq(c1, onlyOneState.getMainColor(MainColorRole.CLOSED_DOUBLE_INTEGRAL), "single role kept");
        eq(c1, onlyOneState.getMainColor(MainColorRole.BACKLIGHT), "missing BACKLIGHT filled from first present role");

        boolean thrown = false;
        try {
            new ColorState((Map<MainColorRole, AppColor>) null);
        } catch (IllegalArgumentException ex) {
            thrown = true;
        }
        check(thrown, "null map rejected");
        thrown = false;
        try {
            new ColorState(new EnumMap<MainColorRole, AppColor>(MainColorRole.class));
        } catch (IllegalArgumentException ex) {
            thrown = true;
        }
        check(thrown, "empty map rejected");

        ColorState fallback = new ColorState(b2);
        fallback.setMainColor(MainColorRole.INFINITY, a1);
        fallback.selectMain(MainColorRole.INFINITY);
        eq(MainColorRole.INFINITY, fallback.activeMainRole(), "active role INFINITY after click");
        check(fallback.isMainSelected(MainColorRole.INFINITY), "MAIN INFINITY selected");
        check(fallback.isFallback(), "empty list is fallback");
        for (Assignment.Entry e : fallback.assignment()) {
            eq(b2, e.color(), "fallback window " + e.window() + " uses BACKLIGHT role color");
        }
        AssignmentService assignmentService = new AssignmentService();
        eq(b2, assignmentService.assignment(fallback).get(0).color(), "assignment service fallback uses BACKLIGHT");
        eq(b2, assignmentService.assignment(fallback).get(43).color(), "assignment service window 44 BACKLIGHT");
    }

    private void testRoleAwareSelection() {
        SwatchSelection s = new SwatchSelection();
        eq(SwatchSelection.Kind.NONE, s.kind(), "start none");
        eq(null, s.mainRole(), "no main role in NONE");
        s.selectMain(MainColorRole.INFINITY);
        eq(SwatchSelection.Kind.MAIN, s.kind(), "MAIN kind");
        eq(MainColorRole.INFINITY, s.mainRole(), "MAIN role INFINITY");
        check(s.isMainSelected(MainColorRole.INFINITY), "role INFINITY selected");
        check(!s.isMainSelected(MainColorRole.BACKLIGHT), "BACKLIGHT not selected");
        check(!s.isMainSelected(null), "null role never selected");
        s.selectMain(MainColorRole.LAPLACIAN);
        eq(MainColorRole.LAPLACIAN, s.mainRole(), "MAIN role switches to LAPLACIAN");
        s.selectSmall(2);
        eq(SwatchSelection.Kind.SMALL, s.kind(), "SMALL kind");
        eq(null, s.mainRole(), "no main role when SMALL");
        s.selectNew();
        eq(null, s.mainRole(), "no main role when NEW");
        s.selectMain();
        eq(MainColorRole.BACKLIGHT, s.mainRole(), "legacy selectMain defaults BACKLIGHT");

        AppColor a1 = PALETTE_SERVICE.all().get(0);
        AppColor a2 = PALETTE_SERVICE.all().get(1);
        AppColor b2 = PALETTE_SERVICE.all().get(7);
        ColorState st = new ColorState(a1);
        st.addSelected(a1);
        st.addSelected(b2);
        eq(MainColorRole.BACKLIGHT, st.activeMainRole(), "aggregate active BACKLIGHT initially");
        st.selectMain(MainColorRole.CLOSED_DOUBLE_INTEGRAL);
        eq(SwatchSelection.Kind.MAIN, st.selectionKind(), "aggregate MAIN");
        eq(MainColorRole.CLOSED_DOUBLE_INTEGRAL, st.selectedMainRole(), "selected main role stored");
        eq(MainColorRole.CLOSED_DOUBLE_INTEGRAL, st.activeMainRole(), "active role becomes clicked role");
        check(st.isMainSelected(MainColorRole.CLOSED_DOUBLE_INTEGRAL), "aggregate role-aware MAIN");
        check(!st.isMainSelected(MainColorRole.BACKLIGHT), "other role not selected");

        st.selectSmall(0);
        eq(SwatchSelection.Kind.SMALL, st.selectionKind(), "aggregate SMALL");
        eq(null, st.selectedMainRole(), "no selected main role in SMALL");
        eq(MainColorRole.CLOSED_DOUBLE_INTEGRAL, st.activeMainRole(), "last main role remembered in SMALL");
        st.beginNewSlot();
        eq(SwatchSelection.Kind.NEW, st.selectionKind(), "aggregate NEW");
        eq(MainColorRole.CLOSED_DOUBLE_INTEGRAL, st.activeMainRole(), "last main role remembered in NEW");
        st.clearPending();
        eq(SwatchSelection.Kind.NONE, st.selectionKind(), "cancel -> NONE");
        eq(MainColorRole.CLOSED_DOUBLE_INTEGRAL, st.activeMainRole(), "last main role remembered in NONE");
        st.selectMain();
        eq(SwatchSelection.Kind.MAIN, st.selectionKind(), "selectMain() returns to remembered role");
        eq(MainColorRole.CLOSED_DOUBLE_INTEGRAL, st.selectedMainRole(), "remembered role selected");
        st.clearSelection();
        eq(SwatchSelection.Kind.NONE, st.selectionKind(), "clearSelection -> NONE");
        eq(MainColorRole.CLOSED_DOUBLE_INTEGRAL, st.activeMainRole(), "clearSelection keeps active role");

        st.selectMain(MainColorRole.PARTIAL_DERIVATIVE);
        st.setMainColor(MainColorRole.PARTIAL_DERIVATIVE, a2);
        st.selectSmall(1);
        st.selectMain();
        eq(MainColorRole.PARTIAL_DERIVATIVE, st.selectedMainRole(), "return to last clicked role PARTIAL_DERIVATIVE");
    }

    private void testPendingInitialActiveRole() {
        AppColor a1 = PALETTE_SERVICE.all().get(0);
        AppColor a2 = PALETTE_SERVICE.all().get(1);
        AppColor b2 = PALETTE_SERVICE.all().get(7);
        AppColor c1 = PALETTE_SERVICE.all().get(12);
        EnumMap<MainColorRole, AppColor> colors = new EnumMap<>(MainColorRole.class);
        colors.put(MainColorRole.BACKLIGHT, a1);
        colors.put(MainColorRole.INFINITY, a2);
        colors.put(MainColorRole.CLOSED_DOUBLE_INTEGRAL, b2);
        colors.put(MainColorRole.LAPLACIAN, c1);
        colors.put(MainColorRole.PARTIAL_DERIVATIVE, a1);
        ColorState empty = new ColorState(colors);
        eq(a1, empty.beginNewSlot(), "empty list pending starts from active BACKLIGHT color");
        empty.clearPending();
        empty.selectMain(MainColorRole.INFINITY);
        eq(a2, empty.beginNewSlot(), "empty list pending starts from active role INFINITY color");
        empty.clearPending();
        empty.selectMain(MainColorRole.CLOSED_DOUBLE_INTEGRAL);
        empty.beginNewSlot();
        empty.setPendingColor(c1);
        empty.commitPending();
        eq(List.of(c1), empty.getSelectedColors(), "committed pending color is list item");

        empty.beginNewSlot();
        eq(c1, empty.pendingColor(), "non-empty list pending starts from last selected, not active role");
        empty.clearPending();
        empty.selectMain(MainColorRole.PARTIAL_DERIVATIVE);
        empty.beginNewSlot();
        eq(c1, empty.pendingColor(), "last selected still wins over active role color");
    }

    private void testServiceRoles() {
        AppColor a1 = PALETTE_SERVICE.all().get(0);
        AppColor a2 = PALETTE_SERVICE.all().get(1);
        AppColor b2 = PALETTE_SERVICE.all().get(7);
        AppColor c1 = PALETTE_SERVICE.all().get(12);
        AppColor custom = AppColor.rgb(17, 34, 51);
        AppColor custom2 = AppColor.rgb(1, 2, 3);

        FakeRepository repo = new FakeRepository();
        ColorSelectionService service = new ColorSelectionService(repo, PALETTE_SERVICE);
        service.loadOrDefault();
        eq(MainColorRole.BACKLIGHT, service.activeMainRole(), "service default active BACKLIGHT");
        ru.macstudio.colorpicker.domain.model.DefaultColorScheme defaultScheme = PALETTE_SERVICE.defaultScheme();
        for (MainColorRole role : MainColorRole.values()) {
            eq(defaultScheme.mainColors().get(role), service.state().getMainColor(role),
                    "default role color from icon scheme " + role.code());
        }
        eq(defaultScheme.selectedColors(), service.state().getSelectedColors(), "default cycle from icon scheme");
        service.state().clearSelected();
        for (MainColorRole role : MainColorRole.values()) {
            service.setMainColor(role, a1);
            eq(a1, service.state().getMainColor(role), "baseline role color A1 " + role.code());
        }
        service.selectMain();
        AppColor selected = service.selectMain(MainColorRole.INFINITY);
        eq(a1, selected, "selectMain(role) returns its color");
        eq(MainColorRole.INFINITY, service.activeMainRole(), "service active role INFINITY");
        eq(SwatchSelection.Kind.MAIN, service.state().selectionKind(), "service MAIN kind");
        check(service.state().isMainSelected(MainColorRole.INFINITY), "service MAIN role flag");
        eq(-1, service.editTargetIndex(), "main role edit index -1");

        ColorSelectionService.SlotEdit edit = service.editSelectedSlot(custom);
        check(edit.changed(), "role edit changed");
        eq(ColorSelectionService.EditTarget.MAIN, edit.target(), "role edit target MAIN");
        eq(MainColorRole.INFINITY, edit.mainRole(), "SlotEdit carries role INFINITY");
        eq(-1, edit.slotIndex(), "role edit slotIndex -1");
        eq(custom, service.state().getMainColor(MainColorRole.INFINITY), "INFINITY edited");
        eq(a1, service.state().getMainColor(MainColorRole.BACKLIGHT), "BACKLIGHT untouched by INFINITY edit");
        eq(a1, service.state().getMainColor(MainColorRole.LAPLACIAN), "LAPLACIAN untouched");
        check(service.state().getSelectedColors().isEmpty(), "role edit keeps list empty");
        ColorSelectionService.SlotEdit same = service.editSelectedSlot(custom);
        check(!same.changed(), "same role color not changed");
        eq(MainColorRole.INFINITY, same.mainRole(), "same edit still MAIN INFINITY");

        ColorSelectionService.ColorChange lap = service.setMainColor(MainColorRole.LAPLACIAN, b2);
        check(lap.changed(), "per-role setMainColor changed");
        eq(b2, lap.color(), "per-role setMainColor resolves palette");
        eq(b2, service.state().getMainColor(MainColorRole.LAPLACIAN), "LAPLACIAN set");
        eq(custom, service.state().getMainColor(MainColorRole.INFINITY), "INFINITY kept by per-role edit");
        ColorSelectionService.ColorChange sameLap = service.setMainColor(MainColorRole.LAPLACIAN, b2);
        check(!sameLap.changed(), "same per-role color not changed");
        ColorSelectionService.ColorChange legacy = service.setMainColor(custom2);
        check(legacy.changed(), "legacy setMainColor changed");
        eq(custom2, service.state().getMainColor(MainColorRole.INFINITY), "legacy setMainColor edits active INFINITY");
        eq(b2, service.state().getMainColor(MainColorRole.LAPLACIAN), "legacy edit keeps LAPLACIAN");
        eq(a1, service.state().getMainColor(MainColorRole.BACKLIGHT), "legacy edit keeps BACKLIGHT");

        service.selectMain(MainColorRole.BACKLIGHT);
        ColorSelectionService.SlotEdit back = service.editSelectedSlot(c1);
        eq(MainColorRole.BACKLIGHT, back.mainRole(), "SlotEdit role BACKLIGHT");
        eq(c1, service.state().getMainColor(MainColorRole.BACKLIGHT), "BACKLIGHT edited");
        eq(custom2, service.state().getMainColor(MainColorRole.INFINITY), "INFINITY kept by BACKLIGHT edit");

        service.setMainColor(MainColorRole.INFINITY, a2);
        service.selectMain(MainColorRole.INFINITY);
        ColorSelectionService.AddResult add = service.addCurrentToSelected();
        check(add.added(), "add adds active role color");
        eq(List.of(a2), service.state().getSelectedColors(), "added active INFINITY color A2");
        eq(c1, service.state().getMainColor(MainColorRole.BACKLIGHT), "add does not touch BACKLIGHT");

        AppColor chosen = service.selectSmall(0);
        eq(a2, chosen, "select small");
        ColorSelectionService.SlotEdit smallEdit = service.editSelectedSlot(custom);
        eq(ColorSelectionService.EditTarget.SELECTED, smallEdit.target(), "small edit target SELECTED");
        eq(null, smallEdit.mainRole(), "small edit has no main role");
        eq(List.of(custom), service.state().getSelectedColors(), "small slot edited");
        eq(MainColorRole.INFINITY, service.activeMainRole(), "small edit keeps active role INFINITY");
        eq(a2, service.state().getMainColor(MainColorRole.INFINITY), "small edit keeps INFINITY color");
        ColorSelectionService.AddResult addActive = service.addCurrentToSelected();
        check(addActive.added(), "add button uses active role color, not edited secondary slot");
        eq(List.of(custom, a2), service.state().getSelectedColors(), "active role color added at end");
        ColorSelectionService.AddResult dupActive = service.addCurrentToSelected();
        check(!dupActive.added(), "duplicate active role color rejected");
        eq(1, dupActive.duplicateIndex(), "duplicate index points to active role color in list");

        service.setMainColor(MainColorRole.CLOSED_DOUBLE_INTEGRAL, c1);
        eq(c1, service.state().getMainColor(MainColorRole.CLOSED_DOUBLE_INTEGRAL), "CLOSED role set");
        service.selectMain(MainColorRole.CLOSED_DOUBLE_INTEGRAL);
        service.clearSelected();
        AppColor pending = service.beginNewSlot();
        eq(c1, pending, "empty list beginNewSlot starts from active role color");
        check(service.editTargetColor().sameRgb(c1), "pending edit target uses active role color");
        check(service.state().getMainColor(MainColorRole.BACKLIGHT).sameRgb(c1),
                "pending initial does not depend on BACKLIGHT when active role differs");
    }

    private void testHighlightPolicies() {
        AppColor a1 = PALETTE_SERVICE.all().get(0);
        AppColor b1 = PALETTE_SERVICE.all().get(6);
        AppColor b2 = PALETTE_SERVICE.all().get(7);
        AppColor custom = AppColor.rgb(17, 34, 51);

        expectIae(() -> new HighlightState(-2, List.of()), "palette index -2 rejected");
        expectIae(() -> new HighlightState(-1, List.of(0)), "window 0 rejected");
        expectIae(() -> new HighlightState(-1, List.of(45)), "window 45 rejected");
        check(new HighlightState(-1, List.of(1, 44)).highlightedWindows().size() == 2,
                "windows 1 and 44 accepted");

        eq(-1, HighlightState.NONE.paletteIndex(), "NONE palette index");
        check(HighlightState.NONE.highlightedWindows().isEmpty(), "NONE has no windows");
        check(!HighlightState.NONE.isPaletteHighlighted(), "NONE palette flag");
        check(!HighlightState.NONE.isWindowHighlighted(1), "NONE window flag");
        HighlightState windows = HighlightState.ofWindows(List.of(3, 1, 3));
        eq(List.of(1, 3), windows.highlightedWindows(), "ofWindows sorts and deduplicates");
        check(!windows.isPaletteHighlighted(), "ofWindows has no palette");
        check(windows.isWindowHighlighted(3), "ofWindows window flag");
        eq(5, HighlightState.ofPalette(5).paletteIndex(), "ofPalette index");
        check(HighlightState.ofPalette(5).isPaletteHighlighted(), "ofPalette flag");
        check(HighlightState.ofPalette(-1).highlightedWindows().isEmpty(), "ofPalette(-1) no windows");
        HighlightState merged = HighlightState.ofPalette(2).merge(HighlightState.ofWindows(List.of(5, 2, 5)));
        eq(2, merged.paletteIndex(), "merge keeps non-negative palette index");
        eq(List.of(2, 5), merged.highlightedWindows(), "merge sorts union of windows");
        eq(3, HighlightState.ofPalette(-1).merge(HighlightState.ofPalette(3)).paletteIndex(),
                "merge takes palette index from the right when left has none");
        eq(2, HighlightState.ofPalette(2).merge(HighlightState.ofPalette(3)).paletteIndex(),
                "merge keeps the first palette index");
        eq(List.of(1, 4), HighlightState.ofWindows(List.of(4)).merge(
                HighlightState.ofWindows(List.of(1, 4))).highlightedWindows(), "merge window union");

        PaletteHighlightPolicy palettePolicy = new PaletteHighlightPolicy();
        AssignmentHighlightPolicy assignmentPolicy = new AssignmentHighlightPolicy();
        ColorState contextState = new ColorState(a1);
        List<Assignment.Entry> noAssignment = List.of();

        HighlightPolicy.Context presetCtx = new HighlightPolicy.Context(a1, contextState,
                PALETTE_SERVICE.all(), noAssignment);
        eq(0, palettePolicy.highlight(presetCtx).paletteIndex(), "palette preset A1 index 0");
        HighlightPolicy.Context secondCtx = new HighlightPolicy.Context(b2, contextState,
                PALETTE_SERVICE.all(), noAssignment);
        eq(7, palettePolicy.highlight(secondCtx).paletteIndex(), "palette preset B2 index 7");
        HighlightPolicy.Context customCtx = new HighlightPolicy.Context(custom, contextState,
                PALETTE_SERVICE.all(), noAssignment);
        HighlightState customState = palettePolicy.highlight(customCtx);
        eq(-1, customState.paletteIndex(), "custom color outside palette no frame");
        check(!customState.isPaletteHighlighted(), "custom color palette flag false");
        HighlightPolicy.Context emptyPaletteCtx = new HighlightPolicy.Context(a1, contextState,
                List.of(), noAssignment);
        eq(-1, palettePolicy.highlight(emptyPaletteCtx).paletteIndex(), "empty palette index -1");
        HighlightPolicy.Context duplicateCtx = new HighlightPolicy.Context(b2, contextState,
                List.of(b1, b2, b2), noAssignment);
        eq(1, palettePolicy.highlight(duplicateCtx).paletteIndex(), "duplicate preset picks first index");
        HighlightPolicy.Context duplicateFirstCtx = new HighlightPolicy.Context(b2, contextState,
                List.of(b2, b1, b2), noAssignment);
        eq(0, palettePolicy.highlight(duplicateFirstCtx).paletteIndex(), "duplicate at first index stays first");

        List<AppColor> cycle = List.of(a1, b2, b2);
        List<Assignment.Entry> assignment = Assignment.assign(cycle, a1);
        ColorState smallState = new ColorState(a1);
        smallState.addSelected(a1);
        smallState.addSelected(b2);
        smallState.selectSmall(1);
        HighlightPolicy.Context small1Ctx = new HighlightPolicy.Context(b2, smallState,
                PALETTE_SERVICE.all(), assignment);
        HighlightState small1 = assignmentPolicy.highlight(small1Ctx);
        List<Integer> expectedB2 = assignment.stream()
                .filter(e -> e.color().sameRgb(b2)).map(Assignment.Entry::window).toList();
        eq(expectedB2, small1.highlightedWindows(), "duplicate B2 highlights all windows of that RGB");
        eq(29, small1.highlightedWindows().size(), "duplicate B2 windows count");
        check(small1.isWindowHighlighted(2) && small1.isWindowHighlighted(3)
                && small1.isWindowHighlighted(44), "duplicate B2 includes both cycle classes and 44");
        check(!small1.isWindowHighlighted(1) && !small1.isWindowHighlighted(4),
                "duplicate B2 excludes A1 windows");
        check(!small1.isPaletteHighlighted(), "assignment policy has no palette index");

        List<AppColor> distinctCycle = List.of(a1, b2, b1);
        List<Assignment.Entry> distinctAssignment = Assignment.assign(distinctCycle, a1);
        HighlightPolicy.Context distinctCtx = new HighlightPolicy.Context(b2, smallState,
                PALETTE_SERVICE.all(), distinctAssignment);
        HighlightState distinct = assignmentPolicy.highlight(distinctCtx);
        eq(List.of(2, 5, 8, 11, 14, 17, 20, 23, 26, 29, 32, 35, 38, 41, 44),
                distinct.highlightedWindows(), "distinct cycle SMALL(1) highlights every third window");
        eq(15, distinct.highlightedWindows().size(), "distinct cycle SMALL(1) window count 15");

        smallState.selectSmall(0);
        HighlightPolicy.Context small0Ctx = new HighlightPolicy.Context(a1, smallState,
                PALETTE_SERVICE.all(), assignment);
        eq(List.of(1, 4, 7, 10, 13, 16, 19, 22, 25, 28, 31, 34, 37, 40, 43),
                assignmentPolicy.highlight(small0Ctx).highlightedWindows(),
                "SMALL(0) highlights A1 windows 1,4,...,43");

        ColorState backlightState = new ColorState(a1);
        backlightState.selectMain(MainColorRole.BACKLIGHT);
        HighlightPolicy.Context mainBacklightCtx = new HighlightPolicy.Context(a1, backlightState,
                PALETTE_SERVICE.all(), assignment);
        check(assignmentPolicy.highlight(mainBacklightCtx).highlightedWindows().isEmpty(),
                "MAIN BACKLIGHT clears window frames");
        backlightState.clearSelection();
        HighlightPolicy.Context noneBacklightCtx = new HighlightPolicy.Context(a1, backlightState,
                PALETTE_SERVICE.all(), assignment);
        check(assignmentPolicy.highlight(noneBacklightCtx).highlightedWindows().isEmpty(),
                "NONE with active BACKLIGHT clears window frames");

        ColorState infinityState = new ColorState(a1);
        infinityState.selectMain(MainColorRole.INFINITY);
        infinityState.setMainColor(MainColorRole.INFINITY, b2);
        HighlightPolicy.Context infinityCtx = new HighlightPolicy.Context(
                infinityState.getMainColor(MainColorRole.INFINITY), infinityState,
                PALETTE_SERVICE.all(), assignment);
        eq(expectedB2, assignmentPolicy.highlight(infinityCtx).highlightedWindows(),
                "MAIN INFINITY with color B2 highlights the same B2 windows");

        ColorState newState = new ColorState(a1);
        newState.addSelected(a1);
        newState.addSelected(b2);
        newState.beginNewSlot();
        newState.setPendingColor(b2);
        HighlightPolicy.Context newCtx = new HighlightPolicy.Context(newState.pendingColor(), newState,
                PALETTE_SERVICE.all(), assignment);
        eq(expectedB2, assignmentPolicy.highlight(newCtx).highlightedWindows(),
                "NEW pending B2 highlights the same B2 windows");

        ColorState reserveState = new ColorState(a1);
        reserveState.selectMain(MainColorRole.INFINITY);
        HighlightPolicy.Context reserveRoleCtx = new HighlightPolicy.Context(
                reserveState.getMainColor(MainColorRole.INFINITY), reserveState,
                PALETTE_SERVICE.all(), reserveState.assignment());
        HighlightState reserved = assignmentPolicy.highlight(reserveRoleCtx);
        eq(44, reserved.highlightedWindows().size(), "empty list + role same color as BACKLIGHT -> all 44");
        check(reserved.isWindowHighlighted(1) && reserved.isWindowHighlighted(44),
                "reserve highlights first and last window");
        reserveState.selectMain(MainColorRole.BACKLIGHT);
        HighlightPolicy.Context reserveBacklightCtx = new HighlightPolicy.Context(
                reserveState.getMainColor(MainColorRole.BACKLIGHT), reserveState,
                PALETTE_SERVICE.all(), reserveState.assignment());
        check(assignmentPolicy.highlight(reserveBacklightCtx).highlightedWindows().isEmpty(),
                "empty list + edited BACKLIGHT -> no window frames");

        HighlightPolicy.Context serviceCtx = new HighlightPolicy.Context(b2, infinityState,
                PALETTE_SERVICE.all(), assignment);
        HighlightState serviceState = new HighlightService().state(serviceCtx);
        eq(7, serviceState.paletteIndex(), "HighlightService merges palette index");
        eq(expectedB2, serviceState.highlightedWindows(), "HighlightService merges assignment windows");
        HighlightState singlePolicy = new HighlightService(List.of(palettePolicy)).state(serviceCtx);
        eq(7, singlePolicy.paletteIndex(), "custom HighlightService keeps palette policy");
        check(singlePolicy.highlightedWindows().isEmpty(), "custom HighlightService without assignment policy");
        check(new HighlightService().state(null).equals(HighlightState.NONE), "null context -> NONE");
    }

    private static void expectIae(Runnable action, String message) {
        boolean thrown = false;
        try {
            action.run();
        } catch (IllegalArgumentException ex) {
            thrown = true;
        }
        check(thrown, message);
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

    private void testSpaceMouseSample() {
        SpaceMouseSample sample = new SpaceMouseSample(123L, 2.5f, -2.5f, 0.5f, Float.NaN, -0.25f, 1.5f, 0xFF);
        eq(123L, sample.nanos(), "nanos");
        eq(1f, sample.x(), "x clamped high");
        eq(-1f, sample.y(), "y clamped low");
        eq(0.5f, sample.z(), "z kept");
        eq(0f, sample.pitch(), "non-finite axis becomes 0");
        eq(-0.25f, sample.roll(), "roll kept");
        eq(1f, sample.yaw(), "yaw clamped high");
        eq(3, sample.buttons(), "button mask keeps only two bits");
        SpaceMouseSample idle = SpaceMouseSample.zero(77L);
        eq(77L, idle.nanos(), "zero nanos");
        eq(0f, idle.x() + idle.y() + idle.z() + idle.pitch() + idle.roll() + idle.yaw(), "zero sample axes");
        eq(0, idle.buttons(), "zero sample buttons");
    }
}
