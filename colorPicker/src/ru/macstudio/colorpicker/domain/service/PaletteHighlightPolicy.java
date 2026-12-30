package ru.macstudio.colorpicker.domain.service;

import java.util.List;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.HighlightState;

/**
 * Рамка пресета палитры: первый пресет с тем же RGB, что и редактируемый цвет.
 * Пользовательский цвет вне палитры и пустая палитра дают -1; дубликат даёт первый индекс.
 */
public final class PaletteHighlightPolicy implements HighlightPolicy {

    @Override
    public HighlightState highlight(Context ctx) {
        if (ctx == null || ctx.editedColor() == null || ctx.palette() == null) {
            return HighlightState.NONE;
        }
        List<AppColor> palette = ctx.palette();
        for (int i = 0; i < palette.size(); i++) {
            AppColor preset = palette.get(i);
            if (preset != null && preset.sameRgb(ctx.editedColor())) {
                return HighlightState.ofPalette(i);
            }
        }
        return HighlightState.NONE;
    }
}
