package ru.macstudio.colorpicker.domain.model;

import java.util.List;

/** Группа палитры проекта: код группы, заголовок, подзаголовок и цвета. */
public record PaletteGroup(String code, String title, String subtitle, List<AppColor> colors) {
    public PaletteGroup {
        colors = colors == null ? List.of() : List.copyOf(colors);
    }
}
