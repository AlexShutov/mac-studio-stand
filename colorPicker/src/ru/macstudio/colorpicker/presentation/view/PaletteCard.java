package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.PaletteSwatch;

/**
 * Карточка «Палитра проекта»: узкая полоса с ровно 3 свотчами в ряд и вертикальной
 * прокруткой (горизонтальная отключена). Клик по свотчу передаётся наружу (копирует
 * пресет в основной цвет); сама палитра неизменяема.
 */
public final class PaletteCard extends CardPanel {

    private static final int COLUMNS = 3;
    private static final int SWATCH = PaletteSwatch.SIZE;
    private static final int GAP = 6;
    private static final int PADDING = 10;
    private static final int SCROLLBAR_WIDTH = 12;
    public static final int CARD_WIDTH = PADDING * 2 + COLUMNS * SWATCH + (COLUMNS - 1) * GAP + SCROLLBAR_WIDTH;

    public PaletteCard(List<AppColor> presets, Consumer<AppColor> onPresetClicked) {
        super(new BorderLayout());
        setPreferredSize(new Dimension(CARD_WIDTH, 100));
        setMinimumSize(new Dimension(CARD_WIDTH, 100));

        JPanel inner = new JPanel(new BorderLayout(0, 8));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(PADDING, PADDING, PADDING, PADDING));
        JLabel title = new JLabel("Палитра проекта");
        title.setFont(UiTheme.font(Font.BOLD, 15));
        title.setForeground(UiTheme.TEXT);
        inner.add(title, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(0, COLUMNS, GAP, GAP));
        grid.setOpaque(false);
        if (presets != null) {
            for (AppColor c : presets) {
                PaletteSwatch swatch = new PaletteSwatch(c, () -> onPresetClicked.accept(c));
                grid.add(swatch);
            }
        }
        JScrollPane paletteScroll = new JScrollPane(new PaletteStrip(grid),
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        paletteScroll.setBorder(BorderFactory.createEmptyBorder());
        paletteScroll.setOpaque(false);
        paletteScroll.getViewport().setOpaque(false);
        paletteScroll.getVerticalScrollBar().setUnitIncrement(18);
        paletteScroll.getVerticalScrollBar().setBlockIncrement(120);
        inner.add(paletteScroll, BorderLayout.CENTER);
        add(inner, BorderLayout.CENTER);
    }
}
