package ru.macstudio.colorpicker.presentation.controller;

import java.util.List;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.HsvColor;

/**
 * Неизменяемый снимок состояния для отрисовки окна. Контроллер создаёт новый экземпляр
 * после каждого действия; окно только отображает снимок и не мутирует домен.
 */
public record ColorPickerViewModel(
        AppColor mainColor,
        AppColor editedColor,
        List<AppColor> selectedColors,
        boolean mainSelected,
        int selectedSmallIndex,
        HsvColor hsv,
        boolean fallbackCycle,
        int cycleLength,
        List<Assignment.Entry> assignment,
        List<AppColor> paletteColors,
        String locationDescription,
        boolean canClearSelected,
        boolean newSlotSelected,
        AppColor pendingColor) {

    public ColorPickerViewModel {
        selectedColors = selectedColors == null ? List.of() : List.copyOf(selectedColors);
        assignment = assignment == null ? List.of() : List.copyOf(assignment);
        paletteColors = paletteColors == null ? List.of() : List.copyOf(paletteColors);
        if (!newSlotSelected) {
            pendingColor = null;
        }
    }
}
