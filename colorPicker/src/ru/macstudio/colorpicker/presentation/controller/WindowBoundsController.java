package ru.macstudio.colorpicker.presentation.controller;

import java.awt.Insets;
import java.awt.Rectangle;

/**
 * Чистая политика границ главного окна (без Swing-виджетов и таймеров): стартовые границы по
 * контентному размеру с учётом рабочей области и insets, восстановление сохранённых границ с
 * прижатием к экрану и минимуму, выбор экрана по сохранённому id, а также планы границ для
 * пристыковки/отстыковки и минимума окна из контентного минимума раскладки.
 */
public final class WindowBoundsController {
    /** Задержка debounce сохранения границ главного окна, мс. */
    public static final int SAVE_DELAY_MS = 350;

    private WindowBoundsController() {
    }

    /** Поставщик контентного минимума высоты для заданного режима и размеров контента. */
    @FunctionalInterface
    public interface LayoutMinimum {
        int minContentHeight(boolean docked, int contentWidth, int contentHeight);
    }

    /** Итог планирования: границы окна и его минимальный размер. */
    public record BoundsPlan(Rectangle bounds, int minWindowWidth, int minWindowHeight) {
    }

    /** Рабочая область экрана: логические границы минус отступы меню-бара/панели задач. */
    public static Rectangle usableBounds(Rectangle screen, Insets insets) {
        Insets in = insets == null ? new Insets(0, 0, 0, 0) : insets;
        return new Rectangle(screen.x + in.left, screen.y + in.top,
                Math.max(1, screen.width - in.left - in.right),
                Math.max(1, screen.height - in.top - in.bottom));
    }

    /** Стартовые границы окна по полному контенту: центрирование по рабочей области, прижатие к верху. */
    public static Rectangle contentBoundsOnScreen(Rectangle screen, Insets insets, int width, int height) {
        Insets in = insets == null ? new Insets(0, 0, 0, 0) : insets;
        int left = screen.x + in.left;
        int top = screen.y + in.top;
        int usableWidth = screen.width - in.left - in.right;
        int usableHeight = screen.height - in.top - in.bottom;
        int x = left + Math.max(0, (usableWidth - width) / 2);
        int y = top + Math.max(0, Math.min(6, usableHeight - height));
        return new Rectangle(x, y, width, height);
    }

    /** Восстановленные границы окна: не меньше минимума и прижаты к экрану. */
    public static Rectangle restoreBoundsOnScreen(Rectangle saved, Rectangle screen, int minWidth, int minHeight) {
        int width = Math.max(saved.width, minWidth);
        int height = Math.max(saved.height, minHeight);
        int x = screen.x + Math.max(0, Math.min(saved.x - screen.x, screen.width - width));
        int y = screen.y + Math.max(0, Math.min(saved.y - screen.y, screen.height - height));
        return new Rectangle(x, y, width, height);
    }

    /** Индекс сохранённого экрана в списке экранов; иначе индекс экрана по умолчанию (0 для пустого списка). */
    public static int screenIndex(String[] screenIds, int defaultIndex, String savedId) {
        if (screenIds == null || screenIds.length == 0) {
            return 0;
        }
        if (savedId != null) {
            for (int i = 0; i < screenIds.length; i++) {
                if (savedId.equals(screenIds[i])) {
                    return i;
                }
            }
        }
        return defaultIndex;
    }

    /**
     * Стартовый план границ и минимума окна: сохранённые границы восстанавливаются с прижатием к
     * экрану и контентному минимуму по фактической ширине, без сохранённых — окно ставится по
     * полному контенту (пристыковано — docked default, компактно — центрирование по рабочей области).
     */
    public static BoundsPlan startupBounds(boolean docked, Rectangle savedMain, Rectangle screen, Insets insets,
                                           int decoW, int decoH, int dockedContentW, int dockedContentH,
                                           int compactContentW, int compactContentH, LayoutMinimum minimum) {
        return startupBounds(docked, savedMain, screen, insets, decoW, decoH, dockedContentW, dockedContentH,
                compactContentW, compactContentH, minimum, false);
    }

