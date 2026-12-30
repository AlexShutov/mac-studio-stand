package ru.macstudio.colorpicker.data.input;

/**
 * Чистый разбор HID-отчётов SpaceMouse: современный ресивер C62E/C652 (ID 1 — 13 байт, ID 3 — кнопки)
 * и legacy Logitech 046D (ID 1 — 7 байт переноса, ID 2 — 7 байт вращения). Масштаб 350 и знаки как в
 * Creality Print/OrcaSlicer (`Mouse3DController::handle_packet_translation/rotation`): перенос
 * (−X, +Y, +Z), вращение (+Rx, +Ry, +Rz); X — вправо, Y — зум, Z — вверх экрана.
 */
public final class SpaceMouseReportParser {
    public static final float SCALE = 350f;
    public static final int VENDOR_3DCONNEXION = 0x256F;
    public static final int VENDOR_LOGITECH = 0x046D;

    /** Разобранный отчёт; отсутствующие поля равны NaN или нулю по смыслу флагов. */
    public record Report(int reportId, boolean hasAxes, boolean hasButtons, boolean legacyPartial,
                         float x, float y, float z, float pitch, float roll, float yaw, int buttons) {
    }

    private SpaceMouseReportParser() {
    }

    /** Разбор сырого отчёта; неподдерживаемые ID и короткие отчёты дают пустой результат. */
    public static Report parse(byte[] raw) {
        if (raw == null || raw.length < 1) {
            return none();
        }
        int id = raw[0] & 0xFF;
        if (id == 1) {
            if (raw.length >= 13) {
                float x = -axis(raw, 1);
                float y = axis(raw, 3);
                float z = axis(raw, 5);
                float pitch = axis(raw, 7);
                float roll = axis(raw, 9);
                float yaw = axis(raw, 11);
                return new Report(1, true, false, false, clamp(x), clamp(y), clamp(z),
                        clamp(pitch), clamp(roll), clamp(yaw), 0);
            }
            if (raw.length >= 7) {
                float x = clamp(-axis(raw, 1));
                float y = clamp(axis(raw, 3));
                float z = clamp(axis(raw, 5));
                return new Report(1, true, false, true, x, y, z, Float.NaN, Float.NaN, Float.NaN, 0);
            }
            return none();
        }
        if (id == 2 && raw.length >= 7) {
            float pitch = clamp(axis(raw, 1));
            float roll = clamp(axis(raw, 3));
            float yaw = clamp(axis(raw, 5));
            return new Report(2, true, false, true, Float.NaN, Float.NaN, Float.NaN, pitch, roll, yaw, 0);
        }
        if (id == 3 && raw.length >= 2) {
            return new Report(3, false, true, false, Float.NaN, Float.NaN, Float.NaN,
                    Float.NaN, Float.NaN, Float.NaN, raw[1] & 0x03);
        }
        return none();
    }

    /** Переход кнопок 0→1: нажатие при первом отчёте, удержание не повторяется. */
    public static int pressedEdges(int previousMask, int currentMask) {
        return (currentMask & ~previousMask) & 0x03;
    }

    /** Фильтр устройства по VID (256F или legacy 046D), usage page 1 и usage 8. */
    public static boolean supportedDevice(int vendorId, int usagePage, int usage) {
        return (vendorId == VENDOR_3DCONNEXION || vendorId == VENDOR_LOGITECH)
                && usagePage == 1 && usage == 8;
    }

    /** Знаковое little-endian int16 из отчёта (сырое значение до деления на масштаб). */
    public static int rawInt16(byte[] raw, int offset) {
        if (raw == null || offset < 0 || offset + 1 >= raw.length) {
            return 0;
        }
        return (short) ((raw[offset] & 0xFF) | ((raw[offset + 1] & 0xFF) << 8));
    }

    private static float axis(byte[] raw, int offset) {
        return rawInt16(raw, offset) / SCALE;
    }

    private static float clamp(float value) {
        return Math.max(-1f, Math.min(1f, value));
    }

    private static Report none() {
        return new Report(-1, false, false, false, Float.NaN, Float.NaN, Float.NaN,
                Float.NaN, Float.NaN, Float.NaN, 0);
    }
}
