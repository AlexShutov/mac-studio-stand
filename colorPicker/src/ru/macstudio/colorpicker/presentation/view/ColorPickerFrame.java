package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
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
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.util.function.Consumer;

import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.model.WindowBounds;
import ru.macstudio.colorpicker.domain.port.DockStateRepository;
import ru.macstudio.colorpicker.domain.port.SpaceMouseSource;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StatusMessage;
import ru.macstudio.colorpicker.presentation.controller.ThemeController;
import ru.macstudio.colorpicker.domain.model.ThemeModel;
import ru.macstudio.colorpicker.presentation.theme.SceneTheme;
import ru.macstudio.colorpicker.presentation.theme.ThemeRefresh;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;
import ru.macstudio.colorpicker.presentation.view.component.VerticalColumnLayout;

/**
 * Тонкое главное окно: слева половина окна — шапка и 3D-визуализация подставки, справа половина —
 * таблицы цветов с адаптивным сжатием до политики {@link ColorPickerLayoutState}; внизу статус.
 * Действия делегирует контроллеру, размеры и позиция сохраняются в системном Preferences.
 * Окна карточек «Цвет», «Палитра проекта» и «Назначение цветов» — независимые немодальные хосты.
 */
public final class ColorPickerFrame extends JFrame implements ColorPickerView {
    private static final boolean SHOW_ASSIGNMENT = true;
    private static final int TABLES_GAP = ColorPickerLayoutState.TABLES_GAP;
    private static final int BOUNDS_SAVE_DELAY_MS = 350;
    private static final int MIN_SIZE_WATCHDOG_MS = 100;

    private ColorPickerCard colorPickerCard;
    private PaletteCard paletteCard;
    private SelectedColorsCard selectedColorsCard;
    private AssignmentCard assignmentCard;
    private FallbackButtonsPanel fallbackPanel;
    private StandDockHost standDockHost;
    private ColorTablesPanel tablesPanel;
    private final StatusBarPanel statusBar;
    private final DockStateRepository dockRepository;
    private final Timer boundsSaveTimer;
    private final Timer minimumSizeTimer;
    private int minimumWindowWidth;
    private int minimumWindowHeight;
    private String lastScreenId;
    private JPanel rootPanel;
    private HeaderPanel headerPanel;
    private JPanel centerPanel;
    private JPanel leftColumn;
    private JPanel standPane;
    private JPanel tablesPane;
    private ColorPickerCard dialogColorCard;
    private PaletteCard dialogPaletteCard;
    private AssignmentCard dialogAssignmentCard;
    private CardWindowHost colorDetailHost;
    private CardWindowHost paletteWindowHost;
    private CardWindowHost assignmentWindowHost;
    private boolean detailsRequested;
    private boolean adjustingLayout;
    private boolean switchingLayout;
    private boolean startupPhase = true;
    private ColorPickerLayoutState.Result lastLayout;
    private int decorationWidth;
    private int decorationHeight;
    private int dockedContentWidth;
    private int dockedContentHeight;
    private int compactContentWidth;
    private int compactContentHeight;
    private Rectangle dockedWindowBounds;
    private Rectangle dockedDefaultBounds;
    private final ThemeController themeController;
    private Consumer<ThemeModel> themeListener;

    public ColorPickerFrame(ColorPickerController controller, StandGeometry geometry, DockStateRepository dockRepository, Runnable onClosed) {
        this(controller, geometry, dockRepository, onClosed, null, null);
    }

    public ColorPickerFrame(ColorPickerController controller, StandGeometry geometry, DockStateRepository dockRepository,
                            Runnable onClosed, SpaceMouseSource spaceMouseSource) {
        this(controller, geometry, dockRepository, onClosed, spaceMouseSource, null);
    }

