package ru.macstudio.colorpicker.presentation.view;

import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.TranslucentButton;

/**
 * Плашка фолбэка в колонке таблиц: полупрозрачные кнопки «Назначение цветов» (если назначение
 * показывается), «Палитра проекта» и «Детали цвета» (только при режиме карточки «Цвет» не FULL).
 * На читаемой ширине кнопки стоят в ряд; когда ряд перестаёт вмещать подписи, плашка
 * перестраивается в вертикальный столбец на всю ширину таблиц. Метрики берутся из
 * {@link ColorPickerLayoutState.ButtonMetrics}.
 */
public final class FallbackButtonsPanel extends CardPanel {

    public enum Kind { ASSIGNMENT, PALETTE, DETAILS }

    private final TranslucentButton assignmentButton;
    private final TranslucentButton paletteButton;
    private final TranslucentButton detailsButton;
    private final List<TranslucentButton> ordered = new ArrayList<>();
    private boolean showDetails;
    private ColorPickerLayoutState.ButtonMetrics metrics = ColorPickerLayoutState.ButtonMetrics.none();

    public FallbackButtonsPanel(boolean allowAssignment, Runnable onAssignment, Runnable onPalette,
                                Runnable onDetails) {
        this(allowAssignment, false, onAssignment, onPalette, onDetails);
    }

    public FallbackButtonsPanel(boolean allowAssignment, boolean showDetails, Runnable onAssignment,
                                Runnable onPalette, Runnable onDetails) {
        super(new GridLayout(1, 1, ColorPickerLayoutState.BUTTON_GAP, 0));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(ColorPickerLayoutState.BUTTON_VERTICAL_INSET,
                ColorPickerLayoutState.BUTTON_SIDE_INSET, ColorPickerLayoutState.BUTTON_VERTICAL_INSET,
                ColorPickerLayoutState.BUTTON_SIDE_INSET));
        this.showDetails = showDetails;
        assignmentButton = allowAssignment ? new TranslucentButton("Назначение цветов", onAssignment) : null;
        paletteButton = new TranslucentButton("Палитра проекта", onPalette);
        detailsButton = new TranslucentButton("Детали цвета", onDetails);
        rebuild();
    }

    /** Включает или убирает кнопку «Детали цвета» из ряда. */
    public void setShowDetails(boolean show) {
        if (showDetails == show) {
            return;
        }
        showDetails = show;
        rebuild();
    }

    private void rebuild() {
        removeAll();
        ordered.clear();
        if (assignmentButton != null) {
            ordered.add(assignmentButton);
        }
        ordered.add(paletteButton);
        if (showDetails) {
            ordered.add(detailsButton);
        }
        for (TranslucentButton button : ordered) {
            add(button);
        }
        applyOrientation();
        revalidate();
        repaint();
    }

    private void applyOrientation() {
        int n = Math.max(1, ordered.size());
        if (metrics.vertical()) {
            setLayout(new GridLayout(n, 1, 0, ColorPickerLayoutState.BUTTON_GAP));
        } else {
            setLayout(new GridLayout(1, n, ColorPickerLayoutState.BUTTON_GAP, 0));
        }
    }

    /** Применяет метрики политики ко всем кнопкам и задаёт высоту плашки pagerH. */
    public void applyMetrics(ColorPickerLayoutState.ButtonMetrics metrics) {
        this.metrics = metrics == null ? ColorPickerLayoutState.ButtonMetrics.none() : metrics;
        if (this.metrics.count() > 0) {
            for (TranslucentButton button : ordered) {
                button.setMetrics(this.metrics.buttonWidth(), this.metrics.buttonHeight(), this.metrics.fontSize());
            }
        }
        applyOrientation();
        revalidate();
        repaint();
    }

    /** true — плашка перестроена в вертикальный столбец кнопок. */
    public boolean isVertical() {
        return metrics.vertical();
    }

    public void setActive(Kind kind, boolean active) {
        TranslucentButton button = button(kind);
        if (button != null) {
            button.setActive(active);
        }
    }

    public boolean isActive(Kind kind) {
        TranslucentButton button = button(kind);
        return button != null && button.isActive();
    }

    public TranslucentButton button(Kind kind) {
        if (kind == Kind.ASSIGNMENT) {
            return assignmentButton;
        }
        if (kind == Kind.PALETTE) {
            return paletteButton;
        }
        return detailsButton;
    }

    /** Подписи кнопок, реально стоящих в ряду слева направо (для проверок состава). */
    public List<TranslucentButton> buttons() {
        return List.copyOf(ordered);
    }

    @Override
    public Dimension getPreferredSize() {
        if (metrics.count() <= 0) {
            return new Dimension(0, 0);
        }
        int width = metrics.vertical()
                ? metrics.buttonWidth() + 2 * ColorPickerLayoutState.BUTTON_SIDE_INSET
                : metrics.count() * metrics.buttonWidth()
                        + ColorPickerLayoutState.BUTTON_GAP * Math.max(0, metrics.count() - 1)
                        + 2 * ColorPickerLayoutState.BUTTON_SIDE_INSET;
        return new Dimension(width, metrics.pagerHeight());
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }
}
