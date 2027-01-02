package ru.macstudio.colorpicker.presentation.render;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

import ru.macstudio.colorpicker.presentation.controller.StandControlsLayoutState;
import ru.macstudio.colorpicker.presentation.controller.StandUiControlsState;

/**
 * Один GL-проход панели Liquid Glass поверх постера кадра (только в потоке GL):
 * пишет финальный кадр в targetFbo по текстуре postTex (BGR, RGBA8).
 */
public final class StandUiControlsRenderer {
    public static final int BLUR_RADIUS_LOGICAL = 14;
    public static final int SHADOW_OFFSET_LOGICAL = 2;
    public static final int SHADOW_BLUR_LOGICAL = StandControlsLayoutState.SHADOW_MARGIN - 2;
    private final StandProgram program = new StandProgram(StandShaders.FULLSCREEN_VS, StandShaders.UI_CONTROLS_FS);
    private final int vao = GL30.glGenVertexArrays();
    private final float[] buttons = new float[StandControlsLayoutState.BUTTON_COUNT * 4];

    /** Рисует панель в targetFbo; геометрия переводится из логических px раскладки в физические px кадра. */
    public void render(int postTex, int targetFbo, int width, int height, StandUiControlsState state) {
        if (state == null || width <= 0 || height <= 0) {
            return;
        }
        StandControlsLayoutState.Layout layout = state.layout();
        if (layout == null || layout.viewWidth() <= 0 || layout.viewHeight() <= 0) {
            return;
        }
        float sx = width / (float) layout.viewWidth();
        float sy = height / (float) layout.viewHeight();
        float scale = Math.min(sx, sy);
        int[] bx = layout.buttonX();
        int[] by = layout.buttonY();
        for (int i = 0; i < StandControlsLayoutState.BUTTON_COUNT; i++) {
            buttons[i * 4] = bx[i] * sx;
            buttons[i * 4 + 1] = by[i] * sy;
            buttons[i * 4 + 2] = StandControlsLayoutState.BUTTON_RADIUS * scale;
            buttons[i * 4 + 3] = 0f;
        }
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glViewport(0, 0, width, height);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, targetFbo);
        bindTexture(0, postTex);
        program.use();
        program.set("uPost", 0);
        program.set("uFrameSize", (float) width, (float) height);
        program.set("uOuter", layout.outerX() * sx, layout.outerY() * sy,
                layout.outerWidth() * sx, layout.outerHeight() * sy);
        program.set("uCapsule", layout.capsuleX() * sx, layout.capsuleY() * sy,
                layout.capsuleWidth() * sx, layout.capsuleHeight() * sy);
        program.setVec4Array("uButtons", buttons);
        setArgb("uTint", state.tintArgb());
        setArgb("uAccent", state.accentArgb());
        setArgb("uBorder", state.borderArgb());
        setArgb("uIcon", state.iconArgb());
        setArgb("uShadow", state.shadowArgb());
        program.set("uScale", scale);
        program.set("uBlurRadius", BLUR_RADIUS_LOGICAL * scale);
        program.set("uShadowRange", SHADOW_BLUR_LOGICAL * scale);
        program.set("uShadowOffset", SHADOW_OFFSET_LOGICAL * scale);
        program.set("uHover", state.hover());
        program.set("uPressed", state.pressed());
        program.set("uFocus", state.focus());
        program.set("uRotating", state.rotating() ? 1 : 0);
        program.set("uClockwise", state.clockwise() ? 1 : 0);
        program.set("uDocked", state.docked() ? 1 : 0);
        GL30.glBindVertexArray(vao);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
        GL30.glBindVertexArray(0);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
    }

    public void dispose() {
        program.dispose();
        GL30.glDeleteVertexArrays(vao);
    }

    private void setArgb(String name, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        program.set(name, r, g, b, a);
    }

    private static void bindTexture(int unit, int tex) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
    }
}
