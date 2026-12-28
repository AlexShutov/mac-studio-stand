package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.AffineTransform;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.port.DockStateRepository;
import ru.macstudio.colorpicker.domain.port.SpaceMouseSource;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StatusMessage;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.VerticalColumnLayout;

/**
 * Тонкое главное окно: слева половина окна — 3D-визуализация подставки, справа половина — таблицы
 * цветов (пикер, выбранные цвета и назначение окон), вверху заголовок, внизу статус.
 * Не содержит бизнес-логики, путей и формата файла; действия делегирует контроллеру.
 */
public final class ColorPickerFrame extends JFrame implements ColorPickerView {
    private static final boolean SHOW_ASSIGNMENT = true;
    private static final int HALF_GAP = 14;
    private static final int MIN_DOCKED_WIDTH = 900;
    private static final int CENTER_BORDER_LR = 36;
    private static final int SCROLLBAR_ALLOWANCE = 18;

    private ColorPickerCard colorPickerCard;
    private PaletteCard paletteCard;
    private SelectedColorsCard selectedColorsCard;
    private AssignmentCard assignmentCard;
    private StandDockHost standDockHost;
    private ColorTablesPanel tablesPanel;
    private JScrollPane tablesScroll;
    private final StatusBarPanel statusBar;
    private final DockStateRepository dockRepository;
    private String lastScreenId;
    private JPanel rootPanel;
    private JPanel headerPanel;
    private JPanel centerPanel;
    private boolean enforcingMinimum;
    private boolean switchingLayout;
    private int minimumWindowWidth;
    private int minimumWindowHeight;
    private int decorationWidth;
    private int decorationHeight;
    private int dockedMinimumWidth;
    private int compactMinimumWidth;
    private int dockedDefaultWidth;
    private int dockedDefaultHeight;
    private Rectangle dockedWindowBounds;

    public ColorPickerFrame(ColorPickerController controller, StandGeometry geometry, DockStateRepository dockRepository, Runnable onClosed) {
        this(controller, geometry, dockRepository, onClosed, null);
    }

    public ColorPickerFrame(ColorPickerController controller, StandGeometry geometry, DockStateRepository dockRepository,
                            Runnable onClosed, SpaceMouseSource spaceMouseSource) {
        super("Mac Studio · Color Picker — цвета 44 окон");
        if (controller == null) {
            throw new IllegalArgumentException("Контроллер не задан");
        }
        this.dockRepository = dockRepository;
        ColorPickerViewModel vm = controller.viewModel();

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                persistScreenId();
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
        setIconImages(List.of(AppIconFactory.createAppIcon(64), AppIconFactory.createAppIcon(256),
                AppIconFactory.createAppIcon(1024)));

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.BG_DEEP);
        rootPanel = root;
        setContentPane(root);

        headerPanel = new HeaderPanel();
        root.add(headerPanel, BorderLayout.NORTH);

        // Половина окна — визуализация, вторая половина — таблицы цветов. GridLayout(1, 2)
        // делит ширину строго пополам при любом размере окна.
        centerPanel = new JPanel(new GridLayout(1, 2, HALF_GAP, 0));
        centerPanel.setBackground(UiTheme.BG_DEEP);
        centerPanel.setBorder(BorderFactory.createEmptyBorder(10, 18, 8, 18));
        standDockHost = new StandDockHost(geometry, controller, vm, dockRepository, this, spaceMouseSource);
        standDockHost.setOnDockChanged(this::onDockChanged);
        tablesScroll = buildTablesScroll(controller, vm);
        if (assignmentCard != null) {
            standDockHost.setOnPickId(id -> assignmentCard.selectWindow(StandRenderViewState.windowNumber(id)));
        }
        centerPanel.add(standDockHost);
        centerPanel.add(tablesScroll);
        root.add(centerPanel, BorderLayout.CENTER);