    public ColorPickerFrame(ColorPickerController controller, StandGeometry geometry, DockStateRepository dockRepository,
                            Runnable onClosed, SpaceMouseSource spaceMouseSource, ThemeController themeController) {
        super("Mac Studio · Color Picker — цвета 44 окон");
        this.themeController = themeController;
        if (controller == null) {
            throw new IllegalArgumentException("Контроллер не задан");
        }
        this.dockRepository = dockRepository;
        boundsSaveTimer = new Timer(BOUNDS_SAVE_DELAY_MS, e -> persistWindowBounds());
        boundsSaveTimer.setRepeats(false);
        boundsSaveTimer.setCoalesce(true);
        minimumSizeTimer = new Timer(MIN_SIZE_WATCHDOG_MS, e -> enforceMinimumWindowSize());
        minimumSizeTimer.setRepeats(true);
        minimumSizeTimer.setCoalesce(true);
        ColorPickerViewModel vm = controller.viewModel();

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (themeController != null && themeListener != null) {
                    themeController.removeListener(themeListener);
                }
                persistScreenId();
                boundsSaveTimer.stop();
                minimumSizeTimer.stop();
                persistWindowBounds();
                disposeCardWindows();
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
        setIconImages(AppIconFactory.createWindowIcons());

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.bgDeep());
        rootPanel = root;
        JPanel holder = new JPanel(new java.awt.LayoutManager() {
            @Override
            public void addLayoutComponent(String name, java.awt.Component comp) {
            }

            @Override
            public void removeLayoutComponent(java.awt.Component comp) {
            }

            @Override
            public java.awt.Dimension preferredLayoutSize(java.awt.Container parent) {
                return root.getPreferredSize();
            }

            @Override
            public java.awt.Dimension minimumLayoutSize(java.awt.Container parent) {
                return root.getMinimumSize();
            }

            @Override
            public void layoutContainer(java.awt.Container parent) {
                Dimension minimum = root.getMinimumSize();
                root.setBounds(0, 0, Math.max(parent.getWidth(), minimum.width),
                        Math.max(parent.getHeight(), minimum.height));
            }
        });
        holder.setBackground(UiTheme.bgDeep());
        holder.add(root);
        setContentPane(holder);

        centerPanel = new JPanel();
        centerPanel.setBackground(UiTheme.bgDeep());
        centerPanel.setBorder(BorderFactory.createEmptyBorder());
        leftColumn = new JPanel(new BorderLayout());
        leftColumn.setBackground(UiTheme.bgDeep());
        standPane = new JPanel(new BorderLayout());
        standPane.setBackground(UiTheme.bgDeep());
        tablesPane = new JPanel(new BorderLayout());
        tablesPane.setBackground(UiTheme.bgDeep());
        SceneTheme initialSceneTheme = themeController == null
                ? SceneTheme.defaults() : themeController.currentSceneTheme();
        standDockHost = new StandDockHost(geometry, controller, vm, dockRepository, this, spaceMouseSource,
                initialSceneTheme);
        standDockHost.setOnDockChanged(this::onDockChanged);
        tablesPanel = buildTablesPanel(controller, vm);
        standPane.add(standDockHost, BorderLayout.CENTER);
        tablesPane.add(tablesPanel, BorderLayout.CENTER);

        headerPanel = new HeaderPanel(this::headerFillWidth);
        if (standDockHost.isDocked()) {
            buildDockedTree();
        } else {
            buildCompactTree();
        }
        root.add(centerPanel, BorderLayout.CENTER);

        statusBar = new StatusBarPanel();
        root.add(statusBar, BorderLayout.SOUTH);

        dialogColorCard = new ColorPickerCard(controller);
        dialogPaletteCard = new PaletteCard(vm.paletteColors());
        dialogPaletteCard.setOnColorChanged(controller::onPaletteColorPicked);
        dialogAssignmentCard = assignmentCard == null ? null : new AssignmentCard(vm);
        colorDetailHost = new CardWindowHost(this, "Цвет", dialogColorCard);
        paletteWindowHost = new CardWindowHost(this, "Палитра проекта", dialogPaletteCard);
        assignmentWindowHost = dialogAssignmentCard == null ? null
                : new CardWindowHost(this, "Назначение цветов окон 1–44", dialogAssignmentCard);
        colorDetailHost.setOnOpenChanged(open -> onDetailsWindowChanged(open));
        paletteWindowHost.setOnOpenChanged(open -> onCardWindowChanged(FallbackButtonsPanel.Kind.PALETTE, open));
        if (assignmentWindowHost != null) {
            assignmentWindowHost.setOnOpenChanged(open ->
                    onCardWindowChanged(FallbackButtonsPanel.Kind.ASSIGNMENT, open));
        }
        if (assignmentCard != null || dialogAssignmentCard != null) {
            standDockHost.setOnPickId(id -> {
                int window = StandRenderViewState.windowNumber(id);
                if (assignmentCard != null) {
                    assignmentCard.selectWindow(window);
                }
                if (dialogAssignmentCard != null) {
                    dialogAssignmentCard.selectWindow(window);
                }
            });
        }

