package ru.macstudio.colorpicker.testing;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import ru.macstudio.colorpicker.data.asset.PropertiesStandControlsMetricsSource;
import ru.macstudio.colorpicker.data.asset.StandBinParser;
import ru.macstudio.colorpicker.data.defaults.JsonDefaultColorSchemeSource;
import ru.macstudio.colorpicker.data.json.ColorJsonMapper;
import ru.macstudio.colorpicker.data.json.Json;
import ru.macstudio.colorpicker.data.json.JsonColorStateRepository;
import ru.macstudio.colorpicker.data.palette.BuiltInPaletteSource;
import ru.macstudio.colorpicker.data.storage.OutputPathResolver;
import ru.macstudio.colorpicker.data.storage.PreferencesDockStateRepository;
import ru.macstudio.colorpicker.data.storage.PreferencesThemeRepository;
import ru.macstudio.colorpicker.data.theme.PropertiesThemeSource;
import ru.macstudio.colorpicker.domain.exception.StandControlsMetricsException;
import ru.macstudio.colorpicker.domain.exception.StandGeometryException;
import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.exception.ThemeException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.DockState;
import ru.macstudio.colorpicker.domain.model.MainColorRole;
import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.model.StandLighting;
import ru.macstudio.colorpicker.domain.model.ThemeCatalogModel;
import ru.macstudio.colorpicker.domain.model.ThemeModel;
import ru.macstudio.colorpicker.domain.model.WindowBounds;
import ru.macstudio.colorpicker.data.input.SpaceMouseReportParser;
import ru.macstudio.colorpicker.domain.service.PaletteService;

/** Проверки слоя данных: JSON-маппер, репозиторий, пути, ошибки, немедленная запись. */
public final class DataSelfTest extends TestSuite {
    private static final PaletteService PALETTE_SERVICE = new PaletteService(new BuiltInPaletteSource(),
            new JsonDefaultColorSchemeSource());

    public DataSelfTest(TestRecorder recorder) {
        super(recorder);
    }

    public void run() {
        test("JSON round-trip with 3 selected colors (save -> parse -> load)", this::testJsonRoundTrip);
        test("JSON fallback when selected list is empty", this::testJsonFallback);
        test("JSON custom RGB main color and custom selected color", this::testCustomColorsJson);
        test("legacy JSON with non-empty palette still loads (palette ignored)", this::testLegacyPaletteJson);
        test("JSON parser: UTF-8 Cyrillic, escapes, invalid input handling", this::testJsonParser);
        test("output path normalization and colorPicker directory target", this::testOutputPath);
        test("repository: missing file empty, malformed JSON and save errors -> StorageException", this::testRepositoryErrors);
        test("immediate persistence: each state change is written to JSON at once", this::testImmediatePersist);
        test("JSON main_colors round-trip: 5 roles in order with codes/titles/glyphs, main_color mirrors BACKLIGHT", this::testMainColorsRoundTrip);
        test("JSON migration: legacy main_color fills all 5 roles; partial main_colors fills missing from legacy", this::testMainColorsMigration);
        test("stand.bin parser: v1/v2 fixtures, lighting block, bad magic, bad version, truncated, CRC mismatch",
                this::testStandBinParser);
        test("stand.bin asset: materials id 1/50/52..55, 44 windows + 4 sign inserts, lighting 44+96, K<=2.5",
                this::testStandAsset);
        test("dock state repository: empty, save, round-trip", this::testDockStateRepository);
        test("spacemouse reports: 13/7-byte fixtures, signs, scale 350, clamps, buttons edges, short/foreign reports",
                this::testSpaceMouseReportParser);
        test("theme resources and adapters: catalog wildberries/dark, required keys, bad files warnings, repository round-trip",
                this::testThemeResourcesAndRepository);
        test("default color scheme resource: icon roles/cycle parsed, missing resource empty, palette resolves presets",
                this::testDefaultColorSchemeSource);
        test("stand controls metrics resource: classpath parsed equals defaults, validation, missing/broken errors",
                this::testStandControlsMetricsResource);
    }

    private void testDefaultColorSchemeSource() {
        JsonDefaultColorSchemeSource source = new JsonDefaultColorSchemeSource();
        Optional<ru.macstudio.colorpicker.domain.model.DefaultColorScheme> loaded = source.load();
        check(loaded.isPresent(), "assets/default_scheme.json present in jar");
        ru.macstudio.colorpicker.domain.model.DefaultColorScheme raw = loaded.get();
        eq(5, raw.mainColors().size(), "default scheme has 5 main roles");
        ru.macstudio.colorpicker.domain.model.DefaultColorScheme resolved = PALETTE_SERVICE.defaultScheme();
        check(resolved != null, "PaletteService exposes resolved default scheme");
        for (MainColorRole role : MainColorRole.values()) {
            AppColor rawColor = raw.mainColors().get(role);
            check(rawColor != null, "raw role present " + role.code());
            eq(rawColor.r, resolved.mainColors().get(role).r, "resolved R " + role.code());
            eq(rawColor.g, resolved.mainColors().get(role).g, "resolved G " + role.code());
            eq(rawColor.b, resolved.mainColors().get(role).b, "resolved B " + role.code());
            AppColor preset = PALETTE_SERVICE.resolve(rawColor.r, rawColor.g, rawColor.b);
            eq(rawColor.hex(), preset.hex(), "raw resource hex equals palette-resolved " + role.code());
        }
        eq(raw.selectedColors().size(), resolved.selectedColors().size(), "resolved cycle length matches resource");
        for (int i = 0; i < raw.selectedColors().size(); i++) {
            eq(raw.selectedColors().get(i).hex(), resolved.selectedColors().get(i).hex(),
                    "resolved cycle color " + i);
        }
        check(!new JsonDefaultColorSchemeSource("/assets/missing_scheme.json").load().isPresent(),
                "missing scheme resource -> empty");
        check(!new JsonDefaultColorSchemeSource("/assets/stand_meta.json").load().isPresent(),
                "foreign JSON resource -> empty");
    }

    private JsonColorStateRepository repository(Path path) {
        return new JsonColorStateRepository(path, PALETTE_SERVICE);
    }

    private Path save(ColorState state, Path path) {
        repository(path).save(state);
        return path.toAbsolutePath().normalize();
    }

    private ColorState load(Path path) {
        return repository(path).load().orElse(null);
    }

