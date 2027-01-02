package ru.macstudio.colorpicker.presentation.render;

import java.awt.EventQueue;
import java.util.Locale;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

import org.lwjgl.opengl.GL11;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.sun.jna.Function;

import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.presentation.controller.StandCommand;
import ru.macstudio.colorpicker.presentation.controller.StandControlsLayoutState;
import ru.macstudio.colorpicker.presentation.controller.StandOrbitPose;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StandRotationState;
import ru.macstudio.colorpicker.presentation.controller.StandUiControlsState;
import ru.macstudio.colorpicker.presentation.theme.SceneTheme;

/**
 * Движок визуализации. Потокобезопасны только send(), close(), start() и frameTimeMs();
 * всё остальное выполняется в потоке GL. LibGDX создаёт скрытое окно 16×16 только ради GL-контекста.
 */
public final class StandRenderEngine {
    private static final float AUTO_SPEED_DEG = 9f;
    private static final float STEP_DEG = 5f;
    private static final Runnable WAKE = () -> {
    };

    private final StandGeometry geometry;
    private final StandEngineListener listener;
    private final Queue<StandCommand> commands = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean glReady = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private volatile Thread thread;
    private volatile float frameTimeMs;

    private StandSceneRenderer renderer;
    private boolean rotating = true;
    private boolean clockwise = true;
    private StandOrbitPose pose = StandOrbitPose.canonical();
    private boolean active = true;
    private boolean dirty = true;
    private int viewWidth;
    private int viewHeight;
    private int targetSamples = -1;
    private volatile boolean bloomEnabled = true;
    private int[] palette = new int[StandGeometry.ID_COUNT];
    private int[] frameA = new int[0];
    private int[] frameB = new int[0];
    private boolean flip;
    private volatile long macAwtDelegate;
    private SceneTheme theme;
    private final boolean fixedViewScale;
    private StandControlsLayoutState.Layout uiLayout;
    private int uiHover = -1;
    private int uiPressed = -1;
    private int uiFocus = -1;
    private boolean uiDocked = true;
    private int uiTintArgb;
    private int uiAccentArgb;
    private int uiBorderArgb;
    private int uiIconArgb;
    private int uiShadowArgb;

    public StandRenderEngine(StandGeometry geometry, StandEngineListener listener) {
        this(geometry, listener, SceneTheme.defaults(), false);
    }

    public StandRenderEngine(StandGeometry geometry, StandEngineListener listener, SceneTheme theme) {
        this(geometry, listener, theme, false);
    }

    public StandRenderEngine(StandGeometry geometry, StandEngineListener listener, SceneTheme theme,
                             boolean fixedViewScale) {
        this.geometry = Objects.requireNonNull(geometry, "geometry");
        this.listener = Objects.requireNonNull(listener, "listener");
        this.theme = theme == null ? SceneTheme.defaults() : theme;
        this.fixedViewScale = fixedViewScale;
    }

    /** Запускает поток GL (демон). */
    public void start() {
        Thread created = new Thread(this::runLibgdx, "stand-render");
        created.setDaemon(true);
        thread = created;
        created.start();
    }

    /** Команда движку из любого потока. */
    public void send(StandCommand command) {
        if (command == null || closed.get()) {
            return;
        }
        commands.add(command);
        if (glReady.get()) {
            Gdx.app.postRunnable(WAKE);
        }
    }

    /** Останавливает движок и ждёт поток GL не дольше 2 секунд. */
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        if (glReady.get()) {
            Gdx.app.postRunnable(() -> Gdx.app.exit());
        }
        Thread current = thread;
        if (current != null) {
            try {
                current.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** Время кадра в мс (скользящее среднее) — для диагностики. */
    public float frameTimeMs() {
        return frameTimeMs;
    }

    /** Включает или выключает bloom (до старта потока GL; для отчёта о цвете). */
    public void setBloomEnabled(boolean enabled) {
        bloomEnabled = enabled;
    }

    private static boolean isMac() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
    }

    private void runLibgdx() {
        try {
            if (isMac()) {
                Lwjgl3ApplicationConfiguration.useGlfwAsync();
                EventQueue.invokeAndWait(() -> macAwtDelegate = currentAppDelegate());
            }
            Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
            config.setTitle("stand-render");
            config.setWindowedMode(16, 16);
            config.setInitialVisible(false);
            config.disableAudio(true);
            config.useVsync(false);
            config.setForegroundFPS(60);
            config.setPauseWhenMinimized(false);
            config.setPauseWhenLostFocus(false);
            config.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL32, isMac() ? 4 : 3, isMac() ? 1 : 3);
            new Lwjgl3Application(new GlListener(), config);
        } catch (Throwable ex) {
            listener.onError("Не удалось запустить OpenGL: " + ex);
        }
    }

