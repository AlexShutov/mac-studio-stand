package ru.macstudio.colorpicker;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** Набор собственных лёгких Swing/Java2D-компонентов в стилистике проекта. */
public final class UiComponents {
    private UiComponents() {
    }

    public static Shape rr(double x, double y, double w, double h, double r) {
        return new RoundRectangle2D.Double(x, y, w, h, r, r);
    }

    /** Свотч с градиентом, бликом и мягким свечением. */
    public static void paintSwatch(Graphics2D g, double x, double y, double w, double h, double radius,
                                   Color color, boolean glow) {
        if (glow) {
            for (int i = 5; i >= 1; i--) {
                g.setColor(UiTheme.alpha(color, 14));
                double d = i * 1.6;
                g.fill(rr(x - d, y - d, w + 2 * d, h + 2 * d, radius + d));
            }
        }
        g.setPaint(new GradientPaint((float) x, (float) y, UiTheme.brighten(color, 0.20),
                (float) (x + w), (float) (y + h), UiTheme.mix(color, Color.BLACK, 0.10)));
        g.fill(rr(x, y, w, h, radius));
        g.setPaint(new GradientPaint(0, (float) y, UiTheme.alpha(Color.WHITE, 75),
                0, (float) (y + h * 0.55), UiTheme.alpha(Color.WHITE, 0)));
        g.fill(rr(x + 1, y + 1, w - 2, h * 0.55, Math.max(1, radius - 1)));
        g.setColor(UiTheme.alpha(Color.WHITE, 85));
        g.setStroke(new BasicStroke(1.15f));
        g.draw(rr(x + 0.6, y + 0.6, w - 1.2, h - 1.2, radius));
        g.setColor(UiTheme.alpha(Color.BLACK, 65));
        g.setStroke(new BasicStroke(1f));
        g.draw(rr(x - 0.5, y - 0.5, w + 1, h + 1, radius + 0.5));
    }

