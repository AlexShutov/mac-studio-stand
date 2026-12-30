package ru.macstudio.colorpicker.domain.exception;

/** Ошибка загрузки или применения темы приложения. */
public final class ThemeException extends RuntimeException {
    public ThemeException(String message) {
        super(message);
    }

    public ThemeException(String message, Throwable cause) {
        super(message, cause);
    }
}
