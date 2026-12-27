package ru.macstudio.colorpicker.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Нумерация 44 окон (4 угла × 11 окон) и циклическое назначение цветов.
 *
 * Окно N (1..44): угол = (N-1)/11 + 1; окно в углу = (N-1)%11 + 1.
 * Цвет окна N = цикл[(N-1) % M], где цикл — список выбранных цветов в порядке выбора.
 * Если список выбранных цветов пуст, цикл состоит из одного цвета — основного цвета роли
 * {@link MainColorRole#BACKLIGHT} (совместимо с прежним полем main_color).
 */
public final class Assignment {
    public static final int CORNERS = 4;
    public static final int WINDOWS_PER_CORNER = 11;
    public static final int WINDOW_COUNT = CORNERS * WINDOWS_PER_CORNER;

    public static final String NUMBERING =
            "Угол 1 окна 01..11 = окна 1..11; угол 2 окна 01..11 = окна 12..22; "
                    + "угол 3 окна 01..11 = окна 23..33; угол 4 окна 01..11 = окна 34..44";
    public static final String MODEL_NAMING =
            "вставка_угол_{corner}_окно_{window_in_corner}, window_in_corner — двузначный 01..11";

    public record Entry(int window, int corner, int windowInCorner, String model,
                        AppColor color, int colorIndexInCycle) {
    }

    private Assignment() {
    }

    public static int cornerOf(int window) {
        checkWindow(window);
        return (window - 1) / WINDOWS_PER_CORNER + 1;
    }

    public static int windowInCorner(int window) {
        checkWindow(window);
        return (window - 1) % WINDOWS_PER_CORNER + 1;
    }

    public static int windowNumber(int corner, int windowInCorner) {
        if (corner < 1 || corner > CORNERS) {
            throw new IllegalArgumentException("corner вне 1.." + CORNERS + ": " + corner);
        }
        if (windowInCorner < 1 || windowInCorner > WINDOWS_PER_CORNER) {
            throw new IllegalArgumentException("windowInCorner вне 1.." + WINDOWS_PER_CORNER + ": " + windowInCorner);
        }
        return (corner - 1) * WINDOWS_PER_CORNER + windowInCorner;
    }

    public static String modelName(int corner, int windowInCorner) {
        windowNumber(corner, windowInCorner);
        return String.format(Locale.ROOT, "вставка_угол_%d_окно_%02d", corner, windowInCorner);
    }

    public static boolean usesFallback(List<AppColor> selected) {
        return selected == null || selected.isEmpty();
    }

    public static int cycleLength(List<AppColor> selected) {
        return usesFallback(selected) ? 1 : selected.size();
    }

    /** Строит назначение для всех 44 окон. */
    public static List<Entry> assign(List<AppColor> selected, AppColor mainColor) {
        if (mainColor == null) {
            throw new IllegalArgumentException("Основной цвет не задан");
        }
        List<AppColor> cycle = usesFallback(selected) ? List.of(mainColor) : List.copyOf(selected);
        List<Entry> result = new ArrayList<>(WINDOW_COUNT);
        for (int w = 1; w <= WINDOW_COUNT; w++) {
            int corner = cornerOf(w);
            int inCorner = windowInCorner(w);
            int cycleIndex = (w - 1) % cycle.size();
            result.add(new Entry(w, corner, inCorner, modelName(corner, inCorner), cycle.get(cycleIndex), cycleIndex));
        }
        return result;
    }

    private static void checkWindow(int window) {
        if (window < 1 || window > WINDOW_COUNT) {
            throw new IllegalArgumentException("Окно вне 1.." + WINDOW_COUNT + ": " + window);
        }
    }
}
