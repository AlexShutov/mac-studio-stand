package ru.macstudio.colorpicker.presentation.view;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.view.component.VerticalColumnLayout;

/**
 * Хост правой колонки таблиц: строит карточки «Цвет», «Список», «Палитра», «Назначение» и плашку
 * фолбэка, отдаёт их оркестратору {@link ColorTablesOrchestrator}, отрисовывает снимок
 * контроллера и делегирует замер/применение раскладки и состояние кнопок плашки.
 */
public final class ColorTablesHost {
    public static final boolean SHOW_ASSIGNMENT = true;

    private final ColorTablesPanel panel;
    private final ColorPickerCard colorPickerCard;
    private final SelectedColorsCard selectedColorsCard;
    private final PaletteCard paletteCard;
    private final AssignmentCard assignmentCard;
    private final FallbackButtonsPanel fallbackPanel;
    private final ColorTablesOrchestrator orchestrator;

    public ColorTablesHost(ColorPickerController controller, ColorPickerViewModel vm,
                           Runnable toggleAssignment, Runnable togglePalette, Runnable toggleDetails) {
        if (controller == null) {
            throw new IllegalArgumentException("Контроллер не задан");
        }
        panel = new ColorTablesPanel(new VerticalColumnLayout(ColorPickerLayoutState.TABLES_GAP));
        colorPickerCard = new ColorPickerCard(controller);
        panel.add(colorPickerCard);
        selectedColorsCard = new SelectedColorsCard(controller);
        panel.add(selectedColorsCard);
        paletteCard = new PaletteCard(vm.paletteColors());
        paletteCard.setOnColorChanged(controller::onPaletteColorPicked);
        panel.add(paletteCard);
        if (SHOW_ASSIGNMENT) {
            assignmentCard = new AssignmentCard(vm);
            panel.add(assignmentCard);
        } else {
            assignmentCard = null;
        }
        fallbackPanel = new FallbackButtonsPanel(assignmentCard != null, toggleAssignment,
                togglePalette, toggleDetails);
        fallbackPanel.setVisible(false);
        panel.add(fallbackPanel);
        orchestrator = new ColorTablesOrchestrator(panel, colorPickerCard, selectedColorsCard,
                paletteCard, assignmentCard, fallbackPanel);
    }

    public ColorTablesPanel panel() {
        return panel;
    }

    public ColorPickerCard colorPickerCard() {
        return colorPickerCard;
    }

    public SelectedColorsCard selectedColorsCard() {
        return selectedColorsCard;
    }

    public PaletteCard paletteCard() {
        return paletteCard;
    }

    public AssignmentCard assignmentCard() {
        return assignmentCard;
    }

    public FallbackButtonsPanel fallbackPanel() {
        return fallbackPanel;
    }

    /** Отрисовка снимка контроллера во все карточки колонки. */
    public void render(ColorPickerViewModel vm) {
        if (vm == null) {
            return;
        }
        colorPickerCard.showEditedColor(vm.editedColor(), vm.hsv(),
                vm.editingMain() ? vm.activeMainRole() : null);
        paletteCard.showColor(vm.hsv());
        paletteCard.showHighlight(vm.highlight().paletteIndex());
        selectedColorsCard.render(vm);
        if (assignmentCard != null) {
            assignmentCard.update(vm);
        }
    }

    /** Высота колонки таблиц при заданной ширине: протокол Compressible + зазоры. */
    public int tablesHeightForWidth(int tablesWidth) {
        return orchestrator.tablesHeightForWidth(tablesWidth);
    }

    /** Ширина колонки таблиц для стартового контента: не меньше полной ширины таблиц. */
    public int preferredWidth() {
        return Math.max(ColorTablesPanel.FULL_WIDTH, panel.getPreferredSize().width);
    }

    /** Уплотнение вертикальных отступов карточек без скрытия контролов. */
    public void setCompactSpacing(boolean compact) {
        orchestrator.setCompactSpacing(compact);
    }

    /** Признак уплотнённых отступов правой колонки. */
    public boolean isCompactSpacing() {
        return orchestrator.isCompactSpacing();
    }

    /** Применение политики раскладки к карточкам, видимости, деталям и метрикам плашки фолбэка. */
    public ColorPickerLayoutState.Result apply(boolean docked, int contentW, int contentH,
                                               int statusH, int headerH, boolean detailsRequested) {
        return orchestrator.apply(docked, contentW, contentH, statusH, headerH, detailsRequested);
    }

    /** Применение раскладки с явной перегородкой между 3D и таблицами (null — авто-политика). */
    public ColorPickerLayoutState.Result apply(boolean docked, int contentW, int contentH,
                                               int statusH, int headerH, boolean detailsRequested,
                                               Integer leftCellWidth) {
        return orchestrator.apply(docked, contentW, contentH, statusH, headerH, detailsRequested,
                leftCellWidth);
    }

    /** Активность кнопки плашки фолбэка (совпадает с открытым окном карточки). */
    public void setButtonActive(FallbackButtonsPanel.Kind kind, boolean active) {
        if (fallbackPanel != null) {
            fallbackPanel.setActive(kind, active);
        }
    }
}
