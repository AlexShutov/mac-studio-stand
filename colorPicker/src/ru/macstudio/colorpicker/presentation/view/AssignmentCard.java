package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.domain.model.HighlightState;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.RussianPlural;
import ru.macstudio.colorpicker.presentation.theme.ThemeAware;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.Compressible;
import ru.macstudio.colorpicker.presentation.view.component.CornerLabel;
import ru.macstudio.colorpicker.presentation.view.component.PillLabel;
import ru.macstudio.colorpicker.presentation.view.component.WindowTile;

/**
 * Карточка «Назначение цветов окнам 1–44»: плитки 4 групп по 11 окон и сводка цикла.
 * Обновляется из снимка контроллера при каждом изменении цикла.
 */
public final class AssignmentCard extends CardPanel implements ThemeAware, Compressible {

    private final JPanel header;
    private final JPanel inner;
    private final JLabel title;
    private final PillLabel cyclePill;
    private final JLabel assignmentSubtitle;
    private final JPanel pillWrap;
    private final List<WindowTile> windowTiles = new ArrayList<>();
    private final List<CornerLabel> cornerLabels = new ArrayList<>();
    private final List<JPanel> tileGrids = new ArrayList<>();
    private final List<JPanel> rows = new ArrayList<>();
    private final Component titleGap;
    private final JPanel groups;
    private final List<Box.Filler> cornerGaps = new ArrayList<>();
    private static final int SIDE_PADDING = 14;
    private static final int MIN_SIDE_PADDING = 3;
    private static final float SIDE_PADDING_RATIO = 0.20f;
    private static final int GROUP_ROW_GAP = 8;
    private static final int BASE_TILE_GAP = 6;
    private static final int MIN_TILE_GAP = 2;
    private static final int GAP_SHRINK_START_TILE = 30;
    private static final int MIN_ROW_HEIGHT = WindowTile.MIN_TILE_HEIGHT;
    private static final int VERTICAL_MAX_LEVEL = 7;
    private static final int[] VERTICAL_ROW_HEIGHTS = {44, 44, 44, 38, 32, 27, 22, 22};
    private int elasticSidePadding = SIDE_PADDING;
    private ColorPickerViewModel lastVm;
    private int horizontalLevel;
    private int verticalLevel;
    private boolean compactSpacing;

