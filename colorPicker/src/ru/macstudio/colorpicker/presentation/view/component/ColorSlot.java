package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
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
import ru.macstudio.colorpicker.domain.model.MainColorRole;
import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/**
 * Один слот цвета в карточке выбранных цветов: основной слот роли {@link MainColorRole}
 * (64×44 с глифом роли), второстепенный (64×44) или пустой (новый цвет, 64×44).
 * В одном классе сосредоточены отрисовка состояния (цвет, глиф роли, выделение светло-синей
 * ICE-обводкой, hover, split pending-состояние пустого слота) и механизмы выбора:
 * ЛКМ, Enter/Space, Esc, ПКМ-меню перемещения/удаления для второстепенных слотов.
 */
public final class ColorSlot extends JComponent implements ThemeAware {

    public enum Kind { MAIN, SECONDARY, EMPTY }

    /** Размеры слота (основные роли и второстепенные слоты одинакового размера). */
    public static final int SMALL_W = 64;
    public static final int SMALL_H = 44;
    /** Ролевой основной слот теперь 64×44 (прежняя одиночная big-семантика 96×66 заменена). */
    public static final int MAIN_W = SMALL_W;
    public static final int MAIN_H = SMALL_H;

    private final Kind kind;
    private final MainColorRole mainRole;
    private final int index;
    private final int total;
    private AppColor color;
    private Runnable onClick;
    private Runnable onCommit;
    private Runnable onCancel;
    private Runnable onMoveUp;
    private Runnable onMoveDown;
    private Runnable onRemove;
    private boolean selected;
    private boolean pending;
    private boolean hover;
    private final ClickGesture click = new ClickGesture();

