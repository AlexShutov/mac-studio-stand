package ru.macstudio.colorpicker.presentation.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.PaintUtils;

/** Фабрика значка окна приложения (64×64, градиент и 4 светодиодных «окна»). */
public final class AppIconFactory {

    private AppIconFactory() {
    }

    public static BufferedImage createAppIcon() {
        int s = 64;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        UiTheme.aa(g);
        g.setPaint(new GradientPaint(0, 0, UiTheme.PINK, s, s, UiTheme.PURPLE));
        g.fill(PaintUtils.rr(4, 4, s - 8, s - 8, 16));
        g.setPaint(new GradientPaint(0, 4, UiTheme.alpha(Color.WHITE, 80), 0,
                (float) (s * 0.5), UiTheme.alpha(Color.WHITE, 0)));
        g.fill(PaintUtils.rr(6, 6, s - 12, s * 0.42, 13));
        g.setColor(UiTheme.alpha(Color.WHITE, 110));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(PaintUtils.rr(5, 5, s - 10, s - 10, 15));
        Color[] dots = {UiTheme.ICE, UiTheme.CYAN, UiTheme.CORAL, Color.WHITE};
        int[] xs = {17, 35, 17, 35};
        int[] ys = {17, 17, 35, 35};
        for (int i = 0; i < 4; i++) {
            g.setColor(dots[i]);
            g.fill(PaintUtils.rr(xs[i], ys[i], 12, 12, 5));
        }
        g.dispose();
        return img;
    }
}
