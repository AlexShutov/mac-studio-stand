package ru.macstudio.colorpicker.presentation.view;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.LayoutManager;
import java.util.function.IntFunction;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;

/**
 * Пристыкованная раскладка: только горизонтальные ячейки из {@link ColorPickerLayoutState}
 * (левая колонка и правая колонка таблиц через зазор 14 px), высота — полная высота контейнера.
 * Дети занимают назначенные ячейки независимо от своих preferred/min размеров.
 */
public final class DockedColumnsLayout implements LayoutManager {

    private final IntFunction<ColorPickerLayoutState.Widths> widthsProvider;

    /** Автоматическая политика ширин {@link ColorPickerLayoutState#widths} без перегородки. */
    public DockedColumnsLayout() {
        this(null);
    }

    /**
     * Раскладка с внешним поставщиком ширин (перегородка/стартовый экранный режим): поставщик получает
     * фактическую ширину контейнера и возвращает ячейки; null — авто-политика.
     */
    public DockedColumnsLayout(IntFunction<ColorPickerLayoutState.Widths> widthsProvider) {
        this.widthsProvider = widthsProvider;
    }

    @Override
    public void addLayoutComponent(String name, Component comp) {
    }

    @Override
    public void removeLayoutComponent(Component comp) {
    }

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        int height = 0;
        for (Component child : parent.getComponents()) {
            if (child.isVisible()) {
                height = Math.max(height, child.getPreferredSize().height);
            }
        }
        int width = 2 * ColorPickerLayoutState.TABLES_FULL_WIDTH
                + ColorPickerLayoutState.HALF_GAP + 2 * ColorPickerLayoutState.CELL_INSET;
        return new Dimension(width, height);
    }

    @Override
    public Dimension minimumLayoutSize(Container parent) {
        int height = 0;
        for (Component child : parent.getComponents()) {
            if (child.isVisible()) {
                height = Math.max(height, child.getMinimumSize().height);
            }
        }
        return new Dimension(ColorPickerLayoutState.DOCKED_MIN_WIDTH, height);
    }

    @Override
    public void layoutContainer(Container parent) {
        Component[] children = parent.getComponents();
        if (children.length < 2) {
            return;
        }
        int width = Math.max(1, parent.getWidth());
        int height = Math.max(1, parent.getHeight());
        ColorPickerLayoutState.Widths widths = widthsProvider != null
                ? widthsProvider.apply(width)
                : ColorPickerLayoutState.widths(true, width);
        Component left = children[0];
        if (children.length >= 3) {
            Component divider = children[1];
            Component right = children[2];
            left.setBounds(0, 0, widths.leftCell(), height);
            divider.setBounds(widths.leftCell(), 0, ColorPickerLayoutState.HALF_GAP, height);
            right.setBounds(widths.leftCell() + ColorPickerLayoutState.HALF_GAP, 0,
                    widths.rightCell(), height);
        } else {
            Component right = children[1];
            left.setBounds(0, 0, widths.leftCell(), height);
            right.setBounds(widths.leftCell() + ColorPickerLayoutState.HALF_GAP, 0,
                    widths.rightCell(), height);
        }
    }
}
