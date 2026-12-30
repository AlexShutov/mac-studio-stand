package ru.macstudio.colorpicker.presentation.controller;

/**
 * Неизменяемая поза камеры визуализации: ортонормированный базис (right, up, back — направление
 * от цели к глазу), панорама цели в мировых координатах и логарифмический зум.
 * Ориентация нормализуется после каждого умножения; ограничений по широте нет.
 */
public final class StandOrbitPose {
    public static final float CANONICAL_YAW_DEG = 0f;
    public static final float CANONICAL_PITCH_DEG = 15f;
    public static final float MIN_ZOOM = 0.45f;
    public static final float MAX_ZOOM = 2.5f;
    public static final float MAX_PAN_MM = 80f;
    private static final float[] WORLD_Y = {0f, 1f, 0f};

    private final float[] right;
    private final float[] up;
    private final float[] back;
    private final float[] pan;
    private final float zoom;

    private StandOrbitPose(float[] right, float[] up, float[] back, float[] pan, float zoom) {
        float[] b = normalize(back);
        float[] r = normalize(cross(up, b));
        float[] u = normalize(cross(b, r));
        this.right = r;
        this.up = u;
        this.back = b;
        this.pan = pan == null ? new float[3] : new float[] {pan[0], pan[1], pan[2]};
        this.zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom));
    }

    /** Канонический вид: yaw 0°, pitch 15°, roll 0, зум 1, панорама 0. */
    public static StandOrbitPose canonical() {
        return fromYawPitchRoll(CANONICAL_YAW_DEG, CANONICAL_PITCH_DEG, 0f);
    }

    /** Поза по углам: yaw (0° — камера со стороны +X), pitch (подъём), roll (крен вокруг взгляда). */
    public static StandOrbitPose fromYawPitchRoll(float yawDeg, float pitchDeg, float rollDeg) {
        double y = Math.toRadians(yawDeg);
        double p = Math.toRadians(pitchDeg);
        double cp = Math.cos(p);
        double sp = Math.sin(p);
        double cy = Math.cos(y);
        double sy = Math.sin(y);
        float[] back = {(float) (cp * cy), (float) sp, (float) (cp * sy)};
        float[] right = {(float) sy, 0f, (float) -cy};
        float[] forward = {-back[0], -back[1], -back[2]};
        float[] up = cross(right, forward);
        StandOrbitPose base = new StandOrbitPose(right, up, back, null, 1f);
        return rollDeg == 0f ? base : base.roll(rollDeg);
    }

    /** Орбита вокруг осей экрана: положительное смещение двигает камеру вправо/вверх по экрану. */
    public StandOrbitPose orbitScreen(float dRightDeg, float dUpDeg) {
        if (dRightDeg == 0f && dUpDeg == 0f) {
            return this;
        }
        float[] r = right.clone();
        float[] u = up.clone();
        float[] b = back.clone();
        if (dRightDeg != 0f) {
            float[] axis = u.clone();
            double a = Math.toRadians(dRightDeg);
            r = rotate(r, axis, a);
            b = rotate(b, axis, a);
        }
        if (dUpDeg != 0f) {
            float[] axis = r.clone();
            double a = Math.toRadians(-dUpDeg);
            u = rotate(u, axis, a);
            b = rotate(b, axis, a);
        }
        return new StandOrbitPose(r, u, b, pan, zoom);
    }

    /** Крен камеры вокруг оси взгляда. */
    public StandOrbitPose roll(float dDeg) {
        if (dDeg == 0f) {
            return this;
        }
        float[] axis = back.clone();
        double a = Math.toRadians(dDeg);
        float[] r = rotate(right, axis, a);
        float[] u = rotate(up, axis, a);
        return new StandOrbitPose(r, u, back, pan, zoom);
    }

    /** Авто-вращение вокруг мировой оси Y (сохраняет крен относительно кадра). */
    public StandOrbitPose yawWorld(float dDeg) {
        if (dDeg == 0f) {
            return this;
        }
        float[] axis = WORLD_Y.clone();
        double a = Math.toRadians(-dDeg);
        float[] r = rotate(right, axis, a);
        float[] u = rotate(up, axis, a);
        float[] b = rotate(back, axis, a);
        return new StandOrbitPose(r, u, b, pan, zoom);
    }

    /** Панорама цели в плоскости экрана (мм); сдвиг цели ограничен {@link #MAX_PAN_MM}. */
    public StandOrbitPose panScreen(float dRightMm, float dUpMm) {
        if (dRightMm == 0f && dUpMm == 0f) {
            return this;
        }
        float[] next = {
                pan[0] + right[0] * dRightMm + up[0] * dUpMm,
                pan[1] + right[1] * dRightMm + up[1] * dUpMm,
                pan[2] + right[2] * dRightMm + up[2] * dUpMm};
        float length = (float) Math.sqrt(dot(next, next));
        if (length > MAX_PAN_MM) {
            float k = MAX_PAN_MM / length;
            next[0] *= k;
            next[1] *= k;
            next[2] *= k;
        }
        return new StandOrbitPose(right, up, back, next, zoom);
    }

    /** Логарифмический зум: множитель дистанции умножается на e^logFactor и зажат в [0.45; 2.5]. */
    public StandOrbitPose zoom(float logFactor) {
        if (logFactor == 0f) {
            return this;
        }
        float next = (float) (zoom * Math.exp(logFactor));
        return new StandOrbitPose(right, up, back, pan, next);
    }

    /** Канонический вид с нулевыми панорамой и зумом. */
    public StandOrbitPose reset() {
        return canonical();
    }

    public float[] right() {
        return right.clone();
    }

    public float[] up() {
        return up.clone();
    }

    public float[] back() {
        return back.clone();
    }

    public float[] pan() {
        return pan.clone();
    }

    public float zoomFactor() {
        return zoom;
    }

    public float panLength() {
        return (float) Math.sqrt(dot(pan, pan));
    }

    /** Приблизительный азимут взгляда для сводки состояния (0..360°). */
    public float yawDeg() {
        float yaw = (float) Math.toDegrees(Math.atan2(back[2], back[0]));
        return yaw < 0f ? yaw + 360f : yaw;
    }

    /** Приблизительный наклон взгляда для сводки состояния (−90..90°). */
    public float pitchDeg() {
        return (float) Math.toDegrees(Math.asin(Math.max(-1f, Math.min(1f, back[1]))));
    }

    private static float[] rotate(float[] v, float[] axis, double angleRad) {
        double c = Math.cos(angleRad);
        double s = Math.sin(angleRad);
        float[] kxv = cross(axis, v);
        float kdv = dot(axis, v);
        float t = (float) ((1.0 - c) * kdv);
        return new float[] {
                (float) (v[0] * c + kxv[0] * s) + axis[0] * t,
                (float) (v[1] * c + kxv[1] * s) + axis[1] * t,
                (float) (v[2] * c + kxv[2] * s) + axis[2] * t};
    }

    private static float[] normalize(float[] a) {
        float length = (float) Math.sqrt(dot(a, a));
        return length < 1e-6f ? new float[] {1f, 0f, 0f} : new float[] {a[0] / length, a[1] / length, a[2] / length};
    }

    private static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static float[] cross(float[] a, float[] b) {
        return new float[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }
}