        render(vm);

        pack();
        int decoW = Math.max(0, getWidth() - holder.getWidth());
        int decoH = Math.max(0, getHeight() - holder.getHeight());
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
        boolean dockedNow = standDockHost.isDocked();
        int dockedFullWindowW = dockedContentWidth + decoW;
        int dockedFullWindowH = dockedContentHeight + decoH;
        int compactFullWindowW = compactContentWidth + decoW;
        int compactFullWindowH = compactContentHeight + decoH;
        dockedDefaultBounds = contentBoundsOnScreen(screenRect, insets, dockedFullWindowW, dockedFullWindowH);

        Rectangle bounds;
        if (dockedNow) {
            int minWinW = ColorPickerLayoutState.DOCKED_MIN_WIDTH + decoW;
            if (savedMain != null) {
                int targetWinW = Math.max(savedMain.width(), minWinW);
                ColorPickerLayoutState.Result savedResult = measureLayout(true, targetWinW - decoW,
                        Math.max(1, savedMain.height() - decoH));
                int minWinH = savedResult.minContentH() + decoH;
                applyMinimumWindowSize(minWinW, minWinH);
                bounds = restoreBoundsOnScreen(new Rectangle(savedMain.x(), savedMain.y(),
                        savedMain.width(), savedMain.height()), screenRect, minWinW, minWinH);
            } else {
                ColorPickerLayoutState.Result fullResult = measureLayout(true, dockedContentWidth,
                        dockedContentHeight);
                int minWinH = fullResult.minContentH() + decoH;
                applyMinimumWindowSize(minWinW, minWinH);
                bounds = dockedDefaultBounds;
            }
        } else {
            int minWinW = ColorPickerLayoutState.COMPACT_MIN_WIDTH + decoW;
            if (savedMain != null) {
                int targetWinW = Math.max(savedMain.width(), minWinW);
                ColorPickerLayoutState.Result savedResult = measureLayout(false, targetWinW - decoW,
                        Math.max(1, savedMain.height() - decoH));
                int minWinH = savedResult.minContentH() + decoH;
                applyMinimumWindowSize(minWinW, minWinH);
                bounds = restoreBoundsOnScreen(new Rectangle(savedMain.x(), savedMain.y(),
                        savedMain.width(), savedMain.height()), screenRect, minWinW, minWinH);
            } else {
                ColorPickerLayoutState.Result fullResult = measureLayout(false, compactContentWidth,
                        compactContentHeight);
                int minWinH = fullResult.minContentH() + decoH;
                applyMinimumWindowSize(minWinW, minWinH);
                bounds = contentBoundsOnScreen(screenRect, insets, compactFullWindowW, compactFullWindowH);
            }
        }
        setBounds(bounds);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                updateResponsiveLayout(false);
                if (headerPanel != null) {
                    headerPanel.repaint();
                }
                scheduleMinimumSizeRecheck();
                scheduleBoundsSave();
            }

            @Override
            public void componentMoved(ComponentEvent e) {
                persistScreenId();
                scheduleBoundsSave();
            }
        });
        updateResponsiveLayout(false);
        startupPhase = false;
        minimumSizeTimer.start();
        if (themeController != null) {
            themeListener = model -> applyThemeAndRefresh();
            themeController.addListener(themeListener);
        }
    }

    /** Обновление темы в рантайме: UI-деревья окна и owned-окон, кэшированные цвета, иконки, 3D. */
    public void applyThemeAndRefresh() {
        SceneTheme scene = themeController == null ? SceneTheme.defaults() : themeController.currentSceneTheme();
        SwingUtilities.updateComponentTreeUI(this);
        if (rootPanel != null) {
            rootPanel.setBackground(UiTheme.bgDeep());
        }
        centerPanel.setBackground(UiTheme.bgDeep());
        leftColumn.setBackground(UiTheme.bgDeep());
        standPane.setBackground(UiTheme.bgDeep());
        tablesPane.setBackground(UiTheme.bgDeep());
        ThemeRefresh.apply(rootPanel);
        if (colorDetailHost != null) {
            colorDetailHost.applyThemeAndRefresh();
        }
        if (paletteWindowHost != null) {
            paletteWindowHost.applyThemeAndRefresh();
        }
        if (assignmentWindowHost != null) {
            assignmentWindowHost.applyThemeAndRefresh();
        }
        if (standDockHost != null) {
            standDockHost.applyThemeAndRefresh(scene);
        }
        setIconImages(AppIconFactory.createWindowIcons());
        if (rootPanel != null) {
            rootPanel.revalidate();
            rootPanel.repaint();
        }
        updateResponsiveLayout(true);
        repaint();
    }

    /** Полная высота пристыкованного контента: шапка слева над визуализацией, таблицы справа сверху. */
    public static int dockedContentHeight(int tablesHeight, int headerHeight, int standPreferredHeight,
                                          int statusHeight, int verticalInset) {
        return statusHeight + verticalInset + Math.max(tablesHeight, headerHeight + standPreferredHeight);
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

    /** Синхронизация дубликатов карточек в независимых окнах по снимку контроллера. */
    public static void syncCardWindows(ColorPickerCard dialogColor, PaletteCard dialogPalette,
                                       AssignmentCard dialogAssignment, ColorPickerViewModel vm) {
        if (vm == null) {
            return;
        }
        if (dialogColor != null) {
            dialogColor.showEditedColor(vm.editedColor(), vm.hsv(),
                    vm.editingMain() ? vm.activeMainRole() : null);
        }
        if (dialogPalette != null) {
            dialogPalette.showColor(vm.hsv());
        }
        if (dialogAssignment != null) {
            dialogAssignment.update(vm);
        }
    }

    private void onDetailsWindowChanged(boolean open) {
        detailsRequested = open;
        if (adjustingLayout) {
            return;
        }
        updateResponsiveLayout(!open);
    }

    private void onCardWindowChanged(FallbackButtonsPanel.Kind kind, boolean open) {
        if (adjustingLayout || fallbackPanel == null) {
            return;
        }
        fallbackPanel.setActive(kind, open);
    }

    private void toggleDetailsWindow() {
        if (colorDetailHost != null) {
            colorDetailHost.toggle();
        }
    }

    private void togglePaletteWindow() {
        if (paletteWindowHost != null) {
            paletteWindowHost.toggle();
        }
    }

    private void toggleAssignmentWindow() {
        if (assignmentWindowHost != null) {
            assignmentWindowHost.toggle();
        }
    }

    private void disposeCardWindows() {
        if (colorDetailHost != null) {
            colorDetailHost.dispose();
        }
        if (paletteWindowHost != null) {
            paletteWindowHost.dispose();
        }
        if (assignmentWindowHost != null) {
            assignmentWindowHost.dispose();
        }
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
        if (startupPhase || switchingLayout || adjustingLayout || boundsSaveTimer == null) {
            return;
        }
        boundsSaveTimer.restart();
    }

    /** Повторяющийся сторож минимума: на Windows модальный цикл перетаскивания перекрывает setBounds. */
    private void scheduleMinimumSizeRecheck() {
        if (startupPhase || minimumSizeTimer == null) {
            return;
        }
        if (!minimumSizeTimer.isRunning()) {
            minimumSizeTimer.start();
        }
    }

    private void applyMinimumWindowSize(int width, int height) {
        int w = Math.max(1, width);
        int h = Math.max(1, height);
        if (w == minimumWindowWidth && h == minimumWindowHeight) {
            return;
        }
        minimumWindowWidth = w;
        minimumWindowHeight = h;
        setMinimumSize(new Dimension(w, h));
        if (rootPanel != null) {
            rootPanel.setMinimumSize(new Dimension(Math.max(1, w - decorationWidth),
                    Math.max(1, h - decorationHeight)));
        }
    }

    private void enforceMinimumWindowSize() {
        if (startupPhase || switchingLayout || adjustingLayout || rootPanel == null
                || minimumWindowWidth <= 0 || minimumWindowHeight <= 0 || !isShowing()) {
            return;
        }
        int state = getExtendedState();
        if ((state & (Frame.ICONIFIED | Frame.MAXIMIZED_HORIZ | Frame.MAXIMIZED_VERT)) != 0) {
            return;
        }
        Dimension target = clampToMinimum(getWidth(), getHeight(), minimumWindowWidth, minimumWindowHeight);
        if (target.width != getWidth() || target.height != getHeight()) {
            setBounds(getX(), getY(), target.width, target.height);
            updateResponsiveLayout(false);
        }
    }

    /** Размер окна не меньше контентного минимума; меньший размер поднимается к минимуму. */
    public static Dimension clampToMinimum(int width, int height, int minWidth, int minHeight) {
        return new Dimension(Math.max(width, Math.max(1, minWidth)),
                Math.max(height, Math.max(1, minHeight)));
    }

    private void persistWindowBounds() {
        if (dockRepository == null) {
            return;
        }
        Rectangle bounds = getBounds();
        dockRepository.saveWindowBounds(new WindowBounds(bounds.x, bounds.y, bounds.width, bounds.height));
    }

    /** Стартовые границы окна по полному контенту: центрирование по рабочей области, прижатие к верху. */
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

    /** Восстановленные границы окна: не меньше минимума и прижаты к экрану. */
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

    /** Пристыкованная раскладка: ячейки из DockedColumnsLayout, шапка над левой визуализацией. */
    private void buildDockedTree() {
        if (headerPanel.getParent() != null) {
            headerPanel.getParent().remove(headerPanel);
        }
        centerPanel.removeAll();
        leftColumn.removeAll();
        centerPanel.setLayout(new DockedColumnsLayout());
        centerPanel.setBorder(BorderFactory.createEmptyBorder());
        standPane.setBorder(BorderFactory.createEmptyBorder(10, ColorPickerLayoutState.CELL_INSET, 8, 0));
        leftColumn.add(headerPanel, BorderLayout.NORTH);
        leftColumn.add(standPane, BorderLayout.CENTER);
        tablesPane.setBorder(BorderFactory.createEmptyBorder(10, 0, 8, ColorPickerLayoutState.CELL_INSET));
        centerPanel.add(leftColumn);
        centerPanel.add(tablesPane);
    }

    /** Компактная раскладка: шапка сверху на всю ширину окна над таблицами. */
    private void buildCompactTree() {
        if (headerPanel.getParent() != null) {
            headerPanel.getParent().remove(headerPanel);
        }
        centerPanel.removeAll();
        centerPanel.setLayout(new BorderLayout());
        centerPanel.setBorder(BorderFactory.createEmptyBorder());
        centerPanel.add(headerPanel, BorderLayout.NORTH);
        tablesPane.setBorder(BorderFactory.createEmptyBorder(10, ColorPickerLayoutState.CELL_INSET,
                8, ColorPickerLayoutState.CELL_INSET));
        centerPanel.add(tablesPane, BorderLayout.CENTER);
    }

    private void applyDockLayout(boolean docked) {
        if (switchingLayout || centerPanel == null || tablesPanel == null) {
            return;
        }
        switchingLayout = true;
        try {
            Rectangle screen = currentScreenBounds();
            if (docked) {
                buildDockedTree();
                Rectangle target = dockedWindowBounds != null ? dockedWindowBounds : dockedDefaultBounds;
                if (target == null) {
                    target = new Rectangle(getX(), getY(), dockedContentWidth + decorationWidth,
                            dockedContentHeight + decorationHeight);
                }
                int minWinW = ColorPickerLayoutState.DOCKED_MIN_WIDTH + decorationWidth;
                int targetContentW = Math.max(1, target.width - decorationWidth);
                ColorPickerLayoutState.Result targetResult = measureLayout(true, targetContentW,
                        Math.max(1, target.height - decorationHeight));
                int minWinH = targetResult.minContentH() + decorationHeight;
                applyMinimumWindowSize(minWinW, minWinH);
                setBounds(restoreBoundsOnScreen(target, screen, minWinW, minWinH));
            } else {
                if (!startupPhase) {
                    dockedWindowBounds = getBounds();
                }
                buildCompactTree();
                int minWinW = ColorPickerLayoutState.COMPACT_MIN_WIDTH + decorationWidth;
                int targetW = compactContentWidth + decorationWidth;
                int targetH = compactContentHeight + decorationHeight;
                ColorPickerLayoutState.Result targetResult = measureLayout(false, compactContentWidth,
                        compactContentHeight);
                int minWinH = targetResult.minContentH() + decorationHeight;
                applyMinimumWindowSize(minWinW, minWinH);
                Rectangle current = new Rectangle(getX(), getY(), targetW, targetH);
                setBounds(restoreBoundsOnScreen(current, screen, minWinW, minWinH));
            }
            centerPanel.revalidate();
            centerPanel.repaint();
            if (headerPanel != null) {
                headerPanel.revalidate();
                headerPanel.repaint();
            }
            updateResponsiveLayout(false);
            rootPanel.revalidate();
            rootPanel.repaint();
        } finally {
            switchingLayout = false;
        }
    }

    private void computeContentSizes() {
        int tablesWidth = tablesPreferredWidth();
        int standWidth = standDockHost == null ? 0 : standDockHost.getPreferredSize().width;
        int halfWidth = Math.max(tablesWidth, standWidth);
        int verticalInset = 18;
        dockedContentWidth = 36 + ColorPickerLayoutState.HALF_GAP + 2 * halfWidth;
        dockedContentHeight = dockedContentHeight(tablesHeightForWidth(halfWidth), headerHeight(),
                standPreferredHeight(), statusHeight(), verticalInset);
        compactContentWidth = 36 + tablesWidth;
        compactContentHeight = headerHeight() + verticalInset + tablesHeightForWidth(tablesWidth) + statusHeight();
    }

    private int standPreferredHeight() {
        return standDockHost == null ? 0 : standDockHost.getPreferredSize().height;
    }

    private int headerHeight() {
        return headerPanel == null ? 0 : headerPanel.getPreferredSize().height;
    }

    private int statusHeight() {
        return statusBar == null ? 0 : statusBar.getPreferredSize().height;
    }

    private int headerFillWidth() {
        if (standDockHost != null && standDockHost.isDocked()) {
            return Integer.MAX_VALUE;
        }
        return -1;
    }

    /** Полная высота колонки таблиц при заданной ширине: замеры карточек + зазоры 4 px. */
    private int tablesHeightForWidth(int tablesWidth) {
        if (tablesPanel == null) {
            return 0;
        }
        int width = Math.max(1, tablesWidth);
        int[] heights = tablesPanel.measureHeights(width);
        int cards = 3 + (assignmentCard == null ? 0 : 1);
        int height = heights[0] + heights[1] + heights[2] + (assignmentCard == null ? 0 : heights[3]);
        height += TABLES_GAP * Math.max(0, cards - 1);
        return height;
    }

    private int tablesPreferredWidth() {
        return Math.max(ColorTablesPanel.FULL_WIDTH, tablesPanel.getPreferredSize().width);
    }

    private ColorPickerLayoutState.Result measureLayout(boolean docked, int contentW, int contentH) {
        int width = Math.max(1, contentW);
        int height = Math.max(1, contentH);
        ColorPickerLayoutState.Widths widths = ColorPickerLayoutState.widths(docked, width);
        ColorPickerLayoutState.Mode mode = ColorPickerLayoutState.modeForTablesWidth(widths.tablesWidth());
        colorPickerCard.setMode(mode);
        int[] heights = tablesPanel.measureHeights(widths.tablesWidth());
        boolean allowAssignment = SHOW_ASSIGNMENT && assignmentCard != null;
        ColorPickerLayoutState.Input input = new ColorPickerLayoutState.Input(docked, width, height,
                statusHeight(), headerHeight(), heights[0], heights[1], heights[2], heights[3],
                allowAssignment, detailsRequested);
        return ColorPickerLayoutState.solve(input);
    }

    private void updateResponsiveLayout(boolean contentChanged) {
        if (rootPanel == null || tablesPanel == null || colorPickerCard == null || adjustingLayout) {
            return;
        }
        adjustingLayout = true;
        try {
            boolean docked = standDockHost == null || standDockHost.isDocked();
            int contentW = Math.max(1, getWidth() - decorationWidth);
            int contentH = Math.max(1, getHeight() - decorationHeight);
            ColorPickerLayoutState.Result res = measureLayout(docked, contentW, contentH);
            boolean previousFull = lastLayout != null && !lastLayout.fallback();

            colorPickerCard.setVisible(res.showColor());
            selectedColorsCard.setVisible(res.showSelected());
            paletteCard.setVisible(res.showPalette());
            if (assignmentCard != null) {
                assignmentCard.setVisible(res.showAssignment());
            }
            fallbackPanel.setVisible(res.showFallback());
            fallbackPanel.setShowDetails(res.showDetailsButton());
            fallbackPanel.applyMetrics(res.showFallback() ? res.buttons()
                    : ColorPickerLayoutState.ButtonMetrics.none());

            if (!res.showPaletteButton() && paletteWindowHost.isOpen()) {
                paletteWindowHost.setOpen(false);
            }
            if (assignmentWindowHost != null && !res.showAssignmentButton()
                    && assignmentWindowHost.isOpen()) {
                assignmentWindowHost.setOpen(false);
            }
            if (!res.detailsOpen() && colorDetailHost.isOpen()) {
                detailsRequested = false;
                colorDetailHost.setOpen(false);
            }
            fallbackPanel.setActive(FallbackButtonsPanel.Kind.PALETTE, paletteWindowHost.isOpen());
            fallbackPanel.setActive(FallbackButtonsPanel.Kind.ASSIGNMENT,
                    assignmentWindowHost != null && assignmentWindowHost.isOpen());
            fallbackPanel.setActive(FallbackButtonsPanel.Kind.DETAILS,
                    colorDetailHost.isOpen() && res.detailsOpen());

            int minW = res.minContentW() + decorationWidth;
            int minH = res.minContentH() + decorationHeight;
            applyMinimumWindowSize(minW, minH);

            int targetWinW = Math.max(getWidth(), minW);
            int targetWinH = Math.max(getHeight(), minH);
            if (contentChanged && !startupPhase) {
                boolean widthAllowsFull = res.widths().tablesWidth() >= ColorPickerLayoutState.TABLES_FULL_WIDTH;
                int targetContentH = previousFull && widthAllowsFull
                        ? res.requiredFullContentH() : res.requiredContentH();
                if (res.requiredContentH() > 0 && contentH < targetContentH) {
                    targetWinH = Math.max(targetWinH, targetContentH + decorationHeight);
                }
                if (targetWinW > getWidth() || targetWinH > getHeight()) {
                    setBounds(getX(), getY(), targetWinW, targetWinH);
                }
            }
            if (targetWinW > decorationWidth && targetWinH > decorationHeight) {
                rootPanel.setSize(targetWinW - decorationWidth, targetWinH - decorationHeight);
            }
            lastLayout = res;
            rootPanel.revalidate();
            rootPanel.repaint();
        } finally {
            adjustingLayout = false;
        }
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
            updateResponsiveLayout(false);
        }
    }

    /** Колонка таблиц: «Цвет», «Список», «Палитра», «Назначение» и плашка фолбэка последней. */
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
        fallbackPanel = new FallbackButtonsPanel(assignmentCard != null, this::toggleAssignmentWindow,
                this::togglePaletteWindow, this::toggleDetailsWindow);
        fallbackPanel.setVisible(false);
        col.add(fallbackPanel);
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
        syncCardWindows(dialogColorCard, dialogPaletteCard, dialogAssignmentCard, vm);
        statusBar.showCycle(vm.fallbackCycle(), vm.cycleLength());
        if (!startupPhase) {
            updateResponsiveLayout(true);
        } else {
            rootPanel.revalidate();
            rootPanel.repaint();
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
