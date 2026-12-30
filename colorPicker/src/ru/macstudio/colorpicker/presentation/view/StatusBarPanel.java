package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.presentation.controller.RussianPlural;
import ru.macstudio.colorpicker.presentation.controller.StatusMessage;
import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/** Нижняя строка статуса: слева сообщение (цвет по уровню), справа сводка цикла. */
public final class StatusBarPanel extends JPanel implements ThemeAware {

    private final JLabel statusLabel;
    private final JLabel statusCycleLabel;
    private StatusMessage lastStatus;
    private boolean hasCycle;
    private boolean lastFallback;
    private int lastCycleLength;

    public StatusBarPanel() {
        super(new BorderLayout(12, 0));
        setBackground(UiTheme.bgDeep());
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(7, 18, 7, 18)));
        statusLabel = new JLabel(" ");
        statusLabel.setFont(UiTheme.font(Font.PLAIN, 12));
        statusLabel.setForeground(UiTheme.textSoft());
        statusCycleLabel = new JLabel(" ");
        statusCycleLabel.setFont(UiTheme.font(Font.BOLD, 12));
        statusCycleLabel.setForeground(UiTheme.cyan());
        add(statusLabel, BorderLayout.CENTER);
        add(statusCycleLabel, BorderLayout.EAST);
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

    public void showCycle(boolean fallback, int cycleLength) {
        hasCycle = true;
        lastFallback = fallback;
        lastCycleLength = cycleLength;
        applyCycleText();
    }

    private void applyCycleText() {
        if (!hasCycle) {
            statusCycleLabel.setForeground(UiTheme.cyan());
            return;
        }
        boolean fallback = lastFallback;
        int cycleLength = lastCycleLength;
        if (fallback) {
            statusCycleLabel.setText("Цикл: резервный — цвет роли «Нижняя подсветка» для всех 44 окон");
            statusCycleLabel.setForeground(UiTheme.mix(UiTheme.coral(), UiTheme.onAccent(), 0.25));
        } else {
            statusCycleLabel.setText("Цикл: " + cycleLength + " " + RussianPlural.colorsWord(cycleLength)
                    + " · окно N → цвет[(N−1) mod " + cycleLength + "]");
            statusCycleLabel.setForeground(UiTheme.cyan());
        }
    }

    /** Переустановка фона, границы и цветов статуса/цикла после смены темы. */
    public void applyTheme() {
        setBackground(UiTheme.bgDeep());
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(7, 18, 7, 18)));
        applyStatusColors();
        applyCycleText();
        repaint();
    }
}
