package ru.macstudio.colorpicker.presentation.view.component;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JButton;

import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/**
 * Маленькая полупрозрачная квадратная кнопка с иконкой мусорной корзины — «очистить список».
 * Занимает 28×28 px, не содержит текста; подсказка и accessible name дают полное действие.
 */
public final class TrashButton extends JButton implements ThemeAware {
    public static final int SIZE = 28;
    public static final String ACTION_NAME = "Очистить список — удалить все выбранные цвета";
    private static final int BG_ALPHA_NORMAL = 135;
    private static final int BG_ALPHA_HOVER = 190;
    private static final int BG_ALPHA_PRESSED = 190;
    private static final int BG_ALPHA_DISABLED = 90;
    private static final int BORDER_ALPHA_NORMAL = 130;
    private static final int BORDER_ALPHA_HOVER = 175;
    private static final int BORDER_ALPHA_DISABLED = 100;
    private static final int ICON_ALPHA_NORMAL = 205;
    private static final int ICON_ALPHA_DISABLED = 130;
    private static final int FOCUS_ALPHA = 170;
    private static final float CORNER_RADIUS = 10f;
    private static final float BORDER_STROKE = 1.1f;
    private static final float FOCUS_STROKE = 1.3f;
    private static final float ICON_STROKE = 1.6f;
    private static final float LID_Y_RATIO = 0.30f;
    private static final float LID_HALF_RATIO = 0.30f;
    private static final float HANDLE_HALF_RATIO = 0.12f;
    private static final float HANDLE_HEIGHT = 2.4f;
    private static final float BIN_TOP_GAP = 2.2f;
    private static final float BIN_BOTTOM_RATIO = 0.82f;
    private static final float BIN_TOP_HALF_RATIO = 0.23f;
    private static final float BIN_BOTTOM_HALF_RATIO = 0.18f;
    private static final float SLAT_OFFSET_RATIO = 0.07f;
    private static final float SLAT_VERTICAL_INSET = 3.2f;
    private static final float HOVER_WHITE_MIX = 0.35f;
    private static final float FILL_INSET = 1f;
    private static final float FILL_SIZE_INSET = 2f;
    private static final float BORDER_INSET = 1.2f;
    private static final float BORDER_SIZE_INSET = 2.4f;
    private static final float FOCUS_INSET = 3f;
    private static final float FOCUS_SIZE_INSET = 6f;
    private static final float FOCUS_RADIUS_SHRINK = 2f;

    private final Supplier<Color> accent;

    public TrashButton(Supplier<Color> accent) {
        super();
        this.accent = accent;
        setPreferredSize(new Dimension(SIZE, SIZE));
        setMinimumSize(new Dimension(SIZE, SIZE));
        setMaximumSize(new Dimension(SIZE, SIZE));
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(ACTION_NAME);
        getAccessibleContext().setAccessibleName(ACTION_NAME);
    }

    @Override
    public void applyTheme() {
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int w = getWidth();
        int h = getHeight();
        boolean hover = getModel().isRollover();
        boolean pressed = getModel().isPressed();
        Color accentColor = accent.get();
        Color bg = pressed ? UiTheme.alpha(UiTheme.purpleDark(), BG_ALPHA_PRESSED)
                : (hover ? UiTheme.alpha(UiTheme.surfaceHover(), BG_ALPHA_HOVER)
                : UiTheme.alpha(UiTheme.surfaceRaised(), BG_ALPHA_NORMAL));
        Color border = hover ? UiTheme.alpha(accentColor, BORDER_ALPHA_HOVER)
                : UiTheme.alpha(UiTheme.borderLight(), BORDER_ALPHA_NORMAL);
        if (!isEnabled()) {
            bg = UiTheme.alpha(UiTheme.surfaceRaised(), BG_ALPHA_DISABLED);
            border = UiTheme.alpha(UiTheme.border(), BORDER_ALPHA_DISABLED);
        }
        g2.setColor(bg);
        g2.fill(PaintUtils.rr(FILL_INSET, FILL_INSET, w - FILL_SIZE_INSET, h - FILL_SIZE_INSET, CORNER_RADIUS));
        g2.setColor(border);
        g2.setStroke(new BasicStroke(BORDER_STROKE));
        g2.draw(PaintUtils.rr(BORDER_INSET, BORDER_INSET, w - BORDER_SIZE_INSET, h - BORDER_SIZE_INSET,
                CORNER_RADIUS));
        if (isFocusOwner()) {
            g2.setColor(UiTheme.alpha(UiTheme.ice(), FOCUS_ALPHA));
            g2.setStroke(new BasicStroke(FOCUS_STROKE));
            g2.draw(PaintUtils.rr(FOCUS_INSET, FOCUS_INSET, w - FOCUS_SIZE_INSET, h - FOCUS_SIZE_INSET,
                    CORNER_RADIUS - FOCUS_RADIUS_SHRINK));
        }
        Color icon = !isEnabled() ? UiTheme.alpha(UiTheme.textMuted(), ICON_ALPHA_DISABLED)
                : (hover ? UiTheme.mix(accentColor, Color.WHITE, HOVER_WHITE_MIX)
                : UiTheme.alpha(UiTheme.textSoft(), ICON_ALPHA_NORMAL));
        g2.setColor(icon);
        g2.setStroke(new BasicStroke(ICON_STROKE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        float cx = w / 2f;
        float lidY = h * LID_Y_RATIO;
        float lidHalf = w * LID_HALF_RATIO;
        float handleHalf = w * HANDLE_HALF_RATIO;
        g2.draw(new Line2D.Float(cx - lidHalf, lidY, cx + lidHalf, lidY));
        g2.draw(new Line2D.Float(cx - handleHalf, lidY - HANDLE_HEIGHT, cx + handleHalf, lidY - HANDLE_HEIGHT));
        g2.draw(new Line2D.Float(cx - handleHalf, lidY - HANDLE_HEIGHT, cx - handleHalf, lidY));
        g2.draw(new Line2D.Float(cx + handleHalf, lidY - HANDLE_HEIGHT, cx + handleHalf, lidY));
        float topY = lidY + BIN_TOP_GAP;
        float bottomY = h * BIN_BOTTOM_RATIO;
        float topHalf = w * BIN_TOP_HALF_RATIO;
        float bottomHalf = w * BIN_BOTTOM_HALF_RATIO;
        Path2D.Float bin = new Path2D.Float();
        bin.moveTo(cx - topHalf, topY);
        bin.lineTo(cx - bottomHalf, bottomY);
        bin.lineTo(cx + bottomHalf, bottomY);
        bin.lineTo(cx + topHalf, topY);
        g2.draw(bin);
        float slatX = w * SLAT_OFFSET_RATIO;
        g2.draw(new Line2D.Float(cx - slatX, topY + SLAT_VERTICAL_INSET,
                cx - slatX, bottomY - SLAT_VERTICAL_INSET));
        g2.draw(new Line2D.Float(cx + slatX, topY + SLAT_VERTICAL_INSET,
                cx + slatX, bottomY - SLAT_VERTICAL_INSET));
        g2.dispose();
    }
}
