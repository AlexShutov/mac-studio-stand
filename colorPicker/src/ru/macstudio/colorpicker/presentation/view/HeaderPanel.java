package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;
import java.util.function.IntSupplier;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/** Шапка окна: градиентный фон с акцентной линией, логотип и заголовок приложения. */
public final class HeaderPanel extends JPanel implements ThemeAware {

    private final JPanel brand;
    private final BrandMark brandMark;
    private final JPanel titles;
    private final JLabel title;
    private final JLabel subtitle;
    private final IntSupplier fillWidth;
    private int appliedWidth = -1;

    public HeaderPanel() {
        this(null);
    }

    /** @param fillWidth ширина заливки шапки в пикселях (≤0 — fallback по ширине бренда) */
    public HeaderPanel(IntSupplier fillWidth) {
        super(new BorderLayout());
        this.fillWidth = fillWidth;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(10, 22, 10, 20));
        setPreferredSize(new Dimension(100, 78));

        brand = new JPanel(new BorderLayout(14, 0));
        brand.setOpaque(false);
        brandMark = new BrandMark();
        brand.add(brandMark, BorderLayout.WEST);

        titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        title = new JLabel(titleHtml(false));
        title.setFont(UiTheme.font(Font.BOLD, 22));
        title.setForeground(UiTheme.text());
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        subtitle = new JLabel("Подбор цветов светодиодов WS2812B 5050 для 44 окон угловых панелей");
        subtitle.setFont(UiTheme.font(Font.PLAIN, 12));
        subtitle.setForeground(UiTheme.textMuted());
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        titles.add(Box.createVerticalGlue());
        titles.add(title);
        titles.add(Box.createVerticalStrut(2));
        titles.add(subtitle);
        titles.add(Box.createVerticalGlue());
        brand.add(titles, BorderLayout.CENTER);
        add(brand, BorderLayout.WEST);
    }

    private void applyResponsive(int width) {
        int w = width <= 0 ? Integer.MAX_VALUE : width;
        if (w == appliedWidth) {
            return;
        }
        appliedWidth = w;
        boolean showTitle = w >= 260;
        boolean showSubtitle = w >= 720;
        boolean shortTitle = w < 450;
        title.setText(titleHtml(shortTitle));
        title.setVisible(showTitle);
        subtitle.setVisible(showSubtitle && showTitle);
    }

    private static String titleHtml(boolean shortTitle) {
        String brandColor = UiTheme.hex(UiTheme.pink());
        return shortTitle
                ? "<html><span style='color:" + brandColor + "'>MAC STUDIO</span></html>"
                : "<html><span style='color:" + brandColor + "'>MAC STUDIO</span> · COLOR PICKER</html>";
    }

    /** Переустановка HTML-цвета бренда и цветов подписей после смены темы. */
    public void applyTheme() {
        title.setForeground(UiTheme.text());
        subtitle.setForeground(UiTheme.textMuted());
        appliedWidth = -1;
        applyResponsive(getWidth() > 0 ? getWidth() : Integer.MAX_VALUE);
        brandMark.applyTheme();
        repaint();
    }

    @Override
    public void doLayout() {
        applyResponsive(getWidth());
        super.doLayout();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int w = getWidth();
        int h = getHeight();
        int requested = fillWidth == null ? -1 : fillWidth.getAsInt();
        int leftW = requested > 0
                ? Math.max(0, Math.min(w, requested))
                : Math.max(0, Math.min(w, brand.getPreferredSize().width + getInsets().left + getInsets().right));
        if (leftW <= 0) {
            leftW = w;
        }
        g2.setPaint(new GradientPaint(0, 0, UiTheme.bgDeep(), leftW, h, UiTheme.mix(UiTheme.bgDeep(), UiTheme.bg(), 0.85)));
        g2.fillRect(0, 0, leftW, h);
        float[] fr = {0f, 1f};
        g2.setPaint(new RadialGradientPaint(new Point2D.Float(Math.max(0f, leftW - 150f), h / 2f),
                Math.max(180f, h * 3.2f), fr,
                new Color[]{UiTheme.alpha(UiTheme.pink(), 42), UiTheme.alpha(UiTheme.pink(), 0)}));
        g2.fillRect(0, 0, leftW, h);
        g2.setPaint(new RadialGradientPaint(new Point2D.Float(leftW * 0.38f, h / 2f), 240f,
                fr, new Color[]{UiTheme.alpha(UiTheme.cyan(), 20), UiTheme.alpha(UiTheme.cyan(), 0)}));
        g2.fillRect(0, 0, leftW, h);
        g2.setPaint(new GradientPaint(0, h - 2, UiTheme.pink(), leftW / 2f, h - 2, UiTheme.purple()));
        g2.fillRect(0, h - 2, leftW / 2, 2);
        g2.setPaint(new GradientPaint(leftW / 2f, h - 2, UiTheme.purple(), leftW, h - 2, UiTheme.cyan()));
        g2.fillRect(leftW / 2, h - 2, leftW - leftW / 2, 2);
        g2.setColor(UiTheme.alpha(Color.BLACK, 120));
        g2.fillRect(0, h - 3, leftW, 1);
        g2.dispose();
    }
}
