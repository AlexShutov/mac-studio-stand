package ru.macstudio.colorpicker.presentation.view;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.view.component.Compressible;

/**
 * Оркестратор правой колонки таблиц: синхронизирует горизонтальные ступени карточек по протоколу
 * {@link Compressible} (режим «Цвет», заголовок списка), измеряет высоты через общий протокол,
 * решает политику {@link ColorPickerLayoutState} и применяет видимость карточек, детали и метрики
 * плашки фолбэка. Окно получает только результат для оконных колбэков и запроса минимума.
 */
public final class ColorTablesOrchestrator {

    private final ColorTablesPanel panel;
    private final ColorPickerCard color;
    private final SelectedColorsCard selected;
    private final PaletteCard palette;
    private final AssignmentCard assignment;
    private final FallbackButtonsPanel fallback;

    public ColorTablesOrchestrator(ColorTablesPanel panel, ColorPickerCard color,
                                   SelectedColorsCard selected, PaletteCard palette,
                                   AssignmentCard assignment, FallbackButtonsPanel fallback) {
        this.panel = panel;
        this.color = color;
        this.selected = selected;
        this.palette = palette;
        this.assignment = assignment;
        this.fallback = fallback;
    }

    /** Высоты карточек по протоколу Compressible при заданной ширине таблиц (без смены видимости). */
    public int[] measureHeights(int tablesWidth) {
        return panel.measureHeights(tablesWidth);
    }

    /** Высота колонки таблиц (карточки + зазоры 4 px) при заданной ширине. */
    public int tablesHeightForWidth(int tablesWidth) {
        int[] heights = measureHeights(Math.max(1, tablesWidth));
        int height = 0;
        for (int h : heights) {
            height += h;
        }
        height += ColorPickerLayoutState.TABLES_GAP * Math.max(0, heights.length - 1);
        return height;
    }

    /**
     * Решение политики и применение раскладки к карточкам: горизонтальные режимы/ступени по
     * ширине таблиц, замер высот, видимость, детали и метрики кнопок фолбэка.
     */
    public ColorPickerLayoutState.Result apply(boolean docked, int contentW, int contentH,
                                               int statusH, int headerH, boolean detailsRequested) {
        ColorPickerLayoutState.Widths widths = ColorPickerLayoutState.widths(docked, Math.max(1, contentW));
        int tablesWidth = widths.tablesWidth();
        ColorPickerLayoutState.Mode mode = ColorPickerLayoutState.modeForTablesWidth(tablesWidth);
        syncHorizontal(color, modeLevel(mode));
        syncHorizontal(selected, tablesWidth < ColorPickerLayoutState.SELECTED_HEADER_TWO_ROWS_BELOW ? 1 : 0);
        int[] heights = measureHeights(tablesWidth);
        int colorH = heights.length > 0 ? heights[0] : 0;
        int selectedH = heights.length > 1 ? heights[1] : 0;
        int paletteH = heights.length > 2 ? heights[2] : 0;
        int assignmentH = heights.length > 3 ? heights[3] : 0;
        boolean allowAssignment = assignment != null;
        ColorPickerLayoutState.Input input = new ColorPickerLayoutState.Input(docked,
                Math.max(1, contentW), Math.max(1, contentH), statusH, headerH,
                colorH, selectedH, paletteH, assignmentH, allowAssignment, detailsRequested);
        ColorPickerLayoutState.Result result = ColorPickerLayoutState.solve(input);
        color.setVisible(result.showColor());
        selected.setVisible(result.showSelected());
        palette.setVisible(result.showPalette());
        if (assignment != null) {
            assignment.setVisible(result.showAssignment());
        }
        fallback.setVisible(result.showFallback());
        fallback.setShowDetails(result.showDetailsButton());
        fallback.applyMetrics(result.showFallback() ? result.buttons()
                : ColorPickerLayoutState.ButtonMetrics.none());
        return result;
    }

    private static int modeLevel(ColorPickerLayoutState.Mode mode) {
        if (mode == ColorPickerLayoutState.Mode.FULL) {
            return 0;
        }
        return mode == ColorPickerLayoutState.Mode.NO_DETAILS ? 1 : 2;
    }

    private static void syncHorizontal(Compressible compressible, int targetLevel) {
        int level = compressible.degradedLevel(Compressible.Axis.HORIZONTAL);
        while (level < targetLevel) {
            int released = compressible.applyNextStep(Compressible.Axis.HORIZONTAL);
            if (released <= 0) {
                break;
            }
            level++;
        }
        while (level > targetLevel) {
            int occupied = compressible.restoreStep(Compressible.Axis.HORIZONTAL);
            if (occupied <= 0) {
                break;
            }
            level--;
        }
    }
}
