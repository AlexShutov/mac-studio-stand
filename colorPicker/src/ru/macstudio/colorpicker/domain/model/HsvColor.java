package ru.macstudio.colorpicker.domain.model;

/**
 * Чистая математика HSV ↔ RGB (перенесена из пикера). Hue 0..360°, saturation/value 0..1.
 */
public record HsvColor(float hue, float saturation, float value) {

    /** RGB 0..255 -> HSV: [hue 0..360, sat 0..1, val 0..1]. */
    public static float[] rgbToHsv(int r, int g, int b) {
        float rf = AppColor.clamp(r) / 255f;
        float gf = AppColor.clamp(g) / 255f;
        float bf = AppColor.clamp(b) / 255f;
        float max = Math.max(rf, Math.max(gf, bf));
        float min = Math.min(rf, Math.min(gf, bf));
        float d = max - min;
        float h = 0f;
        if (d > 1e-7f) {
            if (max == rf) {
                h = 60f * (((gf - bf) / d) % 6f);
            } else if (max == gf) {
                h = 60f * ((bf - rf) / d + 2f);
            } else {
                h = 60f * ((rf - gf) / d + 4f);
            }
            if (h < 0f) {
                h += 360f;
            }
        }
        float s = max <= 1e-7f ? 0f : d / max;
        return new float[]{h, s, max};
    }

    /** HSV (hue 0..360, sat/val 0..1) -> RGB 0..255. */
    public static int[] hsvToRgb(float h, float s, float v) {
        float hh = ((h % 360f) + 360f) % 360f;
        float ss = clamp(s, 0f, 1f);
        float vv = clamp(v, 0f, 1f);
        float c = vv * ss;
        float x = c * (1f - Math.abs((hh / 60f) % 2f - 1f));
        float m = vv - c;
        float r1;
        float g1;
        float b1;
        if (hh < 60f) {
            r1 = c;
            g1 = x;
            b1 = 0f;
        } else if (hh < 120f) {
            r1 = x;
            g1 = c;
            b1 = 0f;
        } else if (hh < 180f) {
            r1 = 0f;
            g1 = c;
            b1 = x;
        } else if (hh < 240f) {
            r1 = 0f;
            g1 = x;
            b1 = c;
        } else if (hh < 300f) {
            r1 = x;
            g1 = 0f;
            b1 = c;
        } else {
            r1 = c;
            g1 = 0f;
            b1 = x;
        }
        return new int[]{
                AppColor.clamp(Math.round((r1 + m) * 255f)),
                AppColor.clamp(Math.round((g1 + m) * 255f)),
                AppColor.clamp(Math.round((b1 + m) * 255f))
        };
    }

    public static HsvColor fromRgb(int r, int g, int b) {
        float[] hsv = rgbToHsv(r, g, b);
        return new HsvColor(hsv[0], hsv[1], hsv[2]);
    }

    public int[] toRgb() {
        return hsvToRgb(hue, saturation, value);
    }

    public static float clamp(float v, float min, float max) {
        return v < min ? min : (v > max ? max : v);
    }
}
