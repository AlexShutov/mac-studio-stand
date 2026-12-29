package ru.macstudio.colorpicker.domain.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/**
 * Неизменяемый снимок выделения палитры и назначения окон: индекс пресета палитры
 * ({@code -1} — рамки нет) и отсортированный список подсвеченных окон 1..44.
 * Свёртка состояний объединяет окна и берёт первый заданный индекс палитры.
 */
public record HighlightState(int paletteIndex, List<Integer> highlightedWindows) {

    public static final HighlightState NONE = new HighlightState(-1, List.of());

    public HighlightState {
        if (paletteIndex < -1) {
            throw new IllegalArgumentException("Индекс палитры не может быть меньше -1: " + paletteIndex);
        }
        if (highlightedWindows == null) {
            highlightedWindows = List.of();
        } else {
            for (Integer window : highlightedWindows) {
                if (window == null || window < 1 || window > Assignment.WINDOW_COUNT) {
                    throw new IllegalArgumentException("Окно вне 1.." + Assignment.WINDOW_COUNT + ": " + window);
                }
            }
            highlightedWindows = List.copyOf(highlightedWindows);
        }
    }

    /** Состояние с выделенным пресетом палитры (индекс вне палитры — -1) и без окон. */
    public static HighlightState ofPalette(int index) {
        return new HighlightState(index < 0 ? -1 : index, List.of());
    }

    /** Состояние с подсвеченными окнами (отсортировано, без дублей) и без пресета палитры. */
    public static HighlightState ofWindows(Collection<Integer> windows) {
        if (windows == null || windows.isEmpty()) {
            return NONE;
        }
        TreeSet<Integer> sorted = new TreeSet<>(windows);
        return new HighlightState(-1, new ArrayList<>(sorted));
    }

    /** Индекс — первый неотрицательный из двух, окна — отсортированное объединение. */
    public HighlightState merge(HighlightState other) {
        if (other == null) {
            return this;
        }
        int index = paletteIndex >= 0 ? paletteIndex : other.paletteIndex;
        TreeSet<Integer> merged = new TreeSet<>(highlightedWindows);
        merged.addAll(other.highlightedWindows);
        return new HighlightState(index, new ArrayList<>(merged));
    }

    public boolean isPaletteHighlighted() {
        return paletteIndex >= 0;
    }

    public boolean isWindowHighlighted(int window) {
        return highlightedWindows.contains(window);
    }
}
