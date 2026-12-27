package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.LayoutManager;

public class CardPanel extends JPanel {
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
        g2.fill(PaintUtils.rr(0.5, 0.5, w - 1, h - 1, radius));
        g2.setColor(UiTheme.alpha(Color.WHITE, 16));
        g2.draw(PaintUtils.rr(1.2, 1.2, w - 2.4, h - 2.4, radius - 0.7));
        g2.setColor(border);
        g2.draw(PaintUtils.rr(0.5, 0.5, w - 1, h - 1, radius));
        g2.dispose();
    }
}
