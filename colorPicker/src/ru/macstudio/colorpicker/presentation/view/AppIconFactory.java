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
        return createAppIcon(64);
    }

    /** Значок заданного размера с той же геометрией (Dock macOS, .icns). */
    public static BufferedImage createAppIcon(int size) {
        int s = size;
        double k = s / 64.0;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        UiTheme.aa(g);
        g.setPaint(new GradientPaint(0, 0, UiTheme.PINK, s, s, UiTheme.PURPLE));
        g.fill(PaintUtils.rr(4 * k, 4 * k, s - 8 * k, s - 8 * k, 16 * k));
        g.setPaint(new GradientPaint(0, 4, UiTheme.alpha(Color.WHITE, 80), 0,
                (float) (s * 0.5), UiTheme.alpha(Color.WHITE, 0)));
        g.fill(PaintUtils.rr(6 * k, 6 * k, s - 12 * k, s * 0.42, 13 * k));
        g.setColor(UiTheme.alpha(Color.WHITE, 110));
        g.setStroke(new BasicStroke((float) (1.6 * k)));
        g.draw(PaintUtils.rr(5 * k, 5 * k, s - 10 * k, s - 10 * k, 15 * k));
        Color[] dots = {UiTheme.ICE, UiTheme.CYAN, UiTheme.CORAL, Color.WHITE};
        int[] xs = {17, 35, 17, 35};
        int[] ys = {17, 17, 35, 35};
        for (int i = 0; i < 4; i++) {
            g.setColor(dots[i]);
            g.fill(PaintUtils.rr(xs[i] * k, ys[i] * k, 12 * k, 12 * k, 5 * k));
        }
        g.dispose();
        return img;
    }
}
