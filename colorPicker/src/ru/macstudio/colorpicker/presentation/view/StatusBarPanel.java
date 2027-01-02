package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.presentation.controller.StatusMessage;
import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/** Нижняя строка статуса: сообщение слева (цвет по уровню). */
public final class StatusBarPanel extends JPanel implements ThemeAware {

    private final JLabel statusLabel;
    private StatusMessage lastStatus;

    public StatusBarPanel() {
        super(new BorderLayout(12, 0));
        setBackground(UiTheme.bgDeep());
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(7, 18, 7, 18)));
        statusLabel = new JLabel(" ");
        statusLabel.setFont(UiTheme.font(Font.PLAIN, 12));
        statusLabel.setForeground(UiTheme.textSoft());
        add(statusLabel, BorderLayout.CENTER);
    }

    public void showStatus(StatusMessage status) {
        if (status == null) {
            return;
        }
        lastStatus = status;
        applyStatusColors();
        statusLabel.setText(status.text());
        statusLabel.setToolTipText(status.text());
    }

    private void applyStatusColors() {
        Color color = lastStatus == null ? UiTheme.textSoft() : switch (lastStatus.level()) {
            case OK -> UiTheme.cyan();
            case WARN -> UiTheme.coral();
            case INFO -> UiTheme.textSoft();
        };
        statusLabel.setForeground(color);
    }

    /** Переустановка фона, границы и цвета статуса после смены темы. */
    public void applyTheme() {
        setBackground(UiTheme.bgDeep());
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(7, 18, 7, 18)));
        applyStatusColors();
        repaint();
    }
}
