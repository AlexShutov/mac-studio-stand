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
 * Значки приложения. Заголовок окна, диалоги и шапка используют растровый мастер
 * «вид модели сбоку» (/assets/app_icon_wb.png, тот же для обеих тем; при отсутствии
 * ресурса темы — векторная запасная иконка из токенов). Системная/упаковочная иконка
 * (Windows ICO, macOS ICNS, app-image) — отдельный прозрачный 3D-мастер со стороны угла
 * со знаками ∞ и ∯ (/assets/app_icon_app.png).
 */
public final class AppIconFactory {
    /** Ресурс мастера иконки окна/шапки (вид модели сбоку, обе темы используют один рисунок). */
    public static final String MASTER_RESOURCE = "/assets/app_icon_wb.png";
    /** Ресурс системной иконки приложения: прозрачный 3D-вид со стороны угла ∞/∯. */
    public static final String SYSTEM_MASTER_RESOURCE = "/assets/app_icon_app.png";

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
        return renderScaled(master, s);
    }

    /**
     * Значок заданного размера явно из мастера «вид модели сбоку» независимо от темы
     * и {@link UiTheme#iconResource()}.
     */
    public static BufferedImage createMasterIcon(int size) {
        return createIconFromResource(MASTER_RESOURCE, size);
    }

    /**
     * Системная/упаковочная иконка заданного размера из прозрачного 3D-мастера со стороны
     * угла ∞/∯ независимо от темы — для Windows ICO, macOS iconset и проверок.
     */
    public static BufferedImage createSystemIcon(int size) {
        return createIconFromResource(SYSTEM_MASTER_RESOURCE, size);
    }

    private static BufferedImage createIconFromResource(String resource, int size) {
        int s = size <= 0 ? 64 : size;
        BufferedImage master = loadRasterIcon(resource);
        if (master == null) {
            throw new IllegalStateException("Master icon resource is missing: " + resource);
        }
        return renderScaled(master, s);
    }

    /** Масштабирует готовый мастер (ARGB) в квадрат заданного размера тем же методом, что и иконки. */
    public static BufferedImage scaleMaster(BufferedImage master, int size) {
        if (master == null) {
            throw new IllegalArgumentException("Мастер иконки не задан");
        }
        return renderScaled(master, size <= 0 ? 64 : size);
    }

    private static BufferedImage renderScaled(BufferedImage master, int s) {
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

    /** Упрощённый векторный силуэт подставки сбоку: тёмная плитка, корпус, свечение, знак ∞. */
    private static BufferedImage createVectorIcon(int size) {
        int s = size;
        float k = s / 64f;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        UiTheme.aa(g);
        g.setPaint(new GradientPaint(0, 0, UiTheme.mix(UiTheme.purpleDark(), UiTheme.pink(), 0.25),
                0, s, UiTheme.bgDeep()));
        g.fill(PaintUtils.rr(2 * k, 2 * k, 60 * k, 60 * k, 13 * k));

        g.setPaint(new GradientPaint(0, 22 * k, UiTheme.mix(UiTheme.graphite(), UiTheme.text(), 0.18),
                0, 44 * k, UiTheme.mix(UiTheme.graphite(), UiTheme.bgDeep(), 0.55)));
        g.fill(PaintUtils.rr(8 * k, 22 * k, 48 * k, 22 * k, 4 * k));
        g.setPaint(new GradientPaint(0, 21 * k, UiTheme.mix(UiTheme.graphite(), UiTheme.text(), 0.35),
                0, 27 * k, UiTheme.mix(UiTheme.graphite(), UiTheme.bgDeep(), 0.25)));
        g.fill(PaintUtils.rr(8 * k, 21 * k, 48 * k, 6 * k, 4 * k));

        g.setColor(UiTheme.alpha(UiTheme.cyan(), 90));
        g.fill(PaintUtils.rr(6 * k, 44 * k, 52 * k, 8 * k, 4 * k));
        g.setPaint(new GradientPaint(10 * k, 0, UiTheme.cyan(), 54 * k, 0, UiTheme.pink()));
        g.fill(PaintUtils.rr(10 * k, 44 * k, 44 * k, 4 * k, 2 * k));

        fillTriangle(g, k, UiTheme.cyan(), 13, 28, 21, 26, 18, 34);
        fillTriangle(g, k, UiTheme.pink(), 22, 35, 30, 32, 27, 40);
        fillTriangle(g, k, UiTheme.cyan(), 51, 28, 43, 26, 46, 34);
        fillTriangle(g, k, UiTheme.pink(), 42, 35, 34, 32, 37, 40);

        int ow = Math.round(11 * k);
        int oh = Math.round(11 * k);
        int oxLeft = Math.round(21.5f * k);
        int oxRight = Math.round(31.5f * k);
        int oy = Math.round(28.5f * k);
        g.setColor(UiTheme.alpha(UiTheme.cyan(), 70));
        g.setStroke(new BasicStroke(4.6f * k));
        g.drawOval(oxLeft, oy, ow, oh);
        g.drawOval(oxRight, oy, ow, oh);
        g.setColor(UiTheme.cyan());
        g.setStroke(new BasicStroke(2.4f * k));
        g.drawOval(oxLeft, oy, ow, oh);
        g.drawOval(oxRight, oy, ow, oh);
        g.dispose();
        return img;
    }

    private static void fillTriangle(Graphics2D g, float k, Color color,
            int x1, int y1, int x2, int y2, int x3, int y3) {
        g.setColor(color);
        int[] xs = {Math.round(x1 * k), Math.round(x2 * k), Math.round(x3 * k)};
        int[] ys = {Math.round(y1 * k), Math.round(y2 * k), Math.round(y3 * k)};
        g.fillPolygon(xs, ys, 3);
    }
}
