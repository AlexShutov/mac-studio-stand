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
        int colsWide = wideColumnsForContentWidth(contentWidth);
        return secondarySlotCount > colsWide
                ? MainColorsContainer.Orientation.VERTICAL
                : MainColorsContainer.Orientation.WIDE;
    }

    /** Ёмкость одной строки вторичного списка при wide-основном контейнере. */
    public static int wideColumnsForContentWidth(int contentWidth) {
        int availableWide = contentWidth - WIDE_MAIN_WIDTH - MAIN_TO_LIST_GAP;
        return columnsForAvailable(availableWide);
    }

    /** Ёмкость строки вторичного списка при vertical-основном контейнере (для отчётов/тестов). */
    public static int verticalColumnsForContentWidth(int contentWidth) {
        int availableVertical = contentWidth - VERTICAL_MAIN_WIDTH - MAIN_TO_LIST_GAP;
        return columnsForAvailable(availableVertical);
    }

    /** Колонки сетки 64×44 с шагом последовательности 4 px при доступной ширине (как ColorSequence). */
    public static int columnsForAvailable(int availableWidth) {
        int step = SLOT_WIDTH + HGAP;
        return Math.max(1, (Math.max(0, availableWidth) + HGAP) / step);
    }
}