    private static final String OBJC_LIBRARY = "/usr/lib/libobjc.A.dylib";

    /** macOS, только EDT: делегат NSApplication (объект AWT), который GLFW подменяет своим при glfwInit. */
    private static long currentAppDelegate() {
        Function msgSend = Function.getFunction(OBJC_LIBRARY, "objc_msgSend");
        Function getClass = Function.getFunction(OBJC_LIBRARY, "objc_getClass");
        Function selector = Function.getFunction(OBJC_LIBRARY, "sel_registerName");
        long app = msgSend.invokeLong(new Object[]{getClass.invokeLong(new Object[]{"NSApplication"}),
                selector.invokeLong(new Object[]{"sharedApplication"})});
        long delegate = msgSend.invokeLong(new Object[]{app, selector.invokeLong(new Object[]{"delegate"})});
        if (delegate != 0) {
            msgSend.invokeLong(new Object[]{delegate, selector.invokeLong(new Object[]{"retain"})});
        }
        return delegate;
    }

    /** macOS, только EDT: вернуть делегат AWT после инициализации GLFW, иначе Cmd+Q закрывает только скрытое окно GLFW. */
    private static void restoreAppDelegate(long delegate) {
        Function msgSend = Function.getFunction(OBJC_LIBRARY, "objc_msgSend");
        Function getClass = Function.getFunction(OBJC_LIBRARY, "objc_getClass");
        Function selector = Function.getFunction(OBJC_LIBRARY, "sel_registerName");
        long app = msgSend.invokeLong(new Object[]{getClass.invokeLong(new Object[]{"NSApplication"}),
                selector.invokeLong(new Object[]{"sharedApplication"})});
        msgSend.invokeLong(new Object[]{app, selector.invokeLong(new Object[]{"setDelegate:"}), delegate});
        activateApp();
    }

    /** macOS, только EDT: вернуть фокус приложения после GLFW, иначе первый клик уходит на активацию окна. */
    private static void activateApp() {
        Function msgSend = Function.getFunction(OBJC_LIBRARY, "objc_msgSend");
        Function getClass = Function.getFunction(OBJC_LIBRARY, "objc_getClass");
        Function selector = Function.getFunction(OBJC_LIBRARY, "sel_registerName");
        long app = msgSend.invokeLong(new Object[]{getClass.invokeLong(new Object[]{"NSApplication"}),
                selector.invokeLong(new Object[]{"sharedApplication"})});
        msgSend.invokeInt(new Object[]{app, selector.invokeLong(new Object[]{"activateIgnoringOtherApps:"}), 1});
    }

    private final class GlListener implements ApplicationListener {
        @Override
        public void create() {
            Gdx.app.setApplicationLogger(new StandEngineLogger(listener));
            GL11.glDisable(GL11.GL_CULL_FACE);
            renderer = new StandSceneRenderer(geometry, theme);
            if (fixedViewScale) {
                renderer.setViewFillEnabled(true);
            }
            renderer.setBloomEnabled(bloomEnabled);
            if (macAwtDelegate != 0) {
                final long delegate = macAwtDelegate;
                EventQueue.invokeLater(() -> restoreAppDelegate(delegate));
            }
            glReady.set(true);
            publishState();
        }

        @Override
        public void resize(int width, int height) {
            // Размер скрытого окна 16×16 не используется: размер задаёт команда Resize.
        }

        @Override
        public void render() {
            try {
                frame();
            } catch (Throwable ex) {
                listener.onError("Ошибка рендера: " + ex);
                Gdx.app.exit();
            }
        }

        @Override
        public void pause() {
        }

        @Override
        public void resume() {
        }

