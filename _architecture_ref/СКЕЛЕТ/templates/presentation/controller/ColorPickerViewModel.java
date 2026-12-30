package ru.macstudio.colorpicker.presentation.controller;

import ru.macstudio.colorpicker.domain.model.AppColor;

/**
 * Неизменяемый снимок состояния для отрисовки окна.
 * Контроллер создаёт новый экземпляр после каждого действия;
 * окно не мутирует модель и не обращается к сервисам домена напрямую.
 *
 * <p>Поля — пример; окончательный состав определяется потребностями отрисовки
 * (текущий цвет, список цикла, активный индекс, признак резервного режима,
 * длина цикла, назначение по окнам, состояние кнопок, путь сохранения).</p>
 */
public record ColorPickerViewModel(
        AppColor mainColor,
        java.util.List<AppColor> selectedColors,
        int activeSelectedIndex,
        boolean fallbackCycle,
        int cycleLength,
        String locationDescription,
        boolean canClearSelected,
        boolean dirty) {
}
