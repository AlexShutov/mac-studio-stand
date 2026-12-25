package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Graphics;

public final class CornerLabel extends JComponent {
    private final int corner;
    private final Color accent;

    public CornerLabel(int corner, Color accent) {
        this.corner = corner;
        this.accent = accent;
        setPreferredSize(new Dimension(108, 58));
        setMinimumSize(new Dimension(96, 58));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int h = getHeight();
        g2.setColor(UiTheme.alpha(accent, 210));
        g2.fill(PaintUtils.rr(2, 10, 3, h - 20, 3));
        g2.setFont(UiTheme.font(Font.BOLD, 11));
        g2.setColor(accent);
        g2.drawString("УГОЛ " + corner, 12, h / 2 - 4);
        g2.setFont(UiTheme.font(Font.PLAIN, 11));
        g2.setColor(UiTheme.TEXT_MUTED);
        int from = (corner - 1) * Assignment.WINDOWS_PER_CORNER + 1;
        int to = corner * Assignment.WINDOWS_PER_CORNER;
        g2.drawString("окна " + from + "–" + to, 12, h / 2 + 12);
        g2.dispose();
    }
}
