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
    public static final int PREFERRED_HEIGHT = 44;
    public static final int MIN_HEIGHT = 20;
    private static final int COMPACT_TEXT_BELOW = 34;
    private static final int TEXT_X = 12;
    private static final int RIGHT_PAD = 3;
    private final int corner;
    private final Supplier<Color> accent;
    private boolean textHidden;

    public CornerLabel(int corner, Supplier<Color> accent) {
        this.corner = corner;
        this.accent = accent;
        setPreferredSize(new Dimension(PREFERRED_WIDTH, PREFERRED_HEIGHT));
        setMinimumSize(new Dimension(minimumContentWidth(), PREFERRED_HEIGHT));
    }

    /** Ширина подписей угла с отступами: минимальная ширина, при которой обе строки не обрезаются. */
    public int minimumContentWidth() {
        FontMetrics bold = getFontMetrics(UiTheme.font(Font.BOLD, 11));
        FontMetrics plain = getFontMetrics(UiTheme.font(Font.PLAIN, 11));
        int from = (corner - 1) * Assignment.WINDOWS_PER_CORNER + 1;
        int to = corner * Assignment.WINDOWS_PER_CORNER;
        int textWidth = Math.max(bold.stringWidth("УГОЛ " + corner), plain.stringWidth("окна " + from + "–" + to));
        return TEXT_X + textWidth + RIGHT_PAD;
    }

    /** Минимальная ширина компактной однострочной подписи «УГОЛ N» (без строки «окна …»). */
    public int minimumCompactContentWidth() {
        FontMetrics bold = getFontMetrics(UiTheme.font(Font.BOLD, 11));
        return TEXT_X + bold.stringWidth("УГОЛ " + corner) + RIGHT_PAD;
    }

    /** Упругая ширина колонки подписей в диапазоне [минимальная по тексту; 108]. */
    public void setElasticWidth(int width) {
        setElasticSize(width, getPreferredSize().height);
    }

    /** Упругая ширина и высота подписи: высота сжимается до {@link #MIN_HEIGHT} вместе с плитками. */
    public void setElasticSize(int width, int height) {
        int clampedWidth = Math.max(minimumContentWidth(), Math.min(PREFERRED_WIDTH, width));
        applyElastic(clampedWidth, height, textHidden);
    }

    /**
     * Размер при глубоком сжатии: ширина может уходить вплоть до нуля (колонка подписей исчезает),
     * текст можно скрыть раньше, сохраняя акцентную полоску до полного схлопывания.
     */
    public void setDegradedSize(int width, int height, boolean hideText) {
        int clampedWidth = Math.max(0, Math.min(PREFERRED_WIDTH, width));
        applyElastic(clampedWidth, height, hideText);
    }

    private void applyElastic(int clampedWidth, int height, boolean hideText) {
        int clampedHeight = Math.max(MIN_HEIGHT, Math.min(PREFERRED_HEIGHT, height));
        if (getPreferredSize().width == clampedWidth && getPreferredSize().height == clampedHeight
                && getMinimumSize().width == clampedWidth && getMinimumSize().height == clampedHeight
                && textHidden == hideText) {
            return;
        }
        textHidden = hideText;
        Dimension size = new Dimension(clampedWidth, clampedHeight);
        setPreferredSize(size);
        setMinimumSize(size);
    }

    public boolean isTextHidden() {
        return textHidden;
    }

    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        Color accentColor = accent == null ? UiTheme.cyan() : accent.get();
        g2.setColor(UiTheme.alpha(accentColor, 210));
        int barY = Math.max(3, Math.min(8, h / 6));
        int barH = Math.max(6, h - 2 * barY);
        g2.fill(PaintUtils.rr(2, barY, 3, barH, 3));
        if (textHidden || w < minimumCompactContentWidth()) {
            g2.dispose();
            return;
        }
        g2.setFont(UiTheme.font(Font.BOLD, 11));
        g2.setColor(accentColor);
        boolean compact = h < COMPACT_TEXT_BELOW || w < minimumContentWidth();
        if (compact) {
            FontMetrics fm = g2.getFontMetrics();
            int baseline = (h + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString("УГОЛ " + corner, TEXT_X, baseline);
            g2.dispose();
            return;
        }
        g2.drawString("УГОЛ " + corner, TEXT_X, h / 2 - 3);
        g2.setFont(UiTheme.font(Font.PLAIN, 11));
        g2.setColor(UiTheme.textMuted());
        int from = (corner - 1) * Assignment.WINDOWS_PER_CORNER + 1;
        int to = corner * Assignment.WINDOWS_PER_CORNER;
        g2.drawString("окна " + from + "–" + to, TEXT_X, h / 2 + 11);
        g2.dispose();
    }
}