        statusBar = new StatusBarPanel();
        root.add(statusBar, BorderLayout.SOUTH);

        render(vm);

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
        int contentPrefW = Math.max(centerPanel.getPreferredSize().width, headerPanel.getPreferredSize().width);
        root.setSize(contentPrefW, Math.max(root.getHeight(), root.getPreferredSize().height));
        root.validate();
        int contentMinH = root.getPreferredSize().height;
        minimumWindowHeight = contentMinH + decoH;
        int tablesPrefH = tablesPanel == null ? 0 : tablesPanel.getPreferredSize().height;
        if (tablesPanel != null) {
            int cardsH = colorPickerCard.getPreferredSize().height + selectedColorsCard.getPreferredSize().height
                    + paletteCard.getPreferredSize().height
                    + (assignmentCard == null ? 0 : assignmentCard.getPreferredSize().height);
            int gaps = assignmentCard == null ? 2 * 8 : 3 * 8;
            tablesPrefH = Math.max(tablesPrefH, cardsH + gaps);
        }
        int fullContentH = headerPanel.getPreferredSize().height + centerPanel.getInsets().top
                + centerPanel.getInsets().bottom + tablesPrefH + statusBar.getPreferredSize().height;
        int fullWindowHeight = fullContentH + decoH;
        dockedMinimumWidth = Math.max(MIN_DOCKED_WIDTH, CENTER_BORDER_LR + 2 * 280 + HALF_GAP + decoW);
        compactMinimumWidth = ColorTablesPanel.MIN_WIDTH + CENTER_BORDER_LR + SCROLLBAR_ALLOWANCE + decoW;
        minimumWindowWidth = dockedMinimumWidth;
        setMinimumSize(new Dimension(dockedMinimumWidth, minimumWindowHeight));

