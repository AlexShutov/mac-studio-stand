package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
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
    private final Component titleGap;
    private final JPanel groups;
    private final List<Box.Filler> cornerGaps = new ArrayList<>();
    private static final int SIDE_PADDING = 14;
    private static final int GROUP_ROW_GAP = 8;
    private static final int BASE_TILE_GAP = 6;
    private static final int MIN_TILE_GAP = 4;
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
        groups.setLayout(new BoxLayout(groups, BoxLayout.Y_AXIS));
        groups.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
        for (int corner = 1; corner <= Assignment.CORNERS; corner++) {
            JPanel row = new JPanel(new BorderLayout(GROUP_ROW_GAP, 0));
            row.setOpaque(false);
            row.setPreferredSize(new Dimension(600, 44));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            row.setMinimumSize(new Dimension(400, 44));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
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

    /**
     * Горизонтальное поглощение ширины: сначала сжимается пустая часть колонки подписей углов
     * (от 108 px до ширины текста), плитки окон и шаги сетки сохраняют размер; после исчерпания
     * поля плитки уменьшаются пропорционально, а шаги сетки — вместе с ними.
     */
    @Override
    public void doLayout() {
        applyElasticHorizontalLayout();
        super.doLayout();
    }

    private void applyElasticHorizontalLayout() {
        int width = getWidth();
        if (width <= 0) {
            width = ColorPickerLayoutState.ASSIGNMENT_HORIZONTAL_FULL_WIDTH;
        }
        int minLabelWidth = 0;
        for (CornerLabel label : cornerLabels) {
            minLabelWidth = Math.max(minLabelWidth, label.minimumContentWidth());
        }
        int reference = ColorPickerLayoutState.ASSIGNMENT_HORIZONTAL_FULL_WIDTH;
        int deficit = Math.max(0, reference - width);
        int labelWidth = Math.max(minLabelWidth, CornerLabel.PREFERRED_WIDTH - deficit);
        int absorbed = CornerLabel.PREFERRED_WIDTH - labelWidth;
        boolean tilesShrink = deficit > absorbed;
        int referenceCenter = Math.max(1, reference - 2 * SIDE_PADDING
                - CornerLabel.PREFERRED_WIDTH - GROUP_ROW_GAP);
        int actualCenter = width - 2 * SIDE_PADDING - labelWidth - GROUP_ROW_GAP;
        float scale = Math.max(0f, Math.min(1f, actualCenter / (float) referenceCenter));
        int tileGap = tilesShrink
                ? Math.max(MIN_TILE_GAP, Math.min(BASE_TILE_GAP, Math.round(BASE_TILE_GAP * scale)))
                : BASE_TILE_GAP;
        for (CornerLabel label : cornerLabels) {
            label.setElasticWidth(labelWidth);
        }
        for (JPanel grid : tileGrids) {
            GridLayout layout = (GridLayout) grid.getLayout();
            if (layout.getHgap() != tileGap) {
                layout.setHgap(tileGap);
            }
        }
    }

    /** Уплотнение вертикальных отступов без скрытия заголовка, сводки цикла и плиток окон. */
    public void setCompactSpacing(boolean compact) {
        if (compact == compactSpacing) {
            return;
        }
        compactSpacing = compact;
        inner.setBorder(BorderFactory.createEmptyBorder(compact ? 6 : 8, 14, compact ? 4 : 8, 14));
        ((BorderLayout) inner.getLayout()).setVgap(compact ? 2 : 4);
        titleGap.setVisible(!compact);
        groups.setBorder(BorderFactory.createEmptyBorder(compact ? 0 : 2, 0, 0, 0));
        int gapHeight = compact ? 1 : 4;
        Dimension gapSize = new Dimension(0, gapHeight);
        for (Box.Filler gap : cornerGaps) {
            gap.changeShape(gapSize, gapSize, gapSize);
        }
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
        int top = compactSpacing ? 6 : 8;
        int bottom = compactSpacing ? 4 : 8;
        int vgap = compactSpacing ? 2 : 4;
        int cornerGap = compactSpacing ? 1 : 4;
        int groupsTopBorder = compactSpacing ? 0 : 2;
        int rowsH = Assignment.CORNERS * 44 + (Assignment.CORNERS - 1) * cornerGap;
        int centerH = groupsTopBorder + rowsH;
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
        return top + bottom + (verticalLevel < 2 ? headerH + vgap : 0) + centerH;
    }

    private void applyDegradationVisibility() {
        header.setVisible(verticalLevel < 2);
        title.setVisible(verticalLevel < 2);
        assignmentSubtitle.setVisible(verticalLevel < 1 && horizontalLevel < 2);
        pillWrap.setVisible(verticalLevel < 2 && horizontalLevel < 1);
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
        return 0;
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
        if (verticalLevel >= 2) {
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
