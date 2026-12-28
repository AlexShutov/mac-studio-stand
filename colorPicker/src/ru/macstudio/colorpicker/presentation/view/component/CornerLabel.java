package ru.macstudio.colorpicker.presentation.view.component;

import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.util.function.Supplier;

public final class CornerLabel extends JComponent {
    private final int corner;
    private final Supplier<Color> accent;

    public CornerLabel(int corner, Supplier<Color> accent) {
        this.corner = corner;
        this.accent = accent;
        setPreferredSize(new Dimension(108, 44));
        setMinimumSize(new Dimension(96, 44));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        UiTheme.aa(g2);
        int h = getHeight();
        Color accentColor = accent == null ? UiTheme.cyan() : accent.get();
        g2.setColor(UiTheme.alpha(accentColor, 210));
        g2.fill(PaintUtils.rr(2, 8, 3, h - 16, 3));
        g2.setFont(UiTheme.font(Font.BOLD, 11));
        g2.setColor(accentColor);
        g2.drawString("УГОЛ " + corner, 12, h / 2 - 3);
        g2.setFont(UiTheme.font(Font.PLAIN, 11));
        g2.setColor(UiTheme.textMuted());
        int from = (corner - 1) * Assignment.WINDOWS_PER_CORNER + 1;
        int to = corner * Assignment.WINDOWS_PER_CORNER;
        g2.drawString("окна " + from + "–" + to, 12, h / 2 + 11);
        g2.dispose();
    }
}
