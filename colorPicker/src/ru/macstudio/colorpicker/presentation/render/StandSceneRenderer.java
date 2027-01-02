package ru.macstudio.colorpicker.presentation.render;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;
import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.domain.model.StandLighting;
import ru.macstudio.colorpicker.presentation.controller.StandCamera;
import ru.macstudio.colorpicker.presentation.controller.StandOrbitPose;
import ru.macstudio.colorpicker.presentation.controller.StandRenderViewState;
import ru.macstudio.colorpicker.presentation.controller.StandTonemap;
import ru.macstudio.colorpicker.presentation.controller.StandUiControlsState;
import ru.macstudio.colorpicker.presentation.theme.SceneTheme;

/** Один кадр: тень → HDR-сцена → bloom → композит; ID-проход для кликов. Все методы — только в потоке GL. */
public final class StandSceneRenderer {
    public static final float FOV_DEG = 30f;
    private static final float GLOW = 1.0f;
    private static final float BLOOM_STRENGTH = 0.015f;
    private static final float INSERT_CALIBRATION = 0.96f;

    private final StandProgram sceneProgram = new StandProgram(StandShaders.SCENE_VS, StandShaders.SCENE_FS);
    private final StandProgram shadowProgram = new StandProgram(StandShaders.SHADOW_VS, StandShaders.SHADOW_FS);
    private final StandProgram idProgram = new StandProgram(StandShaders.ID_VS, StandShaders.ID_FS);
    private final StandProgram prefilterProgram =
            new StandProgram(StandShaders.FULLSCREEN_VS, StandShaders.PREFILTER_FS);
    private final StandProgram copyProgram = new StandProgram(StandShaders.FULLSCREEN_VS, StandShaders.COPY_FS);
    private final StandProgram blurProgram = new StandProgram(StandShaders.FULLSCREEN_VS, StandShaders.BLUR_FS);
    private final StandProgram compositeProgram =
            new StandProgram(StandShaders.FULLSCREEN_VS, StandShaders.COMPOSITE_FS);
    private final StandTargets targets = new StandTargets();
    private final StandUiControlsRenderer uiControls;
    private final StandGpuMesh mesh;
    private final StandOverlayMesh overlay;
    private final StandLighting lighting;
    private final float[] windowLedUniform = new float[StandLighting.WINDOW_COUNT * 3];
    private final float[] signLedUniform = new float[StandLighting.SIGN_LED_COUNT * 3];
    private final float[] signStartUniform = new float[StandLighting.SIGN_COUNT];
    private final float[] signCountUniform = new float[StandLighting.SIGN_COUNT];
    private final boolean hasLighting;
    private final int ribbonTex;
    private final float ribbonY;
    private final int emptyVao = GL30.glGenVertexArrays();
    private final float[] boundsMin;
    private final float[] boundsMax;
    private final float[] center;
    private final float lightRadius;
    private final float[] emissive = new float[3 * StandGeometry.ID_COUNT];
    private IntBuffer pixels = BufferUtils.createIntBuffer(1);
    private float[] idViewProj;
    private boolean tableVisible = true;
    private boolean bloomEnabled = true;
    private SceneTheme theme;
    private boolean fillView;
    private int fillCacheWidth = -1;
    private int fillCacheHeight = -1;
    private int fillThresholdHeight;
    private float fillBaseDistanceCache;
    private float fillDistanceCache;

    public StandSceneRenderer(StandGeometry geometry) {
        this(geometry, SceneTheme.defaults(), StandControlsMetrics.defaults());
    }

    public StandSceneRenderer(StandGeometry geometry, SceneTheme theme) {
        this(geometry, theme, StandControlsMetrics.defaults());
    }

