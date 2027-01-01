package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.Shape;

public final class WindowTile extends JComponent {
    public static final int MIN_TILE_HEIGHT = 20;
    private Assignment.Entry entry;
    private boolean fallback;
    private boolean selected;
    private boolean textVisible = true;

    public WindowTile(Assignment.Entry entry, boolean fallback) {
        this.entry = entry;
        this.fallback = fallback;
        setPreferredSize(new Dimension(46, 44));
        setMinimumSize(new Dimension(22, MIN_TILE_HEIGHT));
        setToolTipText(tooltip(entry, fallback));
    }

    public void setEntry(Assignment.Entry entry, boolean fallback) {
        this.entry = entry;
        this.fallback = fallback;
        setToolTipText(tooltip(entry, fallback));
        repaint();
    }

    /** Скрытие всех надписей плитки (номер окна и строка «о.XX · цN») при уплотнении. */
    public void setTextVisible(boolean visible) {
        if (textVisible == visible) {
            return;
        }
        textVisible = visible;
        repaint();
    }

    public boolean isTextVisible() {
        return textVisible;
    }

    /** Подсветка плитки: внешняя линия ICE и светлый внутренний кант; размер не меняется. */
    public void setSelected(boolean selected) {
        if (this.selected == selected) {
            return;
        }
        this.selected = selected;
        repaint();
    }

    public boolean isSelected() {
        return selected;
    }

    private static String tooltip(Assignment.Entry e, boolean fallback) {
        String cycle = fallback
                ? "Резервный цикл: цвет роли «Нижняя подсветка» (1 цвет)"
                : "Цвет цикла №" + (e.colorIndexInCycle() + 1);
        return "<html><b>Окно " + e.window() + "</b> · угол " + e.corner() + ", окно в углу "
                + String.format("%02d", e.windowInCorner()) + "<br>" + e.model() + ".m3d<br>"
                + e.color().fullLabel() + " · " + e.color().hex() + "<br>" + cycle + "</html>";
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int w = getWidth();
        int h = getHeight();
        float scale = Math.min(1f, Math.min(w, h) / 44f);
        double radius = Math.max(4.0, 13.0 * scale);
        Color c = UiTheme.awt(entry.color());
        Shape rr = PaintUtils.rr(1, 1, w - 2, h - 2, radius);
        g2.setPaint(new GradientPaint(0, 0, UiTheme.brighten(c, 0.16), 0, h, UiTheme.mix(c, Color.BLACK, 0.12)));
        g2.fill(rr);
        g2.setPaint(new GradientPaint(0, 1, UiTheme.alpha(Color.WHITE, 55), 0, (float) (h * 0.5), UiTheme.alpha(Color.WHITE, 0)));
        g2.fill(PaintUtils.rr(2, 2, w - 4, h * 0.48, Math.max(3.0, radius - 2.0)));
        if (selected) {
            g2.setColor(UiTheme.ice());
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(PaintUtils.rr(1.5, 1.5, w - 3, h - 3, Math.max(3.0, radius - 1.0)));
            g2.setColor(UiTheme.alpha(Color.WHITE, 200));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(PaintUtils.rr(4, 4, w - 8, h - 8, Math.max(2.5, radius - 3.5)));
        } else {
            g2.setColor(UiTheme.alpha(Color.WHITE, 70));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(PaintUtils.rr(1.5, 1.5, w - 3, h - 3, Math.max(3.0, radius - 1.0)));
            g2.setColor(UiTheme.alpha(Color.BLACK, 60));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(PaintUtils.rr(0.5, 0.5, w - 1, h - 1, radius));
        }
        if (!textVisible) {
            g2.dispose();
            return;
        }

        Color text = entry.color().prefersDarkText() ? UiTheme.onColorDark() : UiTheme.onColorLight();
        g2.setColor(text);
        String num = String.valueOf(entry.window());
        g2.setFont(UiTheme.font(Font.BOLD, 16));
        FontMetrics fm = g2.getFontMetrics();
        int cx = w / 2;
        g2.drawString(num, cx - fm.stringWidth(num) / 2, h / 2 + 1);
        g2.setFont(UiTheme.font(Font.PLAIN, 9));
        fm = g2.getFontMetrics();
        String small = String.format("о.%02d · ц%d", entry.windowInCorner(), entry.colorIndexInCycle() + 1);
        g2.setColor(UiTheme.alpha(text, 205));
        g2.drawString(small, Math.max(2, cx - fm.stringWidth(small) / 2), h - 8);
        g2.dispose();
    }
}
