package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;

/**
 * Общая стратегия замера preferred-высоты контейнера при заданной ширине: временный размер,
 * рекурсивная раскладка дерева и чтение preferred height без изменения видимости и конечного размера.
 */
public final class PreferredHeightStrategy {
    private PreferredHeightStrategy() {
    }

    /** Высота контейнера при ширине width; исходный размер восстанавливается после замера. */
    public static int measure(Container root, int width) {
        Dimension old = root.getSize();
        root.setSize(Math.max(1, width), Math.max(100, old.height > 0 ? old.height : 600));
        try {
            layoutTree(root);
            return root.getPreferredSize().height;
        } finally {
            root.setSize(old);
        }
    }

    private static void layoutTree(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container nested) {
                layoutTree(nested);
            }
        }
    }
}