    public static void truncateDraw(Graphics2D g, String text, Font font, int x, int baseline, int maxWidth) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        String s = text;
        if (fm.stringWidth(s) > maxWidth) {
            int ell = fm.stringWidth("…");
            while (s.length() > 1 && fm.stringWidth(s) + ell > maxWidth) {
                s = s.substring(0, s.length() - 1);
            }
            s = s + "…";
        }
        g.drawString(s, x, baseline);
    }

    /** Чистая светло-синяя обводка выделенного свотча: одна рамка ~2.4 px без свечения и колец. */
    public static void paintSelectionOutline(Graphics2D g, double x, double y, double w, double h, double radius) {
        g.setColor(UiTheme.ICE);
        g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(rr(x, y, w, h, radius));
    }

    public static Color paletteAccent(String code) {
        if (code == null || code.isEmpty()) {
            return UiTheme.TEXT_SOFT;
        }
        return switch (code.charAt(0)) {
            case 'A' -> UiTheme.CYAN;
            case 'B' -> UiTheme.PINK;
            case 'C' -> new Color(0x9678BE);
            default -> UiTheme.TEXT_SOFT;
        };
    }

    /** Карточка с закруглёнными углами, тёмным градиентом и тонкой рамкой. */
    public static class CardPanel extends JPanel {
        private final int radius;
        private Color fill = UiTheme.SURFACE;
        private Color border = UiTheme.BORDER;

        public CardPanel(LayoutManager layout) {
            this(layout, 18);
        }

        public CardPanel(LayoutManager layout, int radius) {
            super(layout);
            this.radius = radius;
            setOpaque(false);
        }

        public void setFill(Color fill) {
            this.fill = fill;
            repaint();
        }

        public void setBorderColor(Color border) {
            this.border = border;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            Color top = UiTheme.mix(fill, new Color(0x2A1238), 0.22);
            g2.setPaint(new GradientPaint(0, 0, top, 0, Math.max(1, h), fill));
            g2.fill(rr(0.5, 0.5, w - 1, h - 1, radius));
            g2.setColor(UiTheme.alpha(Color.WHITE, 16));
            g2.draw(rr(1.2, 1.2, w - 2.4, h - 2.4, radius - 0.7));
            g2.setColor(border);
            g2.draw(rr(0.5, 0.5, w - 1, h - 1, radius));
            g2.dispose();
        }
    }

    /** Крупная акцентная кнопка с градиентом. */
    public static class AccentButton extends JButton {
        private final Color c1;
        private final Color c2;

        public AccentButton(String text, Color c1, Color c2) {
            super(text);
            this.c1 = c1;
            this.c2 = c2;
            setFont(UiTheme.font(Font.BOLD, 13));
            setForeground(Color.WHITE);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setRolloverEnabled(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            boolean hover = getModel().isRollover();
            boolean pressed = getModel().isPressed();
            Color a = UiTheme.mix(c1, Color.WHITE, hover ? 0.16 : 0.0);
            Color b = UiTheme.mix(c2, Color.WHITE, hover ? 0.16 : 0.0);
            if (pressed) {
                a = UiTheme.mix(a, Color.BLACK, 0.18);
                b = UiTheme.mix(b, Color.BLACK, 0.18);
            }
            if (!isEnabled()) {
                a = UiTheme.mix(a, UiTheme.SURFACE, 0.55);
                b = UiTheme.mix(b, UiTheme.SURFACE, 0.55);
            }
            int arc = 16;
            if (isEnabled()) {
                for (int i = 3; i >= 1; i--) {
                    g2.setColor(UiTheme.alpha(b, 16));
                    g2.fill(rr(-i + 1, -i + 1, w + 2 * i - 2, h + 2 * i - 2, arc + i));
                }
            }
            g2.setPaint(new GradientPaint(0, 0, a, w, h, b));
            g2.fill(rr(1, 1, w - 2, h - 2, arc));
            g2.setPaint(new GradientPaint(0, 0, UiTheme.alpha(Color.WHITE, 55), 0, (float) (h * 0.5), UiTheme.alpha(Color.WHITE, 0)));
            g2.fill(rr(2, 2, w - 4, h * 0.48, arc - 2));
            g2.setColor(UiTheme.alpha(Color.WHITE, 70));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(rr(1.2, 1.2, w - 2.4, h - 2.4, arc));
            if (isFocusOwner()) {
                g2.setColor(UiTheme.alpha(UiTheme.ICE, 210));
                g2.setStroke(new BasicStroke(1.6f));
                g2.draw(rr(3.5, 3.5, w - 7, h - 7, arc - 3));
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Компактная кнопка для действий со списком (стрелки, удаление, очистка). */
    public static class RoundButton extends JButton {
        private final Color accent;
        private final boolean textButton;

        public RoundButton(String text, Color accent, boolean textButton) {
            super(text);
            this.accent = accent;
            this.textButton = textButton;
            setFont(UiTheme.font(textButton ? Font.BOLD : Font.BOLD, textButton ? 12 : 11));
            setForeground(UiTheme.TEXT_SOFT);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            if (textButton) {
                setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
            } else {
                setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            boolean hover = getModel().isRollover();
            boolean pressed = getModel().isPressed();
            Color bg = pressed ? UiTheme.PURPLE_DARK : (hover ? UiTheme.SURFACE_HOVER : UiTheme.SURFACE_RAISED);
            Color border = hover ? UiTheme.alpha(accent, 190) : UiTheme.BORDER_LIGHT;
            if (!isEnabled()) {
                bg = UiTheme.alpha(UiTheme.SURFACE_RAISED, 110);
                border = UiTheme.alpha(UiTheme.BORDER, 120);
            }
            int arc = textButton ? 12 : 9;
            g2.setColor(bg);
            g2.fill(rr(1, 1, w - 2, h - 2, arc));
            g2.setColor(border);
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(rr(1.2, 1.2, w - 2.4, h - 2.4, arc));
            if (isFocusOwner()) {
                g2.setColor(UiTheme.alpha(UiTheme.ICE, 180));
                g2.setStroke(new BasicStroke(1.4f));
                g2.draw(rr(3, 3, w - 6, h - 6, Math.max(3, arc - 2)));
            }
            String text = getText();
            if (text != null && !text.isEmpty()) {
                Color fg = !isEnabled() ? UiTheme.alpha(UiTheme.TEXT_MUTED, 150)
                        : (hover ? UiTheme.mix(accent, Color.WHITE, 0.35) : (textButton ? UiTheme.TEXT : UiTheme.TEXT_SOFT));
                g2.setFont(getFont());
                g2.setColor(fg);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(text, (w - fm.stringWidth(text)) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
            }
            g2.dispose();
        }
    }

    /** Канальный слайдер 0..255 с градиентной шкалой и перетаскиванием. */
    public static class GradientSlider extends JComponent {
        private final String channelLabel;
        private final Color highColor;
        private final IntConsumer onChange;
        private int value;

        public GradientSlider(String channelLabel, Color highColor, int initial, IntConsumer onChange) {
            this.channelLabel = channelLabel;
            this.highColor = highColor;
            this.onChange = onChange;
            this.value = AppColor.clamp(initial);
            setPreferredSize(new Dimension(260, 36));
            setMinimumSize(new Dimension(120, 36));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(channelLabel + ": " + value);

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    dragTo(e.getX());
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    dragTo(e.getX());
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    requestFocusInWindow();
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    repaint();
                }
            });
            bindKey(KeyEvent.VK_LEFT, -1);
            bindKey(KeyEvent.VK_DOWN, -1);
            bindKey(KeyEvent.VK_RIGHT, 1);
            bindKey(KeyEvent.VK_UP, 1);
            bindKey(KeyEvent.VK_PAGE_DOWN, -16);
            bindKey(KeyEvent.VK_PAGE_UP, 16);
            bindKey(KeyEvent.VK_HOME, Integer.MIN_VALUE);
            bindKey(KeyEvent.VK_END, Integer.MAX_VALUE);
        }

        private void bindKey(int keyCode, int delta) {
            String id = "step-" + keyCode;
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(keyCode, 0), id);
            getActionMap().put(id, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (delta == Integer.MIN_VALUE) {
                        setValue(0);
                    } else if (delta == Integer.MAX_VALUE) {
                        setValue(255);
                    } else {
                        setValue(value + delta);
                    }
                }
            });
        }

        private void dragTo(int x) {
            int pad = 9;
            int tw = Math.max(1, getWidth() - 2 * pad);
            double t = (x - pad) / (double) tw;
            int v = (int) Math.round(Math.max(0, Math.min(1, t)) * 255.0);
            setValue(v);
        }

        public int getValue() {
            return value;
        }

        /** Программная установка без вызова onChange. */
        public void setValueSilently(int v) {
            int nv = AppColor.clamp(v);
            if (nv != value) {
                value = nv;
                setToolTipText(channelLabel + ": " + value);
                repaint();
            }
        }

        public void setValue(int v) {
            int nv = AppColor.clamp(v);
            if (nv != value) {
                value = nv;
                setToolTipText(channelLabel + ": " + value);
                repaint();
                if (onChange != null) {
                    onChange.accept(value);
                }
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            int pad = 9;
            int tw = Math.max(1, w - 2 * pad);
            int th = 10;
            int ty = h / 2 - th / 2;
            Color low = UiTheme.mix(UiTheme.SURFACE_RAISED, highColor, 0.16);
            Shape track = rr(pad, ty, tw, th, th);
            g2.setPaint(new GradientPaint(pad, 0, low, pad + tw, 0, highColor));
            g2.fill(track);
            g2.setColor(UiTheme.alpha(Color.WHITE, 45));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(rr(pad + 0.5, ty + 0.5, tw - 1, th - 1, th - 1));

            double t = value / 255.0;
            double kx = pad + t * tw;
            double ky = h / 2.0;
            g2.setColor(UiTheme.alpha(Color.BLACK, 90));
            g2.fill(new Ellipse2D.Double(kx - 10, ky - 8, 20, 20));
            g2.setColor(UiTheme.mix(low, highColor, t));
            g2.fill(new Ellipse2D.Double(kx - 8.5, ky - 8.5, 17, 17));
            g2.setColor(Color.WHITE);
            g2.fill(new Ellipse2D.Double(kx - 5.5, ky - 5.5, 11, 11));
            g2.setColor(UiTheme.alpha(UiTheme.BG_DEEP, 180));
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(new Ellipse2D.Double(kx - 8.5, ky - 8.5, 17, 17));
            if (isFocusOwner()) {
                g2.setColor(UiTheme.alpha(UiTheme.ICE, 220));
                g2.setStroke(new BasicStroke(1.6f));
                g2.draw(rr(2, 4, w - 4, h - 8, 10));
            }
            g2.dispose();
        }
    }

    /** Заголовок группы палитры A/B/C. */
    public static class GroupHeader extends JComponent {
        private final Palette.Group group;
        private final Color accent;

        public GroupHeader(Palette.Group group) {
            this.group = group;
            this.accent = paletteAccent(group.code());
            setPreferredSize(new Dimension(300, 44));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            setMinimumSize(new Dimension(200, 44));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int y = 6;
            Shape pill = rr(8, y, 28, 24, 9);
            g2.setColor(UiTheme.alpha(accent, 34));
            g2.fill(pill);
            g2.setColor(UiTheme.alpha(accent, 140));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(rr(8.5, y + 0.5, 27, 23, 9));
            g2.setFont(UiTheme.mono(Font.BOLD, 12));
            g2.setColor(accent);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(group.code(), 22 - fm.stringWidth(group.code()) / 2, y + 16);
            g2.setFont(UiTheme.font(Font.BOLD, 13));
            g2.setColor(UiTheme.TEXT);
            g2.drawString(group.title(), 46, 18);
            g2.setFont(UiTheme.font(Font.PLAIN, 11));
            g2.setColor(UiTheme.TEXT_MUTED);
            g2.drawString(group.subtitle(), 46, 35);
            g2.dispose();
        }
    }

    /** Компактный квадратный свотч палитры проекта (без подписей); клик копирует цвет в основной. */
    public static class PaletteSwatch extends JComponent {
        public static final int SIZE = 54;
        private final AppColor color;
        private final Runnable onClick;
        private boolean hover;

        public PaletteSwatch(AppColor color, Runnable onClick) {
            this.color = color;
            this.onClick = onClick;
            setPreferredSize(new Dimension(SIZE, SIZE));
            setMinimumSize(new Dimension(SIZE, SIZE));
            setMaximumSize(new Dimension(SIZE, SIZE));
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
                public void mouseClicked(MouseEvent e) {
                    if (e.getButton() == MouseEvent.BUTTON1) {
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

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            if (hover) {
                g2.setColor(UiTheme.alpha(UiTheme.ICE, 60));
                g2.fill(rr(0.5, 0.5, w - 1, h - 1, 11));
            }
            paintSwatch(g2, 1, 1, Math.max(1, w - 2), Math.max(1, h - 2), 10, UiTheme.awt(color), hover);
            g2.dispose();
        }
    }

    /** Строка палитры: свотч, код, название, RGB, HEX; клик выбирает цвет основным. */
    public static class PaletteRow extends JComponent {
        private final AppColor color;
        private final Runnable onClick;
        private boolean active;
        private boolean hover;

        public PaletteRow(AppColor color, Runnable onClick, boolean active) {
            this.color = color;
            this.onClick = onClick;
            this.active = active;
            setPreferredSize(new Dimension(320, 52));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
            setMinimumSize(new Dimension(240, 52));
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("<html><b>" + color.fullLabel() + "</b><br>RGB " + color.rgbText() + " · " + color.hex()
                    + "<br><span style='color:#8E7AA6'>Клик — выбрать как основной цвет</span></html>");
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
                        if (PaletteRow.this.onClick != null) {
                            PaletteRow.this.onClick.run();
                        }
                    }
                }
            };
            addMouseListener(mouse);
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    repaint();
                }
            });
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "activate");
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "activate");
            getActionMap().put("activate", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (PaletteRow.this.onClick != null) {
                        PaletteRow.this.onClick.run();
                    }
                }
            });
        }

        public AppColor getColor() {
            return color;
        }

        public void setActive(boolean active) {
            if (this.active != active) {
                this.active = active;
                repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            if (hover || active) {
                Color bg = active ? UiTheme.alpha(UiTheme.PURPLE_DARK, 78) : UiTheme.SURFACE_HOVER;
                g2.setColor(bg);
                g2.fill(rr(1, 1, w - 2, h - 2, 12));
                g2.setColor(active ? UiTheme.alpha(UiTheme.PINK, 170) : UiTheme.alpha(UiTheme.BORDER_LIGHT, 170));
                g2.setStroke(new BasicStroke(1.1f));
                g2.draw(rr(1.5, 1.5, w - 3, h - 3, 12));
            }
            if (isFocusOwner()) {
                g2.setColor(UiTheme.alpha(UiTheme.ICE, 190));
                g2.setStroke(new BasicStroke(1.5f));
                g2.draw(rr(3, 3, w - 6, h - 6, 10));
            }
            paintSwatch(g2, 10, 7, 38, 38, 11, UiTheme.awt(color), active);
            int tx = 60;
            int rightLimit = w - 14;
            Color accent = paletteAccent(color.code);
            g2.setFont(UiTheme.mono(Font.BOLD, 12));
            String code = color.code == null ? "●" : color.code;
            g2.setColor(accent);
            g2.drawString(code, tx, 21);
            int codeW = g2.getFontMetrics().stringWidth(code) + 8;
            int nameX = tx + codeW;
            int maxNameW = (active ? w - 96 : rightLimit) - nameX;
            g2.setColor(UiTheme.TEXT);
            truncateDraw(g2, color.displayName(), UiTheme.font(Font.BOLD, 13), nameX, 21, Math.max(30, maxNameW));
            g2.setColor(UiTheme.TEXT_MUTED);
            truncateDraw(g2, "RGB " + color.rgbText() + "  ·  " + color.hex(), UiTheme.mono(Font.PLAIN, 11), tx, 39,
                    Math.max(60, (active ? w - 96 : rightLimit) - tx));
            if (active) {
                String badge = "ОСНОВНОЙ";
                g2.setFont(UiTheme.font(Font.BOLD, 9));
                FontMetrics fm = g2.getFontMetrics();
                int bw = fm.stringWidth(badge) + 14;
                int bx = w - bw - 10;
                int by = h / 2 - 10;
                g2.setColor(UiTheme.alpha(UiTheme.PINK, 42));
                g2.fill(rr(bx, by, bw, 20, 10));
                g2.setColor(UiTheme.alpha(UiTheme.PINK, 170));
                g2.setStroke(new BasicStroke(1f));
                g2.draw(rr(bx + 0.5, by + 0.5, bw - 1, 19, 10));
                g2.setColor(UiTheme.TEXT);
                g2.drawString(badge, bx + 7, by + 13);
            }
            g2.dispose();
        }
    }

    /** Большой свотч основного цвета с HEX и RGB внутри. */
    public static class MainSwatch extends JComponent {
        private AppColor color;

        public MainSwatch(AppColor color) {
            this.color = color;
            setPreferredSize(new Dimension(190, 138));
            setMinimumSize(new Dimension(150, 110));
        }

        public void setColor(AppColor color) {
            this.color = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            paintSwatch(g2, 14, 12, w - 28, h - 24, 22, UiTheme.awt(color), true);
            Color text = color.prefersDarkText() ? new Color(0x0B0614) : new Color(0xFFFFFF);
            g2.setColor(text);
            g2.setFont(UiTheme.mono(Font.BOLD, 17));
            FontMetrics fm = g2.getFontMetrics();
            int cx = w / 2;
            String hex = color.hex();
            g2.drawString(hex, cx - fm.stringWidth(hex) / 2, h / 2 - 1);
            g2.setFont(UiTheme.font(Font.PLAIN, 11));
            fm = g2.getFontMetrics();
            String rgb = "RGB " + color.rgbText();
            g2.setColor(UiTheme.alpha(text, color.prefersDarkText() ? 190 : 220));
            g2.drawString(rgb, cx - fm.stringWidth(rgb) / 2, h / 2 + 17);
            g2.dispose();
        }
    }

    /** Маленький бейдж-пилюля с текстом. */
    public static class PillLabel extends JComponent {
        private String text;
        private Color accent;
        private Color textColor;

        public PillLabel(String text, Color accent, Color textColor) {
            this.text = text;
            this.accent = accent;
            this.textColor = textColor;
            setFont(UiTheme.font(Font.BOLD, 11));
            updateSize();
        }

        public void set(String text, Color accent, Color textColor) {
            this.text = text;
            this.accent = accent;
            this.textColor = textColor;
            updateSize();
            revalidate();
            repaint();
        }

        private void updateSize() {
            FontMetrics fm = getFontMetrics(getFont());
            int w = fm.stringWidth(text == null ? "" : text) + 24;
            setPreferredSize(new Dimension(w, 28));
            setMinimumSize(new Dimension(w, 28));
            setMaximumSize(new Dimension(w, 28));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(UiTheme.alpha(accent, 34));
            g2.fill(rr(1, 1, w - 2, h - 2, h));
            g2.setColor(UiTheme.alpha(accent, 150));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(rr(1.5, 1.5, w - 3, h - 3, h - 1));
            g2.setFont(getFont());
            g2.setColor(textColor);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text == null ? "" : text, (w - fm.stringWidth(text == null ? "" : text)) / 2,
                    (h + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }

    /** Подпись группы угла слева от плиток. */
    public static class CornerLabel extends JComponent {
        private final int corner;
        private final Color accent;

        public CornerLabel(int corner, Color accent) {
            this.corner = corner;
            this.accent = accent;
            setPreferredSize(new Dimension(108, 58));
            setMinimumSize(new Dimension(96, 58));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int h = getHeight();
            g2.setColor(UiTheme.alpha(accent, 210));
            g2.fill(rr(2, 10, 3, h - 20, 3));
            g2.setFont(UiTheme.font(Font.BOLD, 11));
            g2.setColor(accent);
            g2.drawString("УГОЛ " + corner, 12, h / 2 - 4);
            g2.setFont(UiTheme.font(Font.PLAIN, 11));
            g2.setColor(UiTheme.TEXT_MUTED);
            int from = (corner - 1) * Assignment.WINDOWS_PER_CORNER + 1;
            int to = corner * Assignment.WINDOWS_PER_CORNER;
            g2.drawString("окна " + from + "–" + to, 12, h / 2 + 12);
            g2.dispose();
        }
    }

    /** Плитка окна 1..44 с глобальным номером и цветом циклического назначения. */
    public static class WindowTile extends JComponent {
        private Assignment.Entry entry;
        private boolean fallback;

        public WindowTile(Assignment.Entry entry, boolean fallback) {
            this.entry = entry;
            this.fallback = fallback;
            setPreferredSize(new Dimension(46, 58));
            setMinimumSize(new Dimension(36, 58));
            setToolTipText(tooltip(entry, fallback));
        }

        public void setEntry(Assignment.Entry entry, boolean fallback) {
            this.entry = entry;
            this.fallback = fallback;
            setToolTipText(tooltip(entry, fallback));
            repaint();
        }

        private static String tooltip(Assignment.Entry e, boolean fallback) {
            String cycle = fallback
                    ? "Резервный цикл: текущий цвет (1 цвет)"
                    : "Цвет цикла №" + (e.colorIndexInCycle() + 1);
            return "<html><b>Окно " + e.window() + "</b> · угол " + e.corner() + ", окно в углу "
                    + String.format("%02d", e.windowInCorner()) + "<br>" + e.model() + ".m3d<br>"
                    + e.color().fullLabel() + " · " + e.color().hex() + "<br>" + cycle + "</html>";
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            Color c = UiTheme.awt(entry.color());
            Shape rr = rr(1, 1, w - 2, h - 2, 13);
            g2.setPaint(new GradientPaint(0, 0, UiTheme.brighten(c, 0.16), 0, h, UiTheme.mix(c, Color.BLACK, 0.12)));
            g2.fill(rr);
            g2.setPaint(new GradientPaint(0, 1, UiTheme.alpha(Color.WHITE, 55), 0, (float) (h * 0.5), UiTheme.alpha(Color.WHITE, 0)));
            g2.fill(rr(2, 2, w - 4, h * 0.48, 11));
            g2.setColor(UiTheme.alpha(Color.WHITE, 70));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(rr(1.5, 1.5, w - 3, h - 3, 12));
            g2.setColor(UiTheme.alpha(Color.BLACK, 60));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(rr(0.5, 0.5, w - 1, h - 1, 13));

            Color text = entry.color().prefersDarkText() ? new Color(0x0B0614) : new Color(0xFFFFFF);
            g2.setColor(text);
            String num = String.valueOf(entry.window());
            g2.setFont(UiTheme.font(Font.BOLD, 16));
            FontMetrics fm = g2.getFontMetrics();
            int cx = w / 2;
            g2.drawString(num, cx - fm.stringWidth(num) / 2, h / 2 + 1);
            g2.setFont(UiTheme.font(Font.PLAIN, 9));
            fm = g2.getFontMetrics();
            String small = String.format("о.%02d · ц%d", entry.windowInCorner(), entry.colorIndexInCycle() + 1);
            g2.setColor(UiTheme.alpha(text, 205));
            g2.drawString(small, Math.max(2, cx - fm.stringWidth(small) / 2), h - 8);
            g2.dispose();
        }
    }

    /** Мини-свотч в строке выбранного цвета. */
    public static class SwatchBox extends JComponent {
        private final AppColor color;
        private final int size;

        public SwatchBox(AppColor color, int size) {
            this.color = color;
            this.size = size;
            setPreferredSize(new Dimension(size, size));
            setMinimumSize(new Dimension(size, size));
            setMaximumSize(new Dimension(size, size));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            paintSwatch(g2, 2, 2, getWidth() - 4, getHeight() - 4, 10, UiTheme.awt(color), false);
            g2.dispose();
        }
    }

    /** Номер позиции в списке выбранных цветов. */
    public static class IndexBadge extends JComponent {
        private final int number;

        public IndexBadge(int number) {
            this.number = number;
            setPreferredSize(new Dimension(30, 30));
            setMinimumSize(new Dimension(30, 30));
            setMaximumSize(new Dimension(30, 30));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int s = Math.min(getWidth(), getHeight());
            Shape shape = rr(1, 1, s - 2, s - 2, 10);
            g2.setPaint(new GradientPaint(0, 0, UiTheme.PURPLE_DARK, s, s, UiTheme.mix(UiTheme.PURPLE, UiTheme.PINK, 0.35)));
            g2.fill(shape);
            g2.setColor(UiTheme.alpha(UiTheme.PINK, 110));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(rr(1.5, 1.5, s - 3, s - 3, 10));
            String t = String.valueOf(number);
            g2.setFont(UiTheme.font(Font.BOLD, 13));
            g2.setColor(Color.WHITE);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(t, (s - fm.stringWidth(t)) / 2, (s + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }

    /** Строка списка выбранных цветов с кнопками перемещения и удаления. */
    public static class SelectedRow extends JPanel {
        private boolean hover;

        public SelectedRow(int index, int total, AppColor color, Runnable onUp, Runnable onDown, Runnable onRemove) {
            super(new BorderLayout(10, 0));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 8));
            setPreferredSize(new Dimension(420, 54));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
            setMinimumSize(new Dimension(320, 54));

            JPanel left = new JPanel();
            left.setOpaque(false);
            left.setLayout(new BorderLayout(10, 0));
            left.add(new IndexBadge(index + 1), BorderLayout.WEST);
            left.add(new SwatchBox(color, 32), BorderLayout.CENTER);

            JPanel text = new JPanel(new BorderLayout());
            text.setOpaque(false);
            javax.swing.JLabel name = new javax.swing.JLabel(color.fullLabel());
            name.setFont(UiTheme.font(Font.BOLD, 13));
            name.setForeground(UiTheme.TEXT);
            javax.swing.JLabel info = new javax.swing.JLabel("RGB " + color.rgbText() + "  ·  " + color.hex());
            info.setFont(UiTheme.mono(Font.PLAIN, 11));
            info.setForeground(UiTheme.TEXT_MUTED);
            text.add(name, BorderLayout.NORTH);
            text.add(info, BorderLayout.SOUTH);

            JPanel actions = new JPanel();
            actions.setOpaque(false);
            actions.setLayout(new javax.swing.BoxLayout(actions, javax.swing.BoxLayout.X_AXIS));
            RoundButton up = new RoundButton("▲", UiTheme.CYAN, false);
            up.setPreferredSize(new Dimension(28, 28));
            up.setMaximumSize(new Dimension(28, 28));
            up.setToolTipText("Переместить раньше в цикле");
            up.setEnabled(index > 0);
            up.addActionListener(e -> {
                if (onUp != null) {
                    onUp.run();
                }
            });
            RoundButton down = new RoundButton("▼", UiTheme.CYAN, false);
            down.setPreferredSize(new Dimension(28, 28));
            down.setMaximumSize(new Dimension(28, 28));
            down.setToolTipText("Переместить позже в цикле");
            down.setEnabled(index < total - 1);
            down.addActionListener(e -> {
                if (onDown != null) {
                    onDown.run();
                }
            });
            RoundButton del = new RoundButton("×", UiTheme.CORAL, false);
            del.setPreferredSize(new Dimension(28, 28));
            del.setMaximumSize(new Dimension(28, 28));
            del.setToolTipText("Удалить цвет из списка");
            del.addActionListener(e -> {
                if (onRemove != null) {
                    onRemove.run();
                }
            });
            actions.add(up);
            actions.add(javax.swing.Box.createHorizontalStrut(5));
            actions.add(down);
            actions.add(javax.swing.Box.createHorizontalStrut(5));
            actions.add(del);

            add(left, BorderLayout.WEST);
            add(text, BorderLayout.CENTER);
            add(actions, BorderLayout.EAST);

            MouseAdapter hoverListener = new MouseAdapter() {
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
            };
            addMouseListener(hoverListener);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(hover ? UiTheme.SURFACE_HOVER : UiTheme.SURFACE_RAISED);
            g2.fill(rr(1, 1, w - 2, h - 2, 13));
            g2.setColor(hover ? UiTheme.alpha(UiTheme.PINK, 110) : UiTheme.BORDER_LIGHT);
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(rr(1.5, 1.5, w - 3, h - 3, 13));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Размеры маленького свотча списка выбранных цветов. */
    public static final int SWATCH_W = 64;
    public static final int SWATCH_H = 44;
    /** Основной свотч слева ровно в 1.5 раза больше каждого из списка (64×44 -> 96×66). */
    public static final int BIG_W = SWATCH_W * 3 / 2;
    public static final int BIG_H = SWATCH_H * 3 / 2;
    /** Горизонтальный и вертикальный шаг сетки маленьких свотчей (px). */
    public static final int SWATCH_HGAP = 8;
    public static final int SWATCH_VGAP = 10;

    /** Логические пиксели Swing при 96 dpi: 1 см = 96 / 2.54 ≈ 37.795 px. */
    public static int cmToPx(double cm) {
        return (int) Math.round(cm * 96.0 / 2.54);
    }

    /** Отступ от основного свотча до сетки маленьких: 0.5 см = 5 мм ≈ 19 px при 96 dpi. */
    public static final int MAIN_TO_LIST_GAP = cmToPx(0.5);

    /**
     * Панель списка выбранных цветов: большой свотч слева по верхней линии, справа от него
     * через {@link #MAIN_TO_LIST_GAP} — сетка маленьких свотчей фиксированного размера с переносом
     * строк по доступной ширине. Высота пересчитывается по числу строк при изменении ширины.
     */
    public static class SwatchWrapPanel extends JPanel {
        private Component big;
        private final List<Component> small = new ArrayList<>();
        private int lastHeight = -1;

        public SwatchWrapPanel() {
            super(new SwatchWrapLayout());
            setOpaque(false);
            addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    revalidateHeight();
                }
            });
        }

        public void setBig(Component component) {
            if (big == component) {
                return;
            }
            if (big != null) {
                remove(big);
            }
            big = component;
            if (component != null) {
                add(component);
            }
            revalidate();
            revalidateHeight();
        }

        public void setSmall(List<? extends Component> components) {
            for (Component c : small) {
                remove(c);
            }
            small.clear();
            if (components != null) {
                for (Component c : components) {
                    small.add(c);
                    add(c);
                }
            }
            revalidate();
            revalidateHeight();
        }

        public Component getBig() {
            return big;
        }

        public List<Component> getSmall() {
            return small;
        }

        /** Число колонок сетки маленьких свотчей при данной ширине панели (0 — маленьких нет). */
        public int columnsForWidth(int width) {
            if (small.isEmpty()) {
                return 0;
            }
            Insets in = getInsets();
            int available = width - in.left - in.right - BIG_W - MAIN_TO_LIST_GAP;
            return Math.max(1, (available + SWATCH_HGAP) / (SWATCH_W + SWATCH_HGAP));
        }

        /** Высота содержимого (без insets): максимум из большого свотча и сетки строк. */
        public int contentHeightForWidth(int width) {
            int cols = columnsForWidth(width);
            if (cols <= 0) {
                return BIG_H;
            }
            int rows = (small.size() + cols - 1) / cols;
            int gridH = rows * SWATCH_H + (rows - 1) * SWATCH_VGAP;
            return Math.max(BIG_H, gridH);
        }

        private int widthForPreference() {
            int w = getWidth();
            if (w > 0) {
                return w;
            }
            int subtract = 0;
            Container p = getParent();
            while (p != null) {
                Insets pi = p.getInsets();
                subtract += pi.left + pi.right;
                if (p.getWidth() > 0) {
                    int ww = p.getWidth() - subtract;
                    if (ww > 0) {
                        return ww;
                    }
                }
                p = p.getParent();
            }
            return BIG_W + MAIN_TO_LIST_GAP + SWATCH_W;
        }

        @Override
        public Dimension getPreferredSize() {
            Insets in = getInsets();
            int width = widthForPreference();
            int prefW = in.left + in.right + BIG_W + (small.isEmpty() ? 0 : MAIN_TO_LIST_GAP + SWATCH_W);
            int prefH = in.top + in.bottom + contentHeightForWidth(width);
            return new Dimension(prefW, prefH);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        private void revalidateHeight() {
            int h = contentHeightForWidth(getWidth() > 0 ? getWidth() : widthForPreference());
            if (h != lastHeight) {
                lastHeight = h;
                revalidate();
                repaint();
            }
        }

        private static final class SwatchWrapLayout implements LayoutManager {
            @Override
            public void addLayoutComponent(String name, Component comp) {
            }

            @Override
            public void removeLayoutComponent(Component comp) {
            }

            @Override
            public Dimension preferredLayoutSize(Container target) {
                return target.getPreferredSize();
            }

            @Override
            public Dimension minimumLayoutSize(Container target) {
                return target.getMinimumSize();
            }

            @Override
            public void layoutContainer(Container target) {
                if (!(target instanceof SwatchWrapPanel panel)) {
                    return;
                }
                Insets in = panel.getInsets();
                int width = panel.getWidth();
                int top = in.top;
                if (panel.big != null) {
                    panel.big.setBounds(in.left, top, BIG_W, BIG_H);
                }
                int count = panel.small.size();
                if (count == 0) {
                    return;
                }
                int cols = panel.columnsForWidth(width);
                int gridX = in.left + BIG_W + MAIN_TO_LIST_GAP;
                for (int i = 0; i < count; i++) {
                    int col = i % cols;
                    int row = i / cols;
                    int x = gridX + col * (SWATCH_W + SWATCH_HGAP);
                    int y = top + row * (SWATCH_H + SWATCH_VGAP);
                    panel.small.get(i).setBounds(x, y, SWATCH_W, SWATCH_H);
                }
            }
        }
    }

    /** Крупный скруглённый свотч текущего цвета слева в карточке выбранных цветов. */
    public static class BigSwatch extends JComponent {
        private AppColor color;
        private Runnable onClick;
        private boolean selected;

        public BigSwatch(AppColor color) {
            this.color = color;
            setPreferredSize(new Dimension(BIG_W, BIG_H));
            setMinimumSize(new Dimension(BIG_W, BIG_H));
            setMaximumSize(new Dimension(BIG_W, BIG_H));
            setFocusable(true);
            setToolTipText(null);
            addMouseListener(new MouseAdapter() {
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
            if (color != null) {
                paintSwatch(g2, 6, 6, Math.max(1, w - 12), Math.max(1, h - 12), 14, UiTheme.awt(color), false);
            }
            if (selected) {
                paintSelectionOutline(g2, 2.6, 2.6, w - 5.2, h - 5.2, 16);
            }
            g2.dispose();
        }
    }

    /** Компактный прямоугольный свотч выбранного цвета с подсветкой активного и ПКМ-меню. */
    public static class SelectedSwatch extends JComponent {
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
            setPreferredSize(new Dimension(SWATCH_W, SWATCH_H));
            setMinimumSize(new Dimension(SWATCH_W, SWATCH_H));
            setMaximumSize(new Dimension(SWATCH_W, SWATCH_H));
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
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    repaint();
                }
            });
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
                    + "<br><span style='color:#8E7AA6'>ЛКМ — выбрать как текущий · ПКМ — переместить / удалить</span></html>");
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            UiTheme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            if (active) {
                for (int i = 4; i >= 1; i--) {
                    g2.setColor(UiTheme.alpha(UiTheme.PINK, 26));
                    g2.fill(rr(2.0 - i, 2.0 - i, w - 4 + 2 * i, h - 4 + 2 * i, 11 + i));
                }
            }
            int inset = active ? 5 : 3;
            paintSwatch(g2, inset, inset, w - 2 * inset, h - 2 * inset, active ? 9 : 10,
                    UiTheme.awt(color), false);
            if (active) {
                g2.setColor(UiTheme.alpha(UiTheme.PINK, 70));
                g2.setStroke(new BasicStroke(4.2f));
                g2.draw(rr(3.6, 3.6, w - 7.2, h - 7.2, 11));
                g2.setColor(UiTheme.PINK);
                g2.setStroke(new BasicStroke(2.4f));
                g2.draw(rr(4.2, 4.2, w - 8.4, h - 8.4, 10));
                g2.setColor(UiTheme.alpha(UiTheme.ICE, 180));
                g2.setStroke(new BasicStroke(1.2f));
                g2.draw(rr(5.9, 5.9, w - 11.8, h - 11.8, 8.5));
            } else if (hover || isFocusOwner()) {
                g2.setColor(UiTheme.alpha(UiTheme.ICE, isFocusOwner() ? 220 : 190));
                g2.setStroke(new BasicStroke(1.7f));
                g2.draw(rr(2, 2, w - 4, h - 4, 10));
            }
            g2.dispose();
        }
    }
}
