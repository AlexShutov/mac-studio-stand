package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Rectangle;

import javax.swing.BorderFactory;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.controller.WindowBoundsController;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.AdaptiveColumnPanel;
import ru.macstudio.colorpicker.presentation.view.component.SplitDivider;

/**
 * Оркестратор раскладки главного окна: владеет панелями дерева (центр, левая/компактная колонки,
 * панель визуализации, панель таблиц, шапка), строит пристыкованное/компактное дерево через
 * оркестраторы колонок, применяет политику правой колонки, закрывает недоступные окна карточек,
 * обновляет активность кнопок плашки, запрашивает минимум окна у оболочки и переключает режим
 * стыковки через план границ {@link WindowBoundsHost}. Окно только пересылает оконные колбэки.
 */
public final class WindowLayoutOrchestrator {

    /** Применение минимального размера окна (окно/нативная подписка/корневая панель). */
    @FunctionalInterface
    public interface MinimumWindowSize {
        void apply(int width, int height);
    }

    private final WindowShell window;
    private final JPanel rootPanel;
    private final StatusBarPanel statusBar;
    private final StandDockHost standDockHost;
    private final ColorTablesHost tablesHost;
    private final CardWindowsHost cardWindowsHost;
    private final WindowBoundsHost boundsHost;
    private final MinimumWindowSize minimumSizer;
    private final HeaderPanel headerPanel;
    private final JPanel centerPanel;
    private final AdaptiveColumnPanel leftColumn;
    private final AdaptiveColumnPanel compactColumn;
    private final JPanel standPane;
    private final JPanel tablesPane;
    private final SplitDivider splitDivider;
    private boolean detailsRequested;
    private boolean adjustingLayout;
    private boolean switchingLayout;
    private boolean startupPhase = true;
    private ColorPickerLayoutState.Result lastLayout;
    private int decorationWidth;
    private int decorationHeight;
    private int lastFrameWidth;
    private int lastFrameHeight;
    private int dockedContentWidth;
    private int dockedContentHeight;
    private int compactContentWidth;
    private int compactContentHeight;
    private int dividerLeftCellWidth = -1;
    private boolean screenFitActive;

    public WindowLayoutOrchestrator(WindowShell window, JPanel rootPanel, StatusBarPanel statusBar,
                                    StandDockHost standDockHost, ColorTablesHost tablesHost,
                                    CardWindowsHost cardWindowsHost, WindowBoundsHost boundsHost,
                                    MinimumWindowSize minimumSizer) {
        if (window == null || rootPanel == null || tablesHost == null) {
            throw new IllegalArgumentException("Окно, корень и таблицы не заданы");
        }
        this.window = window;
        this.rootPanel = rootPanel;
        this.statusBar = statusBar;
        this.standDockHost = standDockHost;
        this.tablesHost = tablesHost;
        this.cardWindowsHost = cardWindowsHost;
        this.boundsHost = boundsHost;
        this.minimumSizer = minimumSizer;
        headerPanel = new HeaderPanel(this::headerFillWidth);
        centerPanel = new JPanel();
        centerPanel.setBackground(UiTheme.bgDeep());
        centerPanel.setBorder(BorderFactory.createEmptyBorder());
        leftColumn = new AdaptiveColumnPanel();
        leftColumn.setBackground(UiTheme.bgDeep());
        compactColumn = new AdaptiveColumnPanel();
        compactColumn.setBackground(UiTheme.bgDeep());
        standPane = new JPanel(new BorderLayout());
        standPane.setBackground(UiTheme.bgDeep());
        tablesPane = new JPanel(new BorderLayout());
        tablesPane.setBackground(UiTheme.bgDeep());
        splitDivider = new SplitDivider(this::moveDividerTo, this::persistDivider);
        if (standDockHost != null) {
            standPane.add(standDockHost, BorderLayout.CENTER);
        }
        tablesPane.add(tablesHost.panel(), BorderLayout.CENTER);
        if (standDockHost == null || standDockHost.isDocked()) {
            buildDockedTree();
        } else {
            buildCompactTree();
        }
        if (standDockHost != null) {
            standDockHost.setOnDockChanged(this::onDockChanged);
        }
        if (cardWindowsHost != null) {
            cardWindowsHost.setOnDetailsOpenChanged(this::onDetailsWindowChanged);
            cardWindowsHost.setOnPaletteOpenChanged(open ->
                    onCardWindowChanged(FallbackButtonsPanel.Kind.PALETTE, open));
            cardWindowsHost.setOnAssignmentOpenChanged(open ->
                    onCardWindowChanged(FallbackButtonsPanel.Kind.ASSIGNMENT, open));
        }
    }

