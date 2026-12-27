package ru.macstudio.colorpicker.presentation.controller;

import ru.macstudio.colorpicker.domain.model.SpaceMouseSample;

/**
 * Чистое преобразование отсчёта SpaceMouse в команду Manipulate: мёртвая зона 0,08 с перенормировкой,
 * кубическая характеристика, сглаживание ~70 мс, dt ≤ 0,05 с; отсчёты старше 150 мс считаются нулём.
 * Модель следует за «шариком», как при перетаскивании мышью; физические знаки осей проверяются пробой.
 */
public final class SpaceMouseMapper {
    public static final float DEAD_ZONE = 0.08f;
    public static final float SMOOTH_TAU_S = 0.07f;
    public static final float MAX_DT_S = 0.05f;
    public static final long STALE_NANOS = 150_000_000L;
    public static final float MAX_ORBIT_DEG_PER_S = 90f;
    public static final float MAX_ROLL_DEG_PER_S = 90f;
    public static final float MAX_PAN_MM_PER_S = 250f;
    public static final float MAX_ZOOM_LOG_PER_S = 1.5f;

    private float smoothX;
    private float smoothY;
    private float smoothZ;
    private float smoothPitch;
    private float smoothRoll;
    private float smoothYaw;

    /** Мёртвая зона с перенормировкой остатка и кубическая характеристика; знак сохраняется. */
    public static float shape(float raw) {
        float value = Math.max(-1f, Math.min(1f, Float.isFinite(raw) ? raw : 0f));
        float magnitude = Math.abs(value);
        if (magnitude <= DEAD_ZONE) {
            return 0f;
        }
        float renorm = (magnitude - DEAD_ZONE) / (1f - DEAD_ZONE);
        float cubic = renorm * renorm * renorm;
        return value < 0f ? -cubic : cubic;
    }

    /** Шаг сглаживания и перевода осей в Manipulate; нулевой/устаревший отсчёт даёт затухание к нулю. */
    public StandCommand.Manipulate step(SpaceMouseSample sample, long nowNanos, float dtSeconds) {
        float dt = Float.isFinite(dtSeconds) ? Math.max(0f, Math.min(MAX_DT_S, dtSeconds)) : 0f;
        boolean active = sample != null && nowNanos - sample.nanos() <= STALE_NANOS;
        float targetX = active ? shape(sample.x()) : 0f;
        float targetY = active ? shape(sample.y()) : 0f;
        float targetZ = active ? shape(sample.z()) : 0f;
        float targetPitch = active ? shape(sample.pitch()) : 0f;
        float targetRoll = active ? shape(sample.roll()) : 0f;
        float targetYaw = active ? shape(sample.yaw()) : 0f;
        float alpha = dt <= 0f ? 0f : 1f - (float) Math.exp(-dt / SMOOTH_TAU_S);
        smoothX = approach(smoothX, targetX, alpha);
        smoothY = approach(smoothY, targetY, alpha);
        smoothZ = approach(smoothZ, targetZ, alpha);
        smoothPitch = approach(smoothPitch, targetPitch, alpha);
        smoothRoll = approach(smoothRoll, targetRoll, alpha);
        smoothYaw = approach(smoothYaw, targetYaw, alpha);

        // Таблица осей: x/y — панорама экрана, z — лог-зум, pitch — орбита по вертикали,
        // roll — орбита по горизонтали, yaw — скручивание вокруг взгляда (roll камеры).
        float orbitRightDeg = clean(-smoothRoll * MAX_ORBIT_DEG_PER_S * dt);
        float orbitUpDeg = clean(-smoothPitch * MAX_ORBIT_DEG_PER_S * dt);
        float rollDeg = clean(smoothYaw * MAX_ROLL_DEG_PER_S * dt);
        float panRightMm = clean(-smoothX * MAX_PAN_MM_PER_S * dt);
        float panUpMm = clean(-smoothY * MAX_PAN_MM_PER_S * dt);
        float zoomLog = clean(-smoothZ * MAX_ZOOM_LOG_PER_S * dt);
        if (tiny(orbitRightDeg) && tiny(orbitUpDeg) && tiny(rollDeg)
                && tiny(panRightMm) && tiny(panUpMm) && tiny(zoomLog)) {
            return new StandCommand.Manipulate(0f, 0f, 0f, 0f, 0f, 0f);
        }
        return new StandCommand.Manipulate(orbitRightDeg, orbitUpDeg, rollDeg, panRightMm, panUpMm, zoomLog);
    }

    /** Сброс сглаженного состояния (потеря фокуса окна визуализации). */
    public void reset() {
        smoothX = 0f;
        smoothY = 0f;
        smoothZ = 0f;
        smoothPitch = 0f;
        smoothRoll = 0f;
        smoothYaw = 0f;
    }

    private static float approach(float current, float target, float alpha) {
        float next = current + (target - current) * alpha;
        return Math.abs(next) < 1e-4f ? 0f : next;
    }

    private static boolean tiny(float value) {
        return Math.abs(value) < 1e-5f;
    }

    private static float clean(float value) {
        return value == 0f ? 0f : value;
    }
}
