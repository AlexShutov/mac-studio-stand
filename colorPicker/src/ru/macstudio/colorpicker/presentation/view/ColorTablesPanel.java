package ru.macstudio.colorpicker.presentation.view;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.LayoutManager;

import javax.swing.JPanel;

/**
 * Колонка таблиц цветов: полная ширина карточек 792 px, минимальная ширина 330 px.
 * Высота — сумма preferred-высот видимых карточек ({@code VerticalColumnLayout});
 * замер высот ведётся по всем карточкам без изменения видимости.
 */
public final class ColorTablesPanel extends JPanel {
    public static final int FULL_WIDTH = 792;
    public static final int MIN_WIDTH = 330;

    public ColorTablesPanel(LayoutManager layout) {
        super(layout);
        setOpaque(false);
    }

    /** Высоты карточек [Цвет, Список, Палитра, Назначение] при ширине width (скрытые тоже измеряются). */
    public int[] measureHeights(int width) {
        ColorPickerCard color = null;
        SelectedColorsCard selected = null;
        PaletteCard palette = null;
        AssignmentCard assignment = null;
        for (Component child : getComponents()) {
            if (child instanceof ColorPickerCard c && color == null) {
                color = c;
            } else if (child instanceof SelectedColorsCard s && selected == null) {
                selected = s;
            } else if (child instanceof PaletteCard p && palette == null) {
                palette = p;
            } else if (child instanceof AssignmentCard a && assignment == null) {
                assignment = a;
            }
        }
        int w = Math.max(1, width);
        return new int[] {
                color == null ? 0 : color.preferredHeightForWidth(w),
                selected == null ? 0 : selected.preferredHeightForWidth(w),
                palette == null ? 0 : palette.preferredHeightForWidth(w),
                assignment == null ? 0 : assignment.preferredHeightForWidth(w)};
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension base = super.getPreferredSize();
        return new Dimension(Math.max(FULL_WIDTH, base.width), base.height);
    }

    @Override
    public Dimension getMinimumSize() {
        Dimension base = super.getMinimumSize();
        return new Dimension(MIN_WIDTH, base.height);
    }
}
