package ru.macstudio.colorpicker.presentation.view;

import java.awt.Dimension;
import java.awt.LayoutManager;

import javax.swing.JPanel;

/**
 * Колонка таблиц цветов: ширина карточек следует ширине окна (палитра под списком — той же
 * ширины, что и список), но не уже минимальной ширины карточки «Цвет» (792 px).
 * Высота — сумма preferred-высот карточек ({@code VerticalColumnLayout}); окно стартует
 * по полному контенту и не показывает полос прокрутки.
 */
public final class ColorTablesPanel extends JPanel {
    public static final int MIN_WIDTH = 792;

    public ColorTablesPanel(LayoutManager layout) {
        super(layout);
        setOpaque(false);
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension base = super.getPreferredSize();
        return new Dimension(Math.max(MIN_WIDTH, base.width), base.height);
    }

    @Override
    public Dimension getMinimumSize() {
        Dimension base = super.getMinimumSize();
        return new Dimension(Math.max(MIN_WIDTH, base.width), base.height);
    }
}
