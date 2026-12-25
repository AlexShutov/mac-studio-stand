package ru.macstudio.colorpicker.testing;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.swing.JComponent;

import ru.macstudio.colorpicker.data.json.Json;
import ru.macstudio.colorpicker.data.json.JsonColorStateRepository;
import ru.macstudio.colorpicker.data.palette.BuiltInPaletteSource;
import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.HsvColor;
import ru.macstudio.colorpicker.domain.port.ColorStateRepository;
import ru.macstudio.colorpicker.domain.service.AssignmentService;
import ru.macstudio.colorpicker.domain.service.ColorSelectionService;
import ru.macstudio.colorpicker.domain.service.PaletteService;
import ru.macstudio.colorpicker.presentation.controller.ColorInputParser;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.RussianPlural;
import ru.macstudio.colorpicker.presentation.controller.StatusMessage;
import ru.macstudio.colorpicker.presentation.view.AssignmentCard;
import ru.macstudio.colorpicker.presentation.view.ColorPickerView;
import ru.macstudio.colorpicker.presentation.view.PaletteCard;
import ru.macstudio.colorpicker.presentation.view.component.BigSwatch;
import ru.macstudio.colorpicker.presentation.view.component.ColorPickerPanel;
import ru.macstudio.colorpicker.presentation.view.component.CornerLabel;
import ru.macstudio.colorpicker.presentation.view.component.PaletteSwatch;
import ru.macstudio.colorpicker.presentation.view.component.SelectedSwatch;
import ru.macstudio.colorpicker.presentation.view.component.SwatchWrapPanel;
import ru.macstudio.colorpicker.presentation.view.component.WindowTile;

/** Проверки слоя представления без Swing-окна: контроллер+фейковая view, парсеры, отрисовка, раскладка. */
public final class PresentationSelfTest extends TestSuite {
    private static final PaletteService PALETTE_SERVICE = new PaletteService(new BuiltInPaletteSource());

    public PresentationSelfTest(TestRecorder recorder) {
        super(recorder);
    }

    public void run() {
        test("selected list layout: 1.5x main swatch, 0.5 cm gap, wrap grid, wrap_content height", this::testSwatchLayout);
        test("palette strip width: exactly 3 swatches (206 px), swatch 54 px", this::testPaletteStripWidth);
        test("assignment card: 4 corner labels and 44 compact window tiles", this::testAssignmentCard);
        test("selection outline paint: clean light-blue ICE only when selected, no pink glow", this::testSelectionOutlinePaint);
        test("HSB/HSV <-> RGB conversion, primaries, round-trip, hue preservation", this::testHsvConversionAndHuePreservation);
        test("input helpers: ColorInputParser clamp/fallback and RussianPlural", this::testInputHelpers);
        test("controller: initial view-model, statuses and no auto-selection", this::testControllerInitial);
        test("controller: palette click copies preset, clears selection, persists", this::testControllerPaletteClick);
        test("controller: main/small clicks, mutually exclusive selection, small click persists", this::testControllerSwatchClicks);
        test("controller: picker edit changes only main color, preserves HSV, persists on change", this::testControllerPickerEdit);
        test("controller: HEX/RGB/HSV fields parse, clamp, warn on bad HEX, keep hue", this::testControllerFields);
        test("controller: add duplicate beep, add, move/remove/clear selection rules, persist", this::testControllerListActions);
        test("controller: save failure -> warning status, UI state still applied", this::testControllerSaveError);
    }

    // ------------------------------------------------------------- component checks

