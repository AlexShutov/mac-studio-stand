package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Component;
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

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.Timer;

import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.model.WindowBounds;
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
 * Окно стартует по полному preferred контенту без полос прокрутки, может только увеличиваться;
 * размеры и позиция сохраняются в системном Preferences.
 */
public final class ColorPickerFrame extends JFrame implements ColorPickerView {
    private static final boolean SHOW_ASSIGNMENT = true;
    private static final int HALF_GAP = 14;
    private static final int TABLES_GAP = 4;
    private static final int BOUNDS_SAVE_DELAY_MS = 350;

    private ColorPickerCard colorPickerCard;
    private PaletteCard paletteCard;
    private SelectedColorsCard selectedColorsCard;
    private AssignmentCard assignmentCard;
    private StandDockHost standDockHost;
    private ColorTablesPanel tablesPanel;
    private final StatusBarPanel statusBar;
    private final DockStateRepository dockRepository;
    private final Timer boundsSaveTimer;
    private String lastScreenId;
    private JPanel rootPanel;
    private HeaderPanel headerPanel;
    private JPanel centerPanel;
    private boolean enforcingMinimum;
    private boolean switchingLayout;
    private boolean startupPhase = true;
    private int decorationWidth;
    private int decorationHeight;
    private int dockedContentWidth;
    private int dockedContentHeight;
    private int compactContentWidth;
    private int compactContentHeight;
    private Rectangle dockedWindowBounds;
    private Rectangle dockedDefaultBounds;
    private WindowBounds startupSavedBounds;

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
        boundsSaveTimer = new Timer(BOUNDS_SAVE_DELAY_MS, e -> persistWindowBounds());
        boundsSaveTimer.setRepeats(false);
        boundsSaveTimer.setCoalesce(true);
        ColorPickerViewModel vm = controller.viewModel();

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                persistScreenId();
                boundsSaveTimer.stop();
                persistWindowBounds();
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

        // Половина окна — визуализация, вторая половина — таблицы цветов. GridLayout(1, 2)
        // делит ширину строго пополам при любом размере окна.
        centerPanel = new JPanel(new GridLayout(1, 2, HALF_GAP, 0));
        centerPanel.setBackground(UiTheme.BG_DEEP);
        centerPanel.setBorder(BorderFactory.createEmptyBorder(10, 18, 8, 18));
        standDockHost = new StandDockHost(geometry, controller, vm, dockRepository, this, spaceMouseSource);
        standDockHost.setOnDockChanged(this::onDockChanged);
        tablesPanel = buildTablesPanel(controller, vm);
        if (assignmentCard != null) {
            standDockHost.setOnPickId(id -> assignmentCard.selectWindow(StandRenderViewState.windowNumber(id)));
        }
        centerPanel.add(standDockHost);
        centerPanel.add(tablesPanel);
        root.add(centerPanel, BorderLayout.CENTER);

        headerPanel = new HeaderPanel(this::headerFillWidth);
        root.add(headerPanel, BorderLayout.NORTH);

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
        computeContentSizes();
        rootPanel.setSize(dockedContentWidth, dockedContentHeight);
        rootPanel.validate();

