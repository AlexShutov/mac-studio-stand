package ru.macstudio.colorpicker.presentation.controller;

/** Чистая математика камеры (мир: Y — вверх, миллиметры). Матрицы column-major, как в OpenGL. */
public final class StandCamera {
    public static final float[] UP = {0f, 1f, 0f};
    public static final float NEAR = 10f;
    public static final float FAR = 4000f;

    private StandCamera() {
    }

    public static float[] add(float[] a, float[] b) {
        return new float[] {a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }

    public static float[] subtract(float[] a, float[] b) {
        return new float[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    public static float[] scale(float[] a, float k) {
        return new float[] {a[0] * k, a[1] * k, a[2] * k};
    }

    public static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    public static float[] cross(float[] a, float[] b) {
        return new float[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    public static float[] normalize(float[] a) {
        float length = (float) Math.sqrt(dot(a, a));
        return length < 1e-6f ? new float[] {0f, 0f, 0f} : scale(a, 1f / length);
    }

    public static float[] center(float[] min, float[] max) {
        return new float[] {(min[0] + max[0]) * 0.5f, (min[1] + max[1]) * 0.5f, (min[2] + max[2]) * 0.5f};
    }

    /** Цель камеры по позе: центр модели плюс панорама позы. */
    public static float[] target(float[] center, StandOrbitPose pose) {
        return add(center, pose.pan());
    }

    /** Глаз камеры по позе: цель + направление back × дистанция; «вверх» берётся из позы. */
    public static float[] eye(StandOrbitPose pose, float[] center, float distance) {
        return add(target(center, pose), scale(pose.back(), distance));
    }

    public static float[] lookAt(float[] eye, float[] center, float[] up) {
        float[] f = normalize(subtract(center, eye));
        float[] s = normalize(cross(f, up));
        float[] u = cross(s, f);
        return new float[] {
                s[0], u[0], -f[0], 0f,
                s[1], u[1], -f[1], 0f,
                s[2], u[2], -f[2], 0f,
                -dot(s, eye), -dot(u, eye), dot(f, eye), 1f};
    }

    public static float[] perspective(float fovYDeg, float aspect, float near, float far) {
        float f = (float) (1.0 / Math.tan(Math.toRadians(fovYDeg) / 2.0));
        float[] m = new float[16];
        m[0] = f / aspect;
        m[5] = f;
        m[10] = (far + near) / (near - far);
        m[11] = -1f;
        m[14] = 2f * far * near / (near - far);
        return m;
    }

    public static float[] ortho(float left, float right, float bottom, float top, float near, float far) {
        float[] m = new float[16];
        m[0] = 2f / (right - left);
        m[5] = 2f / (top - bottom);
        m[10] = -2f / (far - near);
        m[12] = -(right + left) / (right - left);
        m[13] = -(top + bottom) / (top - bottom);
        m[14] = -(far + near) / (far - near);
        m[15] = 1f;
        return m;
    }

    /** Произведение a·b (матрица b применяется к точке первой). */
    public static float[] multiply(float[] a, float[] b) {
        float[] r = new float[16];
        for (int column = 0; column < 4; column++) {
            for (int row = 0; row < 4; row++) {
                float sum = 0f;
                for (int k = 0; k < 4; k++) {
                    sum += a[k * 4 + row] * b[column * 4 + k];
                }
                r[column * 4 + row] = sum;
            }
        }
        return r;
    }

    /** Вид×проекция по позе: «вверх» берётся из позы, цель — центр модели плюс панорама. */
    public static float[] viewProj(StandOrbitPose pose, float[] center, float distance, float fovYDeg, float aspect) {
        float[] target = target(center, pose);
        return multiply(perspective(fovYDeg, aspect, NEAR, FAR),
                lookAt(eye(pose, center, distance), target, pose.up()));
    }

    /**
     * Дистанция по описанной сфере габарита (R), независимая от ракурса: модель не «дышит» при вращении
     * и проходе через полюс. Самое узкое поле кадра — снизу 15% (там панель кнопок), по бокам 17.5%.
     */
    public static float fitDistance(float[] min, float[] max, float fovYDeg, float aspect) {
        float sphere = radius(min, max);
        double tanV = Math.tan(Math.toRadians(fovYDeg) / 2.0);
        double tanH = tanV * Math.max(1e-3, aspect);
        double vertical = sphere / (0.70 * tanV);
        double horizontal = sphere / (0.65 * tanH);
        return (float) Math.max(sphere * 1.05f, Math.max(vertical, horizontal));
    }

    /**
     * Дистанция фиксированного пиксельного масштаба относительно опорного кадра: модель занимает
     * одинаковое число пикселей независимо от размера кадра. Пиксельный масштаб ∝ height / distance.
     */
    public static float fixedScaleDistance(float[] min, float[] max, float fovYDeg, int height,
                                           int referenceWidth, int referenceHeight) {
        float refAspect = (float) referenceWidth / (float) Math.max(1, referenceHeight);
        float baseReference = fitDistance(min, max, fovYDeg, refAspect);
        float heightScale = (float) Math.max(1, height) / (float) Math.max(1, referenceHeight);
        return baseReference * heightScale;
    }

    /** Радиус описанной сферы габарита вокруг его центра: половина диагонали коробки. */
    public static float radius(float[] min, float[] max) {
        float dx = max[0] - min[0];
        float dy = max[1] - min[1];
        float dz = max[2] - min[2];
        return 0.5f * (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Точка (x, y, z, 1) в clip-координатах: {x, y, z, w}. */
    public static float[] transformPoint(float[] m, float[] p) {
        float[] v = {p[0], p[1], p[2], 1f};
        float[] r = new float[4];
        for (int row = 0; row < 4; row++) {
            for (int k = 0; k < 4; k++) {
                r[row] += m[k * 4 + row] * v[k];
            }
        }
        return r;
    }
}