        GraphicsConfiguration config = startupConfiguration();
        String chosenScreenId = config.getDevice() == null ? null : config.getDevice().getIDstring();
        if (dockRepository != null && chosenScreenId != null && !chosenScreenId.isBlank()) {
            dockRepository.saveScreenId(chosenScreenId);
        }
        lastScreenId = chosenScreenId;
        if (isMacOs()) {
            // macOS: экран уже в логических точках, рамка окна системная — берём рабочую область без меню-бара.
            Rectangle startup = startupBoundsMacOs(config.getBounds(),
                    Toolkit.getDefaultToolkit().getScreenInsets(config), minimumWindowWidth,
                    Math.max(minimumWindowHeight, fullWindowHeight));
            setBounds(startup);
            dockedDefaultWidth = startup.width;
            dockedDefaultHeight = startup.height;
        } else {
            // Окно занимает почти весь экран: экран в физических пикселях делится на масштаб HiDPI.
            Rectangle screenBounds = config.getBounds();
            double sx = 1.0;
            double sy = 1.0;
            AffineTransform transform = config.getDefaultTransform();
            if (transform != null) {
                sx = Math.max(0.1, transform.getScaleX());
                sy = Math.max(0.1, transform.getScaleY());
            }
            int screenLogicalW = Math.max(1, (int) Math.round(screenBounds.width / sx));
            int screenLogicalH = Math.max(1, (int) Math.round(screenBounds.height / sy));
            int w = Math.max(minimumWindowWidth, screenLogicalW - 24);
            int h = Math.max(minimumWindowHeight, screenLogicalH - 48);
            setSize(w, h);
            int x = Math.max(0, (screenLogicalW - w) / 2);
            int y = Math.max(0, Math.min(6, screenLogicalH - h));
            setLocation(screenBounds.x + x, screenBounds.y + y);
            dockedDefaultWidth = w;
            dockedDefaultHeight = h;
        }

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                enforceMinimumSizeFromLayout();
            }

            @Override
            public void componentMoved(ComponentEvent e) {
                persistScreenId();
            }
        });
        if (!standDockHost.isDocked()) {
            applyDockLayout(false);
        }
    }

    private static boolean isMacOs() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
    }

    /** Индекс сохранённого экрана в списке экранов; иначе индекс экрана по умолчанию (0 для пустого списка). */
    public static int screenIndex(String[] screenIds, int defaultIndex, String savedId) {
        if (screenIds == null || screenIds.length == 0) {
            return 0;
        }
        if (savedId != null) {
            for (int i = 0; i < screenIds.length; i++) {
                if (savedId.equals(screenIds[i])) {
                    return i;
                }
            }
        }
        return defaultIndex;
    }

    private GraphicsConfiguration startupConfiguration() {
        try {
            GraphicsEnvironment env = GraphicsEnvironment.getLocalGraphicsEnvironment();
            GraphicsDevice[] devices = env.getScreenDevices();
            if (devices != null && devices.length > 0) {
                String[] screenIds = new String[devices.length];
                GraphicsDevice defaultDevice = env.getDefaultScreenDevice();
                int defaultIndex = 0;
                for (int i = 0; i < devices.length; i++) {
                    screenIds[i] = devices[i].getIDstring();
                    if (defaultDevice != null && (devices[i] == defaultDevice || devices[i].equals(defaultDevice))) {
                        defaultIndex = i;
                    }
                }
                String savedId = dockRepository == null ? null : dockRepository.loadScreenId().orElse(null);
                int index = screenIndex(screenIds, defaultIndex, savedId);
                GraphicsConfiguration chosen = devices[index].getDefaultConfiguration();
                if (chosen != null) {
                    return chosen;
                }
            }
        } catch (RuntimeException ex) {
            // Если список экранов недоступен, падаем на конфигурацию окна / экран по умолчанию.
        }
        GraphicsConfiguration fallback = getGraphicsConfiguration();
        if (fallback != null) {
            return fallback;
        }
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
    }

    private void persistScreenId() {
        if (dockRepository == null) {
            return;
        }
        GraphicsConfiguration gc = getGraphicsConfiguration();
        if (gc == null || gc.getDevice() == null) {
            return;
        }
        String id = gc.getDevice().getIDstring();
        if (id != null && !id.isBlank() && !id.equals(lastScreenId)) {
            dockRepository.saveScreenId(id);
            lastScreenId = id;
        }
    }

    /**
     * Стартовые границы окна на macOS (логические точки): почти вся рабочая область экрана
     * (экран без меню-бара) с теми же полями 24/48, что и на Windows; меньше минимума окно не сжимается.
     */
    public static Rectangle startupBoundsMacOs(Rectangle screen, Insets insets, int minWidth, int minHeight) {
        int left = screen.x + insets.left;
        int top = screen.y + insets.top;
        int usableWidth = screen.width - insets.left - insets.right;
        int usableHeight = screen.height - insets.top - insets.bottom;
        int w = Math.max(minWidth, usableWidth - 24);
        int h = Math.max(minHeight, usableHeight - 48);
        int x = left + Math.max(0, (usableWidth - w) / 2);
        int y = top + Math.max(0, Math.min(6, usableHeight - h));
        return new Rectangle(x, y, w, h);
    }

    private void onDockChanged() {
        applyDockLayout(standDockHost.isDocked());
    }

    /**
     * Пристыковано: левая половина окна — визуализация, правая — таблицы цветов.
     * Отстыковано: визуализация в отдельном окне, главное окно сжимается до ширины таблиц цветов
     * (без заглушки и надписи), а при обратной пристыковке восстанавливает прежние размер и позицию.
     */
    private void applyDockLayout(boolean docked) {
        if (switchingLayout || centerPanel == null || tablesScroll == null) {
            return;
        }
        switchingLayout = true;
        try {
            if (docked) {
                centerPanel.removeAll();
                centerPanel.setLayout(new GridLayout(1, 2, HALF_GAP, 0));
                centerPanel.add(standDockHost);
                centerPanel.add(tablesScroll);
                centerPanel.revalidate();
                centerPanel.repaint();
                setMinimumSize(new Dimension(dockedMinimumWidth, minimumWindowHeight));
                if (dockedWindowBounds != null) {
                    setBounds(dockedWindowBounds);
                } else {
                    setSize(dockedDefaultWidth, dockedDefaultHeight);
                }
            } else {
                dockedWindowBounds = getBounds();
                centerPanel.removeAll();
                centerPanel.setLayout(new BorderLayout());
                centerPanel.add(tablesScroll, BorderLayout.CENTER);
                centerPanel.revalidate();
                centerPanel.repaint();
                setMinimumSize(new Dimension(compactMinimumWidth, minimumWindowHeight));
                setSize(compactMinimumWidth, minimumWindowHeight);
            }
            rootPanel.revalidate();
            rootPanel.repaint();
            enforceMinimumSizeFromLayout();
        } finally {
            switchingLayout = false;
        }
    }

    @Override
    public void setVisible(boolean visible) {
        super.setVisible(visible);
        if (visible) {
            enforceMinimumSizeFromLayout();
        }
    }

    /**
     * Не даёт окну сжиматься ниже стабильного минимума: пристыковано — половина окна
     * должна оставаться читаемой (900 px), отстыковано — ширина таблиц цветов (842 px);
     * высота — preferred-высота корня с компактным вьюпортом прокрутки + фактические
     * декорации. Минимум не зависит от текущей растянутой раскладки и не «прыгает»
     * при изменении размеров окна.
     */
    private void enforceMinimumSizeFromLayout() {
        if (rootPanel == null || enforcingMinimum) {
            return;
        }
        enforcingMinimum = true;
        try {
            if (rootPanel.getWidth() <= 0 || rootPanel.getHeight() <= 0) {
                return;
            }
            boolean docked = standDockHost == null || standDockHost.isDocked();
            int minW = docked ? dockedMinimumWidth : compactMinimumWidth;
            int minH = minimumWindowHeight;
            Dimension min = new Dimension(minW, minH);
            if (!min.equals(getMinimumSize())) {
                setMinimumSize(min);
            }
            if (getWidth() < minW || getHeight() < minH) {
                setSize(Math.max(getWidth(), minW), Math.max(getHeight(), minH));
            }
        } finally {
            enforcingMinimum = false;
        }
    }

    /**
     * Правая половина окна — прокручиваемая колонка таблиц цветов в порядке:
     * «Цвет», «Список выбранных цветов», «Палитра проекта» (под списком, той же ширины),
     * «Назначение цветов окнам 1–44».
     */
    private JScrollPane buildTablesScroll(ColorPickerController controller, ColorPickerViewModel vm) {
        ColorTablesPanel col = new ColorTablesPanel(new VerticalColumnLayout(8));
        colorPickerCard = new ColorPickerCard(controller);
        col.add(colorPickerCard);
        selectedColorsCard = new SelectedColorsCard(controller);
        col.add(selectedColorsCard);
        paletteCard = new PaletteCard(vm.paletteColors());
        paletteCard.setOnColorChanged(controller::onPaletteColorPicked);
        col.add(paletteCard);
        if (SHOW_ASSIGNMENT) {
            assignmentCard = new AssignmentCard(vm);
            col.add(assignmentCard);
        }
        tablesPanel = col;
        JScrollPane scroll = new JScrollPane(col, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(true);
        scroll.setBackground(UiTheme.BG_DEEP);
        scroll.getViewport().setOpaque(true);
        scroll.getViewport().setBackground(UiTheme.BG_DEEP);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getHorizontalScrollBar().setUnitIncrement(18);
        return scroll;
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
        if (standDockHost != null) {
            standDockHost.update(vm);
        }
        if (assignmentCard != null) {
            assignmentCard.update(vm);
        }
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
