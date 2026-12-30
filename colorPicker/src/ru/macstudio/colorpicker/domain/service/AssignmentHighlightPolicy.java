package ru.macstudio.colorpicker.domain.service;

import java.util.ArrayList;
import java.util.List;

import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.HighlightState;
import ru.macstudio.colorpicker.domain.model.MainColorRole;

/**
 * Рамки плиток назначения окон 1..44: все окна, чей цвет совпадает по RGB с редактируемым.
 * При правке нижней подсветки (роль BACKLIGHT) рамки плиток снимаются; резервный цикл
 * (пустой список) при правке другой роли подсвечивает все 44 окна, если цвет совпал.
 */
public final class AssignmentHighlightPolicy implements HighlightPolicy {

    @Override
    public HighlightState highlight(Context ctx) {
        if (ctx == null || ctx.state() == null || ctx.assignment() == null) {
            return HighlightState.NONE;
        }
        if (ctx.editsMainRole(MainColorRole.BACKLIGHT)) {
            return HighlightState.NONE;
        }
        if (ctx.editedColor() == null) {
            return HighlightState.NONE;
        }
        List<Integer> windows = new ArrayList<>();
        for (Assignment.Entry entry : ctx.assignment()) {
            if (entry != null && entry.color() != null && entry.color().sameRgb(ctx.editedColor())) {
                windows.add(entry.window());
            }
        }
        return HighlightState.ofWindows(windows);
    }
}
