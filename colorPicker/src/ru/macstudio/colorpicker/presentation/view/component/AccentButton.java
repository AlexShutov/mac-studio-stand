package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.util.function.Supplier;

public final class AccentButton extends JButton implements ThemeAware {
    private final Supplier<Color> c1;
    private final Supplier<Color> c2;

    public AccentButton(String text, Supplier<Color> c1, Supplier<Color> c2) {
        super(text);
        this.c1 = c1;
        this.c2 = c2;
        setFont(UiTheme.font(Font.BOLD, 13));
        setForeground(UiTheme.onAccent());
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setRolloverEnabled(true);
    }

    /** Переустановка кэшированного цвета текста кнопки под текущий токен onAccent. */
    public void applyTheme() {
        setForeground(UiTheme.onAccent());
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
        setForeground(UiTheme.onAccent());
        Color a = UiTheme.mix(c1.get(), Color.WHITE, hover ? 0.16 : 0.0);
        Color b = UiTheme.mix(c2.get(), Color.WHITE, hover ? 0.16 : 0.0);
        if (pressed) {
            a = UiTheme.mix(a, Color.BLACK, 0.18);
            b = UiTheme.mix(b, Color.BLACK, 0.18);
        }
        if (!isEnabled()) {
            a = UiTheme.mix(a, UiTheme.surface(), 0.55);
            b = UiTheme.mix(b, UiTheme.surface(), 0.55);
        }
        int arc = 16;
        if (isEnabled()) {
            for (int i = 3; i >= 1; i--) {
                g2.setColor(UiTheme.alpha(b, 16));
                g2.fill(PaintUtils.rr(-i + 1, -i + 1, w + 2 * i - 2, h + 2 * i - 2, arc + i));
            }
        }
        g2.setPaint(new GradientPaint(0, 0, a, w, h, b));
        g2.fill(PaintUtils.rr(1, 1, w - 2, h - 2, arc));
        g2.setPaint(new GradientPaint(0, 0, UiTheme.alpha(Color.WHITE, 55), 0, (float) (h * 0.5), UiTheme.alpha(Color.WHITE, 0)));
        g2.fill(PaintUtils.rr(2, 2, w - 4, h * 0.48, arc - 2));
        g2.setColor(UiTheme.alpha(Color.WHITE, 70));
        g2.setStroke(new BasicStroke(1.1f));
        g2.draw(PaintUtils.rr(1.2, 1.2, w - 2.4, h - 2.4, arc));
        if (isFocusOwner()) {
            g2.setColor(UiTheme.alpha(UiTheme.ice(), 210));
            g2.setStroke(new BasicStroke(1.6f));
            g2.draw(PaintUtils.rr(3.5, 3.5, w - 7, h - 7, arc - 3));
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
