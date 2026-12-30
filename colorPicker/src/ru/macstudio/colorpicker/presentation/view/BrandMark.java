package ru.macstudio.colorpicker.presentation.view;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import javax.swing.JComponent;

import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/** Логотип приложения в шапке: студия с нижней подсветкой из ассета иконки (без фона). */
public final class BrandMark extends JComponent implements ThemeAware {
    private static final int ICON_RENDER_SIZE = 256;
    private BufferedImage icon = AppIconFactory.createAppIcon(ICON_RENDER_SIZE);

    public BrandMark() {
        setPreferredSize(new Dimension(46, 46));
        setMinimumSize(new Dimension(46, 46));
        setMaximumSize(new Dimension(46, 46));
    }

    /** Перегенерация кэшированного изображения знака под текущую тему/иконку. */
    public void applyTheme() {
        icon = AppIconFactory.createAppIcon(ICON_RENDER_SIZE);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        int s = Math.min(getWidth(), getHeight());
        int ox = (getWidth() - s) / 2;
        int oy = (getHeight() - s) / 2;
        g2.drawImage(icon, ox, oy, s, s, null);
        g2.dispose();
    }
}
