package ru.macstudio.colorpicker.presentation.view;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;
import java.util.function.IntSupplier;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import net.miginfocom.swing.MigLayout;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.Compressible;

/**
 * Шапка окна: градиентный фон с акцентной линией, логотип и заголовок приложения.
 * Вертикальные состояния FULL → NO_SUBTITLE → COLLAPSED и горизонтальные ступени
 * (пороги — в {@link ColorPickerLayoutState}) применяет оркестратор через {@link Compressible};
 * раскладка шапки внутри — MigLayout, без побочных мутаций в doLayout.
 */
public final class HeaderPanel extends JPanel implements ThemeAware, Compressible {

    public enum State { FULL, NO_SUBTITLE, COLLAPSED }

    private final JPanel brand;
    private final BrandMark brandMark;
    private final JPanel titles;
    private final JLabel title;
    private final JLabel subtitle;
    private final IntSupplier fillWidth;
    private State verticalState = State.FULL;
    private int horizontalLevel;

    public HeaderPanel() {
        this(null);
    }

    /** @param fillWidth ширина заливки шапки в пикселях (≤0 — fallback по ширине бренда) */
    public HeaderPanel(IntSupplier fillWidth) {
        super(new MigLayout("insets 10 22 10 20, fillx, filly, hidemode 3",
                "[grow]", "[grow]"));
        this.fillWidth = fillWidth;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(10, 22, 10, 20));
        setPreferredSize(new Dimension(100, ColorPickerLayoutState.HEADER_FULL_HEIGHT));

        brand = new JPanel(new MigLayout("insets 0, fillx, filly, hidemode 3",
                "[46!]14[grow]", "[center]"));
        brand.setOpaque(false);
        brandMark = new BrandMark();
        brand.add(brandMark, "w 46!, h 46!, growy");

