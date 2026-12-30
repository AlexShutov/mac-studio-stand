package ru.macstudio.colorpicker.domain.model;

/**
 * Чистая математика HSL ↔ RGB и HSL ↔ HSV. Hue 0..360° (нормируется в [0, 360)),
 * saturation/lightness 0..1. Для серых цветов hue сохраняется как заданное значение.
 */
public record HslColor(float hue, float saturation, float lightness) {

    public HslColor {
        hue = normalizeHue(hue);
        saturation = clamp(saturation);
        lightness = clamp(lightness);
    }

    /** RGB 0..255 -> HSL; при сером цвете hue = 0. */
    public static HslColor fromRgb(int r, int g, int b) {
        float rf = AppColor.clamp(r) / 255f;
        float gf = AppColor.clamp(g) / 255f;
        float bf = AppColor.clamp(b) / 255f;
        float max = Math.max(rf, Math.max(gf, bf));
        float min = Math.min(rf, Math.min(gf, bf));
        float d = max - min;
        float l = (max + min) / 2f;
        float h = 0f;
        float s = 0f;
        if (d > 1e-7f) {
            if (max == rf) {
                h = 60f * (((gf - bf) / d) % 6f);
            } else if (max == gf) {
                h = 60f * ((bf - rf) / d + 2f);
            } else {
                h = 60f * ((rf - gf) / d + 4f);
            }
            float denom = 1f - Math.abs(2f * l - 1f);
            s = denom <= 1e-7f ? 1f : d / denom;
        }
        return new HslColor(h, s, l);
    }

    /** HSV -> HSL с сохранением переданного hue (важно для серых цветов). */
    public static HslColor fromHsv(HsvColor hsv) {
        if (hsv == null) {
            return new HslColor(0f, 0f, 0f);
        }
        float v = clamp(hsv.value());
        float s = clamp(hsv.saturation());
        float l = v * (1f - s / 2f);
        float sl = 0f;
        if (s > 1e-7f && l > 1e-7f && l < 1f - 1e-7f) {
            sl = (v - l) / Math.min(l, 1f - l);
        }
        return new HslColor(hsv.hue(), sl, l);
    }

    /** HSL (hue 0..360, sat/light 0..1) -> RGB 0..255. */
    public static int[] hslToRgb(float hue, float saturation, float lightness) {
        float hh = normalizeHue(hue);
        float s = clamp(saturation);
        float l = clamp(lightness);
        float c = (1f - Math.abs(2f * l - 1f)) * s;
        float x = c * (1f - Math.abs((hh / 60f) % 2f - 1f));
        float m = l - c / 2f;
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

    /** RGB 0..255 -> HSL: [hue 0..360, saturation 0..1, lightness 0..1]. */
    public static float[] rgbToHsl(int r, int g, int b) {
        HslColor hsl = fromRgb(r, g, b);
        return new float[]{hsl.hue(), hsl.saturation(), hsl.lightness()};
    }

    public int[] toRgb() {
        return hslToRgb(hue, saturation, lightness);
    }

    /** HSL -> HSV; hue сохраняется даже для серых цветов. */
    public HsvColor toHsv() {
        float v = lightness + saturation * Math.min(lightness, 1f - lightness);
        float sv = 0f;
        if (v > 1e-7f && saturation > 1e-7f) {
            sv = 2f * (1f - lightness / v);
        }
        return new HsvColor(hue, clamp(sv), clamp(v));
    }

    /** Кратчайшее угловое расстояние между оттенками, 0..180°. */
    public static float hueDistance(float a, float b) {
        float d = Math.abs(normalizeHue(a) - normalizeHue(b));
        return d > 180f ? 360f - d : d;
    }

    private static float normalizeHue(float hue) {
        float h = hue % 360f;
        if (h < 0f) {
            h += 360f;
        }
        return h >= 360f ? 0f : h;
    }

    private static float clamp(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }
}
