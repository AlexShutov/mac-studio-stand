package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Rectangle;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.Scrollable;

/**
 * Полоса палитры: фиксированная сетка 3 колонки слева прижата к левому краю,
 * по ширине подстраивается под вьюпорт, высота — по содержимому (вертикальный скролл).
 */
public final class PaletteStrip extends JPanel implements Scrollable {

    public PaletteStrip(JComponent grid) {
        super(new BorderLayout());
        setOpaque(false);
        add(grid, BorderLayout.WEST);
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 18;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return Math.max(18, visibleRect.height - 18);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }
}
