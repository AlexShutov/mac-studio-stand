package ru.macstudio.colorpicker.presentation.render;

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

import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.presentation.controller.StandCommand;
import ru.macstudio.colorpicker.presentation.controller.StandRotationState;

/**
 * Движок визуализации. Потокобезопасны только send(), close(), start() и frameTimeMs();
 * всё остальное выполняется в потоке GL. LibGDX создаёт скрытое окно 16×16 только ради GL-контекста.
 */
public final class StandRenderEngine {
    private static final float AUTO_SPEED_DEG = 9f;
    private static final float STEP_DEG = 5f;
    private static final float START_YAW_DEG = 0f;
    private static final float START_PITCH_DEG = 15f;
    private static final int PIXEL_LIMIT = 1_300_000;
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
    private float yawDeg = START_YAW_DEG;
    private float pitchDeg = START_PITCH_DEG;
    private boolean active = true;
    private int viewWidth;
    private int viewHeight;
    private int targetSamples = -1;
    private int[] palette = new int[StandGeometry.ID_COUNT];
    private int[] frameA = new int[0];
    private int[] frameB = new int[0];
    private boolean flip;

    public StandRenderEngine(StandGeometry geometry, StandEngineListener listener) {
        this.geometry = Objects.requireNonNull(geometry, "geometry");
        this.listener = Objects.requireNonNull(listener, "listener");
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

    private static boolean isMac() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
    }

    private void runLibgdx() {
        try {
            if (isMac()) {
                Lwjgl3ApplicationConfiguration.useGlfwAsync();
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

    private final class GlListener implements ApplicationListener {
        @Override
        public void create() {
            Gdx.app.setApplicationLogger(new StandEngineLogger(listener));
            GL11.glDisable(GL11.GL_CULL_FACE);
            renderer = new StandSceneRenderer(geometry);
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
        StandCommand command;
        while ((command = commands.poll()) != null) {
            apply(command);
        }
        boolean continuous = active && rotating;
        if (Gdx.graphics.isContinuousRendering() != continuous) {
            Gdx.graphics.setContinuousRendering(continuous);
        }
        if (!active || renderer == null || viewWidth <= 0 || viewHeight <= 0) {
            return;
        }
        long started = System.nanoTime();
        if (rotating) {
            float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.1f);
            yawDeg = wrap(yawDeg + (clockwise ? -AUTO_SPEED_DEG : AUTO_SPEED_DEG) * dt);
        }
        StandRotationState state = new StandRotationState(rotating, clockwise, yawDeg, pitchDeg);
        renderer.render(state, palette);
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
            publishState();
        } else if (command instanceof StandCommand.Resume) {
            rotating = true;
            publishState();
        } else if (command instanceof StandCommand.SetDirection direction) {
            clockwise = direction.clockwise();
            publishState();
        } else if (command instanceof StandCommand.Step step) {
            yawDeg = wrap(yawDeg + (step.clockwise() ? -STEP_DEG : STEP_DEG));
        } else if (command instanceof StandCommand.Orbit orbit) {
            yawDeg = wrap(yawDeg - orbit.dYawDeg());
            pitchDeg = Math.max(-10f, Math.min(45f, pitchDeg + orbit.dPitchDeg()));
        } else if (command instanceof StandCommand.ResetView) {
            pitchDeg = START_PITCH_DEG;
        } else if (command instanceof StandCommand.Resize size) {
            resize(size.width(), size.height());
        } else if (command instanceof StandCommand.SetActive set) {
            active = set.active();
        } else if (command instanceof StandCommand.SetPalette set) {
            System.arraycopy(set.colors(), 0, palette, 0, Math.min(palette.length, set.colors().length));
        } else if (command instanceof StandCommand.Pick pick) {
            int id = renderer == null ? 0 : renderer.pick(pick.x(), pick.y());
            if (id > 0) {
                rotating = false;
                publishState();
            }
            listener.onPick(id, pick.x(), pick.y());
        } else if (command instanceof StandCommand.Snapshot snapshot) {
            rotating = false;
            yawDeg = wrap(snapshot.yawDeg());
            publishState();
            if (renderer != null && viewWidth > 0 && viewHeight > 0) {
                renderer.render(new StandRotationState(false, clockwise, yawDeg, pitchDeg), palette);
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
        double scale = Math.min(1.0, Math.sqrt(PIXEL_LIMIT / (double) Math.max(1, width * height)));
        int renderWidth = Math.max(16, (int) Math.round(width * scale));
        int renderHeight = Math.max(16, (int) Math.round(height * scale));
        int samples = width * height <= PIXEL_LIMIT ? 4 : 0;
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
    }

    private void publishState() {
        listener.onState(new StandRotationState(rotating, clockwise, yawDeg, pitchDeg));
    }

    private static float wrap(float degrees) {
        float value = degrees % 360f;
        return value < 0f ? value + 360f : value;
    }
}
