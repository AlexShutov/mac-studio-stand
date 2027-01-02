package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.JPanel;

import net.miginfocom.swing.MigLayout;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.MainColorRole;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.view.component.CapacityOrientationStrategy;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.ColorSequence;
import ru.macstudio.colorpicker.presentation.view.component.ColorSlot;
import ru.macstudio.colorpicker.presentation.view.component.Compressible;
import ru.macstudio.colorpicker.presentation.view.component.MainColorsContainer;
import ru.macstudio.colorpicker.presentation.view.component.SelectedColorsPanel;
import ru.macstudio.colorpicker.presentation.view.component.TrashButton;

/**
 * Карточка «Список выбранных цветов»: слева контейнер 5 основных цветов-ролей
 * {@link MainColorsContainer} (общий грид-контейнер), справа через 19 px — контейнер
 * второстепенных слотов {@link ColorSequence}; оба в координаторе {@link SelectedColorsPanel}
 * с адаптивной ориентацией wide↔vertical. Последний элемент последовательности — пустой
 * ColorSlot для нового цвета: в покое серый, в pending-состоянии (NEW) разделён на левую
 * цветную (коммит) и правую серую (отмена) половины. Карточка растягивается по ширине
 * правой колонки и имеет высоту по содержимому (wrap_content).
 */
public final class SelectedColorsCard extends CardPanel implements ThemeAware, Compressible {

    private final ColorPickerController controller;
    private final MainColorsContainer mainColors;
    private final ColorSequence sequence;
    private final ColorSlot emptySlot;
    private final SelectedColorsPanel body;
    private final List<ColorSlot> secondarySlots = new ArrayList<>();
    private final JLabel title;
    private final TrashButton clearButton;
    private final JPanel inner;
    private static final int SIDE_PADDING = 14;
    /** Минимальный вертикальный отступ карточки при деградации (px). */
    private static final int MIN_VERTICAL_PADDING = 2;
    /** Минимальный зазор «заголовок → грид» (визуально около 2 мм с учётом центрирования заголовка). */
    private static final int MIN_HEADER_GAP = 2;
    /** Ступени вертикальной деградации: 0 база, 1 минимальные отступы, 2..4 сжатие грида 0.9/0.8/0.7, 5 скрытие заголовка. */
    private static final int MAX_VERTICAL_LEVEL = 5;
    private static final double[] GRID_SCALES = {1.0, 1.0, 0.9, 0.8, 0.7, 0.7};
    private static final int HEADER_TITLE_BUTTON_GAP = 10;
    /** Равные отступы кнопки очистки от правого и верхнего краёв корня (половина бокового поля). */
    private static final int BUTTON_CORNER_PADDING = SIDE_PADDING / 2;
    private int baseBorderTop = 10;
    private int baseBorderBottom = 10;
    private int baseVgap = 8;
    private int verticalLevel;
    private boolean narrowHeader;
    private boolean compactSpacing;
    private List<AppColor> renderedSelected = List.of();

    public SelectedColorsCard(ColorPickerController controller) {
        super(new BorderLayout());
        this.controller = controller;
        ColorPickerViewModel vm = controller.viewModel();

        inner = new JPanel();
        inner.setOpaque(false);
        title = new JLabel("Список выбранных цветов");
        title.setFont(UiTheme.font(Font.BOLD, 15));
        title.setForeground(UiTheme.text());
        clearButton = new TrashButton(UiTheme::coral);
        clearButton.setToolTipText("Очистить список — удалить все выбранные цвета (резервный цвет вернётся к роли «"
                + MainColorRole.BACKLIGHT.title() + "»)");
        clearButton.addActionListener(e -> controller.onClearClicked());

        EnumMap<MainColorRole, AppColor> initialRoles = new EnumMap<>(MainColorRole.class);
        for (MainColorRole role : MainColorRole.values()) {
            initialRoles.put(role, vm.mainView(role).color());
        }
        mainColors = new MainColorsContainer(initialRoles, controller::onMainSwatchClicked);
        emptySlot = ColorSlot.empty(
                () -> controller.onEmptySlotSelected(),
                () -> controller.onEmptySlotCommitted(),
                () -> controller.onEmptySlotRightClicked());
        sequence = new ColorSequence();
        sequence.setSlots(List.of(), emptySlot);

        body = new SelectedColorsPanel(mainColors, sequence, new CapacityOrientationStrategy());
        add(inner, BorderLayout.CENTER);
        rebuildContentLayout();
        render(vm);
    }

    /** Уплотнение вертикальных отступов без скрытия заголовка и кнопки «Очистить список». */
    public void setCompactSpacing(boolean compact) {
        if (compact == compactSpacing) {
            return;
        }
        compactSpacing = compact;
        baseBorderTop = compact ? 6 : 10;
        baseBorderBottom = compact ? 4 : 10;
        baseVgap = compact ? 4 : 8;
        applyVerticalState(0);
    }

    private int topPaddingAt(int level) {
        return level >= 1 ? MIN_VERTICAL_PADDING : baseBorderTop;
    }

