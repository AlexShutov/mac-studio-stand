package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.CardPanel;

/** Таб-карточка правой колонки: «Визуализация» (по умолчанию) и «Назначение цветов окнам 1–44». */
public final class StandTabsCard extends CardPanel {
    private final JTabbedPane tabs = new JTabbedPane();
    private final AssignmentCard assignmentCard;

    public StandTabsCard(ColorPickerViewModel vm, JPanel visualization) {
        super(new BorderLayout());
        JPanel inner = new JPanel(new BorderLayout());
        inner.setOpaque(false);
        inner.setBorder(BorderFactory.createEmptyBorder(6, 12, 8, 12));
        assignmentCard = new AssignmentCard(vm);
        tabs.setFont(UiTheme.font(Font.PLAIN, 12));
        tabs.addTab("Визуализация", visualization);
        tabs.addTab("Назначение цветов окнам 1–44", assignmentCard);
        tabs.setSelectedIndex(0);
        inner.add(tabs, BorderLayout.CENTER);
        add(inner, BorderLayout.CENTER);
    }

    /** Карточка подгоняется под содержимое вкладок: карточка назначения должна поместиться целиком. */
    @Override
    public Dimension getPreferredSize() {
        Dimension size = tabs.getPreferredSize();
        int height = size.height + 14;
        setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
        return new Dimension(Math.max(600, size.width + 24), height);
    }

    public void update(ColorPickerViewModel vm) {
        assignmentCard.update(vm);
    }

    public AssignmentCard assignmentCard() {
        return assignmentCard;
    }

    public JTabbedPane tabs() {
        return tabs;
    }
}