    @SuppressWarnings("unchecked")
    private void testJsonRoundTrip() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-rt-");
        try {
            Path file = dir.resolve("sub").resolve("colors.json");
            ColorState st = new ColorState(PALETTE_SERVICE.all().get(6));
            st.addSelected(PALETTE_SERVICE.all().get(0));
            st.addSelected(PALETTE_SERVICE.all().get(7));
            st.addSelected(PALETTE_SERVICE.all().get(11));
            Path saved = save(st, file);
            eq(file.toAbsolutePath().normalize(), saved, "saved path");
            check(Files.exists(saved), "file exists");
            String text = Files.readString(saved, StandardCharsets.UTF_8);
            check(text.contains("\"window_count\": 44"), "json has window_count 44");
            check(text.contains("\"schema_version\": \"1.0\""), "json has schema_version");
            check(text.contains("\"assignment\""), "json has assignment");
            check(text.contains("\"вставка_угол_4_окно_11\""), "json has last model name");
            check(text.contains("\"Фиолетовый WB\""), "json keeps Cyrillic readable");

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
            eq(List.of(72, 17, 115), main.get("rgb"), "main rgb");
            eq("#481173", main.get("hex"), "main hex");
            eq("B1", main.get("code"), "main code");
            eq("Фиолетовый WB", main.get("name"), "main name");
            List<Object> mainRoles = (List<Object>) root.get("main_colors");
            eq(5, mainRoles.size(), "main_colors has 5 role nodes");
            MainColorRole[] roles = MainColorRole.values();
            for (int i = 0; i < 5; i++) {
                Map<String, Object> roleNode = (Map<String, Object>) mainRoles.get(i);
                eq(roles[i].code(), roleNode.get("role"), "main_colors role order " + i);
                eq(roles[i].title(), roleNode.get("role_name"), "main_colors role_name " + i);
                eq(roles[i].glyph(), roleNode.get("glyph"), "main_colors glyph " + i);
                eq("#481173", roleNode.get("hex"), "main_colors color hex " + i);
                eq("B1", roleNode.get("code"), "main_colors color code " + i);
            }

            List<Object> selected = (List<Object>) root.get("selected_colors");
            eq(3, selected.size(), "selected nodes");
            String[] expectedHex = {"#FCEE0A", "#CB11AB", "#E9C8FF"};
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
            for (MainColorRole role : MainColorRole.values()) {
                eq(st.getMainColor(role), loaded.getMainColor(role), "loaded role color " + role.code());
            }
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
    private void testJsonFallback() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-fb-");
        try {
            Path file = dir.resolve("colors.json");
            ColorState st = new ColorState(PALETTE_SERVICE.all().get(7));
            Path saved = save(st, file);
            Map<String, Object> root = (Map<String, Object>) Json.parse(Files.readString(saved, StandardCharsets.UTF_8));
            Map<String, Object> cycle = (Map<String, Object>) root.get("cycle");
            eq(1, ((Number) cycle.get("length")).intValue(), "fallback cycle length");
            eq(Boolean.TRUE, cycle.get("fallback_to_main_color"), "fallback flag");
            eq("main_color", cycle.get("source"), "fallback source");
            check(root.get("palette") instanceof List<?>, "palette is array in fallback JSON");
            List<Object> paletteNodes = (List<Object>) root.get("palette");
            eq(0, paletteNodes.size(), "palette empty in fallback JSON");
            List<Object> mainRoles = (List<Object>) root.get("main_colors");
            eq(5, mainRoles.size(), "fallback main_colors 5 roles");
            for (Object nodeObj : mainRoles) {
                Map<String, Object> node = (Map<String, Object>) nodeObj;
                eq("#CB11AB", node.get("hex"), "fallback role hex " + node.get("role"));
            }
            List<Object> selected = (List<Object>) root.get("selected_colors");
            eq(0, selected.size(), "selected empty");
            List<Object> assignment = (List<Object>) root.get("assignment");
            eq(44, assignment.size(), "fallback assignment size");
            for (int w = 1; w <= 44; w++) {
                Map<String, Object> node = (Map<String, Object>) assignment.get(w - 1);
                eq(List.of(203, 17, 171), node.get("rgb"), "fallback rgb at " + w);
                eq("#CB11AB", node.get("hex"), "fallback hex at " + w);
                eq(0, ((Number) node.get("color_index_in_cycle")).intValue(), "fallback index at " + w);
            }
            ColorState loaded = load(saved);
            eq(PALETTE_SERVICE.all().get(7), loaded.getMainColor(), "fallback loaded main");
            for (MainColorRole role : MainColorRole.values()) {
                eq(PALETTE_SERVICE.all().get(7), loaded.getMainColor(role), "fallback loaded role " + role.code());
            }
            eq(0, loaded.getSelectedColors().size(), "fallback loaded selected");
            eq(1, loaded.cycleLength(), "fallback loaded cycle length");
        } finally {
            deleteTree(dir);
        }
    }

    @SuppressWarnings("unchecked")
    private void testCustomColorsJson() throws IOException {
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
    private void testLegacyPaletteJson() throws IOException {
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
            main.put("name", "Фиолетовый WB");
            main.put("rgb", List.of(72, 17, 115));
            main.put("hex", "#481173");
            root.put("main_color", main);
            List<Object> sel = new ArrayList<>();
            Map<String, Object> first = new LinkedHashMap<>();
            first.put("position", 1);
            first.put("code", "A1");
            first.put("name", "Неон жёлтый");
            first.put("rgb", List.of(252, 238, 10));
            first.put("hex", "#FCEE0A");
            sel.add(first);
            Map<String, Object> second = new LinkedHashMap<>();
            second.put("position", 2);
            second.put("code", "B1");
            second.put("name", "Фиолетовый WB");
            second.put("rgb", List.of(72, 17, 115));
            second.put("hex", "#481173");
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
            for (MainColorRole role : MainColorRole.values()) {
                eq(PALETTE_SERVICE.all().get(6), loaded.getMainColor(role),
                        "legacy main_color assigned to role " + role.code());
            }
            eq(3, loaded.getSelectedColors().size(), "legacy selected loaded");
            eq(PALETTE_SERVICE.all().get(0), loaded.getSelectedColors().get(0), "legacy first selected");
            eq(PALETTE_SERVICE.all().get(6), loaded.getSelectedColors().get(1), "legacy palette selected");
            eq(PALETTE_SERVICE.resolve(11, 22, 33), loaded.getSelectedColors().get(2), "legacy custom selected");
            eq(1, loaded.activeIndexForMain(), "legacy active index matches main at position 2");

            Path resaved = save(loaded, dir.resolve("resaved.json"));
            Map<String, Object> resavedRoot = (Map<String, Object>) Json.parse(
                    Files.readString(resaved, StandardCharsets.UTF_8));
            check(((List<Object>) resavedRoot.get("palette")).isEmpty(), "resaved palette is empty");
            List<Object> resavedRoles = (List<Object>) resavedRoot.get("main_colors");
            eq(5, resavedRoles.size(), "resaved legacy file writes 5 main roles");
            for (Object nodeObj : resavedRoles) {
                eq("#481173", ((Map<String, Object>) nodeObj).get("hex"), "migrated role hex");
            }
            eq("#481173", ((Map<String, Object>) resavedRoot.get("main_color")).get("hex"),
                    "resaved main_color mirrors BACKLIGHT");
        } finally {
            deleteTree(dir);
        }
    }

    private void testJsonParser() {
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

    private void testOutputPath() {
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
        Path target = OutputPathResolver.resolve("my.json");
        eq("my.json", target.getFileName().toString(), "--out file target");
        Path fakeHome = Path.of("fake-home").toAbsolutePath();
        eq(fakeHome.resolve("Library").resolve("Application Support").resolve("Mac Studio Color Picker").resolve("colors.json"),
                OutputPathResolver.appDataPath(fakeHome), "app mode path under Application Support");
        if (System.getenv("COLOR_PICKER_OUT") == null) {
            String before = System.getProperty("colorpicker.app");
            System.setProperty("colorpicker.app", "true");
            try {
                check(OutputPathResolver.resolveDefault().equals(OutputPathResolver.appDataPath(Path.of(System.getProperty("user.home")))),
                        "app mode default path is under Application Support");
                eq(OutputPathResolver.appDataPath(Path.of(System.getProperty("user.home"))), OutputPathResolver.resolve(""),
                        "blank --out falls back to the app mode path");
            } finally {
                if (before == null) {
                    System.clearProperty("colorpicker.app");
                } else {
                    System.setProperty("colorpicker.app", before);
                }
            }
        }
    }

    private void testRepositoryErrors() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-repo-");
        try {
            Path missing = dir.resolve("nope").resolve("colors.json");
            Optional<ColorState> empty = repository(missing).load();
            check(empty.isEmpty(), "missing file -> Optional.empty");

            Path broken = dir.resolve("broken.json");
            Files.writeString(broken, "{ \"main_color\": ", StandardCharsets.UTF_8);
            boolean thrown = false;
            try {
                repository(broken).load();
            } catch (StorageException ex) {
                thrown = true;
            }
            check(thrown, "malformed JSON -> StorageException");

            Path notObject = dir.resolve("not_object.json");
            Files.writeString(notObject, "[1,2,3]", StandardCharsets.UTF_8);
            thrown = false;
            try {
                repository(notObject).load();
            } catch (StorageException ex) {
                thrown = ex.getMessage().contains("JSON-объект");
            }
            check(thrown, "non-object root -> StorageException");

            Path blocker = dir.resolve("blocker");
            Files.writeString(blocker, "file", StandardCharsets.UTF_8);
            Path impossible = blocker.resolve("colors.json");
            thrown = false;
            try {
                repository(impossible).save(new ColorState(PALETTE_SERVICE.all().get(0)));
            } catch (StorageException ex) {
                thrown = true;
            }
            check(thrown, "unwritable path -> StorageException");

            JsonColorStateRepository repo = repository(dir.resolve("ok.json"));
            check(repo.locationDescription().endsWith("ok.json"), "location description contains path");
            check(repo.path().isAbsolute(), "repository path is absolute");
        } finally {
            deleteTree(dir);
        }
    }

