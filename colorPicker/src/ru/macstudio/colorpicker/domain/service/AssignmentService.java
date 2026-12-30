package ru.macstudio.colorpicker.domain.service;

import java.util.List;

import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.MainColorRole;

/** Расчёт назначения цветов окнам 1–44 по состоянию выбора (делегат чистой логики Assignment). */
public final class AssignmentService {

    public List<Assignment.Entry> assignment(ColorState state) {
        if (state == null) {
            throw new IllegalArgumentException("Состояние не задано");
        }
        return Assignment.assign(state.getSelectedColors(), state.getMainColor(MainColorRole.BACKLIGHT));
    }

    public int cycleLength(ColorState state) {
        return Assignment.cycleLength(state == null ? null : state.getSelectedColors());
    }

    public boolean usesFallback(ColorState state) {
        return Assignment.usesFallback(state == null ? null : state.getSelectedColors());
    }
}