    public JPanel centerPanel() {
        return centerPanel;
    }

    public HeaderPanel headerPanel() {
        return headerPanel;
    }

    public void setDecorations(int width, int height) {
        decorationWidth = Math.max(0, width);
        decorationHeight = Math.max(0, height);
    }

    /** Полная высота пристыкованного контента: шапка слева над визуализацией, таблицы справа сверху. */
    public static int dockedContentHeight(int tablesHeight, int headerHeight, int standPreferredHeight,
                                          int statusHeight, int verticalInset) {
        return statusHeight + verticalInset + Math.max(tablesHeight, headerHeight + standPreferredHeight);
    }

    /**
     * Подготовка стартовых размеров контента и валидация корня перед планированием границ окна.
     * В пристыкованном режиме оценивает экранный план: при нехватке места на мониторе, но если экран
     * вмещает полные таблицы и минимальную вьюшку с уплотнёнными отступами, включает компактные
     * отступы и стартует вписанным в рабочую область с приоритетом полных контролов справа.
     */
    public void prepareStartupLayout() {
        prepareStartupLayout(null);
    }

    /**
     * То же с рабочей областью стартового экрана: только при переданной области оценивается экранный
     * план «все контролы на экране» (в приложении её передаёт окно через {@link WindowBoundsHost}).
     */
    public void prepareStartupLayout(Rectangle screenUsableArea) {
        screenFitActive = false;
        if (boundsHost != null) {
            dividerLeftCellWidth = boundsHost.savedDividerLeftCellWidth();
        }
        if (dividerLeftCellWidth <= 0) {
            dividerLeftCellWidth = ColorPickerLayoutState.DEFAULT_DIVIDER_LEFT_CELL_WIDTH;
        }
        computeContentSizes();
        boolean docked = standDockHost == null || standDockHost.isDocked();
        Rectangle usable = docked ? screenUsableArea : null;
        if (usable != null) {
            int naturalContentW = dockedContentWidth;
            int naturalContentH = dockedContentHeight;
            tablesHost.setCompactSpacing(true);
            computeContentSizes();
            int compactContentH = dockedContentHeight;
            ColorPickerLayoutState.ScreenFit fit = ColorPickerLayoutState.screenFit(true,
                    usable.width, usable.height, decorationWidth, decorationHeight,
                    naturalContentW, naturalContentH, compactContentH);
            if (fit.active()) {
                screenFitActive = true;
                dockedContentWidth = fit.contentW();
                dockedContentHeight = fit.contentH();
            } else {
                tablesHost.setCompactSpacing(false);
                computeContentSizes();
            }
        }
        rootPanel.setSize(dockedContentWidth, dockedContentHeight);
        rootPanel.validate();
    }

    /** Активен ли стартовый экранный режим «все контролы на экране» (полные таблицы + уменьшенная вьюшка). */
    public boolean screenFitActive() {
        return screenFitActive;
    }

    /** Текущая ручная позиция перегородки (ширина левой ячейки) или -1, если не задана. */
    public int dividerLeftCellWidth() {
        return dividerLeftCellWidth;
    }

    /** Компонент-перегородка между 3D и таблицами (для проверок раскладки). */
    public SplitDivider splitDivider() {
        return splitDivider;
    }

    /** Признак уплотнённых вертикальных отступов правой колонки. */
    public boolean isCompactSpacing() {
        return tablesHost.isCompactSpacing();
    }

