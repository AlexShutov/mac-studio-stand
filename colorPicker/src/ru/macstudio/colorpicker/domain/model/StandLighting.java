package ru.macstudio.colorpicker.domain.model;

/**
 * Пространственные данные света подставки из ассета MCS1 v2: точечные LED окон и знаков,
 * контур ленты нижней подсветки и поканальная нормализация поля свечения.
 * Для ассета v1 используется {@link #empty()} — равномерный запасной режим.
 */
public final class StandLighting {
    public static final int WINDOW_COUNT = 44;
    public static final int SIGN_COUNT = 4;
    public static final int SIGN_LED_COUNT = 96;
    public static final int RIBBON_STATION_COUNT = 96;
    public static final int NORMALIZED_COUNT = WINDOW_COUNT + SIGN_COUNT;

    /** Позиции LED окон в координатах рендера: 44 точки по 3 float (окно N = индекс N−1). */
    public final float[] windowLeds;
    /** Позиции LED знаков в координатах рендера: 96 точек по 3 float. */
    public final float[] signLeds;
    /** Начала групп LED знаков (∞, ∯, ∇², ∂) в буфере signLeds. */
    public final int[] signStarts;
    /** Число LED в группах знаков (23, 29, 22, 22). */
    public final int[] signCounts;
    /** Точки станций ленты в координатах рендера: 96 по 3 float. */
    public final float[] ribbonPoints;
    /** Касательные станций ленты (единичные, горизонтальные): 96 по 3 float. */
    public final float[] ribbonTangents;
    /** Нормали станций ленты (наружу и вниз): 96 по 3 float. */
    public final float[] ribbonNormals;
    /** Поканальные коэффициенты усиления RGB: 48 троек (окна 1..44, затем знаки ∞, ∯, ∇², ∂). */
    public final float[] gains;
    /** Контраст поля K = пик/медиана: 48 значений в порядке gains. */
    public final float[] contrast;

    private static final StandLighting EMPTY = new StandLighting(new float[0], new float[0], new int[0],
            new int[0], new float[0], new float[0], new float[0], new float[0], new float[0]);

    public StandLighting(float[] windowLeds, float[] signLeds, int[] signStarts, int[] signCounts,
                         float[] ribbonPoints, float[] ribbonTangents, float[] ribbonNormals,
                         float[] gains, float[] contrast) {
        if (windowLeds == null || signLeds == null || signStarts == null || signCounts == null
                || ribbonPoints == null || ribbonTangents == null || ribbonNormals == null
                || gains == null || contrast == null) {
            throw new IllegalArgumentException("Массивы освещения не заданы");
        }
        boolean empty = windowLeds.length == 0;
        if (empty) {
            if (signLeds.length != 0 || signStarts.length != 0 || signCounts.length != 0
                    || ribbonPoints.length != 0 || ribbonTangents.length != 0 || ribbonNormals.length != 0
                    || gains.length != 0 || contrast.length != 0) {
                throw new IllegalArgumentException("Частично пустой блок освещения");
            }
        } else {
            requireLength(windowLeds, WINDOW_COUNT * 3, "windowLeds");
            requireLength(signLeds, SIGN_LED_COUNT * 3, "signLeds");
            requireLength(signStarts, SIGN_COUNT, "signStarts");
            requireLength(signCounts, SIGN_COUNT, "signCounts");
            requireLength(ribbonPoints, RIBBON_STATION_COUNT * 3, "ribbonPoints");
            requireLength(ribbonTangents, RIBBON_STATION_COUNT * 3, "ribbonTangents");
            requireLength(ribbonNormals, RIBBON_STATION_COUNT * 3, "ribbonNormals");
            requireLength(gains, NORMALIZED_COUNT * 3, "gains");
            requireLength(contrast, NORMALIZED_COUNT, "contrast");
            for (int sign = 0; sign < SIGN_COUNT; sign++) {
                if (signStarts[sign] < 0 || signCounts[sign] < 0
                        || signStarts[sign] + signCounts[sign] > SIGN_LED_COUNT) {
                    throw new IllegalArgumentException("Группа знаков вне буфера LED: " + sign);
                }
            }
        }
        this.windowLeds = windowLeds.clone();
        this.signLeds = signLeds.clone();
        this.signStarts = signStarts.clone();
        this.signCounts = signCounts.clone();
        this.ribbonPoints = ribbonPoints.clone();
        this.ribbonTangents = ribbonTangents.clone();
        this.ribbonNormals = ribbonNormals.clone();
        this.gains = gains.clone();
        this.contrast = contrast.clone();
    }

    /** Пустой блок освещения (ассет v1 или тестовая геометрия). */
    public static StandLighting empty() {
        return EMPTY;
    }

    public boolean isEmpty() {
        return windowLeds.length == 0;
    }

    /**
     * Индекс нормализации для id части: окно 2..45 → 0..43, знак 46..49 → 44..47,
     * для прочих частей −1.
     */
    public int gainIndex(int partId) {
        if (partId >= StandGeometry.ID_WINDOW_FIRST && partId <= StandGeometry.ID_WINDOW_LAST) {
            return partId - StandGeometry.ID_WINDOW_FIRST;
        }
        if (partId >= StandGeometry.ID_SIGN_FIRST && partId <= StandGeometry.ID_SIGN_LAST) {
            return WINDOW_COUNT + partId - StandGeometry.ID_SIGN_FIRST;
        }
        return -1;
    }

    private static void requireLength(float[] array, int expected, String name) {
        if (array.length != expected) {
            throw new IllegalArgumentException("Длина " + name + " не совпадает с форматом: " + array.length);
        }
    }

    private static void requireLength(int[] array, int expected, String name) {
        if (array.length != expected) {
            throw new IllegalArgumentException("Длина " + name + " не совпадает с форматом: " + array.length);
        }
    }
}
