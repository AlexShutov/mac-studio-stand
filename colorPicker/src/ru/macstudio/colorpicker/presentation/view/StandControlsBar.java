package ru.macstudio.colorpicker.presentation.view;

import java.awt.FlowLayout;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.presentation.controller.StandCommand;
import ru.macstudio.colorpicker.presentation.controller.StandControlButton;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StandRotationState;
import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/** Панель кнопок поверх кадра: «Остановить/Продолжить», «Влево», «Вправо», «Отстыковать/Пристыковать», время кадра. */
public final class StandControlsBar extends JPanel implements ThemeAware {
    private final JButton toggle = new JButton("Остановить");
    private final JButton left = new JButton("Влево");
    private final JButton right = new JButton("Вправо");
    private final JButton dock = new JButton("Отстыковать");
    private final JLabel stats = new JLabel("кадр — мс");

    public StandControlsBar(StandRenderPanel panel, Runnable onDockToggle) {
        setOpaque(true);
        setBackground(UiTheme.alpha(UiTheme.surfaceRaised(), 210));
        setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        setLayout(new FlowLayout(FlowLayout.CENTER, 8, 0));
        add(toggle);
        add(left);
        add(right);
        add(dock);
        stats.setFont(UiTheme.font(Font.PLAIN, 11));
        stats.setForeground(UiTheme.textSoft());
        add(stats);
        toggle.setToolTipText("Остановить или продолжить автоматическое вращение");
        left.setToolTipText("Во время вращения — направление влево; в остановке — повернуть на 5° влево");
        right.setToolTipText("Во время вращения — направление вправо; в остановке — повернуть на 5° вправо");
        dock.setToolTipText("Показывать визуализацию в отдельном окне или во вкладке");
        toggle.addActionListener(e -> send(panel, StandControlButton.TOGGLE_ROTATION));
        left.addActionListener(e -> send(panel, StandControlButton.LEFT));
        right.addActionListener(e -> send(panel, StandControlButton.RIGHT));
        dock.addActionListener(e -> onDockToggle.run());
        panel.addStateListener(this::applyState);
        javax.swing.Timer timer = new javax.swing.Timer(500, e -> updateStats(panel));
        timer.setRepeats(true);
        timer.start();
    }

    /** Переустановка фона панели и цвета подписи времени кадра после смены темы. */
    public void applyTheme() {
        setBackground(UiTheme.alpha(UiTheme.surfaceRaised(), 210));
        stats.setForeground(UiTheme.textSoft());
        repaint();
    }

    public void setDocked(boolean docked) {
        dock.setText(docked ? "Отстыковать" : "Пристыковать");
    }

    private void applyState(StandRotationState state) {
        toggle.setText(state.rotating() ? "Остановить" : "Продолжить");
    }

    private void updateStats(StandRenderPanel panel) {
        if (panel.engine() == null) {
            stats.setText("кадр — мс");
            return;
        }
        float ms = panel.engine().frameTimeMs();
        stats.setText(ms <= 0.1f ? "кадр — мс" : String.format(java.util.Locale.ROOT, "кадр %.1f мс", ms));
    }

    private static void send(StandRenderPanel panel, StandControlButton button) {
        StandCommand command = StandRenderViewState.commandFor(button, panel.rotationState());
        if (command != null && panel.engine() != null) {
            panel.engine().send(command);
        }
    }
}
