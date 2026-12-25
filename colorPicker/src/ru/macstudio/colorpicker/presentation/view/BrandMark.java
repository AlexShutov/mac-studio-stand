package ru.macstudio.colorpicker.presentation.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;

import javax.swing.JComponent;

import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.PaintUtils;

/** Логотип приложения: скруглённый квадрат с четырьмя «окнами»-светодиодами. */
public final class BrandMark extends JComponent {

    public BrandMark() {
        setPreferredSize(new Dimension(46, 46));
        setMinimumSize(new Dimension(46, 46));
        setMaximumSize(new Dimension(46, 46));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int s = Math.min(getWidth(), getHeight());
        int ox = (getWidth() - s) / 2;
        int oy = (getHeight() - s) / 2;
        for (int i = 4; i >= 1; i--) {
            g2.setColor(UiTheme.alpha(UiTheme.PURPLE, 16));
            g2.fill(PaintUtils.rr(ox - i * 1.5 + 2, oy - i * 1.5 + 2, s + i * 3 - 4, s + i * 3 - 4, 16 + i));
        }
        g2.setPaint(new GradientPaint(ox, oy, UiTheme.PINK, ox + s, oy + s, UiTheme.PURPLE));
        g2.fill(PaintUtils.rr(ox + 2, oy + 2, s - 4, s - 4, 14));
        g2.setPaint(new GradientPaint(0, oy + 2, UiTheme.alpha(Color.WHITE, 95), 0,
                (float) (oy + s * 0.55), UiTheme.alpha(Color.WHITE, 0)));
        g2.fill(PaintUtils.rr(ox + 4, oy + 4, s - 8, s * 0.5, 11));
        g2.setColor(UiTheme.alpha(Color.WHITE, 120));
        g2.setStroke(new BasicStroke(1.4f));
        g2.draw(PaintUtils.rr(ox + 3, oy + 3, s - 6, s - 6, 13));
        Color[] dots = {UiTheme.ICE, UiTheme.CYAN, UiTheme.CORAL, Color.WHITE};
        int d = 10;
        int x1 = ox + s / 2 - d - 3;
        int x2 = ox + s / 2 + 3;
        int y1 = oy + s / 2 - d - 3;
        int y2 = oy + s / 2 + 3;
        int[][] pos = {{x1, y1}, {x2, y1}, {x1, y2}, {x2, y2}};
        for (int i = 0; i < 4; i++) {
            g2.setColor(UiTheme.alpha(Color.BLACK, 60));
            g2.fill(PaintUtils.rr(pos[i][0] + 1, pos[i][1] + 1, d, d, 4));
            g2.setColor(dots[i]);
            g2.fill(PaintUtils.rr(pos[i][0], pos[i][1], d, d, 4));
        }
        g2.dispose();
    }
}
