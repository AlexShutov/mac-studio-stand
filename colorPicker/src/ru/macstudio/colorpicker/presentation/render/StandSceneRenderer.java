package ru.macstudio.colorpicker.presentation.render;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import ru.macstudio.colorpicker.domain.model.StandGeometry;
import ru.macstudio.colorpicker.presentation.controller.StandCamera;
import ru.macstudio.colorpicker.presentation.controller.StandRotationState;

/**
 * Версия 0 рендера: одна сцена в RGBA8-текстуру (верх кадра — строка 0, порядок байт B,G,R,A → ARGB).
 * В T2 заменается конвейером «тень → HDR-сцена → bloom → композит».
 */
public final class StandSceneRenderer {
    public static final float FOV_DEG = 30f;

    private final StandProgram sceneProgram = new StandProgram(StandShaders.SCENE_VS, StandShaders.SCENE_FS);
    private final StandProgram idProgram = new StandProgram(StandShaders.ID_VS, StandShaders.ID_FS);
    private final StandGpuMesh mesh;
    private final float[] boundsMin;
    private final float[] boundsMax;
    private final float[] center;
    private int fbo;
    private int colorTex;
    private int depthBuffer;
    private int idFbo;
    private int idTex;
    private int idDepth;
    private int width;
    private int height;
    private float[] idViewProj;
    private IntBuffer pixels = BufferUtils.createIntBuffer(1);

    public StandSceneRenderer(StandGeometry geometry) {
        boundsMin = geometry.boundsMin;
        boundsMax = geometry.boundsMax;
        center = StandCamera.center(boundsMin, boundsMax);
        mesh = new StandGpuMesh(geometry);
    }

    /** samples в версии 0 не используется (оставлен для совместимости с T2). */
    public void resize(int newWidth, int newHeight, int samples) {
        deleteTargets();
        width = Math.max(16, newWidth);
        height = Math.max(16, newHeight);
        colorTex = makeTexture();
        depthBuffer = makeDepth();
        fbo = makeFbo(colorTex, depthBuffer);
        idTex = makeTexture();
        idDepth = makeDepth();
        idFbo = makeFbo(idTex, idDepth);
        pixels = BufferUtils.createIntBuffer(width * height);
    }

    public void render(StandRotationState state, int[] paletteArgb) {
        float aspect = (float) width / (float) height;
        float distance = StandCamera.fitDistance(boundsMin, boundsMax, state.pitchDeg(), FOV_DEG, aspect);
        float[] eye = StandCamera.eye(center, distance, state.yawDeg(), state.pitchDeg());
        float[] viewProj = StandCamera.viewProj(eye, center, FOV_DEG, aspect);
        flipY(viewProj);
        idViewProj = viewProj;
        float[] forward = StandCamera.normalize(StandCamera.subtract(center, eye));
        float[] right = StandCamera.normalize(StandCamera.cross(forward, StandCamera.UP));
        float[] up = StandCamera.cross(right, forward);
        float[] lightDir = StandCamera.normalize(StandCamera.add(StandCamera.add(
                StandCamera.scale(forward, -0.80f), StandCamera.scale(right, 0.40f)), StandCamera.scale(up, 0.45f)));

        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(true);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GL11.glViewport(0, 0, width, height);
        GL11.glClearColor(0.10f, 0.05f, 0.07f, 1f);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        sceneProgram.use();
        sceneProgram.setMat4("uViewProj", viewProj);
        sceneProgram.set("uEye", eye[0], eye[1], eye[2]);
        sceneProgram.set("uLightDir", lightDir[0], lightDir[1], lightDir[2]);
        mesh.draw();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
    }

    public void readFrame(int[] outArgb) {
        readFrom(fbo, outArgb);
    }

    /** Буфер id для последнего кадра (верх — строка 0). */
    public void readIdBuffer(int[] outIds) {
        drawIdPass();
        readFrom(idFbo, outIds);
    }

    /** Какая часть видна в пикселе (x вправо, y вниз от верха кадра); 0 = фон. */
    public int pick(int x, int y) {
        drawIdPass();
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, idFbo);
        ByteBuffer one = BufferUtils.createByteBuffer(4);
        int px = Math.max(0, Math.min(width - 1, x));
        int py = Math.max(0, Math.min(height - 1, y));
        GL11.glReadPixels(px, py, 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, one);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        return one.get(0) & 0xFF;
    }

    public void dispose() {
        deleteTargets();
        sceneProgram.dispose();
        idProgram.dispose();
        mesh.dispose();
    }

    private void drawIdPass() {
        if (idViewProj == null) {
            return;
        }
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(true);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, idFbo);
        GL11.glViewport(0, 0, width, height);
        GL11.glClearColor(0f, 0f, 0f, 0f);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        idProgram.use();
        idProgram.setMat4("uViewProj", idViewProj);
        mesh.draw();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
    }

    private void readFrom(int source, int[] out) {
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source);
        pixels.clear();
        GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
        pixels.rewind();
        pixels.get(out, 0, Math.min(out.length, width * height));
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
    }

    private int makeTexture() {
        int tex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA,
                GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        return tex;
    }

    private int makeDepth() {
        int depth = GL30.glGenRenderbuffers();
        GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, depth);
        GL30.glRenderbufferStorage(GL30.GL_RENDERBUFFER, GL30.GL_DEPTH_COMPONENT24, width, height);
        return depth;
    }

    private int makeFbo(int tex, int depth) {
        int frame = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, frame);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, tex, 0);
        GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_RENDERBUFFER, depth);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("FBO not complete: 0x" + Integer.toHexString(status));
        }
        return frame;
    }

    private void deleteTargets() {
        if (fbo == 0) {
            return;
        }
        GL30.glDeleteFramebuffers(fbo);
        GL30.glDeleteFramebuffers(idFbo);
        GL11.glDeleteTextures(colorTex);
        GL11.glDeleteTextures(idTex);
        GL30.glDeleteRenderbuffers(depthBuffer);
        GL30.glDeleteRenderbuffers(idDepth);
        fbo = 0;
    }

    /** Переворот по вертикали: строка 0 буфера = верх кадра, поэтому чтение идёт сверху вниз. */
    private static void flipY(float[] m) {
        m[1] = -m[1];
        m[5] = -m[5];
        m[9] = -m[9];
        m[13] = -m[13];
    }
}
