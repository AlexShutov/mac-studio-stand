package ru.macstudio.colorpicker.presentation.view;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.LayoutManager;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JPanel;

import ru.macstudio.colorpicker.presentation.view.component.Compressible;

/**
 * Колонка таблиц цветов: полная ширина карточек 792 px, минимальная ширина 330 px.
 * Высота — сумма preferred-высот видимых карточек ({@code VerticalColumnLayout});
 * замер высот идёт по протоколу {@link Compressible} без type-specific instanceof и без смены видимости.
 */
public final class ColorTablesPanel extends JPanel {
    public static final int FULL_WIDTH = 792;
    public static final int MIN_WIDTH = 330;

    public ColorTablesPanel(LayoutManager layout) {
        super(layout);
        setOpaque(false);
    }

    /**
     * Высоты участвующих в замере детей при ширине width (скрытые тоже измеряются) в порядке колонки:
     * карточки реализуют {@link Compressible#preferredHeightForWidth}; плашка фолбэка даёт 0 и пропускается.
     */
    public int[] measureHeights(int width) {
        int w = Math.max(1, width);
        List<Integer> heights = new ArrayList<>();
        for (Component child : getComponents()) {
            if (child instanceof Compressible compressible) {
                int height = compressible.preferredHeightForWidth(w);
                if (height > 0) {
                    heights.add(height);
                }
            }
        }
        int[] result = new int[heights.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = heights.get(i);
        }
        return result;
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