    public StandSceneRenderer(StandGeometry geometry, SceneTheme theme, StandControlsMetrics metrics) {
        this.theme = theme == null ? SceneTheme.defaults() : theme;
        this.uiControls = new StandUiControlsRenderer(
                metrics == null ? StandControlsMetrics.defaults() : metrics);
        boundsMin = geometry.boundsMin;
        boundsMax = geometry.boundsMax;
        center = StandCamera.center(boundsMin, boundsMax);
        lightRadius = StandCamera.radius(boundsMin, boundsMax) * 1.05f;
        mesh = new StandGpuMesh(geometry);
        lighting = geometry.lighting;
        overlay = new StandOverlayMesh(lighting);
        if (lighting == null || lighting.isEmpty()) {
            hasLighting = false;
            ribbonTex = 0;
            ribbonY = 0f;
        } else {
            hasLighting = true;
            System.arraycopy(lighting.windowLeds, 0, windowLedUniform, 0, windowLedUniform.length);
            System.arraycopy(lighting.signLeds, 0, signLedUniform, 0, signLedUniform.length);
            ribbonY = lighting.ribbonPoints[1];
            ribbonTex = uploadRibbonTexture(lighting.ribbonPoints);
            for (int i = 0; i < StandLighting.SIGN_COUNT; i++) {
                signStartUniform[i] = lighting.signStarts[i];
                signCountUniform[i] = lighting.signCounts[i];
            }
        }
    }

    /** Смена темы: uniforms читаются каждый кадр, поэтому достаточно сохранить объект. */
    public void setTheme(SceneTheme theme) {
        this.theme = theme == null ? SceneTheme.defaults() : theme;
    }

    /** Дистанция крупного плана для кадра width×height; порог ищется по ширине и кэшируется. */
    private float fillDistanceForFrame(int width, int height) {
        if (width != fillCacheWidth) {
            fillCacheWidth = width;
            fillThresholdHeight = StandCamera.unscaledHeightForWidth(boundsMin, boundsMax, FOV_DEG, width);
            fillBaseDistanceCache = StandCamera.fillBaseDistance(boundsMin, boundsMax, FOV_DEG);
            fillCacheHeight = -1;
        }
        if (height != fillCacheHeight) {
            fillCacheHeight = height;
            float scale = fillThresholdHeight <= 0 || height <= 0
                    ? 0f : Math.min(1f, height / (float) fillThresholdHeight);
            fillDistanceCache = fillThresholdHeight <= 0 || height <= 0
                    ? fillBaseDistanceCache
                    : fillBaseDistanceCache * height / (fillThresholdHeight * scale);
        }
        return fillDistanceCache;
    }

    /**
     * Интерактивный режим вьюшки: крупный план с порогом масштабирования по ширине
     * ({@link StandCamera#fillViewDistance}) — свободный вертикальный запас кадра не меняет
     * пиксельный масштаб модели, ниже порога модель масштабируется. Постеры оставляют false —
     * прежняя аспектная подгонка по сфере габарита.
     */
    public void setViewFillEnabled(boolean enabled) {
        fillView = enabled;
        fillCacheWidth = -1;
        fillCacheHeight = -1;
    }

    /** Дистанция крупного плана, которую рендер применит к кадру width×height (для проверок). */
    public float viewFillDistance(int width, int height) {
        return fillDistanceForFrame(width, height);
    }

    private static void setVec3(StandProgram program, String name, float[] v) {
        program.set(name, v[0], v[1], v[2]);
    }

