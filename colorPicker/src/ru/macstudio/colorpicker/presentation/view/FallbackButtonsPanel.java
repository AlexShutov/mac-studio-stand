package ru.macstudio.colorpicker.presentation.view;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import net.miginfocom.swing.MigLayout;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.Compressible;
import ru.macstudio.colorpicker.presentation.view.component.TranslucentButton;

/**
 * Плашка фолбэка в колонке таблиц: полупрозрачные кнопки «Назначение цветов» (если назначение
 * показывается), «Палитра проекта» и «Детали цвета» (только при режиме карточки «Цвет» не FULL).
 * На читаемой ширине кнопки стоят в ряд; когда ряд перестаёт вмещать подписи, плашка
 * перестраивается в вертикальный столбец на всю ширину таблиц. Раскладка внутри — MigLayout
 * с динамическими ограничениями ряда/столбца и revalidate; метрики — из политики
 * {@link ColorPickerLayoutState.ButtonMetrics}.
 */
public final class FallbackButtonsPanel extends CardPanel implements Compressible {

    public enum Kind { ASSIGNMENT, PALETTE, DETAILS }

    private final TranslucentButton assignmentButton;
    private final TranslucentButton paletteButton;
    private final TranslucentButton detailsButton;
    private final List<TranslucentButton> ordered = new ArrayList<>();
    private boolean showPaletteButton = true;
    private boolean showAssignmentButton = true;
    private boolean showDetails;
    private ColorPickerLayoutState.ButtonMetrics metrics = ColorPickerLayoutState.ButtonMetrics.none();
    private boolean verticalColumn;

    public FallbackButtonsPanel(boolean allowAssignment, Runnable onAssignment, Runnable onPalette,
                                Runnable onDetails) {
        this(allowAssignment, false, onAssignment, onPalette, onDetails);
    }

    public FallbackButtonsPanel(boolean allowAssignment, boolean showDetails, Runnable onAssignment,
                                Runnable onPalette, Runnable onDetails) {
        super(new MigLayout("insets 0"));
        setOpaque(false);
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

    /** Показывает/скрывает кнопку палитры в плашке (палитра сворачивается первой). */
    public void setShowPaletteButton(boolean show) {
        if (showPaletteButton == show) {
            return;
        }
        showPaletteButton = show;
        rebuild();
    }

    /** Показывает/скрывает кнопку назначения (появляется только когда свёрнута карточка назначения). */
    public void setShowAssignmentButton(boolean show) {
        if (showAssignmentButton == show) {
            return;
        }
        showAssignmentButton = show;
        rebuild();
    }

    private void rebuild() {
        removeAll();
        ordered.clear();
        if (assignmentButton != null && showAssignmentButton) {
            ordered.add(assignmentButton);
        }
        if (showPaletteButton) {
            ordered.add(paletteButton);
        }
        if (showDetails) {
            ordered.add(detailsButton);
        }
        applyOrientation();
        revalidateOnEdt();
        repaint();
    }

    private static String repeat(String token, int count, int gap) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                sb.append(gap);
            }
            sb.append(token);
        }
        return sb.toString();
    }

    private void applyOrientation() {
        int n = Math.max(1, ordered.size());
        int bh = metrics.buttonHeight() > 0 ? metrics.buttonHeight() : ColorPickerLayoutState.BUTTON_H_MIN;
        String cols;
        String rows;
        if (verticalColumn) {
            cols = "[grow, fill]";
            rows = repeat("[" + bh + "!]", n, ColorPickerLayoutState.BUTTON_GAP);
        } else {
            cols = repeat("[grow, fill]", n, ColorPickerLayoutState.BUTTON_GAP);
            rows = "[" + bh + "!]";
        }
        removeAll();
        setLayout(new MigLayout("insets " + ColorPickerLayoutState.BUTTON_VERTICAL_INSET + " "
                + ColorPickerLayoutState.BUTTON_SIDE_INSET + ", fillx"
                + (verticalColumn ? ", filly, wrap 1" : ""), cols, rows));
        for (TranslucentButton button : ordered) {
            add(button, "grow");
        }
    }

    private void revalidateOnEdt() {
        if (SwingUtilities.isEventDispatchThread()) {
            revalidate();
        } else {
            revalidate();
            SwingUtilities.invokeLater(this::revalidate);
        }
    }

    /** Применяет метрики политики ко всем видимым кнопкам плашки и задаёт высоту pagerH. */
    public void applyMetrics(ColorPickerLayoutState.ButtonMetrics metrics) {
        this.metrics = metrics == null ? ColorPickerLayoutState.ButtonMetrics.none() : metrics;
        verticalColumn = this.metrics.vertical();
        if (this.metrics.count() > 0) {
            for (TranslucentButton button : ordered) {
                button.setMetrics(this.metrics.buttonWidth(), this.metrics.buttonHeight(), this.metrics.fontSize());
            }
        }
        applyOrientation();
        revalidateOnEdt();
        repaint();
    }

    /** true — плашка перестроена в вертикальный столбец кнопок. */
    public boolean isVertical() {
        return verticalColumn;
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
        int width = verticalColumn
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

    @Override
    public int freeReserve(Axis axis) {
        return 0;
    }

    @Override
    public int nextStepRelease(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            if (verticalColumn || metrics.count() <= 1) {
                return 0;
            }
            int row = metrics.count() * metrics.buttonWidth()
                    + ColorPickerLayoutState.BUTTON_GAP * (metrics.count() - 1);
            int col = metrics.buttonWidth();
            return Math.max(1, row - col);
        }
        return isVisible() && metrics.count() > 0 ? metrics.pagerHeight() : 0;
    }

    @Override
    public int applyNextStep(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            if (verticalColumn || metrics.count() <= 1) {
                return 0;
            }
            int released = nextStepRelease(Axis.HORIZONTAL);
            verticalColumn = true;
            applyOrientation();
            revalidateOnEdt();
            repaint();
            return released;
        }
        if (!isVisible() || metrics.count() <= 0) {
            return 0;
        }
        int released = metrics.pagerHeight();
        setVisible(false);
        return released;
    }

    @Override
    public int restoreStep(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            if (!verticalColumn || metrics.count() <= 0) {
                return 0;
            }
            int row = metrics.count() * metrics.buttonWidth()
                    + ColorPickerLayoutState.BUTTON_GAP * (metrics.count() - 1);
            int col = metrics.buttonWidth();
            verticalColumn = false;
            applyOrientation();
            revalidateOnEdt();
            repaint();
            return Math.max(1, row - col);
        }
        if (isVisible() || metrics.count() <= 0) {
            return 0;
        }
        int occupied = metrics.pagerHeight();
        setVisible(true);
        return occupied;
    }

    @Override
    public boolean isDegraded(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            return verticalColumn && metrics.count() > 0;
        }
        return !isVisible();
    }

    @Override
    public int degradedLevel(Axis axis) {
        return isDegraded(axis) ? 1 : 0;
    }
}
