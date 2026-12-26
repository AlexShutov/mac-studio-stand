package ru.macstudio.colorpicker.presentation.controller;

/**
 * Поканальный тонмаппинг (аппроксимация ACES по Narkowicz) и sRGB. Формула ровно та же, что в шейдере композита.
 * inverse подбирает яркость свечения так, чтобы после тонмаппинга получился ровно выбранный пользователем цвет.
 */
public final class StandTonemap {
    private StandTonemap() {
    }

    /** y = x·(2.51x+0.03) / (x·(2.43x+0.59)+0.14), x ≥ 0. */
    public static double forward(double x) {
        if (x <= 0.0) {
            return 0.0;
        }
        return Math.min(1.0, (x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14));
    }

    /** Обратная к forward: такое x ≥ 0, что forward(x) = y. */
    public static double inverse(double y) {
        if (y <= 0.0) {
            return 0.0;
        }
        double value = Math.min(y, 1.0);
        double a = 2.43 * value - 2.51;
        double b = 0.59 * value - 0.03;
        double c = 0.14 * value;
        if (Math.abs(a) < 1e-9) {
            return -c / b;
        }
        double root = Math.sqrt(Math.max(0.0, b * b - 4.0 * a * c));
        double x1 = (-b + root) / (2.0 * a);
        double x2 = (-b - root) / (2.0 * a);
        return Math.max(x1, x2);
    }

    public static double srgbToLinear(double c) {
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** Яркость свечения (линейную), дающую после тонмаппинга sRGB-канал 0..255. */
    public static float emissive(int srgb0To255) {
        return (float) inverse(srgbToLinear(srgb0To255 / 255.0));
    }
}
