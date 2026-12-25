package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.domain.model.Assignment;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.RussianPlural;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;
import ru.macstudio.colorpicker.presentation.view.component.CornerLabel;
import ru.macstudio.colorpicker.presentation.view.component.PillLabel;
import ru.macstudio.colorpicker.presentation.view.component.WindowTile;

/**
 * Карточка «Назначение цветов окнам 1–44»: плитки 4 групп по 11 окон и сводка цикла.
 * В окне скрыта (SHOW_ASSIGNMENT=false в ColorPickerFrame), но строится и обновляется.
 */
public final class AssignmentCard extends CardPanel {

    private final PillLabel cyclePill;
    private final JLabel assignmentSubtitle;
    private final List<WindowTile> windowTiles = new ArrayList<>();

    public AssignmentCard(ColorPickerViewModel vm) {
        super(new BorderLayout());
        JPanel inner = new JPanel(new BorderLayout(0, 6));
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Назначение цветов окнам 1–44");
        title.setFont(UiTheme.font(Font.BOLD, 15));
        title.setForeground(UiTheme.TEXT);
        assignmentSubtitle = new JLabel("Цвета назначаются по кругу: окно N получает цвет с индексом (N − 1) mod M");
        assignmentSubtitle.setFont(UiTheme.font(Font.PLAIN, 12));
        assignmentSubtitle.setForeground(UiTheme.TEXT_MUTED);
        titles.add(title);
        titles.add(Box.createVerticalStrut(2));
        titles.add(assignmentSubtitle);
        header.add(titles, BorderLayout.WEST);
        cyclePill = new PillLabel("Цикл: 1 цвет", UiTheme.CYAN, UiTheme.ICE);
        JPanel pillWrap = new JPanel(new BorderLayout());
        pillWrap.setOpaque(false);
        pillWrap.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        pillWrap.add(cyclePill, BorderLayout.EAST);
        header.add(pillWrap, BorderLayout.EAST);
        inner.add(header, BorderLayout.NORTH);

        List<Assignment.Entry> initial = vm.assignment();
        Color[] accents = {UiTheme.CYAN, UiTheme.PINK, UiTheme.CORAL, new Color(0x9678BE)};
        JPanel groups = new JPanel();
        groups.setOpaque(false);
        groups.setLayout(new BoxLayout(groups, BoxLayout.Y_AXIS));
        groups.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
        for (int corner = 1; corner <= Assignment.CORNERS; corner++) {
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(false);
            row.setPreferredSize(new Dimension(600, 58));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
            row.setMinimumSize(new Dimension(400, 58));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.add(new CornerLabel(corner, accents[corner - 1]), BorderLayout.WEST);
            JPanel tiles = new JPanel(new GridLayout(1, Assignment.WINDOWS_PER_CORNER, 6, 0));
            tiles.setOpaque(false);
            for (int local = 1; local <= Assignment.WINDOWS_PER_CORNER; local++) {
                int wNum = (corner - 1) * Assignment.WINDOWS_PER_CORNER + local;
                WindowTile tile = new WindowTile(initial.get(wNum - 1), vm.fallbackCycle());
                windowTiles.add(tile);
                tiles.add(tile);
            }
            row.add(tiles, BorderLayout.CENTER);
            groups.add(row);
            if (corner < Assignment.CORNERS) {
                groups.add(Box.createVerticalStrut(6));
            }
        }
        JPanel groupsWrap = new JPanel(new BorderLayout());
        groupsWrap.setOpaque(false);
        groupsWrap.add(groups, BorderLayout.NORTH);
        inner.add(groupsWrap, BorderLayout.CENTER);
        add(inner, BorderLayout.CENTER);
        update(vm);
    }

    /** Обновление плиток 44 окон и сводки цикла по снимку контроллера. */
    public void update(ColorPickerViewModel vm) {
        List<Assignment.Entry> entries = vm.assignment();
        boolean fallback = vm.fallbackCycle();
        for (int i = 0; i < windowTiles.size() && i < entries.size(); i++) {
            windowTiles.get(i).setEntry(entries.get(i), fallback);
        }
        int m = vm.cycleLength();
        if (fallback) {
            cyclePill.set("Резерв: текущий цвет как 1 цвет", UiTheme.CORAL, Color.WHITE);
            assignmentSubtitle.setText("Список выбранных цветов пуст → все 44 окна получают текущий цвет как один цвет цикла");
        } else {
            cyclePill.set("Цикл: " + m + " " + RussianPlural.colorsWord(m) + " · 44 окна", UiTheme.CYAN, UiTheme.ICE);
            assignmentSubtitle.setText("Цвета назначаются по кругу: окно N получает цвет с индексом (N − 1) mod " + m
                    + " (порядок — как в списке)");
        }
    }
}