    /**
     * Перетаскивание перегородки: прижимает ширину левой ячейки к допустимым границам
     * (вьюшка ≥490, таблицы ≥330), применяет раскладку и возвращает фактическую ширину левой ячейки.
     */
    public int moveDividerTo(int proposedLeftCell) {
        boolean docked = standDockHost == null || standDockHost.isDocked();
        if (!docked) {
            return proposedLeftCell;
        }
        int contentW = Math.max(1, window.getWidth() - decorationWidth);
        ColorPickerLayoutState.Widths widths = ColorPickerLayoutState.splitWidths(contentW, proposedLeftCell);
        dividerLeftCellWidth = widths.leftCell();
        updateResponsiveLayout(false);
        centerPanel.revalidate();
        centerPanel.repaint();
        return dividerLeftCellWidth;
    }

    private void persistDivider(int leftCell) {
        if (boundsHost != null) {
            boundsHost.saveDividerLeftCellWidth(leftCell);
        }
    }

    /** Завершение старта: первичное применение раскладки без роста окна и запоминание размера кадра. */
    public void finishStartup() {
        updateResponsiveLayout(false);
        startupPhase = false;
        lastFrameWidth = window.getWidth();
        lastFrameHeight = window.getHeight();
    }

    /** Разрешение отложенного сохранения границ: не во время старта/перестройки/применения раскладки. */
    public boolean canScheduleBoundsSave() {
        return !startupPhase && !switchingLayout && !adjustingLayout;
    }

    /**
     * Обработка изменения размера кадра: игнорирует неизменившийся логический размер,
     * применяет раскладку и перерисовывает шапку; true — размер действительно изменился.
     */
    public boolean onFrameSizeChanged(int width, int height) {
        if (width == lastFrameWidth && height == lastFrameHeight) {
            return false;
        }
        lastFrameWidth = width;
        lastFrameHeight = height;
        updateResponsiveLayout(false);
        headerPanel.repaint();
        return true;
    }

    /** Реакция на отрисовку нового снимка: рост контента в рабочем режиме или перерисовка на старте. */
    public void onContentRendered() {
        if (!startupPhase) {
            updateResponsiveLayout(true);
        } else {
            rootPanel.revalidate();
            rootPanel.repaint();
        }
    }

    /** Сброс фонов панелей окна на bgDeep при смене темы. */
    public void refreshThemeBackgrounds() {
        if (rootPanel != null) {
            rootPanel.setBackground(UiTheme.bgDeep());
        }
        centerPanel.setBackground(UiTheme.bgDeep());
        leftColumn.setBackground(UiTheme.bgDeep());
        compactColumn.setBackground(UiTheme.bgDeep());
        standPane.setBackground(UiTheme.bgDeep());
        tablesPane.setBackground(UiTheme.bgDeep());
        splitDivider.applyTheme();
    }

    /** Высота шапки в текущем вертикальном состоянии (для политики и тестов). */
    public int headerHeight() {
        return headerPanel == null ? 0 : headerPanel.getPreferredSize().height;
    }

    /** Контентный минимум высоты для заданного режима и размеров контента (через оркестратор таблиц). */
    public int minContentHeight(boolean docked, int contentW, int contentH) {
        Integer split = docked ? effectiveSplitLeftCell(contentW) : null;
        return tablesHost.apply(docked, contentW, contentH, statusHeight(), headerHeight(), detailsRequested, split)
                .minContentH();
    }

    /** Эффективная ширина левой ячейки: сохранённая/стартовая перегородка (601 по умолчанию) или авто. */
    private Integer effectiveSplitLeftCell(int contentW) {
        if (dividerLeftCellWidth > 0) {
            return dividerLeftCellWidth;
        }
        if (screenFitActive && contentW < ColorPickerLayoutState.DOCKED_FULL_WIDTH) {
            return ColorPickerLayoutState.screenFitSplitLeftCell(contentW);
        }
        return null;
    }

    /** Ячейки для DockedColumnsLayout: ручная перегородка/экранный план или авто-политика. */
    private ColorPickerLayoutState.Widths widthsForLayout(int contentW) {
        Integer split = effectiveSplitLeftCell(contentW);
        return split == null ? ColorPickerLayoutState.widths(true, contentW)
                : ColorPickerLayoutState.splitWidths(contentW, split);
    }

    public int dockedContentWidth() {
        return dockedContentWidth;
    }

