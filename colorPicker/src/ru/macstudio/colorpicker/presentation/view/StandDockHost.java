package ru.macstudio.colorpicker.presentation.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Insets;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.function.Consumer;

import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.OverlayLayout;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import ru.macstudio.colorpicker.domain.model.DockState;
import ru.macstudio.colorpicker.domain.model.SpaceMouseSample;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.port.DockStateRepository;
import ru.macstudio.colorpicker.domain.port.SpaceMouseSource;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerController;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.SpaceMouseMapper;
import ru.macstudio.colorpicker.presentation.controller.StandCommand;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState.ClickTarget;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState.Kind;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState.Pick;
import ru.macstudio.colorpicker.presentation.render.StandRenderEngine;
import ru.macstudio.colorpicker.presentation.theme.SceneTheme;
import ru.macstudio.colorpicker.presentation.theme.ThemeRefresh;

/**
 * Панель визуализации в левой половине главного окна: рендер с кнопками либо (когда панель отстыкована)
 * пустой хост — главное окно само сжимается до таблиц цветов, а рендер живёт в отдельном окне.
 * Клик по вырезу превращает в выделение цвета через контроллер.
 */
public final class StandDockHost extends JPanel {
    private final ColorPickerController controller;
    private final StandRenderPanel panel;
    private final StandControlsBar controls;
    private final JPanel view = new JPanel();
    private final JDialog window;
    private final DockStateRepository repository;
    private final Frame owner;
    private final SpaceMouseSource spaceMouseSource;
    private final SpaceMouseMapper spaceMouseMapper = new SpaceMouseMapper();
    private boolean docked = true;
    private Runnable onDockChanged;
    private Consumer<Integer> onPickId;
    private static final int WINDOW_MIN_WATCHDOG_MS = 100;
    private Timer spaceMouseTimer;
    private Timer windowSizeTimer;
    private long lastSpaceMousePollNanos;
    private int lastSpaceMouseButtons;
    private boolean spaceMouseHintAvailable;

    private final SceneTheme initialSceneTheme;

    public StandDockHost(StandGeometry geometry, ColorPickerController controller, ColorPickerViewModel vm,
                         DockStateRepository repository, Frame owner) {
        this(geometry, controller, vm, repository, owner, null, SceneTheme.defaults());
    }

    public StandDockHost(StandGeometry geometry, ColorPickerController controller, ColorPickerViewModel vm,
                         DockStateRepository repository, Frame owner, SpaceMouseSource spaceMouseSource) {
        this(geometry, controller, vm, repository, owner, spaceMouseSource, SceneTheme.defaults());
    }