    /** Текстура 96×1 RGBA32F: точка контура (x,z) и наружная горизонтальная нормаль (nx,nz). */
    private static int uploadRibbonTexture(float[] points) {
        int n = StandLighting.RIBBON_STATION_COUNT;
        float[] texels = new float[n * 4];
        for (int i = 0; i < n; i++) {
            int cur = i * 3;
            int prev = ((i + n - 1) % n) * 3;
            int next = ((i + 1) % n) * 3;
            float tx = points[next] - points[prev];
            float tz = points[next + 2] - points[prev + 2];
            float len = (float) Math.sqrt(tx * tx + tz * tz);
            if (len < 1e-6f) {
                tx = 1f;
                tz = 0f;
                len = 1f;
            }
            tx /= len;
            tz /= len;
            float nx = tz;
            float nz = -tx;
            if (nx * points[cur] + nz * points[cur + 2] < 0f) {
                nx = -nx;
                nz = -nz;
            }
            int dst = i * 4;
            texels[dst] = points[cur];
            texels[dst + 1] = points[cur + 2];
            texels[dst + 2] = nx;
            texels[dst + 3] = nz;
        }
        FloatBuffer buffer = BufferUtils.createFloatBuffer(texels.length);
        buffer.put(texels).flip();
        int tex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, n, 1, 0,
                GL11.GL_RGBA, GL11.GL_FLOAT, buffer);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        return tex;
    }

    /** Включает или выключает bloom (debug-режим отчёта о цвете). */
    public void setBloomEnabled(boolean enabled) {
        bloomEnabled = enabled;
    }

    /** samples: 4 — с MSAA, 0 — без. */
    public void resize(int width, int height, int samples) {
        targets.resize(width, height, samples);
        int count = targets.width * targets.height;
        if (pixels.capacity() < count) {
            pixels = BufferUtils.createIntBuffer(count);
        }
    }

    public void render(StandOrbitPose pose, int[] paletteArgb) {
        render(pose, paletteArgb, null);
    }

    public void render(StandOrbitPose pose, int[] paletteArgb, StandUiControlsState ui) {
        int w = targets.width;
        int h = targets.height;
        updateEmissive(paletteArgb);
        float aspect = (float) w / (float) h;
        float sphere = StandCamera.radius(boundsMin, boundsMax);
        float baseDistance = fillView
                ? fillDistanceForFrame(w, h)
                : StandCamera.fitDistance(boundsMin, boundsMax, FOV_DEG, aspect);
        float distance = Math.max(baseDistance * pose.zoomFactor(), sphere * 1.05f);
        float[] eye = StandCamera.eye(pose, center, distance);
        tableVisible = eye[1] > StandOverlayMesh.TABLE_Y;
        float[] target = StandCamera.target(center, pose);
        float[] viewProj = StandCamera.viewProj(pose, center, distance, FOV_DEG, aspect);
        idViewProj = viewProj.clone();
        flipY(idViewProj);
        float[] forward = StandCamera.normalize(StandCamera.subtract(target, eye));
        float[] right = pose.right();
        float[] up = pose.up();
        float[] lightDir = StandCamera.normalize(StandCamera.add(StandCamera.add(
                StandCamera.scale(forward, -0.80f), StandCamera.scale(right, 0.40f)), StandCamera.scale(up, 0.45f)));
        float[] lightUp = Math.abs(lightDir[1]) > 0.9f ? right : StandCamera.UP;
        float[] lightMat = StandCamera.multiply(
                StandCamera.ortho(-lightRadius, lightRadius, -lightRadius, lightRadius, 1f, 2000f),
                StandCamera.lookAt(StandCamera.add(center, StandCamera.scale(lightDir, 600f)), center, lightUp));

        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(true);
        GL11.glDisable(GL11.GL_BLEND);

        // 1. Карта тени от ключевого света
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, targets.shadowFbo);
        GL11.glViewport(0, 0, StandTargets.SHADOW_SIZE, StandTargets.SHADOW_SIZE);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        shadowProgram.use();
        shadowProgram.setMat4("uLightMat", lightMat);
        mesh.draw();

        // 2. Сцена в HDR (альфа: 1 — вырез, 0.5 — металл, 0 — фон)
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, targets.sceneMsFbo);
        GL11.glViewport(0, 0, w, h);
        GL11.glClearColor(0f, 0f, 0f, 0f);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        sceneProgram.use();
        sceneProgram.setMat4("uViewProj", viewProj);
        sceneProgram.setMat4("uLightMat", lightMat);
        sceneProgram.set("uEye", eye[0], eye[1], eye[2]);
        sceneProgram.set("uLightDir", lightDir[0], lightDir[1], lightDir[2]);
        sceneProgram.setVec3Array("uEmissive", emissive);
        sceneProgram.setVec3Array("uWindowLed", windowLedUniform);
        sceneProgram.setVec3Array("uSignLed", signLedUniform);
        sceneProgram.set("uSignStart", signStartUniform[0], signStartUniform[1], signStartUniform[2], signStartUniform[3]);
        sceneProgram.set("uSignCount", signCountUniform[0], signCountUniform[1], signCountUniform[2], signCountUniform[3]);
        sceneProgram.set("uHasLighting", hasLighting ? 1f : 0f);
        sceneProgram.set("uHasRibbon", hasLighting ? 1f : 0f);
        bindTexture(0, targets.shadowTex);
        sceneProgram.set("uShadow", 0);
        bindTexture(1, ribbonTex);
        sceneProgram.set("uRibbonTex", 1);
        sceneProgram.set("uRibbonY", ribbonY);
        SceneTheme scene = theme;
        setVec3(sceneProgram, "uMetalBase", scene.metalBase());
        setVec3(sceneProgram, "uFootAlbedo", scene.footAlbedo());
        setVec3(sceneProgram, "uGraphiteAlbedo", scene.graphiteAlbedo());
        setVec3(sceneProgram, "uGraphiteF0", scene.graphiteF0());
        setVec3(sceneProgram, "uTableAlbedo", scene.tableAlbedo());
        setVec3(sceneProgram, "uTableF0", scene.tableF0());
        setVec3(sceneProgram, "uKeyLightColor", scene.keyLight());
        setVec3(sceneProgram, "uFillLightColor", scene.fillLight());
        setVec3(sceneProgram, "uRimLightColor", scene.rimLight());
        setVec3(sceneProgram, "uEnvLow", scene.envLow());
        setVec3(sceneProgram, "uEnvMid", scene.envMid());
        setVec3(sceneProgram, "uEnvHigh", scene.envHigh());
        setVec3(sceneProgram, "uSoftboxKey", scene.softboxKey());
        setVec3(sceneProgram, "uSoftboxFill", scene.softboxFill());
        setVec3(sceneProgram, "uSoftboxRim", scene.softboxRim());
        mesh.draw();
        overlay.drawRibbon();
        if (tableVisible) {
            overlay.drawTable();
        }

        // 3. Resolve MSAA в обычную текстуру
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, targets.sceneMsFbo);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, targets.sceneFbo);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);

        // 4. Bloom в двух масштабах (по яркости HDR, не по альфа-маске вырезов)
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        int halfWidth = Math.max(1, w / 2);
        int halfHeight = Math.max(1, h / 2);
        int quarterWidth = Math.max(1, w / 4);
        int quarterHeight = Math.max(1, h / 4);
        if (bloomEnabled) {
            prefilterProgram.use();
            bindTexture(0, targets.sceneTex);
            prefilterProgram.set("uScene", 0);
            prefilterProgram.set("uGlow", GLOW);
            renderTo(targets.bloomFboA, halfWidth, halfHeight);
            blur(targets.bloomTexA, targets.bloomFboB, halfWidth, halfHeight, 1f / halfWidth, 0f);
            blur(targets.bloomTexB, targets.bloomFboA, halfWidth, halfHeight, 0f, 1f / halfHeight);
            copyProgram.use();
            bindTexture(0, targets.bloomTexA);
            copyProgram.set("uTex", 0);
            renderTo(targets.bloomFboC, quarterWidth, quarterHeight);
            blur(targets.bloomTexC, targets.bloomFboD, quarterWidth, quarterHeight, 1f / quarterWidth, 0f);
            blur(targets.bloomTexD, targets.bloomFboC, quarterWidth, quarterHeight, 0f, 1f / quarterHeight);
        }

        // 5. Композит (фон, тонмаппинг, порядок B,G,R,A, переворот по вертикали)
        compositeProgram.use();
        bindTexture(0, targets.sceneTex);
        bindTexture(1, targets.bloomTexA);
        bindTexture(2, targets.bloomTexC);
        compositeProgram.set("uScene", 0);
        compositeProgram.set("uBloomA", 1);
        compositeProgram.set("uBloomB", 2);
        compositeProgram.set("uResolution", (float) w, (float) h);
        compositeProgram.set("uBloomStrength", bloomEnabled ? BLOOM_STRENGTH : 0f);
        setVec3(compositeProgram, "uBgInner", scene.bgInner());
        setVec3(compositeProgram, "uBgOuter", scene.bgOuter());
        setVec3(compositeProgram, "uBgGlow", scene.bgGlow());
        renderTo(ui == null ? targets.finalFbo : targets.postFbo, w, h);
        if (ui != null) {
            // Барьер видимости для чтения postTex из UI-прохода (Apple GL без него изредка даёт ±1–6).
            GL11.glFinish();
            uiControls.render(targets.postTex, targets.finalFbo, w, h, ui);
        } else {
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        }
        GL11.glEnable(GL11.GL_DEPTH_TEST);
    }

    /** Готовый кадр: ARGB, верх — строка 0. */
    public void readFrame(int[] outArgb) {
        readFrom(targets.finalFbo, outArgb);
    }

    /** Буфер id для последнего кадра (верх — строка 0). */
    public void readIdBuffer(int[] outIds) {
        drawIdPass();
        readFrom(targets.idFbo, outIds);
    }

    /**
     * Какая часть видна в пикселе (x вправо, y вниз от верха кадра); 0 = фон.
     * Окна и центральный знак имеют приоритет, иначе ищется ближайший знак в радиусе
     * {@link StandRenderViewState#signPickRadius(int, int)} вокруг клика.
     */
    public int pick(int x, int y) {
        drawIdPass();
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, targets.idFbo);
        int w = targets.width;
        int h = targets.height;
        int px = Math.max(0, Math.min(w - 1, x));
        int py = Math.max(0, Math.min(h - 1, y));
        int radius = StandRenderViewState.signPickRadius(w, h);
        int x0 = Math.max(0, px - radius);
        int y0 = Math.max(0, py - radius);
        int x1 = Math.min(w - 1, px + radius);
        int y1 = Math.min(h - 1, py + radius);
        int rw = x1 - x0 + 1;
        int rh = y1 - y0 + 1;
        ByteBuffer buf = BufferUtils.createByteBuffer(rw * rh * 4);
        GL11.glReadPixels(x0, y0, rw, rh, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        int[] ids = new int[rw * rh];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = buf.get(i * 4) & 0xFF;
        }
        int cx = px - x0;
        int cy = py - y0;
        return StandRenderViewState.nearbySignId(ids[cy * rw + cx], ids, rw, rh, cx, cy, radius);
    }

    public void dispose() {
        targets.dispose();
        uiControls.dispose();
        sceneProgram.dispose();
        shadowProgram.dispose();
        idProgram.dispose();
        prefilterProgram.dispose();
        copyProgram.dispose();
        blurProgram.dispose();
        compositeProgram.dispose();
        mesh.dispose();
        overlay.dispose();
        if (ribbonTex != 0) {
            GL11.glDeleteTextures(ribbonTex);
        }
        GL30.glDeleteVertexArrays(emptyVao);
    }

    private void drawIdPass() {
        if (idViewProj == null) {
            return;
        }
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(true);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, targets.idFbo);
        GL11.glViewport(0, 0, targets.width, targets.height);
        GL11.glClearColor(0f, 0f, 0f, 0f);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        idProgram.use();
        idProgram.setMat4("uViewProj", idViewProj);
        mesh.draw();
        overlay.drawRibbon();
        if (tableVisible) {
            overlay.drawTable();
        }
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
    }

    private void readFrom(int fbo, int[] out) {
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo);
        pixels.clear();
        GL11.glReadPixels(0, 0, targets.width, targets.height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
        pixels.rewind();
        pixels.get(out, 0, Math.min(out.length, targets.width * targets.height));
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
    }

    private void blur(int sourceTex, int targetFbo, int w, int h, float dx, float dy) {
        blurProgram.use();
        bindTexture(0, sourceTex);
        blurProgram.set("uTex", 0);
        blurProgram.set("uDir", dx, dy);
        renderTo(targetFbo, w, h);
    }

    private void renderTo(int fbo, int w, int h) {
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GL11.glViewport(0, 0, w, h);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        GL30.glBindVertexArray(emptyVao);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
        GL30.glBindVertexArray(0);
    }

    private static void bindTexture(int unit, int tex) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
    }

    private void updateEmissive(int[] paletteArgb) {
        for (int id = 0; id < StandGeometry.ID_COUNT; id++) {
            int argb = id < paletteArgb.length ? paletteArgb[id] : 0;
            int gainIndex = lighting == null ? -1 : lighting.gainIndex(id);
            for (int channel = 0; channel < 3; channel++) {
                int value = argb == 0 ? 0 : (argb >> (16 - 8 * channel)) & 0xFF;
                float linear = StandTonemap.emissive(value);
                if (gainIndex >= 0) {
                    linear *= lighting.gains[gainIndex * 3 + channel] * INSERT_CALIBRATION;
                }
                emissive[id * 3 + channel] = linear;
            }
        }
    }

    /** Переворот по вертикали: строка 0 буфера = верх кадра. */
    private static void flipY(float[] m) {
        m[1] = -m[1];
        m[5] = -m[5];
        m[9] = -m[9];
        m[13] = -m[13];
    }
}