    private ColorSlot(Kind kind, MainColorRole mainRole, int index, int total, AppColor color, Runnable onClick,
                      Runnable onCommit, Runnable onCancel,
                      Runnable onMoveUp, Runnable onMoveDown, Runnable onRemove) {
        this.kind = kind;
        this.mainRole = mainRole;
        this.index = index;
        this.total = total;
        this.color = color;
        this.onClick = onClick;
        this.onCommit = onCommit;
        this.onCancel = onCancel;
        this.onMoveUp = onMoveUp;
        this.onMoveDown = onMoveDown;
        this.onRemove = onRemove;

        setPreferredSize(new Dimension(SMALL_W, SMALL_H));
        setMinimumSize(new Dimension(SMALL_W, SMALL_H));
        setMaximumSize(new Dimension(SMALL_W, SMALL_H));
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
            public void mousePressed(MouseEvent e) {
                click.pressed(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (click.released(e)) {
                    activate(click.pressX());
                }
            }
        };
        addMouseListener(mouse);

        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "activate");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "activate");
        getActionMap().put("activate", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                activateKeyboard();
            }
        });
        if (kind == Kind.EMPTY) {
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
            getActionMap().put("cancel", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (pending && onCancel != null) {
                        onCancel.run();
                    }
                }
            });
        }
        if (kind == Kind.SECONDARY) {
            installSecondaryMenu();
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "remove");
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0), "remove");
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

    /** Основной слот роли: цвет роли, глиф роли и выбор MAIN(role). */
    public static ColorSlot main(MainColorRole role, AppColor color, Runnable onClick) {
        if (role == null) {
            throw new IllegalArgumentException("Роль основного слота не задана");
        }
        return new ColorSlot(Kind.MAIN, role, -1, 0, color, onClick, null, null, null, null, null);
    }

    public static ColorSlot secondary(int index, int total, AppColor color, Runnable onSelect,
                                      Runnable onMoveUp, Runnable onMoveDown, Runnable onRemove) {
        return new ColorSlot(Kind.SECONDARY, null, index, total, color, onSelect,
                null, null, onMoveUp, onMoveDown, onRemove);
    }

    /** Пустой слот: клик в покое — выбрать новый цвет; pending — левая половина коммит, правая отмена. */
    public static ColorSlot empty(Runnable onSelect, Runnable onCommit, Runnable onCancel) {
        return new ColorSlot(Kind.EMPTY, null, -1, 0, null, onSelect, onCommit, onCancel, null, null, null);
    }

    public Kind kind() {
        return kind;
    }

    /** Роль основного слота; null для SECONDARY/EMPTY. */
    public MainColorRole mainRole() {
        return kind == Kind.MAIN ? mainRole : null;
    }

    public boolean isEmpty() {
        return kind == Kind.EMPTY;
    }

    public boolean isPending() {
        return pending;
    }

    /** Hit-test половин пустого pending-слота: левая x < width/2 (цветная), правая x >= width/2. */
    public boolean isLeftHalf(int x) {
        return x < getWidth() / 2;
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

    /** Состояние последнего пустого слота: idle (active=false) или pending (active=true, цвет). */
    public void setPending(boolean active, AppColor pendingColor) {
        if (kind != Kind.EMPTY) {
            return;
        }
        boolean sameColor = active && pendingColor != null && this.color != null
                && this.color.sameRgb(pendingColor);
        boolean changed = pending != active || (active && !sameColor) || (!active && this.color != null);
        pending = active;
        selected = active;
        color = active ? pendingColor : null;
        if (changed) {
            updateTooltip();
            repaint();
        }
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

    /** Enter/Space: для пустого слота в покое — выбрать новый цвет, в pending — добавить (commit). */
    private void activateKeyboard() {
        requestFocusInWindow();
        if (kind == Kind.EMPTY) {
            if (pending) {
                if (onCommit != null) {
                    onCommit.run();
                }
            } else if (onClick != null) {
                onClick.run();
            }
            return;
        }
        if (onClick != null) {
            onClick.run();
        }
    }

    private void activate(int x) {
        requestFocusInWindow();
        if (kind == Kind.EMPTY) {
            if (pending) {
                if (isLeftHalf(x)) {
                    if (onCommit != null) {
                        onCommit.run();
                    }
                } else if (onCancel != null) {
                    onCancel.run();
                }
            } else if (onClick != null) {
                onClick.run();
            }
            return;
        }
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
            if (pending) {
                String info = color == null ? "" : color.fullLabel() + " · " + color.hex() + " · RGB " + color.rgbText() + "<br>";
                html = "<html><b>Новый цвет</b><br>" + info
                        + "<span style='color:"+UiTheme.hex(UiTheme.textMuted())+"'>ЛКМ по левой половине или Enter/Space — добавить цвет в список и выделить его<br>"
                        + "ЛКМ по правой половине или Esc — отменить выбор</span></html>";
            } else {
                html = "<html><b>Новый цвет</b><br><span style='color:"+UiTheme.hex(UiTheme.textMuted())+"'>"
                        + "ЛКМ — выбрать новый цвет (пикер покажет цвет предыдущего элемента или активной роли; в список пока не добавляется)</span></html>";
            }
        } else if (kind == Kind.MAIN) {
            String glyph = mainRole == null ? "" : mainRole.glyph();
            String roleTitle = mainRole == null ? "Основной цвет" : mainRole.title();
            String colorInfo = color == null ? ""
                    : color.fullLabel() + " · " + color.hex() + "<br>RGB " + color.rgbText() + "<br>";
            html = "<html><b>" + glyph + " · " + roleTitle + "</b><br>" + colorInfo
                    + "<span style='color:"+UiTheme.hex(UiTheme.textMuted())+"'>Основная роль · ЛКМ — выделить для правки в пикере</span></html>";
        } else {
            html = "<html><b>Позиция " + (index + 1) + " из " + total + "</b><br>"
                    + color.fullLabel() + " · " + color.hex() + "<br>RGB " + color.rgbText()
                    + "<br><span style='color:"+UiTheme.hex(UiTheme.textMuted())+"'>ЛКМ — выделить для правки в пикере · "
                    + "ПКМ — переместить / удалить · Del или Backspace — удалить</span></html>";
        }
        setToolTipText(html);
    }

    /** Переустановка тематизированного тултипа после смены темы (цвета только из токенов). */
    public void applyTheme() {
        updateTooltip();
        repaint();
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

    private static double paintScale(int w, int h) {
        return Math.max(0.5, Math.min(1.0, Math.min(w / (double) SMALL_W, h / (double) SMALL_H)));
    }

    private void paintColor(Graphics2D g2, int w, int h) {
        double scale = paintScale(w, h);
        int inset = Math.max(2, (int) Math.round(4 * scale));
        double radius = Math.max(4.0, 9 * scale);
        PaintUtils.paintSwatch(g2, inset, inset, Math.max(1, w - 2 * inset), Math.max(1, h - 2 * inset),
                radius, UiTheme.awt(color), false);
        if (kind == Kind.MAIN) {
            paintRoleGlyph(g2, w, h);
        }
        if (selected) {
            PaintUtils.paintSelectionOutline(g2, 1.5, 1.5, Math.max(1, w - 3), Math.max(1, h - 3), radius + 2);
        } else if (hover) {
            g2.setColor(UiTheme.alpha(Color.WHITE, 18));
            g2.fill(PaintUtils.rr(inset, inset, Math.max(1, w - 2 * inset), Math.max(1, h - 2 * inset), radius));
        }
    }

    /** Глиф роли по центру слота основного цвета с контрастной тенью для читаемости. */
    private void paintRoleGlyph(Graphics2D g2, int w, int h) {
        if (mainRole == null || color == null) {
            return;
        }
        String glyph = mainRole.glyph();
        int codePoints = glyph.codePointCount(0, glyph.length());
        double scale = paintScale(w, h);
        int size = Math.max(9, (int) Math.round((codePoints > 1 ? 15 : 21) * scale));
        Font font = UiTheme.glyphFont(Font.BOLD, size);
        int maxW = Math.max(8, w - 12);
        while (size > 9 && g2.getFontMetrics(font).stringWidth(glyph) > maxW) {
            size--;
            font = UiTheme.glyphFont(Font.BOLD, size);
        }
        FontMetrics fm = g2.getFontMetrics(font);
        int tw = fm.stringWidth(glyph);
        int x = Math.max(2, (w - tw) / 2);
        int baseline = (h - fm.getHeight()) / 2 + fm.getAscent();
        boolean darkText = color.prefersDarkText();
        g2.setFont(font);
        g2.setColor(darkText ? UiTheme.alpha(Color.WHITE, 140) : UiTheme.alpha(Color.BLACK, 150));
        g2.drawString(glyph, x + 1, baseline + 1);
        g2.setColor(darkText ? UiTheme.onColorDark() : UiTheme.onColorLight());
        g2.drawString(glyph, x, baseline);
    }

    /**
     * Пустой слот: в покое — только полупрозрачный серый фон и обводка (без «+» и заливки цветом);
     * в pending-состоянии — левая половина залита pending-цветом, правая полупрозрачная серая,
     * и весь слот обведён чистой светло-синей ICE-обводкой выделения.
     */
    private void paintEmpty(Graphics2D g2, int w, int h) {
        if (!pending) {
            paintIdleEmpty(g2, w, h);
            return;
        }
        double scale = paintScale(w, h);
        int inset = Math.max(2, (int) Math.round(4 * scale));
        double radius = Math.max(4.0, 9 * scale);
        Shape shape = PaintUtils.rr(inset, inset, Math.max(1, w - 2 * inset), Math.max(1, h - 2 * inset), radius);
        g2.setColor(UiTheme.alpha(UiTheme.slotNeutral(), hover ? 62 : 44));
        g2.fill(shape);
        if (color != null) {
            Graphics2D clip = (Graphics2D) g2.create();
            clip.clip(shape);
            clip.clipRect(0, 0, w / 2, h);
            clip.setColor(UiTheme.awt(color));
            clip.fillRect(0, 0, w / 2, h);
            clip.dispose();
        }
        g2.setColor(UiTheme.alpha(Color.BLACK, 70));
        g2.setStroke(new BasicStroke(1f));
        g2.drawLine(w / 2, inset + 2, w / 2, h - inset - 2);
        if (hover) {
            g2.setColor(UiTheme.alpha(Color.WHITE, 18));
            g2.fill(shape);
        }
        PaintUtils.paintSelectionOutline(g2, 1.5, 1.5, Math.max(1, w - 3), Math.max(1, h - 3), radius + 2);
    }

    private void paintIdleEmpty(Graphics2D g2, int w, int h) {
        double scale = paintScale(w, h);
        int inset = Math.max(2, (int) Math.round(4 * scale));
        double radius = Math.max(4.0, 9 * scale);
        Shape shape = PaintUtils.rr(inset, inset, Math.max(1, w - 2 * inset), Math.max(1, h - 2 * inset), radius);
        g2.setColor(UiTheme.alpha(UiTheme.slotNeutral(), hover ? 62 : 44));
        g2.fill(shape);
        g2.setColor(hover ? UiTheme.alpha(UiTheme.ice(), 200) : UiTheme.alpha(UiTheme.ice(), 135));
        g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(shape);
    }
}
