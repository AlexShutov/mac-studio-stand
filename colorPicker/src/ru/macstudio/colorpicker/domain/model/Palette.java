package ru.macstudio.colorpicker.domain.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Неизменяемый каталог палитры проекта, построенный из записей {@code PaletteSource}.
 * Не содержит статических обращений к данным: экземпляр создаёт {@code PaletteService}.
 */
public final class Palette {
    private final List<PaletteGroup> groups;
    private final List<AppColor> all;

    public Palette(List<PaletteGroup> groups) {
        this.groups = groups == null ? List.of() : List.copyOf(groups);
        List<AppColor> flat = new ArrayList<>();
        for (PaletteGroup g : this.groups) {
            flat.addAll(g.colors());
        }
        this.all = List.copyOf(flat);
    }

    public List<PaletteGroup> groups() {
        return groups;
    }

    public List<AppColor> all() {
        return all;
    }

    /** Палитровый экземпляр с данным точным RGB или null, если такого цвета нет. */
    public AppColor findByRgb(int r, int g, int b) {
        for (AppColor color : all) {
            if (color.r == r && color.g == g && color.b == b) {
                return color;
            }
        }
        return null;
    }
}
