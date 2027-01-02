package ru.macstudio.colorpicker.presentation.view;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.awt.image.DirectColorModel;
import java.awt.image.Raster;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerLayoutState;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.StandCamera;
import ru.macstudio.colorpicker.presentation.controller.StandCommand;
import ru.macstudio.colorpicker.presentation.controller.StandControlsLayoutState;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState.Pick;
import ru.macstudio.colorpicker.presentation.controller.StandRotationState;
import ru.macstudio.colorpicker.presentation.render.StandEngineListener;
import ru.macstudio.colorpicker.presentation.render.StandRenderEngine;
import ru.macstudio.colorpicker.presentation.render.StandSceneRenderer;
import ru.macstudio.colorpicker.presentation.view.component.Compressible;
import ru.macstudio.colorpicker.presentation.theme.SceneTheme;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/**
 * Панель визуализации: показывает кадры движка, ловит мышь, сообщает состояние вращения слушателям.
 * Потокобезопасность: колбэки движка приходят в потоке GL и переключаются на EDT; команды движку — через send().
 */
public final class StandRenderPanel extends JPanel implements Compressible {
    public static final int MIN_WIDTH = ColorPickerLayoutState.VIEW_MIN_WIDTH;
    public static final int MIN_HEIGHT = ColorPickerLayoutState.VIEW_MIN_HEIGHT;
    private static final DirectColorModel MODEL =
            new DirectColorModel(32, 0x00FF0000, 0x0000FF00, 0x000000FF, 0xFF000000);
    private static final int[] MASKS = {0x00FF0000, 0x0000FF00, 0x000000FF, 0xFF000000};
    private static final String HINT =
            "Клик по окну/знаку — выбрать цвет · мышь в остановке: вращение, Shift — панорама, колесо — зум";
    private static final String SPACE_MOUSE_HINT = " · SpaceMouse: 6 осей";
    private boolean spaceMouseHint;
    private BooleanSupplier spaceMouseWheelFilter;

    private final Consumer<Pick> onPick;
    private final StandRenderEngine engine;
    private final List<Consumer<StandRotationState>> stateListeners = new ArrayList<>();
    private final List<Consumer<StandCommand>> commandListeners = new ArrayList<>();
    private StandControlsBar controls;
    private boolean started;

    private int[] bufferA = new int[0];
    private int[] bufferB = new int[0];
    private boolean flip;
    private volatile BufferedImage image;
    private volatile int frameWidth;
    private volatile int frameHeight;
    private volatile String message;
    private volatile StandRotationState rotationState = new StandRotationState(true, true, 0f, 15f);
    private volatile ColorPickerViewModel viewModel;
    private SceneTheme sceneTheme;
    private final float[] boundsMin;
    private final float[] boundsMax;
    private float unscaledAspectCache = -1f;
    private int thresholdWidth = -1;
    private int thresholdHeight;
    private boolean modelScalingDegraded;

    private boolean pressed;
    private boolean dragged;
    private boolean dragStopped;
    private int pressX;
    private int pressY;
    private int lastX;
    private int lastY;
    private long pressTime;

    public StandRenderPanel(StandGeometry geometry, String unavailableReason, Consumer<Pick> onPick) {
        this(geometry, unavailableReason, onPick, SceneTheme.defaults());
    }

