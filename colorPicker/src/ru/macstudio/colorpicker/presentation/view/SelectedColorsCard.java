package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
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
import ru.macstudio.colorpicker.presentation.view.component.CapacityOrientationStrategy;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.ColorSequence;
import ru.macstudio.colorpicker.presentation.view.component.ColorSlot;
import ru.macstudio.colorpicker.presentation.view.component.MainColorsContainer;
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
public final class SelectedColorsCard extends CardPanel implements ThemeAware {

    private final ColorPickerController controller;
    private final MainColorsContainer mainColors;
    private final ColorSequence sequence;
    private final ColorSlot emptySlot;
    private final SelectedColorsPanel body;
    private final List<ColorSlot> secondarySlots = new ArrayList<>();
    private final JPanel header;
    private final JLabel title;
    private final RoundButton clearButton;
    private boolean narrowHeader;
    private List<AppColor> renderedSelected = List.of();

    public SelectedColorsCard(ColorPickerController controller) {
        super(new BorderLayout());
        this.controller = controller;
        ColorPickerViewModel vm = controller.viewModel();

        JPanel inner = new JPanel(new BorderLayout(0, 8));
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

    /** При ширине < 430 заголовок и «Очистить список» переходят в две строки без перекрытия. */
    private void applyHeaderLayout(int width) {
        boolean narrow = width > 0 && width < 430;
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
    }

    @Override
    public void doLayout() {
        applyHeaderLayout(getWidth());
        super.doLayout();
    }

    /** Высота карточки при заданной ширине: временный размер и раскладка самой карточки без смены видимости. */
    public int preferredHeightForWidth(int width) {
        Dimension old = getSize();
        setSize(Math.max(1, width), Math.max(100, old.height > 0 ? old.height : 600));
        try {
            layoutTree(this);
            return getPreferredSize().height;
        } finally {
            setSize(old);
        }
    }

    private static void layoutTree(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container nested) {
                layoutTree(nested);
            }
        }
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
