package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.presentation.controller.RussianPlural;
import ru.macstudio.colorpicker.presentation.controller.StatusMessage;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/** Нижняя строка статуса: слева сообщение (цвет по уровню), справа сводка цикла. */
public final class StatusBarPanel extends JPanel {

    private final JLabel statusLabel;
    private final JLabel statusCycleLabel;

    public StatusBarPanel() {
        super(new BorderLayout(12, 0));
        setBackground(UiTheme.BG_DEEP);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.BORDER),
                BorderFactory.createEmptyBorder(7, 18, 7, 18)));
        statusLabel = new JLabel(" ");
        statusLabel.setFont(UiTheme.font(Font.PLAIN, 12));
        statusLabel.setForeground(UiTheme.TEXT_SOFT);
        statusCycleLabel = new JLabel(" ");
        statusCycleLabel.setFont(UiTheme.font(Font.BOLD, 12));
        statusCycleLabel.setForeground(UiTheme.CYAN);
        add(statusLabel, BorderLayout.CENTER);
        add(statusCycleLabel, BorderLayout.EAST);
    }

    public void showStatus(StatusMessage status) {
        if (status == null) {
            return;
        }
        Color color = switch (status.level()) {
            case OK -> UiTheme.CYAN;
            case WARN -> UiTheme.CORAL;
            case INFO -> UiTheme.TEXT_SOFT;
        };
        statusLabel.setForeground(color);
        statusLabel.setText(status.text());
        statusLabel.setToolTipText(status.text());
    }

    public void showCycle(boolean fallback, int cycleLength) {
        if (fallback) {
            statusCycleLabel.setText("Цикл: резервный — цвет роли «Нижняя подсветка» для всех 44 окон");
            statusCycleLabel.setForeground(UiTheme.mix(UiTheme.CORAL, Color.WHITE, 0.25));
        } else {
            statusCycleLabel.setText("Цикл: " + cycleLength + " " + RussianPlural.colorsWord(cycleLength)
                    + " · окно N → цвет[(N−1) mod " + cycleLength + "]");
            statusCycleLabel.setForeground(UiTheme.CYAN);
        }
    }
}
