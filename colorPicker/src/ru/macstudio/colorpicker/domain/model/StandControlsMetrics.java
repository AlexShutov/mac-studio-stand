package ru.macstudio.colorpicker.domain.model;

/**
 * Неизменяемые параметры GL-панели кнопок 3D и панели визуализации: геометрия раскладки,
 * размеры панели, HUD, визуальный стиль шейдера и альфы/цвет стиля из токенов темы.
 * Значения по умолчанию совпадают с ресурсом assets/stand_controls.properties.
 */
public record StandControlsMetrics(
        int buttonDiameter, int buttonGap, int panelPadding, int shadowMargin, int edgeMargin,
        int modelOverlapAllowance, int hysteresisGap,
        int panelPreferredWidth, int panelPreferredHeight, int panelMinWidth, int panelMinHeight,
        int hudMarginX, int hudMarginBottom, float hudMinFrameMs,
        int blurRadius, int shadowOffset, int shadowBlur,
        float capsuleRadius, float lensWidth, float lensShift, float chromaShift, float edgeFactor,
        float borderWidth, float borderStrength, float iconStroke, float activeRingInset,
        float focusRingOffset,
        int tintAlpha, int borderAlpha, int iconAlpha, int shadowArgb) {

    private static final int DIAMETER_TO_RADIUS_DIVISOR = 2;
    private static final int MIN_BUTTON_DIAMETER = 4;
    private static final int MIN_ZERO = 0;
    private static final int MIN_PANEL_SIZE = 1;
    private static final int MAX_LENGTH = 16_384;
    private static final int MAX_OFFSET = 1_024;
    private static final int MAX_ALPHA = 255;
    private static final float MIN_FLOAT = 0.0f;
    private static final float MAX_FLOAT = 1_000.0f;
    private static final float MAX_RATIO = 1.0f;
    private static final float MAX_FRAME_MS = 10_000.0f;

    private static final int DEFAULT_BUTTON_DIAMETER = 33;
    private static final int DEFAULT_BUTTON_GAP = 8;
    private static final int DEFAULT_PANEL_PADDING = 5;
    private static final int DEFAULT_SHADOW_MARGIN = 6;
    private static final int DEFAULT_EDGE_MARGIN = 6;
    private static final int DEFAULT_MODEL_OVERLAP_ALLOWANCE = 6;
    private static final int DEFAULT_HYSTERESIS_GAP = 3;
    private static final int DEFAULT_PANEL_PREFERRED_WIDTH = 480;
    private static final int DEFAULT_PANEL_PREFERRED_HEIGHT = 420;
    private static final int DEFAULT_PANEL_MIN_WIDTH = 490;
    private static final int DEFAULT_PANEL_MIN_HEIGHT = 466;
    private static final int DEFAULT_HUD_MARGIN_X = 10;
    private static final int DEFAULT_HUD_MARGIN_BOTTOM = 10;
    private static final float DEFAULT_HUD_MIN_FRAME_MS = 0.1f;
    private static final int DEFAULT_BLUR_RADIUS = 11;
    private static final int DEFAULT_SHADOW_OFFSET = 2;
    private static final int DEFAULT_SHADOW_BLUR = 5;
    private static final float DEFAULT_CAPSULE_RADIUS = 21f;
    private static final float DEFAULT_LENS_WIDTH = 9f;
    private static final float DEFAULT_LENS_SHIFT = 1.65f;
    private static final float DEFAULT_CHROMA_SHIFT = 0.6f;
    private static final float DEFAULT_EDGE_FACTOR = 0.55f;
    private static final float DEFAULT_BORDER_WIDTH = 0.825f;
    private static final float DEFAULT_BORDER_STRENGTH = 0.65f;
    private static final float DEFAULT_ICON_STROKE = 0.08f;
    private static final float DEFAULT_ACTIVE_RING_INSET = 1.95f;
    private static final float DEFAULT_FOCUS_RING_OFFSET = 1.8f;
    private static final int DEFAULT_TINT_ALPHA = 150;
    private static final int DEFAULT_BORDER_ALPHA = 215;
    private static final int DEFAULT_ICON_ALPHA = 240;
    private static final int DEFAULT_SHADOW_ARGB = 0x73000000;

    /** Значения по умолчанию (fallback при недоступном ресурсе); совпадают с ресурсом. */
    private static final StandControlsMetrics DEFAULTS = new StandControlsMetrics(
            DEFAULT_BUTTON_DIAMETER, DEFAULT_BUTTON_GAP, DEFAULT_PANEL_PADDING, DEFAULT_SHADOW_MARGIN,
            DEFAULT_EDGE_MARGIN, DEFAULT_MODEL_OVERLAP_ALLOWANCE, DEFAULT_HYSTERESIS_GAP,
            DEFAULT_PANEL_PREFERRED_WIDTH, DEFAULT_PANEL_PREFERRED_HEIGHT, DEFAULT_PANEL_MIN_WIDTH,
            DEFAULT_PANEL_MIN_HEIGHT, DEFAULT_HUD_MARGIN_X, DEFAULT_HUD_MARGIN_BOTTOM,
            DEFAULT_HUD_MIN_FRAME_MS, DEFAULT_BLUR_RADIUS, DEFAULT_SHADOW_OFFSET, DEFAULT_SHADOW_BLUR,
            DEFAULT_CAPSULE_RADIUS, DEFAULT_LENS_WIDTH, DEFAULT_LENS_SHIFT, DEFAULT_CHROMA_SHIFT,
            DEFAULT_EDGE_FACTOR, DEFAULT_BORDER_WIDTH, DEFAULT_BORDER_STRENGTH, DEFAULT_ICON_STROKE,
            DEFAULT_ACTIVE_RING_INSET, DEFAULT_FOCUS_RING_OFFSET, DEFAULT_TINT_ALPHA, DEFAULT_BORDER_ALPHA,
            DEFAULT_ICON_ALPHA, DEFAULT_SHADOW_ARGB);

    public StandControlsMetrics {
        requireRange("buttonDiameter", buttonDiameter, MIN_BUTTON_DIAMETER, MAX_LENGTH);
        requireRange("buttonGap", buttonGap, MIN_ZERO, MAX_LENGTH);
        requireRange("panelPadding", panelPadding, MIN_ZERO, MAX_LENGTH);
        requireRange("shadowMargin", shadowMargin, MIN_ZERO, MAX_LENGTH);
        requireRange("edgeMargin", edgeMargin, MIN_ZERO, MAX_LENGTH);
        requireRange("modelOverlapAllowance", modelOverlapAllowance, MIN_ZERO, MAX_LENGTH);
        requireRange("hysteresisGap", hysteresisGap, MIN_ZERO, MAX_LENGTH);
        requireRange("panelPreferredWidth", panelPreferredWidth, MIN_PANEL_SIZE, MAX_LENGTH);
        requireRange("panelPreferredHeight", panelPreferredHeight, MIN_PANEL_SIZE, MAX_LENGTH);
        requireRange("panelMinWidth", panelMinWidth, MIN_PANEL_SIZE, MAX_LENGTH);
        requireRange("panelMinHeight", panelMinHeight, MIN_PANEL_SIZE, MAX_LENGTH);
        requireRange("hudMarginX", hudMarginX, MIN_ZERO, MAX_LENGTH);
        requireRange("hudMarginBottom", hudMarginBottom, MIN_ZERO, MAX_LENGTH);
        requireFloat("hudMinFrameMs", hudMinFrameMs, MIN_FLOAT, MAX_FRAME_MS);
        requireRange("blurRadius", blurRadius, MIN_ZERO, MAX_LENGTH);
        requireRange("shadowOffset", shadowOffset, MIN_ZERO, MAX_OFFSET);
        requireRange("shadowBlur", shadowBlur, MIN_ZERO, MAX_LENGTH);
        requireFloat("capsuleRadius", capsuleRadius, MIN_FLOAT, MAX_FLOAT);
        requireFloat("lensWidth", lensWidth, MIN_FLOAT, MAX_FLOAT);
        requireFloat("lensShift", lensShift, MIN_FLOAT, MAX_FLOAT);
        requireFloat("chromaShift", chromaShift, MIN_FLOAT, MAX_FLOAT);
        requireFloat("edgeFactor", edgeFactor, MIN_FLOAT, MAX_RATIO);
        requireFloat("borderWidth", borderWidth, MIN_FLOAT, MAX_FLOAT);
        requireFloat("borderStrength", borderStrength, MIN_FLOAT, MAX_RATIO);
        requireFloat("iconStroke", iconStroke, MIN_FLOAT, MAX_RATIO);
        requireFloat("activeRingInset", activeRingInset, MIN_FLOAT, MAX_FLOAT);
        requireFloat("focusRingOffset", focusRingOffset, MIN_FLOAT, MAX_FLOAT);
        requireRange("tintAlpha", tintAlpha, MIN_ZERO, MAX_ALPHA);
        requireRange("borderAlpha", borderAlpha, MIN_ZERO, MAX_ALPHA);
        requireRange("iconAlpha", iconAlpha, MIN_ZERO, MAX_ALPHA);
    }

    /** Значения по умолчанию — точная копия ресурса assets/stand_controls.properties. */
    public static StandControlsMetrics defaults() {
        return DEFAULTS;
    }

    /** Радиус кнопки для hit-test и расчёта геометрии раскладки. */
    public int buttonRadius() {
        return buttonDiameter / DIAMETER_TO_RADIUS_DIVISOR;
    }

    private static void requireRange(String name, int value, int min, int max) {
        if (value < min || value > max) {
            throw new IllegalArgumentException("Параметр " + name + " вне диапазона "
                    + min + ".." + max + ": " + value);
        }
    }

    private static void requireFloat(String name, float value, float min, float max) {
        if (!Float.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException("Параметр " + name + " вне диапазона "
                    + min + ".." + max + ": " + value);
        }
    }
}
