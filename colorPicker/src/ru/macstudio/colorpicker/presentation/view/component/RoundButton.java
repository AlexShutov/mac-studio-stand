package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.util.function.Supplier;

public final class RoundButton extends JButton implements ThemeAware {
    private final Supplier<Color> accent;
    private final boolean textButton;

    public RoundButton(String text, Supplier<Color> accent, boolean textButton) {
        super(text);
        this.accent = accent;
        this.textButton = textButton;
        setFont(UiTheme.font(textButton ? Font.BOLD : Font.BOLD, textButton ? 12 : 11));
        setForeground(UiTheme.textSoft());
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

    /** Переустановка кэшированного цвета текста кнопки под текущий токен textSoft. */
    public void applyTheme() {
        setForeground(UiTheme.textSoft());
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int w = getWidth();
        int h = getHeight();
        boolean hover = getModel().isRollover();
        boolean pressed = getModel().isPressed();
        Color accentColor = accent.get();
        Color bg = pressed ? UiTheme.purpleDark() : (hover ? UiTheme.surfaceHover() : UiTheme.surfaceRaised());
        Color border = hover ? UiTheme.alpha(accentColor, 190) : UiTheme.borderLight();
        if (!isEnabled()) {
            bg = UiTheme.alpha(UiTheme.surfaceRaised(), 110);
            border = UiTheme.alpha(UiTheme.border(), 120);
        }
        int arc = textButton ? 12 : 9;
        g2.setColor(bg);
        g2.fill(PaintUtils.rr(1, 1, w - 2, h - 2, arc));
        g2.setColor(border);
        g2.setStroke(new BasicStroke(1.1f));
        g2.draw(PaintUtils.rr(1.2, 1.2, w - 2.4, h - 2.4, arc));
        if (isFocusOwner()) {
            g2.setColor(UiTheme.alpha(UiTheme.ice(), 180));
            g2.setStroke(new BasicStroke(1.4f));
            g2.draw(PaintUtils.rr(3, 3, w - 6, h - 6, Math.max(3, arc - 2)));
        }
        String text = getText();
        if (text != null && !text.isEmpty()) {
            Color fg = !isEnabled() ? UiTheme.alpha(UiTheme.textMuted(), 150)
                    : (hover ? UiTheme.mix(accentColor, Color.WHITE, 0.35) : (textButton ? UiTheme.text() : UiTheme.textSoft()));
            setForeground(fg);
            g2.setFont(getFont());
            g2.setColor(fg);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, (w - fm.stringWidth(text)) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
        }
        g2.dispose();
    }
}
