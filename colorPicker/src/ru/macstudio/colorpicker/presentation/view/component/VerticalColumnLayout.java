package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;

/**
 * Вертикальная колонка карточек: каждая карточка занимает всю ширину контейнера и свою
 * preferred-высоту, между ними фиксированный зазор; лишняя высота остаётся внизу.
 * Preferred-размеры считаются суммой preferred-размеров детей (не зависят от текущей
 * растянутой раскладки), поэтому минимум окна стабилен при изменении размеров.
 */
public final class VerticalColumnLayout implements LayoutManager {
    private int gap;

    public VerticalColumnLayout(int gap) {
        this.gap = Math.max(0, gap);
    }

    /** Изменение зазора между карточками (уплотнение стартового режима). */
    public void setGap(int gap) {
        this.gap = Math.max(0, gap);
    }

    public int gap() {
        return gap;
    }

    @Override
    public void addLayoutComponent(String name, Component comp) {
    }

    @Override
    public void removeLayoutComponent(Component comp) {
    }

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        return columnSize(parent, true);
    }

    @Override
    public Dimension minimumLayoutSize(Container parent) {
        return columnSize(parent, false);
    }

    private Dimension columnSize(Container parent, boolean preferred) {
        Insets in = parent.getInsets();
        int width = 0;
        int height = 0;
        int count = 0;
        for (Component child : parent.getComponents()) {
            if (!child.isVisible()) {
                continue;
            }
            Dimension size = preferred ? child.getPreferredSize() : child.getMinimumSize();
            width = Math.max(width, size.width);
            height += size.height;
            count++;
        }
        height += gap * Math.max(0, count - 1);
        return new Dimension(width + in.left + in.right, height + in.top + in.bottom);
    }

    @Override
    public void layoutContainer(Container parent) {
        Insets in = parent.getInsets();
        int width = Math.max(0, parent.getWidth() - in.left - in.right);
        int y = in.top;
        for (Component child : parent.getComponents()) {
            if (!child.isVisible()) {
                continue;
            }
            int height = child.getPreferredSize().height;
            child.setBounds(in.left, y, width, height);
            y += height + gap;
        }
    }
}
