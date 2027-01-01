package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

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
import ru.macstudio.colorpicker.presentation.view.component.PreferredHeightStrategy;
import ru.macstudio.colorpicker.presentation.view.component.RoundButton;
import ru.macstudio.colorpicker.presentation.view.component.SelectedColorsPanel;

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
    private final JPanel header;
    private final JLabel title;
    private final RoundButton clearButton;
    private final JPanel inner;
    private boolean narrowHeader;
    private boolean compactSpacing;
    private List<AppColor> renderedSelected = List.of();

    public SelectedColorsCard(ColorPickerController controller) {
        super(new BorderLayout());
        this.controller = controller;
        ColorPickerViewModel vm = controller.viewModel();

        inner = new JPanel(new BorderLayout(0, 8));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);
        title = new JLabel("Список выбранных цветов");
        title.setFont(UiTheme.font(Font.BOLD, 15));
        title.setForeground(UiTheme.text());
        header.add(title, BorderLayout.WEST);
        clearButton = new RoundButton("Очистить список", UiTheme::coral, true);
        clearButton.setPreferredSize(new Dimension(140, 28));
        clearButton.setMaximumSize(new Dimension(140, 28));
        clearButton.setToolTipText("Удалить все цвета из списка (резервный цвет вернётся к роли «"
                + MainColorRole.BACKLIGHT.title() + "»)");
        clearButton.addActionListener(e -> controller.onClearClicked());
        header.add(clearButton, BorderLayout.EAST);
        inner.add(header, BorderLayout.NORTH);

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
        inner.add(body, BorderLayout.CENTER);
        add(inner, BorderLayout.CENTER);
        render(vm);
    }

    /** Уплотнение вертикальных отступов без скрытия заголовка и кнопки «Очистить список». */
    public void setCompactSpacing(boolean compact) {
        if (compact == compactSpacing) {
            return;
        }
        compactSpacing = compact;
        inner.setBorder(BorderFactory.createEmptyBorder(compact ? 6 : 10, 14, compact ? 4 : 10, 14));
        ((BorderLayout) inner.getLayout()).setVgap(compact ? 4 : 8);
        revalidate();
        repaint();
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
        if (narrow == narrowHeader && header.getComponentCount() > 0) {
            return;
        }
        narrowHeader = narrow;
        header.removeAll();
        if (narrow) {
            header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
            title.setAlignmentX(Component.LEFT_ALIGNMENT);
            clearButton.setAlignmentX(Component.LEFT_ALIGNMENT);
            header.add(title);
            header.add(Box.createVerticalStrut(4));
            header.add(clearButton);
        } else {
            header.setLayout(new BorderLayout(10, 0));
            title.setAlignmentX(Component.LEFT_ALIGNMENT);
            clearButton.setAlignmentX(Component.LEFT_ALIGNMENT);
            header.add(title, BorderLayout.WEST);
            header.add(clearButton, BorderLayout.EAST);
        }
        header.revalidate();
        header.repaint();
    }

    /** Высота карточки при заданной ширине без смены видимости (общая стратегия замера). */
    @Override
    public int preferredHeightForWidth(int width) {
        return PreferredHeightStrategy.measure(this, width);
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
            return narrowHeader ? 0 : Math.max(1, headerRowWidth(false) - headerRowWidth(true));
        }
        return header.isVisible() ? Math.max(1, header.getPreferredSize().height + 8) : 0;
    }

    @Override
    public int applyNextStep(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            if (narrowHeader) {
                return 0;
            }
            int released = Math.max(1, headerRowWidth(false) - headerRowWidth(true));
            applyNarrowHeader(true);
            return released;
        }
        if (!header.isVisible()) {
            return 0;
        }
        int width = getWidth() > 0 ? getWidth() : 792;
        int before = PreferredHeightStrategy.measure(this, width);
        header.setVisible(false);
        revalidate();
        repaint();
        int after = PreferredHeightStrategy.measure(this, width);
        return Math.max(1, before - after);
    }

    @Override
    public int restoreStep(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            if (!narrowHeader) {
                return 0;
            }
            int occupied = Math.max(1, headerRowWidth(false) - headerRowWidth(true));
            applyNarrowHeader(false);
            return occupied;
        }
        if (header.isVisible()) {
            return 0;
        }
        int width = getWidth() > 0 ? getWidth() : 792;
        int before = PreferredHeightStrategy.measure(this, width);
        header.setVisible(true);
        revalidate();
        repaint();
        int after = PreferredHeightStrategy.measure(this, width);
        return Math.max(1, after - before);
    }

    @Override
    public boolean isDegraded(Axis axis) {
        return axis == Axis.HORIZONTAL ? narrowHeader : !header.isVisible();
    }

    @Override
    public int degradedLevel(Axis axis) {
        return isDegraded(axis) ? 1 : 0;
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
