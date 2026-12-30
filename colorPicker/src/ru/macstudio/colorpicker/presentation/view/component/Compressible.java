package ru.macstudio.colorpicker.presentation.view.component;

/**
 * Протокол сжимаемости вьюхи вдоль оси: вьюха знает только свои шаги деградации и отдаёт их
 * оркестратору ({@link AdaptiveColumnPanel}/{@link AdaptiveColumnLayout}), не зная соседей,
 * политику и контейнер.
 */
public interface Compressible {
    enum Axis { HORIZONTAL, VERTICAL }

    /** Свободный запас вдоль оси при текущем размере вьюхи (px ≥ 0): отдаётся без деградации. */
    int freeReserve(Axis axis);

    /** Сколько пикселей освободит следующий шаг деградации вдоль оси; 0 — шагов больше нет. */
    int nextStepRelease(Axis axis);

    /** Применяет следующий шаг деградации вдоль оси; возвращает освобождённые пиксели (0 — шага нет). */
    int applyNextStep(Axis axis);

    /** Отменяет последний применённый шаг вдоль оси; возвращает занятые пиксели (0 — отменять нечего). */
    int restoreStep(Axis axis);

    /** Сбрасывает все шаги деградации вдоль оси к полному состоянию; возвращает занятые пиксели. */
    default int reset(Axis axis) {
        int restored = 0;
        while (isDegraded(axis)) {
            int px = restoreStep(axis);
            if (px <= 0) {
                break;
            }
            restored += px;
        }
        return restored;
    }

    /** Применён ли хотя бы один шаг деградации вдоль оси. */
    boolean isDegraded(Axis axis);

    /** Число применённых шагов деградации вдоль оси (для идемпотентной синхронизации состояния). */
    default int degradedLevel(Axis axis) {
        return isDegraded(axis) ? 1 : 0;
    }

    /**
     * Порог вдоль оси без деградации при поперечном размере crossExtent (px): для вертикальной
     * 3D-вьюшки — высота начала масштабирования модели при данной ширине.
     */
    default int unstretchedExtent(Axis axis, int crossExtent) {
        return 0;
    }

    /**
     * Предпочтительная высота вьюхи при заданной ширине без смены видимости (px);
     * 0 — вьюха не участвует в замере высот колонки таблиц.
     */
    default int preferredHeightForWidth(int width) {
        return 0;
    }
}