    private int bottomPaddingAt(int level) {
        return level >= 1 ? MIN_VERTICAL_PADDING : baseBorderBottom;
    }

    private int headerGapAt(int level) {
        return level >= 1 ? MIN_HEADER_GAP : baseVgap;
    }

    /** Высота строки шапки: заголовок и кнопка-мусорка в одной строке сверху справа. */
    private int headerHeight() {
        return Math.max(title.getPreferredSize().height, clearButton.getPreferredSize().height);
    }

    /** Применяет состояние вертикальной деградации: отступы, масштаб грида и видимость заголовка. */
    private void applyVerticalState(int level) {
        int clamped = Math.max(0, Math.min(MAX_VERTICAL_LEVEL, level));
        verticalLevel = clamped;
        boolean headerVisible = clamped < MAX_VERTICAL_LEVEL;
        title.setVisible(headerVisible);
        body.setGridScale(GRID_SCALES[clamped]);
        rebuildContentLayout();
        revalidate();
        repaint();
    }

    /** Высота карточки на заданной ступени вертикальной деградации без побочных эффектов. */
    private int heightAtLevel(int level, int width) {
        int clamped = Math.max(0, Math.min(MAX_VERTICAL_LEVEL, level));
        boolean headerVisibleState = clamped < MAX_VERTICAL_LEVEL;
        int headerHeight = headerVisibleState ? headerHeight() : 0;
        int contentWidth = Math.max(0, width - 2 * SIDE_PADDING);
        int bodyHeight = body.contentHeightForScale(contentWidth, GRID_SCALES[clamped]);
        return topPaddingAt(clamped) + bottomPaddingAt(clamped)
                + (headerVisibleState ? headerHeight + headerGapAt(clamped) : 0) + bodyHeight;
    }

    private String migConstraints() {
        int top = topPaddingAt(verticalLevel);
        int bottom = bottomPaddingAt(verticalLevel);
        return "insets " + top + " " + SIDE_PADDING + " " + bottom + " " + SIDE_PADDING
                + ", fillx, filly, hidemode 3, wrap 1";
    }

    /** Кнопка очистки пристыкована к правому верхнему углу корневой панели и не зависит от тела. */
    private String buttonConstraint() {
        int buttonW = clearButton.getPreferredSize().width;
        int buttonH = clearButton.getPreferredSize().height;
        return "pos (container.x2-" + BUTTON_CORNER_PADDING + "-" + buttonW + ") "
                + BUTTON_CORNER_PADDING
                + ", w " + buttonW + "!, h " + buttonH + "!";
    }

    /**
     * Плоская иерархия MigLayout: в корневой панели лежат заголовок, тело-грид и кнопка очистки
     * как отдельные дети. Кнопка пристыкована справа сверху абсолютной позицией и остаётся на
     * месте при сжатии: при скрытии заголовка его строка схлопывается, тело поднимается, а
     * кнопка не уезжает вниз и не занимает отдельную строку.
     */
    private void rebuildContentLayout() {
        inner.removeAll();
        boolean headerVisible = verticalLevel < MAX_VERTICAL_LEVEL;
        int gap = headerGapAt(verticalLevel);
        int buttonW = clearButton.getPreferredSize().width;
        String columns = "[grow]" + HEADER_TITLE_BUTTON_GAP + "[" + buttonW + "!]";
        String rows;
        String bodyConstraints;
        if (!headerVisible) {
            rows = "[grow]";
            inner.setLayout(new MigLayout(migConstraints(), "[grow]", rows));
            inner.add(title, "hidemode 3, h 0:0:0");
            title.setVisible(false);
            bodyConstraints = "growx, growy";
        } else {
            int headerH = headerHeight();
            rows = "[" + headerH + "!]" + gap + "[grow]";
            inner.setLayout(new MigLayout(migConstraints(), columns, rows));
            inner.add(title, "growx, h " + headerH + "!");
            title.setVisible(true);
            bodyConstraints = "spanx 2, growx, growy";
        }
        inner.add(body, bodyConstraints);
        inner.add(clearButton, buttonConstraint());
        inner.revalidate();
        inner.repaint();
    }

    /**
     * Зарезервированный шаг горизонтального поглощения ширины вьюшкой текущих цветов
     * (аналогично шагам карточки выбора цвета). Пока пустой: в будущем сожмёт грид/отступы.
     */
    private int horizontalAbsorptionStepRelease() {
        return 0;
    }

    /** Применяет зарезервированный шаг горизонтального поглощения; пока пустой. */
    private int applyHorizontalAbsorptionStep() {
        return 0;
    }

    /** Отменяет зарезервированный шаг горизонтального поглощения; пока пустой. */
    private int restoreHorizontalAbsorptionStep() {
        return 0;
    }

    /** Признак применённого зарезервированного шага горизонтального поглощения; пока false. */
    private boolean isHorizontalAbsorptionApplied() {
        return false;
    }

    /** Признак уплотнённых отступов карточки. */
    public boolean isCompactSpacing() {
        return compactSpacing;
    }

