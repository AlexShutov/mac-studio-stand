package ru.macstudio.colorpicker.presentation.view.component;

/**
 * Детерминированное правило wide↔vertical без осцилляции.
 *
 * Порог привязан к ёмкости одной строки второстепенных слотов при wide-основном контейнере
 * (ширина 136 px): availableWide = contentWidth − 136 − 19; colsWide = max(1, (availableWide + 4) / 68)
 * (шаг последовательности 64 + 4 = 68 px).
 * Если число вторичных слотов (selectedColors.size() + 1 пустой) больше colsWide, контейнер
 * основных ролей переходит в vertical (ширина 64 px) и отдаёт ширину списку; пока слотов больше
 * colsWide, он остаётся vertical, а когда слотов ≤ colsWide (список снова помещается в одну строку
 * при wide) — возвращается wide. Порог не зависит от текущей ориентации, поэтому повторные
 * раскладки при той же ширине и том же числе цветов не дают осцилляции.
 */
public final class CapacityOrientationStrategy implements ColorsOrientationStrategy {

    public static final int WIDE_MAIN_WIDTH = MainColorsContainer.WIDE_WIDTH;
    public static final int VERTICAL_MAIN_WIDTH = MainColorsContainer.VERTICAL_WIDTH;
    public static final int MAIN_TO_LIST_GAP = ColorSequence.MAIN_TO_LIST_GAP;
    public static final int HGAP = ColorSequence.HGAP;
    public static final int SLOT_WIDTH = ColorSlot.SMALL_W;

    @Override
    public MainColorsContainer.Orientation choose(int contentWidth, int secondarySlotCount) {
        return choose(contentWidth, secondarySlotCount, 1.0);
    }

    @Override
    public MainColorsContainer.Orientation choose(int contentWidth, int secondarySlotCount, double gridScale) {
        int colsWide = wideColumnsForContentWidth(contentWidth, gridScale);
        return secondarySlotCount > colsWide
                ? MainColorsContainer.Orientation.VERTICAL
                : MainColorsContainer.Orientation.WIDE;
    }

    /** Пропорциональный масштаб базового размера (минимум 1 px). */
    public static int scaled(int base, double gridScale) {
        return Math.max(1, (int) Math.round(base * gridScale));
    }

    public static int wideMainWidth(double gridScale) {
        int sw = scaled(SLOT_WIDTH, gridScale);
        return 2 * sw + scaled(ColorGridContainer.HGAP, gridScale);
    }

    public static int wideMainHeight(double gridScale) {
        int sh = scaled(ColorSlot.SMALL_H, gridScale);
        return 3 * sh + 2 * scaled(ColorGridContainer.VGAP, gridScale);
    }

    public static int verticalMainWidth(double gridScale) {
        return scaled(SLOT_WIDTH, gridScale);
    }

    public static int verticalMainHeight(double gridScale) {
        int sh = scaled(ColorSlot.SMALL_H, gridScale);
        return MainColorsContainer.ROLE_COUNT * sh
                + (MainColorsContainer.ROLE_COUNT - 1) * scaled(ColorGridContainer.VGAP, gridScale);
    }

    public static int mainToListGap(double gridScale) {
        return scaled(MAIN_TO_LIST_GAP, gridScale);
    }

    /** Ёмкость одной строки вторичного списка при wide-основном контейнере. */
    public static int wideColumnsForContentWidth(int contentWidth) {
        return wideColumnsForContentWidth(contentWidth, 1.0);
    }

    public static int wideColumnsForContentWidth(int contentWidth, double gridScale) {
        int availableWide = contentWidth - wideMainWidth(gridScale) - mainToListGap(gridScale);
        return columnsForAvailable(availableWide, gridScale);
    }

    /** Ёмкость строки вторичного списка при vertical-основном контейнере (для отчётов/тестов). */
    public static int verticalColumnsForContentWidth(int contentWidth) {
        int availableVertical = contentWidth - VERTICAL_MAIN_WIDTH - MAIN_TO_LIST_GAP;
        return columnsForAvailable(availableVertical);
    }

    /** Колонки сетки 64×44 с шагом последовательности 4 px при доступной ширине (как ColorSequence). */
    public static int columnsForAvailable(int availableWidth) {
        return columnsForAvailable(availableWidth, 1.0);
    }

    public static int columnsForAvailable(int availableWidth, double gridScale) {
        int slot = scaled(SLOT_WIDTH, gridScale);
        int hgap = scaled(HGAP, gridScale);
        int step = Math.max(1, slot + hgap);
        return Math.max(1, (Math.max(0, availableWidth) + hgap) / step);
    }
}