    @SuppressWarnings("unchecked")
    private void testImmediatePersist() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-persist-");
        try {
            Path file = dir.resolve("colors.json");
            ColorState st = new ColorState(PALETTE_SERVICE.all().get(0));
            save(st, file);
            save(st, file);
            Map<String, Object> root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            eq("#FCEE0A", ((Map<String, Object>) root.get("main_color")).get("hex"), "initial save main");
            eq(0, ((List<Object>) root.get("selected_colors")).size(), "initial save selected empty");
            eq(0, ((List<Object>) root.get("palette")).size(), "palette empty in JSON");

            st.setMainColor(PALETTE_SERVICE.resolve(203, 17, 171));
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            eq("#CB11AB", ((Map<String, Object>) root.get("main_color")).get("hex"), "main edit persisted immediately");
            eq("B2", ((Map<String, Object>) root.get("main_color")).get("code"), "palette code resolved in JSON");

            st.addSelected(PALETTE_SERVICE.all().get(0));
            st.addSelected(PALETTE_SERVICE.all().get(11));
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            List<Object> selected = (List<Object>) root.get("selected_colors");
            eq(2, selected.size(), "added colors persisted immediately");
            eq("#FCEE0A", ((Map<String, Object>) selected.get(0)).get("hex"), "first added color in JSON");
            eq("#E9C8FF", ((Map<String, Object>) selected.get(1)).get("hex"), "second added color in JSON");

            st.setMainColor(PALETTE_SERVICE.resolve(1, 2, 3));
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            eq("#010203", ((Map<String, Object>) root.get("main_color")).get("hex"), "picker edit persisted immediately");
            selected = (List<Object>) root.get("selected_colors");
            eq("#FCEE0A", ((Map<String, Object>) selected.get(0)).get("hex"), "selected kept after main edit in JSON");

            st.moveUp(1);
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            selected = (List<Object>) root.get("selected_colors");
            eq("#E9C8FF", ((Map<String, Object>) selected.get(0)).get("hex"), "move persisted immediately");

            st.removeSelected(0);
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            selected = (List<Object>) root.get("selected_colors");
            eq(1, selected.size(), "remove persisted immediately");
            eq("#FCEE0A", ((Map<String, Object>) selected.get(0)).get("hex"), "remaining color in JSON");

            st.clearSelected();
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            eq(0, ((List<Object>) root.get("selected_colors")).size(), "clear persisted immediately");
            eq(Boolean.TRUE, ((Map<String, Object>) root.get("cycle")).get("fallback_to_main_color"), "fallback flag");
            eq(0, ((List<Object>) root.get("palette")).size(), "palette still empty after edits");

            // Правка конкретной роли пишется в main_colors и не меняет зеркало main_color (BACKLIGHT).
            st.setMainColor(MainColorRole.LAPLACIAN, PALETTE_SERVICE.all().get(1));
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            eq("#010203", ((Map<String, Object>) root.get("main_color")).get("hex"),
                    "non-BACKLIGHT role edit keeps main_color mirror");
            Map<String, Object> lapNode = roleNode(root, MainColorRole.LAPLACIAN);
            eq("#00F0FF", lapNode.get("hex"), "LAPLACIAN role persisted to main_colors");
            Map<String, Object> backNode = roleNode(root, MainColorRole.BACKLIGHT);
            eq("#010203", backNode.get("hex"), "BACKLIGHT role kept after LAPLACIAN edit");
            st.setMainColor(MainColorRole.BACKLIGHT, PALETTE_SERVICE.all().get(2));
            save(st, file);
            root = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            eq("#FF2A6D", ((Map<String, Object>) root.get("main_color")).get("hex"),
                    "BACKLIGHT edit updates main_color mirror");
            eq("#00F0FF", roleNode(root, MainColorRole.LAPLACIAN).get("hex"),
                    "LAPLACIAN kept after BACKLIGHT edit");
        } finally {
            deleteTree(dir);
        }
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

