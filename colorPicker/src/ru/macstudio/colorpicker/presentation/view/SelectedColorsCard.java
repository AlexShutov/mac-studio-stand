package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.ColorSequence;
import ru.macstudio.colorpicker.presentation.view.component.ColorSlot;
import ru.macstudio.colorpicker.presentation.view.component.RoundButton;

/**
 * Карточка «Список выбранных цветов»: большой основной {@link ColorSlot} слева (1.5× маленьких)
 * и контейнер второстепенных слотов {@link ColorSequence} справа с отступом 0.5 см.
 * Последний элемент последовательности — пустой ColorSlot для нового цвета: в покое серый,
 * в pending-состоянии (NEW) разделён на левую цветную (коммит) и правую серую (отмена) половины.
 * Карточка растягивается по ширине правой колонки и имеет высоту по содержимому.
 */
public final class SelectedColorsCard extends CardPanel {

    private final ColorPickerController controller;
    private final ColorSlot mainSlot;
    private final ColorSequence sequence;
    private final ColorSlot emptySlot;
    private final List<ColorSlot> secondarySlots = new ArrayList<>();
    private final RoundButton clearButton;
    private List<AppColor> renderedSelected = List.of();

    public SelectedColorsCard(ColorPickerController controller) {
        super(new BorderLayout());
        this.controller = controller;
        ColorPickerViewModel vm = controller.viewModel();

        JPanel inner = new JPanel(new BorderLayout(0, 10));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);
        JLabel title = new JLabel("Список выбранных цветов");
        title.setFont(UiTheme.font(Font.BOLD, 15));
        title.setForeground(UiTheme.TEXT);
        header.add(title, BorderLayout.WEST);
        clearButton = new RoundButton("Очистить список", UiTheme.CORAL, true);
        clearButton.setPreferredSize(new Dimension(140, 28));
        clearButton.setToolTipText("Удалить все цвета из списка (предпросмотр вернётся к основному цвету)");
        clearButton.addActionListener(e -> controller.onClearClicked());
        header.add(clearButton, BorderLayout.EAST);
        inner.add(header, BorderLayout.NORTH);

        mainSlot = ColorSlot.main(vm.mainColor(), () -> controller.onBigSwatchClicked());
        emptySlot = ColorSlot.empty(
                () -> controller.onEmptySlotSelected(),
                () -> controller.onEmptySlotCommitted(),
                () -> controller.onEmptySlotRightClicked());
        sequence = new ColorSequence();
        sequence.setSlots(List.of(), emptySlot);

        JPanel body = new JPanel(new BorderLayout(ColorSequence.MAIN_TO_LIST_GAP, 0));
        body.setOpaque(false);
        body.add(mainSlot, BorderLayout.WEST);
        body.add(sequence, BorderLayout.CENTER);
        inner.add(body, BorderLayout.CENTER);
        add(inner, BorderLayout.CENTER);
    }

    /** Отрисовка списка, выделения, pending-нового слота и основного слота по снимку контроллера. */
    public void render(List<AppColor> selected, boolean mainSelected, int smallSelectedIndex,
                       boolean newSlotSelected, AppColor pendingColor, AppColor mainColor, boolean canClear) {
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
            secondarySlots.get(i).setSelected(i == smallSelectedIndex);
        }
        mainSlot.setColor(mainColor);
        mainSlot.setSelected(mainSelected);
        emptySlot.setPending(newSlotSelected, pendingColor);
        clearButton.setEnabled(canClear);
        sequence.revalidate();
        sequence.repaint();
        mainSlot.repaint();
    }
}