        @Override
        public void dispose() {
            glReady.set(false);
            if (renderer != null) {
                renderer.dispose();
                renderer = null;
            }
        }
    }

    private void frame() {
        // Живое изменение размера окна шлёт поток Resize-команд: в одном кадре применяем только
        // последнюю из подряд идущих, чтобы не пересоздавать GL-таргеты на каждый пиксель.
        StandCommand command;
        StandCommand.Resize pendingResize = null;
        while ((command = commands.poll()) != null) {
            if (command instanceof StandCommand.Resize resize) {
                pendingResize = resize;
                continue;
            }
            if (pendingResize != null) {
                resize(pendingResize.width(), pendingResize.height());
                pendingResize = null;
            }
            apply(command);
        }
        if (pendingResize != null) {
            resize(pendingResize.width(), pendingResize.height());
        }
        if (!active || renderer == null || viewWidth <= 0 || viewHeight <= 0) {
            return;
        }
        // Поток GL не переводится в спящий цикл LibGDX (glfwWaitEvents): он всегда идёт с частотой
        // foregroundFPS, но кадр рисуется только во вращении или по флагу dirty. Сворачивание окна
        // и возврат фокуса не могут «заморозить» движок.
        if (!rotating && !dirty) {
            return;
        }
        dirty = false;
        long started = System.nanoTime();
        if (rotating) {
            float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.1f);
            pose = pose.yawWorld((clockwise ? -AUTO_SPEED_DEG : AUTO_SPEED_DEG) * dt);
        }
        renderer.render(pose, palette, uiState());
        int count = viewWidth * viewHeight;
        int[] target = flip ? frameA : frameB;
        flip = !flip;
        renderer.readFrame(target);
        frameTimeMs = (frameTimeMs * 7f + (System.nanoTime() - started) / 1_000_000f) / 8f;
        listener.onFrame(target, viewWidth, viewHeight, null);
    }

    private void apply(StandCommand command) {
        if (command instanceof StandCommand.Stop) {
            rotating = false;
            dirty = true;
            publishState();
        } else if (command instanceof StandCommand.Resume) {
            rotating = true;
            dirty = true;
            publishState();
        } else if (command instanceof StandCommand.SetDirection direction) {
            clockwise = direction.clockwise();
            dirty = true;
            publishState();
        } else if (command instanceof StandCommand.Step step) {
            pose = pose.yawWorld(step.clockwise() ? -STEP_DEG : STEP_DEG);
            dirty = true;
        } else if (command instanceof StandCommand.Orbit orbit) {
            pose = pose.orbitScreen(orbit.dYawDeg(), orbit.dPitchDeg());
            dirty = true;
        } else if (command instanceof StandCommand.Manipulate manipulate) {
            if (hasMotion(manipulate)) {
                pose = applyManipulate(pose, manipulate);
                rotating = false;
                publishState();
                dirty = true;
            }
        } else if (command instanceof StandCommand.ResetView) {
            pose = pose.reset();
            dirty = true;
        } else if (command instanceof StandCommand.Resize size) {
            resize(size.width(), size.height());
        } else if (command instanceof StandCommand.SetActive set) {
            active = set.active();
            if (active) {
                dirty = true;
            }
        } else if (command instanceof StandCommand.SetPalette set) {
            System.arraycopy(set.colors(), 0, palette, 0, Math.min(palette.length, set.colors().length));
            dirty = true;
        } else if (command instanceof StandCommand.SetTheme setTheme) {
            theme = setTheme.theme() == null ? SceneTheme.defaults() : setTheme.theme();
            if (renderer != null) {
                renderer.setTheme(theme);
            }
            dirty = true;
        } else if (command instanceof StandCommand.Pick pick) {
            int id = renderer == null ? 0 : renderer.pick(pick.x(), pick.y());
            if (id > 0) {
                rotating = false;
                publishState();
            }
            dirty = true;
            listener.onPick(id, pick.x(), pick.y());
        } else if (command instanceof StandCommand.SetUiControlsLayout setLayout) {
            uiLayout = setLayout.layout();
            uiHover = -1;
            uiPressed = -1;
            uiFocus = -1;
            dirty = true;
        } else if (command instanceof StandCommand.SetUiPointer pointer) {
            if (pointer.hover() != uiHover || pointer.pressed() != uiPressed || pointer.focus() != uiFocus) {
                uiHover = pointer.hover();
                uiPressed = pointer.pressed();
                uiFocus = pointer.focus();
                dirty = true;
            }
        } else if (command instanceof StandCommand.SetUiDocked setDocked) {
            if (uiDocked != setDocked.docked()) {
                uiDocked = setDocked.docked();
                dirty = true;
            }
        } else if (command instanceof StandCommand.SetUiStyle setStyle) {
            if (setStyle.tintArgb() != uiTintArgb || setStyle.accentArgb() != uiAccentArgb
                    || setStyle.borderArgb() != uiBorderArgb || setStyle.iconArgb() != uiIconArgb
                    || setStyle.shadowArgb() != uiShadowArgb) {
                uiTintArgb = setStyle.tintArgb();
                uiAccentArgb = setStyle.accentArgb();
                uiBorderArgb = setStyle.borderArgb();
                uiIconArgb = setStyle.iconArgb();
                uiShadowArgb = setStyle.shadowArgb();
                dirty = true;
            }
        } else if (command instanceof StandCommand.Snapshot snapshot) {
            pose = snapshot.pose() == null ? StandOrbitPose.canonical() : snapshot.pose();
            rotating = false;
            publishState();
            if (renderer != null && viewWidth > 0 && viewHeight > 0) {
                renderer.render(pose, palette, uiState());
                int count = viewWidth * viewHeight;
                int[] argb = new int[count];
                int[] ids = new int[count];
                renderer.readFrame(argb);
                renderer.readIdBuffer(ids);
                listener.onFrame(argb, viewWidth, viewHeight, ids);
            }
        }
    }

    private void resize(int width, int height) {
        int[] renderSize = StandRenderViewState.cappedSize(width, height);
        int renderWidth = renderSize[0];
        int renderHeight = renderSize[1];
        int samples = StandRenderViewState.sampleCount(width, height);
        if (renderWidth == viewWidth && renderHeight == viewHeight && samples == targetSamples) {
            return;
        }
        targetSamples = samples;
        viewWidth = renderWidth;
        viewHeight = renderHeight;
        int count = renderWidth * renderHeight;
        if (frameA.length < count) {
            frameA = new int[count];
            frameB = new int[count];
        }
        if (renderer != null) {
            renderer.resize(renderWidth, renderHeight, samples);
        }
        dirty = true;
    }

    /** Снимок UI для кадра; null — панель не рисуется (нет раскладки или кадра). */
    private StandUiControlsState uiState() {
        if (uiLayout == null || viewWidth <= 0 || viewHeight <= 0) {
            return null;
        }
        return new StandUiControlsState(uiLayout, uiHover, uiPressed, uiFocus, uiDocked, rotating, clockwise,
                uiTintArgb, uiAccentArgb, uiBorderArgb, uiIconArgb, uiShadowArgb);
    }

    private void publishState() {
        listener.onState(new StandRotationState(rotating, clockwise, pose.yawDeg(), pose.pitchDeg()));
    }

    /** Ненулевой ввод Manipulate (любая из шести осей); нулевой ничего не меняет и не останавливает вращение. */
    public static boolean hasMotion(StandCommand.Manipulate manipulate) {
        return manipulate != null && (manipulate.orbitRightDeg() != 0f || manipulate.orbitUpDeg() != 0f
                || manipulate.rollDeg() != 0f || manipulate.panRightMm() != 0f
                || manipulate.panUpMm() != 0f || manipulate.zoomLog() != 0f);
    }

    /** Применение Manipulate к позе (чистая функция для тестов и движка). */
    public static StandOrbitPose applyManipulate(StandOrbitPose current, StandCommand.Manipulate manipulate) {
        if (current == null || manipulate == null || !hasMotion(manipulate)) {
            return current;
        }
        return current.orbitScreen(manipulate.orbitRightDeg(), manipulate.orbitUpDeg())
                .roll(manipulate.rollDeg())
                .panScreen(manipulate.panRightMm(), manipulate.panUpMm())
                .zoom(manipulate.zoomLog());
    }
}
