package ru.macstudio.colorpicker.presentation.controller;

/**
 * Сообщение статусной строки. Форматирование текста — в контроллере/presentation;
 * домен возвращает данные и коды, а не готовые фразы интерфейса.
 */
public record StatusMessage(String text, Level level) {
    public enum Level { INFO, OK, WARN }
}
