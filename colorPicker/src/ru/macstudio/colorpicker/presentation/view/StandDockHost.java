package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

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

/**
 * Содержимое вкладки «Визуализация»: панель рендера с кнопками либо заглушка, когда панель отстыкована
 * в отдельное окно. Клик по вырезу превращает в выделение цвета через контроллер.
 */
public final class StandDockHost extends JPanel {
    private final StandRenderPanel panel;
    private final StandControlsBar controls;
    private final JPanel view = new JPanel();
    private final CardLayout cards = new CardLayout();
    private final StandPlaceholderPanel placeholder = new StandPlaceholderPanel();
    private final JDialog window;
    private final DockStateRepository repository;
    private boolean docked = true;

    public StandDockHost(StandGeometry geometry, ColorPickerController controller, ColorPickerViewModel vm,
                         DockStateRepository repository, Frame owner) {
        super(new CardLayout());
        setLayout(cards);
        this.repository = repository;
        setOpaque(false);
        String reason = geometry == null ? "Модель подставки не найдена (assets/stand.bin)" : null;
        panel = new StandRenderPanel(geometry, reason, target -> select(controller, target));
        panel.update(vm);
        placeholder.setText("Визуализация открыта в отдельном окне");
        add(placeholder, "placeholder");
        if (panel.engine() == null) {
            controls = null;
            window = null;
            add(panel, "view");
            cards.show(this, "view");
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
        add(view, "view");
        cards.show(this, "view");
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

    /** false — панель не видна (другая вкладка, свёрнуто окно): кадры не рисуются. */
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
        view.getParent().remove(view);
        window.add(view, BorderLayout.CENTER);
        view.setVisible(true);
        window.setSize(saved == null ? 960 : Math.max(480, saved.width()),
                saved == null ? 640 : Math.max(360, saved.height()));
        window.setLocationRelativeTo(null);
        window.setVisible(true);
        docked = false;
        controls.setDocked(false);
        cards.show(this, "placeholder");
        panel.setActive(true);
        revalidate();
        repaint();
    }

    private void dock() {
        if (docked || window == null) {
            return;
        }
        persist();
        window.setVisible(false);
        window.remove(view);
        docked = true;
        add(view, "view");
        controls.setDocked(true);
        cards.show(this, "view");
        panel.setActive(true);
        revalidate();
        repaint();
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