    public int dockedContentHeight() {
        return dockedContentHeight;
    }

    public int compactContentWidth() {
        return compactContentWidth;
    }

    public int compactContentHeight() {
        return compactContentHeight;
    }

    /** Смена стыковки панели визуализации: перестройка дерева и границ окна. */
    private void onDockChanged() {
        applyDockLayout(standDockHost != null && standDockHost.isDocked());
    }

    /**
     * Пристыкованная раскладка: ячейки из DockedColumnsLayout; левая колонка — оркестратор
     * AdaptiveColumnPanel (шапка фиксирована сверху, запас вьюшки → подзаголовок → шапка → масштаб 3D).
     */
    private void buildDockedTree() {
        if (headerPanel.getParent() != null) {
            headerPanel.getParent().remove(headerPanel);
        }
        compactColumn.removeAllChildren();
        centerPanel.removeAll();
        leftColumn.removeAllChildren();
        centerPanel.setLayout(new DockedColumnsLayout(this::widthsForLayout));
        centerPanel.setBorder(BorderFactory.createEmptyBorder());
        standPane.setBorder(BorderFactory.createEmptyBorder(10, ColorPickerLayoutState.CELL_INSET, 8, 0));
        leftColumn.addFixed(headerPanel, headerPanel, 0);
        leftColumn.addStretch(standPane, standDockHost == null ? null : standDockHost.renderPanel(), 1);
        leftColumn.setHorizontalPolicy(headerPanel, ColorPickerLayoutState::headerHorizontalLevel);
        tablesPane.setBorder(BorderFactory.createEmptyBorder(10, 0, 8, ColorPickerLayoutState.CELL_INSET));
        centerPanel.add(leftColumn);
        centerPanel.add(splitDivider);
        centerPanel.add(tablesPane);
    }

    /** Компактная раскладка: шапка сверху на всю ширину окна над таблицами (оркестратор колонки). */
    private void buildCompactTree() {
        if (headerPanel.getParent() != null) {
            headerPanel.getParent().remove(headerPanel);
        }
        leftColumn.removeAllChildren();
        centerPanel.removeAll();
        compactColumn.removeAllChildren();
        centerPanel.setLayout(new BorderLayout());
        centerPanel.setBorder(BorderFactory.createEmptyBorder());
        compactColumn.addFixed(headerPanel, headerPanel, 0);
        compactColumn.addStretch(tablesPane, null, 1);
        compactColumn.setHorizontalPolicy(headerPanel, ColorPickerLayoutState::headerHorizontalLevel);
        tablesPane.setBorder(BorderFactory.createEmptyBorder(10, ColorPickerLayoutState.CELL_INSET,
                8, ColorPickerLayoutState.CELL_INSET));
        centerPanel.add(compactColumn, BorderLayout.CENTER);
    }

    private void applyDockLayout(boolean docked) {
        if (switchingLayout || centerPanel == null || tablesHost == null) {
            return;
        }
        switchingLayout = true;
        try {
            WindowBoundsController.BoundsPlan plan;
            if (docked) {
                buildDockedTree();
                plan = boundsHost.planDocked(decorationWidth, decorationHeight,
                        dockedContentWidth, dockedContentHeight, this::minContentHeight);
            } else {
                buildCompactTree();
                plan = boundsHost.planCompact(!startupPhase, decorationWidth, decorationHeight,
                        compactContentWidth, compactContentHeight, this::minContentHeight);
            }
            minimumSizer.apply(plan.minWindowWidth(), plan.minWindowHeight());
            window.setBounds(plan.bounds());
            centerPanel.revalidate();
            centerPanel.repaint();
            headerPanel.revalidate();
            headerPanel.repaint();
            updateResponsiveLayout(false);
            rootPanel.revalidate();
            rootPanel.repaint();
        } finally {
            switchingLayout = false;
        }
    }

