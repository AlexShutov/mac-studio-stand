package ru.macstudio.colorpicker.presentation.controller;

/** Сообщение статусной строки. Форматирование текста — в контроллере/presentation. */
public record StatusMessage(String text, Level level) {
    public enum Level { INFO, OK, WARN }

    public static StatusMessage info(String text) {
        return new StatusMessage(text, Level.INFO);
    }

    public static StatusMessage ok(String text) {
        return new StatusMessage(text, Level.OK);
    }

    public static StatusMessage warn(String text) {
        return new StatusMessage(text, Level.WARN);
    }
}
