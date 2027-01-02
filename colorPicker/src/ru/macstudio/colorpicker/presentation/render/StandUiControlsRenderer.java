package ru.macstudio.colorpicker.presentation.render;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;
import ru.macstudio.colorpicker.presentation.controller.StandControlsLayoutState;
import ru.macstudio.colorpicker.presentation.controller.StandUiControlsState;

/**
 * Один GL-проход панели Liquid Glass поверх постера кадра (только в потоке GL):
 * пишет финальный кадр в targetFbo по текстуре postTex (BGR, RGBA8).
 * Размеры и визуальный стиль берутся из {@link StandControlsMetrics} (ресурс панели).
 */
public final class StandUiControlsRenderer {
    private static final int BUTTON_STRIDE = 4;
    private static final int BUTTON_X_OFFSET = 0;
    private static final int BUTTON_Y_OFFSET = 1;
    private static final int BUTTON_RADIUS_OFFSET = 2;
    private static final int BUTTON_UNUSED_OFFSET = 3;
    private static final float UNUSED_VALUE = 0f;

    private static final int MIN_FRAME_SIZE = 1;
    private static final int MIN_LAYOUT_SIZE = 1;
    private static final int UNIFORM_FALSE = 0;
    private static final int UNIFORM_TRUE = 1;

    private static final int CHANNEL_SHIFT_ALPHA = 24;
    private static final int CHANNEL_SHIFT_RED = 16;
    private static final int CHANNEL_SHIFT_GREEN = 8;
    private static final int CHANNEL_SHIFT_BLUE = 0;
    private static final int CHANNEL_MASK = 0xFF;
    private static final float CHANNEL_MAX = 255f;

    private static final int TEXTURE_UNIT_POST = 0;
    private static final int FRAMEBUFFER_NONE = 0;
    private static final int VAO_NONE = 0;
    private static final int VIEWPORT_ORIGIN_X = 0;
    private static final int VIEWPORT_ORIGIN_Y = 0;
    private static final int FULLSCREEN_FIRST_VERTEX = 0;
    private static final int FULLSCREEN_VERTEX_COUNT = 3;

    private static final String UNIFORM_POST = "uPost";
    private static final String UNIFORM_FRAME_SIZE = "uFrameSize";
    private static final String UNIFORM_OUTER = "uOuter";
    private static final String UNIFORM_CAPSULE = "uCapsule";
    private static final String UNIFORM_BUTTONS = "uButtons";
    private static final String UNIFORM_TINT = "uTint";
    private static final String UNIFORM_ACCENT = "uAccent";
    private static final String UNIFORM_BORDER = "uBorder";
    private static final String UNIFORM_ICON = "uIcon";
    private static final String UNIFORM_SHADOW = "uShadow";
    private static final String UNIFORM_SCALE = "uScale";
    private static final String UNIFORM_BLUR_RADIUS = "uBlurRadius";
    private static final String UNIFORM_SHADOW_RANGE = "uShadowRange";
    private static final String UNIFORM_SHADOW_OFFSET = "uShadowOffset";
    private static final String UNIFORM_HOVER = "uHover";
    private static final String UNIFORM_PRESSED = "uPressed";
    private static final String UNIFORM_FOCUS = "uFocus";
    private static final String UNIFORM_ROTATING = "uRotating";
    private static final String UNIFORM_CLOCKWISE = "uClockwise";
    private static final String UNIFORM_DOCKED = "uDocked";
    private static final String UNIFORM_CAPSULE_RADIUS = "uCapsuleRadius";
    private static final String UNIFORM_LENS_WIDTH = "uLensWidth";
    private static final String UNIFORM_LENS_SHIFT = "uLensShift";
    private static final String UNIFORM_CHROMA_SHIFT = "uChromaShift";
    private static final String UNIFORM_EDGE_FACTOR = "uEdgeFactor";
    private static final String UNIFORM_BORDER_WIDTH = "uBorderWidth";
    private static final String UNIFORM_BORDER_STRENGTH = "uBorderStrength";
    private static final String UNIFORM_ICON_STROKE = "uIconStroke";
    private static final String UNIFORM_ACTIVE_RING_INSET = "uActiveRingInset";
    private static final String UNIFORM_FOCUS_RING_OFFSET = "uFocusRingOffset";

    private final StandControlsMetrics metrics;
    private final StandProgram program;
    private final int vao;
    private final float[] buttons = new float[StandControlsLayoutState.BUTTON_COUNT * BUTTON_STRIDE];

    public StandUiControlsRenderer() {
        this(StandControlsMetrics.defaults());
    }

    public StandUiControlsRenderer(StandControlsMetrics metrics) {
        this.metrics = metrics == null ? StandControlsMetrics.defaults() : metrics;
        this.program = new StandProgram(StandShaders.FULLSCREEN_VS, StandShaders.UI_CONTROLS_FS);
        this.vao = GL30.glGenVertexArrays();
    }

    /** Параметры панели/стиля, переданные в рендерер конструктором. */
    public StandControlsMetrics metrics() {
        return metrics;
    }