    private void computeContentSizes() {
        int tablesWidth = tablesHost.preferredWidth();
        int standWidth = standDockHost == null ? 0 : standDockHost.getPreferredSize().width;
        int halfWidth = Math.max(tablesWidth, standWidth);
        int verticalInset = ColorPickerLayoutState.VERTICAL_INSET;
        dockedContentWidth = 2 * ColorPickerLayoutState.CELL_INSET + ColorPickerLayoutState.HALF_GAP + 2 * halfWidth;
        dockedContentHeight = dockedContentHeight(tablesHost.tablesHeightForWidth(halfWidth), headerHeight(),
                standPreferredHeight(), statusHeight(), verticalInset);
        compactContentWidth = 2 * ColorPickerLayoutState.CELL_INSET + tablesWidth;
        compactContentHeight = headerHeight() + verticalInset + tablesHost.tablesHeightForWidth(tablesWidth)
                + statusHeight();
    }

    private int standPreferredHeight() {
        return standDockHost == null ? 0 : standDockHost.getPreferredSize().height;
    }

    private int statusHeight() {
        return statusBar == null ? 0 : statusBar.getPreferredSize().height;
    }

    private int headerFillWidth() {
        if (standDockHost != null && standDockHost.isDocked()) {
            return Integer.MAX_VALUE;
        }
        return -1;
    }

    private void onDetailsWindowChanged(boolean open) {
        detailsRequested = open;
        if (adjustingLayout) {
            return;
        }
        updateResponsiveLayout(!open);
    }

    private void onCardWindowChanged(FallbackButtonsPanel.Kind kind, boolean open) {
        if (adjustingLayout) {
            return;
        }
        tablesHost.setButtonActive(kind, open);
    }

    /** Применение раскладки к правой колонке, окнам карточек, плашке и минимуму/размеру окна. */
    public void updateResponsiveLayout(boolean contentChanged) {
        if (rootPanel == null || tablesHost == null || adjustingLayout) {
            return;
        }
        adjustingLayout = true;
        try {
            boolean docked = standDockHost == null || standDockHost.isDocked();
            int contentW = Math.max(1, window.getWidth() - decorationWidth);
            int contentH = Math.max(1, window.getHeight() - decorationHeight);
            Integer split = docked ? effectiveSplitLeftCell(contentW) : null;
            ColorPickerLayoutState.Result res = tablesHost.apply(docked, contentW, contentH,
                    statusHeight(), headerHeight(), detailsRequested, split);
            boolean previousFull = lastLayout != null && !lastLayout.fallback();

            if (cardWindowsHost != null) {
                cardWindowsHost.closeUnavailable(res.showPaletteButton(), res.showAssignmentButton(),
                        res.detailsOpen());
                tablesHost.setButtonActive(FallbackButtonsPanel.Kind.PALETTE,
                        cardWindowsHost.isPaletteOpen());
                tablesHost.setButtonActive(FallbackButtonsPanel.Kind.ASSIGNMENT,
                        cardWindowsHost.isAssignmentOpen());
                tablesHost.setButtonActive(FallbackButtonsPanel.Kind.DETAILS,
                        cardWindowsHost.isDetailsOpen() && res.detailsOpen());
            }

            int minW = res.minContentW() + decorationWidth;
            int minH = res.minContentH() + decorationHeight;
            minimumSizer.apply(minW, minH);

            int targetWinW = Math.max(window.getWidth(), minW);
            int targetWinH = Math.max(window.getHeight(), minH);
            if (contentChanged && !startupPhase) {
                boolean widthAllowsFull = res.widths().tablesWidth() >= ColorPickerLayoutState.TABLES_FULL_WIDTH;
                int targetContentH = previousFull && widthAllowsFull
                        ? res.requiredFullContentH() : res.requiredContentH();
                if (res.requiredContentH() > 0 && contentH < targetContentH) {
                    targetWinH = Math.max(targetWinH, targetContentH + decorationHeight);
                }
                if (targetWinW > window.getWidth() || targetWinH > window.getHeight()) {
                    window.setBounds(new Rectangle(window.getX(), window.getY(), targetWinW, targetWinH));
                }
            }
            if (targetWinW > decorationWidth && targetWinH > decorationHeight) {
                rootPanel.setSize(targetWinW - decorationWidth, targetWinH - decorationHeight);
            }
            lastLayout = res;
            rootPanel.revalidate();
            rootPanel.repaint();
        } finally {
            adjustingLayout = false;
        }
    }
}
