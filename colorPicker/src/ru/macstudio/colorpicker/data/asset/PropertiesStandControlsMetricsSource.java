package ru.macstudio.colorpicker.data.asset;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;

import ru.macstudio.colorpicker.domain.exception.StandControlsMetricsException;
import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;
import ru.macstudio.colorpicker.domain.port.StandControlsMetricsSource;

/**
 * Адаптер параметров панели из classpath: assets/stand_controls.properties (UTF-8).
 * Проверяет полноту обязательных ключей, парсинг чисел и ARGB; при отсутствии или ошибке
 * файла бросает StandControlsMetricsException с понятным сообщением.
 */
public final class PropertiesStandControlsMetricsSource implements StandControlsMetricsSource {
    public static final String RESOURCE = "assets/stand_controls.properties";

    private static final String KEY_BUTTON_DIAMETER = "buttonDiameter";
    private static final String KEY_BUTTON_GAP = "buttonGap";
    private static final String KEY_PANEL_PADDING = "panelPadding";
    private static final String KEY_SHADOW_MARGIN = "shadowMargin";
    private static final String KEY_EDGE_MARGIN = "edgeMargin";
    private static final String KEY_MODEL_OVERLAP_ALLOWANCE = "modelOverlapAllowance";
    private static final String KEY_HYSTERESIS_GAP = "hysteresisGap";
    private static final String KEY_PANEL_PREFERRED_WIDTH = "panelPreferredWidth";
    private static final String KEY_PANEL_PREFERRED_HEIGHT = "panelPreferredHeight";
    private static final String KEY_PANEL_MIN_WIDTH = "panelMinWidth";
    private static final String KEY_PANEL_MIN_HEIGHT = "panelMinHeight";
    private static final String KEY_HUD_MARGIN_X = "hudMarginX";
    private static final String KEY_HUD_MARGIN_BOTTOM = "hudMarginBottom";
    private static final String KEY_HUD_MIN_FRAME_MS = "hudMinFrameMs";
    private static final String KEY_BLUR_RADIUS = "blurRadius";
    private static final String KEY_SHADOW_OFFSET = "shadowOffset";
    private static final String KEY_SHADOW_BLUR = "shadowBlur";
    private static final String KEY_CAPSULE_RADIUS = "capsuleRadius";
    private static final String KEY_LENS_WIDTH = "lensWidth";
    private static final String KEY_LENS_SHIFT = "lensShift";
    private static final String KEY_CHROMA_SHIFT = "chromaShift";
    private static final String KEY_EDGE_FACTOR = "edgeFactor";
    private static final String KEY_BORDER_WIDTH = "borderWidth";
    private static final String KEY_BORDER_STRENGTH = "borderStrength";
    private static final String KEY_ICON_STROKE = "iconStroke";
    private static final String KEY_ACTIVE_RING_INSET = "activeRingInset";
    private static final String KEY_FOCUS_RING_OFFSET = "focusRingOffset";
    private static final String KEY_TINT_ALPHA = "tintAlpha";
    private static final String KEY_BORDER_ALPHA = "borderAlpha";
    private static final String KEY_ICON_ALPHA = "iconAlpha";
    private static final String KEY_SHADOW_ARGB = "shadowArgb";

    private static final List<String> REQUIRED_KEYS = List.of(
            KEY_BUTTON_DIAMETER, KEY_BUTTON_GAP, KEY_PANEL_PADDING, KEY_SHADOW_MARGIN, KEY_EDGE_MARGIN,
            KEY_MODEL_OVERLAP_ALLOWANCE, KEY_HYSTERESIS_GAP, KEY_PANEL_PREFERRED_WIDTH,
            KEY_PANEL_PREFERRED_HEIGHT, KEY_PANEL_MIN_WIDTH, KEY_PANEL_MIN_HEIGHT, KEY_HUD_MARGIN_X,
            KEY_HUD_MARGIN_BOTTOM, KEY_HUD_MIN_FRAME_MS, KEY_BLUR_RADIUS, KEY_SHADOW_OFFSET, KEY_SHADOW_BLUR,
            KEY_CAPSULE_RADIUS, KEY_LENS_WIDTH, KEY_LENS_SHIFT, KEY_CHROMA_SHIFT, KEY_EDGE_FACTOR,
            KEY_BORDER_WIDTH, KEY_BORDER_STRENGTH, KEY_ICON_STROKE, KEY_ACTIVE_RING_INSET,
            KEY_FOCUS_RING_OFFSET, KEY_TINT_ALPHA, KEY_BORDER_ALPHA, KEY_ICON_ALPHA, KEY_SHADOW_ARGB);

    private static final long MIN_ARGB = 0L;
    private static final long MAX_ARGB = 0xFFFFFFFFL;

    private final ClassLoader classLoader;
    private final String resourceName;

    public PropertiesStandControlsMetricsSource() {
        this(PropertiesStandControlsMetricsSource.class.getClassLoader(), RESOURCE);
    }

