package ru.macstudio.colorpicker.presentation.controller;

import java.util.Arrays;

import ru.macstudio.colorpicker.domain.model.StandControlsMetrics;

/**
 * Чистая геометрия GL-панели кнопок: раскладка H/V с гистерезисом по высоте, hit-test кнопок,
 * тексты тултипов/имён. Экземплярное состояние: все размеры и пороги берутся из
 * {@link StandControlsMetrics} (ресурс assets/stand_controls.properties). Без Swing и GL;
 * координаты логические (пиксели вьюшки), y сверху вниз.
 */
public final class StandControlsLayoutState {
    public static final int BUTTON_COUNT = StandControlButton.values().length;
    public static final int BUTTON_TOGGLE = StandControlButton.TOGGLE_ROTATION.ordinal();
    public static final int BUTTON_LEFT = StandControlButton.LEFT.ordinal();
    public static final int BUTTON_RIGHT = StandControlButton.RIGHT.ordinal();
    public static final int BUTTON_DOCK = StandControlButton.DOCK.ordinal();
    /** Нет кнопки под точкой / указатель вне кнопок. */
    public static final int NO_BUTTON = -1;

    private static final int MIN_VIEW_SIZE = 1;
    private static final int BOTH_SIDES = 2;
    private static final int CENTER_DIVISOR = 2;
    private static final int GAP_COUNT = BUTTON_COUNT - 1;

    private static final String TOOLTIP_TOGGLE = "Остановить или продолжить автоматическое вращение";
    private static final String TOOLTIP_LEFT =
            "Во время вращения — направление влево; в остановке — повернуть на 5° влево";
    private static final String TOOLTIP_RIGHT =
            "Во время вращения — направление вправо; в остановке — повернуть на 5° вправо";
    private static final String TOOLTIP_DOCK_DOCKED = "Показывать визуализацию в отдельном окне";
    private static final String TOOLTIP_DOCK_UNDOCKED = "Вернуть визуализацию в главное окно";
    private static final String NAME_STOP = "Остановить";
    private static final String NAME_RESUME = "Продолжить";
    private static final String NAME_LEFT = "Влево";
    private static final String NAME_RIGHT = "Вправо";
    private static final String NAME_DOCK = "Отстыковать";
    private static final String NAME_UNDOCK = "Пристыковать";
    private static final String NAME_UNKNOWN = "";

    /** Горизонтальная капсула снизу по центру либо вертикальная справа по центру. */
    public enum Orientation { HORIZONTAL, VERTICAL }

    /** Раскладка капсулы и центров кнопок; хранит радиус hit-test и поле тени внешнего прямоугольника. */
    public record Layout(Orientation orientation, int viewWidth, int viewHeight,
                         int capsuleX, int capsuleY, int capsuleWidth, int capsuleHeight,
                         int buttonRadius, int shadowMargin, int[] buttonX, int[] buttonY) {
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

        /** Номер кнопки под точкой (центры и радиус из метрик), иначе {@link #NO_BUTTON}. */
        public int hitButton(int x, int y) {
            long radiusSq = (long) buttonRadius * buttonRadius;
            for (int i = 0; i < BUTTON_COUNT; i++) {
                long dx = x - buttonX[i];
                long dy = y - buttonY[i];
                if (dx * dx + dy * dy <= radiusSq) {
                    return i;
                }
            }
            return NO_BUTTON;
        }

        public int outerX() {
            return capsuleX - shadowMargin;
        }

        public int outerY() {
            return capsuleY - shadowMargin;
        }

        public int outerWidth() {
            return capsuleWidth + BOTH_SIDES * shadowMargin;
        }

        public int outerHeight() {
            return capsuleHeight + BOTH_SIDES * shadowMargin;
        }
    }

    private final StandControlsMetrics metrics;
    private final int buttonRadius;
    private final int capsuleLong;
    private final int capsuleShort;
    private final int step;

    public StandControlsLayoutState(StandControlsMetrics metrics) {
        this.metrics = metrics == null ? StandControlsMetrics.defaults() : metrics;
        this.buttonRadius = this.metrics.buttonRadius();
        this.capsuleLong = BUTTON_COUNT * this.metrics.buttonDiameter()
                + GAP_COUNT * this.metrics.buttonGap()
                + BOTH_SIDES * this.metrics.panelPadding();
        this.capsuleShort = this.metrics.buttonDiameter() + BOTH_SIDES * this.metrics.panelPadding();
        this.step = this.metrics.buttonDiameter() + this.metrics.buttonGap();
    }

