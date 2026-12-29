package ru.macstudio.colorpicker.domain.service;

import java.util.List;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.ColorState;
import ru.macstudio.colorpicker.domain.model.HighlightState;
import ru.macstudio.colorpicker.domain.model.MainColorRole;

/**
 * Правило выделения палитры/назначения по снимку состояния выбора и назначения окон.
 * Новое правило добавляется отдельной политикой и включается в цепочку {@link HighlightService}.
 */
public interface HighlightPolicy {

    HighlightState highlight(Context ctx);

    /** Вход политики: редактируемый цвет, состояние выбора, палитра и назначение окон 1..44. */
    record Context(AppColor editedColor, ColorState state, List<AppColor> palette,
                   List<Assignment.Entry> assignment) {
        /** Правится основная роль (не SMALL и не NEW) и именно указанная роль. */
        public boolean editsMainRole(MainColorRole role) {
            return !state.isNewSelected() && state.smallSelectedIndex() < 0
                    && state.activeMainRole() == role;
        }
    }
}
