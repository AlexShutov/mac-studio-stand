package ru.macstudio.colorpicker.data.json;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ru.macstudio.colorpicker.domain.exception.StorageException;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.service.PaletteService;

/**
 * Маппинг домен ↔ JSON-документ схемы {@code macstudio.colorpicker.colors}.
 * Формат и поля совместимы с прежним colors.json; палитра всегда пишется как [].
 */
public final class ColorJsonMapper {
    public static final String SCHEMA = "macstudio.colorpicker.colors";
    public static final String SCHEMA_VERSION = "1.0";
    public static final String PROJECT = "Mac Studio stand — угловые панели, окна под светодиоды WS2812B 5050";
    public static final String LED = "WS2812B 5050";

    private final PaletteService paletteService;

    public ColorJsonMapper(PaletteService paletteService) {
        if (paletteService == null) {
            throw new IllegalArgumentException("Сервис палитры не задан");
        }
        this.paletteService = paletteService;
    }

    public Map<String, Object> buildDocument(ColorState state) {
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

    public String toJson(ColorState state) {
        return Json.stringify(buildDocument(state));
    }

    /** Восстанавливает агрегат состояния из разобранного JSON-документа. */
    public ColorState readState(Object rootObj) {
        if (!(rootObj instanceof Map<?, ?> root)) {
            throw new StorageException("Ожидался JSON-объект в корне файла");
        }
        AppColor main = readColor(root.get("main_color"));
        if (main == null) {
            main = paletteService.defaultColor();
        }
        List<AppColor> selected = new ArrayList<>();
        Object selectedObj = root.get("selected_colors");
        if (selectedObj instanceof List<?> list) {
            for (Object item : list) {
                AppColor c = readColor(item);
                if (c != null && selected.stream().noneMatch(x -> x.sameRgb(c))) {
                    selected.add(c);
                }
            }
        }
        ColorState state = new ColorState(main);
        state.replaceSelected(selected);
        return state;
    }

    private Map<String, Object> colorNode(AppColor c, boolean withPosition, int position) {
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

    private List<Integer> rgbList(AppColor c) {
        return List.of(c.r, c.g, c.b);
    }

    private AppColor readColor(Object node) {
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

    private boolean inRange(int v) {
        return v >= 0 && v <= 255;
    }

    private Integer toInt(Object value) {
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