    public PropertiesStandControlsMetricsSource(ClassLoader classLoader) {
        this(classLoader, RESOURCE);
    }

    public PropertiesStandControlsMetricsSource(ClassLoader classLoader, String resourceName) {
        this.classLoader = classLoader;
        this.resourceName = resourceName == null || resourceName.isBlank() ? RESOURCE : resourceName;
    }

    @Override
    public StandControlsMetrics load() {
        InputStream in = openResource();
        if (in == null) {
            throw new StandControlsMetricsException("Ресурс параметров панели не найден: " + resourceName);
        }
        Properties props = new Properties();
        try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            props.load(reader);
        } catch (IOException | IllegalArgumentException ex) {
            throw new StandControlsMetricsException("Не удалось прочитать " + resourceName, ex);
        }
        for (String key : REQUIRED_KEYS) {
            String value = props.getProperty(key);
            if (value == null || value.trim().isEmpty()) {
                throw new StandControlsMetricsException(
                        "В " + resourceName + " отсутствует обязательный ключ: " + key);
            }
        }
        try {
            return new StandControlsMetrics(
                    intValue(props, KEY_BUTTON_DIAMETER),
                    intValue(props, KEY_BUTTON_GAP),
                    intValue(props, KEY_PANEL_PADDING),
                    intValue(props, KEY_SHADOW_MARGIN),
                    intValue(props, KEY_EDGE_MARGIN),
                    intValue(props, KEY_MODEL_OVERLAP_ALLOWANCE),
                    intValue(props, KEY_HYSTERESIS_GAP),
                    intValue(props, KEY_PANEL_PREFERRED_WIDTH),
                    intValue(props, KEY_PANEL_PREFERRED_HEIGHT),
                    intValue(props, KEY_PANEL_MIN_WIDTH),
                    intValue(props, KEY_PANEL_MIN_HEIGHT),
                    intValue(props, KEY_HUD_MARGIN_X),
                    intValue(props, KEY_HUD_MARGIN_BOTTOM),
                    floatValue(props, KEY_HUD_MIN_FRAME_MS),
                    intValue(props, KEY_BLUR_RADIUS),
                    intValue(props, KEY_SHADOW_OFFSET),
                    intValue(props, KEY_SHADOW_BLUR),
                    floatValue(props, KEY_CAPSULE_RADIUS),
                    floatValue(props, KEY_LENS_WIDTH),
                    floatValue(props, KEY_LENS_SHIFT),
                    floatValue(props, KEY_CHROMA_SHIFT),
                    floatValue(props, KEY_EDGE_FACTOR),
                    floatValue(props, KEY_BORDER_WIDTH),
                    floatValue(props, KEY_BORDER_STRENGTH),
                    floatValue(props, KEY_ICON_STROKE),
                    floatValue(props, KEY_ACTIVE_RING_INSET),
                    floatValue(props, KEY_FOCUS_RING_OFFSET),
                    intValue(props, KEY_TINT_ALPHA),
                    intValue(props, KEY_BORDER_ALPHA),
                    intValue(props, KEY_ICON_ALPHA),
                    argbValue(props, KEY_SHADOW_ARGB));
        } catch (IllegalArgumentException ex) {
            throw new StandControlsMetricsException("Некорректные параметры панели в " + resourceName
                    + ": " + ex.getMessage(), ex);
        }
    }

    private InputStream openResource() {
        if (classLoader != null) {
            return classLoader.getResourceAsStream(resourceName);
        }
        return ClassLoader.getSystemResourceAsStream(resourceName);
    }

    private int intValue(Properties props, String key) {
        String raw = props.getProperty(key).trim();
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            throw new StandControlsMetricsException("Ключ " + key + " в " + resourceName
                    + " должен быть целым числом: " + raw, ex);
        }
    }

    private float floatValue(Properties props, String key) {
        String raw = props.getProperty(key).trim();
        try {
            float value = Float.parseFloat(raw);
            if (!Float.isFinite(value)) {
                throw new StandControlsMetricsException("Ключ " + key + " в " + resourceName
                        + " должен быть конечным числом: " + raw);
            }
            return value;
        } catch (NumberFormatException ex) {
            throw new StandControlsMetricsException("Ключ " + key + " в " + resourceName
                    + " должен быть числом: " + raw, ex);
        }
    }

    private int argbValue(Properties props, String key) {
        String raw = props.getProperty(key).trim();
        long value;
        try {
            value = Long.decode(raw);
        } catch (NumberFormatException ex) {
            throw new StandControlsMetricsException("Ключ " + key + " в " + resourceName
                    + " должен быть ARGB (0xAARRGGBB): " + raw, ex);
        }
        if (value < MIN_ARGB || value > MAX_ARGB) {
            throw new StandControlsMetricsException("Ключ " + key + " в " + resourceName
                    + " вне диапазона ARGB: " + raw);
        }
        return (int) value;
    }
}