    public StandRenderPanel(StandGeometry geometry, String unavailableReason, Consumer<Pick> onPick,
                            SceneTheme sceneTheme) {
        this.onPick = onPick;
        this.sceneTheme = sceneTheme == null ? SceneTheme.defaults() : sceneTheme;
        boundsMin = geometry == null ? null : geometry.boundsMin;
        boundsMax = geometry == null ? null : geometry.boundsMax;
        setOpaque(false);
        setFocusable(true);
        setPreferredSize(new Dimension(480, 420));
        setMinimumSize(new Dimension(MIN_WIDTH, MIN_HEIGHT));
        ToolTipManager.sharedInstance().registerComponent(this);
        if (geometry == null) {
            engine = null;
            message = unavailableReason == null ? "Визуализация недоступна" : unavailableReason;
        } else if (GraphicsEnvironment.isHeadless()) {
            engine = null;
            message = "Визуализация недоступна без экрана";
        } else {
            engine = new StandRenderEngine(geometry, new EdtListener(), this.sceneTheme, true);
            message = "Загрузка визуализации…";
        }
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                requestResize();
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (controls != null && controls.mousePressed(e)) {
                    return;
                }
                if (e.getButton() == MouseEvent.BUTTON1 && engine != null) {
                    pressed = true;
                    dragged = false;
                    dragStopped = false;
                    pressX = e.getX();
                    pressY = e.getY();
                    lastX = pressX;
                    lastY = pressY;
                    pressTime = System.currentTimeMillis();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (controls != null && controls.mouseReleased(e)) {
                    return;
                }
                if (e.getButton() != MouseEvent.BUTTON1 || !pressed) {
                    return;
                }
                pressed = false;
                boolean click = engine != null && !dragged
                        && StandRenderViewState.isClick(e.getX() - pressX, e.getY() - pressY,
                        System.currentTimeMillis() - pressTime);
                if (click) {
                    engine.send(new StandCommand.Pick(bufferX(e.getX()), bufferY(e.getY())));
                    if (e.getClickCount() == 2 && !rotationState.rotating()) {
                        engine.send(new StandCommand.ResetView());
                    }
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (controls != null) {
                    controls.mouseExited(e);
                }
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                if (controls != null && controls.pressActive()) {
                    controls.mouseDragged(e);
                    return;
                }
                if (!pressed || engine == null) {
                    return;
                }
                int dx = e.getX() - lastX;
                int dy = e.getY() - lastY;
                if (!dragged && Math.abs(e.getX() - pressX) <= 4 && Math.abs(e.getY() - pressY) <= 4) {
                    return;
                }
                dragged = true;
                if (StandRenderViewState.grabStopsRotation(rotationState, dragStopped)) {
                    dragStopped = true;
                    engine.send(new StandCommand.Stop());
                }
                if (e.isShiftDown()) {
                    engine.send(new StandCommand.Manipulate(0f, 0f, 0f, -dx, dy, 0f));
                } else {
                    engine.send(StandRenderViewState.dragOrbit(dx, dy));
                }
                lastX = e.getX();
                lastY = e.getY();
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                if (controls != null) {
                    controls.mouseMoved(e);
                }
            }
        });
        addMouseWheelListener(new MouseAdapter() {
            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                if (spaceMouseWheelFilter != null && spaceMouseWheelFilter.getAsBoolean()) {
                    return;
                }
                if (engine != null && !rotationState.rotating()) {
                    engine.send(StandRenderViewState.wheelZoom(e.getPreciseWheelRotation()));
                }
            }
        });
    }

    /** Новое состояние приложения: обновляет палитру цветов рендера (через send, видно слушателям). */
    public void update(ColorPickerViewModel vm) {
        viewModel = vm;
        if (vm != null) {
            send(new StandCommand.SetPalette(StandRenderViewState.palette(vm)));
        }
    }

    /** Команда движку и слушателям панели; слушатели получают её независимо от наличия движка. */
    public void send(StandCommand command) {
        if (command == null) {
            return;
        }
        for (Consumer<StandCommand> listener : commandListeners) {
            listener.accept(command);
        }
        if (engine != null) {
            engine.send(command);
        }
    }

    /** Подписка на исходящие команды панели (для проверок наблюдаемого результата без движка). */
    public void addCommandListener(Consumer<StandCommand> listener) {
        if (listener != null) {
            commandListeners.add(listener);
        }
    }

    /** Владелец ввода GL-панели кнопок (устанавливается конструктором StandControlsBar). */
    void installControls(StandControlsBar bar) {
        controls = bar;
    }

    /** false — панель не видна: кадры не рисуются. */
    public void setActive(boolean value) {
        if (engine != null) {
            engine.send(new StandCommand.SetActive(value));
            if (value) {
                requestResize();
            }
        }
    }

    /** Подписка на состояние вращения; текущее состояние придёт сразу. Вызывать только в EDT. */
    public void addStateListener(Consumer<StandRotationState> listener) {
        stateListeners.add(listener);
        listener.accept(rotationState);
    }

    public StandRotationState rotationState() {
        return rotationState;
    }

    /** Смена темы: движок получает SetTheme и стиль GL-панели из токенов UiTheme, кадр перерисовывается. */
    public void applyTheme(SceneTheme theme) {
        sceneTheme = theme == null ? SceneTheme.defaults() : theme;
        send(new StandCommand.SetTheme(sceneTheme));
        send(StandCommand.SetUiStyle.fromUiTheme());
        repaint();
    }

    public StandRenderEngine engine() {
        return engine;
    }

    /** Фильтр ложных колесных событий драйвера 3DxWare при вращении SpaceMouse вокруг X. */
    public void setSpaceMouseWheelFilter(BooleanSupplier filter) {
        spaceMouseWheelFilter = filter;
    }

    /** Показывает в подсказке найденный SpaceMouse при непустом источнике. */
    public void setSpaceMouseHint(boolean available) {
        if (spaceMouseHint == available) {
            return;
        }
        spaceMouseHint = available;
        repaint();
    }

    /** Высота начала масштабирования модели при заданной ширине кадра (px), кэш по ширине. */
    public int unscaledHeightForWidth(int width) {
        if (width <= 0) {
            return 0;
        }
        if (boundsMin != null && boundsMax != null) {
            if (unscaledAspectCache < 0f) {
                unscaledAspectCache = StandCamera.fillUnscaledAspect(boundsMin, boundsMax, StandSceneRenderer.FOV_DEG);
            }
            if (width != thresholdWidth) {
                thresholdWidth = width;
                thresholdHeight = (int) Math.ceil(width / unscaledAspectCache);
            }
            return thresholdHeight;
        }
        return (int) Math.ceil(width * (double) MIN_HEIGHT / MIN_WIDTH);
    }

    /** Нормированный масштаб модели кадра по той же формуле, что применяет рендер. */
    public float fillScale() {
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            return 0f;
        }
        int threshold = unscaledHeightForWidth(width);
        return threshold <= 0 ? 0f : Math.min(1f, height / (float) threshold);
    }

    @Override
    public int freeReserve(Axis axis) {
        if (axis != Axis.VERTICAL || getWidth() <= 0) {
            return 0;
        }
        return Math.max(0, getHeight() - unscaledHeightForWidth(getWidth()));
    }

    @Override
    public int nextStepRelease(Axis axis) {
        if (axis != Axis.VERTICAL || modelScalingDegraded || getWidth() <= 0) {
            return 0;
        }
        return Math.max(0, unscaledHeightForWidth(getWidth()) - MIN_HEIGHT);
    }

    @Override
    public int applyNextStep(Axis axis) {
        if (axis != Axis.VERTICAL || modelScalingDegraded) {
            return 0;
        }
        int released = nextStepRelease(axis);
        modelScalingDegraded = true;
        return released;
    }

    @Override
    public int restoreStep(Axis axis) {
        if (axis != Axis.VERTICAL || !modelScalingDegraded) {
            return 0;
        }
        modelScalingDegraded = false;
        return getWidth() <= 0 ? 0 : Math.max(0, unscaledHeightForWidth(getWidth()) - MIN_HEIGHT);
    }

    @Override
    public boolean isDegraded(Axis axis) {
        return axis == Axis.VERTICAL && modelScalingDegraded;
    }

    @Override
    public int degradedLevel(Axis axis) {
        return isDegraded(axis) ? 1 : 0;
    }

    @Override
    public int unstretchedExtent(Axis axis, int crossExtent) {
        return axis == Axis.VERTICAL ? unscaledHeightForWidth(crossExtent) : 0;
    }

    /** Останавливает движок — только при закрытии приложения. */
    public void dispose() {
        if (engine != null) {
            engine.close();
        }
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (engine != null && !started) {
            started = true;
            // Стартовые команды ставятся в очередь до запуска потока GL: первый кадр уже с панелью и темой.
            send(StandCommand.SetUiStyle.fromUiTheme());
            requestResize();
            send(new StandCommand.SetUiDocked(controls == null || controls.isDocked()));
            engine.start();
        }
    }

    /** Тултип GL-кнопки под курсором (null вне кнопок). */
    @Override
    public String getToolTipText(MouseEvent e) {
        return controls == null || e == null ? null : controls.toolTipAt(e.getX(), e.getY());
    }

    /** Доступность панели: 4 кнопки GL-панели как дети PUSH_BUTTON. */
    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleStandView();
        }
        return accessibleContext;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        BufferedImage current = image;
        if (current == null) {
            g.setColor(UiTheme.textMuted());
            g.setFont(UiTheme.font(Font.PLAIN, 13));
            g.drawString(message == null ? "" : message, 12, Math.max(16, getHeight() / 2));
            return;
        }
        Graphics2D g2 = (Graphics2D) g;
        RenderingHints hints = g2.getRenderingHints();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g2.drawImage(current, 0, 0, getWidth(), getHeight(), null);
        if (hints != null) {
            g2.setRenderingHints(hints);
        }
        g.setFont(UiTheme.font(Font.PLAIN, 11));
        g.setColor(UiTheme.textSoft());
        String hint = spaceMouseHint ? HINT + SPACE_MOUSE_HINT : HINT;
        g.drawString(hint, Math.max(6, getWidth() - g.getFontMetrics().stringWidth(hint) - 10), 16);
        float frameMs = engine == null ? 0f : engine.frameTimeMs();
        String hud = frameMs <= 0.1f ? "кадр — мс"
                : String.format(Locale.ROOT, "кадр %.1f мс", frameMs);
        g.drawString(hud, 10, getHeight() - 10);
    }

    /** Буфер кадра строится в физических пикселях экрана (HiDPI): логический размер × масштаб устройства. */
    private void requestResize() {
        if (engine != null && getWidth() > 0 && getHeight() > 0) {
            double sx = 1.0;
            double sy = 1.0;
            GraphicsConfiguration gc = getGraphicsConfiguration();
            if (gc != null) {
                AffineTransform transform = gc.getDefaultTransform();
                if (transform != null) {
                    sx = transform.getScaleX();
                    sy = transform.getScaleY();
                }
            }
            int[] physical = StandRenderViewState.physicalSize(getWidth(), getHeight(), sx, sy);
            engine.send(new StandCommand.Resize(physical[0], physical[1]));
        }
        if (controls != null && getWidth() > 0 && getHeight() > 0) {
            controls.viewResized(getWidth(), getHeight());
        }
    }

    private int bufferX(int x) {
        return clamp((int) Math.floor(x * (double) frameWidth / Math.max(1, getWidth())), frameWidth);
    }

    private int bufferY(int y) {
        return clamp((int) Math.floor(y * (double) frameHeight / Math.max(1, getHeight())), frameHeight);
    }

    private static int clamp(int value, int size) {
        return Math.max(0, Math.min(Math.max(0, size - 1), value));
    }

    /** EDT: копируем кадр в свой буфер и оборачиваем его в новое изображение без копирования пикселей. */
    private void showFrame(int[] argb, int width, int height) {
        int count = width * height;
        if (count != bufferA.length) {
            bufferA = new int[count];
            bufferB = new int[count];
        }
        int[] mine = flip ? bufferA : bufferB;
        flip = !flip;
        System.arraycopy(argb, 0, mine, 0, Math.min(count, argb.length));
        image = new BufferedImage(MODEL, Raster.createPackedRaster(new DataBufferInt(mine, count), width, height,
                width, MASKS, null), false, null);
        frameWidth = width;
        frameHeight = height;
        message = null;
        repaint();
    }

    private void applyState(StandRotationState state) {
        rotationState = state;
        for (Consumer<StandRotationState> listener : stateListeners) {
            listener.accept(state);
        }
    }

    private void deliverPick(int id) {
        if (onPick != null) {
            onPick.accept(new Pick(id, StandRenderViewState.clickTarget(id, viewModel)));
        }
    }

    private void fail(String text) {
        message = text;
        image = null;
        repaint();
    }

    /** Доступный контекст панели: 4 ребёнка GL-панели кнопок. */
    protected final class AccessibleStandView extends AccessibleJPanel {
        @Override
        public int getAccessibleChildrenCount() {
            return controls == null ? 0 : StandControlsLayoutState.BUTTON_COUNT;
        }

        @Override
        public Accessible getAccessibleChild(int i) {
            if (controls == null || i < 0 || i >= StandControlsLayoutState.BUTTON_COUNT) {
                return null;
            }
            return controls.accessibleChild(i);
        }
    }

    private final class EdtListener implements StandEngineListener {
        @Override
        public void onFrame(int[] argb, int width, int height, int[] idBuffer) {
            SwingUtilities.invokeLater(() -> showFrame(argb, width, height));
        }

        @Override
        public void onState(StandRotationState state) {
            SwingUtilities.invokeLater(() -> applyState(state));
        }

        @Override
        public void onPick(int id, int x, int y) {
            SwingUtilities.invokeLater(() -> deliverPick(id));
        }

        @Override
        public void onError(String text) {
            SwingUtilities.invokeLater(() -> fail(text));
        }
    }
}