    /**
     * Стартовый план с приоритетом полных контролов ({@code screenFitPreferred}): если экран позволяет
     * стартовать вписанным в рабочую область с полными таблицами и уменьшенной вьюшкой, слишком сжатые
     * сохранённые границы (например, прижатые ОС при первом запуске на маленьком экране) игнорируются
     * и окно стартует по экранному плану; сохранённые границы, вмещающие все контролы, восстанавливаются
     * с прижатием к рабочей области; слишком большие — ужимаются до экрана.
     */
    public static BoundsPlan startupBounds(boolean docked, Rectangle savedMain, Rectangle screen, Insets insets,
                                           int decoW, int decoH, int dockedContentW, int dockedContentH,
                                           int compactContentW, int compactContentH, LayoutMinimum minimum,
                                           boolean screenFitPreferred) {
        if (docked) {
            int minWinW = ColorPickerLayoutState.DOCKED_MIN_WIDTH + decoW;
            if (savedMain != null && screenFitPreferred) {
                Rectangle usable = usableBounds(screen, insets);
                int cappedW = Math.min(Math.max(savedMain.width, minWinW), Math.max(minWinW, usable.width));
                int cappedH = Math.min(Math.max(savedMain.height, 1), Math.max(1, usable.height));
                int savedContentW = cappedW - decoW;
                int savedContentH = cappedH - decoH;
                boolean fitsAllControls = savedContentW >= ColorPickerLayoutState.FULL_CONTROLS_MIN_WIDTH
                        && savedContentH >= dockedContentH;
                if (fitsAllControls) {
                    int minContentH = minimum.minContentHeight(true, savedContentW, Math.max(1, savedContentH));
                    int minWinH = minContentH + decoH;
                    cappedH = Math.max(cappedH, minWinH);
                    Rectangle clamped = new Rectangle(savedMain.x, savedMain.y, cappedW, cappedH);
                    Rectangle bounds = restoreBoundsOnScreen(clamped, usable, minWinW, minWinH);
                    return new BoundsPlan(bounds, minWinW, minWinH);
                }
            }
            if (savedMain != null && !screenFitPreferred) {
                int targetWinW = Math.max(savedMain.width, minWinW);
                int minContentH = minimum.minContentHeight(true, targetWinW - decoW,
                        Math.max(1, savedMain.height - decoH));
                int minWinH = minContentH + decoH;
                Rectangle bounds = restoreBoundsOnScreen(savedMain, screen, minWinW, minWinH);
                return new BoundsPlan(bounds, minWinW, minWinH);
            }
            int minWinH = minimum.minContentHeight(true, dockedContentW, dockedContentH) + decoH;
            Rectangle bounds = contentBoundsOnScreen(screen, insets, dockedContentW + decoW, dockedContentH + decoH);
            return new BoundsPlan(bounds, minWinW, minWinH);
        }
        int minWinW = ColorPickerLayoutState.COMPACT_MIN_WIDTH + decoW;
        if (savedMain != null) {
            int targetWinW = Math.max(savedMain.width, minWinW);
            int minContentH = minimum.minContentHeight(false, targetWinW - decoW,
                    Math.max(1, savedMain.height - decoH));
            int minWinH = minContentH + decoH;
            Rectangle bounds = restoreBoundsOnScreen(savedMain, screen, minWinW, minWinH);
            return new BoundsPlan(bounds, minWinW, minWinH);
        }
        int minWinH = minimum.minContentHeight(false, compactContentW, compactContentH) + decoH;
        Rectangle bounds = contentBoundsOnScreen(screen, insets, compactContentW + decoW, compactContentH + decoH);
        return new BoundsPlan(bounds, minWinW, minWinH);
    }

    /**
     * План пристыковки: цель — запомненные пристыкованные границы или стартовые docked-границы
     * (иначе текущая позиция и полный docked-контент); минимум и границы прижаты к экрану.
     */
    public static BoundsPlan dockedBounds(Rectangle screen, Rectangle current, Rectangle rememberedDocked,
                                          Rectangle dockedDefault, int dockedContentW, int dockedContentH,
                                          int decoW, int decoH, LayoutMinimum minimum) {
        Rectangle target = rememberedDocked != null ? rememberedDocked : dockedDefault;
        if (target == null) {
            target = new Rectangle(current.x, current.y, dockedContentW + decoW, dockedContentH + decoH);
        }
        int minWinW = ColorPickerLayoutState.DOCKED_MIN_WIDTH + decoW;
        int targetContentW = Math.max(1, target.width - decoW);
        int minContentH = minimum.minContentHeight(true, targetContentW,
                Math.max(1, target.height - decoH));
        int minWinH = minContentH + decoH;
        Rectangle bounds = restoreBoundsOnScreen(target, screen, minWinW, minWinH);
        return new BoundsPlan(bounds, minWinW, minWinH);
    }

    /**
     * План отстыковки: окно сжимается до компактного контента на текущей позиции с прижатием к
     * экрану и минимуму компактного режима.
     */
    public static BoundsPlan compactBounds(Rectangle screen, Rectangle current, int compactContentW,
                                           int compactContentH, int decoW, int decoH, LayoutMinimum minimum) {
        int minWinW = ColorPickerLayoutState.COMPACT_MIN_WIDTH + decoW;
        int targetW = compactContentW + decoW;
        int targetH = compactContentH + decoH;
        int minContentH = minimum.minContentHeight(false, compactContentW, compactContentH);
        int minWinH = minContentH + decoH;
        Rectangle currentTarget = new Rectangle(current.x, current.y, targetW, targetH);
        Rectangle bounds = restoreBoundsOnScreen(currentTarget, screen, minWinW, minWinH);
        return new BoundsPlan(bounds, minWinW, minWinH);
    }
}
