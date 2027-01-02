package ru.macstudio.colorpicker.presentation.controller;

import java.util.Arrays;

/**
 * Чистая геометрия GL-панели кнопок: раскладка H/V с гистерезисом по высоте, hit-test кнопок,
 * тексты тултипов/имён. Без Swing и GL; координаты логические (пиксели вьюшки), y сверху вниз.
 */
public final class StandControlsLayoutState {
    public static final int BUTTON_COUNT = 4;
    public static final int BUTTON_DIAMETER = 44;
    public static final int BUTTON_RADIUS = BUTTON_DIAMETER / 2;
    public static final int BUTTON_GAP = 10;
    public static final int PANEL_PADDING = 6;
    public static final int SHADOW_MARGIN = 8;
    public static final int EDGE_MARGIN = 8;
    public static final int CAPSULE_LONG =
            BUTTON_COUNT * BUTTON_DIAMETER + (BUTTON_COUNT - 1) * BUTTON_GAP + 2 * PANEL_PADDING;
    public static final int CAPSULE_SHORT = BUTTON_DIAMETER + 2 * PANEL_PADDING;
    public static final int PANEL_MODEL_OVERLAP_ALLOWANCE = 8;
    public static final int HYSTERESIS_GAP = 4;

    /** Горизонтальная капсула снизу по центру либо вертикальная справа по центру. */
    public enum Orientation { HORIZONTAL, VERTICAL }

    /** Раскладка капсулы и центров кнопок 0..3 (toggle, left, right, dock). */
    public record Layout(Orientation orientation, int viewWidth, int viewHeight,
                         int capsuleX, int capsuleY, int capsuleWidth, int capsuleHeight,
                         int[] buttonX, int[] buttonY) {
        public Layout {
            buttonX = buttonX == null ? new int[BUTTON_COUNT] : Arrays.copyOf(buttonX, BUTTON_COUNT);
            buttonY = buttonY == null ? new int[BUTTON_COUNT] : Arrays.copyOf(buttonY, BUTTON_COUNT);
        }

        @Override
        public int[] buttonX() {
            return Arrays.copyOf(buttonX, buttonX.length);
        }

        @Override
        public int[] buttonY() {
            return Arrays.copyOf(buttonY, buttonY.length);
        }

        /** Номер кнопки под точкой (центры и радиус 22 px), иначе −1. */
        public int hitButton(int x, int y) {
            long radiusSq = (long) BUTTON_RADIUS * BUTTON_RADIUS;
            for (int i = 0; i < BUTTON_COUNT; i++) {
                long dx = x - buttonX[i];
                long dy = y - buttonY[i];
                if (dx * dx + dy * dy <= radiusSq) {
                    return i;
                }
            }
            return -1;
        }

        public int outerX() {
            return capsuleX - SHADOW_MARGIN;
        }

        public int outerY() {
            return capsuleY - SHADOW_MARGIN;
        }

        public int outerWidth() {
            return capsuleWidth + 2 * SHADOW_MARGIN;
        }

        public int outerHeight() {
            return capsuleHeight + 2 * SHADOW_MARGIN;
        }
    }

    private StandControlsLayoutState() {
    }

    /**
     * Ориентация с гистерезисом по высоте: из H в V при зазоре над моделью меньше −8,
     * из V обратно в H при зазоре не меньше −4; ширина переключает только принудительно в V,
     * когда капсула с полями не помещается (width < 234).
     */
    public static Orientation orientation(int viewWidth, int viewHeight, Orientation previous) {
        if (CAPSULE_LONG + 2 * SHADOW_MARGIN > viewWidth) {
            return Orientation.VERTICAL;
        }
        double gapAboveModel = StandCamera.VIEW_FILL_MARGIN_BOTTOM * viewHeight - EDGE_MARGIN - CAPSULE_SHORT;
        if (previous == Orientation.VERTICAL) {
            return gapAboveModel >= -PANEL_MODEL_OVERLAP_ALLOWANCE + HYSTERESIS_GAP
                    ? Orientation.HORIZONTAL : Orientation.VERTICAL;
        }
        return gapAboveModel < -PANEL_MODEL_OVERLAP_ALLOWANCE ? Orientation.VERTICAL : Orientation.HORIZONTAL;
    }

    /** Явная раскладка заданной ориентации (форс для постера/проверок) в логических px. */
    public static Layout layoutFor(Orientation orientation, int viewWidth, int viewHeight) {
        Orientation o = orientation == null ? Orientation.HORIZONTAL : orientation;
        int vw = Math.max(1, viewWidth);
        int vh = Math.max(1, viewHeight);
        int[] buttonX = new int[BUTTON_COUNT];
        int[] buttonY = new int[BUTTON_COUNT];
        int step = BUTTON_DIAMETER + BUTTON_GAP;
        if (o == Orientation.VERTICAL) {
            int x = vw - EDGE_MARGIN - CAPSULE_SHORT;
            int y = (vh - CAPSULE_LONG) / 2;
            for (int i = 0; i < BUTTON_COUNT; i++) {
                buttonX[i] = x + PANEL_PADDING + BUTTON_RADIUS;
                buttonY[i] = y + PANEL_PADDING + BUTTON_RADIUS + step * i;
            }
            return new Layout(o, vw, vh, x, y, CAPSULE_SHORT, CAPSULE_LONG, buttonX, buttonY);
        }
        int x = (vw - CAPSULE_LONG) / 2;
        int y = vh - EDGE_MARGIN - CAPSULE_SHORT;
        for (int i = 0; i < BUTTON_COUNT; i++) {
            buttonX[i] = x + PANEL_PADDING + BUTTON_RADIUS + step * i;
            buttonY[i] = y + PANEL_PADDING + BUTTON_RADIUS;
        }
        return new Layout(o, vw, vh, x, y, CAPSULE_LONG, CAPSULE_SHORT, buttonX, buttonY);
    }

    /** Текст тултипа кнопки (dock зависит от состояния пристыковки). */
    public static String tooltip(int button, boolean docked) {
        return switch (button) {
            case 0 -> "Остановить или продолжить автоматическое вращение";
            case 1 -> "Во время вращения — направление влево; в остановке — повернуть на 5° влево";
            case 2 -> "Во время вращения — направление вправо; в остановке — повернуть на 5° вправо";
            case 3 -> docked
                    ? "Показывать визуализацию в отдельном окне"
                    : "Вернуть визуализацию в главное окно";
            default -> null;
        };
    }

    /** Имя кнопки для доступности (toggle зависит от вращения, dock — от пристыковки). */
    public static String name(int button, boolean docked, boolean rotating) {
        return switch (button) {
            case 0 -> rotating ? "Остановить" : "Продолжить";
            case 1 -> "Влево";
            case 2 -> "Вправо";
            case 3 -> docked ? "Отстыковать" : "Пристыковать";
            default -> "";
        };
    }
}
