package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.function.Consumer;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.model.ThemeModel;
import ru.macstudio.colorpicker.domain.port.DockStateRepository;
import ru.macstudio.colorpicker.domain.port.SpaceMouseSource;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.StatusMessage;
import ru.macstudio.colorpicker.presentation.controller.ThemeController;
import ru.macstudio.colorpicker.presentation.controller.WindowBoundsController;
import ru.macstudio.colorpicker.presentation.theme.SceneTheme;
import ru.macstudio.colorpicker.presentation.theme.ThemeRefresh;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/**
 * Тонкое главное окно: жизненный цикл JFrame, сборка корня и связывание хостов/оркестраторов
 * (границы, окна карточек, правая колонка, раскладка, визуализация, шапка, статус), подписка на
 * тему и оконные события. Раскладку и адаптивность ведёт {@link WindowLayoutOrchestrator},
 * действия делегирует контроллеру, границы сохраняет {@link WindowBoundsHost}.
 */
public final class ColorPickerFrame extends JFrame implements ColorPickerView, WindowShell {
    private final WindowsResizeGuard resizeGuard = new WindowsResizeGuard();
    private final StatusBarPanel statusBar;
    private final StandDockHost standDockHost;
    private final CardWindowsHost cardWindowsHost;
    private final ColorTablesHost tablesHost;
    private final WindowBoundsHost boundsHost;
    private final WindowLayoutOrchestrator layoutOrchestrator;
    private final ThemeController themeController;
    private JPanel rootPanel;
    private int minimumWindowWidth;
    private int minimumWindowHeight;
    private int decorationWidth;
    private int decorationHeight;
    private Consumer<ThemeModel> themeListener;

    public ColorPickerFrame(ColorPickerController controller, StandGeometry geometry, DockStateRepository dockRepository, Runnable onClosed) {
        this(controller, geometry, dockRepository, onClosed, null, null, StandControlsMetrics.defaults());
    }

    public ColorPickerFrame(ColorPickerController controller, StandGeometry geometry, DockStateRepository dockRepository,
                            Runnable onClosed, SpaceMouseSource spaceMouseSource) {
        this(controller, geometry, dockRepository, onClosed, spaceMouseSource, null, StandControlsMetrics.defaults());
    }

    public ColorPickerFrame(ColorPickerController controller, StandGeometry geometry, DockStateRepository dockRepository,
                            Runnable onClosed, SpaceMouseSource spaceMouseSource, ThemeController themeController) {
        this(controller, geometry, dockRepository, onClosed, spaceMouseSource, themeController,
                StandControlsMetrics.defaults());
    }

    public ColorPickerFrame(ColorPickerController controller, StandGeometry geometry, DockStateRepository dockRepository,
                            Runnable onClosed, SpaceMouseSource spaceMouseSource, ThemeController themeController,
                            StandControlsMetrics controlsMetrics) {
        super("Mac Studio · Color Picker — цвета 44 окон");
        this.themeController = themeController;
        StandControlsMetrics metrics =
                controlsMetrics == null ? StandControlsMetrics.defaults() : controlsMetrics;
        if (controller == null) {
            throw new IllegalArgumentException("Контроллер не задан");
        }
        boundsHost = new WindowBoundsHost(this, dockRepository);
        ColorPickerViewModel vm = controller.viewModel();

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                resizeGuard.attach(ColorPickerFrame.this);
            }

            @Override
            public void windowClosed(WindowEvent e) {
                if (themeController != null && themeListener != null) {
                    themeController.removeListener(themeListener);
                }
                boundsHost.persistScreenId();
                boundsHost.stopDebounce();
                resizeGuard.detach();
                boundsHost.saveNow();
                cardWindowsHost.dispose();
                standDockHost.dispose();
                onClosed.run();
            }

            @Override
            public void windowIconified(WindowEvent e) {
                standDockHost.setActive(false);
            }

