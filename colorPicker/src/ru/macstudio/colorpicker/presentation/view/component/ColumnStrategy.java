package ru.macstudio.colorpicker.presentation.view.component;

/**
 * Стратегия числа колонок грид-контейнера слотов {@link ColorGridContainer}:
 * политика раскладки отделена от каркаса сетки (Strategy + Template Method).
 */
public interface ColumnStrategy {

    /** Число колонок при доступной ширине контента, ширине слота и горизонтальном шаге. */
    int columnsFor(int availableWidth, int slotWidth, int hgap);
}
