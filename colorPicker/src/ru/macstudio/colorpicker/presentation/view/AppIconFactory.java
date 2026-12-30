package ru.macstudio.colorpicker.presentation.view;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.util.List;

import javax.imageio.ImageIO;

import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.PaintUtils;

/**
 * Значок приложения: необязательный растровый ресурс темы {@code MacStudio.iconResource}
 * (dark → /assets/app_icon.png, wildberries → /assets/app_icon_wb.png). При отсутствии или
 * ошибке ресурса — векторная иконка из текущих токенов pink/purple/cyan/ice/onAccent.
 */
public final class AppIconFactory {
    private AppIconFactory() {
    }

    /** Набор иконок окон приложения из текущей темы. */
    public static List<Image> createWindowIcons() {
        return List.of(createAppIcon(64), createAppIcon(256), createAppIcon(1024));
    }

    public static BufferedImage createAppIcon() {
        return createAppIcon(64);
    }

    /** Значок заданного размера из растрового ассета (или запасной векторной геометрии). */
    public static BufferedImage createAppIcon(int size) {
        int s = size <= 0 ? 64 : size;
        String resource = UiTheme.iconResource();
        BufferedImage master = resource == null ? null : loadRasterIcon(resource);
        if (master == null) {
            return createVectorIcon(s);
        }
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(master, 0, 0, s, s, null);
        g.dispose();
        return img;
    }

    private static BufferedImage loadRasterIcon(String resource) {
        try {
            URL url = AppIconFactory.class.getResource(resource);
            if (url == null) {
                return null;
            }
            BufferedImage loaded = ImageIO.read(url);
            if (loaded == null) {
                return null;
            }
            BufferedImage argb = new BufferedImage(loaded.getWidth(), loaded.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = argb.createGraphics();
            g.drawImage(loaded, 0, 0, null);
            g.dispose();
            return argb;
        } catch (Exception ex) {
            return null;
        }
    }

    private static BufferedImage createVectorIcon(int size) {
        int s = size;
        double k = s / 64.0;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        UiTheme.aa(g);
        g.setPaint(new GradientPaint(0, 0, UiTheme.pink(), s, s, UiTheme.purple()));
        g.fill(PaintUtils.rr(4 * k, 4 * k, s - 8 * k, s - 8 * k, 16 * k));
        g.setPaint(new GradientPaint(0, 4, UiTheme.alpha(Color.WHITE, 80), 0,
                (float) (s * 0.5), UiTheme.alpha(Color.WHITE, 0)));
        g.fill(PaintUtils.rr(6 * k, 6 * k, s - 12 * k, s * 0.42, 13 * k));
        g.setColor(UiTheme.alpha(Color.WHITE, 110));
        g.setStroke(new BasicStroke((float) (1.6 * k)));
        g.draw(PaintUtils.rr(5 * k, 5 * k, s - 10 * k, s - 10 * k, 15 * k));
        Color[] dots = {UiTheme.ice(), UiTheme.cyan(), UiTheme.coral(), UiTheme.onAccent()};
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
