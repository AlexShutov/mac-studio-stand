package ru.macstudio.colorpicker.presentation.view.component;

/**
 * Стратегия выбора ориентации контейнера основных цветов по ширине карточки
 * и числу второстепенных слотов (включая последний пустой слот).
 */
public interface ColorsOrientationStrategy {

    MainColorsContainer.Orientation choose(int contentWidth, int secondarySlotCount);
}
