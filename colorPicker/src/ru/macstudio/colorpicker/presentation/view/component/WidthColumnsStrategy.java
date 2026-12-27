package ru.macstudio.colorpicker.presentation.view.component;

/**
 * Политика колонок «по доступной ширине» для второстепенного списка {@link ColorSequence}:
 * сколько слотов помещается в строку при данной ширине контейнера.
 */
public final class WidthColumnsStrategy implements ColumnStrategy {

    @Override
    public int columnsFor(int availableWidth, int slotWidth, int hgap) {
        int step = Math.max(1, slotWidth + hgap);
        return Math.max(1, (Math.max(0, availableWidth) + hgap) / step);
    }
}
