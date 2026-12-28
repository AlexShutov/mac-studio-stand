package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.util.function.Supplier;

public final class PillLabel extends JComponent implements ThemeAware {
    private String text;
    private Supplier<Color> accent;
    private Supplier<Color> textColor;

    public PillLabel(String text, Supplier<Color> accent, Supplier<Color> textColor) {
        this.text = text;
        this.accent = accent;
        this.textColor = textColor;
        setFont(UiTheme.font(Font.BOLD, 11));
        updateSize();
    }

    public void set(String text, Supplier<Color> accent, Supplier<Color> textColor) {
        this.text = text;
        this.accent = accent;
        this.textColor = textColor;
        updateSize();
        revalidate();
        repaint();
    }

    public void applyTheme() {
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
        Color accentColor = accent == null ? UiTheme.cyan() : accent.get();
        Color textToken = textColor == null ? UiTheme.ice() : textColor.get();
        g2.setColor(UiTheme.alpha(accentColor, 34));
        g2.fill(PaintUtils.rr(1, 1, w - 2, h - 2, h));
        g2.setColor(UiTheme.alpha(accentColor, 150));
        g2.setStroke(new BasicStroke(1.1f));
        g2.draw(PaintUtils.rr(1.5, 1.5, w - 3, h - 3, h - 1));
        g2.setFont(getFont());
        g2.setColor(textToken);
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text == null ? "" : text, (w - fm.stringWidth(text == null ? "" : text)) / 2,
                (h + fm.getAscent() - fm.getDescent()) / 2);
        g2.dispose();
    }
}
