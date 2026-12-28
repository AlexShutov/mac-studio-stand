package ru.macstudio.colorpicker.presentation.controller;

/**
 * Чистая политика адаптивной раскладки главного окна (без Swing): ширины ячеек и таблиц,
 * режимы карточки «Цвет», фолбэк с плашкой кнопок, высоты состояний и границы окна.
 * Единственный источник констант раскладки для view.
 */
public final class ColorPickerLayoutState {
    public static final int CELL_INSET = 18;
    public static final int HALF_GAP = 14;
    public static final int VERTICAL_INSET = 18;
    public static final int TABLES_GAP = 4;
    public static final int TABLES_FULL_WIDTH = 792;
    public static final int TABLES_MIN_WIDTH = 330;
    public static final int VIEW_MIN_WIDTH = 490;
    public static final int VIEW_MIN_HEIGHT = 466;
    public static final int DOCKED_MIN_WIDTH = CELL_INSET + VIEW_MIN_WIDTH + HALF_GAP
            + TABLES_MIN_WIDTH + CELL_INSET;
    public static final int COMPACT_MIN_WIDTH = 366;
    public static final int COLOR_FULL_MIN = 792;
    public static final int COLOR_NO_DETAILS_MIN = 570;
    public static final int BUTTON_SIDE_INSET = 12;
    public static final int BUTTON_GAP = 8;
    public static final int BUTTON_VERTICAL_INSET = 8;
    public static final int BUTTON_BASE_WIDTH = 380;
    public static final int BUTTON_H_MIN = 24;
    public static final int BUTTON_H_MAX = 40;
    public static final int BUTTON_FONT_MIN = 9;
    public static final int BUTTON_FONT_MAX = 13;

    public enum Mode { FULL, NO_DETAILS, HEX_ONLY }

    private ColorPickerLayoutState() {
    }

    public record Widths(int leftCell, int rightCell, int tablesWidth, int viewWidth) {
    }

    public record ButtonMetrics(int count, int buttonWidth, int buttonHeight, int fontSize, int pagerHeight) {
        public static ButtonMetrics none() {
            return new ButtonMetrics(0, 0, 0, 0, 0);
        }
    }

    public record Input(boolean docked, int contentW, int contentH, int statusH, int headerH,
                        int colorH, int selectedH, int paletteH, int assignmentH,
                        boolean allowAssignment, boolean detailsRequested) {
    }

    public record Result(Widths widths, Mode mode, boolean fallback, boolean heightFallback,
                         boolean detailsOpen, boolean showColor, boolean showSelected, boolean showPalette,
                         boolean showAssignment, boolean showFallback, boolean showPaletteButton,
                         boolean showAssignmentButton, boolean showDetailsButton,
                         ButtonMetrics buttons, int visibleH, int fullH, int floorH,
                         int requiredContentH, int requiredFullContentH, int minContentH, int minContentW) {
    }

    /** Ширины ячеек левой/правой колонки и таблиц для фактической ширины контента. */
    public static Widths widths(boolean docked, int contentW) {
        if (!docked) {
            int w = Math.max(COMPACT_MIN_WIDTH, contentW);
            int tables = Math.max(TABLES_MIN_WIDTH, w - 2 * CELL_INSET);
            return new Widths(0, tables, tables, 0);
        }
        int w = Math.max(DOCKED_MIN_WIDTH, contentW);
        int tablesFullCell = TABLES_FULL_WIDTH + CELL_INSET;
        int viewCellMin = CELL_INSET + VIEW_MIN_WIDTH;
        int leftCell;
        int rightCell;
        if (w >= 2 * tablesFullCell + HALF_GAP) {
            leftCell = (w - HALF_GAP) / 2;
            rightCell = w - HALF_GAP - leftCell;
        } else if (w >= viewCellMin + HALF_GAP + tablesFullCell) {
            leftCell = w - HALF_GAP - tablesFullCell;
            rightCell = tablesFullCell;
        } else {
            leftCell = viewCellMin;
            rightCell = w - HALF_GAP - leftCell;
        }
        int tables = Math.max(TABLES_MIN_WIDTH, rightCell - CELL_INSET);
        int view = Math.max(VIEW_MIN_WIDTH, leftCell - CELL_INSET);
        return new Widths(leftCell, rightCell, tables, view);
    }

    /** Режим карточки «Цвет» по ширине таблиц. */
    public static Mode modeForTablesWidth(int tablesWidth) {
        if (tablesWidth >= COLOR_FULL_MIN) {
            return Mode.FULL;
        }
        if (tablesWidth >= COLOR_NO_DETAILS_MIN) {
            return Mode.NO_DETAILS;
        }
        return Mode.HEX_ONLY;
    }

