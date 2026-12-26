package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JPanel;

import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.port.DockStateRepository;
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
    private StandTabsCard standTabsCard;
    private StandDockHost standDockHost;
    private final StatusBarPanel statusBar;
    private JPanel rootPanel;
    private JPanel headerPanel;
    private JPanel centerPanel;
    private boolean enforcingMinimum;
    private int minimumWindowWidth;
    private int minimumWindowHeight;
    private int decorationWidth;
    private int decorationHeight;
    private int baseMinimumWindowWidth;

    public ColorPickerFrame(ColorPickerController controller, StandGeometry geometry, DockStateRepository dockRepository, Runnable onClosed) {
        super("Mac Studio · Color Picker — цвета 44 окон");
        if (controller == null) {
            throw new IllegalArgumentException("Контроллер не задан");
        }
        ColorPickerViewModel vm = controller.viewModel();

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (standDockHost != null) {
                    standDockHost.dispose();
                }
                onClosed.run();
            }

            @Override
            public void windowIconified(WindowEvent e) {
                if (standDockHost != null) {
                    standDockHost.setActive(false);
                }
            }

            @Override
            public void windowDeiconified(WindowEvent e) {
                if (standDockHost != null) {
                    standDockHost.setActive(true);
                }
            }
        });
        setIconImage(AppIconFactory.createAppIcon());

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.BG_DEEP);
        rootPanel = root;
        setContentPane(root);

        headerPanel = new HeaderPanel();
        root.add(headerPanel, BorderLayout.NORTH);

        centerPanel = new JPanel(new BorderLayout(14, 0));
        centerPanel.setBackground(UiTheme.BG_DEEP);
        centerPanel.setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        paletteCard = new PaletteCard(vm.paletteColors());
        paletteCard.setOnColorChanged(controller::onPaletteColorPicked);
        centerPanel.add(paletteCard, BorderLayout.WEST);
        centerPanel.add(buildRightColumn(controller, vm, geometry, dockRepository), BorderLayout.CENTER);
        root.add(centerPanel, BorderLayout.CENTER);

        statusBar = new StatusBarPanel();
        root.add(statusBar, BorderLayout.SOUTH);

        render(vm);

        // Минимальный размер окна считаем не из высоты pack() (ColorSequence до раскладки
        // может завысить перенос строк), а из суммы preferred-размеров контролов при
        // минимальной ширине + реальных декораций окна. Ширина: палитра 206 + зазор 14 +
        // карточка «Цвет» минимум 820 (hex 300 + прямоугольный пикер 230 + поля 232 + зазоры)
        // + поля/рамки = 1076 контента + 14 декораций = 1090. Высота — preferred корня,
        // разложенного на этой минимальной ширине (карточка «Цвет» 282 + остальные карточки),
        // + реальная высота декораций (заголовок окна). setMinimumSize ставится ДО показа,
        // чтобы оконный менеджер сам не давал пользователю сжать окно ниже минимума.
        pack();
        int decoW = Math.max(0, getWidth() - root.getWidth());
        int decoH = Math.max(0, getHeight() - root.getHeight());
        if (decoW == 0) {
            decoW = getInsets().left + getInsets().right;
        }
        if (decoH == 0) {
            decoH = getInsets().top + getInsets().bottom;
        }
        decorationWidth = decoW;
        decorationHeight = decoH;
        int contentMinW = Math.max(centerPanel.getPreferredSize().width, headerPanel.getPreferredSize().width);
        root.setSize(contentMinW, Math.max(root.getHeight(), root.getPreferredSize().height));
        root.validate();
        int contentMinH = root.getPreferredSize().height;
        minimumWindowWidth = contentMinW + decoW;
        minimumWindowHeight = contentMinH + decoH;
        baseMinimumWindowWidth = minimumWindowWidth;
        setMinimumSize(new Dimension(minimumWindowWidth, minimumWindowHeight));
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int w = Math.max(minimumWindowWidth, Math.min(1480, screen.width - 40));
        int h = Math.max(minimumWindowHeight, Math.min(956, screen.height - 70));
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
     * Не даёт окну сжиматься ниже реального минимума layout. Ширина минимума фиксируется
     * из pack() (~1090 px), чтобы длинный текст статуса не мешал сжатию; высота считается как
     * preferred-высота корня + фактические декорации (height окна − высота корня), поэтому при
     * уменьшении окно останавливается там, где карточка «Цвет» ещё целиком помещается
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
            // Размер декораций фиксируется при создании окна: вычисление (height окна − height корня)
            // во время динамического роста окна даёт устаревшую высоту корня и раздувает минимум.
            int decoW = decorationWidth;
            int decoH = decorationHeight;
            int contentMinW = Math.max(centerPanel.getPreferredSize().width, headerPanel.getPreferredSize().width);
            int prefH = rootPanel.getPreferredSize().height;
            int minW = Math.max(baseMinimumWindowWidth, contentMinW + decoW);
            int minH = prefH + decoH;
            Dimension min = new Dimension(minW, minH);
            minimumWindowWidth = min.width;
            minimumWindowHeight = min.height;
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

    private JPanel buildRightColumn(ColorPickerController controller, ColorPickerViewModel vm, StandGeometry geometry,
                                    DockStateRepository dockRepository) {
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

        if (SHOW_ASSIGNMENT) {
            standDockHost = new StandDockHost(geometry, controller, vm, dockRepository, this);
            standTabsCard = new StandTabsCard(vm, standDockHost);
            standTabsCard.tabs().addChangeListener(e ->
                    standDockHost.setActive(standTabsCard.tabs().getSelectedIndex() == 0));
            assignmentCard = standTabsCard.assignmentCard();
            gc.gridy = 2;
            gc.weighty = 0.0;
            gc.fill = GridBagConstraints.HORIZONTAL;
            gc.insets = new Insets(4, 0, 0, 0);
            col.add(standTabsCard, gc);
        } else {
            assignmentCard = new AssignmentCard(vm);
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
        colorPickerCard.showEditedColor(vm.editedColor(), vm.hsv(),
                vm.editingMain() ? vm.activeMainRole() : null);
        paletteCard.showColor(vm.hsv());
        selectedColorsCard.render(vm);
        if (standTabsCard != null) {
            standDockHost.update(vm);
        }
        assignmentCard.update(vm);
        statusBar.showCycle(vm.fallbackCycle(), vm.cycleLength());
        if (isVisible()) {
            rootPanel.revalidate();
            enforceMinimumSizeFromLayout();
        }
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