    /**
     * Ориентация с гистерезисом по высоте: из H в V при зазоре над моделью меньше
     * −modelOverlapAllowance, из V обратно в H при зазоре не меньше
     * −modelOverlapAllowance + hysteresisGap; ширина переключает только принудительно в V,
     * когда капсула с полями не помещается.
     */
    public Orientation orientation(int viewWidth, int viewHeight, Orientation previous) {
        if (capsuleLong + BOTH_SIDES * metrics.shadowMargin() > viewWidth) {
            return Orientation.VERTICAL;
        }
        double gapAboveModel = StandCamera.VIEW_FILL_MARGIN_BOTTOM * viewHeight
                - metrics.edgeMargin() - capsuleShort;
        if (previous == Orientation.VERTICAL) {
            return gapAboveModel >= -metrics.modelOverlapAllowance() + metrics.hysteresisGap()
                    ? Orientation.HORIZONTAL : Orientation.VERTICAL;
        }
        return gapAboveModel < -metrics.modelOverlapAllowance()
                ? Orientation.VERTICAL : Orientation.HORIZONTAL;
    }

    /** Явная раскладка заданной ориентации (форс для постера/проверок) в логических px. */
    public Layout layoutFor(Orientation orientation, int viewWidth, int viewHeight) {
        Orientation o = orientation == null ? Orientation.HORIZONTAL : orientation;
        int vw = Math.max(MIN_VIEW_SIZE, viewWidth);
        int vh = Math.max(MIN_VIEW_SIZE, viewHeight);
        int[] buttonX = new int[BUTTON_COUNT];
        int[] buttonY = new int[BUTTON_COUNT];
        int shadowMargin = metrics.shadowMargin();
        if (o == Orientation.VERTICAL) {
            int x = vw - metrics.edgeMargin() - capsuleShort;
            int y = (vh - capsuleLong) / CENTER_DIVISOR;
            for (int i = 0; i < BUTTON_COUNT; i++) {
                buttonX[i] = x + metrics.panelPadding() + buttonRadius;
                buttonY[i] = y + metrics.panelPadding() + buttonRadius + step * i;
            }
            return new Layout(o, vw, vh, x, y, capsuleShort, capsuleLong,
                    buttonRadius, shadowMargin, buttonX, buttonY);
        }
        int x = (vw - capsuleLong) / CENTER_DIVISOR;
        int y = vh - metrics.edgeMargin() - capsuleShort;
        for (int i = 0; i < BUTTON_COUNT; i++) {
            buttonX[i] = x + metrics.panelPadding() + buttonRadius + step * i;
            buttonY[i] = y + metrics.panelPadding() + buttonRadius;
        }
        return new Layout(o, vw, vh, x, y, capsuleLong, capsuleShort,
                buttonRadius, shadowMargin, buttonX, buttonY);
    }

    /** Текст тултипа кнопки (dock зависит от состояния пристыковки). */
    public static String tooltip(int button, boolean docked) {
        if (button == BUTTON_TOGGLE) {
            return TOOLTIP_TOGGLE;
        }
        if (button == BUTTON_LEFT) {
            return TOOLTIP_LEFT;
        }
        if (button == BUTTON_RIGHT) {
            return TOOLTIP_RIGHT;
        }
        if (button == BUTTON_DOCK) {
            return docked ? TOOLTIP_DOCK_DOCKED : TOOLTIP_DOCK_UNDOCKED;
        }
        return null;
    }

    /** Имя кнопки для доступности (toggle зависит от вращения, dock — от пристыковки). */
    public static String name(int button, boolean docked, boolean rotating) {
        if (button == BUTTON_TOGGLE) {
            return rotating ? NAME_STOP : NAME_RESUME;
        }
        if (button == BUTTON_LEFT) {
            return NAME_LEFT;
        }
        if (button == BUTTON_RIGHT) {
            return NAME_RIGHT;
        }
        if (button == BUTTON_DOCK) {
            return docked ? NAME_DOCK : NAME_UNDOCK;
        }
        return NAME_UNKNOWN;
    }
}
