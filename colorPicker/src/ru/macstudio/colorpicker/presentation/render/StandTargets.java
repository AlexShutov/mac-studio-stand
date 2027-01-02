package ru.macstudio.colorpicker.presentation.render;

import java.nio.ByteBuffer;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

/** Все framebuffer'ы и текстуры кадра. Методы — только в потоке GL. */
public final class StandTargets {
    public static final int SHADOW_SIZE = 2048;

    public final int shadowFbo;
    public final int shadowTex;
    public int sceneMsFbo;
    public int sceneMsColor;
    public int sceneMsDepth;
    public int sceneFbo;
    public int sceneTex;
    public int bloomFboA;
    public int bloomTexA;
    public int bloomFboB;
    public int bloomTexB;
    public int bloomFboC;
    public int bloomTexC;
    public int bloomFboD;
    public int bloomTexD;
    public int finalFbo;
    public int finalTex;
    public int postFbo;
    public int postTex;
    public int idFbo;
    public int idTex;
    public int idDepth;
    public int width;
    public int height;

    public StandTargets() {
        shadowTex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, shadowTex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_DEPTH_COMPONENT24, SHADOW_SIZE, SHADOW_SIZE, 0,
                GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL30.GL_COMPARE_REF_TO_TEXTURE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_FUNC, GL11.GL_LEQUAL);
        shadowFbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, shadowFbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, shadowTex, 0);
        GL11.glDrawBuffer(GL11.GL_NONE);
        GL11.glReadBuffer(GL11.GL_NONE);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
    }

    /** Пересоздаёт всё, зависящее от размера. samples: 4 — с MSAA, 0 — без. */
    public void resize(int newWidth, int newHeight, int samples) {
        deleteSceneTargets();
        width = Math.max(16, newWidth);
        height = Math.max(16, newHeight);
        int halfWidth = Math.max(1, width / 2);
        int halfHeight = Math.max(1, height / 2);
        int quarterWidth = Math.max(1, width / 4);
        int quarterHeight = Math.max(1, height / 4);

        sceneMsColor = GL30.glGenRenderbuffers();
        GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, sceneMsColor);
        storage(samples, GL30.GL_RGBA16F, width, height);
        sceneMsDepth = GL30.glGenRenderbuffers();
        GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, sceneMsDepth);
        storage(samples, GL30.GL_DEPTH_COMPONENT24, width, height);
        sceneMsFbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, sceneMsFbo);
        GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL30.GL_RENDERBUFFER,
                sceneMsColor);
        GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_RENDERBUFFER,
                sceneMsDepth);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
        check("sceneMs");

        sceneTex = makeTexture(width, height, GL30.GL_RGBA16F, GL11.GL_LINEAR);
        sceneFbo = makeColorFbo(sceneTex, "scene");
        bloomTexA = makeTexture(halfWidth, halfHeight, GL30.GL_RGBA16F, GL11.GL_LINEAR);
        bloomFboA = makeColorFbo(bloomTexA, "bloomA");
        bloomTexB = makeTexture(halfWidth, halfHeight, GL30.GL_RGBA16F, GL11.GL_LINEAR);
        bloomFboB = makeColorFbo(bloomTexB, "bloomB");
        bloomTexC = makeTexture(quarterWidth, quarterHeight, GL30.GL_RGBA16F, GL11.GL_LINEAR);
        bloomFboC = makeColorFbo(bloomTexC, "bloomC");
        bloomTexD = makeTexture(quarterWidth, quarterHeight, GL30.GL_RGBA16F, GL11.GL_LINEAR);
        bloomFboD = makeColorFbo(bloomTexD, "bloomD");
        finalTex = makeTexture(width, height, GL11.GL_RGBA8, GL11.GL_NEAREST);
        finalFbo = makeColorFbo(finalTex, "final");
        postTex = makeTexture(width, height, GL11.GL_RGBA8, GL11.GL_NEAREST);
        postFbo = makeColorFbo(postTex, "post");

        idTex = makeTexture(width, height, GL11.GL_RGBA8, GL11.GL_NEAREST);
        idFbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, idFbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, idTex, 0);
        idDepth = GL30.glGenRenderbuffers();
        GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, idDepth);
        GL30.glRenderbufferStorage(GL30.GL_RENDERBUFFER, GL30.GL_DEPTH_COMPONENT24, width, height);
        GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_RENDERBUFFER, idDepth);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
        check("id");
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
    }

    public void dispose() {
        deleteSceneTargets();
        GL30.glDeleteFramebuffers(shadowFbo);
        GL11.glDeleteTextures(shadowTex);
    }

    private static void storage(int samples, int format, int w, int h) {
        if (samples > 1) {
            GL30.glRenderbufferStorageMultisample(GL30.GL_RENDERBUFFER, samples, format, w, h);
        } else {
            GL30.glRenderbufferStorage(GL30.GL_RENDERBUFFER, format, w, h);
        }
    }

    private static int makeTexture(int w, int h, int internalFormat, int filter) {
        boolean bytesOnly = internalFormat == GL11.GL_RGBA8;
        int tex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, w, h, 0, GL11.GL_RGBA,
                bytesOnly ? GL11.GL_UNSIGNED_BYTE : GL11.GL_FLOAT, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        return tex;
    }

    private static int makeColorFbo(int tex, String name) {
        int fbo = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, tex, 0);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
        check(name);
        return fbo;
    }

    private static void check(String name) {
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("FBO " + name + " incomplete: 0x" + Integer.toHexString(status));
        }
    }

    private void deleteSceneTargets() {
        if (sceneMsFbo == 0) {
            return;
        }
        GL30.glDeleteFramebuffers(sceneMsFbo);
        GL30.glDeleteFramebuffers(sceneFbo);
        GL30.glDeleteFramebuffers(bloomFboA);
        GL30.glDeleteFramebuffers(bloomFboB);
        GL30.glDeleteFramebuffers(bloomFboC);
        GL30.glDeleteFramebuffers(bloomFboD);
        GL30.glDeleteFramebuffers(finalFbo);
        GL30.glDeleteFramebuffers(postFbo);
        GL30.glDeleteFramebuffers(idFbo);
        GL30.glDeleteRenderbuffers(sceneMsColor);
        GL30.glDeleteRenderbuffers(sceneMsDepth);
        GL30.glDeleteRenderbuffers(idDepth);
        GL11.glDeleteTextures(sceneTex);
        GL11.glDeleteTextures(bloomTexA);
        GL11.glDeleteTextures(bloomTexB);
        GL11.glDeleteTextures(bloomTexC);
        GL11.glDeleteTextures(bloomTexD);
        GL11.glDeleteTextures(finalTex);
        GL11.glDeleteTextures(postTex);
        GL11.glDeleteTextures(idTex);
        sceneMsFbo = 0;
        postFbo = 0;
        postTex = 0;
    }
}
