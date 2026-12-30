package ru.macstudio.colorpicker.presentation.view;

import java.awt.GraphicsConfiguration;
import java.awt.Rectangle;

/**
 * Минимальный контракт окна для хостов границ и раскладки: размер, позиция, границы и
 * конфигурация экрана. Реализуется главным окном и позволяет тестировать координацию без JFrame.
 */
public interface WindowShell {
    Rectangle getBounds();

    void setBounds(Rectangle bounds);

    int getWidth();

    int getHeight();

    int getX();

    int getY();

    GraphicsConfiguration getGraphicsConfiguration();
}
