package ru.macstudio.colorpicker.presentation.theme;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import ru.macstudio.colorpicker.domain.exception.ThemeException;
import ru.macstudio.colorpicker.domain.model.ThemeModel;

/**
 * Неизменяемые 18 троек линейных RGB float для 3D-конвейера (MacStudio.render.*).
 * Значения читаются в шейдерах как uniforms каждый кадр; defaults() — черновой Wildberries.
 */
public final class SceneTheme {
    private static final List<String> TOKENS = List.of(
            "metalBase", "graphiteAlbedo", "graphiteF0", "tableAlbedo", "tableF0",
            "keyLight", "fillLight", "rimLight", "envLow", "envMid", "envHigh",
            "softboxKey", "softboxFill", "softboxRim", "bgInner", "bgOuter", "bgGlow", "footAlbedo");

    private final float[][] values;

    private SceneTheme(float[][] values) {
        this.values = new float[values.length][];
        for (int i = 0; i < values.length; i++) {
            this.values[i] = values[i].clone();
        }
    }

    /** Wildberries по умолчанию: те же 18 троек, что в assets/themes/wildberries.properties. */
    public static SceneTheme defaults() {
        return new SceneTheme(new float[][] {
                {0.120f, 0.095f, 0.155f},
                {0.045f, 0.032f, 0.060f},
                {0.035f, 0.025f, 0.050f},
                {0.035f, 0.022f, 0.050f},
                {0.04f, 0.04f, 0.04f},
                {3.0f, 2.4f, 2.8f},
                {0.55f, 0.35f, 1.0f},
                {0.014f, 0.003f, 0.009f},
                {0.020f, 0.008f, 0.030f},
                {0.070f, 0.030f, 0.110f},
                {0.160f, 0.090f, 0.240f},
                {2.6f, 2.5f, 2.4f},
                {0.55f, 0.35f, 1.0f},
                {0.70f, 0.15f, 0.55f},
                {0.130f, 0.055f, 0.190f},
                {0.035f, 0.012f, 0.055f},
                {0.30f, 0.09f, 0.45f},
                {0.62f, 0.60f, 0.56f}});
    }

    /**
     * Разбор всех MacStudio.render.* из свойств темы: ровно 3 конечных неотрицательных числа
     * через запятую (Locale.ROOT). Отсутствие или невалидность → ThemeException.
     */
    public static SceneTheme parse(ThemeModel model) {
        if (model == null) {
            throw new ThemeException("Тема для SceneTheme не задана");
        }
        Map<String, String> props = model.properties();
        float[][] parsed = new float[TOKENS.size()][];
        for (int i = 0; i < TOKENS.size(); i++) {
            String token = TOKENS.get(i);
            String key = "MacStudio.render." + token;
            String raw = props.get(key);
            if (raw == null || raw.trim().isEmpty()) {
                throw new ThemeException("Тема " + model.id() + ": отсутствует render-токен " + key);
            }
            String[] parts = raw.trim().split(",", -1);
            if (parts.length != 3) {
                throw new ThemeException("Тема " + model.id() + ": render-токен " + key
                        + " должен содержать 3 числа через запятую: " + raw);
            }
            float[] triple = new float[3];
            for (int c = 0; c < 3; c++) {
                String s = parts[c].trim();
                if (s.isEmpty()) {
                    throw new ThemeException("Тема " + model.id() + ": пустой компонент render-токена " + key);
                }
                double d;
                try {
                    d = Double.parseDouble(s);
                } catch (NumberFormatException ex) {
                    throw new ThemeException("Тема " + model.id() + ": нечисловой render-токен " + key + " = " + raw, ex);
                }
                float f = (float) d;
                if (!Double.isFinite(d) || !Float.isFinite(f) || d < 0.0) {
                    throw new ThemeException("Тема " + model.id() + ": render-токен " + key
                            + " должен быть конечным неотрицательным: " + raw);
                }
                triple[c] = f;
            }
            parsed[i] = triple;
        }
        return new SceneTheme(parsed);
    }

    private float[] value(int index) {
        return values[index].clone();
    }

    public float[] metalBase() { return value(0); }
    public float[] graphiteAlbedo() { return value(1); }
    public float[] graphiteF0() { return value(2); }
    public float[] tableAlbedo() { return value(3); }
    public float[] tableF0() { return value(4); }
    public float[] keyLight() { return value(5); }
    public float[] fillLight() { return value(6); }
    public float[] rimLight() { return value(7); }
    public float[] envLow() { return value(8); }
    public float[] envMid() { return value(9); }
    public float[] envHigh() { return value(10); }
    public float[] softboxKey() { return value(11); }
    public float[] softboxFill() { return value(12); }
    public float[] softboxRim() { return value(13); }
    public float[] bgInner() { return value(14); }
    public float[] bgOuter() { return value(15); }
    public float[] bgGlow() { return value(16); }
    public float[] footAlbedo() { return value(17); }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SceneTheme other)) {
            return false;
        }
        return Arrays.deepEquals(values, other.values);
    }

    @Override
    public int hashCode() {
        return Arrays.deepHashCode(values);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("SceneTheme{");
        for (int i = 0; i < TOKENS.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(TOKENS.get(i)).append("=").append(Arrays.toString(values[i]));
        }
        return sb.append("}").toString();
    }
}
