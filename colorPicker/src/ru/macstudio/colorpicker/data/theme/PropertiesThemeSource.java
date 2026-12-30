package ru.macstudio.colorpicker.data.theme;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

import ru.macstudio.colorpicker.domain.exception.ThemeException;
import ru.macstudio.colorpicker.domain.model.ThemeCatalogModel;
import ru.macstudio.colorpicker.domain.model.ThemeModel;
import ru.macstudio.colorpicker.domain.port.ThemeSource;

/**
 * Адаптер встроенных тем из classpath: /assets/themes/catalog.txt и /assets/themes/<id>.properties.
 * Битый или отсутствующий файл, невалидный id или пропущенный обязательный ключ дают предупреждение
 * и пропуск темы без падения; при недоступном каталоге — пустой каталог с предупреждением.
 */
public final class PropertiesThemeSource implements ThemeSource {
    private static final String CATALOG_RESOURCE = "assets/themes/catalog.txt";
    private static final String THEME_RESOURCE_PREFIX = "assets/themes/";
    private static final String THEME_RESOURCE_SUFFIX = ".properties";
    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_-]+");

    private static final List<String> STANDARD_KEYS = List.of(
            "Panel.background", "Viewport.background", "ScrollPane.background",
            "Label.foreground", "Label.disabledForeground",
            "TextField.background", "TextField.foreground", "TextField.caretForeground",
            "TextField.selectionBackground", "TextField.selectionForeground",
            "TextField.borderColor", "TextField.focusedBorderColor",
            "Component.focusColor", "Component.focusedBorderColor",
            "Button.background", "Button.foreground", "Button.hoverBackground",
            "Button.pressedBackground", "Button.disabledText", "Button.focusedBorderColor",
            "ScrollBar.track", "ScrollBar.thumb", "ScrollBar.hoverThumb", "ScrollBar.pressedThumb",
            "ToolTip.background", "ToolTip.foreground", "ToolTip.borderColor",
            "OptionPane.background", "OptionPane.messageForeground", "Separator.foreground");

    private static final List<String> COLOR_TOKENS = List.of(
            "bgDeep", "bg", "surface", "surfaceRaised", "surfaceHover", "fieldBg", "border", "borderLight",
            "text", "textSoft", "textMuted", "pink", "coral", "cyan", "ice", "purple", "purpleDark",
            "graphite", "channelRed", "channelGreen", "channelBlue", "lavender", "cardTop", "slotNeutral",
            "onColorDark", "onColorLight", "onAccent");

    private static final List<String> RENDER_TOKENS = List.of(
            "metalBase", "graphiteAlbedo", "graphiteF0", "tableAlbedo", "tableF0",
            "keyLight", "fillLight", "rimLight", "envLow", "envMid", "envHigh",
            "softboxKey", "softboxFill", "softboxRim", "bgInner", "bgOuter", "bgGlow", "footAlbedo");

    private final ClassLoader classLoader;

    public PropertiesThemeSource() {
        this(PropertiesThemeSource.class.getClassLoader());
    }

    public PropertiesThemeSource(ClassLoader classLoader) {
        this.classLoader = classLoader;
    }

    @Override
    public ThemeCatalogModel loadCatalog() {
        List<ThemeModel> themes = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        InputStream catalogStream = openResource(CATALOG_RESOURCE);
        if (catalogStream == null) {
            warnings.add("Каталог тем недоступен: " + CATALOG_RESOURCE);
            return new ThemeCatalogModel(themes, warnings);
        }
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(catalogStream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        } catch (IOException ex) {
            warnings.add("Ошибка чтения каталога тем: " + CATALOG_RESOURCE + " (" + ex.getMessage() + ")");
            return new ThemeCatalogModel(themes, warnings);
        }
        Set<String> seen = new HashSet<>();
        for (String raw : lines) {
            String line = raw == null ? "" : raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (!ID_PATTERN.matcher(line).matches()) {
                warnings.add("Некорректный id темы в каталоге: " + line);
                continue;
            }
            if (!seen.add(line)) {
                warnings.add("Дубликат id темы в каталоге: " + line);
                continue;
            }
            try {
                themes.add(loadTheme(line));
            } catch (ThemeException ex) {
                warnings.add("Тема «" + line + "» пропущена: " + ex.getMessage());
            }
        }
        return new ThemeCatalogModel(themes, warnings);
    }

    private ThemeModel loadTheme(String id) {
        String resource = THEME_RESOURCE_PREFIX + id + THEME_RESOURCE_SUFFIX;
        InputStream in = openResource(resource);
        if (in == null) {
            throw new ThemeException("файл не найден: " + resource);
        }
        Properties props = new Properties();
        try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            props.load(reader);
        } catch (IOException | IllegalArgumentException ex) {
            throw new ThemeException("ошибка чтения свойств: " + resource, ex);
        }
        Map<String, String> ordered = new LinkedHashMap<>();
        List<String> keys = new ArrayList<>(props.stringPropertyNames());
        keys.sort(String::compareTo);
        for (String key : keys) {
            ordered.put(key, props.getProperty(key));
        }
        validate(id, ordered);
        String themeName = ordered.get("@themeName");
        String displayName = themeName == null || themeName.isBlank() ? id : themeName.trim();
        return new ThemeModel(id, displayName, ordered);
    }

    private static void validate(String id, Map<String, String> props) {
        requireNonBlank(props, "@baseTheme");
        for (String key : STANDARD_KEYS) {
            requireNonBlank(props, key);
        }
        for (String token : COLOR_TOKENS) {
            requireNonBlank(props, "MacStudio." + token + "Color");
        }
        for (String token : RENDER_TOKENS) {
            String key = "MacStudio.render." + token;
            String value = requireNonBlank(props, key);
            if (!isTriple(value)) {
                throw new ThemeException("тема " + id + ": невалидный render-токен " + key + " = " + value);
            }
        }
    }

    private static String requireNonBlank(Map<String, String> props, String key) {
        String value = props.get(key);
        if (value == null || value.trim().isEmpty()) {
            throw new ThemeException("отсутствует обязательный ключ " + key);
        }
        return value.trim();
    }

    private static boolean isTriple(String value) {
        String[] parts = value.split(",", -1);
        if (parts.length != 3) {
            return false;
        }
        for (String part : parts) {
            String s = part.trim();
            if (s.isEmpty()) {
                return false;
            }
            try {
                double v = Double.parseDouble(s);
                if (!Double.isFinite(v) || v < 0.0) {
                    return false;
                }
            } catch (NumberFormatException ex) {
                return false;
            }
        }
        return true;
    }

    private InputStream openResource(String name) {
        if (classLoader != null) {
            return classLoader.getResourceAsStream(name);
        }
        return ClassLoader.getSystemResourceAsStream(name);
    }
}
