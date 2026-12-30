package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public final class PaletteSwatch extends JComponent {
    public static final int WIDTH = ColorSlot.SMALL_W;
    public static final int HEIGHT = ColorSlot.SMALL_H;
    private final AppColor color;
    private final Runnable onClick;
    private boolean hover;
    private boolean selected;
    private final ClickGesture click = new ClickGesture();

    public PaletteSwatch(AppColor color, Runnable onClick) {
        this.color = color;
        this.onClick = onClick;
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setMinimumSize(new Dimension(WIDTH, HEIGHT));
        setMaximumSize(new Dimension(WIDTH, HEIGHT));
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("<html><b>" + color.fullLabel() + "</b><br>RGB " + color.rgbText() + " · "
                + color.hex() + "</html>");
        MouseAdapter mouse = new MouseAdapter() {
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
            public void mousePressed(MouseEvent e) {
                click.pressed(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (click.released(e)) {
                    requestFocusInWindow();
                    if (PaletteSwatch.this.onClick != null) {
                        PaletteSwatch.this.onClick.run();
                    }
                }
            }
        };
        addMouseListener(mouse);
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "activate");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "activate");
        getActionMap().put("activate", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (PaletteSwatch.this.onClick != null) {
                    PaletteSwatch.this.onClick.run();
                }
            }
        });
    }

    public AppColor getColor() {
        return color;
    }

    /** Рамка выделения пресета: внешняя линия ICE 2 px и светлый внутренний кант 1 px (стиль WindowTile). */
    public void setSelected(boolean selected) {
        if (this.selected == selected) {
            return;
        }
        this.selected = selected;
        repaint();
    }

    public boolean isSelected() {
        return selected;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int w = getWidth();
        int h = getHeight();
        if (hover) {
            g2.setColor(UiTheme.alpha(UiTheme.ice(), 60));
            g2.fill(PaintUtils.rr(0.5, 0.5, w - 1, h - 1, 8));
        }
        PaintUtils.paintSwatch(g2, 1, 1, Math.max(1, w - 2), Math.max(1, h - 2), 8, UiTheme.awt(color), hover);
        if (selected) {
            g2.setColor(UiTheme.ice());
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(PaintUtils.rr(1.5, 1.5, w - 3, h - 3, 8));
            g2.setColor(UiTheme.alpha(Color.WHITE, 200));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(PaintUtils.rr(4, 4, w - 8, h - 8, 6));
        }
        g2.dispose();
    }
}
