package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public final class SelectedSwatch extends JComponent {
    private int index;
    private int total;
    private AppColor color;
    private boolean active;
    private boolean hover;

    public SelectedSwatch(int index, int total, AppColor color, Runnable onSelect,
                          Runnable onUp, Runnable onDown, Runnable onRemove) {
        this.index = index;
        this.total = total;
        this.color = color;
        setPreferredSize(new Dimension(SwatchWrapPanel.SWATCH_W, SwatchWrapPanel.SWATCH_H));
        setMinimumSize(new Dimension(SwatchWrapPanel.SWATCH_W, SwatchWrapPanel.SWATCH_H));
        setMaximumSize(new Dimension(SwatchWrapPanel.SWATCH_W, SwatchWrapPanel.SWATCH_H));
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        updateTooltip();

        JPopupMenu menu = new JPopupMenu();
        JMenuItem upItem = new JMenuItem("Переместить раньше");
        upItem.setEnabled(index > 0);
        upItem.addActionListener(e -> {
            if (onUp != null) {
                onUp.run();
            }
        });
        JMenuItem downItem = new JMenuItem("Переместить позже");
        downItem.setEnabled(index < total - 1);
        downItem.addActionListener(e -> {
            if (onDown != null) {
                onDown.run();
            }
        });
        JMenuItem removeItem = new JMenuItem("Удалить");
        removeItem.addActionListener(e -> {
            if (onRemove != null) {
                onRemove.run();
            }
        });
        menu.add(upItem);
        menu.add(downItem);
        menu.addSeparator();
        menu.add(removeItem);
        setComponentPopupMenu(menu);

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
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) {
                    requestFocusInWindow();
                    if (onSelect != null) {
                        onSelect.run();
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
                if (onSelect != null) {
                    onSelect.run();
                }
            }
        });
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "remove");
        getActionMap().put("remove", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (onRemove != null) {
                    onRemove.run();
                }
            }
        });
    }

    public AppColor getColor() {
        return color;
    }

    public void setColor(AppColor color) {
        if (color == null) {
            return;
        }
        this.color = color;
        updateTooltip();
        repaint();
    }

    public void setActive(boolean active) {
        if (this.active != active) {
            this.active = active;
            repaint();
        }
    }

    private void updateTooltip() {
        setToolTipText("<html><b>Позиция " + (index + 1) + " из " + total + "</b><br>"
                + color.fullLabel() + " · " + color.hex() + "<br>RGB " + color.rgbText()
                + "<br><span style='color:#8E7AA6'>ЛКМ — скопировать в текущий цвет · ПКМ — переместить / удалить</span></html>");
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int w = getWidth();
        int h = getHeight();
        int inset = 4;
        double radius = 9;
        PaintUtils.paintSwatch(g2, inset, inset, w - 2 * inset, h - 2 * inset, radius, UiTheme.awt(color), false);
        if (active) {
            PaintUtils.paintSelectionOutline(g2, 1.5, 1.5, w - 3, h - 3, 11);
        } else if (hover) {
            g2.setColor(UiTheme.alpha(Color.WHITE, 18));
            g2.fill(PaintUtils.rr(inset, inset, w - 2 * inset, h - 2 * inset, radius));
        }
        g2.dispose();
    }
}
