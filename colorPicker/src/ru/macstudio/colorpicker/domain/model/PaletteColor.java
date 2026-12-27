package ru.macstudio.colorpicker.domain.model;

/** Неизменяемая запись палитры проекта: группа, код, название и RGB. */
public record PaletteColor(String group, String code, String name, int r, int g, int b) {
}
