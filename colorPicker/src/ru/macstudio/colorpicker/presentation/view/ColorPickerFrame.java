package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.StatusMessage;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/**
 * Тонкое главное окно: собирает панели-карточки и отрисовывает снимок контроллера.
 * Не содержит бизнес-логики, путей и формата файла; действия делегирует контроллеру.
 */
public final class ColorPickerFrame extends JFrame implements ColorPickerView {
    private static final boolean SHOW_ASSIGNMENT = true;

    private ColorPickerCard colorPickerCard;
    private PaletteCard paletteCard;
    private SelectedColorsCard selectedColorsCard;
    private AssignmentCard assignmentCard;
    private final StatusBarPanel statusBar;
    private JPanel rootPanel;
    private boolean enforcingMinimum;

    public ColorPickerFrame(ColorPickerController controller) {
        super("Mac Studio · Color Picker — цвета 44 окон");
        if (controller == null) {
            throw new IllegalArgumentException("Контроллер не задан");
        }
        ColorPickerViewModel vm = controller.viewModel();

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setIconImage(AppIconFactory.createAppIcon());

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.BG_DEEP);
        rootPanel = root;
        setContentPane(root);

        root.add(new HeaderPanel(), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(14, 0));
        center.setBackground(UiTheme.BG_DEEP);
        center.setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        paletteCard = new PaletteCard(vm.paletteColors());
        paletteCard.setOnColorChanged(controller::onPaletteColorPicked);
        center.add(paletteCard, BorderLayout.WEST);
        center.add(buildRightColumn(controller, vm), BorderLayout.CENTER);
        root.add(center, BorderLayout.CENTER);

        statusBar = new StatusBarPanel();
        root.add(statusBar, BorderLayout.SOUTH);

        render(vm);

        // Минимальный размер окна = сумма минимальных размеров контролов:
        // палитра 206 + зазор 14 + карточка «Цвет» (hex 300 + прямоугольный пикер 230 + поля 232)
        // плюс поля/рамки. Прямоугольный пикер растягивается по ширине до этого минимума,
        // hex-пикер, поля/кнопка и высоты контролов остаются постоянными.
        pack();
        java.awt.Insets ins = getInsets();
        Dimension min = new Dimension(root.getPreferredSize().width + ins.left + ins.right,
                root.getPreferredSize().height + ins.top + ins.bottom);
        setMinimumSize(min);
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int w = Math.max(min.width, Math.min(1480, screen.width - 40));
        int h = Math.max(min.height, Math.min(940, screen.height - 70));
        setSize(w, h);
        setLocationRelativeTo(null);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                enforceMinimumSizeFromLayout();
            }
        });
    }

    @Override
    public void setVisible(boolean visible) {
        super.setVisible(visible);
        if (visible) {
            enforceMinimumSizeFromLayout();
        }
    }

    /**
     * Не даёт окну сжиматься ниже реального минимума layout: учитывает фактическую высоту
     * декораций (заголовок окна), которую JFrame.getInsets() до показа занижает. Поэтому при
     * уменьшении высоты окно останавливается там, где карточка «Цвет» ещё целиком помещается
     * (hex 300×204, прямоугольный пикер 230×166 — без вертикального масштабирования).
     */
    private void enforceMinimumSizeFromLayout() {
        if (rootPanel == null || enforcingMinimum) {
            return;
        }
        enforcingMinimum = true;
        try {
            int rootW = rootPanel.getWidth();
            int rootH = rootPanel.getHeight();
            if (rootW <= 0 || rootH <= 0) {
                return;
            }
            Dimension pref = rootPanel.getPreferredSize();
            int decoW = Math.max(0, getWidth() - rootW);
            int decoH = Math.max(0, getHeight() - rootH);
            Dimension min = new Dimension(pref.width + decoW, pref.height + decoH);
            if (!min.equals(getMinimumSize())) {
                setMinimumSize(min);
            }
            if (getWidth() < min.width || getHeight() < min.height) {
                setSize(Math.max(getWidth(), min.width), Math.max(getHeight(), min.height));
            }
        } finally {
            enforcingMinimum = false;
        }
    }

    private JPanel buildRightColumn(ColorPickerController controller, ColorPickerViewModel vm) {
        JPanel col = new JPanel(new GridBagLayout());
        col.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.gridy = 0;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.insets = new Insets(0, 0, 12, 0);
        colorPickerCard = new ColorPickerCard(controller);
        col.add(colorPickerCard, gc);

        gc.gridy = 1;
        gc.weighty = 0.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.insets = new Insets(0, 0, 0, 0);
        selectedColorsCard = new SelectedColorsCard(controller);
        col.add(selectedColorsCard, gc);

        assignmentCard = new AssignmentCard(vm);
        if (SHOW_ASSIGNMENT) {
            gc.gridy = 2;
            gc.weighty = 0.0;
            gc.fill = GridBagConstraints.HORIZONTAL;
            gc.insets = new Insets(12, 0, 0, 0);
            col.add(assignmentCard, gc);
        }

        gc.gridy = SHOW_ASSIGNMENT ? 3 : 2;
        gc.weighty = 1.0;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.BOTH;
        gc.insets = new Insets(0, 0, 0, 0);
        JPanel glue = new JPanel();
        glue.setOpaque(false);
        col.add(glue, gc);
        return col;
    }

    @Override
    public void render(ColorPickerViewModel vm) {
        if (vm == null) {
            return;
        }
        colorPickerCard.showEditedColor(vm.editedColor(), vm.hsv());
        paletteCard.showColor(vm.hsv());
        selectedColorsCard.render(vm.selectedColors(), vm.mainSelected(), vm.selectedSmallIndex(),
                vm.newSlotSelected(), vm.pendingColor(), vm.mainColor(), vm.canClearSelected());
        assignmentCard.update(vm);
        statusBar.showCycle(vm.fallbackCycle(), vm.cycleLength());
    }

    @Override
    public void showStatus(StatusMessage status) {
        statusBar.showStatus(status);
    }

    @Override
    public void beep() {
        Toolkit.getDefaultToolkit().beep();
    }
}
