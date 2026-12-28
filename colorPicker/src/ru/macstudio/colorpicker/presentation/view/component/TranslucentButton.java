package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/**
 * Полупрозрачная кнопка плашки фолбэка: состояния normal/hover/pressed/active/disabled,
 * скругление, масштабируемые ширина/высота/шрифт, ellipsis по FontMetrics и активация
 * мышью или Space/Enter. Цвета читаются из UiTheme только при отрисовке.
 */
public final class TranslucentButton extends JComponent implements ThemeAware {
    private static final int TEXT_INSET = 4;

    private final String text;
    private Runnable onClick;
    private boolean active;
    private boolean hover;
    private boolean pressed;

    public TranslucentButton(String text, Runnable onClick) {
        this.text = text == null ? "" : text;
        this.onClick = onClick;
        setOpaque(false);
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(this.text);
        setFont(UiTheme.font(Font.BOLD, 13));
        setPreferredSize(new Dimension(380, 40));
        setMinimumSize(new Dimension(24, 24));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hover = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = false;
                pressed = false;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getButton() != MouseEvent.BUTTON1 || !isEnabled()) {
                    return;
                }
                pressed = true;
                requestFocusInWindow();
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.getButton() != MouseEvent.BUTTON1) {
                    return;
                }
                boolean fire = pressed && e.getX() >= 0 && e.getY() >= 0
                        && e.getX() < getWidth() && e.getY() < getHeight();
                pressed = false;
                repaint();
                if (fire && isEnabled()) {
                    fire();
                }
            }
        };
        addMouseListener(mouse);
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "activate");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "activate");
        getActionMap().put("activate", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                fire();
            }
        });
    }

    /** Масштаб кнопки: ширина, высота и размер шрифта из метрик политики. */
    public void setMetrics(int width, int height, int fontSize) {
        int w = Math.max(1, width);
        int h = Math.max(1, height);
        int size = Math.max(1, fontSize);
        setFont(UiTheme.font(Font.BOLD, size));
        Dimension d = new Dimension(w, h);
        setPreferredSize(d);
        setMinimumSize(d);
        setMaximumSize(d);
        revalidate();
        repaint();
    }

    public void setActive(boolean active) {
        if (this.active == active) {
            return;
        }
        this.active = active;
        repaint();
    }

    public boolean isActive() {
        return active;
    }

    public void setOnClick(Runnable onClick) {
        this.onClick = onClick;
    }

    private void fire() {
        if (isEnabled() && onClick != null) {
            onClick.run();
        }
    }

    /** Обрезает подпись многоточием по ширине maxWidth в шрифте FontMetrics. */
    public static String ellipsize(String text, FontMetrics fm, int maxWidth) {
        if (text == null) {
            return "";
        }
        if (fm == null || maxWidth <= 0) {
            return "";
        }
        if (fm.stringWidth(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "…";
        if (fm.stringWidth(ellipsis) > maxWidth) {
            return "";
        }
        for (int len = text.length(); len > 0; len--) {
            String candidate = text.substring(0, len) + ellipsis;
            if (fm.stringWidth(candidate) <= maxWidth) {
                return candidate;
            }
        }
        return ellipsis;
    }

    /** Плашка читает токены в paintComponent; метод нужен для обхода ThemeRefresh. */
    public void applyTheme() {
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            g2.dispose();
            return;
        }
        boolean enabled = isEnabled();
        boolean lit = enabled && active;
        boolean hot = enabled && hover && !pressed;
        boolean down = enabled && pressed;

        Color fill;
        float fillAlpha;
        Color border;
        float borderAlpha;
        if (!enabled) {
            fill = UiTheme.mix(UiTheme.surfaceRaised(), UiTheme.fieldBg(), 0.55);
            fillAlpha = 0.42f;
            border = UiTheme.border();
            borderAlpha = 0.42f;
        } else if (lit) {
            fill = UiTheme.mix(UiTheme.purpleDark(), UiTheme.pink(), 0.42);
            fillAlpha = 0.94f;
            border = UiTheme.pink();
            borderAlpha = 0.96f;
        } else if (down) {
            fill = UiTheme.mix(UiTheme.surfaceRaised(), UiTheme.purpleDark(), 0.55);
            fillAlpha = 0.84f;
            border = UiTheme.pink();
            borderAlpha = 0.80f;
        } else if (hot) {
            fill = UiTheme.mix(UiTheme.surfaceRaised(), UiTheme.surfaceHover(), 0.85);
            fillAlpha = 0.80f;
            border = UiTheme.alpha(UiTheme.pink(), 190);
            borderAlpha = 0.86f;
        } else {
            fill = UiTheme.mix(UiTheme.surfaceRaised(), UiTheme.surface(), 0.35);
            fillAlpha = 0.64f;
            border = UiTheme.borderLight();
            borderAlpha = 0.78f;
        }
        int arc = Math.max(8, Math.min(16, h - 4));
        g2.setComposite(AlphaComposite.SrcOver.derive(fillAlpha));
        g2.setColor(fill);
        g2.fill(PaintUtils.rr(1, 1, w - 2, h - 2, arc));
        g2.setComposite(AlphaComposite.SrcOver.derive(borderAlpha));
        g2.setColor(border);
        g2.setStroke(new BasicStroke(1.2f));
        g2.draw(PaintUtils.rr(1.4, 1.4, w - 2.8, h - 2.8, arc));
        g2.setComposite(AlphaComposite.SrcOver);

        FontMetrics fm = g2.getFontMetrics(getFont());
        String shown = ellipsize(text, fm, Math.max(0, w - 2 * TEXT_INSET));
        Color fg;
        if (!enabled) {
            fg = UiTheme.alpha(UiTheme.textMuted(), 160);
        } else if (lit) {
            fg = UiTheme.text();
        } else if (down) {
            fg = UiTheme.mix(UiTheme.text(), UiTheme.textMuted(), 0.30);
        } else if (hot) {
            fg = UiTheme.mix(UiTheme.text(), UiTheme.ice(), 0.25);
        } else {
            fg = UiTheme.textSoft();
        }
        g2.setFont(getFont());
        g2.setColor(fg);
        int tx = (w - fm.stringWidth(shown)) / 2;
        int ty = (h + fm.getAscent() - fm.getDescent()) / 2;
        g2.drawString(shown, Math.max(TEXT_INSET, tx), ty);
        g2.dispose();
    }
}