    /**
     * Горизонтальная ступень заголовка (порог {@link ColorPickerLayoutState#SELECTED_HEADER_TWO_ROWS_BELOW}):
     * true — заголовок и «Очистить список» в две строки без перекрытия; применяется оркестратором.
     */
    private void applyNarrowHeader(boolean narrow) {
        if (narrow == narrowHeader) {
            return;
        }
        narrowHeader = narrow;
        rebuildContentLayout();
    }

    /** Высота карточки при заданной ширине без смены видимости (общая стратегия замера). */
    @Override
    public int preferredHeightForWidth(int width) {
        return heightAtLevel(verticalLevel, width);
    }

    private int headerRowWidth(boolean narrow) {
        if (narrow) {
            return Math.max(title.getPreferredSize().width, clearButton.getPreferredSize().width);
        }
        return title.getPreferredSize().width + 10 + clearButton.getPreferredSize().width;
    }

    @Override
    public int freeReserve(Axis axis) {
        return 0;
    }

    @Override
    public int nextStepRelease(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            if (!narrowHeader) {
                return Math.max(1, headerRowWidth(false) - headerRowWidth(true));
            }
            return horizontalAbsorptionStepRelease();
        }
        if (verticalLevel >= MAX_VERTICAL_LEVEL) {
            return 0;
        }
        int width = getWidth() > 0 ? getWidth() : 792;
        return Math.max(0, heightAtLevel(verticalLevel, width) - heightAtLevel(verticalLevel + 1, width));
    }

    @Override
    public int applyNextStep(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            if (!narrowHeader) {
                int released = Math.max(1, headerRowWidth(false) - headerRowWidth(true));
                applyNarrowHeader(true);
                return released;
            }
            return applyHorizontalAbsorptionStep();
        }
        if (verticalLevel >= MAX_VERTICAL_LEVEL) {
            return 0;
        }
        int width = getWidth() > 0 ? getWidth() : 792;
        int before = heightAtLevel(verticalLevel, width);
        int next = verticalLevel + 1;
        int after = heightAtLevel(next, width);
        applyVerticalState(next);
        return Math.max(1, before - after);
    }

    @Override
    public int restoreStep(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            if (isHorizontalAbsorptionApplied()) {
                return restoreHorizontalAbsorptionStep();
            }
            if (!narrowHeader) {
                return 0;
            }
            int occupied = Math.max(1, headerRowWidth(false) - headerRowWidth(true));
            applyNarrowHeader(false);
            return occupied;
        }
        if (verticalLevel <= 0) {
            return 0;
        }
        int width = getWidth() > 0 ? getWidth() : 792;
        int before = heightAtLevel(verticalLevel, width);
        int previous = verticalLevel - 1;
        int after = heightAtLevel(previous, width);
        applyVerticalState(previous);
        return Math.max(1, after - before);
    }

    @Override
    public boolean isDegraded(Axis axis) {
        return degradedLevel(axis) > 0;
    }

    @Override
    public int degradedLevel(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            return (narrowHeader ? 1 : 0) + (isHorizontalAbsorptionApplied() ? 1 : 0);
        }
        return verticalLevel;
    }

    /** Переустановка цвета заголовка карточки после смены темы. */
    public void applyTheme() {
        title.setForeground(UiTheme.text());
        repaint();
    }

    /** Отрисовка ролей, списка, выделения и pending-нового слота по снимку контроллера. */
    public void render(ColorPickerViewModel vm) {
        if (vm == null) {
            return;
        }
        List<AppColor> selected = vm.selectedColors();
        boolean same = selected.size() == renderedSelected.size();
        if (same) {
            for (int i = 0; i < selected.size(); i++) {
                if (!selected.get(i).sameRgb(renderedSelected.get(i))) {
                    same = false;
                    break;
                }
            }
        }
        if (!same) {
            renderedSelected = List.copyOf(selected);
            secondarySlots.clear();
            for (int i = 0; i < selected.size(); i++) {
                final int idx = i;
                secondarySlots.add(ColorSlot.secondary(i, selected.size(), selected.get(i),
                        () -> controller.onSelectedSwatchClicked(idx),
                        () -> controller.onMoveSwatch(idx, -1),
                        () -> controller.onMoveSwatch(idx, 1),
                        () -> controller.onRemoveSwatch(idx)));
            }
            sequence.setSlots(new ArrayList<>(secondarySlots), emptySlot);
        }
        for (int i = 0; i < secondarySlots.size(); i++) {
            secondarySlots.get(i).setSelected(i == vm.selectedSmallIndex());
        }
        EnumMap<MainColorRole, AppColor> colors = new EnumMap<>(MainColorRole.class);
        for (ColorPickerViewModel.MainColorView view : vm.mainColors()) {
            colors.put(view.role(), view.color());
        }
        mainColors.show(colors, vm.mainSelected() ? vm.activeMainRole() : null);
        emptySlot.setPending(vm.newSlotSelected(), vm.pendingColor());
        clearButton.setEnabled(vm.canClearSelected());
        body.refreshLayout();
        sequence.revalidate();
        sequence.repaint();
        mainColors.repaint();
        revalidate();
    }
}
