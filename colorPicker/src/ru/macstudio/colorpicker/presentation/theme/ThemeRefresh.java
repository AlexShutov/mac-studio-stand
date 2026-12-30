package ru.macstudio.colorpicker.presentation.theme;

import java.awt.Component;
import java.awt.Container;

/** Рекурсивный один проход по дереву компонентов: вызывает ThemeAware.applyTheme(); без static state. */
public final class ThemeRefresh {
    private ThemeRefresh() {
    }

    public static void apply(Component root) {
        if (root == null) {
            return;
        }
        if (root instanceof ThemeAware aware) {
            aware.applyTheme();
        }
        if (root instanceof Container container) {
            Component[] children = container.getComponents();
            for (Component child : children) {
                apply(child);
            }
        }
    }
}