            @Override
            public void windowDeiconified(WindowEvent e) {
                standDockHost.setActive(true);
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

        SceneTheme initialSceneTheme = themeController == null
                ? SceneTheme.defaults() : themeController.currentSceneTheme();
        standDockHost = new StandDockHost(geometry, controller, vm, dockRepository, this, spaceMouseSource,
                initialSceneTheme, metrics);
        statusBar = new StatusBarPanel();
        cardWindowsHost = new CardWindowsHost(this, controller, vm, ColorTablesHost.SHOW_ASSIGNMENT);
        tablesHost = new ColorTablesHost(controller, vm, cardWindowsHost::toggleAssignmentWindow,
                cardWindowsHost::togglePaletteWindow, cardWindowsHost::toggleDetailsWindow);
        layoutOrchestrator = new WindowLayoutOrchestrator(this, rootPanel, statusBar, standDockHost, tablesHost,
                cardWindowsHost, boundsHost, this::applyMinimumWindowSize);
        rootPanel.add(layoutOrchestrator.centerPanel(), BorderLayout.CENTER);
        rootPanel.add(statusBar, BorderLayout.SOUTH);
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
        layoutOrchestrator.setDecorations(decoW, decoH);
        layoutOrchestrator.prepareStartupLayout(boundsHost.startupUsableBounds());
        WindowBoundsController.BoundsPlan startup = boundsHost.planStartup(standDockHost.isDocked(),
                decoW, decoH, layoutOrchestrator.dockedContentWidth(), layoutOrchestrator.dockedContentHeight(),
                layoutOrchestrator.compactContentWidth(), layoutOrchestrator.compactContentHeight(),
                layoutOrchestrator::minContentHeight, layoutOrchestrator.screenFitActive());
        applyMinimumWindowSize(startup.minWindowWidth(), startup.minWindowHeight());
        setBounds(startup.bounds());

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (layoutOrchestrator.onFrameSizeChanged(getWidth(), getHeight())) {
                    boundsHost.scheduleSave(layoutOrchestrator.canScheduleBoundsSave());
                }
            }

            @Override
            public void componentMoved(ComponentEvent e) {
                boundsHost.persistScreenId();
                boundsHost.scheduleSave(layoutOrchestrator.canScheduleBoundsSave());
            }
        });
        layoutOrchestrator.finishStartup();
        if (themeController != null) {
            themeListener = model -> applyThemeAndRefresh();
            themeController.addListener(themeListener);
        }
    }

    /** Обновление темы в рантайме: UI-деревья окна и owned-окон, кэшированные цвета, иконки, 3D. */
    public void applyThemeAndRefresh() {
        SceneTheme scene = themeController == null ? SceneTheme.defaults() : themeController.currentSceneTheme();
        SwingUtilities.updateComponentTreeUI(this);
        layoutOrchestrator.refreshThemeBackgrounds();
        ThemeRefresh.apply(rootPanel);
        cardWindowsHost.applyThemeAndRefresh();
        standDockHost.applyThemeAndRefresh(scene);
        setIconImages(AppIconFactory.createWindowIcons());
        if (rootPanel != null) {
            rootPanel.revalidate();
            rootPanel.repaint();
        }
        layoutOrchestrator.updateResponsiveLayout(true);
        repaint();
    }

    private void applyMinimumWindowSize(int width, int height) {
        int w = Math.max(1, width);
        int h = Math.max(1, height);
        if (w == minimumWindowWidth && h == minimumWindowHeight) {
            return;
        }
        minimumWindowWidth = w;
        minimumWindowHeight = h;
        resizeGuard.setLogicalMinimum(w, h);
        setMinimumSize(new Dimension(w, h));
        if (rootPanel != null) {
            rootPanel.setMinimumSize(new Dimension(Math.max(1, w - decorationWidth),
                    Math.max(1, h - decorationHeight)));
        }
    }

    @Override
    public void setVisible(boolean visible) {
        super.setVisible(visible);
        if (visible && layoutOrchestrator != null) {
            layoutOrchestrator.updateResponsiveLayout(false);
        }
    }

    @Override
    public void render(ColorPickerViewModel vm) {
        if (vm == null) {
            return;
        }
        tablesHost.render(vm);
        if (standDockHost != null) {
            standDockHost.update(vm);
        }
        cardWindowsHost.sync(vm);
        statusBar.showCycle(vm.fallbackCycle(), vm.cycleLength());
        layoutOrchestrator.onContentRendered();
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
