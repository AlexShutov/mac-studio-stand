package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public final class BigSwatch extends JComponent {
    private AppColor color;
    private Runnable onClick;
    private boolean selected;
    private boolean hover;

    public BigSwatch(AppColor color) {
        this.color = color;
        setPreferredSize(new Dimension(SwatchWrapPanel.BIG_W, SwatchWrapPanel.BIG_H));
        setMinimumSize(new Dimension(SwatchWrapPanel.BIG_W, SwatchWrapPanel.BIG_H));
        setMaximumSize(new Dimension(SwatchWrapPanel.BIG_W, SwatchWrapPanel.BIG_H));
        setFocusable(true);
        setToolTipText(null);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hover = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = false;
                repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) {
                    requestFocusInWindow();
                    if (onClick != null) {
                        onClick.run();
                    }
                }
            }
        });
        updateTooltip();
    }

    public void setOnClick(Runnable handler) {
        this.onClick = handler;
        setCursor(handler == null ? Cursor.getDefaultCursor()
                : Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        updateTooltip();
    }

    public void setColor(AppColor color) {
        if (color == null) {
            return;
        }
        this.color = color;
        updateTooltip();
        repaint();
    }

    public void setSelected(boolean selected) {
        if (this.selected != selected) {
            this.selected = selected;
            repaint();
        }
    }

    public boolean isSelected() {
        return selected;
    }

    private void updateTooltip() {
        String base = color == null ? "" : "<b>Текущий цвет</b><br>" + color.fullLabel() + " · "
                + color.hex() + "<br>RGB " + color.rgbText();
        String hint = onClick == null ? ""
                : "<br><span style='color:#8E7AA6'>ЛКМ — выделить основной цвет</span>";
        setToolTipText(base.isEmpty() && hint.isEmpty() ? null : "<html>" + base + hint + "</html>");
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int w = getWidth();
        int h = getHeight();
        int inset = 6;
        double radius = 14;
        if (color != null) {
            PaintUtils.paintSwatch(g2, inset, inset, Math.max(1, w - 2 * inset), Math.max(1, h - 2 * inset),
                    radius, UiTheme.awt(color), false);
        }
        if (selected) {
            PaintUtils.paintSelectionOutline(g2, 2.6, 2.6, w - 5.2, h - 5.2, 16);
        } else if (hover) {
            g2.setColor(UiTheme.alpha(Color.WHITE, 18));
            g2.fill(PaintUtils.rr(inset, inset, Math.max(1, w - 2 * inset), Math.max(1, h - 2 * inset), radius));
        }
        g2.dispose();
    }
}