    /** Полное решение раскладки по измеренным высотам карточек (без побочных эффектов Swing). */
    public static Result solve(Input in) {
        if (in == null) {
            throw new IllegalArgumentException("Вход раскладки не задан");
        }
        Widths widths = widths(in.docked(), in.contentW());
        int tablesWidth = widths.tablesWidth();
        Mode mode = modeForTablesWidth(tablesWidth);
        int cards = 3 + (in.allowAssignment() ? 1 : 0);
        int fullH = in.colorH() + in.selectedH() + in.paletteH()
                + (in.allowAssignment() ? in.assignmentH() : 0) + TABLES_GAP * (cards - 1);
        int availableH = (in.docked()
                ? in.contentH() - in.statusH()
                : in.contentH() - in.statusH() - in.headerH()) - VERTICAL_INSET;
        boolean heightFallback = availableH < fullH;
        boolean fallback = tablesWidth < TABLES_FULL_WIDTH || heightFallback;
        boolean detailsOpen = in.detailsRequested() && fallback && mode != Mode.FULL;

        ButtonMetrics buttons = fallback
                ? buttons(tablesWidth, in.allowAssignment(), mode != Mode.FULL)
                : ButtonMetrics.none();
        int pagerH = fallback ? buttons.pagerHeight() : 0;

        int visibleH;
        if (!fallback) {
            visibleH = fullH;
        } else if (detailsOpen) {
            visibleH = pagerH;
        } else {
            visibleH = in.colorH() + in.selectedH() + pagerH + 8;
        }

        int floorH;
        if (mode == Mode.FULL) {
            int floorPagerH = buttons(tablesWidth, in.allowAssignment(), false).pagerHeight();
            floorH = in.colorH() + in.selectedH() + floorPagerH + 8;
        } else if (detailsOpen) {
            floorH = pagerH;
        } else {
            floorH = in.colorH() + in.selectedH() + pagerH + 8;
        }

        int requiredContentH = in.docked()
                ? in.statusH() + VERTICAL_INSET + Math.max(visibleH, in.headerH() + VIEW_MIN_HEIGHT)
                : in.headerH() + VERTICAL_INSET + visibleH + in.statusH();
        int requiredFullContentH = in.docked()
                ? in.statusH() + VERTICAL_INSET + Math.max(fullH, in.headerH() + VIEW_MIN_HEIGHT)
                : in.headerH() + VERTICAL_INSET + fullH + in.statusH();
        int minContentH = in.docked()
                ? in.statusH() + VERTICAL_INSET + Math.max(floorH, in.headerH() + VIEW_MIN_HEIGHT)
                : in.headerH() + VERTICAL_INSET + floorH + in.statusH();
        int minContentW = in.docked() ? DOCKED_MIN_WIDTH : COMPACT_MIN_WIDTH;

        boolean showColor = !detailsOpen;
        boolean showSelected = !detailsOpen;
        boolean showPalette = !fallback;
        boolean showAssignment = in.allowAssignment() && !fallback;
        boolean showFallback = fallback;
        boolean paletteButton = fallback;
        boolean assignmentButton = fallback && in.allowAssignment();
        boolean detailsButton = fallback && mode != Mode.FULL;
        return new Result(widths, mode, fallback, heightFallback, detailsOpen,
                showColor, showSelected, showPalette, showAssignment, showFallback,
                paletteButton, assignmentButton, detailsButton, buttons,
                visibleH, fullH, floorH, requiredContentH, requiredFullContentH, minContentH, minContentW);
    }

    /** Метрики кнопок плашки: равная ширина в ряд, масштаб высоты и шрифта от базовых 380×40/13. */
    public static ButtonMetrics buttons(int tablesWidth, boolean allowAssignment, boolean detailsButton) {
        int n = 1 + (allowAssignment ? 1 : 0) + (detailsButton ? 1 : 0);
        if (n <= 0) {
            return ButtonMetrics.none();
        }
        int rawW = tablesWidth - 2 * BUTTON_SIDE_INSET - BUTTON_GAP * (n - 1);
        int buttonW = Math.max(0, rawW / n);
        double scale = Math.min(1.0, buttonW / (double) BUTTON_BASE_WIDTH);
        int buttonH = clamp((int) Math.round(BUTTON_H_MAX * scale), BUTTON_H_MIN, BUTTON_H_MAX);
        int font = clamp((int) Math.round(BUTTON_FONT_MAX * scale), BUTTON_FONT_MIN, BUTTON_FONT_MAX);
        int pagerH = 2 * BUTTON_VERTICAL_INSET + buttonH;
        return new ButtonMetrics(n, buttonW, buttonH, font, pagerH);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
