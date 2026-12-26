package ru.macstudio.colorpicker.presentation.view;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GraphicsEnvironment;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.awt.image.DirectColorModel;
import java.awt.image.Raster;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.presentation.controller.ColorPickerViewModel;
import ru.macstudio.colorpicker.presentation.controller.StandCommand;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState.ClickTarget;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState.Kind;
import ru.macstudio.colorpicker.presentation.controller.StandRotationState;
import ru.macstudio.colorpicker.presentation.render.StandEngineListener;
import ru.macstudio.colorpicker.presentation.render.StandRenderEngine;
import ru.macstudio.colorpicker.presentation.theme.UiTheme;

/**
 * Панель визуализации: показывает кадры движка, ловит мышь, сообщает состояние вращения слушателям.
 * Потокобезопасность: колбэки движка приходят в потоке GL и переключаются на EDT; команды движку — через send().
 */
public final class StandRenderPanel extends JPanel {
    private static final DirectColorModel MODEL =
            new DirectColorModel(32, 0x00FF0000, 0x0000FF00, 0x000000FF, 0xFF000000);
    private static final int[] MASKS = {0x00FF0000, 0x0000FF00, 0x000000FF, 0xFF000000};
    private static final String HINT = "Клик по окну/знаку — выбрать его цвет · мышь вращает только в остановке";

    private final Consumer<ClickTarget> onPick;
    private final StandRenderEngine engine;
    private final List<Consumer<StandRotationState>> stateListeners = new ArrayList<>();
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

    private boolean pressed;
    private boolean dragged;
    private int pressX;
    private int pressY;
    private int lastX;
    private int lastY;
    private long pressTime;

    public StandRenderPanel(StandGeometry geometry, String unavailableReason, Consumer<ClickTarget> onPick) {
        this.onPick = onPick;
        setOpaque(false);
        setPreferredSize(new Dimension(320, 240));
        setMinimumSize(new Dimension(160, 120));
        if (geometry == null) {
            engine = null;
            message = unavailableReason == null ? "Визуализация недоступна" : unavailableReason;
        } else if (GraphicsEnvironment.isHeadless()) {
            engine = null;
            message = "Визуализация недоступна без экрана";
        } else {
            engine = new StandRenderEngine(geometry, new EdtListener());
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
                if (e.getButton() == MouseEvent.BUTTON1 && engine != null) {
                    pressed = true;
                    dragged = false;
                    pressX = e.getX();
                    pressY = e.getY();
                    lastX = pressX;
                    lastY = pressY;
                    pressTime = System.currentTimeMillis();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.getButton() != MouseEvent.BUTTON1 || !pressed) {
                    return;
                }
                pressed = false;
                if (engine != null && !dragged
                        && StandRenderViewState.isClick(e.getX() - pressX, e.getY() - pressY,
                        System.currentTimeMillis() - pressTime)) {
                    engine.send(new StandCommand.Pick(bufferX(e.getX()), bufferY(e.getY())));
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (engine != null && e.getClickCount() == 2 && !rotationState.rotating()) {
                    engine.send(new StandCommand.ResetView());
                }
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                if (!pressed || engine == null || rotationState.rotating()) {
                    return;
                }
                int dx = e.getX() - lastX;
                int dy = e.getY() - lastY;
                if (!dragged && Math.abs(e.getX() - pressX) <= 4 && Math.abs(e.getY() - pressY) <= 4) {
                    return;
                }
                dragged = true;
                engine.send(new StandCommand.Orbit(dx * 0.5f, dy * 0.3f));
                lastX = e.getX();
                lastY = e.getY();
            }
        });
    }

    /** Новое состояние приложения: обновляет палитру цветов рендера. */
    public void update(ColorPickerViewModel vm) {
        viewModel = vm;
        if (engine != null && vm != null) {
            engine.send(new StandCommand.SetPalette(StandRenderViewState.palette(vm)));
        }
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

    public StandRenderEngine engine() {
        return engine;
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
            engine.start();
            requestResize();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        BufferedImage current = image;
        if (current == null) {
            g.setColor(UiTheme.TEXT_MUTED);
            g.setFont(UiTheme.font(Font.PLAIN, 13));
            g.drawString(message == null ? "" : message, 12, Math.max(16, getHeight() / 2));
            return;
        }
        g.drawImage(current, 0, 0, getWidth(), getHeight(), null);
        g.setFont(UiTheme.font(Font.PLAIN, 11));
        g.setColor(UiTheme.TEXT_SOFT);
        g.drawString(HINT, Math.max(6, getWidth() - g.getFontMetrics().stringWidth(HINT) - 10), 16);
    }

    private void requestResize() {
        if (engine != null && getWidth() > 0 && getHeight() > 0) {
            engine.send(new StandCommand.Resize(getWidth(), getHeight()));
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
        ClickTarget target = StandRenderViewState.clickTarget(id, viewModel);
        if (target.kind() != Kind.NONE && onPick != null) {
            onPick.accept(target);
        }
    }

    private void fail(String text) {
        message = text;
        image = null;
        repaint();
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
