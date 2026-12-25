package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/**
 * Один слот цвета в карточке выбранных цветов: основной (большой), второстепенный (маленький)
 * или пустой (добавление нового цвета). В одном классе сосредоточены отрисовка состояния
 * (цвет, выделение светло-синей обводкой, hover) и механизмы выбора: ЛКМ, Enter/Space,
 * ПКМ-меню перемещения/удаления для второстепенных слотов.
 */
public final class ColorSlot extends JComponent {

    public enum Kind { MAIN, SECONDARY, EMPTY }

    /** Размеры маленького слота списка выбранных цветов. */
    public static final int SMALL_W = 64;
    public static final int SMALL_H = 44;
    /** Основной слот слева ровно в 1.5 раза больше каждого второстепенного (64×44 -> 96×66). */
    public static final int MAIN_W = SMALL_W * 3 / 2;
    public static final int MAIN_H = SMALL_H * 3 / 2;

    private final Kind kind;
    private final int index;
    private final int total;
    private AppColor color;
    private Runnable onClick;
    private Runnable onMoveUp;
    private Runnable onMoveDown;
    private Runnable onRemove;
    private boolean selected;
    private boolean hover;

    private ColorSlot(Kind kind, int index, int total, AppColor color, Runnable onClick,
                      Runnable onMoveUp, Runnable onMoveDown, Runnable onRemove) {
        this.kind = kind;
        this.index = index;
        this.total = total;
        this.color = color;
        this.onClick = onClick;
        this.onMoveUp = onMoveUp;
        this.onMoveDown = onMoveDown;
        this.onRemove = onRemove;

        int w = kind == Kind.MAIN ? MAIN_W : SMALL_W;
        int h = kind == Kind.MAIN ? MAIN_H : SMALL_H;
        setPreferredSize(new Dimension(w, h));
        setMinimumSize(new Dimension(w, h));
        setMaximumSize(new Dimension(w, h));
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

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
                    activate();
                }
            }
        };
        addMouseListener(mouse);

        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "activate");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "activate");
        getActionMap().put("activate", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                activate();
            }
        });
        if (kind == Kind.SECONDARY) {
            installSecondaryMenu();
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "remove");
            getActionMap().put("remove", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (ColorSlot.this.onRemove != null) {
                        ColorSlot.this.onRemove.run();
                    }
                }
            });
        }
        updateTooltip();
    }

    public static ColorSlot main(AppColor color, Runnable onClick) {
        return new ColorSlot(Kind.MAIN, -1, 0, color, onClick, null, null, null);
    }

    public static ColorSlot secondary(int index, int total, AppColor color, Runnable onSelect,
                                      Runnable onMoveUp, Runnable onMoveDown, Runnable onRemove) {
        return new ColorSlot(Kind.SECONDARY, index, total, color, onSelect, onMoveUp, onMoveDown, onRemove);
    }

    public static ColorSlot empty(Runnable onAdd) {
        return new ColorSlot(Kind.EMPTY, -1, 0, null, onAdd, null, null, null);
    }

    public Kind kind() {
        return kind;
    }

    public boolean isEmpty() {
        return kind == Kind.EMPTY;
    }

    public AppColor getColor() {
        return color;
    }

    public void setColor(AppColor color) {
        if (kind == Kind.EMPTY || color == null) {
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

    private void activate() {
        requestFocusInWindow();
        if (onClick != null) {
            onClick.run();
        }
    }

    private void installSecondaryMenu() {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem upItem = new JMenuItem("Переместить раньше");
        upItem.setEnabled(index > 0);
        upItem.addActionListener(e -> {
            if (onMoveUp != null) {
                onMoveUp.run();
            }
        });
        JMenuItem downItem = new JMenuItem("Переместить позже");
        downItem.setEnabled(index < total - 1);
        downItem.addActionListener(e -> {
            if (onMoveDown != null) {
                onMoveDown.run();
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
    }

    private void updateTooltip() {
        String html;
        if (kind == Kind.EMPTY) {
            html = "<html><b>Новый цвет</b><br><span style='color:#8E7AA6'>"
                    + "ЛКМ — добавить основной цвет в набор и выделить новый слот</span></html>";
        } else if (kind == Kind.MAIN) {
            html = "<html><b>Основной цвет</b><br>" + color.fullLabel() + " · " + color.hex()
                    + "<br>RGB " + color.rgbText()
                    + "<br><span style='color:#8E7AA6'>ЛКМ — выделить для правки в пикере</span></html>";
        } else {
            html = "<html><b>Позиция " + (index + 1) + " из " + total + "</b><br>"
                    + color.fullLabel() + " · " + color.hex() + "<br>RGB " + color.rgbText()
                    + "<br><span style='color:#8E7AA6'>ЛКМ — выделить для правки в пикере · "
                    + "ПКМ — переместить / удалить</span></html>";
        }
        setToolTipText(html);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int w = getWidth();
        int h = getHeight();
        if (kind == Kind.EMPTY) {
            paintEmpty(g2, w, h);
        } else {
            paintColor(g2, w, h);
        }
        g2.dispose();
    }

    private void paintColor(Graphics2D g2, int w, int h) {
        boolean big = kind == Kind.MAIN;
        int inset = big ? 6 : 4;
        double radius = big ? 14 : 9;
        PaintUtils.paintSwatch(g2, inset, inset, Math.max(1, w - 2 * inset), Math.max(1, h - 2 * inset),
                radius, UiTheme.awt(color), false);
        if (selected) {
            double outlineInset = big ? 2.6 : 1.5;
            PaintUtils.paintSelectionOutline(g2, outlineInset, outlineInset,
                    Math.max(1, w - 2 * outlineInset), Math.max(1, h - 2 * outlineInset), radius + 2);
        } else if (hover) {
            g2.setColor(UiTheme.alpha(Color.WHITE, 18));
            g2.fill(PaintUtils.rr(inset, inset, Math.max(1, w - 2 * inset), Math.max(1, h - 2 * inset), radius));
        }
    }

    /** Пустой слот: только полупрозрачный серый фон и обводка (без «+» и заливки цветом). */
    private void paintEmpty(Graphics2D g2, int w, int h) {
        int inset = 4;
        double radius = 9;
        Shape shape = PaintUtils.rr(inset, inset, Math.max(1, w - 2 * inset), Math.max(1, h - 2 * inset), radius);
        g2.setColor(new Color(176, 182, 198, hover ? 62 : 44));
        g2.fill(shape);
        g2.setColor(hover ? UiTheme.alpha(UiTheme.ICE, 200) : UiTheme.alpha(UiTheme.ICE, 135));
        g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(shape);
    }
}
