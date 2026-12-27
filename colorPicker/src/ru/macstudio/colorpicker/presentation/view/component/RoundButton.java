package ru.macstudio.colorpicker.presentation.view.component;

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

public final class RoundButton extends JButton {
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
        g2.fill(PaintUtils.rr(1, 1, w - 2, h - 2, arc));
        g2.setColor(border);
        g2.setStroke(new BasicStroke(1.1f));
        g2.draw(PaintUtils.rr(1.2, 1.2, w - 2.4, h - 2.4, arc));
        if (isFocusOwner()) {
            g2.setColor(UiTheme.alpha(UiTheme.ICE, 180));
            g2.setStroke(new BasicStroke(1.4f));
            g2.draw(PaintUtils.rr(3, 3, w - 6, h - 6, Math.max(3, arc - 2)));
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
