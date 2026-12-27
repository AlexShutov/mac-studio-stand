package ru.macstudio.colorpicker.domain.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Palette;
import ru.macstudio.colorpicker.domain.model.PaletteColor;
import ru.macstudio.colorpicker.domain.model.PaletteGroup;
import ru.macstudio.colorpicker.domain.port.PaletteSource;

/**
 * Каталог палитры проекта и распознавание цветов: RGB/HEX, совпавший с пресетом,
 * превращается в палитровый экземпляр с кодом и названием; иначе — пользовательский цвет.
 */
public final class PaletteService {

    private static final Map<String, String[]> GROUP_TITLES = Map.of(
            "A", new String[]{"Киберпанк 2077", "неоновые акценты Найт-Сити"},
            "B", new String[]{"Wildberries", "фирменные фиолетовые и ягодные"},
            "C", new String[]{"Лазурные оттенки", "глубокая лазурь и небесный свет"},
            "D", new String[]{"Весенние свежие", "молодая зелень, мята и цвет"});

    private final Palette palette;

    public PaletteService(PaletteSource source) {
        if (source == null) {
            throw new IllegalArgumentException("Источник палитры не задан");
        }
        List<PaletteColor> entries = source.entries();
        Map<String, List<AppColor>> byGroup = new LinkedHashMap<>();
        if (entries != null) {
            for (PaletteColor entry : entries) {
                if (entry == null) {
                    continue;
                }
                AppColor color = AppColor.palette(entry.code(), entry.name(),
                        entry.r(), entry.g(), entry.b());
                byGroup.computeIfAbsent(entry.group(), k -> new ArrayList<>()).add(color);
            }
        }
        List<PaletteGroup> groups = new ArrayList<>();
        for (Map.Entry<String, List<AppColor>> e : byGroup.entrySet()) {
            String[] titles = GROUP_TITLES.get(e.getKey());
            String title = titles == null ? e.getKey() : titles[0];
            String subtitle = titles == null ? "" : titles[1];
            groups.add(new PaletteGroup(e.getKey(), title, subtitle, e.getValue()));
        }
        this.palette = new Palette(groups);
    }

    public Palette palette() {
        return palette;
    }

    public List<AppColor> all() {
        return palette.all();
    }

    public List<PaletteGroup> groups() {
        return palette.groups();
    }

    /** Цвет по умолчанию приложения — первый пресет палитры (A1). */
    public AppColor defaultColor() {
        List<AppColor> all = palette.all();
        if (all.isEmpty()) {
            throw new IllegalStateException("Палитра пуста — нет цвета по умолчанию");
        }
        return all.get(0);
    }

    /** Палитровый экземпляр с данным RGB или null. */
    public AppColor findByRgb(int r, int g, int b) {
        return palette.findByRgb(AppColor.clamp(r), AppColor.clamp(g), AppColor.clamp(b));
    }

    /** Распознаёт цвет: палитровый пресет при точном совпадении RGB, иначе пользовательский. */
    public AppColor resolve(int r, int g, int b) {
        int rr = AppColor.clamp(r);
        int gg = AppColor.clamp(g);
        int bb = AppColor.clamp(b);
        AppColor preset = palette.findByRgb(rr, gg, bb);
        return preset != null ? preset : AppColor.rgb(rr, gg, bb);
    }

    /** Возвращает тот же цвет, приведённый к палитровому экземпляру при совпадении RGB. */
    public AppColor resolve(AppColor color) {
        return color == null ? null : resolve(color.r, color.g, color.b);
    }

    /** Разбор HEX вида #RRGGBB/RRGGBB с распознаванием палитры; null при ошибке формата. */
    public AppColor fromHex(String text) {
        int rgb = AppColor.parseHex(text);
        if (rgb < 0) {
            return null;
        }
        return resolve((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
    }
}