        titles = new JPanel(new MigLayout("insets 0, fillx, hidemode 3", "[grow]", "[]2[]"));
        titles.setOpaque(false);
        title = new JLabel(titleHtml(false));
        title.setFont(UiTheme.font(Font.BOLD, 22));
        title.setForeground(UiTheme.text());
        subtitle = new JLabel("Подбор цветов светодиодов WS2812B 5050 для 44 окон угловых панелей");
        subtitle.setFont(UiTheme.font(Font.PLAIN, 12));
        subtitle.setForeground(UiTheme.textMuted());
        titles.add(title, "growx");
        titles.add(subtitle, "growx");
        brand.add(titles, "grow");
        add(brand, "grow");
        applyState();
    }

    /** Вертикальное состояние шапки. */
    public State verticalState() {
        return verticalState;
    }

    /** Горизонтальная ступень деградации шапки (0 полная … 3 только знак). */
    public int horizontalLevel() {
        return horizontalLevel;
    }

    private boolean titleVisible() {
        return verticalState != State.COLLAPSED && horizontalLevel < 3;
    }

    private boolean subtitleVisible() {
        return verticalState == State.FULL && horizontalLevel == 0;
    }

    private boolean shortTitle() {
        return horizontalLevel >= 2;
    }

    private void applyState() {
        boolean collapsed = verticalState == State.COLLAPSED;
        title.setText(titleHtml(shortTitle()));
        title.setVisible(titleVisible());
        subtitle.setVisible(subtitleVisible());
        brand.setVisible(!collapsed);
        setComponentConstraints(titles, title, title.isVisible() ? "growx" : "hidemode 3, h 0:0:0");
        setComponentConstraints(titles, subtitle, subtitle.isVisible() ? "growx" : "hidemode 3, h 0:0:0");
        setComponentConstraints(this, brand, collapsed ? "hidemode 3, h 0:0:0" : "grow");
        revalidateHeader();
        repaint();
    }

    private static void setComponentConstraints(Container parent, Component child, String constraints) {
        if (parent.getLayout() instanceof MigLayout mig) {
            mig.setComponentConstraints(child, constraints);
        }
    }

    private void revalidateHeader() {
        if (SwingUtilities.isEventDispatchThread()) {
            revalidate();
        } else {
            revalidate();
            SwingUtilities.invokeLater(this::revalidate);
        }
    }

    private static String titleHtml(boolean shortTitle) {
        String brandColor = UiTheme.hex(UiTheme.pink());
        return shortTitle
                ? "<html><span style='color:" + brandColor + "'>MAC STUDIO</span></html>"
                : "<html><span style='color:" + brandColor + "'>MAC STUDIO</span> · COLOR PICKER</html>";
    }

    /** Динамическая высота NO_SUBTITLE по фактическому контенту (бренд/заголовок) и полям. */
    public int noSubtitleHeight() {
        Insets in = getInsets();
        int titleHeight = title.getPreferredSize().height;
        int brandHeight = brandMark.getPreferredSize().height;
        int content = Math.max(brandHeight, titleHeight);
        int height = in.top + in.bottom + content;
        return Math.max(0, Math.min(ColorPickerLayoutState.HEADER_FULL_HEIGHT, height));
    }

    /** Предпочтительная высота текущего вертикального состояния шапки. */
    public int preferredHeight() {
        if (verticalState == State.COLLAPSED) {
            return 0;
        }
        if (verticalState == State.NO_SUBTITLE) {
            return noSubtitleHeight();
        }
        return ColorPickerLayoutState.HEADER_FULL_HEIGHT;
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension base = super.getPreferredSize();
        return new Dimension(base.width, preferredHeight());
    }

    @Override
    public Dimension getMinimumSize() {
        Dimension base = super.getMinimumSize();
        return new Dimension(base.width, preferredHeight());
    }

    /** Переустановка HTML-цвета бренда и цветов подписей после смены темы. */
    public void applyTheme() {
        title.setForeground(UiTheme.text());
        subtitle.setForeground(UiTheme.textMuted());
        brandMark.applyTheme();
        applyState();
        repaint();
    }

    @Override
    public int freeReserve(Axis axis) {
        return 0;
    }

    @Override
    public int nextStepRelease(Axis axis) {
        if (axis == Axis.VERTICAL) {
            if (verticalState == State.FULL) {
                return Math.max(0, ColorPickerLayoutState.HEADER_FULL_HEIGHT - noSubtitleHeight());
            }
            if (verticalState == State.NO_SUBTITLE) {
                return noSubtitleHeight();
            }
            return 0;
        }
        if (horizontalLevel >= 3) {
            return 0;
        }
        return horizontalStepRelease(horizontalLevel);
    }

    private int horizontalStepRelease(int fromLevel) {
        if (fromLevel == 0) {
            return Math.max(1, subtitle.getPreferredSize().width);
        }
        if (fromLevel == 1) {
            int full = labelWidth(titleHtml(false));
            int shortW = labelWidth(titleHtml(true));
            return Math.max(1, full - shortW);
        }
        if (fromLevel == 2) {
            return Math.max(1, labelWidth(titleHtml(true)));
        }
        return 0;
    }

    private int labelWidth(String html) {
        JLabel probe = new JLabel(html);
        probe.setFont(title.getFont());
        return probe.getPreferredSize().width;
    }

    @Override
    public int applyNextStep(Axis axis) {
        if (axis == Axis.VERTICAL) {
            if (verticalState == State.FULL) {
                int released = nextStepRelease(Axis.VERTICAL);
                verticalState = State.NO_SUBTITLE;
                applyState();
                return released;
            }
            if (verticalState == State.NO_SUBTITLE) {
                int released = noSubtitleHeight();
                verticalState = State.COLLAPSED;
                applyState();
                return released;
            }
            return 0;
        }
        if (horizontalLevel >= 3) {
            return 0;
        }
        int released = horizontalStepRelease(horizontalLevel);
        horizontalLevel++;
        applyState();
        return released;
    }

    @Override
    public int restoreStep(Axis axis) {
        if (axis == Axis.VERTICAL) {
            if (verticalState == State.COLLAPSED) {
                verticalState = State.NO_SUBTITLE;
                int occupied = noSubtitleHeight();
                applyState();
                return occupied;
            }
            if (verticalState == State.NO_SUBTITLE) {
                int occupied = Math.max(0, ColorPickerLayoutState.HEADER_FULL_HEIGHT - noSubtitleHeight());
                verticalState = State.FULL;
                applyState();
                return occupied;
            }
            return 0;
        }
        if (horizontalLevel <= 0) {
            return 0;
        }
        horizontalLevel--;
        int occupied = horizontalStepRelease(horizontalLevel);
        applyState();
        return occupied;
    }

    @Override
    public boolean isDegraded(Axis axis) {
        if (axis == Axis.VERTICAL) {
            return verticalState != State.FULL;
        }
        return horizontalLevel > 0;
    }

    @Override
    public int degradedLevel(Axis axis) {
        if (axis == Axis.VERTICAL) {
            return switch (verticalState) {
                case FULL -> 0;
                case NO_SUBTITLE -> 1;
                case COLLAPSED -> 2;
            };
        }
        return horizontalLevel;
    }

    @Override
    public int unstretchedExtent(Axis axis, int crossExtent) {
        return axis == Axis.VERTICAL ? preferredHeight() : 0;
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (verticalState == State.COLLAPSED || getHeight() <= 0 || getWidth() <= 0) {
            return;
        }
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