        GraphicsConfiguration config = startupConfiguration();
        String chosenScreenId = config.getDevice() == null ? null : config.getDevice().getIDstring();
        if (dockRepository != null && chosenScreenId != null && !chosenScreenId.isBlank()) {
            dockRepository.saveScreenId(chosenScreenId);
        }
        lastScreenId = chosenScreenId;
        Rectangle screenRect = logicalScreenBounds(config);
        Insets insets = screenInsets(config);
        WindowBounds savedMain = dockRepository == null ? null : dockRepository.loadWindowBounds().orElse(null);
        startupSavedBounds = savedMain;
        int dockedWindowWidth = dockedContentWidth + decoW;
        int dockedWindowHeight = dockedContentHeight + decoH;
        Rectangle bounds;
        if (savedMain != null) {
            bounds = restoreBoundsOnScreen(new Rectangle(savedMain.x(), savedMain.y(),
                    savedMain.width(), savedMain.height()), screenRect, dockedWindowWidth, dockedWindowHeight);
        } else {
            bounds = contentBoundsOnScreen(screenRect, insets, dockedWindowWidth, dockedWindowHeight);
        }
        dockedDefaultBounds = bounds;
        setMinimumSize(new Dimension(dockedWindowWidth, dockedWindowHeight));
        setBounds(bounds);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                enforceMinimumSizeFromLayout();
                if (headerPanel != null) {
                    headerPanel.repaint();
                }
                scheduleBoundsSave();
            }

            @Override
            public void componentMoved(ComponentEvent e) {
                persistScreenId();
                scheduleBoundsSave();
            }
        });
        if (!standDockHost.isDocked()) {
            applyDockLayout(false);
        }
        startupPhase = false;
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

    private void scheduleBoundsSave() {
        if (startupPhase || switchingLayout || boundsSaveTimer == null) {
            return;
        }
        boundsSaveTimer.restart();
    }

    private void persistWindowBounds() {
        if (dockRepository == null) {
            return;
        }
        Rectangle bounds = getBounds();
        dockRepository.saveWindowBounds(new WindowBounds(bounds.x, bounds.y, bounds.width, bounds.height));
    }

    /**
     * Стартовые границы окна по полному контенту: окно центрируется по рабочей области экрана
     * (без меню-бара/панели задач), по высоте прижимается к верху с небольшим полем; размер
     * не урезается, если контент больше рабочей области.
     */
    public static Rectangle contentBoundsOnScreen(Rectangle screen, Insets insets, int width, int height) {
        Insets in = insets == null ? new Insets(0, 0, 0, 0) : insets;
        int left = screen.x + in.left;
        int top = screen.y + in.top;
        int usableWidth = screen.width - in.left - in.right;
        int usableHeight = screen.height - in.top - in.bottom;
        int x = left + Math.max(0, (usableWidth - width) / 2);
        int y = top + Math.max(0, Math.min(6, usableHeight - height));
        return new Rectangle(x, y, width, height);
    }

    /**
     * Восстановленные границы окна: не меньше контентного минимума и прижаты к экрану,
     * если сохранённая позиция вне него или окно больше экрана.
     */
    public static Rectangle restoreBoundsOnScreen(Rectangle saved, Rectangle screen, int minWidth, int minHeight) {
        int width = Math.max(saved.width, minWidth);
        int height = Math.max(saved.height, minHeight);
        int x = screen.x + Math.max(0, Math.min(saved.x - screen.x, screen.width - width));
        int y = screen.y + Math.max(0, Math.min(saved.y - screen.y, screen.height - height));
        return new Rectangle(x, y, width, height);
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
        if (switchingLayout || centerPanel == null || tablesPanel == null) {
            return;
        }
        switchingLayout = true;
        try {
            int dockedWidth = dockedContentWidth + decorationWidth;
            int dockedHeight = dockedContentHeight + decorationHeight;
            int compactWidth = compactContentWidth + decorationWidth;
            int compactHeight = compactContentHeight + decorationHeight;
            if (docked) {
                centerPanel.removeAll();
                centerPanel.setLayout(new GridLayout(1, 2, HALF_GAP, 0));
                centerPanel.add(standDockHost);
                centerPanel.add(tablesPanel);
                centerPanel.revalidate();
                centerPanel.repaint();
                setMinimumSize(new Dimension(dockedWidth, dockedHeight));
                if (dockedWindowBounds != null) {
                    setBounds(dockedWindowBounds);
                } else if (dockedDefaultBounds != null) {
                    setBounds(dockedDefaultBounds);
                }
                syncRootToWindowWidth(dockedContentWidth);
            } else {
                if (!startupPhase) {
                    dockedWindowBounds = getBounds();
                }
                centerPanel.removeAll();
                centerPanel.setLayout(new BorderLayout());
                centerPanel.add(tablesPanel, BorderLayout.CENTER);
                centerPanel.revalidate();
                centerPanel.repaint();
                setMinimumSize(new Dimension(compactWidth, compactHeight));
                Rectangle screen = currentScreenBounds();
                if (startupPhase && startupSavedBounds != null) {
                    Rectangle saved = new Rectangle(startupSavedBounds.x(), startupSavedBounds.y(),
                            startupSavedBounds.width(), startupSavedBounds.height());
                    setBounds(restoreBoundsOnScreen(saved, screen, compactWidth, compactHeight));
                } else {
                    Rectangle current = new Rectangle(getX(), getY(), compactWidth, compactHeight);
                    setBounds(restoreBoundsOnScreen(current, screen, compactWidth, compactHeight));
                }
                syncRootToWindowWidth(compactContentWidth);
            }
            rootPanel.revalidate();
            rootPanel.repaint();
            if (headerPanel != null) {
                headerPanel.repaint();
            }
            enforceMinimumSizeFromLayout();
        } finally {
            switchingLayout = false;
        }
    }

    private void syncRootToWindowWidth(int baseContentWidth) {
        int contentWidth = Math.max(baseContentWidth, getWidth() - decorationWidth);
        rootPanel.setSize(contentWidth, Math.max(1, rootPanel.getHeight()));
        rootPanel.validate();
    }

    private void computeContentSizes() {
        int centerLR = centerInsetsLR();
        int centerTB = centerInsetsTB();
        int tablesWidth = tablesPreferredWidth();
        int standWidth = standDockHost == null ? 0 : standDockHost.getPreferredSize().width;
        int halfWidth = Math.max(tablesWidth, standWidth);
        dockedContentWidth = centerLR + HALF_GAP + 2 * halfWidth;
        dockedContentHeight = headerHeight() + centerTB + tablesHeightForWidth(halfWidth) + statusHeight();
        compactContentWidth = centerLR + tablesWidth;
        compactContentHeight = headerHeight() + centerTB + tablesHeightForWidth(tablesWidth) + statusHeight();
    }

    private int centerInsetsLR() {
        if (centerPanel == null) {
            return 0;
        }
        Insets in = centerPanel.getInsets();
        return in.left + in.right;
    }

    private int centerInsetsTB() {
        if (centerPanel == null) {
            return 0;
        }
        Insets in = centerPanel.getInsets();
        return in.top + in.bottom;
    }

    private int headerHeight() {
        return headerPanel == null ? 0 : headerPanel.getPreferredSize().height;
    }

    private int statusHeight() {
        return statusBar == null ? 0 : statusBar.getPreferredSize().height;
    }

    /**
     * Ширина заливки шапки: в пристыкованном режиме — до правой границы левой ячейки
     * (включая левый отступ centerPanel); в отстыкованном/до раскладки — fallback по бренду.
     */
    private int headerFillWidth() {
        if (rootPanel == null || centerPanel == null || standDockHost == null || !standDockHost.isDocked()) {
            return -1;
        }
        int contentW = centerPanel.getWidth();
        if (contentW <= 0) {
            return -1;
        }
        int lr = centerInsetsLR();
        int cell = Math.max(0, (contentW - lr - HALF_GAP) / 2);
        return centerPanel.getInsets().left + cell;
    }

    /** Полная высота колонки таблиц при заданной ширине: preferred-высоты карточек + зазоры 4 px. */
    private int tablesHeightForWidth(int tablesWidth) {
        if (tablesPanel == null) {
            return 0;
        }
        int width = Math.max(1, tablesWidth);
        tablesPanel.setSize(width, Math.max(1, tablesPanel.getHeight()));
        tablesPanel.invalidate();
        tablesPanel.validate();
        int height = 0;
        int count = 0;
        for (Component child : tablesPanel.getComponents()) {
            if (!child.isVisible()) {
                continue;
            }
            height += child.getPreferredSize().height;
            count++;
        }
        height += TABLES_GAP * Math.max(0, count - 1);
        return Math.max(height, tablesPanel.getPreferredSize().height);
    }

    private int tablesPreferredWidth() {
        return Math.max(ColorTablesPanel.MIN_WIDTH, tablesPanel.getPreferredSize().width);
    }

    private static Rectangle logicalScreenBounds(GraphicsConfiguration config) {
        Rectangle bounds = config.getBounds();
        double scaleX = 1.0;
        double scaleY = 1.0;
        AffineTransform transform = config.getDefaultTransform();
        if (transform != null) {
            scaleX = Math.max(0.1, transform.getScaleX());
            scaleY = Math.max(0.1, transform.getScaleY());
        }
        int width = Math.max(1, (int) Math.round(bounds.width / scaleX));
        int height = Math.max(1, (int) Math.round(bounds.height / scaleY));
        return new Rectangle(bounds.x, bounds.y, width, height);
    }

    private static Insets screenInsets(GraphicsConfiguration config) {
        try {
            return Toolkit.getDefaultToolkit().getScreenInsets(config);
        } catch (RuntimeException ex) {
            return new Insets(0, 0, 0, 0);
        }
    }

    private Rectangle currentScreenBounds() {
        GraphicsConfiguration config = getGraphicsConfiguration();
        if (config != null) {
            return logicalScreenBounds(config);
        }
        try {
            return logicalScreenBounds(GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration());
        } catch (RuntimeException ex) {
            return new Rectangle(0, 0, 1, 1);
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
     * Не даёт окну сжиматься ниже контентного минимума: ширина фиксирована стартовым контентом
     * текущего режима, высота считается по эффективной ширине контента (не меньше базовой ширины
     * режима, чтобы live-resize не заставлял таблицы временно «толстеть») и растёт при росте
     * контента (например, при добавлении цветов в список); окно может только увеличиваться.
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
            int baseContentWidth = docked ? dockedContentWidth : compactContentWidth;
            int baseContentHeight = docked ? dockedContentHeight : compactContentHeight;
            int effectiveContentWidth = Math.max(baseContentWidth, rootPanel.getWidth());
            int centerLR = centerInsetsLR();
            int tablesWidth = docked ? Math.max(1, (effectiveContentWidth - centerLR - HALF_GAP) / 2)
                    : Math.max(1, effectiveContentWidth - centerLR);
            int requiredTablesHeight = tablesHeightForWidth(tablesWidth);
            int requiredContentHeight = headerHeight() + centerInsetsTB() + requiredTablesHeight + statusHeight();
            int minWidth = baseContentWidth + decorationWidth;
            int minHeight = Math.max(baseContentHeight, requiredContentHeight) + decorationHeight;
            Dimension min = new Dimension(minWidth, minHeight);
            if (!min.equals(getMinimumSize())) {
                setMinimumSize(min);
            }
            if (getWidth() < minWidth || getHeight() < minHeight) {
                setSize(Math.max(getWidth(), minWidth), Math.max(getHeight(), minHeight));
            }
        } finally {
            enforcingMinimum = false;
        }
    }

    /**
     * Правая половина окна — колонка таблиц цветов в порядке: «Цвет», «Список выбранных цветов»,
     * «Палитра проекта» (под списком, той же ширины), «Назначение цветов окнам 1–44».
     * Без внешнего JScrollPane: высота карточек следует ширине окна, окно растёт по контенту.
     */
    private ColorTablesPanel buildTablesPanel(ColorPickerController controller, ColorPickerViewModel vm) {
        ColorTablesPanel col = new ColorTablesPanel(new VerticalColumnLayout(TABLES_GAP));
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
