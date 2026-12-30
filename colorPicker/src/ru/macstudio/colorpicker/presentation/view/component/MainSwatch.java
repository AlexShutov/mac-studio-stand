package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Graphics;

public final class MainSwatch extends JComponent {
    private AppColor color;

    public MainSwatch(AppColor color) {
        this.color = color;
        setPreferredSize(new Dimension(190, 138));
        setMinimumSize(new Dimension(150, 110));
    }

    public void setColor(AppColor color) {
        this.color = color;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int w = getWidth();
        int h = getHeight();
        PaintUtils.paintSwatch(g2, 14, 12, w - 28, h - 24, 22, UiTheme.awt(color), true);
        Color text = color.prefersDarkText() ? UiTheme.onColorDark() : UiTheme.onColorLight();
        g2.setColor(text);
        g2.setFont(UiTheme.mono(Font.BOLD, 17));
        FontMetrics fm = g2.getFontMetrics();
        int cx = w / 2;
        String hex = color.hex();
        g2.drawString(hex, cx - fm.stringWidth(hex) / 2, h / 2 - 1);
        g2.setFont(UiTheme.font(Font.PLAIN, 11));
        fm = g2.getFontMetrics();
        String rgb = "RGB " + color.rgbText();
        g2.setColor(UiTheme.alpha(text, color.prefersDarkText() ? 190 : 220));
        g2.drawString(rgb, cx - fm.stringWidth(rgb) / 2, h / 2 + 17);
        g2.dispose();
    }
}
