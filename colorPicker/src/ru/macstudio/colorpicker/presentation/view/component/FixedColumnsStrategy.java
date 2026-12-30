package ru.macstudio.colorpicker.presentation.view.component;

/**
 * Политика фиксированного числа колонок: для контейнера основных ролей это 2 колонки
 * в wide-режиме и 1 колонка в vertical-режиме независимо от доступной ширины.
 */
public final class FixedColumnsStrategy implements ColumnStrategy {

    private final int columns;

    public FixedColumnsStrategy(int columns) {
        if (columns < 1) {
            throw new IllegalArgumentException("Число колонок должно быть >= 1: " + columns);
        }
        this.columns = columns;
    }

    public int columns() {
        return columns;
    }

    @Override
    public int columnsFor(int availableWidth, int slotWidth, int hgap) {
        return columns;
    }
}
