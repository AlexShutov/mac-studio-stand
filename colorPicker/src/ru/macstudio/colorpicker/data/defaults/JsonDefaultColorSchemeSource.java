package ru.macstudio.colorpicker.data.defaults;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import ru.macstudio.colorpicker.data.json.Json;
import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.DefaultColorScheme;
import ru.macstudio.colorpicker.domain.model.MainColorRole;
import ru.macstudio.colorpicker.domain.port.DefaultColorSchemeSource;

/**
 * Чтение схемы цветов по умолчанию из JSON-ресурса classpath
 * ({@code /assets/default_scheme.json}). Формат совместим с фрагментом colors.json:
 * массив {@code main_colors} с {@code role} и {@code hex}/{@code rgb} и массив
 * {@code selected_colors}. Битый или отсутствующий ресурс даёт {@link Optional#empty()}.
 */
public final class JsonDefaultColorSchemeSource implements DefaultColorSchemeSource {
    public static final String DEFAULT_RESOURCE = "/assets/default_scheme.json";

    private final String resource;

    public JsonDefaultColorSchemeSource() {
        this(DEFAULT_RESOURCE);
    }

    public JsonDefaultColorSchemeSource(String resource) {
        if (resource == null || resource.isBlank()) {
            throw new IllegalArgumentException("Ресурс схемы по умолчанию не задан");
        }
        this.resource = resource.startsWith("/") ? resource : "/" + resource;
    }

    @Override
    public Optional<DefaultColorScheme> load() {
        try (InputStream in = JsonDefaultColorSchemeSource.class.getResourceAsStream(resource)) {
            if (in == null) {
                return Optional.empty();
            }
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return parse(text);
        } catch (IOException | RuntimeException ex) {
            return Optional.empty();
        }
    }

    private Optional<DefaultColorScheme> parse(String text) {
        Object rootObj = Json.parse(text);
        if (!(rootObj instanceof Map<?, ?> root)) {
            return Optional.empty();
        }
        EnumMap<MainColorRole, AppColor> roles = new EnumMap<>(MainColorRole.class);
        Object mainObj = root.get("main_colors");
        if (mainObj instanceof List<?> list) {
            for (Object item : list) {
                if (!(item instanceof Map<?, ?> node)) {
                    continue;
                }
                Object roleObj = node.get("role");
                MainColorRole role = roleObj instanceof String s ? MainColorRole.fromCode(s) : null;
                AppColor color = readColor(node);
                if (role != null && color != null) {
                    roles.put(role, color);
                }
            }
        }
        if (roles.isEmpty()) {
            return Optional.empty();
        }
        List<AppColor> selected = new ArrayList<>();
        Object selectedObj = root.get("selected_colors");
        if (selectedObj instanceof List<?> list) {
            for (Object item : list) {
                AppColor color = readColor(item);
                if (color != null) {
                    selected.add(color);
                }
            }
        }
        return Optional.of(new DefaultColorScheme(roles, selected));
    }

    private static AppColor readColor(Object node) {
        if (!(node instanceof Map<?, ?> map)) {
            return null;
        }
        Object rgbObj = map.get("rgb");
        if (rgbObj instanceof List<?> list && list.size() >= 3) {
            Integer r = toInt(list.get(0));
            Integer g = toInt(list.get(1));
            Integer b = toInt(list.get(2));
            if (r != null && g != null && b != null && inRange(r) && inRange(g) && inRange(b)) {
                return AppColor.rgb(r, g, b);
            }
        }
        Object hexObj = map.get("hex");
        if (hexObj instanceof String hex) {
            return AppColor.fromHex(hex);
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
