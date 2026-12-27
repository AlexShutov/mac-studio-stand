package ru.macstudio.colorpicker.presentation.view;

import java.awt.Dimension;
import java.awt.LayoutManager;
import java.awt.Rectangle;

import javax.swing.JPanel;
import javax.swing.Scrollable;

/**
 * Колонка таблиц цветов внутри прокрутки: ширина карточек следует ширине вьюпорта
 * (палитра под списком — той же ширины, что и список), но не уже минимальной ширины
 * карточки «Цвет» (792 px) — при меньшем вьюпорте включается горизонтальная прокрутка.
 * Высота вьюпорта предпочтительная — компактная (600 px), чтобы окно могло уменьшаться
 * по высоте, а лишние карточки прокручивались.
 */
public final class ColorTablesPanel extends JPanel implements Scrollable {
    public static final int MIN_WIDTH = 792;
    public static final int PREFERRED_VIEWPORT_HEIGHT = 600;
    private static final int UNIT_INCREMENT = 18;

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

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return new Dimension(MIN_WIDTH, PREFERRED_VIEWPORT_HEIGHT);
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return UNIT_INCREMENT;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return Math.max(UNIT_INCREMENT, visibleRect.height - UNIT_INCREMENT);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        if (getParent() == null) {
            return false;
        }
        return getParent().getWidth() >= getPreferredSize().width;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }
}
