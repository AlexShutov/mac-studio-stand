package ru.macstudio.colorpicker.presentation.view;

import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;

import javax.swing.JLabel;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/** Заглушка: одна строка текста по центру (когда рендер недоступен или панель отстыкована). */
public final class StandPlaceholderPanel extends JPanel {
    private final JLabel label = new JLabel();

    public StandPlaceholderPanel() {
        setOpaque(false);
        setLayout(new GridBagLayout());
        label.setFont(UiTheme.font(Font.PLAIN, 13));
        label.setForeground(UiTheme.TEXT_MUTED);
        add(label, new GridBagConstraints());
    }

    public void setText(String text) {
        label.setText(text == null ? "" : text);
    }
}
