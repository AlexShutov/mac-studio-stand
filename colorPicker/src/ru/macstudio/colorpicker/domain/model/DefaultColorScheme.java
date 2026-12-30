package ru.macstudio.colorpicker.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Схема цветов приложения по умолчанию: пять основных цветов-ролей и упорядоченный цикл
 * выбранных цветов. Единственный источник значений по умолчанию для свежего запуска
 * ({@code ColorSelectionService.loadOrDefault()}), рендера иконок и постера.
 * Цвета хранятся без привязки к палитре; {@code PaletteService} приводит их к пресетам.
 */
public final class DefaultColorScheme {
    private final Map<MainColorRole, AppColor> mainColors;
    private final List<AppColor> selectedColors;

    public DefaultColorScheme(Map<MainColorRole, AppColor> mainColors, List<AppColor> selectedColors) {
        if (mainColors == null) {
            throw new IllegalArgumentException("Карта основных цветов схемы не задана");
        }
        AppColor base = mainColors.get(MainColorRole.DEFAULT);
        if (base == null) {
            for (MainColorRole role : MainColorRole.values()) {
                if (mainColors.get(role) != null) {
                    base = mainColors.get(role);
                    break;
                }
            }
        }
        if (base == null) {
            throw new IllegalArgumentException("Нет ни одного основного цвета схемы");
        }
        EnumMap<MainColorRole, AppColor> resolved = new EnumMap<>(MainColorRole.class);
        for (MainColorRole role : MainColorRole.values()) {
            AppColor color = mainColors.get(role);
            resolved.put(role, color != null ? color : base);
        }
        this.mainColors = resolved;
        List<AppColor> cycle = new ArrayList<>();
        if (selectedColors != null) {
            for (AppColor color : selectedColors) {
                if (color == null || contains(cycle, color)) {
                    continue;
                }
                cycle.add(color);
            }
        }
        this.selectedColors = cycle;
    }

    private static boolean contains(List<AppColor> colors, AppColor color) {
        for (AppColor existing : colors) {
            if (existing.sameRgb(color)) {
                return true;
            }
        }
        return false;
    }

    public Map<MainColorRole, AppColor> mainColors() {
        return Collections.unmodifiableMap(new EnumMap<>(mainColors));
    }

    public List<AppColor> selectedColors() {
        return Collections.unmodifiableList(new ArrayList<>(selectedColors));
    }

    /** Новое состояние выбора с ролями схемы и её циклом выбранных цветов. */
    public ColorState createState() {
        ColorState state = new ColorState(mainColors);
        state.replaceSelected(selectedColors);
        return state;
    }
}
