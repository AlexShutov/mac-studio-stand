package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.domain.model.AppColor;
import ru.macstudio.colorpicker.domain.model.HsvColor;
import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.ColorPicker;
import ru.macstudio.colorpicker.presentation.view.component.Compressible;
import ru.macstudio.colorpicker.presentation.view.component.PaletteSwatch;

/**
 * Карточка «Палитра проекта» и одновременно вью-пикер ({@link ColorPicker}): в колонке таблиц
 * растягивается на всю её ширину (та же ширина, что у списка выбранных цветов), а сетка свотчей
 * 64×44 перестраивает число колонок под ширину: узкая карточка 236 px — 3 колонки, широкая
 * ~800 px — 10–11 колонок (24 пресета в 3 ряда). Клик по пресету излучает цвет через общий контракт
 * ColorPicker, поэтому меняется тот же текущий редактируемый слот, что и у прямоугольного/hex-
 * пикеров; пресеты палитры неизменяемы.
 */
public final class PaletteCard extends CardPanel implements ColorPicker, ThemeAware, Compressible {

    private static final int COLUMNS = 3;
    private static final int SWATCH_W = PaletteSwatch.WIDTH;
    private static final int SWATCH_H = PaletteSwatch.HEIGHT;
    private static final int GAP = 6;
    private static final int PADDING = 10;
    /** Правый запас ширины карточки (бывший вертикальный скроллбар) для расчёта колонок. */
    private static final int SCROLLBAR_WIDTH = 12;
    private static final int TITLE_GAP = 4;
    private static final int COMPACT_VERTICAL_PADDING = 4;
    private static final int COMPACT_TITLE_GAP = 2;
    private static final int FALLBACK_WIDTH = 792;
    /** Базовая узкая ширина полосы (3 свотча в ряд) — минимальный ориентир карточки: 236 px. */
    public static final int CARD_WIDTH = PADDING * 2 + COLUMNS * SWATCH_W + (COLUMNS - 1) * GAP + SCROLLBAR_WIDTH;

    private final List<AppColor> presets;
    private final List<PaletteSwatch> swatches = new ArrayList<>();
    private final JLabel title;
    private final JPanel grid;
    private final JPanel inner;
    private boolean compactSpacing;
    private int gridColumns = columnsFor(FALLBACK_WIDTH);
    private Listener onChange;
    private AppColor selectedColor;
    private HsvColor selectedHsv;
    private int highlightedPresetIndex = -1;

    public PaletteCard(List<AppColor> presets) {
        super(new BorderLayout());
        this.presets = presets == null ? List.of() : List.copyOf(presets);
        if (!this.presets.isEmpty()) {
            AppColor first = this.presets.get(0);
            selectedColor = first;
            selectedHsv = HsvColor.fromRgb(first.r, first.g, first.b);
        }

        inner = new JPanel(new BorderLayout(0, TITLE_GAP));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(PADDING, PADDING, PADDING, PADDING));
        title = new JLabel("Палитра проекта");
        title.setFont(UiTheme.font(Font.BOLD, 15));
        title.setForeground(UiTheme.text());
        inner.add(title, BorderLayout.NORTH);

