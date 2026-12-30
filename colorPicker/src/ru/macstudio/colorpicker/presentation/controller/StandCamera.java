package ru.macstudio.colorpicker.presentation.controller;

/** Чистая математика камеры (мир: Y — вверх, миллиметры). Матрицы column-major, как в OpenGL. */
public final class StandCamera {
    public static final float[] UP = {0f, 1f, 0f};
    public static final float NEAR = 10f;
    public static final float FAR = 4000f;
    /** Синтетический стол-диск визуализации (совпадает с StandOverlayMesh): радиус и высота в мм. */
    public static final float TABLE_RADIUS = 360f;
    public static final float TABLE_Y = -7.2f;
    /** Поле до края кадра по бокам и сверху при крупном плане (4%). */
    public static final float VIEW_FILL_MARGIN = 0.04f;
    /** Нижнее поле кадра: полоса кнопок лежит поверх, поэтому внизу запас 8%. */
    public static final float VIEW_FILL_MARGIN_BOTTOM = 0.08f;
    /** Запас свечения снизу за габарит модели, мм. */
    public static final float GLOW_MARGIN_MM = 55f;
    /** Доля стола от кольца свечения до радиуса стола для дуги полутени. */
    public static final float SHADOW_FRACTION = 0.5f;
    /** Полуугол дуги полутени вокруг +X, градусы. */
    public static final float SHADOW_ARC_DEG = 36f;
    /** Шагов дуги полутени (точек на одну больше). */
    public static final int SHADOW_ARC_STEPS = 12;
    /** Точек кольца свечения вокруг центра стола. */
    public static final int GLOW_RING_SAMPLES = 96;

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

    /** Радиус кольца свечения снизу вокруг центра стола: край габарита по X/Z плюс запас свечения. */
    public static float glowRadius(float[] min, float[] max) {
        float extent = Math.max(Math.max(Math.abs(min[0]), Math.abs(max[0])),
                Math.max(Math.abs(min[2]), Math.abs(max[2])));
        return extent + GLOW_MARGIN_MM;
    }

    /** Радиус дуги полутени-стола между кольцом свечения и краем стола (доля SHADOW_FRACTION). */
    public static float shadowRadius(float[] min, float[] max) {
        float glow = glowRadius(min, max);
        return glow + (TABLE_RADIUS - glow) * SHADOW_FRACTION;
    }

    /**
     * Крупный план интерактивной вьюшки: минимальная дистанция камеры при данном аспекте,
     * при которой габарит модели, кольцо свечения снизу {@link #glowRadius} и дуга полутени-стола
     * {@link #shadowRadius} (±{@link #SHADOW_ARC_DEG}° вокруг +X) помещаются в кадр с полем
     * {@link #VIEW_FILL_MARGIN} по бокам и сверху и {@link #VIEW_FILL_MARGIN_BOTTOM} снизу.
     * Проекция изотропна (аспект один для X и Y), поэтому пиксельный масштаб одинаков по
     * горизонтали и вертикали; на узких кадрах нижняя граница полутени задаёт дистанцию,
     * на высоком кадре — бока кольца.
     */
    /** Аспект, при котором горизонтальные ограничения уже пренебрежимо малы (базовая дистанция кадра). */
    private static final float WIDE_FILL_ASPECT = 64f;
    /** Допуск совпадения дистанции с базовой при поиске порога аспекта, мм. */
    private static final float FILL_ASPECT_TOLERANCE = 1e-3f;

    /**
     * Базовая дистанция крупного плана без горизонтального ограничения: её задаёт нижнее поле
     * кадра (и вертикальные ограничения). При высоте выше порога ширина ограничивает сильнее,
     * и пиксельный масштаб модели фиксируется.
     */
    public static float fillBaseDistance(float[] min, float[] max, float fovYDeg) {
        return fillDistance(min, max, fovYDeg, WIDE_FILL_ASPECT);
    }

    /**
     * Порог отношения width/height, выше которого кадр ограничен по горизонтали: дистанция
     * равна базовой и пиксельный масштаб модели постоянен при изменении высоты.
     */
    public static float fillUnscaledAspect(float[] min, float[] max, float fovYDeg) {
        float base = fillBaseDistance(min, max, fovYDeg);
        float low = 0.05f;
        float high = WIDE_FILL_ASPECT;
        for (int i = 0; i < 40; i++) {
            float mid = (low + high) * 0.5f;
            float distance = fillDistance(min, max, fovYDeg, mid);
            if (distance <= base + FILL_ASPECT_TOLERANCE) {
                high = mid;
            } else {
                low = mid;
            }
        }
        return high;
    }

    /**
     * Высота начала масштабирования модели при заданной ширине кадра (px, вверх):
     * при высоте не меньше порога пиксельный масштаб модели постоянен и равен масштабу,
     * ограниченному шириной; ниже порога модель масштабируется пропорционально высоте.
     */
    public static int unscaledHeightForWidth(float[] min, float[] max, float fovYDeg, int width) {
        if (width <= 0) {
            return 0;
        }
        float aspect = fillUnscaledAspect(min, max, fovYDeg);
        return (int) Math.ceil(width / aspect);
    }