    public StandDockHost(StandGeometry geometry, ColorPickerController controller, ColorPickerViewModel vm,
                         DockStateRepository repository, Frame owner, SpaceMouseSource spaceMouseSource,
                         SceneTheme sceneTheme) {
        super(new BorderLayout());
        this.initialSceneTheme = sceneTheme == null ? SceneTheme.defaults() : sceneTheme;
        this.controller = controller;
        this.repository = repository;
        this.owner = owner;
        this.spaceMouseSource = spaceMouseSource;
        setOpaque(false);
        String reason = geometry == null ? "Модель подставки не найдена (assets/stand.bin)" : null;
        panel = new StandRenderPanel(geometry, reason, this::deliverPick, initialSceneTheme);
        if (spaceMouseSource != null) {
            panel.setSpaceMouseWheelFilter(spaceMouseSource::consumeDriverWheelEvent);
        }
        panel.update(vm);
        if (panel.engine() == null) {
            controls = null;
            window = null;
            add(panel, BorderLayout.CENTER);
            return;
        }
        controls = new StandControlsBar(panel, this::toggleDock);
        view.setLayout(new OverlayLayout(view));
        view.setOpaque(false);
        panel.setAlignmentX(0.5f);
        panel.setAlignmentY(1.0f);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        controls.setAlignmentX(0.5f);
        controls.setAlignmentY(1.0f);
        controls.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        view.add(controls);
        view.add(panel);
        add(view, BorderLayout.CENTER);
        window = new JDialog(owner, "Mac Studio · Визуализация", false);
        window.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        window.setMinimumSize(new Dimension(StandRenderPanel.MIN_WIDTH, StandRenderPanel.MIN_HEIGHT));
        windowSizeTimer = new Timer(WINDOW_MIN_WATCHDOG_MS, e -> enforceWindowMinimumSize());
        windowSizeTimer.setRepeats(true);
        windowSizeTimer.setCoalesce(true);
        window.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (windowSizeTimer != null && !windowSizeTimer.isRunning()) {
                    windowSizeTimer.start();
                }
            }
        });
        window.setIconImages(AppIconFactory.createWindowIcons());
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                dock();
            }
        });
        restore();
        windowSizeTimer.start();
        if (spaceMouseSource != null) {
            spaceMouseSource.start();
            lastSpaceMousePollNanos = System.nanoTime();
            spaceMouseTimer = new Timer(16, event -> pollSpaceMouse());
            spaceMouseTimer.setCoalesce(true);
            spaceMouseTimer.start();
        }
    }

    /** Явное применение темы к 3D-панели (и панели кнопок) после смены темы приложения. */
    public void applyTheme(SceneTheme theme) {
        panel.applyTheme(theme);
        if (controls != null) {
            controls.applyTheme();
        }
        repaint();
    }

    /** Явное обновление темы 3D и отсоединённого окна визуализации (UI-дерево и иконка). */
    public void applyThemeAndRefresh(SceneTheme theme) {
        applyTheme(theme);
        if (window != null) {
            SwingUtilities.updateComponentTreeUI(window);
            ThemeRefresh.apply(window.getContentPane());
            window.setIconImages(AppIconFactory.createWindowIcons());
            window.revalidate();
            window.repaint();
        }
        revalidate();
        repaint();
    }

    /** Уведомление главного окна о смене пристыковки (после того как состояние и содержимое обновлены). */
    public void setOnDockChanged(Runnable listener) {
        this.onDockChanged = listener;
    }

    /** Подписка на исходный id клика по 3D (окно 2..45, знак 46..49, корпус 1, фон 0 и т. п.). */
    public void setOnPickId(Consumer<Integer> listener) {
        this.onPickId = listener;
    }

    /** Клик по 3D: сначала выбор цвета как раньше (для NONE — ничего), затем сообщение исходного id. */
    public void deliverPick(Pick pick) {
        select(controller, pick.target());
        if (onPickId != null) {
            onPickId.accept(pick.id());
        }
    }

    public boolean isDocked() {
        return docked;
    }

    public void toggleDock() {
        if (docked) {
            undock();
        } else {
            dock();
        }
    }

    /** false — панель не видна (свёрнуто окно): кадры не рисуются. */
    public void setActive(boolean value) {
        if (window != null && !docked) {
            panel.setActive(window.isVisible());
        } else {
            panel.setActive(value);
        }
    }

    public void update(ColorPickerViewModel vm) {
        panel.update(vm);
    }

    /** Только при закрытии приложения. */
    public void dispose() {
        if (spaceMouseTimer != null) {
            spaceMouseTimer.stop();
            spaceMouseTimer = null;
        }
        if (windowSizeTimer != null) {
            windowSizeTimer.stop();
            windowSizeTimer = null;
        }
        if (spaceMouseSource != null) {
            spaceMouseSource.stop();
        }
        persist();
        if (window != null) {
            window.setVisible(false);
            window.dispose();
        }
        panel.dispose();
    }

    /** Внешний размер окна по минимальному размеру панели с учётом декораций. */
    public static Dimension minimumWindowSize(Insets insets, int panelWidth, int panelHeight) {
        Insets in = insets == null ? new Insets(0, 0, 0, 0) : insets;
        return minimumWindowSize(in.left + in.right, in.top + in.bottom, panelWidth, panelHeight);
    }

    /** Внешний размер окна по толщине декораций (рамка/заголовок) и минимальному размеру панели. */
    public static Dimension minimumWindowSize(int decorationWidth, int decorationHeight,
                                               int panelWidth, int panelHeight) {
        return new Dimension(Math.max(1, Math.max(0, decorationWidth) + Math.max(1, panelWidth)),
                Math.max(1, Math.max(0, decorationHeight) + Math.max(1, panelHeight)));
    }

    /** Повторяющийся сторож минимума отдельного окна: панель визуализации не меньше 490×466. */
    private void enforceWindowMinimumSize() {
        if (window == null || !window.isShowing()) {
            return;
        }
        int contentW = window.getContentPane().getWidth();
        int contentH = window.getContentPane().getHeight();
        int decoW;
        int decoH;
        if (contentW > 0 && contentH > 0) {
            decoW = Math.max(0, window.getWidth() - contentW);
            decoH = Math.max(0, window.getHeight() - contentH);
        } else {
            Insets insets = window.getInsets();
            decoW = insets.left + insets.right;
            decoH = insets.top + insets.bottom;
        }
        Dimension minimum = minimumWindowSize(decoW, decoH, StandRenderPanel.MIN_WIDTH,
                StandRenderPanel.MIN_HEIGHT);
        if (window.getMinimumSize().width != minimum.width || window.getMinimumSize().height != minimum.height) {
            window.setMinimumSize(minimum);
        }
        int width = Math.max(window.getWidth(), minimum.width);
        int height = Math.max(window.getHeight(), minimum.height);
        if (width != window.getWidth() || height != window.getHeight()) {
            window.setBounds(window.getX(), window.getY(), width, height);
        }
    }

    /** Таймер EDT 60 Гц: SpaceMouse действует только когда окно визуализации в фокусе. */
    private void pollSpaceMouse() {
        if (spaceMouseSource == null) {
            return;
        }
        long now = System.nanoTime();
        float dt = lastSpaceMousePollNanos == 0L ? 1f / 60f
                : Math.max(0f, Math.min(0.05f, (now - lastSpaceMousePollNanos) / 1_000_000_000f));
        lastSpaceMousePollNanos = now;
        boolean available = spaceMouseSource.available();
        if (available != spaceMouseHintAvailable) {
            spaceMouseHintAvailable = available;
            panel.setSpaceMouseHint(available);
        }
        SpaceMouseSample sample = spaceMouseSource.latest();
        boolean focused = docked ? owner != null && owner.isActive()
                : window != null && window.isActive();
        if (!focused) {
            spaceMouseMapper.reset();
            lastSpaceMouseButtons = sample == null ? 0 : sample.buttons();
            return;
        }
        StandRenderEngine engine = panel.engine();
        if (engine == null) {
            return;
        }
        int buttons = sample == null ? 0 : sample.buttons();
        int pressed = buttons & ~lastSpaceMouseButtons & 0x03;
        lastSpaceMouseButtons = buttons;
        if ((pressed & 0x01) != 0) {
            if (panel.rotationState().rotating()) {
                engine.send(new StandCommand.Stop());
            } else {
                engine.send(new StandCommand.Resume());
            }
        }
        if ((pressed & 0x02) != 0) {
            engine.send(new StandCommand.ResetView());
        }
        StandCommand.Manipulate manipulate = spaceMouseMapper.step(sample, now, dt);
        if (StandRenderEngine.hasMotion(manipulate)) {
            engine.send(manipulate);
        }
    }

    private void undock() {
        if (!docked || window == null) {
            return;
        }
        DockState saved = repository.load().orElse(null);
        remove(view);
        window.add(view, BorderLayout.CENTER);
        view.setVisible(true);
        window.setSize(saved == null ? 960 : Math.max(StandRenderPanel.MIN_WIDTH, saved.width()),
                saved == null ? 640 : Math.max(StandRenderPanel.MIN_HEIGHT, saved.height()));
        Rectangle screen = screenBoundsOf(owner);
        Point center = centerOnScreen(screen, window.getSize());
        window.setLocation(center.x, center.y);
        window.setVisible(true);
        docked = false;
        controls.setDocked(false);
        panel.setActive(true);
        notifyDockChanged();
        revalidate();
        repaint();
    }

    private void dock() {
        if (docked || window == null) {
            return;
        }
        window.setVisible(false);
        window.remove(view);
        docked = true;
        add(view, BorderLayout.CENTER);
        controls.setDocked(true);
        panel.setActive(true);
        persist();
        notifyDockChanged();
        revalidate();
        repaint();
    }

    private void notifyDockChanged() {
        if (onDockChanged != null) {
            onDockChanged.run();
        }
    }

    private void restore() {
        DockState saved = repository.load().orElse(null);
        if (saved != null && !saved.docked()) {
            undock();
            GraphicsDevice[] devices = GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices();
            Rectangle[] screens = new Rectangle[devices.length];
            for (int i = 0; i < devices.length; i++) {
                screens[i] = devices[i].getDefaultConfiguration().getBounds();
            }
            if (visibleOnScreens(saved.x(), saved.y(), screens)) {
                window.setLocation(saved.x(), saved.y());
            }
        }
    }

    /** Центр окна размера size в границах экрана screen; окно больше экрана прижимается к его левому верхнему углу. */
    public static Point centerOnScreen(Rectangle screen, Dimension size) {
        int x = screen.x + Math.max(0, (screen.width - size.width) / 2);
        int y = screen.y + Math.max(0, (screen.height - size.height) / 2);
        return new Point(x, y);
    }

    private static Rectangle screenBoundsOf(Frame owner) {
        if (owner != null && owner.getGraphicsConfiguration() != null) {
            return owner.getGraphicsConfiguration().getBounds();
        }
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice()
                .getDefaultConfiguration().getBounds();
    }

    /** Видна ли точка (левый верхний угол окна) хотя бы на одном экране — иначе окно осталось бы за экраном. */
    public static boolean visibleOnScreens(int x, int y, Rectangle[] screens) {
        for (Rectangle screen : screens) {
            if (screen.contains(x, y)) {
                return true;
            }
        }
        return false;
    }

    private void persist() {
        if (window != null) {
            repository.save(new DockState(docked, window.getX(), window.getY(), window.getWidth(),
                    window.getHeight()));
        }
    }

    private static void select(ColorPickerController controller, ClickTarget target) {
        if (target.kind() == Kind.MAIN) {
            controller.onMainSwatchClicked(target.role());
        } else if (target.kind() == Kind.SMALL) {
            controller.onSelectedSwatchClicked(target.colorIndex());
        }
    }
}
