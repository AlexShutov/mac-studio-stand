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
    private boolean compactSpacing;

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

    /**
     * Уплотнение вертикальных отступов карточек и зазора колонки без скрытия контролов:
     * стартовый режим «все контролы на экране» при небольшой высоте монитора.
     */
    public void setCompactSpacing(boolean compact) {
        if (compact == compactSpacing) {
            return;
        }
        compactSpacing = compact;
        color.setCompactSpacing(compact);
        selected.setCompactSpacing(compact);
        palette.setCompactSpacing(compact);
        if (assignment != null) {
            assignment.setCompactSpacing(compact);
        }
        panel.setVerticalGap(compact ? ColorPickerLayoutState.TABLES_COMPACT_GAP
                : ColorPickerLayoutState.TABLES_GAP);
    }

    /** Признак уплотнённых отступов правой колонки. */
    public boolean isCompactSpacing() {
        return compactSpacing;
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
        return apply(docked, contentW, contentH, statusH, headerH, detailsRequested, null);
    }

    /**
     * Применение раскладки с явной перегородкой: {@code leftCellWidth} задаёт ширину левой ячейки
     * (null — автоматическая политика ширины {@link ColorPickerLayoutState#widths}).
     */
    public ColorPickerLayoutState.Result apply(boolean docked, int contentW, int contentH,
                                               int statusH, int headerH, boolean detailsRequested,
                                               Integer leftCellWidth) {
        Integer splitLeft = docked ? leftCellWidth : null;
        ColorPickerLayoutState.Widths widths = splitLeft != null
                ? ColorPickerLayoutState.splitWidths(Math.max(1, contentW), splitLeft)
                : ColorPickerLayoutState.widths(docked, Math.max(1, contentW));
        int tablesWidth = widths.tablesWidth();
        ColorPickerLayoutState.Mode mode = ColorPickerLayoutState.modeForTablesWidth(tablesWidth);
        syncHorizontal(color, modeLevel(mode));
        syncHorizontal(selected, ColorPickerLayoutState.selectedHorizontalLevel(tablesWidth));
        boolean allowAssignment = assignment != null;
        if (assignment != null) {
            syncHorizontal(assignment, ColorPickerLayoutState.assignmentHorizontalLevel(tablesWidth));
        }
        // Поэтапная вертикальная деградация: полный сброс шагов выбранных цветов и назначения,
        // затем политика решает видимость; при нехватке высоты сначала сжимается карточка
        // выбранных цветов (зазор → масштаб плиток → скрытие заголовка), затем назначение
        // (подзаголовок → заголовок → надписи плиток → квадраты 44→22 → отступы) и только
        // после исчерпания всех шагов назначение сворачивается в кнопку.
        selected.reset(Compressible.Axis.VERTICAL);
        if (assignment != null) {
            assignment.reset(Compressible.Axis.VERTICAL);
        }
        ColorPickerLayoutState.Result result = solveLayout(docked, contentW, contentH, statusH, headerH,
                detailsRequested, splitLeft, tablesWidth, allowAssignment);
        int guard = 0;
        while (guard++ < 32) {
            boolean needMoreCapacity;
            if (result.widthFallback()) {
                needMoreCapacity = result.heightShortage() > 0
                        || (allowAssignment && !result.showAssignment() && !result.detailsOpen());
            } else if (result.heightFallback()) {
                needMoreCapacity = (allowAssignment && !result.showAssignment())
                        || result.heightShortage() > 0;
            } else {
                needMoreCapacity = false;
            }
            if (!needMoreCapacity) {
                break;
            }
            boolean applied = false;
            if (selected.nextStepRelease(Compressible.Axis.VERTICAL) > 0
                    && selected.applyNextStep(Compressible.Axis.VERTICAL) > 0) {
                applied = true;
            } else if (assignment != null && assignment.nextStepRelease(Compressible.Axis.VERTICAL) > 0
                    && assignment.applyNextStep(Compressible.Axis.VERTICAL) > 0) {
                applied = true;
            }
            if (!applied) {
                break;
            }
            result = solveLayout(docked, contentW, contentH, statusH, headerH,
                    detailsRequested, splitLeft, tablesWidth, allowAssignment);
        }
        color.setVisible(result.showColor());
        selected.setVisible(result.showSelected());
        palette.setVisible(result.showPalette());
        if (assignment != null) {
            assignment.setVisible(result.showAssignment());
        }
        fallback.setVisible(result.showFallback());
        fallback.setShowPaletteButton(result.showPaletteButton());
        fallback.setShowAssignmentButton(result.showAssignmentButton());
        fallback.setShowDetails(result.showDetailsButton());
        fallback.applyMetrics(result.showFallback() ? result.buttons()
                : ColorPickerLayoutState.ButtonMetrics.none());
        return result;
    }

    private ColorPickerLayoutState.Result solveLayout(boolean docked, int contentW, int contentH,
                                                     int statusH, int headerH, boolean detailsRequested,
                                                     Integer splitLeft, int tablesWidth,
                                                     boolean allowAssignment) {
        int[] heights = measureHeights(tablesWidth);
        int colorH = heights.length > 0 ? heights[0] : 0;
        int selectedH = heights.length > 1 ? heights[1] : 0;
        int paletteH = heights.length > 2 ? heights[2] : 0;
        int assignmentH = heights.length > 3 ? heights[3] : 0;
        ColorPickerLayoutState.Input input = new ColorPickerLayoutState.Input(docked,
                Math.max(1, contentW), Math.max(1, contentH), statusH, headerH,
                colorH, selectedH, paletteH, assignmentH, allowAssignment, detailsRequested);
        return ColorPickerLayoutState.solve(input, splitLeft);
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