        grid = new JPanel(new GridLayout(0, gridColumns, GAP, GAP));
        grid.setOpaque(false);
        for (AppColor c : this.presets) {
            PaletteSwatch swatch = new PaletteSwatch(c, () -> pickPreset(c));
            swatches.add(swatch);
            grid.add(swatch);
        }
        inner.add(new PaletteStrip(grid), BorderLayout.CENTER);
        add(inner, BorderLayout.CENTER);
    }

    /** Уплотнение вертикальных отступов без скрытия заголовка и свотчей палитры. */
    public void setCompactSpacing(boolean compact) {
        if (compact == compactSpacing) {
            return;
        }
        compactSpacing = compact;
        int vertical = compact ? COMPACT_VERTICAL_PADDING : PADDING;
        inner.setBorder(BorderFactory.createEmptyBorder(vertical, PADDING, vertical, PADDING));
        ((BorderLayout) inner.getLayout()).setVgap(titleGap());
        revalidate();
        repaint();
    }

    /** Признак уплотнённых отступов карточки. */
    public boolean isCompactSpacing() {
        return compactSpacing;
    }

    private int verticalPadding() {
        return compactSpacing ? COMPACT_VERTICAL_PADDING : PADDING;
    }

    private int titleGap() {
        return compactSpacing ? COMPACT_TITLE_GAP : TITLE_GAP;
    }

    /** Переустановка цвета заголовка карточки после смены темы. */
    public void applyTheme() {
        title.setForeground(UiTheme.text());
        repaint();
    }

    /** Число колонок сетки для заданной ширины карточки: не меньше 3, дальше по ширине. */
    public static int columnsFor(int width) {
        int inner = Math.max(COLUMNS * SWATCH_W + (COLUMNS - 1) * GAP,
                Math.max(0, width) - PADDING * 2 - SCROLLBAR_WIDTH);
        return Math.max(COLUMNS, (inner + GAP) / (SWATCH_W + GAP));
    }

    /** Высота карточки при заданной ширине по числу рядов сетки (без побочных эффектов). */
    @Override
    public int preferredHeightForWidth(int width) {
        int columns = columnsFor(Math.max(1, width));
        int count = Math.max(1, presets.size());
        int rows = (count + columns - 1) / columns;
        int gridHeight = rows * SWATCH_H + Math.max(0, rows - 1) * GAP;
        int titleBlock = title.isVisible() ? title.getPreferredSize().height + titleGap() : 0;
        int height = verticalPadding() * 2 + titleBlock + gridHeight;
        return Math.max(100, height);
    }

    @Override
    public int freeReserve(Axis axis) {
        return 0;
    }

    @Override
    public int nextStepRelease(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            return gridColumns > COLUMNS ? SWATCH_W + GAP : 0;
        }
        return title.isVisible() ? Math.max(1, title.getPreferredSize().height + titleGap()) : 0;
    }

    @Override
    public int applyNextStep(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            if (gridColumns <= COLUMNS) {
                return 0;
            }
            gridColumns--;
            grid.setLayout(new GridLayout(0, gridColumns, GAP, GAP));
            grid.revalidate();
            revalidate();
            repaint();
            return SWATCH_W + GAP;
        }
        if (!title.isVisible()) {
            return 0;
        }
        int released = Math.max(1, title.getPreferredSize().height + TITLE_GAP);
        title.setVisible(false);
        revalidate();
        repaint();
        return released;
    }

    @Override
    public int restoreStep(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            int width = getWidth() > 0 ? getWidth() : FALLBACK_WIDTH;
            int maxColumns = columnsFor(width);
            if (gridColumns >= maxColumns) {
                return 0;
            }
            gridColumns++;
            grid.setLayout(new GridLayout(0, gridColumns, GAP, GAP));
            grid.revalidate();
            revalidate();
            repaint();
            return SWATCH_W + GAP;
        }
        if (title.isVisible()) {
            return 0;
        }
        int occupied = Math.max(1, title.getPreferredSize().height + TITLE_GAP);
        title.setVisible(true);
        revalidate();
        repaint();
        return occupied;
    }

    @Override
    public boolean isDegraded(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            int width = getWidth() > 0 ? getWidth() : FALLBACK_WIDTH;
            return gridColumns < columnsFor(width);
        }
        return !title.isVisible();
    }

    @Override
    public int degradedLevel(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            int width = getWidth() > 0 ? getWidth() : FALLBACK_WIDTH;
            return Math.max(0, columnsFor(width) - gridColumns);
        }
        return title.isVisible() ? 0 : 1;
    }

    /** Ширина карточки фиксирована как ориентир, высота — по числу рядов сетки для текущей ширины. */
    @Override
    public Dimension getPreferredSize() {
        int width = getWidth() > 0 ? getWidth() : FALLBACK_WIDTH;
        return new Dimension(CARD_WIDTH, preferredHeightForWidth(width));
    }

    @Override
    public void doLayout() {
        applyColumns();
        super.doLayout();
    }

    private void applyColumns() {
        int width = getWidth() > 0 ? getWidth() : FALLBACK_WIDTH;
        int columns = columnsFor(width);
        if (columns != gridColumns) {
            gridColumns = columns;
            grid.setLayout(new GridLayout(0, columns, GAP, GAP));
            grid.revalidate();
        }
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

    /** Рамка пресета палитры: индекс вне 0..n−1 снимает рамку; repaint только при изменении. */
    public void showHighlight(int index) {
        int next = index >= 0 && index < swatches.size() ? index : -1;
        if (next == highlightedPresetIndex) {
            return;
        }
        highlightedPresetIndex = next;
        for (int i = 0; i < swatches.size(); i++) {
            swatches.get(i).setSelected(i == next);
        }
        repaint();
    }

    /** Индекс пресета с рамкой или −1, если рамки нет. */
    public int highlightedPresetIndex() {
        return highlightedPresetIndex;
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
