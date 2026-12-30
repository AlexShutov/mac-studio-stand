package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;

import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/** Общие примитивы отрисовки: скруглённый прямоугольник, свотч, обводка выделения, обрезка текста. */
public final class PaintUtils {

    private PaintUtils() {
    }

    public static Shape rr(double x, double y, double w, double h, double r) {
        return new RoundRectangle2D.Double(x, y, w, h, r, r);
    }

    /** Свотч с градиентом, бликом и мягким свечением. */
    public static void paintSwatch(Graphics2D g, double x, double y, double w, double h, double radius,
                                   Color color, boolean glow) {
        if (glow) {
            for (int i = 5; i >= 1; i--) {
                g.setColor(UiTheme.alpha(color, 14));
                double d = i * 1.6;
                g.fill(rr(x - d, y - d, w + 2 * d, h + 2 * d, radius + d));
            }
        }
        g.setPaint(new GradientPaint((float) x, (float) y, UiTheme.brighten(color, 0.20),
                (float) (x + w), (float) (y + h), UiTheme.mix(color, Color.BLACK, 0.10)));
        g.fill(rr(x, y, w, h, radius));
        g.setPaint(new GradientPaint(0, (float) y, UiTheme.alpha(Color.WHITE, 75),
                0, (float) (y + h * 0.55), UiTheme.alpha(Color.WHITE, 0)));
        g.fill(rr(x + 1, y + 1, w - 2, h * 0.55, Math.max(1, radius - 1)));
        g.setColor(UiTheme.alpha(Color.WHITE, 85));
        g.setStroke(new BasicStroke(1.15f));
        g.draw(rr(x + 0.6, y + 0.6, w - 1.2, h - 1.2, radius));
        g.setColor(UiTheme.alpha(Color.BLACK, 65));
        g.setStroke(new BasicStroke(1f));
        g.draw(rr(x - 0.5, y - 0.5, w + 1, h + 1, radius + 0.5));
    }

    public static void truncateDraw(Graphics2D g, String text, Font font, int x, int baseline, int maxWidth) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        String s = text;
        if (fm.stringWidth(s) > maxWidth) {
            int ell = fm.stringWidth("…");
            while (s.length() > 1 && fm.stringWidth(s) + ell > maxWidth) {
                s = s.substring(0, s.length() - 1);
            }
            s = s + "…";
        }
        g.drawString(s, x, baseline);
    }

    /** Чистая светло-синяя обводка выделенного свотча: одна рамка ~2.4 px без свечения и колец. */
    public static void paintSelectionOutline(Graphics2D g, double x, double y, double w, double h, double radius) {
        g.setColor(UiTheme.ice());
        g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(rr(x, y, w, h, radius));
    }
}
