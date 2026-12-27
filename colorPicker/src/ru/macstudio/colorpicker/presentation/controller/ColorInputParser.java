package ru.macstudio.colorpicker.presentation.controller;

/** Разбор числовых полей HEX/RGB/HSV с зажимом в допустимый диапазон. */
public final class ColorInputParser {

    private ColorInputParser() {
    }

    /** Некорректный текст возвращает fallback; число зажимается в [min, max] (не целое → fallback). */
    public static int readClamped(String text, int fallback, int min, int max) {
        String s = text == null ? "" : text.trim();
        try {
            int v = Integer.parseInt(s);
            if (v < min) {
                v = min;
            }
            if (v > max) {
                v = max;
            }
            return v;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
