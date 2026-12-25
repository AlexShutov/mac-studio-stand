package ru.macstudio.colorpicker.testing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import ru.macstudio.colorpicker.data.json.ColorJsonMapper;
import ru.macstudio.colorpicker.data.json.Json;
import ru.macstudio.colorpicker.data.json.JsonColorStateRepository;
import ru.macstudio.colorpicker.data.palette.BuiltInPaletteSource;
import ru.macstudio.colorpicker.data.storage.OutputPathResolver;
import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.service.PaletteService;

/** Проверки слоя данных: JSON-маппер, репозиторий, пути, ошибки, немедленная запись. */
public final class DataSelfTest extends TestSuite {
    private static final PaletteService PALETTE_SERVICE = new PaletteService(new BuiltInPaletteSource());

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
}
