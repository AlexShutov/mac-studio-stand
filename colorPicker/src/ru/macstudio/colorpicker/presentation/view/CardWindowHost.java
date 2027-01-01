package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.theme.ThemeRefresh;

/**
 * Независимое немодальное окно одной карточки таблиц (Цвет, Палитра проекта, Назначение):
 * внешние поля 12 px, карточка ровно 792 px шириной и высотой по раскладке на 792,
 * closing скрывает окно без dispose; крестик, повторное нажатие и программное закрытие идут
 * одним путём {@link #setOpen(boolean)} с уведомлением слушателя активности.
 */
public final class CardWindowHost {
    public static final int CARD_WIDTH = 792;
    public static final int OUTER_INSET = 12;

    private final String title;
    private final Frame owner;
    private final JPanel content;
    private final JComponent card;
    private JDialog window;
    private boolean windowInitialized;
    private boolean open;
    private Consumer<Boolean> onOpenChanged;

    public CardWindowHost(Frame owner, String title, JComponent card) {
        if (card == null) {
            throw new IllegalArgumentException("Карточка окна не задана");
        }
        this.owner = owner;
        this.title = title == null ? "" : title;
        this.card = card;
        if (card instanceof ColorPickerCard colorPickerCard) {
            colorPickerCard.setMode(ColorPickerLayoutState.Mode.FULL);
        }
        int cardHeight = cardHeightAtWidth792(card);
        content = new JPanel(new BorderLayout());
        content.setBorder(BorderFactory.createEmptyBorder(OUTER_INSET, OUTER_INSET, OUTER_INSET, OUTER_INSET));
        content.add(card, BorderLayout.CENTER);
        Dimension pref = new Dimension(CARD_WIDTH + 2 * OUTER_INSET, cardHeight + 2 * OUTER_INSET);
        content.setPreferredSize(pref);
        content.setSize(pref);
        content.doLayout();

    }

    /**
     * Окно создаётся лениво при первом открытии: чтобы скрытые JDialog не создавали нативные пиры
     * при старте приложения (на macOS они успевают промелькнуть до показа главного окна).
     */
    private JDialog ensureWindow() {
        windowInitialized = true;
        if (window != null) {
            return window;
        }
        if (GraphicsEnvironment.isHeadless()) {
            return null;
        }
        JDialog dialog = new JDialog(owner, title, false);
        dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        dialog.setResizable(false);
        dialog.setIconImages(AppIconFactory.createWindowIcons());
        dialog.setContentPane(content);
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                setOpen(false);
            }
        });
        dialog.pack();
        window = dialog;
        return window;
    }

    /** Создавалось ли окно (в headless-режиме тоже учитывается попытка создать пир при открытии). */
    public boolean isWindowInitialized() {
        return windowInitialized;
    }

    /** Высота карточки при ширине 792 для её текущего режима/модели. */
    public static int cardHeightAtWidth792(JComponent card) {
        if (card == null) {
            return 0;
        }
        if (card instanceof ColorPickerCard colorPickerCard) {
            return colorPickerCard.preferredHeightForWidth(CARD_WIDTH);
        }
        if (card instanceof PaletteCard paletteCard) {
            return paletteCard.preferredHeightForWidth(CARD_WIDTH);
        }
        if (card instanceof AssignmentCard assignmentCard) {
            return assignmentCard.preferredHeightForWidth(CARD_WIDTH);
        }
        Dimension pref = card.getPreferredSize();
        return Math.max(1, pref == null ? 1 : pref.height);
    }

    public JComponent card() {
        return card;
    }

    /** Обновление UI-дерева, кэшированных цветов карточки и иконки окна под текущую тему. */
    public void applyThemeAndRefresh() {
        if (window != null) {
            SwingUtilities.updateComponentTreeUI(window);
            window.setIconImages(AppIconFactory.createWindowIcons());
        } else {
            SwingUtilities.updateComponentTreeUI(content);
        }
        ThemeRefresh.apply(content);
        if (window != null) {
            window.revalidate();
            window.repaint();
        }
        content.revalidate();
        content.repaint();
    }

    /** Панель содержимого окна: поля 12 px и карточка ровно 792 px (для тестов и GUI-смоука). */
    public JPanel contentPanel() {
        return content;
    }

    public boolean isOpen() {
        return open;
    }

    public void setOnOpenChanged(Consumer<Boolean> listener) {
        onOpenChanged = listener;
    }

    public void toggle() {
        setOpen(!open);
    }

    /** Единственный путь открытия/закрытия: идемпотентен, уведомляет слушателя только при смене. */
    public void setOpen(boolean value) {
        if (open == value) {
            if (value) {
                JDialog dialog = ensureWindow();
                if (dialog != null && !dialog.isVisible()) {
                    showWindow(dialog);
                }
            }
            return;
        }
        open = value;
        if (value) {
            JDialog dialog = ensureWindow();
            if (dialog != null) {
                showWindow(dialog);
            }
        } else if (window != null) {
            window.setVisible(false);
        }
        if (onOpenChanged != null) {
            onOpenChanged.accept(value);
        }
    }

    /** Обработчик крестика окна: закрывает тем же путём setOpen(false). */
    public void closeRequested() {
        setOpen(false);
    }

    /** Скрывает и уничтожает окно: только при закрытии главного окна. */
    public void dispose() {
        open = false;
        if (window != null) {
            window.setVisible(false);
            window.dispose();
            window = null;
        }
    }

    private void showWindow(JDialog dialog) {
        Rectangle screen = screenBounds();
        Point center = StandDockHost.centerOnScreen(screen, dialog.getSize());
        dialog.setLocation(center.x, center.y);
        dialog.setVisible(true);
    }

    private Rectangle screenBounds() {
        if (owner != null) {
            GraphicsConfiguration gc = owner.getGraphicsConfiguration();
            if (gc != null) {
                return gc.getBounds();
            }
        }
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice()
                .getDefaultConfiguration().getBounds();
    }
}
