package ru.macstudio.colorpicker;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.service.PaletteService;

/** Сохранение и загрузка colors.json, устойчивые к отсутствию файла и к мусору в нём. */
public final class ColorStore {
    public static final String SCHEMA = "macstudio.colorpicker.colors";
    public static final String SCHEMA_VERSION = "1.0";
    public static final String PROJECT = "Mac Studio stand — угловые панели, окна под светодиоды WS2812B 5050";
    public static final String LED = "WS2812B 5050";

    private ColorStore() {
    }

    /**
     * Путь сохранения по умолчанию:
     * 1) COLOR_PICKER_OUT (полный путь к .json-файлу либо к папке — тогда внутри colors.json);
     * 2) <рабочая папка запуска>/colors.json (лаунчер запускает из папки colorPicker).
     */
    public static Path resolveOutputPath() {
        String env = System.getenv("COLOR_PICKER_OUT");
        if (env != null && !env.isBlank()) {
            return normalizeTarget(Paths.get(env.trim()));
        }
        return Paths.get(System.getProperty("user.dir"), "colors.json").toAbsolutePath().normalize();
    }

    /** Если путь заканчивается на .json — это файл; иначе это папка, в которой создаётся colors.json. */
    public static Path normalizeTarget(Path target) {
        Path abs = target.toAbsolutePath().normalize();
        String name = abs.getFileName() == null ? "" : abs.getFileName().toString();
        if (name.toLowerCase(Locale.ROOT).endsWith(".json")) {
            return abs;
        }
        return abs.resolve("colors.json");
    }

    public static Map<String, Object> buildDocument(ColorState state) {
        OffsetDateTime now = OffsetDateTime.now();
        List<Assignment.Entry> entries = state.assignment();
        List<AppColor> selected = state.getSelectedColors();

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schema", SCHEMA);
        root.put("schema_version", SCHEMA_VERSION);
        root.put("project", PROJECT);
        root.put("led", LED);
        root.put("date", now.toLocalDate().toString());
        root.put("saved_at", now.truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        root.put("window_count", Assignment.WINDOW_COUNT);
        root.put("corners", Assignment.CORNERS);
        root.put("windows_per_corner", Assignment.WINDOWS_PER_CORNER);
        root.put("numbering", Assignment.NUMBERING);
        root.put("model_naming", Assignment.MODEL_NAMING);

        Map<String, Object> cycle = new LinkedHashMap<>();
        cycle.put("length", state.cycleLength());
        cycle.put("fallback_to_main_color", state.isFallback());
        cycle.put("source", state.isFallback() ? "main_color" : "selected_colors");
        cycle.put("rule", "window N -> cycle[(N - 1) % length], индексация цветов цикла с 0");
        cycle.put("color_index_base", 0);
        root.put("cycle", cycle);

        root.put("palette", new ArrayList<>());
        root.put("main_color", colorNode(state.getMainColor(), false, 0));

        List<Object> selectedNodes = new ArrayList<>();
        for (int i = 0; i < selected.size(); i++) {
            selectedNodes.add(colorNode(selected.get(i), true, i + 1));
        }
        root.put("selected_colors", selectedNodes);

        List<Object> assignment = new ArrayList<>(entries.size());
        for (Assignment.Entry e : entries) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("window", e.window());
            node.put("corner", e.corner());
            node.put("window_in_corner", e.windowInCorner());
            node.put("model", e.model());
            node.put("rgb", rgbList(e.color()));
            node.put("hex", e.color().hex());
            node.put("color_index_in_cycle", e.colorIndexInCycle());
            assignment.add(node);
        }
        root.put("assignment", assignment);
        return root;
    }

    private static Map<String, Object> colorNode(AppColor c, boolean withPosition, int position) {
        Map<String, Object> node = new LinkedHashMap<>();
        if (withPosition) {
            node.put("position", position);
        }
        node.put("code", c.code);
        node.put("name", c.displayName());
        node.put("rgb", rgbList(c));
        node.put("hex", c.hex());
        return node;
    }

    private static List<Integer> rgbList(AppColor c) {
        return List.of(c.r, c.g, c.b);
    }

    public static String toJson(ColorState state) {
        return Json.stringify(buildDocument(state));
    }

    /** Сохраняет документ в файл (родительские папки создаются). Возвращает абсолютный путь. */
    public static Path save(ColorState state, Path path) throws IOException {
        Path abs = path.toAbsolutePath().normalize();
        if (abs.getParent() != null) {
            Files.createDirectories(abs.getParent());
        }
        Files.writeString(abs, toJson(state), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        return abs;
    }

    public static Path saveToOutput(ColorState state) throws IOException {
        return save(state, resolveOutputPath());
    }

    /** Читает colors.json. Возвращает null, если файла нет. Бросает IOException при ошибке формата. */
    public static ColorState load(Path path, PaletteService paletteService) throws IOException {
        if (path == null || !Files.exists(path)) {
            return null;
        }
        String text = Files.readString(path, StandardCharsets.UTF_8);
        Object rootObj = Json.parse(text);
        if (!(rootObj instanceof Map<?, ?> root)) {
            throw new IOException("Ожидался JSON-объект в корне файла");
        }
        AppColor main = readColor(root.get("main_color"), paletteService);
        if (main == null) {
            main = paletteService.defaultColor();
        }
        List<AppColor> selected = new ArrayList<>();
        Object selectedObj = root.get("selected_colors");
        if (selectedObj instanceof List<?> list) {
            for (Object item : list) {
                AppColor c = readColor(item, paletteService);
                if (c != null && selected.stream().noneMatch(x -> x.sameRgb(c))) {
                    selected.add(c);
                }
            }
        }
        ColorState state = new ColorState(main);
        state.replaceSelected(selected);
        return state;
    }

    private static AppColor readColor(Object node, PaletteService paletteService) {
        if (!(node instanceof Map<?, ?> map)) {
            return null;
        }
        Object rgbObj = map.get("rgb");
        if (rgbObj instanceof List<?> list && list.size() >= 3) {
            Integer r = toInt(list.get(0));
            Integer g = toInt(list.get(1));
            Integer b = toInt(list.get(2));
            if (r != null && g != null && b != null && inRange(r) && inRange(g) && inRange(b)) {
                return paletteService.resolve(r, g, b);
            }
        }
        Object hexObj = map.get("hex");
        if (hexObj instanceof String hex) {
            return paletteService.fromHex(hex);
        }
        return null;
    }

    private static boolean inRange(int v) {
        return v >= 0 && v <= 255;
    }

    private static Integer toInt(Object value) {
        if (value instanceof Number n) {
            double d = n.doubleValue();
            if (d == Math.rint(d) && d >= Integer.MIN_VALUE && d <= Integer.MAX_VALUE) {
                return (int) d;
            }
            return null;
        }
        if (value instanceof String s) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return null;
    }
}
