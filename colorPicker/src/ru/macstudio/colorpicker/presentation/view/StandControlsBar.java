package ru.macstudio.colorpicker.presentation.view;

import java.awt.FlowLayout;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.presentation.controller.StandCommand;
import ru.macstudio.colorpicker.presentation.controller.StandControlButton;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StandRotationState;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/** Панель кнопок поверх кадра: «Остановить/Продолжить», «Влево», «Вправо», «Отстыковать/Пристыковать». */
public final class StandControlsBar extends JPanel {
    private final JButton toggle = new JButton("Остановить");
    private final JButton left = new JButton("Влево");
    private final JButton right = new JButton("Вправо");
    private final JButton dock = new JButton("Отстыковать");

    public StandControlsBar(StandRenderPanel panel, Runnable onDockToggle) {
        setOpaque(true);
        setBackground(UiTheme.alpha(UiTheme.SURFACE_RAISED, 210));
        setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        setLayout(new FlowLayout(FlowLayout.CENTER, 8, 0));
        add(toggle);
        add(left);
        add(right);
        add(dock);
        toggle.setToolTipText("Остановить или продолжить автоматическое вращение");
        left.setToolTipText("Во время вращения — направление влево; в остановке — повернуть на 5° влево");
        right.setToolTipText("Во время вращения — направление вправо; в остановке — повернуть на 5° вправо");
        dock.setToolTipText("Показывать визуализацию в отдельном окне или во вкладке");
        toggle.addActionListener(e -> send(panel, StandControlButton.TOGGLE_ROTATION));
        left.addActionListener(e -> send(panel, StandControlButton.LEFT));
        right.addActionListener(e -> send(panel, StandControlButton.RIGHT));
        dock.addActionListener(e -> onDockToggle.run());
        panel.addStateListener(this::applyState);
    }

    public void setDocked(boolean docked) {
        dock.setText(docked ? "Отстыковать" : "Пристыковать");
    }

    private void applyState(StandRotationState state) {
        toggle.setText(state.rotating() ? "Остановить" : "Продолжить");
    }

    private static void send(StandRenderPanel panel, StandControlButton button) {
        StandCommand command = StandRenderViewState.commandFor(button, panel.rotationState());
        if (command != null && panel.engine() != null) {
            panel.engine().send(command);
        }
    }
}