    @SuppressWarnings("unchecked")
    private void testMainColorsRoundTrip() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-roles-");
        try {
            Path file = dir.resolve("colors.json");
            EnumMap<MainColorRole, AppColor> colors = new EnumMap<>(MainColorRole.class);
            colors.put(MainColorRole.BACKLIGHT, PALETTE_SERVICE.all().get(7));              // B2
            colors.put(MainColorRole.INFINITY, PALETTE_SERVICE.all().get(1));               // A2
            colors.put(MainColorRole.CLOSED_DOUBLE_INTEGRAL, PALETTE_SERVICE.all().get(12)); // C1
            colors.put(MainColorRole.LAPLACIAN, PALETTE_SERVICE.all().get(18));             // D1
            colors.put(MainColorRole.PARTIAL_DERIVATIVE, PALETTE_SERVICE.all().get(5));     // A6
            ColorState st = new ColorState(colors);
            st.addSelected(PALETTE_SERVICE.all().get(0));
            Path saved = save(st, file);
            Map<String, Object> root = (Map<String, Object>) Json.parse(Files.readString(saved, StandardCharsets.UTF_8));
            List<Object> nodes = (List<Object>) root.get("main_colors");
            eq(5, nodes.size(), "five role nodes");
            int idx = 0;
            for (MainColorRole role : MainColorRole.values()) {
                Map<String, Object> node = (Map<String, Object>) nodes.get(idx++);
                AppColor expected = colors.get(role);
                eq(role.code(), node.get("role"), "role code field " + role.code());
                eq(role.title(), node.get("role_name"), "role name field " + role.code());
                eq(role.glyph(), node.get("glyph"), "role glyph field " + role.code());
                eq(List.of(expected.r, expected.g, expected.b), node.get("rgb"), "role rgb " + role.code());
                eq(expected.hex(), node.get("hex"), "role hex " + role.code());
                eq(expected.code, node.get("code"), "role palette code " + role.code());
                eq(expected.displayName(), node.get("name"), "role color name " + role.code());
            }
            Map<String, Object> mirror = (Map<String, Object>) root.get("main_color");
            eq(colors.get(MainColorRole.BACKLIGHT).hex(), mirror.get("hex"), "main_color mirrors BACKLIGHT hex");
            eq(colors.get(MainColorRole.BACKLIGHT).code, mirror.get("code"), "main_color mirrors BACKLIGHT code");

            ColorState loaded = load(saved);
            check(loaded != null, "state loaded from main_colors");
            for (MainColorRole role : MainColorRole.values()) {
                eq(colors.get(role), loaded.getMainColor(role), "loaded role color equals saved " + role.code());
            }
            eq(MainColorRole.BACKLIGHT, loaded.activeMainRole(), "loaded active role defaults BACKLIGHT");
            eq(List.of(PALETTE_SERVICE.all().get(0)), loaded.getSelectedColors(), "loaded selected preserved");
            loaded.clearSelected();
            eq(colors.get(MainColorRole.BACKLIGHT), loaded.assignment().get(0).color(),
                    "fallback assignment uses loaded BACKLIGHT role color");
            eq(colors.get(MainColorRole.BACKLIGHT), loaded.assignment().get(43).color(),
                    "fallback window 44 uses loaded BACKLIGHT role color");
        } finally {
            deleteTree(dir);
        }
    }

    @SuppressWarnings("unchecked")
    private void testMainColorsMigration() throws IOException {
        Path dir = Files.createTempDirectory("cp-selftest-roles-mig-");
        try {
            // Старый файл: только main_color -> цвет присваивается всем 5 ролям.
            Map<String, Object> legacyRoot = new LinkedHashMap<>();
            legacyRoot.put("schema", ColorJsonMapper.SCHEMA);
            legacyRoot.put("schema_version", ColorJsonMapper.SCHEMA_VERSION);
            Map<String, Object> legacyMain = new LinkedHashMap<>();
            legacyMain.put("rgb", List.of(72, 17, 115));
            legacyMain.put("hex", "#481173");
            legacyRoot.put("main_color", legacyMain);
            Path legacyFile = dir.resolve("legacy_only_main.json");
            Files.writeString(legacyFile, Json.stringify(legacyRoot), StandardCharsets.UTF_8);
            ColorState legacyLoaded = load(legacyFile);
            check(legacyLoaded != null, "legacy only-main loaded");
            for (MainColorRole role : MainColorRole.values()) {
                eq("B1", legacyLoaded.getMainColor(role).code, "legacy main migrated to role " + role.code());
            }

            // Частичный main_colors: заданные роли читаются, отсутствующие добираются из legacy main_color.
            Map<String, Object> partialRoot = new LinkedHashMap<>();
            partialRoot.put("schema", ColorJsonMapper.SCHEMA);
            Map<String, Object> legacyFallback = new LinkedHashMap<>();
            legacyFallback.put("rgb", List.of(203, 17, 171));
            legacyFallback.put("hex", "#CB11AB");
            partialRoot.put("main_color", legacyFallback);
            List<Object> roleNodes = new ArrayList<>();
            Map<String, Object> backNode = new LinkedHashMap<>();
            backNode.put("role", "BACKLIGHT");
            backNode.put("rgb", List.of(252, 238, 10));
            backNode.put("hex", "#FCEE0A");
            roleNodes.add(backNode);
            Map<String, Object> infNode = new LinkedHashMap<>();
            infNode.put("role", "INFINITY");
            infNode.put("rgb", List.of(0, 240, 255));
            infNode.put("hex", "#00F0FF");
            roleNodes.add(infNode);
            Map<String, Object> unknownNode = new LinkedHashMap<>();
            unknownNode.put("role", "UNKNOWN_ROLE");
            unknownNode.put("rgb", List.of(1, 2, 3));
            unknownNode.put("hex", "#010203");
            roleNodes.add(unknownNode);
            partialRoot.put("main_colors", roleNodes);
            Path partialFile = dir.resolve("partial_main_colors.json");
            Files.writeString(partialFile, Json.stringify(partialRoot), StandardCharsets.UTF_8);
            ColorState partialLoaded = load(partialFile);
            check(partialLoaded != null, "partial main_colors loaded");
            eq("A1", partialLoaded.getMainColor(MainColorRole.BACKLIGHT).code, "explicit BACKLIGHT loaded");
            eq("A2", partialLoaded.getMainColor(MainColorRole.INFINITY).code, "explicit INFINITY loaded");
            eq("B2", partialLoaded.getMainColor(MainColorRole.CLOSED_DOUBLE_INTEGRAL).code,
                    "missing CLOSED_DOUBLE_INTEGRAL filled from legacy main_color");
            eq("B2", partialLoaded.getMainColor(MainColorRole.LAPLACIAN).code,
                    "missing LAPLACIAN filled from legacy main_color");
            eq("B2", partialLoaded.getMainColor(MainColorRole.PARTIAL_DERIVATIVE).code,
                    "missing PARTIAL_DERIVATIVE filled from legacy main_color");

            // Пустой/отсутствующий main_color без main_colors -> цвет по умолчанию всем ролям.
            Path emptyFile = dir.resolve("empty.json");
            Files.writeString(emptyFile, "{\"schema\":\"macstudio.colorpicker.colors\"}", StandardCharsets.UTF_8);
            ColorState emptyLoaded = load(emptyFile);
            check(emptyLoaded != null, "file without colors loaded with defaults");
            for (MainColorRole role : MainColorRole.values()) {
                eq(PALETTE_SERVICE.defaultColor(), emptyLoaded.getMainColor(role),
                        "default color applied to role " + role.code());
            }
        } finally {
            deleteTree(dir);
        }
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

    private void testStandBinParser() {
        byte[] data = standFixture();
        StandGeometry geometry = StandBinParser.parse(data);
        eq(1, geometry.parts.length, "part count");
        eq("window_01", geometry.parts[0].name(), "part name");
        eq(2, geometry.parts[0].id(), "part id");
        eq(4, geometry.ids.length, "vertex count");
        eq(6, geometry.indices.length, "index count");
        eq(2, geometry.ids[0], "vertex id");
        eq(10.0f, geometry.positions[3], "second vertex x");
        eq(1.0f, geometry.normals[5], "first vertex normal z");
        eq(20.0f, geometry.boundsMax[0], "bounds max x");
        check(geometry.lighting.isEmpty(), "v1 fixture has empty lighting");
        expectStandFailure(mutate(data, bytes -> bytes[0] = 'X'), "сигнатура");
        expectStandFailure(mutate(data, bytes -> bytes[4] = 3), "версия");
        expectStandFailure(java.util.Arrays.copyOf(data, data.length - 10), "Контрольная сумма");
        expectStandFailure(mutate(data, bytes -> bytes[bytes.length - 1] ^= 1), "Контрольная сумма");

        byte[] v2 = standV2Fixture();
        StandGeometry lit = StandBinParser.parse(v2);
        eq(1, lit.parts.length, "v2 part count");
        eq(4, lit.ids.length, "v2 vertex count");
        check(!lit.lighting.isEmpty(), "v2 fixture has lighting");
        eq(StandLighting.WINDOW_COUNT * 3, lit.lighting.windowLeds.length, "v2 window LED positions");
        eq(StandLighting.SIGN_LED_COUNT * 3, lit.lighting.signLeds.length, "v2 sign LED positions");
        eq(StandLighting.SIGN_COUNT, lit.lighting.signStarts.length, "v2 sign starts");
        eq(StandLighting.SIGN_COUNT, lit.lighting.signCounts.length, "v2 sign counts");
        eq(StandLighting.RIBBON_STATION_COUNT * 3, lit.lighting.ribbonPoints.length, "v2 ribbon points");
        eq(StandLighting.RIBBON_STATION_COUNT * 3, lit.lighting.ribbonTangents.length, "v2 ribbon tangents");
        eq(StandLighting.RIBBON_STATION_COUNT * 3, lit.lighting.ribbonNormals.length, "v2 ribbon normals");
        eq(StandLighting.NORMALIZED_COUNT * 3, lit.lighting.gains.length, "v2 gains RGB");
        eq(StandLighting.NORMALIZED_COUNT, lit.lighting.contrast.length, "v2 contrast K");
        eq(1.5f, lit.lighting.windowLeds[0], "v2 window LED x marker");
        eq(-2.5f, lit.lighting.signLeds[5], "v2 sign LED marker");
        eq(0, lit.lighting.signStarts[0], "v2 sign start 0");
        eq(23, lit.lighting.signCounts[0], "v2 sign count 0");
        eq(74, lit.lighting.signStarts[3], "v2 sign start 3");
        eq(22, lit.lighting.signCounts[3], "v2 sign count 3");
        eq(7.5f, lit.lighting.ribbonPoints[0], "v2 ribbon point marker");
        eq(-0.6f, lit.lighting.ribbonTangents[2], "v2 ribbon tangent marker");
        eq(-0.8f, lit.lighting.ribbonNormals[1], "v2 ribbon normal down marker");
        eq(2.25f, lit.lighting.gains[1], "v2 gain marker");
        eq(1.25f, lit.lighting.contrast[47], "v2 K marker");
        expectStandFailure(mutate(v2, bytes -> bytes[0] = 'X'), "сигнатура");
        expectStandFailure(mutate(v2, bytes -> bytes[4] = 3), "версия");
        expectStandFailure(mutateWithCrc(v2, bytes -> bytes[v2.length - 4 - STAND_LIGHTING_BYTES] = 'X'),
                "блок освещения");
        expectStandFailure(mutate(v2, bytes -> bytes[bytes.length - 1] ^= 1), "Контрольная сумма");
    }

    private static final int STAND_LIGHTING_BYTES = 4 + 5 * 4 + (StandLighting.WINDOW_COUNT * 3
            + StandLighting.SIGN_LED_COUNT * 3 + StandLighting.RIBBON_STATION_COUNT * 9
            + StandLighting.NORMALIZED_COUNT * 3 + StandLighting.NORMALIZED_COUNT) * 4
            + StandLighting.SIGN_COUNT * 2 * 4;

    private void testStandAsset() throws IOException {
        StandGeometry geometry;
        try (java.io.InputStream input = DataSelfTest.class.getResourceAsStream("/assets/stand.bin")) {
            check(input != null, "assets/stand.bin is packed into the jar");
            if (input == null) {
                return;
            }
            geometry = StandBinParser.parse(input.readAllBytes());
        }
        eq(64, StandGeometry.ID_COUNT, "id space for materials and synthetic parts");
        check(geometry.hasPartId(StandGeometry.ID_BODY), "asset has walls id 1");
        check(geometry.hasPartId(StandGeometry.ID_METAL), "asset has metal body id 50");
        int footParts = 0;
        for (StandGeometry.Part part : geometry.parts) {
            if (part.id() == StandGeometry.ID_FOOT && part.name().startsWith("foot_")) {
                footParts++;
            }
        }
        eq(4, footParts, "asset has 4 feet id 51 named foot_1..4");
        for (int id = StandGeometry.ID_WINDOW_FIRST; id <= StandGeometry.ID_SIGN_LAST; id++) {
            check(geometry.hasPartId(id), "asset has part id " + id);
        }
        for (int id = StandGeometry.ID_BACKING_FIRST; id <= StandGeometry.ID_BACKING_LAST; id++) {
            check(geometry.hasPartId(id), "asset has corner backing id " + id);
        }
        check(!geometry.hasPartId(StandGeometry.ID_BACKLIGHT), "backlight id has no geometry");
        check(!geometry.hasPartId(StandGeometry.ID_RIBBON), "ribbon id is synthetic");
        check(!geometry.hasPartId(StandGeometry.ID_TABLE), "table id is synthetic");
        boolean signInsertFound = false;
        boolean oldSignPanelFound = false;
        for (StandGeometry.Part part : geometry.parts) {
            if (part.id() == StandGeometry.ID_SIGN_FIRST && part.name().contains("вставка")) {
                signInsertFound = true;
            }
            if (part.name().startsWith("sign_")) {
                oldSignPanelFound = true;
            }
        }
        check(signInsertFound, "sign id 46 is a 5 mm insert");
        check(!oldSignPanelFound, "old 8 mm sign panels are replaced by inserts");
        float dx = geometry.boundsMax[0] - geometry.boundsMin[0];
        float dy = geometry.boundsMax[1] - geometry.boundsMin[1];
        float dz = geometry.boundsMax[2] - geometry.boundsMin[2];
        check(dx > 280f && dx < 300f, "asset width ~290: " + dx);
        check(dz > 280f && dz < 300f, "asset depth ~290: " + dz);
        check(dy > 120f && dy < 200f, "asset height sane: " + dy);
        check(geometry.ids.length >= 10_000 && geometry.ids.length <= 3_000_000,
                "vertex count sane: " + geometry.ids.length);
        StandLighting lighting = geometry.lighting;
        check(!lighting.isEmpty(), "asset lighting block is present");
        eq(StandLighting.WINDOW_COUNT * 3, lighting.windowLeds.length, "44 window LED positions");
        eq(StandLighting.SIGN_LED_COUNT * 3, lighting.signLeds.length, "96 sign LED positions");
        eq(StandLighting.SIGN_COUNT, lighting.signStarts.length, "4 sign groups");
        eq(StandLighting.SIGN_COUNT, lighting.signCounts.length, "4 sign group counts");
        int signSum = 0;
        for (int s = 0; s < StandLighting.SIGN_COUNT; s++) {
            check(lighting.signCounts[s] > 0, "sign group not empty: " + s);
            check(lighting.signStarts[s] >= 0
                            && lighting.signStarts[s] + lighting.signCounts[s] <= StandLighting.SIGN_LED_COUNT,
                    "sign group inside 96 positions: " + s);
            signSum += lighting.signCounts[s];
        }
        eq(StandLighting.SIGN_LED_COUNT, signSum, "sign groups cover 96 LEDs");
        eq(StandLighting.RIBBON_STATION_COUNT * 3, lighting.ribbonPoints.length, "96 ribbon points");
        eq(StandLighting.RIBBON_STATION_COUNT * 3, lighting.ribbonTangents.length, "96 ribbon tangents");
        eq(StandLighting.RIBBON_STATION_COUNT * 3, lighting.ribbonNormals.length, "96 ribbon normals");
        eq(StandLighting.NORMALIZED_COUNT * 3, lighting.gains.length, "48 RGB gain triples");
        eq(StandLighting.NORMALIZED_COUNT, lighting.contrast.length, "48 K values");
        for (int item = 0; item < StandLighting.NORMALIZED_COUNT; item++) {
            check(Float.isFinite(lighting.contrast[item]) && lighting.contrast[item] > 0f
                            && lighting.contrast[item] <= 2.5f,
                    "K within K_max 2.5 at " + item + ": " + lighting.contrast[item]);
            for (int channel = 0; channel < 3; channel++) {
                float gain = lighting.gains[item * 3 + channel];
                check(Float.isFinite(gain) && gain > 0f, "gain positive at " + item + " channel " + channel);
            }
        }
        for (int station = 0; station < StandLighting.RIBBON_STATION_COUNT; station++) {
            float ny = lighting.ribbonNormals[station * 3 + 1];
            check(ny < 0f, "ribbon normal points down at station " + station + ": " + ny);
            float tx = lighting.ribbonTangents[station * 3];
            float tz = lighting.ribbonTangents[station * 3 + 2];
            check(Math.abs(Math.sqrt(tx * tx + tz * tz) - 1f) < 0.02f,
                    "ribbon tangent is horizontal unit at station " + station);
        }
    }

    private static byte[] standFixture() {
        return withCrc(standBody(1, false));
    }

    private static byte[] standV2Fixture() {
        java.nio.ByteBuffer light = java.nio.ByteBuffer.allocate(STAND_LIGHTING_BYTES)
                .order(java.nio.ByteOrder.LITTLE_ENDIAN);
        light.put("LGT2".getBytes(StandardCharsets.US_ASCII));
        light.putInt(StandLighting.WINDOW_COUNT).putInt(StandLighting.SIGN_COUNT)
                .putInt(StandLighting.SIGN_LED_COUNT).putInt(StandLighting.RIBBON_STATION_COUNT)
                .putInt(StandLighting.NORMALIZED_COUNT);
        for (int i = 0; i < StandLighting.WINDOW_COUNT * 3; i++) {
            light.putFloat(i == 0 ? 1.5f : 0f);
        }
        int[] starts = {0, 23, 52, 74};
        int[] counts = {23, 29, 22, 22};
        for (int value : starts) {
            light.putInt(value);
        }
        for (int value : counts) {
            light.putInt(value);
        }
        for (int i = 0; i < StandLighting.SIGN_LED_COUNT * 3; i++) {
            light.putFloat(i == 5 ? -2.5f : 0f);
        }
        for (int i = 0; i < StandLighting.RIBBON_STATION_COUNT * 3; i++) {
            light.putFloat(i == 0 ? 7.5f : 0f);
        }
        for (int i = 0; i < StandLighting.RIBBON_STATION_COUNT * 3; i++) {
            light.putFloat(i == 2 ? -0.6f : 0f);
        }
        for (int i = 0; i < StandLighting.RIBBON_STATION_COUNT * 3; i++) {
            light.putFloat(i == 1 ? -0.8f : 0f);
        }
        for (int i = 0; i < StandLighting.NORMALIZED_COUNT * 3; i++) {
            light.putFloat(i == 1 ? 2.25f : 1f);
        }
        for (int i = 0; i < StandLighting.NORMALIZED_COUNT; i++) {
            light.putFloat(i == 47 ? 1.25f : 1f);
        }
        byte[] body = standBody(2, true);
        byte[] all = java.util.Arrays.copyOf(body, body.length + STAND_LIGHTING_BYTES);
        light.flip();
        light.get(all, body.length, STAND_LIGHTING_BYTES);
        return withCrc(all);
    }

    private static byte[] standBody(int version, boolean thenLighting) {
        String name = "window_01";
        java.nio.ByteBuffer head = java.nio.ByteBuffer
                .allocate(44 + 22 + name.length() + 4 * 28 + 6 * 4)
                .order(java.nio.ByteOrder.LITTLE_ENDIAN);
        head.put("MCS1".getBytes(StandardCharsets.US_ASCII)).putShort((short) version).putShort((short) 0);
        head.putInt(1).putInt(4).putInt(6);
        head.putFloat(0f).putFloat(0f).putFloat(0f).putFloat(20f).putFloat(10f).putFloat(20f);
        head.putShort((short) name.length()).put(name.getBytes(StandardCharsets.UTF_8));
        head.putInt(2).putInt(0).putInt(4).putInt(0).putInt(6);
        float[][] vertices = {{0, 0, 0, 0, 0, 1, 2}, {10, 0, 0, 0, 0, 1, 2}, {10, 10, 0, 0, 0, 1, 2}, {0, 10, 0, 0, 0, 1, 2}};
        for (float[] row : vertices) {
            for (float value : row) {
                head.putFloat(value);
            }
        }
        for (int index : new int[] {0, 1, 2, 0, 2, 3}) {
            head.putInt(index);
        }
        head.flip();
        byte[] body = new byte[head.remaining()];
        head.get(body);
        return body;
    }

    private static byte[] withCrc(byte[] payload) {
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(payload);
        byte[] all = java.util.Arrays.copyOf(payload, payload.length + 4);
        java.nio.ByteBuffer.wrap(all, all.length - 4, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                .putInt((int) crc.getValue());
        return all;
    }

    private static byte[] mutate(byte[] data, java.util.function.Consumer<byte[]> change) {
        byte[] copy = data.clone();
        change.accept(copy);
        return copy;
    }

    private static byte[] mutateWithCrc(byte[] data, java.util.function.Consumer<byte[]> change) {
        byte[] copy = data.clone();
        change.accept(copy);
        return withCrc(java.util.Arrays.copyOf(copy, copy.length - 4));
    }

    private static void expectStandFailure(byte[] data, String text) {
        try {
            StandBinParser.parse(data);
            check(false, "ожидалась ошибка ассета: " + text);
        } catch (StandGeometryException expected) {
            check(expected.getMessage() != null && expected.getMessage().contains(text),
                    "текст ошибки содержит «" + text + "»: " + expected.getMessage());
        }
    }

    private void testDockStateRepository() throws Exception {
        java.util.prefs.Preferences node = java.util.prefs.Preferences.userRoot()
                .node("macstudio/colorpicker/selftest-" + System.nanoTime());
        try {
            PreferencesDockStateRepository repository = new PreferencesDockStateRepository(node);
            check(repository.load().isEmpty(), "no saved state");
            check(repository.loadScreenId().isEmpty(), "no saved screen id");
            repository.save(new DockState(false, 10, 20, 800, 500));
            java.util.Optional<DockState> loaded = repository.load();
            check(loaded.isPresent(), "state saved");
            eq(new DockState(false, 10, 20, 800, 500), loaded.get(), "state round-trip");
            repository.saveScreenId("DELL U2720D");
            eq(Optional.of("DELL U2720D"), repository.loadScreenId(), "screen id round-trip");
            repository.saveScreenId("   ");
            check(repository.loadScreenId().isEmpty(), "blank screen id clears saved screen");
            check(repository.loadWindowBounds().isEmpty(), "no saved main window bounds");
            repository.saveWindowBounds(new WindowBounds(100, 120, 1400, 900));
            eq(Optional.of(new WindowBounds(100, 120, 1400, 900)), repository.loadWindowBounds(),
                    "main window bounds round-trip");
            repository.saveWindowBounds(new WindowBounds(40, 70, 1000, 700));
            eq(Optional.of(new WindowBounds(40, 70, 1000, 700)), repository.loadWindowBounds(),
                    "main window bounds overwritten with new values");
            check(repository.loadDividerLeftCellWidth().isEmpty(), "no saved divider position");
            repository.saveDividerLeftCellWidth(688);
            eq(java.util.OptionalInt.of(688), repository.loadDividerLeftCellWidth(),
                    "divider left cell width round-trip");
            repository.saveDividerLeftCellWidth(0);
            check(repository.loadDividerLeftCellWidth().isEmpty(),
                    "zero divider width clears saved divider position");
        } finally {
            node.removeNode();
        }
    }

    private void testThemeResourcesAndRepository() throws Exception {
        PropertiesThemeSource source = new PropertiesThemeSource();
        ThemeCatalogModel catalog = source.loadCatalog();
        check(catalog.warnings().isEmpty(), "built-in catalog has no warnings: " + catalog.warnings());
        eq(2, catalog.themes().size(), "built-in catalog has two themes");
        eq(List.of("wildberries", "dark"),
                catalog.themes().stream().map(ThemeModel::id).toList(), "catalog order wildberries, dark");
        ThemeModel wb = catalog.find("wildberries").orElseThrow();
        ThemeModel dark = catalog.find("dark").orElseThrow();
        eq("Wildberries", wb.displayName(), "wildberries display name");
        eq("Dark", dark.displayName(), "dark display name");
        eq("dark", wb.property("@baseTheme"), "wildberries baseTheme dark");
        eq("dark", dark.property("@baseTheme"), "dark baseTheme dark");
        eq("#0F0618", wb.property("@bgDeep"), "WB bgDeep variable");
        eq("#07040D", dark.property("@bgDeep"), "dark bgDeep variable");
        eq("@bgDeep", wb.property("MacStudio.bgDeepColor"), "WB UI color key references variable");
        eq("#07040D", dark.property("@bgDeep"), "dark UI color key references variable");
        eq("0.120,0.095,0.155", wb.property("MacStudio.render.metalBase"), "WB render metalBase");
        eq("0.105,0.112,0.135", dark.property("MacStudio.render.metalBase"), "dark render metalBase");
        eq("/assets/app_icon_wb.png", wb.property("MacStudio.iconResource"), "WB icon resource");
        eq("/assets/app_icon.png", dark.property("MacStudio.iconResource"), "dark icon resource");
        eq(wb.properties().keySet(), dark.properties().keySet(), "both themes declare the same key set");

        List<String> standard = List.of("Panel.background", "Viewport.background", "ScrollPane.background",
                "Label.foreground", "Label.disabledForeground", "TextField.background", "TextField.foreground",
                "TextField.caretForeground", "TextField.selectionBackground", "TextField.selectionForeground",
                "TextField.borderColor", "TextField.focusedBorderColor", "Component.focusColor",
                "Component.focusedBorderColor", "Button.background", "Button.foreground", "Button.hoverBackground",
                "Button.pressedBackground", "Button.disabledText", "Button.focusedBorderColor", "ScrollBar.track",
                "ScrollBar.thumb", "ScrollBar.hoverThumb", "ScrollBar.pressedThumb", "ToolTip.background",
                "ToolTip.foreground", "ToolTip.borderColor", "OptionPane.background",
                "OptionPane.messageForeground", "Separator.foreground");
        List<String> colors = List.of("bgDeep", "bg", "surface", "surfaceRaised", "surfaceHover", "fieldBg",
                "border", "borderLight", "text", "textSoft", "textMuted", "pink", "coral", "cyan", "ice", "purple",
                "purpleDark", "graphite", "channelRed", "channelGreen", "channelBlue", "lavender", "cardTop",
                "slotNeutral", "onColorDark", "onColorLight", "onAccent");
        List<String> render = List.of("metalBase", "graphiteAlbedo", "graphiteF0", "tableAlbedo", "tableF0",
                "keyLight", "fillLight", "rimLight", "envLow", "envMid", "envHigh", "softboxKey", "softboxFill",
                "softboxRim", "bgInner", "bgOuter", "bgGlow", "footAlbedo");
        for (ThemeModel theme : List.of(wb, dark)) {
            for (String key : standard) {
                check(theme.property(key) != null && !theme.property(key).isBlank(),
                        theme.id() + " has standard key " + key);
            }
            for (String token : colors) {
                check(theme.property("MacStudio." + token + "Color") != null, theme.id() + " has color " + token);
            }
            for (String token : render) {
                String value = theme.property("MacStudio.render." + token);
                check(value != null, theme.id() + " has render " + token);
                String[] parts = value.split(",", -1);
                eq(3, parts.length, theme.id() + " render " + token + " has 3 components");
                for (String part : parts) {
                    double v = Double.parseDouble(part.trim());
                    check(Double.isFinite(v) && v >= 0.0, theme.id() + " render " + token + " non-negative finite");
                }
            }
        }

        LinkedHashMap<String, String> ordered = new LinkedHashMap<>();
        ordered.put("b", "1");
        ordered.put("a", "2");
        ThemeModel model = new ThemeModel("x", "", ordered);
        eq("x", model.displayName(), "blank display name falls back to id");
        eq(List.of("b", "a"), new ArrayList<>(model.properties().keySet()), "ThemeModel preserves map order");
        boolean immutable = false;
        try {
            model.properties().put("c", "3");
        } catch (UnsupportedOperationException ex) {
            immutable = true;
        }
        check(immutable, "ThemeModel properties immutable");
        boolean catalogImmutable = false;
        try {
            catalog.themes().add(model);
        } catch (UnsupportedOperationException ex) {
            catalogImmutable = true;
        }
        check(catalogImmutable, "ThemeCatalogModel themes immutable");

        byte[] template;
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("assets/themes/wildberries.properties")) {
            check(in != null, "test template resource available");
            template = in.readAllBytes();
        }
        String templateText = new String(template, StandardCharsets.UTF_8);
        String badKeys = removeLine(templateText, "MacStudio.render.metalBase");
        String badNumber = templateText.replace("MacStudio.render.metalBase = 0.120,0.095,0.155",
                "MacStudio.render.metalBase = 0.1,NaN,0.3");
        String badColor = removeLine(templateText, "MacStudio.pinkColor");
        Map<String, byte[]> resources = new LinkedHashMap<>();
        resources.put("assets/themes/catalog.txt", ("# comment\n\nwildberries\nmissing\nbroken\nbadkeys\n"
                + "badnumber\nbadcolor\nBad Id\nwildberries\n").getBytes(StandardCharsets.UTF_8));
        resources.put("assets/themes/wildberries.properties", template);
        resources.put("assets/themes/broken.properties", "x=\\uZZZZ\n".getBytes(StandardCharsets.UTF_8));
        resources.put("assets/themes/badkeys.properties", badKeys.getBytes(StandardCharsets.UTF_8));
        resources.put("assets/themes/badnumber.properties", badNumber.getBytes(StandardCharsets.UTF_8));
        resources.put("assets/themes/badcolor.properties", badColor.getBytes(StandardCharsets.UTF_8));
        ClassLoader inMemory = new ClassLoader() {
            @Override
            public InputStream getResourceAsStream(String name) {
                byte[] data = resources.get(name);
                return data == null ? null : new ByteArrayInputStream(data);
            }
        };
        ThemeCatalogModel brokenCatalog = new PropertiesThemeSource(inMemory).loadCatalog();
        eq(1, brokenCatalog.themes().size(), "only valid wildberries survives broken catalog entries");
        eq("wildberries", brokenCatalog.themes().get(0).id(), "surviving theme is wildberries");
        eq(7, brokenCatalog.warnings().size(), "seven warnings for invalid id, duplicate, missing, broken, bad keys/number/color");
        boolean hasMissing = false;
        boolean hasInvalidId = false;
        boolean hasRenderWarning = false;
        for (String warning : brokenCatalog.warnings()) {
            if (warning.contains("missing")) {
                hasMissing = true;
            }
            if (warning.contains("Bad Id")) {
                hasInvalidId = true;
            }
            if (warning.contains("невалидный render-токен")) {
                hasRenderWarning = true;
            }
        }
        check(hasMissing && hasInvalidId && hasRenderWarning, "warnings describe skipped entries: " + brokenCatalog.warnings());

        ClassLoader emptyLoader = new ClassLoader() {
            @Override
            public InputStream getResourceAsStream(String name) {
                return null;
            }
        };
        ThemeCatalogModel unavailable = new PropertiesThemeSource(emptyLoader).loadCatalog();
        check(unavailable.themes().isEmpty(), "unavailable catalog returns empty themes");
        eq(1, unavailable.warnings().size(), "unavailable catalog returns one warning");
        check(new ThemeException("x") instanceof RuntimeException, "ThemeException is unchecked");

        java.util.prefs.Preferences node = java.util.prefs.Preferences.userRoot()
                .node("macstudio/colorpicker/selftest-theme-" + System.nanoTime());
        try {
            PreferencesThemeRepository repository = new PreferencesThemeRepository(node);
            check(repository.loadThemeId().isEmpty(), "theme repository starts empty");
            repository.saveThemeId("wildberries");
            eq(Optional.of("wildberries"), repository.loadThemeId(), "theme id round-trip");
            repository.saveThemeId("dark");
            eq(Optional.of("dark"), repository.loadThemeId(), "theme id overwritten");
            repository.saveThemeId("   ");
            eq(Optional.of("dark"), repository.loadThemeId(), "blank theme id does not erase saved value");
        } finally {
            node.removeNode();
        }
        java.util.prefs.Preferences removed = java.util.prefs.Preferences.userRoot()
                .node("macstudio/colorpicker/selftest-theme-removed-" + System.nanoTime());
        removed.removeNode();
        PreferencesThemeRepository brokenRepo = new PreferencesThemeRepository(removed);
        check(brokenRepo.loadThemeId().isEmpty(), "removed Preferences node load ignored");
        brokenRepo.saveThemeId("dark");
        check(brokenRepo.loadThemeId().isEmpty(), "removed Preferences node save ignored without exception");
    }

    private static String removeLine(String text, String keyPrefix) {
        StringBuilder out = new StringBuilder();
        for (String line : text.split("\n", -1)) {
            if (!line.startsWith(keyPrefix)) {
                out.append(line).append("\n");
            }
        }
        return out.toString();
    }

    private void testSpaceMouseReportParser() {
        byte[] modern = new byte[13];
        modern[0] = 1;
        putInt16(modern, 1, 175);
        putInt16(modern, 3, -175);
        putInt16(modern, 5, 350);
        putInt16(modern, 7, -70);
        putInt16(modern, 9, 140);
        putInt16(modern, 11, 700);
        SpaceMouseReportParser.Report r = SpaceMouseReportParser.parse(modern);
        check(r.hasAxes() && !r.hasButtons() && !r.legacyPartial() && r.reportId() == 1, "modern report ID 1");
        eq(-0.5f, r.x(), "modern x sign -raw/350 as in OrcaSlicer");
        eq(-0.5f, r.y(), "modern y sign +raw/350");
        eq(1f, r.z(), "modern z sign +raw/350");
        eq(-0.2f, r.pitch(), "modern Rx sign +raw/350");
        eq(0.4f, r.roll(), "modern Ry sign +raw/350");
        eq(1f, r.yaw(), "modern Rz sign +raw/350 and clamp");
        eq(175, SpaceMouseReportParser.rawInt16(modern, 1), "raw little-endian int16");

        byte[] legacyMove = new byte[7];
        legacyMove[0] = 1;
        putInt16(legacyMove, 1, 350);
        putInt16(legacyMove, 3, 350);
        putInt16(legacyMove, 5, -350);
        SpaceMouseReportParser.Report lm = SpaceMouseReportParser.parse(legacyMove);
        check(lm.hasAxes() && lm.legacyPartial() && lm.reportId() == 1, "legacy report ID 1 translation");
        eq(-1f, lm.x(), "legacy x");
        eq(1f, lm.y(), "legacy y");
        eq(-1f, lm.z(), "legacy z");
        check(Float.isNaN(lm.pitch()) && Float.isNaN(lm.roll()) && Float.isNaN(lm.yaw()), "legacy translation has no rotation");

        byte[] legacyRot = new byte[7];
        legacyRot[0] = 2;
        putInt16(legacyRot, 1, 350);
        putInt16(legacyRot, 3, -350);
        putInt16(legacyRot, 5, 175);
        SpaceMouseReportParser.Report lr = SpaceMouseReportParser.parse(legacyRot);
        check(lr.hasAxes() && lr.legacyPartial() && lr.reportId() == 2, "legacy report ID 2 rotation");
        eq(1f, lr.pitch(), "legacy Rx");
        eq(-1f, lr.roll(), "legacy Ry");
        eq(0.5f, lr.yaw(), "legacy Rz");
        check(Float.isNaN(lr.x()) && Float.isNaN(lr.y()) && Float.isNaN(lr.z()), "legacy rotation has no translation");

        byte[] buttons13 = new byte[13];
        buttons13[0] = 3;
        buttons13[1] = 0x01;
        SpaceMouseReportParser.Report b1 = SpaceMouseReportParser.parse(buttons13);
        check(b1.hasButtons() && !b1.hasAxes() && b1.reportId() == 3, "Windows report ID 3 with padding length 13");
        eq(1, b1.buttons(), "button 1 mask");
        byte[] buttons2 = {3, 0x02};
        eq(2, SpaceMouseReportParser.parse(buttons2).buttons(), "button 2 mask length 2");
        byte[] buttonsBoth = {3, 0x03, 0, 0};
        eq(3, SpaceMouseReportParser.parse(buttonsBoth).buttons(), "both buttons mask");
        eq(1, SpaceMouseReportParser.pressedEdges(0, 1), "button press edge");
        eq(0, SpaceMouseReportParser.pressedEdges(1, 1), "held button no repeat");
        eq(2, SpaceMouseReportParser.pressedEdges(1, 3), "second button edge while first held");
        eq(0, SpaceMouseReportParser.pressedEdges(3, 0), "release is not a press");

        check(!SpaceMouseReportParser.parse(new byte[0]).hasAxes(), "empty report ignored");
        check(!SpaceMouseReportParser.parse(new byte[] {1, 0, 0, 0, 0, 0}).hasAxes(), "short ID 1 ignored");
        check(!SpaceMouseReportParser.parse(new byte[] {3}).hasButtons(), "short ID 3 ignored");
        byte[] foreign = new byte[13];
        foreign[0] = 0x17;
        SpaceMouseReportParser.Report none = SpaceMouseReportParser.parse(foreign);
        check(!none.hasAxes() && !none.hasButtons(), "foreign report ID ignored");
        check(SpaceMouseReportParser.supportedDevice(0x256F, 1, 8), "current 3Dconnexion receiver supported");
        check(SpaceMouseReportParser.supportedDevice(0x046D, 1, 8), "legacy Logitech supported");
        check(!SpaceMouseReportParser.supportedDevice(0x256F, 0xFFFFFF00, 0), "other receiver collection ignored");
        check(!SpaceMouseReportParser.supportedDevice(0x1234, 1, 8), "other vendor ignored");
    }

    private void testStandControlsMetricsResource() throws IOException {
        String resourceText;
        try (InputStream in = DataSelfTest.class.getResourceAsStream("/assets/stand_controls.properties")) {
            check(in != null, "assets/stand_controls.properties present in classpath");
            resourceText = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        StandControlsMetrics defaults = StandControlsMetrics.defaults();
        StandControlsMetrics loaded = new PropertiesStandControlsMetricsSource().load();
        eq(defaults, loaded, "resource values equal StandControlsMetrics.defaults()");
        eq(33, loaded.buttonDiameter(), "buttonDiameter 33");
        eq(8, loaded.buttonGap(), "buttonGap 8");
        eq(5, loaded.panelPadding(), "panelPadding 5");
        eq(6, loaded.shadowMargin(), "shadowMargin 6");
        eq(6, loaded.edgeMargin(), "edgeMargin 6");
        eq(6, loaded.modelOverlapAllowance(), "modelOverlapAllowance 6");
        eq(3, loaded.hysteresisGap(), "hysteresisGap 3");
        eq(480, loaded.panelPreferredWidth(), "panelPreferredWidth 480");
        eq(420, loaded.panelPreferredHeight(), "panelPreferredHeight 420");
        eq(490, loaded.panelMinWidth(), "panelMinWidth 490");
        eq(466, loaded.panelMinHeight(), "panelMinHeight 466");
        eq(10, loaded.hudMarginX(), "hudMarginX 10");
        eq(10, loaded.hudMarginBottom(), "hudMarginBottom 10");
        eq(0.1f, loaded.hudMinFrameMs(), "hudMinFrameMs 0.1");
        eq(11, loaded.blurRadius(), "blurRadius 11");
        eq(2, loaded.shadowOffset(), "shadowOffset 2");
        eq(5, loaded.shadowBlur(), "shadowBlur 5");
        eq(21f, loaded.capsuleRadius(), "capsuleRadius 21");
        eq(9f, loaded.lensWidth(), "lensWidth 9");
        eq(1.65f, loaded.lensShift(), "lensShift 1.65");
        eq(0.6f, loaded.chromaShift(), "chromaShift 0.6");
        eq(0.55f, loaded.edgeFactor(), "edgeFactor 0.55");
        eq(0.825f, loaded.borderWidth(), "borderWidth 0.825");
        eq(0.65f, loaded.borderStrength(), "borderStrength 0.65");
        eq(0.08f, loaded.iconStroke(), "iconStroke 0.08");
        eq(1.95f, loaded.activeRingInset(), "activeRingInset 1.95");
        eq(1.8f, loaded.focusRingOffset(), "focusRingOffset 1.8");
        eq(150, loaded.tintAlpha(), "tintAlpha 150");
        eq(215, loaded.borderAlpha(), "borderAlpha 215");
        eq(240, loaded.iconAlpha(), "iconAlpha 240");
        eq(0x73000000, loaded.shadowArgb(), "shadowArgb 0x73000000");

        Path missingDir = Files.createTempDirectory("cp-controls-missing-");
        try (URLClassLoader isolated = new URLClassLoader(new URL[]{missingDir.toUri().toURL()}, null)) {
            boolean missingThrown = false;
            try {
                new PropertiesStandControlsMetricsSource(isolated).load();
            } catch (StandControlsMetricsException ex) {
                missingThrown = ex.getMessage().contains("не найден")
                        && ex.getMessage().contains("stand_controls.properties");
            }
            check(missingThrown, "missing resource gives clear StandControlsMetricsException");
            StandControlsMetrics fallback = StandControlsMetrics.defaults();
            eq(loaded, fallback, "fallback defaults after load error match resource");
        } finally {
            deleteControlsFixture(missingDir);
        }

        Path partialDir = Files.createTempDirectory("cp-controls-partial-");
        try {
            writeControlsResource(partialDir, "buttonDiameter=33\n");
            try (URLClassLoader isolated = new URLClassLoader(new URL[]{partialDir.toUri().toURL()}, null)) {
                boolean partialThrown = false;
                try {
                    new PropertiesStandControlsMetricsSource(isolated).load();
                } catch (StandControlsMetricsException ex) {
                    partialThrown = ex.getMessage().contains("отсутствует обязательный ключ")
                            && ex.getMessage().contains("buttonGap");
                }
                check(partialThrown, "missing key in resource gives clear error");
            }
        } finally {
            deleteControlsFixture(partialDir);
        }

        Path badIntDir = Files.createTempDirectory("cp-controls-badint-");
        try {
            writeControlsResource(badIntDir,
                    resourceText.replace("buttonDiameter=33", "buttonDiameter=abc"));
            try (URLClassLoader isolated = new URLClassLoader(new URL[]{badIntDir.toUri().toURL()}, null)) {
                boolean badIntThrown = false;
                try {
                    new PropertiesStandControlsMetricsSource(isolated).load();
                } catch (StandControlsMetricsException ex) {
                    badIntThrown = ex.getMessage().contains("buttonDiameter")
                            && ex.getMessage().contains("целым числом");
                }
                check(badIntThrown, "non-numeric key gives clear error");
            }
        } finally {
            deleteControlsFixture(badIntDir);
        }

        Path badRangeDir = Files.createTempDirectory("cp-controls-range-");
        try {
            writeControlsResource(badRangeDir,
                    resourceText.replace("buttonDiameter=33", "buttonDiameter=0"));
            try (URLClassLoader isolated = new URLClassLoader(new URL[]{badRangeDir.toUri().toURL()}, null)) {
                boolean rangeThrown = false;
                try {
                    new PropertiesStandControlsMetricsSource(isolated).load();
                } catch (StandControlsMetricsException ex) {
                    rangeThrown = ex.getMessage().contains("buttonDiameter")
                            && ex.getMessage().contains("вне диапазона");
                }
                check(rangeThrown, "out-of-range model value rejected through adapter");
            }
        } finally {
            deleteControlsFixture(badRangeDir);
        }

        Path badArgbDir = Files.createTempDirectory("cp-controls-argb-");
        try {
            writeControlsResource(badArgbDir,
                    resourceText.replace("shadowArgb=0x73000000", "shadowArgb=zzz"));
            try (URLClassLoader isolated = new URLClassLoader(new URL[]{badArgbDir.toUri().toURL()}, null)) {
                boolean argbThrown = false;
                try {
                    new PropertiesStandControlsMetricsSource(isolated).load();
                } catch (StandControlsMetricsException ex) {
                    argbThrown = ex.getMessage().contains("shadowArgb")
                            && ex.getMessage().contains("ARGB");
                }
                check(argbThrown, "broken ARGB key gives clear error");
            }
        } finally {
            deleteControlsFixture(badArgbDir);
        }
    }

    private static void writeControlsResource(Path dir, String content) throws IOException {
        Path assets = Files.createDirectories(dir.resolve("assets"));
        Files.writeString(assets.resolve("stand_controls.properties"), content, StandardCharsets.UTF_8);
    }

    private static void deleteControlsFixture(Path dir) {
        try {
            Path assets = dir.resolve("assets");
            Files.deleteIfExists(assets.resolve("stand_controls.properties"));
            Files.deleteIfExists(assets);
            Files.deleteIfExists(dir);
        } catch (IOException ignored) {
        }
    }

    private static void putInt16(byte[] data, int offset, int value) {
        data[offset] = (byte) (value & 0xFF);
        data[offset + 1] = (byte) ((value >> 8) & 0xFF);
    }
}
