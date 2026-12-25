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
import ru.macstudio.colorpicker.presentation.view.component.BigSwatch;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.RoundButton;
import ru.macstudio.colorpicker.presentation.view.component.SelectedSwatch;
import ru.macstudio.colorpicker.presentation.view.component.SwatchWrapPanel;

/**
 * Карточка «Список выбранных цветов»: большой свотч текущего цвета слева (1.5× маленьких)
 * и сетка маленьких свотчей справа с переносом строк по ширине. Карточка растягивается
 * по ширине правой колонки и имеет высоту по содержимому.
 */
public final class SelectedColorsCard extends CardPanel {

    private final ColorPickerController controller;
    private final List<SelectedSwatch> selectedSwatches = new ArrayList<>();
    private final BigSwatch bigSwatch;
    private final SwatchWrapPanel swatchPanel;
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
        clearButton.setToolTipText("Удалить все цвета из списка (предпросмотр вернётся к текущему цвету)");
        clearButton.addActionListener(e -> controller.onClearClicked());
        header.add(clearButton, BorderLayout.EAST);
        inner.add(header, BorderLayout.NORTH);

        bigSwatch = new BigSwatch(vm.mainColor());
        bigSwatch.setOnClick(() -> controller.onBigSwatchClicked());
        swatchPanel = new SwatchWrapPanel();
        swatchPanel.setBig(bigSwatch);
        inner.add(swatchPanel, BorderLayout.CENTER);
        add(inner, BorderLayout.CENTER);
    }

    /** Отрисовка списка, выделения и основного свотча по снимку контроллера. */
    public void render(List<AppColor> selected, boolean mainSelected, int smallSelectedIndex,
                       AppColor mainColor, boolean canClear) {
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
            selectedSwatches.clear();
            for (int i = 0; i < selected.size(); i++) {
                final int idx = i;
                selectedSwatches.add(new SelectedSwatch(i, selected.size(), selected.get(i),
                        () -> controller.onSelectedSwatchClicked(idx),
                        () -> controller.onMoveSwatch(idx, -1),
                        () -> controller.onMoveSwatch(idx, 1),
                        () -> controller.onRemoveSwatch(idx)));
            }
            swatchPanel.setSmall(new ArrayList<>(selectedSwatches));
        }
        for (int i = 0; i < selectedSwatches.size(); i++) {
            selectedSwatches.get(i).setActive(i == smallSelectedIndex);
        }
        bigSwatch.setColor(mainColor);
        bigSwatch.setSelected(mainSelected);
        clearButton.setEnabled(canClear);
        swatchPanel.revalidate();
        swatchPanel.repaint();
    }
}