    private void testSwatchLayout() {
        eq(64, SwatchWrapPanel.SWATCH_W, "small swatch width");
        eq(44, SwatchWrapPanel.SWATCH_H, "small swatch height");
        eq(96, SwatchWrapPanel.BIG_W, "main swatch width is 1.5x");
        eq(66, SwatchWrapPanel.BIG_H, "main swatch height is 1.5x");
        check(SwatchWrapPanel.BIG_W * 2 == SwatchWrapPanel.SWATCH_W * 3, "width ratio 1.5");
        check(SwatchWrapPanel.BIG_H * 2 == SwatchWrapPanel.SWATCH_H * 3, "height ratio 1.5");
        eq(19, SwatchWrapPanel.MAIN_TO_LIST_GAP, "0.5 cm at 96 dpi is 19 px");
        eq(19, SwatchWrapPanel.cmToPx(0.5), "cm to px converter");

        SwatchWrapPanel panel = new SwatchWrapPanel();
        JComponent big = new JComponent() {
        };
        panel.setBig(big);
        List<JComponent> small = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            small.add(new JComponent() {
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
        empty.setBig(new JComponent() {
        });
        empty.setSize(800, 100);
        eq(SwatchWrapPanel.BIG_H, empty.getPreferredSize().height, "empty list height equals main swatch height");
    }

    private void testPaletteStripWidth() {
        eq(54, PaletteSwatch.SIZE, "palette swatch size");
        eq(206, PaletteCard.CARD_WIDTH, "palette card width = 3 swatches + gaps + padding + scrollbar");
        PaletteCard card = new PaletteCard(PALETTE_SERVICE.all(), c -> {
        });
        eq(206, card.getPreferredSize().width, "palette card preferred width");
        eq(18, PALETTE_SERVICE.all().size(), "18 presets in palette strip");
    }

    private void testAssignmentCard() throws IOException {
        Harness h = fresh();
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
        SelectedSwatch small = new SelectedSwatch(0, 1, gray, null, null, null, null);
        small.setSize(SwatchWrapPanel.SWATCH_W, SwatchWrapPanel.SWATCH_H);
        BufferedImage idleSmall = render(small);
        int bg = idleSmall.getRGB(small.getWidth() / 2, 1) & 0xFFFFFF;
        small.setActive(true);
        BufferedImage activeSmall = render(small);
        int smallEdge = activeSmall.getRGB(small.getWidth() / 2, 1);
        check((smallEdge & 0xFFFFFF) != bg, "selected small swatch must show outline");
        check(isLightBlueIce(smallEdge), "small outline must be clean light-blue ICE, got " + hexColor(smallEdge));
        checkNoPink(activeSmall, "small outline");
        small.setActive(false);
        check((render(small).getRGB(small.getWidth() / 2, 1) & 0xFFFFFF) == bg,
                "inactive small swatch has no outline");

        BigSwatch big = new BigSwatch(gray);
        big.setSize(SwatchWrapPanel.BIG_W, SwatchWrapPanel.BIG_H);
        BufferedImage idleBig = render(big);
        int bigBg = idleBig.getRGB(big.getWidth() / 2, 2) & 0xFFFFFF;
        big.setSelected(true);
        BufferedImage activeBig = render(big);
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
            this.file = file;
            this.repo = new CountingRepository(file);
            this.selection = new ColorSelectionService(repo, PALETTE_SERVICE);
            ColorSelectionService.LoadResult load = selection.loadOrDefault();
            this.controller = new ColorPickerController(selection, PALETTE_SERVICE, new AssignmentService(), load);
            controller.attachView(view);
        }
    }

    private Harness fresh() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-ctl-");
        return new Harness(dir.resolve("colors.json"));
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
            eq(PALETTE_SERVICE.all().get(0), vm.mainColor(), "default main A1");
            check(vm.selectedColors().isEmpty(), "selected empty");
            check(!vm.mainSelected(), "main not selected at start");
            eq(-1, vm.selectedSmallIndex(), "small index none at start");
            eq(18, vm.paletteColors().size(), "vm has 18 palette presets");
            eq(44, vm.assignment().size(), "vm has hidden assignment 44 windows");
            check(vm.fallbackCycle(), "fallback cycle at start");
            eq(1, vm.cycleLength(), "cycle length 1");
            check(!vm.canClearSelected(), "clear disabled when empty");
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
            eq(2, vm.selectedColors().size(), "loaded selected 2");
            check(!vm.mainSelected(), "existing file: no auto selection");
            eq(-1, vm.selectedSmallIndex(), "existing file: no auto small selection");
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
            eq(PALETTE_SERVICE.all().get(0), ctl.viewModel().mainColor(), "load error -> default main A1");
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
            h.controller.onSelectedSwatchClicked(0);
            eq(0, h.controller.viewModel().selectedSmallIndex(), "small selected before palette click");
            int savesBefore = h.repo.saves;
            AppColor b2 = PALETTE_SERVICE.all().get(7);
            h.controller.onPaletteSwatchClicked(PALETTE_SERVICE.all().get(7));
            ColorPickerViewModel vm = h.controller.viewModel();
            eq(b2, vm.mainColor(), "palette click copies preset to main");
            eq("B2", vm.mainColor().code, "preset code preserved");
            check(!vm.mainSelected(), "main not selected");
            eq(-1, vm.selectedSmallIndex(), "palette click clears small selection");
            eq(List.of(PALETTE_SERVICE.all().get(0), b2), vm.selectedColors(), "selected list unchanged");
            eq(PALETTE_SERVICE.all().get(7), vm.paletteColors().get(7), "palette preset unchanged");
            eq(savesBefore + 1, h.repo.saves, "palette click persists immediately");
            Map<String, Object> json = readJson(h.file);
            eq("#FF7E4A", ((Map<String, Object>) json.get("main_color")).get("hex"), "file main updated");
            eq("B2", ((Map<String, Object>) json.get("main_color")).get("code"), "file main code");
            check(((List<Object>) json.get("palette")).isEmpty(), "file palette still []");
            eq(2, ((List<Object>) json.get("selected_colors")).size(), "file selected unchanged");
            eq(StatusMessage.Level.OK, h.view.lastStatus.level(), "saved status level OK");
            check(h.view.lastStatus.text().startsWith("Сохранено: ") && h.view.lastStatus.text().contains("из палитры проекта"),
                    "saved status text: " + h.view.lastStatus.text());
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
            int saves0 = h.repo.saves;
            h.controller.onBigSwatchClicked();
            check(h.controller.viewModel().mainSelected(), "big click selects MAIN");
            eq(-1, h.controller.viewModel().selectedSmallIndex(), "big click clears small selection");
            eq(saves0, h.repo.saves, "big click does not write file");
            eq(StatusMessage.Level.INFO, h.view.lastStatus.level(), "big click info status");
            check(h.view.lastStatus.text().contains("Выделен основной цвет"), "big click status text");

            AppColor a1 = PALETTE_SERVICE.all().get(0);
            h.controller.onSelectedSwatchClicked(0);
            ColorPickerViewModel vm = h.controller.viewModel();
            eq(a1, vm.mainColor(), "small click copies its color to main");
            check(!vm.mainSelected(), "small click clears main selection");
            eq(0, vm.selectedSmallIndex(), "small click selects SMALL 0");
            eq(List.of(a1, PALETTE_SERVICE.all().get(7)), vm.selectedColors(), "selected swatch unchanged");
            eq(saves0 + 1, h.repo.saves, "small click persists");
            eq(StatusMessage.Level.OK, h.view.lastStatus.level(), "small click saved status");
            check(h.view.lastStatus.text().contains("скопирован из позиции 1 из 2"), "small click status text");
            eq("#8CE6FF", ((Map<String, Object>) readJson(h.file).get("main_color")).get("hex"),
                    "file main updated after small click");

            h.controller.onSelectedSwatchClicked(7);
            eq(StatusMessage.Level.OK, h.view.lastStatus.level(), "out-of-range small click ignored");
            eq(saves0 + 1, h.repo.saves, "out-of-range click does not save");

            h.controller.onBigSwatchClicked();
            check(h.controller.viewModel().mainSelected(), "big click again selects main");
            eq(-1, h.controller.viewModel().selectedSmallIndex(), "small selection cleared again");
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
            h.controller.onSelectedSwatchClicked(1);
            int saves0 = h.repo.saves;
            AppColor edited = AppColor.rgb(17, 34, 51);
            h.controller.onPickerColorChanged(edited, 210f, 60f, 80f);
            ColorPickerViewModel vm = h.controller.viewModel();
            eq("#112233", vm.mainColor().hex(), "picker edit updates main");
            check(!vm.mainColor().isPalette(), "custom edit is not palette");
            eq(List.of(PALETTE_SERVICE.all().get(0), PALETTE_SERVICE.all().get(7)), vm.selectedColors(),
                    "picker edit does not mutate selected swatches");
            eq("B2", vm.selectedColors().get(1).code, "selected swatch keeps B2 preset");
            eq(1, vm.selectedSmallIndex(), "selection stays on small swatch");
            eq(210f, vm.hsv().hue(), "vm hsv hue");
            eq(0.6f, vm.hsv().saturation(), "vm hsv saturation");
            eq(0.8f, vm.hsv().value(), "vm hsv value");
            eq(PALETTE_SERVICE.all().get(7), PALETTE_SERVICE.findByRgb(255, 126, 74), "palette preset unchanged");
            eq(saves0 + 1, h.repo.saves, "picker edit persists when changed");
            Map<String, Object> json = readJson(h.file);
            eq("#112233", ((Map<String, Object>) json.get("main_color")).get("hex"), "file main edited");
            eq("#FF7E4A", ((Map<String, Object>) ((List<Object>) json.get("selected_colors")).get(1)).get("hex"),
                    "file selected swatch unchanged");
            eq(StatusMessage.Level.OK, h.view.lastStatus.level(), "picker edit saved status");
            check(h.view.lastStatus.text().contains("Текущий цвет: Пользовательский #112233"), "picker status action");

            h.controller.onPickerColorChanged(AppColor.rgb(17, 34, 51), 210f, 60f, 80f);
            eq(saves0 + 1, h.repo.saves, "same color does not persist again");

            h.controller.onPickerColorChanged(AppColor.rgb(128, 128, 128), 210f, 0f, 50f);
            eq(210f, h.controller.viewModel().hsv().hue(), "gray picker keeps hue 210");
            eq("#808080", h.controller.viewModel().mainColor().hex(), "gray main color");
            eq(saves0 + 2, h.repo.saves, "gray change persisted");

            h.controller.onPickerColorChanged(AppColor.rgb(248, 38, 142), 330f, 85f, 97f);
            eq("B1", h.controller.viewModel().mainColor().code, "picker color recognized as palette B1");
            eq("Малина", h.controller.viewModel().mainColor().name, "palette name preserved");
            eq(saves0 + 3, h.repo.saves, "preset color change persisted");
        } finally {
            deleteTree(tmpDir(h));
        }
    }

    @SuppressWarnings("unchecked")
    private void testControllerFields() throws IOException {
        Harness h = fresh();
        try {
            int saves = h.repo.saves;
            h.controller.onHexSubmitted("112233");
            eq("#112233", h.controller.viewModel().mainColor().hex(), "HEX valid sets main");
            eq(saves + 1, h.repo.saves, "HEX valid persists");
            check(h.view.lastStatus.text().contains("Текущий цвет: Пользовательский #112233"), "HEX valid status");

            h.controller.onHexSubmitted("zzz");
            eq("#112233", h.controller.viewModel().mainColor().hex(), "bad HEX keeps previous color");
            eq(saves + 1, h.repo.saves, "bad HEX does not persist");
            eq(StatusMessage.Level.WARN, h.view.lastStatus.level(), "bad HEX warning");
            eq("HEX должен быть вида #RRGGBB — оставлено прежнее значение #112233", h.view.lastStatus.text(),
                    "bad HEX message");

            h.controller.onHexSubmitted("#FF7E4A");
            eq("B2", h.controller.viewModel().mainColor().code, "HEX recognized as palette B2");
            eq(saves + 2, h.repo.saves, "HEX palette persists");
            float hueB2 = h.controller.viewModel().hsv().hue();
            float expectedHue = HsvColor.rgbToHsv(255, 126, 74)[0];
            check(Math.abs(hueB2 - expectedHue) < 0.01f, "HSV updated from palette color: " + hueB2);

            h.controller.onRgbSubmitted("300", "-5", "abc");
            ColorPickerViewModel vm = h.controller.viewModel();
            eq(255, vm.mainColor().r, "RGB R clamped 255");
            eq(0, vm.mainColor().g, "RGB G clamped 0");
            eq(74, vm.mainColor().b, "RGB B invalid -> fallback 74");
            eq(saves + 3, h.repo.saves, "RGB change persists");
            check(vm.selectedColors().isEmpty(), "RGB edit does not create list items");

            h.controller.onRgbSubmitted("255", "126", "74");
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
        Harness h = freshWithState(st -> st.addSelected(PALETTE_SERVICE.all().get(7)));
        try {
            // main A1? loaded main B1 in freshWithState; duplicate B2? make main match selected B2
            h.controller.onSelectedSwatchClicked(0); // main B2, selection SMALL 0
            int saves = h.repo.saves;
            h.controller.onAddCurrentClicked();
            eq(1, h.view.beeps, "duplicate add beeps");
            eq(StatusMessage.Level.WARN, h.view.lastStatus.level(), "duplicate add warning");
            check(h.view.lastStatus.text().contains("уже есть в списке (позиция 1) — дубль не добавлен"),
                    "duplicate text: " + h.view.lastStatus.text());
            eq(saves, h.repo.saves, "duplicate add does not persist");
            eq(1, h.controller.viewModel().selectedColors().size(), "duplicate not added");
            eq(PALETTE_SERVICE.all().get(7), h.controller.viewModel().mainColor(), "duplicate add keeps main");

            h.controller.onPickerColorChanged(AppColor.rgb(17, 34, 51), 210f, 60f, 80f);
            eq(saves + 1, h.repo.saves, "color edit persisted before add");
            h.controller.onAddCurrentClicked();
            ColorPickerViewModel vm = h.controller.viewModel();
            eq(List.of(PALETTE_SERVICE.all().get(7), AppColor.rgb(17, 34, 51)), vm.selectedColors(),
                    "add current main at end");
            eq(0, vm.selectedSmallIndex(), "add does not move selection automatically");
            eq(saves + 2, h.repo.saves, "add persists immediately");
            check(h.view.lastStatus.text().contains("добавлен в список (позиция 2 из 2)"), "add status text");
            eq(2, ((List<Object>) readJson(h.file).get("selected_colors")).size(), "file selected 2 after add");

            // select added swatch then move up -> selection follows
            h.controller.onSelectedSwatchClicked(1);
            eq(1, h.controller.viewModel().selectedSmallIndex(), "selected added swatch");
            h.controller.onMoveSwatch(1, -1);
            vm = h.controller.viewModel();
            eq(List.of(AppColor.rgb(17, 34, 51), PALETTE_SERVICE.all().get(7)), vm.selectedColors(), "move up reorders");
            eq(0, vm.selectedSmallIndex(), "selection follows moved element");
            eq(saves + 4, h.repo.saves, "move click + move persist (small click and move)");
            eq("#112233", ((Map<String, Object>) ((List<Object>) readJson(h.file).get("selected_colors")).get(0)).get("hex"),
                    "file order after move");

            int savesBeforeNoMove = h.repo.saves;
            h.controller.onMoveSwatch(0, -1);
            eq(savesBeforeNoMove, h.repo.saves, "no-op move does not persist");

            // remove selected -> selection none (no auto-select neighbour), main unchanged
            h.controller.onRemoveSwatch(0);
            vm = h.controller.viewModel();
            eq(1, vm.selectedColors().size(), "remove leaves one color");
            check(!vm.mainSelected() && vm.selectedSmallIndex() == -1, "removing selected clears outline (NONE)");
            eq("#112233", vm.mainColor().hex(), "removing swatch keeps main color");
            eq(saves + 5, h.repo.saves, "remove persists (saves incremented)");
            check(h.view.lastStatus.text().contains("осталось 1 цвет"), "remove status word");
            eq(1, ((List<Object>) readJson(h.file).get("selected_colors")).size(), "file selected 1 after remove");

            int savesBeforeClear = h.repo.saves;
            h.controller.onClearClicked();
            vm = h.controller.viewModel();
            check(vm.selectedColors().isEmpty(), "clear empties list");
            check(vm.fallbackCycle(), "clear -> fallback cycle");
            eq(1, vm.cycleLength(), "fallback cycle length 1");
            check(!vm.mainSelected() && vm.selectedSmallIndex() == -1, "clear keeps NONE selection");
            eq("#112233", vm.mainColor().hex(), "clear keeps main color");
            eq(44, vm.assignment().size(), "assignment still 44 windows");
            eq(AppColor.rgb(17, 34, 51), vm.assignment().get(0).color(), "fallback assignment uses main");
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
}
