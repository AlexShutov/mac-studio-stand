package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;

import javax.swing.JPanel;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/**
 * Вертикальная перегородка между 3D-визуализацией и таблицами: тонкая линия по центру
 * с ручкой-захватом посередине; перетаскивание влево-вправо меняет ширину левой ячейки,
 * вызывая {@code onDrag} (возвращает фактическую прижатую позицию) и {@code onCommit} при отпускании.
 */
public final class SplitDivider extends JPanel implements ThemeAware {

    private static final int HANDLE_WIDTH = 4;
    private static final int HANDLE_HEIGHT = 34;

    private final IntUnaryOperator onDrag;
    private final IntConsumer onCommit;
    private boolean hovered;
    private boolean dragging;
    private int grabOffset;
    private int lastLeftCell = -1;

    public SplitDivider(IntUnaryOperator onDrag, IntConsumer onCommit) {
        this.onDrag = onDrag;
        this.onCommit = onCommit;
        setOpaque(false);
        setPreferredSize(new Dimension(ColorPickerLayoutState.HALF_GAP, 10));
        setMinimumSize(new Dimension(ColorPickerLayoutState.HALF_GAP, 10));
        setMaximumSize(new Dimension(ColorPickerLayoutState.HALF_GAP, Integer.MAX_VALUE));
        setCursor(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));
        setToolTipText("Потяните влево-вправо, чтобы изменить ширину визуализации и таблиц");
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getButton() != MouseEvent.BUTTON1) {
                    return;
                }
                dragging = true;
                grabOffset = e.getX();
                lastLeftCell = -1;
                repaint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (!dragging || onDrag == null) {
                    return;
                }
                int proposed = getX() + e.getX() - grabOffset;
                lastLeftCell = onDrag.applyAsInt(proposed);
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (!dragging) {
                    return;
                }
                dragging = false;
                if (lastLeftCell > 0 && onCommit != null) {
                    onCommit.accept(lastLeftCell);
                }
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    /** Активность перетаскивания или наведения для проверок и отрисовки. */
    public boolean isDragging() {
        return dragging;
    }

    @Override
    public void applyTheme() {
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int cx = getWidth() / 2;
        int h = getHeight();
        boolean active = dragging || hovered;
        int lineAlpha = active ? 150 : 70;
        g2.setColor(UiTheme.alpha(active ? UiTheme.cyan() : UiTheme.textSoft(), lineAlpha));
        g2.fillRect(cx - 1, 0, 2, h);
        int handleH = Math.min(HANDLE_HEIGHT, Math.max(18, h - 16));
        int y = (h - handleH) / 2;
        int x = cx - HANDLE_WIDTH / 2 - 1;
        g2.setColor(UiTheme.alpha(active ? UiTheme.cyan() : UiTheme.textSoft(), active ? 170 : 95));
        g2.fill(PaintUtils.rr(x, y, HANDLE_WIDTH + 2, handleH, 3));
        g2.setColor(UiTheme.alpha(UiTheme.onAccent(), active ? 230 : 150));
        int dots = 3;
        int step = handleH / (dots + 1);
        for (int i = 1; i <= dots; i++) {
            int dy = y + step * i;
            g2.fillRect(cx - 1, dy - 1, 2, 2);
        }
        g2.dispose();
    }
}