    public AssignmentCard(ColorPickerViewModel vm) {
        super(new BorderLayout());
        inner = new JPanel(new BorderLayout(0, 4));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));

        header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        title = new JLabel("Назначение цветов окнам 1–44");
        title.setFont(UiTheme.font(Font.BOLD, 15));
        title.setForeground(UiTheme.text());
        assignmentSubtitle = new JLabel("Цвета назначаются по кругу: окно N получает цвет с индексом (N − 1) mod M");
        assignmentSubtitle.setFont(UiTheme.font(Font.PLAIN, 12));
        assignmentSubtitle.setForeground(UiTheme.textMuted());
        titles.add(title);
        titleGap = Box.createVerticalStrut(2);
        titles.add(titleGap);
        titles.add(assignmentSubtitle);
        header.add(titles, BorderLayout.WEST);
        cyclePill = new PillLabel("Цикл: 1 цвет", UiTheme::cyan, UiTheme::ice);
        pillWrap = new JPanel(new BorderLayout());
        pillWrap.setOpaque(false);
        pillWrap.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        pillWrap.add(cyclePill, BorderLayout.EAST);
        header.add(pillWrap, BorderLayout.EAST);
        inner.add(header, BorderLayout.NORTH);

        List<Assignment.Entry> initial = vm.assignment();
        @SuppressWarnings("unchecked")
        Supplier<Color>[] accents = new Supplier[] {UiTheme::cyan, UiTheme::pink, UiTheme::coral, UiTheme::lavender};
        groups = new JPanel();
        groups.setOpaque(false);
        groups.setLayout(new LayoutManager() {
            @Override
            public Dimension preferredLayoutSize(java.awt.Container parent) {
                return groupsStackSize(parent);
            }

            @Override
            public Dimension minimumLayoutSize(java.awt.Container parent) {
                return groupsStackSize(parent);
            }

            @Override
            public void addLayoutComponent(String name, Component comp) {
            }

            @Override
            public void removeLayoutComponent(Component comp) {
            }

            @Override
            public void layoutContainer(java.awt.Container parent) {
                Insets in = parent.getInsets();
                int width = Math.max(0, parent.getWidth() - in.left - in.right);
                int y = in.top;
                for (Component child : parent.getComponents()) {
                    if (!child.isVisible()) {
                        continue;
                    }
                    int h = child.getPreferredSize().height;
                    child.setBounds(in.left, y, width, h);
                    y += h;
                }
            }
        });
        groups.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
        for (int corner = 1; corner <= Assignment.CORNERS; corner++) {
            JPanel row = new JPanel(new BorderLayout(GROUP_ROW_GAP, 0));
            row.setOpaque(false);
            row.setPreferredSize(new Dimension(600, 44));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            row.setMinimumSize(new Dimension(400, 44));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            rows.add(row);
            CornerLabel label = new CornerLabel(corner, accents[corner - 1]);
            cornerLabels.add(label);
            row.add(label, BorderLayout.WEST);
            JPanel tiles = new JPanel(new GridLayout(1, Assignment.WINDOWS_PER_CORNER, BASE_TILE_GAP, 0));
            tiles.setOpaque(false);
            tileGrids.add(tiles);
            for (int local = 1; local <= Assignment.WINDOWS_PER_CORNER; local++) {
                int wNum = (corner - 1) * Assignment.WINDOWS_PER_CORNER + local;
                WindowTile tile = new WindowTile(initial.get(wNum - 1), vm.fallbackCycle());
                windowTiles.add(tile);
                tiles.add(tile);
            }
            row.add(tiles, BorderLayout.CENTER);
            groups.add(row);
            if (corner < Assignment.CORNERS) {
                Box.Filler gap = (Box.Filler) Box.createVerticalStrut(4);
                cornerGaps.add(gap);
                groups.add(gap);
            }
        }
        JPanel groupsWrap = new JPanel(new BorderLayout());
        groupsWrap.setOpaque(false);
        groupsWrap.add(groups, BorderLayout.NORTH);
        inner.add(groupsWrap, BorderLayout.CENTER);
        add(inner, BorderLayout.CENTER);
        update(vm);
    }

    private static Dimension groupsStackSize(java.awt.Container parent) {
        Insets in = parent.getInsets();
        int height = in.top + in.bottom;
        int width = 0;
        for (Component child : parent.getComponents()) {
            if (!child.isVisible()) {
                continue;
            }
            Dimension pref = child.getPreferredSize();
            height += pref.height;
            width = Math.max(width, pref.width);
        }
        return new Dimension(width + in.left + in.right, height);
    }

    private record ElasticMetrics(int labelWidth, int rowGap, int sidePadding, int tileGap,
                                  int rowHeight, boolean tilesShrunk, boolean labelTextHidden) {
    }

    private ElasticMetrics elasticMetrics(int width) {
        int w = width > 0 ? width : ColorPickerLayoutState.ASSIGNMENT_HORIZONTAL_FULL_WIDTH;
        int fullMinLabelWidth = 0;
        int compactMinLabelWidth = 0;
        for (CornerLabel label : cornerLabels) {
            fullMinLabelWidth = Math.max(fullMinLabelWidth, label.minimumContentWidth());
            compactMinLabelWidth = Math.max(compactMinLabelWidth, label.minimumCompactContentWidth());
        }
        int reference = ColorPickerLayoutState.ASSIGNMENT_HORIZONTAL_FULL_WIDTH;
        int deficit = Math.max(0, reference - w);
        int firstSlack = CornerLabel.PREFERRED_WIDTH - fullMinLabelWidth;
        int compactSlack = fullMinLabelWidth - compactMinLabelWidth;
        int collapseSlack = compactMinLabelWidth;
        int totalLabelAndGapSlack = CornerLabel.PREFERRED_WIDTH + GROUP_ROW_GAP;
        int labelWidth = 0;
        int rowGap = 0;
        int sidePadding = SIDE_PADDING;
        int tileGap = BASE_TILE_GAP;
        boolean tilesShrunk = false;
        boolean labelTextHidden = false;
        if (deficit <= totalLabelAndGapSlack) {
            if (deficit <= firstSlack) {
                labelWidth = CornerLabel.PREFERRED_WIDTH - deficit;
                rowGap = GROUP_ROW_GAP;
            } else if (deficit <= firstSlack + compactSlack) {
                labelWidth = fullMinLabelWidth - (deficit - firstSlack);
                rowGap = GROUP_ROW_GAP;
            } else if (deficit <= firstSlack + compactSlack + collapseSlack) {
                labelWidth = compactMinLabelWidth - (deficit - firstSlack - compactSlack);
                rowGap = GROUP_ROW_GAP;
                labelTextHidden = true;
            } else {
                labelWidth = 0;
                rowGap = Math.max(0, totalLabelAndGapSlack - deficit);
                labelTextHidden = true;
            }
            float tileWidth = (w - 2 * SIDE_PADDING - labelWidth - rowGap
                    - (Assignment.WINDOWS_PER_CORNER - 1) * (float) BASE_TILE_GAP)
                    / Assignment.WINDOWS_PER_CORNER;
            int rowHeight = Math.max(MIN_ROW_HEIGHT, Math.min(verticalBaseRowHeight(),
                    Math.round(tileWidth)));
            return new ElasticMetrics(labelWidth, rowGap, sidePadding, tileGap, rowHeight,
                    tilesShrunk, labelTextHidden);
        }

        tilesShrunk = true;
        labelTextHidden = true;
        int gapStartWidth = Assignment.WINDOWS_PER_CORNER * GAP_SHRINK_START_TILE
                + (Assignment.WINDOWS_PER_CORNER - 1) * BASE_TILE_GAP
                + 2 * Math.round(GAP_SHRINK_START_TILE * SIDE_PADDING_RATIO);
        if (w >= gapStartWidth) {
            tileGap = BASE_TILE_GAP;
        } else {
            float t = Math.max(0f, Math.min(1f, (w - ColorPickerLayoutState.TABLES_MIN_WIDTH)
                    / (float) Math.max(1, gapStartWidth - ColorPickerLayoutState.TABLES_MIN_WIDTH)));
            tileGap = Math.min(BASE_TILE_GAP, Math.max(MIN_TILE_GAP,
                    Math.round(MIN_TILE_GAP + (BASE_TILE_GAP - MIN_TILE_GAP) * t)));
        }
        float approxPad = (w - (Assignment.WINDOWS_PER_CORNER - 1) * (float) tileGap)
                * SIDE_PADDING_RATIO / (11f + 2f * SIDE_PADDING_RATIO);
        sidePadding = Math.max(MIN_SIDE_PADDING, Math.min(SIDE_PADDING, Math.round(approxPad)));
        float tileWidth = (w - 2f * sidePadding
                - (Assignment.WINDOWS_PER_CORNER - 1) * (float) tileGap)
                / Assignment.WINDOWS_PER_CORNER;
        if (tileWidth > 56f) {
            sidePadding = SIDE_PADDING;
            tileWidth = (w - 2f * sidePadding
                    - (Assignment.WINDOWS_PER_CORNER - 1) * (float) tileGap)
                    / Assignment.WINDOWS_PER_CORNER;
        }
        int rowHeight = Math.max(MIN_ROW_HEIGHT, Math.min(verticalBaseRowHeight(),
                Math.round(tileWidth)));
        return new ElasticMetrics(0, 0, sidePadding, tileGap, rowHeight, tilesShrunk, labelTextHidden);
    }

    private boolean paddingCompacted() {
        return verticalLevel >= 7;
    }

    private int verticalBaseRowHeight() {
        int level = Math.max(0, Math.min(VERTICAL_MAX_LEVEL, verticalLevel));
        return VERTICAL_ROW_HEIGHTS[level];
    }

    private int topPadding() {
        if (paddingCompacted()) {
            return compactSpacing ? 4 : 5;
        }
        return compactSpacing ? 6 : 8;
    }

    private int bottomPadding() {
        if (paddingCompacted()) {
            return compactSpacing ? 2 : 4;
        }
        return compactSpacing ? 4 : 8;
    }

    private int innerVgap() {
        if (paddingCompacted()) {
            return 0;
        }
        return compactSpacing ? 2 : 4;
    }

    private int cornerGapHeight() {
        if (paddingCompacted()) {
            return compactSpacing ? 0 : 1;
        }
        return compactSpacing ? 1 : 4;
    }

    private int groupsTopBorder() {
        if (compactSpacing || paddingCompacted()) {
            return 0;
        }
        return 2;
    }

    /**
     * Горизонтальное поглощение ширины и уплотнение плиток: сначала сжимается пустое поле
     * подписей углов (108→72), затем плитки окон уменьшаются до квадратов (44→20) с
     * исчезновением надписей на плитках, и только потом шаги сетки сжимаются 6→2.
     * Вертикальные ступени дополнительно уменьшают высоту плиток и отступы.
     */
    @Override
    public void doLayout() {
        applyElasticHorizontalLayout();
        super.doLayout();
    }

    private void applyElasticHorizontalLayout() {
        ElasticMetrics metrics = elasticMetrics(getWidth());
        if (elasticSidePadding != metrics.sidePadding()) {
            elasticSidePadding = metrics.sidePadding();
            applySpacingGeometry();
        }
        for (CornerLabel label : cornerLabels) {
            label.setDegradedSize(metrics.labelWidth(), metrics.rowHeight(), metrics.labelTextHidden());
        }
        for (JPanel row : rows) {
            if (row.getPreferredSize().height != metrics.rowHeight()) {
                row.setPreferredSize(new Dimension(600, metrics.rowHeight()));
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, metrics.rowHeight()));
                row.setMinimumSize(new Dimension(400, metrics.rowHeight()));
            }
            BorderLayout rowLayout = (BorderLayout) row.getLayout();
            if (rowLayout.getHgap() != metrics.rowGap()) {
                rowLayout.setHgap(metrics.rowGap());
            }
        }
        for (JPanel grid : tileGrids) {
            GridLayout layout = (GridLayout) grid.getLayout();
            if (layout.getHgap() != metrics.tileGap()) {
                layout.setHgap(metrics.tileGap());
            }
        }
        boolean showTileText = verticalLevel < 3 && !metrics.tilesShrunk();
        for (WindowTile tile : windowTiles) {
            tile.setTextVisible(showTileText);
        }
    }

    private void applySpacingGeometry() {
        inner.setBorder(BorderFactory.createEmptyBorder(topPadding(), elasticSidePadding,
                bottomPadding(), elasticSidePadding));
        ((BorderLayout) inner.getLayout()).setVgap(innerVgap());
        titleGap.setVisible(!compactSpacing);
        groups.setBorder(BorderFactory.createEmptyBorder(groupsTopBorder(), 0, 0, 0));
        int gapHeight = cornerGapHeight();
        Dimension gapSize = new Dimension(0, gapHeight);
        for (Box.Filler gap : cornerGaps) {
            gap.changeShape(gapSize, gapSize, gapSize);
        }
    }

    /** Уплотнение вертикальных отступов без скрытия заголовка, сводки цикла и плиток окон. */
    public void setCompactSpacing(boolean compact) {
        if (compact == compactSpacing) {
            return;
        }
        compactSpacing = compact;
        applySpacingGeometry();
        revalidate();
        repaint();
    }

    /** Признак уплотнённых отступов карточки. */
    public boolean isCompactSpacing() {
        return compactSpacing;
    }

    /** Высота карточки при заданной ширине по формуле отступов/видимых блоков (без побочных эффектов Swing). */
    @Override
    public int preferredHeightForWidth(int width) {
        ElasticMetrics metrics = elasticMetrics(width);
        int rowsH = Assignment.CORNERS * metrics.rowHeight()
                + (Assignment.CORNERS - 1) * cornerGapHeight();
        int centerH = groupsTopBorder() + rowsH;
        int headerH = 0;
        if (verticalLevel < 2) {
            int titlesH = 0;
            if (title.isVisible()) {
                titlesH += title.getPreferredSize().height;
            }
            if (titleGap.isVisible()) {
                titlesH += titleGap.getPreferredSize().height;
            }
            if (assignmentSubtitle.isVisible()) {
                titlesH += assignmentSubtitle.getPreferredSize().height;
            }
            int pillH = pillWrap.isVisible() ? pillWrap.getPreferredSize().height : 0;
            headerH = Math.max(titlesH, pillH);
        }
        return topPadding() + bottomPadding()
                + (verticalLevel < 2 ? headerH + innerVgap() : 0) + centerH;
    }

    private void applyDegradationVisibility() {
        header.setVisible(verticalLevel < 2);
        title.setVisible(verticalLevel < 2);
        assignmentSubtitle.setVisible(verticalLevel < 1 && horizontalLevel < 2);
        pillWrap.setVisible(verticalLevel < 2 && horizontalLevel < 1);
        applySpacingGeometry();
        boolean showTileText = verticalLevel < 3
                && !elasticMetrics(getWidth()).tilesShrunk();
        for (WindowTile tile : windowTiles) {
            tile.setTextVisible(showTileText);
        }
        revalidate();
        repaint();
    }

    @Override
    public int freeReserve(Axis axis) {
        return 0;
    }

    @Override
    public int nextStepRelease(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            if (horizontalLevel == 0) {
                return Math.max(1, pillWrap.getPreferredSize().width);
            }
            if (horizontalLevel == 1) {
                return Math.max(1, assignmentSubtitle.getPreferredSize().width);
            }
            return 0;
        }
        if (verticalLevel == 0) {
            return Math.max(1, assignmentSubtitle.getPreferredSize().height + 2);
        }
        if (verticalLevel == 1) {
            return Math.max(1, title.getPreferredSize().height + 2);
        }
        if (verticalLevel == 2) {
            return Math.max(1, Assignment.CORNERS * (44 - 38));
        }
        if (verticalLevel == 3) {
            return Math.max(1, Assignment.CORNERS * (38 - 32));
        }
        if (verticalLevel == 4) {
            return Math.max(1, Assignment.CORNERS * (32 - 27));
        }
        if (verticalLevel == 5) {
            return Math.max(1, Assignment.CORNERS * (27 - 22));
        }
        if (verticalLevel == 6) {
            return Math.max(1, paddingCompactionRelease());
        }
        return 0;
    }

    private int paddingCompactionRelease() {
        int top = topPadding();
        int bottom = bottomPadding();
        int corner = cornerGapHeight();
        int border = groupsTopBorder();
        int newTop = compactSpacing ? 4 : 5;
        int newBottom = compactSpacing ? 2 : 4;
        int newCorner = compactSpacing ? 0 : 1;
        int rowDelta = top - newTop + bottom - newBottom
                + (Assignment.CORNERS - 1) * (corner - newCorner) + border;
        return Math.max(1, rowDelta);
    }

    @Override
    public int applyNextStep(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            if (horizontalLevel >= 2) {
                return 0;
            }
            int released = nextStepRelease(Axis.HORIZONTAL);
            horizontalLevel++;
            applyDegradationVisibility();
            return released;
        }
        if (verticalLevel >= VERTICAL_MAX_LEVEL) {
            return 0;
        }
        int width = getWidth() > 0 ? getWidth() : 792;
        int before = preferredHeightForWidth(width);
        verticalLevel++;
        applyDegradationVisibility();
        int after = preferredHeightForWidth(width);
        return Math.max(1, before - after);
    }

    @Override
    public int restoreStep(Axis axis) {
        if (axis == Axis.HORIZONTAL) {
            if (horizontalLevel <= 0) {
                return 0;
            }
            horizontalLevel--;
            int occupied = nextStepRelease(Axis.HORIZONTAL);
            applyDegradationVisibility();
            return occupied;
        }
        if (verticalLevel <= 0) {
            return 0;
        }
        int width = getWidth() > 0 ? getWidth() : 792;
        int before = preferredHeightForWidth(width);
        verticalLevel--;
        applyDegradationVisibility();
        int after = preferredHeightForWidth(width);
        return Math.max(1, after - before);
    }

    @Override
    public boolean isDegraded(Axis axis) {
        return axis == Axis.HORIZONTAL ? horizontalLevel > 0 : verticalLevel > 0;
    }

    @Override
    public int degradedLevel(Axis axis) {
        return axis == Axis.HORIZONTAL ? horizontalLevel : verticalLevel;
    }

    /** Переустановка подписей, пилюли и плиток под текущие токены темы. */
    public void applyTheme() {
        title.setForeground(UiTheme.text());
        assignmentSubtitle.setForeground(UiTheme.textMuted());
        if (lastVm != null) {
            update(lastVm);
        } else {
            cyclePill.set("Цикл: 1 цвет", UiTheme::cyan, UiTheme::ice);
        }
        repaint();
    }

    /** Обновление плиток 44 окон и сводки цикла по снимку контроллера. */
    public void update(ColorPickerViewModel vm) {
        lastVm = vm;
        List<Assignment.Entry> entries = vm.assignment();
        boolean fallback = vm.fallbackCycle();
        for (int i = 0; i < windowTiles.size() && i < entries.size(); i++) {
            windowTiles.get(i).setEntry(entries.get(i), fallback);
        }
        HighlightState highlight = vm.highlight();
        for (int i = 0; i < windowTiles.size(); i++) {
            windowTiles.get(i).setSelected(highlight != null && highlight.isWindowHighlighted(i + 1));
        }
        int m = vm.cycleLength();
        if (fallback) {
            cyclePill.set("Резерв: роль «Нижняя подсветка»", UiTheme::coral, UiTheme::onAccent);
            assignmentSubtitle.setText("Список пуст → цвет роли «Нижняя подсветка» для всех 44 окон");
        } else {
            cyclePill.set("Цикл: " + m + " " + RussianPlural.colorsWord(m) + " · 44 окна", UiTheme::cyan, UiTheme::ice);
            assignmentSubtitle.setText("Цвета назначаются по кругу: окно N получает цвет с индексом (N − 1) mod " + m
                    + " (порядок — как в списке)");
        }
    }

}
