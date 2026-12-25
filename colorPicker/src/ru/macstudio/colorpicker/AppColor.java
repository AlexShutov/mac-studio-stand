package ru.macstudio.colorpicker;

import java.util.Locale;

/**
 * Неизменяемый RGB-цвет приложения. Если RGB совпадает с цветом палитры проекта,
 * цвет наследует код и название из палитры; иначе это «Пользовательский» цвет.
 */
public final class AppColor {
    public static final String CUSTOM_NAME = "Пользовательский";

    public final int r;
    public final int g;
    public final int b;
    public final String code;
    public final String name;

    private AppColor(int r, int g, int b, String code, String name) {
        this.r = clamp(r);
        this.g = clamp(g);
        this.b = clamp(b);
        this.code = code;
        this.name = name;
    }

    /** Цвет из исходной палитры проекта (с кодом и названием). */
    static AppColor palette(String code, String name, int r, int g, int b) {
        return new AppColor(r, g, b, code, name);
    }

    /** Любой RGB-цвет; если он совпал с палитрой, возвращается палитровый экземпляр. */
    public static AppColor rgb(int r, int g, int b) {
        int rr = clamp(r);
        int gg = clamp(g);
        int bb = clamp(b);
        AppColor p = Palette.findByRgb(rr, gg, bb);
        return p != null ? p : new AppColor(rr, gg, bb, null, CUSTOM_NAME);
    }

    /** Принудительно пользовательский цвет без поиска в палитре. */
    static AppColor custom(int r, int g, int b) {
        return new AppColor(r, g, b, null, CUSTOM_NAME);
    }

    public static int clamp(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    public String hex() {
        return String.format(Locale.ROOT, "#%02X%02X%02X", r, g, b);
    }

    public String rgbText() {
        return r + ", " + g + ", " + b;
    }

    public String displayName() {
        return name == null || name.isBlank() ? CUSTOM_NAME : name;
    }

    public String fullLabel() {
        return code == null ? displayName() : code + " · " + displayName();
    }

    public boolean sameRgb(AppColor other) {
        return other != null && r == other.r && g == other.g && b == other.b;
    }

    public boolean isPalette() {
        return code != null;
    }

    /** Воспринимаемая яркость 0..1 — для выбора контрастного цвета текста на плитке. */
    public double perceptualLuminance() {
        return (0.299 * r + 0.587 * g + 0.114 * b) / 255.0;
    }

    public boolean prefersDarkText() {
        return perceptualLuminance() > 0.58;
    }

    /** Разбор HEX вида #RRGGBB или RRGGBB; возвращает упакованный RGB или -1 при ошибке. */
    public static int parseHex(String text) {
        if (text == null) {
            return -1;
        }
        String s = text.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        if (s.length() != 6) {
            return -1;
        }
        for (int i = 0; i < s.length(); i++) {
            if (Character.digit(s.charAt(i), 16) < 0) {
                return -1;
            }
        }
        try {
            return Integer.parseInt(s, 16);
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    public static AppColor fromHex(String text) {
        int rgb = parseHex(text);
        if (rgb < 0) {
            return null;
        }
        return rgb((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AppColor other)) {
            return false;
        }
        return r == other.r && g == other.g && b == other.b;
    }

    @Override
    public int hashCode() {
        return (r << 16) | (g << 8) | b;
    }

    @Override
    public String toString() {
        return (code == null ? "" : code + " ") + displayName() + " " + hex() + " (" + rgbText() + ")";
    }
}
