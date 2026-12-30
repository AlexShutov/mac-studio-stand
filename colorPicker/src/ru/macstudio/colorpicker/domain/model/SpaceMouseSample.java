package ru.macstudio.colorpicker.domain.model;

/** Неизменяемый отсчёт SpaceMouse: шесть осей в [−1, 1], маска двух кнопок и время в наносекундах. */
public final class SpaceMouseSample {
    private final long nanos;
    private final float x;
    private final float y;
    private final float z;
    private final float pitch;
    private final float roll;
    private final float yaw;
    private final int buttons;

    public SpaceMouseSample(long nanos, float x, float y, float z, float pitch, float roll, float yaw, int buttons) {
        this.nanos = nanos;
        this.x = clamp(x);
        this.y = clamp(y);
        this.z = clamp(z);
        this.pitch = clamp(pitch);
        this.roll = clamp(roll);
        this.yaw = clamp(yaw);
        this.buttons = buttons & 0x03;
    }

    /** Нулевой отсчёт: все оси и кнопки в покое. */
    public static SpaceMouseSample zero(long nanos) {
        return new SpaceMouseSample(nanos, 0f, 0f, 0f, 0f, 0f, 0f, 0);
    }

    public long nanos() {
        return nanos;
    }

    public float x() {
        return x;
    }

    public float y() {
        return y;
    }

    public float z() {
        return z;
    }

    public float pitch() {
        return pitch;
    }

    public float roll() {
        return roll;
    }

    public float yaw() {
        return yaw;
    }

    public int buttons() {
        return buttons;
    }

    private static float clamp(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            return 0f;
        }
        return Math.max(-1f, Math.min(1f, value));
    }
}
