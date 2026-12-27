package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.function.Consumer;

import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.OverlayLayout;

import ru.macstudio.colorpicker.domain.model.DockState;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.port.DockStateRepository;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState.ClickTarget;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState.Kind;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState.Pick;

/**
 * Панель визуализации в левой половине главного окна: рендер с кнопками либо (когда панель отстыкована)
 * пустой хост — главное окно само сжимается до таблиц цветов, а рендер живёт в отдельном окне.
 * Клик по вырезу превращает в выделение цвета через контроллер.
 */
public final class StandDockHost extends JPanel {
    private final ColorPickerController controller;
    private final StandRenderPanel panel;
    private final StandControlsBar controls;
    private final JPanel view = new JPanel();
    private final JDialog window;
    private final DockStateRepository repository;
    private boolean docked = true;
    private Runnable onDockChanged;
    private Consumer<Integer> onPickId;

    public StandDockHost(StandGeometry geometry, ColorPickerController controller, ColorPickerViewModel vm,
                         DockStateRepository repository, Frame owner) {
        super(new BorderLayout());
        this.controller = controller;
        this.repository = repository;
        setOpaque(false);
        String reason = geometry == null ? "Модель подставки не найдена (assets/stand.bin)" : null;
        panel = new StandRenderPanel(geometry, reason, this::deliverPick);
        panel.update(vm);
        if (panel.engine() == null) {
            controls = null;
            window = null;
            add(panel, BorderLayout.CENTER);
            return;
        }
        controls = new StandControlsBar(panel, this::toggleDock);
        view.setLayout(new OverlayLayout(view));
        view.setOpaque(false);
        panel.setAlignmentX(0.5f);
        panel.setAlignmentY(1.0f);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        controls.setAlignmentX(0.5f);
        controls.setAlignmentY(1.0f);
        controls.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        view.add(controls);
        view.add(panel);
        add(view, BorderLayout.CENTER);
        window = new JDialog(owner, "Mac Studio · Визуализация", false);
        window.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        window.setMinimumSize(new Dimension(480, 360));
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                dock();
            }
        });
        restore();
    }

    /** Уведомление главного окна о смене пристыковки (после того как состояние и содержимое обновлены). */
    public void setOnDockChanged(Runnable listener) {
        this.onDockChanged = listener;
    }

    /** Подписка на исходный id клика по 3D (окно 2..45, знак 46..49, корпус 1, фон 0 и т. п.). */
    public void setOnPickId(Consumer<Integer> listener) {
        this.onPickId = listener;
    }

    /** Клик по 3D: сначала выбор цвета как раньше (для NONE — ничего), затем сообщение исходного id. */
    public void deliverPick(Pick pick) {
        select(controller, pick.target());
        if (onPickId != null) {
            onPickId.accept(pick.id());
        }
    }

    public boolean isDocked() {
        return docked;
    }

    public void toggleDock() {
        if (docked) {
            undock();
        } else {
            dock();
        }
    }

    /** false — панель не видна (свёрнуто окно): кадры не рисуются. */
    public void setActive(boolean value) {
        if (window != null && !docked) {
            panel.setActive(window.isVisible());
        } else {
            panel.setActive(value);
        }
    }

    public void update(ColorPickerViewModel vm) {
        panel.update(vm);
    }

    /** Только при закрытии приложения. */
    public void dispose() {
        persist();
        if (window != null) {
            window.setVisible(false);
            window.dispose();
        }
        panel.dispose();
    }

    private void undock() {
        if (!docked || window == null) {
            return;
        }
        DockState saved = repository.load().orElse(null);
        remove(view);
        window.add(view, BorderLayout.CENTER);
        view.setVisible(true);
        window.setSize(saved == null ? 960 : Math.max(480, saved.width()),
                saved == null ? 640 : Math.max(360, saved.height()));
        window.setLocationRelativeTo(null);
        window.setVisible(true);
        docked = false;
        controls.setDocked(false);
        panel.setActive(true);
        notifyDockChanged();
        revalidate();
        repaint();
    }

    private void dock() {
        if (docked || window == null) {
            return;
        }
        window.setVisible(false);
        window.remove(view);
        docked = true;
        add(view, BorderLayout.CENTER);
        controls.setDocked(true);
        panel.setActive(true);
        persist();
        notifyDockChanged();
        revalidate();
        repaint();
    }

    private void notifyDockChanged() {
        if (onDockChanged != null) {
            onDockChanged.run();
        }
    }

    private void restore() {
        DockState saved = repository.load().orElse(null);
        if (saved != null && !saved.docked()) {
            undock();
            window.setLocation(saved.x(), saved.y());
        }
    }

    private void persist() {
        if (window != null) {
            repository.save(new DockState(docked, window.getX(), window.getY(), window.getWidth(),
                    window.getHeight()));
        }
    }

    private static void select(ColorPickerController controller, ClickTarget target) {
        if (target.kind() == Kind.MAIN) {
            controller.onMainSwatchClicked(target.role());
        } else if (target.kind() == Kind.SMALL) {
            controller.onSelectedSwatchClicked(target.colorIndex());
        }
    }
}