    /** Рисует панель в targetFbo; геометрия переводится из логических px раскладки в физические px кадра. */
    public void render(int postTex, int targetFbo, int width, int height, StandUiControlsState state) {
        if (state == null || width < MIN_FRAME_SIZE || height < MIN_FRAME_SIZE) {
            return;
        }
        StandControlsLayoutState.Layout layout = state.layout();
        if (layout == null || layout.viewWidth() < MIN_LAYOUT_SIZE || layout.viewHeight() < MIN_LAYOUT_SIZE) {
            return;
        }
        float sx = width / (float) layout.viewWidth();
        float sy = height / (float) layout.viewHeight();
        float scale = Math.min(sx, sy);
        int[] bx = layout.buttonX();
        int[] by = layout.buttonY();
        for (int i = 0; i < StandControlsLayoutState.BUTTON_COUNT; i++) {
            int base = i * BUTTON_STRIDE;
            buttons[base + BUTTON_X_OFFSET] = bx[i] * sx;
            buttons[base + BUTTON_Y_OFFSET] = by[i] * sy;
            buttons[base + BUTTON_RADIUS_OFFSET] = layout.buttonRadius() * scale;
            buttons[base + BUTTON_UNUSED_OFFSET] = UNUSED_VALUE;
        }
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glViewport(VIEWPORT_ORIGIN_X, VIEWPORT_ORIGIN_Y, width, height);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, targetFbo);
        bindTexture(TEXTURE_UNIT_POST, postTex);
        program.use();
        program.set(UNIFORM_POST, TEXTURE_UNIT_POST);
        program.set(UNIFORM_FRAME_SIZE, (float) width, (float) height);
        program.set(UNIFORM_OUTER, layout.outerX() * sx, layout.outerY() * sy,
                layout.outerWidth() * sx, layout.outerHeight() * sy);
        program.set(UNIFORM_CAPSULE, layout.capsuleX() * sx, layout.capsuleY() * sy,
                layout.capsuleWidth() * sx, layout.capsuleHeight() * sy);
        program.setVec4Array(UNIFORM_BUTTONS, buttons);
        setArgb(UNIFORM_TINT, state.tintArgb());
        setArgb(UNIFORM_ACCENT, state.accentArgb());
        setArgb(UNIFORM_BORDER, state.borderArgb());
        setArgb(UNIFORM_ICON, state.iconArgb());
        setArgb(UNIFORM_SHADOW, state.shadowArgb());
        program.set(UNIFORM_SCALE, scale);
        program.set(UNIFORM_BLUR_RADIUS, metrics.blurRadius() * scale);
        program.set(UNIFORM_SHADOW_RANGE, metrics.shadowBlur() * scale);
        program.set(UNIFORM_SHADOW_OFFSET, metrics.shadowOffset() * scale);
        program.set(UNIFORM_CAPSULE_RADIUS, metrics.capsuleRadius());
        program.set(UNIFORM_LENS_WIDTH, metrics.lensWidth());
        program.set(UNIFORM_LENS_SHIFT, metrics.lensShift());
        program.set(UNIFORM_CHROMA_SHIFT, metrics.chromaShift());
        program.set(UNIFORM_EDGE_FACTOR, metrics.edgeFactor());
        program.set(UNIFORM_BORDER_WIDTH, metrics.borderWidth());
        program.set(UNIFORM_BORDER_STRENGTH, metrics.borderStrength());
        program.set(UNIFORM_ICON_STROKE, metrics.iconStroke());
        program.set(UNIFORM_ACTIVE_RING_INSET, metrics.activeRingInset());
        program.set(UNIFORM_FOCUS_RING_OFFSET, metrics.focusRingOffset());
        program.set(UNIFORM_HOVER, state.hover());
        program.set(UNIFORM_PRESSED, state.pressed());
        program.set(UNIFORM_FOCUS, state.focus());
        program.set(UNIFORM_ROTATING, state.rotating() ? UNIFORM_TRUE : UNIFORM_FALSE);
        program.set(UNIFORM_CLOCKWISE, state.clockwise() ? UNIFORM_TRUE : UNIFORM_FALSE);
        program.set(UNIFORM_DOCKED, state.docked() ? UNIFORM_TRUE : UNIFORM_FALSE);
        GL30.glBindVertexArray(vao);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, FULLSCREEN_FIRST_VERTEX, FULLSCREEN_VERTEX_COUNT);
        GL30.glBindVertexArray(VAO_NONE);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, FRAMEBUFFER_NONE);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
    }

    public void dispose() {
        program.dispose();
        GL30.glDeleteVertexArrays(vao);
    }

    private void setArgb(String name, int argb) {
        float a = ((argb >>> CHANNEL_SHIFT_ALPHA) & CHANNEL_MASK) / CHANNEL_MAX;
        float r = ((argb >> CHANNEL_SHIFT_RED) & CHANNEL_MASK) / CHANNEL_MAX;
        float g = ((argb >> CHANNEL_SHIFT_GREEN) & CHANNEL_MASK) / CHANNEL_MAX;
        float b = ((argb >> CHANNEL_SHIFT_BLUE) & CHANNEL_MASK) / CHANNEL_MAX;
        program.set(name, r, g, b, a);
    }

    private static void bindTexture(int unit, int tex) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
    }
}
