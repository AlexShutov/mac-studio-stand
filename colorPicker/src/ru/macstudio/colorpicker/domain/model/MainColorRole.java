package ru.macstudio.colorpicker.domain.model;

/**
 * Основные цвета-роли подставки в фиксированном порядке отображения:
 * нижняя подсветка и четыре математических знака на плоских гранях.
 * У роли есть стабильный код для JSON, русское название для статусов/тултипов
 * и короткий глиф для слота основного цвета.
 */
public enum MainColorRole {
    BACKLIGHT("BACKLIGHT", "Нижняя подсветка", "↓"),
    INFINITY("INFINITY", "Бесконечность", "∞"),
    CLOSED_DOUBLE_INTEGRAL("CLOSED_DOUBLE_INTEGRAL", "Замкнутый двойной интеграл", "∯"),
    LAPLACIAN("LAPLACIAN", "Лапласиан", "∇²"),
    PARTIAL_DERIVATIVE("PARTIAL_DERIVATIVE", "Частная производная", "∂");

    /** Число основных ролей (нижняя подсветка + 4 математических знака). */
    public static final int COUNT = 5;

    /** Роль по умолчанию для состояния NONE и резервного назначения окон. */
    public static final MainColorRole DEFAULT = BACKLIGHT;

    private final String code;
    private final String title;
    private final String glyph;

    MainColorRole(String code, String title, String glyph) {
        this.code = code;
        this.title = title;
        this.glyph = glyph;
    }

    /** Стабильный код роли для JSON (не локализуется). */
    public String code() {
        return code;
    }

    /** Русское название роли для тултипов и статусных сообщений. */
    public String title() {
        return title;
    }

    /** Короткий глиф роли для отрисовки на слоте основного цвета. */
    public String glyph() {
        return glyph;
    }

    /** Роль по коду из JSON; null для неизвестного/пустого кода. */
    public static MainColorRole fromCode(String code) {
        if (code == null) {
            return null;
        }
        String normalized = code.trim();
        for (MainColorRole role : values()) {
            if (role.code.equalsIgnoreCase(normalized)) {
                return role;
            }
        }
        return null;
    }
}
