package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.HsvColor;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.ColorPicker;
import ru.macstudio.colorpicker.presentation.view.component.PaletteSwatch;

/**
 * Карточка «Палитра проекта» и одновременно вью-пикер ({@link ColorPicker}): узкая полоса
 * с ровно 3 свотчами в ряд и вертикальной прокруткой. Клик по пресету излучает цвет через
 * общий контракт ColorPicker, поэтому меняется тот же текущий редактируемый слот, что и у
 * прямоугольного/hex-пикеров; пресеты палитры неизменяемы.
 */
public final class PaletteCard extends CardPanel implements ColorPicker {

    private static final int COLUMNS = 3;
    private static final int SWATCH = PaletteSwatch.SIZE;
    private static final int GAP = 6;
    private static final int PADDING = 10;
    private static final int SCROLLBAR_WIDTH = 12;
    public static final int CARD_WIDTH = PADDING * 2 + COLUMNS * SWATCH + (COLUMNS - 1) * GAP + SCROLLBAR_WIDTH;

    private final List<AppColor> presets;
    private Listener onChange;
    private AppColor selectedColor;
    private HsvColor selectedHsv;

    public PaletteCard(List<AppColor> presets) {
        super(new BorderLayout());
        this.presets = presets == null ? List.of() : List.copyOf(presets);
        if (!this.presets.isEmpty()) {
            AppColor first = this.presets.get(0);
            selectedColor = first;
            selectedHsv = HsvColor.fromRgb(first.r, first.g, first.b);
        }
        setPreferredSize(new Dimension(CARD_WIDTH, 100));
        setMinimumSize(new Dimension(CARD_WIDTH, 100));

        JPanel inner = new JPanel(new BorderLayout(0, 8));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(PADDING, PADDING, PADDING, PADDING));
        JLabel title = new JLabel("Палитра проекта");
        title.setFont(UiTheme.font(Font.BOLD, 15));
        title.setForeground(UiTheme.TEXT);
        inner.add(title, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(0, COLUMNS, GAP, GAP));
        grid.setOpaque(false);
        for (AppColor c : this.presets) {
            PaletteSwatch swatch = new PaletteSwatch(c, () -> pickPreset(c));
            grid.add(swatch);
        }
        JScrollPane paletteScroll = new JScrollPane(new PaletteStrip(grid),
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        paletteScroll.setBorder(BorderFactory.createEmptyBorder());
        paletteScroll.setOpaque(false);
        paletteScroll.getViewport().setOpaque(false);
        paletteScroll.getVerticalScrollBar().setUnitIncrement(18);
        paletteScroll.getVerticalScrollBar().setBlockIncrement(120);
        inner.add(paletteScroll, BorderLayout.CENTER);
        add(inner, BorderLayout.CENTER);
    }

    private void pickPreset(AppColor color) {
        if (color == null) {
            return;
        }
        HsvColor hsv = HsvColor.fromRgb(color.r, color.g, color.b);
        selectedColor = color;
        selectedHsv = hsv;
        if (onChange != null) {
            onChange.colorChanged(color, hsv);
        }
    }

    @Override
    public JComponent component() {
        return this;
    }

    @Override
    public void showColor(HsvColor hsv) {
        if (hsv == null) {
            return;
        }
        selectedHsv = hsv;
        int[] rgb = hsv.toRgb();
        AppColor match = null;
        for (AppColor p : presets) {
            if (p.r == rgb[0] && p.g == rgb[1] && p.b == rgb[2]) {
                match = p;
                break;
            }
        }
        selectedColor = match != null ? match : AppColor.rgb(rgb[0], rgb[1], rgb[2]);
    }

    @Override
    public void setOnColorChanged(Listener listener) {
        this.onChange = listener;
    }

    @Override
    public AppColor selectedColor() {
        return selectedColor;
    }

    @Override
    public HsvColor selectedHsv() {
        return selectedHsv;
    }
}
