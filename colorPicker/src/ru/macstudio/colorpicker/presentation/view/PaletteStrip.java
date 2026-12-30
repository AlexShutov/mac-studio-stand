package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;

import javax.swing.JComponent;
import javax.swing.JPanel;

/**
 * Полоса палитры без прокрутки: сетка прижата к левому краю и сохраняет свою preferred-ширину,
 * карточка растягивается на всю ширину колонки, высота — по содержимому сетки.
 */
public final class PaletteStrip extends JPanel {

    public PaletteStrip(JComponent grid) {
        super(new BorderLayout());
        setOpaque(false);
        add(grid, BorderLayout.WEST);
    }
}
