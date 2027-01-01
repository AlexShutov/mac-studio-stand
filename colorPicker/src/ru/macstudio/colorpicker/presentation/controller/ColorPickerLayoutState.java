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
    /** Уплотнённый зазор между карточками правой колонки в режиме «все контролы на экране». */
    public static final int TABLES_COMPACT_GAP = 2;
    public static final int TABLES_FULL_WIDTH = 792;
    public static final int TABLES_MIN_WIDTH = 330;
    /**
     * Опорная ширина карточки «Назначение цветов» на стартовом экране 1512 px с перегородкой 601:
     * таблицы получают 879 px. При сужении карточки сначала сжимается пустое поле подписей углов,
     * и только после его исчерпания уменьшаются плитки окон и шаги их сетки.
     */
    public static final int ASSIGNMENT_HORIZONTAL_FULL_WIDTH = 879;
    public static final int VIEW_MIN_WIDTH = 490;
    public static final int VIEW_MIN_HEIGHT = 466;
    /** Полная ячейка колонки: полная ширина таблиц (или вьюшки) + боковое поле 18. */
    public static final int LEFT_FULL_CELL_WIDTH = TABLES_FULL_WIDTH + CELL_INSET;
    /** Минимальная ячейка правой колонки: минимальные таблицы 330 + боковое поле 18. */
    public static final int RIGHT_MIN_CELL_WIDTH = TABLES_MIN_WIDTH + CELL_INSET;
    /** Минимальная ячейка левой колонки: минимальная вьюшка 490 + боковое поле 18. */
    public static final int VIEW_MIN_CELL_WIDTH = VIEW_MIN_WIDTH + CELL_INSET;
    /** Полная контентная ширина пристыкованного окна: две полные ячейки через зазор 14. */
    public static final int DOCKED_FULL_WIDTH = 2 * LEFT_FULL_CELL_WIDTH + HALF_GAP;
    /** Ниже этой ширины правая колонка уже на минимуме и начинает сжиматься левая/вьюшка. */
    public static final int DOCKED_RIGHT_ABSORB_MIN_WIDTH = LEFT_FULL_CELL_WIDTH + HALF_GAP + RIGHT_MIN_CELL_WIDTH;
    public static final int DOCKED_MIN_WIDTH = CELL_INSET + VIEW_MIN_WIDTH + HALF_GAP
            + TABLES_MIN_WIDTH + CELL_INSET;
    /**
     * Стартовая ширина левой ячейки (позиция перегородки) по умолчанию: на экране 1512 px
     * таблицы получают 879 px (полные контролы 792 без деградации), а 3D-вьюшка остаётся
     * крупной (583 px). Совпадает с положением перегородки из эталонного скриншота.
     */
    public static final int DEFAULT_DIVIDER_LEFT_CELL_WIDTH = 601;
    /**
     * Минимальная контентная ширина, при которой ещё можно показать полные таблицы 792
     * и минимальную вьюшку 490 одновременно (ячейки 810 + 508 и зазор 14).
     */
    public static final int FULL_CONTROLS_MIN_WIDTH = LEFT_FULL_CELL_WIDTH + HALF_GAP + VIEW_MIN_CELL_WIDTH;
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
    /**
     * Минимальная читаемая ширина кнопки в ряду: самая длинная подпись «Назначение цветов»
     * в минимальном читаемом шрифте 11 px (108 px по метрикам Segoe UI Bold) + поля текста 2×4 px.
     * Если ряд не вмещает такую ширину — плашка перестраивается в столбец на всю ширину таблиц.
     */
    public static final int BUTTON_READABLE_MIN_WIDTH = 116;
    /** Полная высота шапки (FULL); в NO_SUBTITLE высота динамическая по контенту, в COLLAPSED — 0. */
    public static final int HEADER_FULL_HEIGHT = 78;
    /** Пороги горизонтальной деградации шапки: подзаголовок скрывается ниже 720 px. */
    public static final int HEADER_SUBTITLE_MIN_WIDTH = 720;
    /** Заголовок сокращается до «MAC STUDIO» ниже 450 px. */
    public static final int HEADER_FULL_TITLE_MIN_WIDTH = 450;
    /** Заголовок скрывается полностью (остаётся знак) ниже 260 px. */
    public static final int HEADER_TITLE_MIN_WIDTH = 260;
    /** Ниже этой ширины заголовок списка и «Очистить список» переходят в две строки. */
    public static final int SELECTED_HEADER_TWO_ROWS_BELOW = 430;

    public enum Mode { FULL, NO_DETAILS, HEX_ONLY }

    private ColorPickerLayoutState() {
    }

    public record Widths(int leftCell, int rightCell, int tablesWidth, int viewWidth) {
    }

    /** Стартовый экранный план: помещаются ли все контролы при уплотнённых отступах и какой размер контента взять. */
    public record ScreenFit(boolean active, int contentW, int contentH) {
    }

    public record ButtonMetrics(int count, int buttonWidth, int buttonHeight, int fontSize, int pagerHeight,
                                boolean vertical) {
        public static ButtonMetrics none() {
            return new ButtonMetrics(0, 0, 0, 0, 0, false);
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
                         int requiredContentH, int requiredFullContentH, int minContentH, int minContentW,
                         boolean widthFallback, int heightShortage) {
    }

    /**
     * Ширины ячеек левой/правой колонки и таблиц для фактической ширины контента.
     * Пристыкованный режим сжимает сначала правую колонку (карточки превращаются в кнопки):
     * при 1172 ≤ W < 1634 левая ячейка/вьюшка держат полную ширину 810/792, правая ячейка
     * уменьшается 810→348, таблицы 792→330; только ниже 1172 правая зафиксирована на минимуме
     * 348 (таблицы 330), а левая ячейка/вьюшка сжимаются 810→508 / 792→490. Рост W ≥ 1634
     * делит ширину поровну (обе колонки растут вместе); ниже 870 прижимается к минимуму.
     */
    public static Widths widths(boolean docked, int contentW) {
        if (!docked) {
            int w = Math.max(COMPACT_MIN_WIDTH, contentW);
            int tables = Math.max(TABLES_MIN_WIDTH, w - 2 * CELL_INSET);
            return new Widths(0, tables, tables, 0);
        }
        int w = Math.max(DOCKED_MIN_WIDTH, contentW);
        int leftCell;
        int rightCell;
        if (w >= DOCKED_FULL_WIDTH) {
            leftCell = (w - HALF_GAP) / 2;
            rightCell = w - HALF_GAP - leftCell;
        } else if (w >= DOCKED_RIGHT_ABSORB_MIN_WIDTH) {
            leftCell = LEFT_FULL_CELL_WIDTH;
            rightCell = w - HALF_GAP - leftCell;
        } else {
            rightCell = RIGHT_MIN_CELL_WIDTH;
            leftCell = w - HALF_GAP - rightCell;
        }
        int tables = Math.max(TABLES_MIN_WIDTH, rightCell - CELL_INSET);
        int view = Math.max(VIEW_MIN_WIDTH, leftCell - CELL_INSET);
        return new Widths(leftCell, rightCell, tables, view);
    }

    /**
     * Ширины при явной перегородке между секциями: левая ячейка в пределах
     * [минимальная вьюшка 490 + поле 18; ширина контента − зазор 14 − минимальная правая ячейка 348],
     * правая получает остаток; таблицы и вьюшка считаются из ячеек как в {@link #widths}.
     */
    public static Widths splitWidths(int contentW, int leftCell) {
        int w = Math.max(DOCKED_MIN_WIDTH, contentW);
        int maxLeft = w - HALF_GAP - RIGHT_MIN_CELL_WIDTH;
        int cell = clamp(leftCell, VIEW_MIN_CELL_WIDTH, maxLeft);
        int rightCell = w - HALF_GAP - cell;
        int tables = Math.max(TABLES_MIN_WIDTH, rightCell - CELL_INSET);
        int view = Math.max(VIEW_MIN_WIDTH, cell - CELL_INSET);
        return new Widths(cell, rightCell, tables, view);
    }

    /** Стартовая ширина левой ячейки для экранного режима: фиксированная перегородка 601 в допустимых границах. */
    public static int screenFitSplitLeftCell(int contentW) {
        int w = Math.max(DOCKED_MIN_WIDTH, contentW);
        return clamp(DEFAULT_DIVIDER_LEFT_CELL_WIDTH, VIEW_MIN_CELL_WIDTH, w - HALF_GAP - RIGHT_MIN_CELL_WIDTH);
    }

    /** Горизонтальная ступень карточки выбранных цветов (пока только узкий двухстрочный заголовок). */
    public static int selectedHorizontalLevel(int tablesWidth) {
        return tablesWidth < SELECTED_HEADER_TWO_ROWS_BELOW ? 1 : 0;
    }

    /**
     * Горизонтальная ступень карточки назначения: ниже полной ширины таблиц 792 карточка
     * остаётся видимой и сжимается по горизонтали (плитки до квадратов 20 px, надписи скрыты,
     * шаги сетки 6→2), для этого скрываются пилюля цикла и подзаголовок заголовка.
     */
    public static int assignmentHorizontalLevel(int tablesWidth) {
        return tablesWidth < TABLES_FULL_WIDTH ? 2 : 0;
    }

    /**
     * Стартовый экранный план для пристыкованного окна: если естественный контент не помещается
     * в рабочую область, но экран вмещает полные таблицы и минимальную вьюшку при уплотнённых
     * отступах ({@code compactContentH}) и достаточно широк (не меньше {@link #FULL_CONTROLS_MIN_WIDTH}),
     * окно стартует вписанным в экран с приоритетом полных контролов справа и уменьшенной вьюшкой слева.
     * Очень маленькие экраны (800×600, 1200×800 и т. п.) не активируют режим и деградируют как раньше.
     */
    public static ScreenFit screenFit(boolean docked, int usableWidth, int usableHeight,
                                      int decorationWidth, int decorationHeight,
                                      int naturalContentW, int naturalContentH, int compactContentH) {
        if (!docked) {
            return new ScreenFit(false, Math.max(1, naturalContentW), Math.max(1, naturalContentH));
        }
        int maxContentW = Math.max(0, usableWidth - Math.max(0, decorationWidth));
        int maxContentH = Math.max(0, usableHeight - Math.max(0, decorationHeight));
        if (maxContentW >= naturalContentW && maxContentH >= naturalContentH) {
            return new ScreenFit(false, Math.max(1, naturalContentW), Math.max(1, naturalContentH));
        }
        if (maxContentW < FULL_CONTROLS_MIN_WIDTH || compactContentH <= 0 || maxContentH < compactContentH) {
            return new ScreenFit(false, Math.max(1, naturalContentW), Math.max(1, naturalContentH));
        }
        return new ScreenFit(true, Math.min(naturalContentW, maxContentW), compactContentH);
    }

    /** Горизонтальная ступень деградации шапки по ширине: 0 полная, 1 без подзаголовка, 2 короткий заголовок, 3 только знак. */
    public static int headerHorizontalLevel(int width) {
        if (width <= 0) {
            return 0;
        }
        if (width >= HEADER_SUBTITLE_MIN_WIDTH) {
            return 0;
        }
        if (width >= HEADER_FULL_TITLE_MIN_WIDTH) {
            return 1;
        }
        if (width >= HEADER_TITLE_MIN_WIDTH) {
            return 2;
        }
        return 3;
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
        return solve(in, null);
    }

    /**
     * То же решение при явной перегородке: {@code leftCell} задаёт ширину левой ячейки (для docked),
     * null — автоматическая политика {@link #widths}.
     */
    public static Result solve(Input in, Integer leftCell) {
        if (in == null) {
            throw new IllegalArgumentException("Вход раскладки не задан");
        }
        Widths widths = in.docked() && leftCell != null
                ? splitWidths(in.contentW(), leftCell)
                : widths(in.docked(), in.contentW());
        int tablesWidth = widths.tablesWidth();
        Mode mode = modeForTablesWidth(tablesWidth);
        // Эффективная высота шапки по её вертикальному состоянию: FULL 78, NO_SUBTITLE динамическая, COLLAPSED 0.
        int headerH = Math.max(0, Math.min(HEADER_FULL_HEIGHT, in.headerH()));
        int gap = TABLES_GAP;
        boolean allowAssignment = in.allowAssignment();
        int cards = 3 + (allowAssignment ? 1 : 0);
        int fullH = in.colorH() + in.selectedH() + in.paletteH()
                + (allowAssignment ? in.assignmentH() : 0) + gap * (cards - 1);
        int availableH = (in.docked()
                ? in.contentH() - in.statusH()
                : in.contentH() - in.statusH() - headerH) - VERTICAL_INSET;
        boolean widthFallback = tablesWidth < TABLES_FULL_WIDTH;
        boolean heightFallback = availableH < fullH;
        boolean fallback = widthFallback || heightFallback;

        // Поэтапная вертикальная деградация: сначала палитра сворачивается в одну кнопку,
        // затем (если места всё ещё мало) сжимается карточка выбранных цветов, и только после
        // исчерпания её шагов сворачивается назначение цветов окнам.
        boolean assignmentCollapsed = false;
        if (allowAssignment) {
            if (widthFallback) {
                ButtonMetrics inlineButtons = buttons(tablesWidth, true, false, mode != Mode.FULL);
                int inlineNeed = in.colorH() + in.selectedH() + in.assignmentH()
                        + inlineButtons.pagerHeight() + 3 * gap;
                assignmentCollapsed = availableH < inlineNeed;
            } else if (heightFallback) {
                ButtonMetrics paletteOnly = buttons(tablesWidth, true, false, false);
                int stage1Children = 4;
                int stage1Need = in.colorH() + in.selectedH() + in.assignmentH()
                        + paletteOnly.pagerHeight() + gap * (stage1Children - 1);
                assignmentCollapsed = availableH < stage1Need;
            }
        }

        boolean detailsOpen = in.detailsRequested() && fallback && mode != Mode.FULL;
        ButtonMetrics buttons;
        if (widthFallback) {
            buttons = buttons(tablesWidth, true, allowAssignment && (detailsOpen || assignmentCollapsed),
                    mode != Mode.FULL);
        } else if (heightFallback) {
            buttons = buttons(tablesWidth, true, allowAssignment && assignmentCollapsed, false);
        } else {
            buttons = ButtonMetrics.none();
        }
        int pagerH = fallback ? buttons.pagerHeight() : 0;

        int visibleH;
        if (!fallback) {
            visibleH = fullH;
        } else if (detailsOpen) {
            visibleH = pagerH;
        } else if (widthFallback) {
            if (allowAssignment && !assignmentCollapsed) {
                ButtonMetrics inlineButtons = buttons(tablesWidth, true, false, mode != Mode.FULL);
                visibleH = in.colorH() + in.selectedH() + in.assignmentH()
                        + inlineButtons.pagerHeight() + 3 * gap;
            } else {
                visibleH = in.colorH() + in.selectedH() + pagerH + 2 * gap;
            }
        } else if (allowAssignment && !assignmentCollapsed) {
            int paletteOnlyPager = buttons(tablesWidth, true, false, false).pagerHeight();
            visibleH = in.colorH() + in.selectedH() + in.assignmentH() + paletteOnlyPager + 3 * gap;
        } else {
            visibleH = in.colorH() + in.selectedH() + pagerH + 2 * gap;
        }

        int floorH;
        if (mode == Mode.FULL) {
            int floorPagerH = buttons(tablesWidth, true, allowAssignment, false).pagerHeight();
            floorH = in.colorH() + in.selectedH() + floorPagerH + 2 * gap;
        } else if (detailsOpen) {
            floorH = pagerH;
        } else {
            int floorPagerH = buttons(tablesWidth, true, allowAssignment, true).pagerHeight();
            floorH = in.colorH() + in.selectedH() + floorPagerH + 2 * gap;
        }

        int requiredContentH = in.docked()
                ? in.statusH() + VERTICAL_INSET + Math.max(visibleH, headerH + VIEW_MIN_HEIGHT)
                : headerH + VERTICAL_INSET + visibleH + in.statusH();
        int requiredFullContentH = in.docked()
                ? in.statusH() + VERTICAL_INSET + Math.max(fullH, headerH + VIEW_MIN_HEIGHT)
                : headerH + VERTICAL_INSET + fullH + in.statusH();
        int minContentH = in.docked()
                ? in.statusH() + VERTICAL_INSET + Math.max(floorH, headerH + VIEW_MIN_HEIGHT)
                : headerH + VERTICAL_INSET + floorH + in.statusH();
        int minContentW = in.docked() ? DOCKED_MIN_WIDTH : COMPACT_MIN_WIDTH;

        boolean showColor = !detailsOpen;
        boolean showSelected = !detailsOpen;
        boolean showPalette = !fallback;
        boolean showAssignment = allowAssignment && !detailsOpen && !assignmentCollapsed;
        boolean showFallback = fallback;
        boolean paletteButton = fallback;
        boolean assignmentButton = fallback && allowAssignment
                && (detailsOpen || assignmentCollapsed);
        boolean detailsButton = fallback && mode != Mode.FULL;
        int heightShortage = Math.max(0, visibleH - availableH);
        return new Result(widths, mode, fallback, heightFallback, detailsOpen,
                showColor, showSelected, showPalette, showAssignment, showFallback,
                paletteButton, assignmentButton, detailsButton, buttons,
                visibleH, fullH, floorH, requiredContentH, requiredFullContentH, minContentH, minContentW,
                widthFallback, heightShortage);
    }

    /**
     * Метрики кнопок плашки: ряд равных кнопок с масштабом от базовых 380×40/13, пока ширина
     * кнопки не ниже {@link #BUTTON_READABLE_MIN_WIDTH}; иначе вертикальный столбец кнопок на всю
     * ширину таблиц (одинаковая высота, шрифт и зазоры между кнопками в высоте плашки).
     */
    public static ButtonMetrics buttons(int tablesWidth, boolean allowAssignment, boolean detailsButton) {
        return buttons(tablesWidth, true, allowAssignment, detailsButton);
    }

    /**
     * Метрики кнопок плашки для явного подмножества кнопок: палитра (кнопка всегда при
     * сворачивании), назначение (если включено и свёрнуто) и детали (при режиме карточки не FULL).
     */
    public static ButtonMetrics buttons(int tablesWidth, boolean paletteButton, boolean assignmentButton,
                                        boolean detailsButton) {
        int n = (paletteButton ? 1 : 0) + (assignmentButton ? 1 : 0) + (detailsButton ? 1 : 0);
        if (n <= 0) {
            return ButtonMetrics.none();
        }
        int innerW = Math.max(0, tablesWidth - 2 * BUTTON_SIDE_INSET);
        int rowButtonW = Math.max(0, (innerW - BUTTON_GAP * (n - 1)) / n);
        boolean vertical = rowButtonW < BUTTON_READABLE_MIN_WIDTH;
        int buttonW = vertical ? innerW : rowButtonW;
        double scale = Math.min(1.0, buttonW / (double) BUTTON_BASE_WIDTH);
        int buttonH = clamp((int) Math.round(BUTTON_H_MAX * scale), BUTTON_H_MIN, BUTTON_H_MAX);
        int font = clamp((int) Math.round(BUTTON_FONT_MAX * scale), BUTTON_FONT_MIN, BUTTON_FONT_MAX);
        int pagerH = vertical
                ? 2 * BUTTON_VERTICAL_INSET + n * buttonH + BUTTON_GAP * (n - 1)
                : 2 * BUTTON_VERTICAL_INSET + buttonH;
        return new ButtonMetrics(n, buttonW, buttonH, font, pagerH, vertical);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