    /**
     * Нормированный масштаб модели по кадру width×height: 1 при высоте не меньше порога
     * (масштаб постоянен), ниже порога — height / порог (пропорциональное уменьшение).
     */
    public static float fillScale(float[] min, float[] max, float fovYDeg, int width, int height) {
        int threshold = unscaledHeightForWidth(min, max, fovYDeg, width);
        if (threshold <= 0 || height <= 0) {
            return 0f;
        }
        return Math.min(1f, height / (float) threshold);
    }

    /**
     * Дистанция камеры крупного плана для кадра width×height по тому же порогу: при высоте
     * не меньше порога растёт линейно с высотой (постоянный пиксельный масштаб модели),
     * ниже порога равна базовой дистанции (модель масштабируется с высотой кадра).
     */
    public static float fillViewDistance(float[] min, float[] max, float fovYDeg, int width, int height) {
        float base = fillBaseDistance(min, max, fovYDeg);
        int threshold = unscaledHeightForWidth(min, max, fovYDeg, width);
        if (threshold <= 0 || height <= threshold) {
            return base;
        }
        return base * height / (float) threshold;
    }

    public static float fillDistance(float[] min, float[] max, float fovYDeg, float aspect) {
        float[] center = center(min, max);
        StandOrbitPose pose = StandOrbitPose.canonical();
        float[][] samples = fillSamples(min, max);
        float sceneRadius = 0f;
        for (float[] p : samples) {
            float dx = p[0] - center[0];
            float dy = p[1] - center[1];
            float dz = p[2] - center[2];
            sceneRadius = Math.max(sceneRadius, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
        }
        float low = Math.max(radius(min, max), sceneRadius) * 1.05f;
        float high = Math.max(low * 2f, 1000f);
        while (!fillFits(pose, center, samples, fovYDeg, aspect, high) && high < 100000f) {
            high *= 2f;
        }
        for (int i = 0; i < 48; i++) {
            float mid = (low + high) * 0.5f;
            if (fillFits(pose, center, samples, fovYDeg, aspect, mid)) {
                high = mid;
            } else {
                low = mid;
            }
        }
        return high;
    }

    /**
     * Сэмплы крупного плана: 8 углов габарита; кольцо {@link #glowRadius} на {@link #TABLE_Y}
     * вокруг начала координат (центр стола); дуга {@link #shadowRadius} на {@link #TABLE_Y}
     * углами −{@link #SHADOW_ARC_DEG}°…+{@link #SHADOW_ARC_DEG}° вокруг +X (горизонтальная
     * проекция back канонической позы), шаг 6° — 13 точек.
     */
    public static float[][] fillSamples(float[] min, float[] max) {
        float glow = glowRadius(min, max);
        float shadow = shadowRadius(min, max);
        float[][] samples = new float[8 + GLOW_RING_SAMPLES + SHADOW_ARC_STEPS + 1][];
        int index = 0;
        for (int ix = 0; ix < 2; ix++) {
            for (int iy = 0; iy < 2; iy++) {
                for (int iz = 0; iz < 2; iz++) {
                    samples[index++] = new float[] {ix == 0 ? min[0] : max[0], iy == 0 ? min[1] : max[1],
                            iz == 0 ? min[2] : max[2]};
                }
            }
        }
        for (int k = 0; k < GLOW_RING_SAMPLES; k++) {
            double angle = Math.PI * 2.0 * k / GLOW_RING_SAMPLES;
            samples[index++] = new float[] {(float) (Math.cos(angle) * glow), TABLE_Y,
                    (float) (Math.sin(angle) * glow)};
        }
        double stepDeg = 2.0 * SHADOW_ARC_DEG / SHADOW_ARC_STEPS;
        for (int k = 0; k <= SHADOW_ARC_STEPS; k++) {
            double radians = Math.toRadians(-SHADOW_ARC_DEG + k * stepDeg);
            samples[index++] = new float[] {(float) (Math.cos(radians) * shadow), TABLE_Y,
                    (float) (Math.sin(radians) * shadow)};
        }
        return samples;
    }

    private static boolean fillFits(StandOrbitPose pose, float[] center, float[][] samples, float fovYDeg,
                                    float aspect, float distance) {
        float[] viewProj = viewProj(pose, center, distance, fovYDeg, aspect);
        float limitX = 1f - 2f * VIEW_FILL_MARGIN;
        float limitTop = 1f - 2f * VIEW_FILL_MARGIN;
        float limitBottom = -(1f - 2f * VIEW_FILL_MARGIN_BOTTOM);
        for (float[] p : samples) {
            float[] clip = transformPoint(viewProj, p);
            if (clip[3] <= 1e-5f) {
                return false;
            }
            float ndcX = clip[0] / clip[3];
            float ndcY = clip[1] / clip[3];
            if (Math.abs(ndcX) > limitX || ndcY > limitTop || ndcY < limitBottom) {
                return false;
            }
        }
        return true;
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
