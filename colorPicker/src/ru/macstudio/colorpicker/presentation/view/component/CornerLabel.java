package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.util.function.Supplier;

public final class CornerLabel extends JComponent {
    public static final int PREFERRED_WIDTH = 108;
    private static final int HEIGHT = 44;
    private static final int TEXT_X = 12;
    private static final int RIGHT_PAD = 3;
    private final int corner;
    private final Supplier<Color> accent;

    public CornerLabel(int corner, Supplier<Color> accent) {
        this.corner = corner;
        this.accent = accent;
        setPreferredSize(new Dimension(PREFERRED_WIDTH, HEIGHT));
        setMinimumSize(new Dimension(minimumContentWidth(), HEIGHT));
    }

    /** Ширина подписей угла с отступами: минимальная ширина, при которой текст не обрезается. */
    public int minimumContentWidth() {
        FontMetrics bold = getFontMetrics(UiTheme.font(Font.BOLD, 11));
        FontMetrics plain = getFontMetrics(UiTheme.font(Font.PLAIN, 11));
        int from = (corner - 1) * Assignment.WINDOWS_PER_CORNER + 1;
        int to = corner * Assignment.WINDOWS_PER_CORNER;
        int textWidth = Math.max(bold.stringWidth("УГОЛ " + corner), plain.stringWidth("окна " + from + "–" + to));
        return TEXT_X + textWidth + RIGHT_PAD;
    }

    /** Упругая ширина колонки подписей в диапазоне [минимальная по тексту; 108]. */
    public void setElasticWidth(int width) {
        int clamped = Math.max(minimumContentWidth(), Math.min(PREFERRED_WIDTH, width));
        if (getPreferredSize().width == clamped && getMinimumSize().width == clamped) {
            return;
        }
        setPreferredSize(new Dimension(clamped, HEIGHT));
        setMinimumSize(new Dimension(clamped, HEIGHT));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int h = getHeight();
        Color accentColor = accent == null ? UiTheme.cyan() : accent.get();
        g2.setColor(UiTheme.alpha(accentColor, 210));
        g2.fill(PaintUtils.rr(2, 8, 3, h - 16, 3));
        g2.setFont(UiTheme.font(Font.BOLD, 11));
        g2.setColor(accentColor);
        g2.drawString("УГОЛ " + corner, TEXT_X, h / 2 - 3);
        g2.setFont(UiTheme.font(Font.PLAIN, 11));
        g2.setColor(UiTheme.textMuted());
        int from = (corner - 1) * Assignment.WINDOWS_PER_CORNER + 1;
        int to = corner * Assignment.WINDOWS_PER_CORNER;
        g2.drawString("окна " + from + "–" + to, TEXT_X, h / 2 + 11);
        g2.dispose();
    }
}
